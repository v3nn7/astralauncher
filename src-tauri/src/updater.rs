use serde::{Deserialize, Serialize};
use std::process::Command;
use std::time::Duration;

const UPDATE_REPO: &str = "v3nn7/astralauncher";
const UPDATE_API: &str = "https://api.github.com/repos";
pub const CURRENT_VERSION: &str = env!("CARGO_PKG_VERSION");

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct LauncherUpdateInfo {
    pub current_version: String,
    pub latest_version: String,
    pub update_available: bool,
    pub tag: String,
    pub download_url: Option<String>,
    pub asset_name: Option<String>,
    pub release_url: String,
    pub notes: Option<String>,
    pub size: Option<u64>,
}

#[derive(Debug, Deserialize)]
struct GithubRelease {
    tag_name: String,
    html_url: String,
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

fn client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .timeout(Duration::from_secs(15))
        .user_agent(format!("AstraLauncher/{CURRENT_VERSION}"))
        .build()
        .map_err(|error| format!("Nie udało się utworzyć klienta HTTP: {error}"))
}

fn normalize_version(raw: &str) -> String {
    raw.trim().trim_start_matches(['v', 'V']).to_string()
}

fn parse_version(raw: &str) -> Vec<u64> {
    normalize_version(raw)
        .split(['.', '-', '+'])
        .filter_map(|part| part.parse::<u64>().ok())
        .take(3)
        .collect()
}

fn is_newer(latest: &str, current: &str) -> bool {
    let a = parse_version(latest);
    let b = parse_version(current);
    for idx in 0..3 {
        let av = a.get(idx).copied().unwrap_or(0);
        let bv = b.get(idx).copied().unwrap_or(0);
        if av != bv {
            return av > bv;
        }
    }
    false
}

fn pick_installer(assets: &[GithubAsset]) -> Option<&GithubAsset> {
    assets
        .iter()
        .find(|a| a.name.to_lowercase().ends_with("-setup.exe"))
        .or_else(|| assets.iter().find(|a| a.name.to_lowercase().ends_with(".msi")))
        .or_else(|| assets.iter().find(|a| a.name.to_lowercase().ends_with(".exe")))
}

pub async fn check_update() -> Result<LauncherUpdateInfo, String> {
    let url = format!("{UPDATE_API}/{UPDATE_REPO}/releases/latest");
    let release: GithubRelease = client()?
        .get(&url)
        .header("Accept", "application/vnd.github+json")
        .send()
        .await
        .map_err(|error| format!("Nie udało się sprawdzić aktualizacji na GitHubie: {error}"))?
        .error_for_status()
        .map_err(|error| format!("GitHub Releases zwrócił błąd: {error}"))?
        .json()
        .await
        .map_err(|error| format!("Nie udało się odczytać informacji o wydaniu: {error}"))?;

    let latest_version = normalize_version(&release.tag_name);
    let update_available = is_newer(&latest_version, CURRENT_VERSION);
    let asset = pick_installer(&release.assets);

    Ok(LauncherUpdateInfo {
        current_version: CURRENT_VERSION.to_string(),
        latest_version,
        update_available,
        tag: release.tag_name,
        download_url: asset.map(|item| item.browser_download_url.clone()),
        asset_name: asset.map(|item| item.name.clone()),
        release_url: release.html_url,
        notes: release.body,
        size: asset.map(|item| item.size),
    })
}

pub async fn download_and_launch_installer() -> Result<String, String> {
    let info = check_update().await?;
    let url = info
        .download_url
        .ok_or_else(|| "Najnowsze wydanie nie zawiera instalatora Windows.".to_string())?;
    let file_name = info
        .asset_name
        .unwrap_or_else(|| format!("AstraLauncher-{}-setup.exe", info.latest_version));

    let bytes = client()?
        .get(&url)
        .send()
        .await
        .map_err(|error| format!("Nie udało się pobrać instalatora: {error}"))?
        .error_for_status()
        .map_err(|error| format!("Pobieranie instalatora nie powiodło się: {error}"))?
        .bytes()
        .await
        .map_err(|error| format!("Nie udało się odczytać pobranego pliku: {error}"))?;

    let target = std::env::temp_dir().join(&file_name);
    std::fs::write(&target, &bytes)
        .map_err(|error| format!("Nie udało się zapisać instalatora: {error}"))?;

    #[cfg(target_os = "windows")]
    {
        if file_name.to_lowercase().ends_with(".msi") {
            Command::new("msiexec")
                .args(["/i", &target.to_string_lossy()])
                .spawn()
                .map_err(|error| format!("Nie udało się uruchomić instalatora MSI: {error}"))?;
        } else {
            Command::new(&target)
                .spawn()
                .map_err(|error| format!("Nie udało się uruchomić instalatora: {error}"))?;
        }
    }

    Ok(format!("Pobrano i uruchomiono {file_name}."))
}
