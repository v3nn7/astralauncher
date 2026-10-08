//! Modrinth modpack (.mrpack) import.
//!
//! Format: https://support.modrinth.com/en/articles/8802351-modrinth-modpack-format-mrpack
//! A zip with `modrinth.index.json` (files to download with SHA-1 hashes and
//! the Minecraft/loader dependencies) plus `overrides/` and `client-overrides/`
//! folders copied over the instance. Every path is validated to stay inside the
//! new profile folder and downloads are limited to the hosts the spec allows.

use std::collections::HashMap;
use std::io::Read;
use std::path::{Component, Path, PathBuf};
use std::sync::Arc;

use serde::{Deserialize, Serialize};
use sha1::{Digest, Sha1};
use tauri::{AppHandle, Emitter};
use tokio::sync::Semaphore;

const API_BASE: &str = "https://api.modrinth.com/v2";
const ALLOWED_HOSTS: &[&str] = &["cdn.modrinth.com", "github.com", "raw.githubusercontent.com", "gitlab.com"];
const PARALLEL_DOWNLOADS: usize = 6;
const MAX_PACK_BYTES: u64 = 512 * 1024 * 1024;

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ModpackProgress {
    pub label: String,
    pub detail: String,
    pub progress: u32,
    pub done: bool,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ModpackHit {
    pub project_id: String,
    pub title: String,
    pub description: String,
    pub icon_url: Option<String>,
    pub downloads: u64,
    pub versions: Vec<String>,
    pub categories: Vec<String>,
}

#[derive(Deserialize)]
struct SearchResponse {
    #[serde(default)]
    hits: Vec<SearchHit>,
}

#[derive(Deserialize)]
struct SearchHit {
    project_id: String,
    title: String,
    #[serde(default)]
    description: String,
    #[serde(default)]
    icon_url: Option<String>,
    #[serde(default)]
    downloads: u64,
    #[serde(default)]
    versions: Vec<String>,
    #[serde(default)]
    display_categories: Vec<String>,
}

#[derive(Deserialize)]
struct PackIndex {
    name: String,
    #[serde(default, rename = "versionId")]
    version_id: String,
    #[serde(default)]
    files: Vec<PackFile>,
    dependencies: HashMap<String, String>,
}

#[derive(Deserialize, Clone)]
struct PackFile {
    path: String,
    hashes: HashMap<String, String>,
    #[serde(default)]
    env: Option<HashMap<String, String>>,
    downloads: Vec<String>,
}

#[derive(Deserialize)]
struct ProjectVersion {
    #[serde(default)]
    files: Vec<VersionFile>,
}

#[derive(Deserialize)]
struct VersionFile {
    url: String,
    filename: String,
    #[serde(default)]
    primary: bool,
}

fn client() -> reqwest::Client {
    reqwest::Client::builder()
        .user_agent(concat!("AstraLauncher/", env!("CARGO_PKG_VERSION"), " (github.com/v3nn7/astralauncher)"))
        .build()
        .unwrap_or_else(|_| reqwest::Client::new())
}

fn emit(app: &AppHandle, label: &str, detail: impl Into<String>, progress: u32, done: bool) {
    let _ = app.emit("modpack-progress", ModpackProgress { label: label.into(), detail: detail.into(), progress: progress.min(100), done });
}

pub async fn search(query: &str) -> Result<Vec<ModpackHit>, String> {
    let response = client()
        .get(format!("{API_BASE}/search"))
        .query(&[("query", query), ("facets", r#"[["project_type:modpack"]]"#), ("limit", "20"), ("index", "relevance")])
        .send()
        .await
        .map_err(|error| format!("Brak połączenia z Modrinth: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Modrinth zwrócił błąd: {error}"))?
        .json::<SearchResponse>()
        .await
        .map_err(|error| format!("Niepoprawna odpowiedź Modrinth: {error}"))?;
    Ok(response
        .hits
        .into_iter()
        .map(|hit| ModpackHit {
            project_id: hit.project_id,
            title: hit.title,
            description: hit.description,
            icon_url: hit.icon_url,
            downloads: hit.downloads,
            versions: hit.versions,
            categories: hit.display_categories,
        })
        .collect())
}

/// Downloads the newest .mrpack of a Modrinth modpack project and imports it.
pub async fn install_from_modrinth(app: &AppHandle, project_id: &str) -> Result<crate::Profile, String> {
    if project_id.is_empty() || !project_id.chars().all(|char| char.is_ascii_alphanumeric()) {
        return Err("Nieprawidłowy identyfikator modpacka.".into());
    }
    emit(app, "Szukam najnowszej wersji paczki", "Modrinth", 1, false);
    let versions = client()
        .get(format!("{API_BASE}/project/{project_id}/version"))
        .send()
        .await
        .map_err(|error| format!("Brak połączenia z Modrinth: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Nie znaleziono modpacka: {error}"))?
        .json::<Vec<ProjectVersion>>()
        .await
        .map_err(|error| format!("Niepoprawna lista wersji: {error}"))?;
    let file = versions
        .iter()
        .flat_map(|version| version.files.iter())
        .find(|file| file.filename.ends_with(".mrpack") && file.primary)
        .or_else(|| versions.iter().flat_map(|version| version.files.iter()).find(|file| file.filename.ends_with(".mrpack")))
        .ok_or("Ten projekt nie ma pliku .mrpack.")?;
    check_url(&file.url)?;

    emit(app, "Pobieram paczkę", file.filename.clone(), 3, false);
    let bytes = client()
        .get(&file.url)
        .send()
        .await
        .map_err(|error| format!("Nie udało się pobrać paczki: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Pobieranie paczki nie powiodło się: {error}"))?
        .bytes()
        .await
        .map_err(|error| error.to_string())?;
    let temporary = std::env::temp_dir().join(format!("astra-{project_id}.mrpack"));
    std::fs::write(&temporary, &bytes).map_err(|error| error.to_string())?;
    let result = import(app, &temporary).await;
    let _ = std::fs::remove_file(&temporary);
    result
}

pub async fn import(app: &AppHandle, pack_path: &Path) -> Result<crate::Profile, String> {
    let size = std::fs::metadata(pack_path).map_err(|error| format!("Nie można odczytać paczki: {error}"))?.len();
    if size > MAX_PACK_BYTES {
        return Err("Plik paczki jest podejrzanie duży (ponad 512 MB).".into());
    }
    emit(app, "Czytam paczkę", pack_path.file_name().map(|name| name.to_string_lossy().into_owned()).unwrap_or_default(), 5, false);
    let file = std::fs::File::open(pack_path).map_err(|error| error.to_string())?;
    let mut archive = zip::ZipArchive::new(file).map_err(|error| format!("To nie jest poprawny plik .mrpack: {error}"))?;

    let index: PackIndex = {
        let mut entry = archive.by_name("modrinth.index.json").map_err(|_| "W paczce brakuje modrinth.index.json.".to_string())?;
        let mut text = String::new();
        entry.read_to_string(&mut text).map_err(|error| error.to_string())?;
        serde_json::from_str(&text).map_err(|error| format!("Uszkodzony modrinth.index.json: {error}"))?
    };

    let minecraft = index.dependencies.get("minecraft").cloned().ok_or("Paczka nie podaje wersji Minecrafta.")?;
    let loader = if index.dependencies.contains_key("fabric-loader") {
        "Fabric"
    } else if index.dependencies.contains_key("neoforge") {
        "NeoForge"
    } else if index.dependencies.contains_key("forge") {
        "Forge"
    } else if index.dependencies.contains_key("quilt-loader") {
        return Err("Paczki Quilt nie są jeszcze obsługiwane (Fabric, Forge i NeoForge są).".into());
    } else {
        "Vanilla"
    };

    let profile_id = format!("pack-{}", std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|value| value.as_millis()).unwrap_or_default());
    let profile_dir = crate::minecraft::default_game_root().join("profiles").join(&profile_id);
    std::fs::create_dir_all(&profile_dir).map_err(|error| error.to_string())?;

    let result = install_files(app, &index, &mut archive, &profile_dir).await;
    if let Err(error) = result {
        let _ = std::fs::remove_dir_all(&profile_dir);
        emit(app, "Import przerwany", error.clone(), 100, true);
        return Err(error);
    }

    let mods = list_mods(&profile_dir.join("mods"));
    let profile = crate::Profile {
        id: profile_id,
        name: if index.version_id.is_empty() { index.name.clone() } else { format!("{} {}", index.name, index.version_id) },
        version: minecraft,
        loader: loader.into(),
        last_played: "Nigdy".into(),
        color: "#1fb5a8".into(),
        mods,
    };
    let mut state = crate::read_state()?;
    state.profiles.push(profile.clone());
    state.active_profile_id = profile.id.clone();
    crate::write_state(&state)?;
    emit(app, "Modpack zainstalowany", format!("{} · {} modów", profile.name, profile.mods.len()), 100, true);
    Ok(profile)
}

async fn install_files(app: &AppHandle, index: &PackIndex, archive: &mut zip::ZipArchive<std::fs::File>, profile_dir: &Path) -> Result<(), String> {
    let files: Vec<PackFile> = index
        .files
        .iter()
        .filter(|file| file.env.as_ref().and_then(|env| env.get("client")).map(String::as_str) != Some("unsupported"))
        .cloned()
        .collect();
    for file in &files {
        safe_join(profile_dir, &file.path)?;
        file.downloads.iter().try_for_each(|url| check_url(url))?;
    }

    let total = files.len().max(1);
    let semaphore = Arc::new(Semaphore::new(PARALLEL_DOWNLOADS));
    let completed = Arc::new(std::sync::atomic::AtomicUsize::new(0));
    let mut tasks = tokio::task::JoinSet::new();
    for file in files {
        let destination = safe_join(profile_dir, &file.path)?;
        let semaphore = semaphore.clone();
        let completed = completed.clone();
        let app = app.clone();
        tasks.spawn(async move {
            let _permit = semaphore.acquire_owned().await.map_err(|error| error.to_string())?;
            download_verified(&file, &destination).await?;
            let done = completed.fetch_add(1, std::sync::atomic::Ordering::SeqCst) + 1;
            emit(&app, "Pobieram mody", format!("{done}/{total} · {}", file.path), 8 + (done * 80 / total) as u32, false);
            Ok::<(), String>(())
        });
    }
    while let Some(result) = tasks.join_next().await {
        if let Err(error) = result.map_err(|error| error.to_string()).and_then(|inner| inner) {
            tasks.abort_all();
            return Err(error);
        }
    }

    emit(app, "Kopiuję konfigurację", "overrides", 92, false);
    for index in 0..archive.len() {
        let mut entry = archive.by_index(index).map_err(|error| error.to_string())?;
        let name = entry.name().to_string();
        let relative = name.strip_prefix("overrides/").or_else(|| name.strip_prefix("client-overrides/"));
        let Some(relative) = relative.filter(|relative| !relative.is_empty()) else { continue };
        let destination = safe_join(profile_dir, relative)?;
        if entry.is_dir() {
            std::fs::create_dir_all(&destination).map_err(|error| error.to_string())?;
            continue;
        }
        if let Some(parent) = destination.parent() {
            std::fs::create_dir_all(parent).map_err(|error| error.to_string())?;
        }
        let mut output = std::fs::File::create(&destination).map_err(|error| error.to_string())?;
        std::io::copy(&mut entry, &mut output).map_err(|error| error.to_string())?;
    }
    Ok(())
}

async fn download_verified(file: &PackFile, destination: &Path) -> Result<(), String> {
    let expected = file.hashes.get("sha1").map(|hash| hash.to_ascii_lowercase()).ok_or_else(|| format!("{}: brak sumy SHA-1.", file.path))?;
    let mut last_error = String::new();
    for url in &file.downloads {
        let response = match client().get(url).send().await.and_then(|response| response.error_for_status()) {
            Ok(response) => response,
            Err(error) => {
                last_error = error.to_string();
                continue;
            }
        };
        let bytes = response.bytes().await.map_err(|error| error.to_string())?;
        let actual: String = Sha1::digest(&bytes).iter().map(|byte| format!("{byte:02x}")).collect();
        if actual != expected {
            last_error = format!("{}: suma SHA-1 się nie zgadza.", file.path);
            continue;
        }
        if let Some(parent) = destination.parent() {
            std::fs::create_dir_all(parent).map_err(|error| error.to_string())?;
        }
        return std::fs::write(destination, &bytes).map_err(|error| error.to_string());
    }
    Err(format!("Nie udało się pobrać {}: {last_error}", file.path))
}

/// Joins `relative` onto `root`, rejecting absolute paths and `..` so a pack can
/// never write outside its profile folder.
fn safe_join(root: &Path, relative: &str) -> Result<PathBuf, String> {
    let relative = relative.replace('\\', "/");
    let path = Path::new(&relative);
    if relative.is_empty() || path.components().any(|component| !matches!(component, Component::Normal(_))) {
        return Err(format!("Paczka zawiera niebezpieczną ścieżkę: {relative}"));
    }
    Ok(root.join(path))
}

fn check_url(url: &str) -> Result<(), String> {
    let parsed = reqwest::Url::parse(url).map_err(|_| format!("Niepoprawny adres pobierania: {url}"))?;
    let host = parsed.host_str().unwrap_or_default();
    if parsed.scheme() != "https" || !ALLOWED_HOSTS.contains(&host) {
        return Err(format!("Paczka próbuje pobrać plik z niedozwolonego źródła: {host}"));
    }
    Ok(())
}

fn list_mods(mods_dir: &Path) -> Vec<crate::ModInfo> {
    let Ok(entries) = std::fs::read_dir(mods_dir) else { return Vec::new() };
    let mut mods: Vec<crate::ModInfo> = entries
        .flatten()
        .map(|entry| entry.path())
        .filter(|path| path.extension().is_some_and(|extension| extension == "jar"))
        .enumerate()
        .map(|(index, path)| {
            let stem = path.file_stem().map(|stem| stem.to_string_lossy().into_owned()).unwrap_or_default();
            crate::ModInfo {
                id: format!("pack-mod-{index}"),
                name: stem.replace('_', " "),
                version: "z paczki".into(),
                source: "Modpack".into(),
                enabled: true,
                path: Some(path.display().to_string()),
            }
        })
        .collect();
    mods.sort_by(|a, b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));
    mods
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_path_traversal() {
        let root = Path::new("C:/root");
        assert!(safe_join(root, "mods/a.jar").is_ok());
        assert!(safe_join(root, "../evil.jar").is_err());
        assert!(safe_join(root, "mods/../../evil.jar").is_err());
        assert!(safe_join(root, "/etc/passwd").is_err());
        assert!(safe_join(root, "C:/Windows/evil.dll").is_err());
        assert!(safe_join(root, "mods\\..\\..\\evil.jar").is_err());
    }

    #[test]
    fn only_allows_spec_hosts() {
        assert!(check_url("https://cdn.modrinth.com/data/x/y.jar").is_ok());
        assert!(check_url("http://cdn.modrinth.com/data/x/y.jar").is_err());
        assert!(check_url("https://evil.example.com/y.jar").is_err());
    }
}
