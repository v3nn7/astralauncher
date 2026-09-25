use serde::{Deserialize, Serialize};
use sha1::{Digest, Sha1};
use std::borrow::Cow;
use std::path::PathBuf;
use std::time::{Duration, SystemTime};

const BUILTIN_MOD: &[u8] = include_bytes!("../resources/astra-client-multiversion.jar");
const BUILTIN_ID: &str = "astra-client";
const BUILTIN_FILENAME: &str = "astra-client-multiversion.jar";
pub const BUILTIN_VERSION: &str = "0.5.1";

/// Wydania wbudowanego moda trzymamy na GitHubie — launcher sam sprawdza
/// `releases/latest` i podmienia plik na nowszy.
pub const UPDATE_REPO: &str = "v3nn7/astrabuiltin";
const UPDATE_ASSET: &str = "astra-client-multiversion.jar";
const UPDATE_API: &str = "https://api.github.com/repos";
const UPDATE_CHECK_INTERVAL_SECS: u64 = 30 * 60;

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct BuiltinUpdateInfo {
    pub current_version: String,
    pub latest_version: String,
    pub update_available: bool,
    pub source: String,
    pub tag: Option<String>,
    pub download_url: Option<String>,
    pub notes: Option<String>,
    pub size: Option<u64>,
}

#[derive(Debug, Deserialize)]
struct GithubRelease {
    tag_name: String,
    #[serde(default)]
    name: Option<String>,
    #[serde(default)]
    body: Option<String>,
    #[serde(default)]
    assets: Vec<GithubAsset>,
}

#[derive(Debug, Deserialize)]
struct GithubAsset {
    name: String,
    browser_download_url: String,
    #[serde(default)]
    size: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct RemoteModMeta {
    version: String,
    tag: String,
    url: String,
    size: u64,
    #[serde(default)]
    sha1: String,
}

fn mods_dir_for(profile_id: &str) -> std::path::PathBuf {
    crate::minecraft::default_game_root()
        .join("profiles")
        .join(profile_id)
        .join("mods")
}

fn launcher_dir() -> PathBuf {
    dirs::data_dir()
        .unwrap_or_else(|| std::env::current_dir().unwrap_or_else(|_| PathBuf::from(".")))
        .join("AstraLauncher")
}

fn remote_dir() -> PathBuf {
    launcher_dir().join("mods")
}

fn remote_jar_path() -> PathBuf {
    remote_dir().join(BUILTIN_FILENAME)
}

fn remote_meta_path() -> PathBuf {
    remote_dir().join("astra-client-multiversion.json")
}

fn update_stamp_path() -> PathBuf {
    remote_dir().join("astra-client-last-check")
}

fn sha1_hex(bytes: &[u8]) -> String {
    let mut hasher = Sha1::new();
    hasher.update(bytes);
    hasher.finalize().iter().map(|byte| format!("{byte:02x}")).collect()
}

fn load_remote_meta() -> Option<RemoteModMeta> {
    let bytes = std::fs::read(remote_meta_path()).ok()?;
    serde_json::from_slice(&bytes).ok()
}

/// Bajty wbudowanego moda: nowsza kopia z GitHuba, a gdy jej nie ma —
/// wersja zaszyta w instalatorze (tryb offline).
pub fn effective_jar() -> (Cow<'static, [u8]>, String) {
    if let Some(bytes) = remote_jar_bytes() {
        let version = load_remote_meta()
            .map(|meta| meta.version)
            .unwrap_or_else(|| BUILTIN_VERSION.to_string());
        return (Cow::Owned(bytes), version);
    }
    (Cow::Borrowed(BUILTIN_MOD), BUILTIN_VERSION.to_string())
}

fn remote_jar_bytes() -> Option<Vec<u8>> {
    let meta = load_remote_meta()?;
    // A cached GitHub copy only wins when it is newer than the jar shipped in
    // this installer; otherwise a fresh launcher build would keep running an
    // older mod left over in the cache.
    if !is_newer(&meta.version, BUILTIN_VERSION) {
        return None;
    }
    let bytes = std::fs::read(remote_jar_path()).ok()?;
    if bytes.len() < 4 || &bytes[..2] != b"PK" {
        return None;
    }
    if meta.size != 0 && bytes.len() as u64 != meta.size {
        return None;
    }
    if !meta.sha1.is_empty() && sha1_hex(&bytes) != meta.sha1 {
        return None;
    }
    Some(bytes)
}

pub fn local_version() -> String {
    load_remote_meta()
        .filter(|_| remote_jar_bytes().is_some())
        .map(|meta| meta.version)
        .unwrap_or_else(|| BUILTIN_VERSION.to_string())
}

pub fn local_source() -> &'static str {
    if remote_jar_bytes().is_some() { "GitHub" } else { "Wbudowany" }
}

