use serde::{Deserialize, Serialize};
use std::path::Path;

const API_BASE: &str = "https://api.modrinth.com/v2";

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ModrinthProject {
    pub project_id: String,
    pub slug: String,
    pub title: String,
    pub description: String,
    pub icon_url: Option<String>,
    pub downloads: u64,
    pub latest_version: Option<String>,
}

#[derive(Debug, Deserialize)]
struct SearchResponse {
    #[serde(default)]
    hits: Vec<SearchHit>,
}

#[derive(Debug, Deserialize)]
struct SearchHit {
    project_id: String,
    slug: String,
    title: String,
    #[serde(default)]
    description: String,
    #[serde(default)]
    icon_url: Option<String>,
    #[serde(default)]
    downloads: u64,
    #[serde(default)]
    latest_version: Option<String>,
}

#[derive(Debug, Deserialize)]
struct ModrinthVersion {
    version_number: String,
    #[serde(default)]
    game_versions: Vec<String>,
    #[serde(default)]
    loaders: Vec<String>,
    #[serde(default)]
    files: Vec<ModrinthFile>,
}

#[derive(Debug, Deserialize)]
struct ModrinthFile {
    filename: String,
    url: String,
    #[serde(default)]
    primary: bool,
}

fn client() -> reqwest::Client {
    reqwest::Client::builder()
        .user_agent("AstraLauncher/0.1.0")
        .build()
        .unwrap_or_else(|_| reqwest::Client::new())
}

pub async fn search(query: String, game_version: String, loader: String) -> Result<Vec<ModrinthProject>, String> {
    let mut facets = vec![vec!["project_type:mod".to_string()]];
    if !game_version.trim().is_empty() {
        facets.push(vec![format!("versions:{}", game_version.trim())]);
    }
    if !loader.eq_ignore_ascii_case("Vanilla") && !loader.trim().is_empty() {
        facets.push(vec![format!("categories:{}", loader.trim().to_lowercase())]);
    }

    let facets = serde_json::to_string(&facets).map_err(|error| error.to_string())?;
    let response = client()
        .get(format!("{API_BASE}/search"))
        .query(&[
            ("query", query.trim()),
            ("facets", facets.as_str()),
            ("limit", "20"),
        ])
        .send()
        .await
        .map_err(|error| format!("Nie udało się połączyć z Modrinth: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Modrinth zwrócił błąd: {error}"))?;

    let payload = response
        .json::<SearchResponse>()
        .await
        .map_err(|error| format!("Nieprawidłowa odpowiedź Modrinth: {error}"))?;

    Ok(payload
        .hits
        .into_iter()
        .map(|hit| ModrinthProject {
            project_id: hit.project_id,
            slug: hit.slug,
            title: hit.title,
            description: hit.description,
            icon_url: hit.icon_url,
            downloads: hit.downloads,
            latest_version: hit.latest_version,
        })
        .collect())
}

pub async fn install(
    profile_id: String,
    project_id: String,
    project_name: String,
    game_version: String,
    loader: String,
) -> Result<crate::ModInfo, String> {
    if project_id.is_empty()
        || !project_id
            .chars()
            .all(|character| character.is_ascii_alphanumeric() || character == '-' || character == '_')
    {
        return Err("Nieprawidłowy identyfikator projektu Modrinth.".into());
    }

    let game_versions = serde_json::to_string(&vec![game_version.trim()])
        .map_err(|error| error.to_string())?;
    let loaders = if loader.eq_ignore_ascii_case("Vanilla") {
        None
    } else {
        Some(serde_json::to_string(&vec![loader.trim().to_lowercase()]).map_err(|error| error.to_string())?)
    };

    let request = client()
        .get(format!("{API_BASE}/project/{project_id}/version"))
        .query(&[("game_versions", game_versions.as_str())]);
    let request = if let Some(loaders) = loaders.as_deref() {
        request.query(&[("loaders", loaders)])
    } else {
        request
    };
    let versions = request
        .send()
        .await
        .map_err(|error| format!("Nie udało się pobrać wersji moda z Modrinth: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Modrinth nie ma zgodnej wersji tego moda: {error}"))?
        .json::<Vec<ModrinthVersion>>()
        .await
        .map_err(|error| format!("Nieprawidłowa lista wersji moda: {error}"))?;

    let version = versions
        .into_iter()
        .find(|version| {
            version.game_versions.iter().any(|item| item == game_version.trim())
                && (loader.eq_ignore_ascii_case("Vanilla")
                    || version.loaders.iter().any(|item| item.eq_ignore_ascii_case(loader.trim())))
        })
        .ok_or_else(|| format!("Brak wersji moda zgodnej z Minecraft {} i loaderem {}.", game_version, loader))?;
    let file = version
        .files
        .iter()
        .find(|file| file.primary)
        .or_else(|| version.files.first())
        .ok_or_else(|| "Wybrana wersja moda nie zawiera pliku do pobrania.".to_string())?;

    let bytes = client()
        .get(&file.url)
        .send()
        .await
        .map_err(|error| format!("Nie udało się pobrać pliku moda: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Pobieranie moda zakończyło się błędem: {error}"))?
        .bytes()
        .await
        .map_err(|error| format!("Nie udało się odczytać pliku moda: {error}"))?;

    let filename = safe_filename(&file.filename);
    let mods_dir = crate::minecraft::default_game_root().join("profiles").join(&profile_id).join("mods");
    std::fs::create_dir_all(&mods_dir).map_err(|error| error.to_string())?;
    let destination = mods_dir.join(&filename);
    std::fs::write(&destination, &bytes).map_err(|error| format!("Nie udało się zapisać moda: {error}"))?;

    let mut state = crate::read_state()?;
    let profile = state
        .profiles
        .iter_mut()
        .find(|profile| profile.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu dla pobranego moda.".to_string())?;
    let imported = crate::ModInfo {
        id: format!(
            "mod-{}",
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .map(|duration| duration.as_millis())
                .unwrap_or_default()
        ),
        name: project_name,
        version: version.version_number,
        source: "Modrinth".into(),
        enabled: true,
        path: Some(destination.to_string_lossy().to_string()),
    };
    profile.mods.push(imported.clone());
    crate::write_state(&state)?;
    Ok(imported)
}

fn safe_filename(filename: &str) -> String {
    let candidate = Path::new(filename)
        .file_name()
        .and_then(|name| name.to_str())
        .unwrap_or("modrinth-mod.jar");
    let sanitized: String = candidate
        .chars()
        .map(|character| if character.is_ascii_alphanumeric() || ".-_()[] ".contains(character) { character } else { '_' })
        .collect();
    if sanitized.to_lowercase().ends_with(".jar") {
        sanitized
    } else {
        format!("{sanitized}.jar")
    }
}