fn version_parts(value: &str) -> Vec<u32> {
    value
        .split(|character: char| !character.is_ascii_digit())
        .filter(|part| !part.is_empty())
        .map(|part| part.parse::<u32>().unwrap_or(0))
        .collect()
}

fn is_newer(latest: &str, current: &str) -> bool {
    let mut latest_parts = version_parts(latest);
    let mut current_parts = version_parts(current);
    let length = latest_parts.len().max(current_parts.len());
    latest_parts.resize(length, 0);
    current_parts.resize(length, 0);
    latest_parts > current_parts
}

fn client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .user_agent(format!("AstraLauncher/{BUILTIN_VERSION} (+https://github.com/{UPDATE_REPO})"))
        .build()
        .map_err(|error| format!("Nie udało się utworzyć klienta HTTP: {error}"))
}

pub async fn check_update() -> Result<BuiltinUpdateInfo, String> {
    let response = client()?
        .get(format!("{UPDATE_API}/{UPDATE_REPO}/releases/latest"))
        .send()
        .await
        .map_err(|error| format!("Nie udało się połączyć z GitHubem: {error}"))?;
    if !response.status().is_success() {
        return Err(format!("GitHub zwrócił HTTP {} dla wydania {UPDATE_REPO}.", response.status()));
    }
    let release: GithubRelease = response
        .json()
        .await
        .map_err(|error| format!("Nieprawidłowa odpowiedź GitHuba: {error}"))?;

    let asset = release
        .assets
        .iter()
        .find(|asset| asset.name == UPDATE_ASSET)
        .or_else(|| release.assets.iter().find(|asset| asset.name.to_lowercase().ends_with(".jar")));

    let latest_version = release.tag_name.trim_start_matches('v').to_string();
    let current_version = local_version();

    Ok(BuiltinUpdateInfo {
        update_available: is_newer(&latest_version, &current_version),
        current_version,
        latest_version,
        source: local_source().into(),
        tag: Some(release.tag_name),
        download_url: asset.map(|asset| asset.browser_download_url.clone()),
        notes: release.name.or(release.body).map(|notes| notes.trim().to_string()),
        size: asset.map(|asset| asset.size),
    })
}

pub async fn download_update() -> Result<BuiltinUpdateInfo, String> {
    let info = check_update().await?;
    let Some(url) = info.download_url.clone() else {
        return Err(format!("Wydanie {} nie ma pliku {UPDATE_ASSET}.", info.latest_version));
    };

    let bytes = client()?
        .get(&url)
        .send()
        .await
        .map_err(|error| format!("Nie udało się pobrać moda z GitHuba: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Pobieranie moda z GitHuba nie powiodło się: {error}"))?
        .bytes()
        .await
        .map_err(|error| format!("Nie udało się odczytać pobranego moda: {error}"))?;

    if bytes.len() < 4 || &bytes[..2] != b"PK" {
        return Err("Pobrany plik nie jest archiwum .jar.".into());
    }
    if let Some(size) = info.size {
        if size != 0 && bytes.len() as u64 != size {
            return Err("Rozmiar pobranego moda nie zgadza się z rozmiarem wydania.".into());
        }
    }

    let directory = remote_dir();
    std::fs::create_dir_all(&directory).map_err(|error| error.to_string())?;
    let temporary = remote_jar_path().with_extension("jar.tmp");
    std::fs::write(&temporary, &bytes).map_err(|error| format!("Nie udało się zapisać moda: {error}"))?;
    std::fs::rename(&temporary, remote_jar_path()).map_err(|error| format!("Nie udało się podmienić moda: {error}"))?;

    let meta = RemoteModMeta {
        version: info.latest_version.clone(),
        tag: info.tag.clone().unwrap_or_else(|| format!("v{}", info.latest_version)),
        url,
        size: bytes.len() as u64,
        sha1: sha1_hex(&bytes),
    };
    let encoded = serde_json::to_vec_pretty(&meta).map_err(|error| error.to_string())?;
    std::fs::write(remote_meta_path(), encoded).map_err(|error| error.to_string())?;

    Ok(BuiltinUpdateInfo {
        current_version: info.latest_version.clone(),
        update_available: false,
        source: "GitHub".into(),
        ..info
    })
}

fn should_auto_check() -> bool {
    let fresh = std::fs::metadata(update_stamp_path())
        .and_then(|meta| meta.modified())
        .ok()
        .and_then(|time| time.elapsed().ok())
        .map(|age| age < Duration::from_secs(UPDATE_CHECK_INTERVAL_SECS))
        .unwrap_or(false);
    !fresh
}

fn mark_auto_check() {
    let _ = std::fs::create_dir_all(remote_dir());
    let stamp = SystemTime::now()
        .duration_since(SystemTime::UNIX_EPOCH)
        .map(|duration| duration.as_secs().to_string())
        .unwrap_or_default();
    let _ = std::fs::write(update_stamp_path(), stamp);
}

/// Sprawdza GitHub i (jeśli jest nowsza wersja) pobiera ją oraz instaluje
/// we wszystkich profilach. Uruchamiane w tle przy starcie launchera.
pub async fn auto_update() -> Result<Option<BuiltinUpdateInfo>, String> {
    if !should_auto_check() {
        return Ok(None);
    }
    let info = check_update().await?;
    mark_auto_check();
    if !info.update_available || info.download_url.is_none() {
        return Ok(None);
    }
    let downloaded = download_update().await?;
    let _ = ensure_installed_for_all();
    Ok(Some(downloaded))
}

pub fn reset_to_embedded() -> Result<(), String> {
    let _ = std::fs::remove_file(remote_jar_path());
    let _ = std::fs::remove_file(remote_meta_path());
    ensure_installed_for_all()?;
    Ok(())
}

fn is_disabled_in_state(profile_id: &str) -> bool {
    crate::read_state()
        .ok()
        .and_then(|state| {
            state
                .profiles
                .iter()
                .find(|p| p.id == profile_id)
                .and_then(|p| p.mods.iter().find(|m| m.id == BUILTIN_ID))
                .map(|m| !m.enabled)
        })
        .unwrap_or(false)
}

pub fn ensure_installed(profile_id: &str, version: &str, loader: &str) -> Result<bool, String> {
    let Some(family) = version_family(version) else {
        return Ok(false);
    };
    if !loader.eq_ignore_ascii_case("Fabric") {
        return Ok(false);
    }

    // Szanuj jawne wyłączenie wbudowanego moda przez użytkownika.
    if is_disabled_in_state(profile_id) {
        let mods_dir = mods_dir_for(profile_id);
        let destination = mods_dir.join(BUILTIN_FILENAME);
        let disabled = mods_dir.join(format!("{BUILTIN_FILENAME}.disabled"));
        // Wyłączony mod nie może leżeć jako aktywny .jar — przenieś do .disabled.
        if destination.is_file() {
            let _ = std::fs::rename(&destination, &disabled);
            if destination.is_file() {
                let _ = std::fs::remove_file(&destination);
            }
        }
        // Odśwież ścieżkę w stanie na wariant .disabled, żeby UI pokazywał spójnie.
        if let Ok(mut state) = crate::read_state() {
            let (_, current_version) = effective_jar();
            let source = local_source().to_string();
            if let Some(profile) = state.profiles.iter_mut().find(|p| p.id == profile_id) {
                if let Some(existing) = profile.mods.iter_mut().find(|item| item.id == BUILTIN_ID) {
                    existing.name = "Astra Client".into();
                    existing.version = format!("{current_version} • {family} • {version}");
                    existing.source = source;
                    existing.enabled = false;
                    existing.path = Some(disabled.to_string_lossy().to_string());
                    let _ = crate::write_state(&state);
                }
            }
        }
        return Ok(false);
    }

    let (jar, current_version) = effective_jar();
    let source = local_source().to_string();
    let mods_dir = mods_dir_for(profile_id);
    std::fs::create_dir_all(&mods_dir).map_err(|error| error.to_string())?;
    let destination = mods_dir.join(BUILTIN_FILENAME);
    let disabled = mods_dir.join(format!("{BUILTIN_FILENAME}.disabled"));
    // Jeśli wcześniej był wyłączony plikiem, przywróć go przed porównaniem bajtów.
    if !destination.is_file() && disabled.is_file() {
        let _ = std::fs::rename(&disabled, &destination);
    }
    // Usuń zaległą kopię .disabled po włączeniu.
    if destination.is_file() && disabled.is_file() {
        let _ = std::fs::remove_file(&disabled);
    }
    let needs_write = std::fs::read(&destination)
        .map(|bytes| bytes.as_slice() != jar.as_ref())
        .unwrap_or(true);
    if needs_write {
        std::fs::write(&destination, jar.as_ref())
            .map_err(|error| format!("Nie udało się zainstalować wbudowanego moda Astry: {error}"))?;
        // Po zapisie usuń kopię .disabled, żeby nie było duplikatu.
        let _ = std::fs::remove_file(&disabled);
    }

    let mut state = crate::read_state()?;
    let profile = state
        .profiles
        .iter_mut()
        .find(|profile| profile.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu dla wbudowanego moda Astry.".to_string())?;
    let path = destination.to_string_lossy().to_string();
    if let Some(existing) = profile.mods.iter_mut().find(|item| item.id == BUILTIN_ID) {
        // Nie nadpisuj enabled=true, jeśli użytkownik go wyłączył między odczytami.
        let keep_enabled = existing.enabled;
        existing.name = "Astra Client".into();
        existing.version = format!("{current_version} • {family} • {version}");
        existing.source = source;
        existing.enabled = keep_enabled;
        existing.path = Some(if keep_enabled {
            path
        } else {
            disabled.to_string_lossy().to_string()
        });
    } else {
        profile.mods.push(crate::ModInfo {
            id: BUILTIN_ID.into(),
            name: "Astra Client".into(),
            version: format!("{current_version} • {family} • {version}"),
            source,
            enabled: true,
            path: Some(path),
        });
    }
    crate::write_state(&state)?;
    Ok(true)
}

/// Natychmiastowa synchronizacja pliku wbudowanego moda po przełączeniu w UI,
/// bez czekania na następny launch.
pub fn sync_builtin_file_state(profile_id: &str) -> Result<(), String> {
    let state = crate::read_state()?;
    let profile = state
        .profiles
        .iter()
        .find(|p| p.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu.".to_string())?;
    let enabled = profile
        .mods
        .iter()
        .find(|m| m.id == BUILTIN_ID)
        .map(|m| m.enabled)
        .unwrap_or(true);

    let mods_dir = mods_dir_for(profile_id);
    std::fs::create_dir_all(&mods_dir).map_err(|e| e.to_string())?;
    let destination = mods_dir.join(BUILTIN_FILENAME);
    let disabled = mods_dir.join(format!("{BUILTIN_FILENAME}.disabled"));

    if !enabled {
        if destination.is_file() {
            if std::fs::rename(&destination, &disabled).is_err() {
                let _ = std::fs::remove_file(&destination);
            }
        }
    } else if profile.loader.eq_ignore_ascii_case("Fabric")
        && version_family(&profile.version).is_some()
    {
        if !destination.is_file() && disabled.is_file() {
            let _ = std::fs::rename(&disabled, &destination);
        }
        if !destination.is_file() {
            std::fs::write(&destination, BUILTIN_MOD)
                .map_err(|e| format!("Nie udało się przywrócić wbudowanego moda: {e}"))?;
            let _ = std::fs::remove_file(&disabled);
        }
    }
    Ok(())
}

/// Synchronizuje flagi enabled wszystkich modów profilu z plikami na dysku.
/// Wyłączony = `.jar.disabled`, włączony = `.jar`. Dzięki temu przełącznik
/// w launcherze realnie wpływa na to, co ładuje Fabric.
pub fn sync_profile_mods_enabled(profile_id: &str) -> Result<(), String> {
    let state = crate::read_state()?;
    let Some(profile) = state.profiles.iter().find(|p| p.id == profile_id) else {
        return Ok(());
    };
    let mods_dir = mods_dir_for(profile_id);
    if !mods_dir.is_dir() {
        return Ok(());
    }

    for entry in &profile.mods {
        if entry.id == BUILTIN_ID {
            continue;
        }
        let Some(raw) = entry.path.as_deref() else {
            continue;
        };
        let stored = std::path::PathBuf::from(raw);
        let enabled_path = {
            let t = stored.to_string_lossy().to_string();
            if t.ends_with(".disabled") {
                std::path::PathBuf::from(t.trim_end_matches(".disabled"))
            } else {
                stored.clone()
            }
        };
        let disabled_path =
            std::path::PathBuf::from(format!("{}.disabled", enabled_path.to_string_lossy()));

        // Znajdź plik także, gdy ścieżka w stanie jest lekko nieaktualna.
        let resolve = |p: &std::path::PathBuf| -> Option<std::path::PathBuf> {
            if p.is_file() {
                return Some(p.clone());
            }
            if let Some(name) = p.file_name() {
                let local = mods_dir.join(name);
                if local.is_file() {
                    return Some(local);
                }
            }
            None
        };

        if entry.enabled {
            if let Some(from) = resolve(&disabled_path) {
                if from != enabled_path {
                    let _ = std::fs::create_dir_all(enabled_path.parent().unwrap_or(&mods_dir));
                    if std::fs::rename(&from, &enabled_path).is_err() {
                        if std::fs::copy(&from, &enabled_path).is_ok() {
                            let _ = std::fs::remove_file(&from);
                        }
                    }
                }
            }
        } else {
            if let Some(from) = resolve(&enabled_path) {
                let target = if from == enabled_path {
                    disabled_path.clone()
                } else {
                    let name = from
                        .file_name()
                        .map(|n| n.to_string_lossy().to_string())
                        .unwrap_or_else(|| "mod.jar".into());
                    from.with_file_name(format!("{name}.disabled"))
                };
                if from != target && std::fs::rename(&from, &target).is_err() {
                    if std::fs::copy(&from, &target).is_ok() {
                        let _ = std::fs::remove_file(&from);
                    }
                }
            }
        }
    }
    Ok(())
}

pub fn ensure_installed_for_all() -> Result<Vec<String>, String> {
    let profiles = crate::read_state()?.profiles;
    let mut installed = Vec::new();
    for profile in profiles {
        if ensure_installed(&profile.id, &profile.version, &profile.loader)? {
            installed.push(profile.name);
        }
    }
    Ok(installed)
}

fn version_family(version: &str) -> Option<&'static str> {
    let version = version.trim();
    if version.starts_with("1.20") {
        Some("1.20.x")
    } else if version.starts_with("1.21") {
        Some("1.21.x")
    } else if version.starts_with("26.") {
        Some("26.x")
    } else {
        None
    }
}
