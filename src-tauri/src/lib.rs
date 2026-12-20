mod auth;
mod builtin_mod;
mod java;
mod minecraft;
mod modrinth;
mod modpack;
mod updater;

use auth::{DeviceCodeInfo, MinecraftSession};
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use tauri::{AppHandle, Emitter};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ModInfo {
    pub id: String,
    pub name: String,
    pub version: String,
    pub source: String,
    pub enabled: bool,
    #[serde(default)]
    pub path: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Profile {
    pub id: String,
    pub name: String,
    pub version: String,
    pub loader: String,
    pub last_played: String,
    pub color: String,
    pub mods: Vec<ModInfo>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Preferences {
    pub close_to_tray: bool,
    pub auto_update: bool,
    pub animations: bool,
    pub java_path: String,
    pub memory: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LauncherState {
    pub username: String,
    pub uuid: String,
    #[serde(default)]
    pub skin_url: Option<String>,
    pub authenticated: bool,
    pub account_id: Option<String>,
    pub active_profile_id: String,
    pub profiles: Vec<Profile>,
    pub preferences: Preferences,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct AuthenticatedUser {
    pub username: String,
    pub uuid: String,
    pub skin_url: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
pub struct LaunchResult {
    pub status: String,
    pub message: String,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AddModInput {
    pub name: String,
    pub version: String,
    pub source: String,
    #[serde(default)]
    pub path: Option<String>,
}

fn state_path() -> PathBuf {
    dirs::data_dir()
        .unwrap_or_else(|| std::env::current_dir().unwrap_or_else(|_| PathBuf::from(".")))
        .join("AstraLauncher")
        .join("state.json")
}

fn default_state() -> LauncherState {
    LauncherState {
        username: "Gracz".into(),
        uuid: String::new(),
        skin_url: None,
        authenticated: false,
        account_id: None,
        active_profile_id: "survival".into(),
        profiles: vec![Profile {
            id: "survival".into(),
            name: "Survival+ Essentials".into(),
            version: "1.21.11".into(),
            loader: "Fabric".into(),
            last_played: "Nigdy".into(),
            color: "#9b8cff".into(),
            mods: Vec::new(),
        }],
        preferences: Preferences {
            close_to_tray: true,
            auto_update: true,
            animations: true,
            java_path: "Automatycznie wykrywana Java 21".into(),
            memory: 6144,
        },
    }
}

fn read_state() -> Result<LauncherState, String> {
    let path = state_path();
    let bytes = match std::fs::read(&path) {
        Ok(bytes) => bytes,
        Err(error) if error.kind() == std::io::ErrorKind::NotFound => return Ok(default_state()),
        Err(error) => return Err(format!("Nie udało się odczytać stanu launchera: {error}")),
    };

    let mut state: LauncherState = serde_json::from_slice(&bytes)
        .map_err(|error| format!("Uszkodzony plik stanu launchera: {error}"))?;
    if !state.authenticated && (state.username == "Alex" || state.uuid == "local-demo-user") {
        state.username = "Gracz".into();
        state.uuid.clear();
        state.skin_url = None;
    }
    Ok(state)
}

fn write_state(state: &LauncherState) -> Result<(), String> {
    let path = state_path();
    let parent = path
        .parent()
        .ok_or_else(|| "Brak katalogu danych launchera.".to_string())?;
    std::fs::create_dir_all(parent).map_err(|error| error.to_string())?;
    let bytes = serde_json::to_vec_pretty(state).map_err(|error| error.to_string())?;
    std::fs::write(path, bytes).map_err(|error| error.to_string())
}

fn sync_profile_mods_from_disk(profile: &mut Profile) -> bool {
    let mods_dir = minecraft::default_game_root()
        .join("profiles")
        .join(&profile.id)
        .join("mods");
    let Ok(entries) = std::fs::read_dir(&mods_dir) else {
        return false;
    };

    let mut changed = false;
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_file() {
            continue;
        }
        let file_name = entry.file_name().to_string_lossy().to_string();
        let lower = file_name.to_lowercase();
        let (base_name, enabled) = if lower.ends_with(".jar.disabled") {
            (&file_name[..file_name.len() - ".disabled".len()], false)
        } else if lower.ends_with(".jar") {
            (file_name.as_str(), true)
        } else {
            continue;
        };

        let base_lower = base_name.to_lowercase();
        let already_present = profile.mods.iter().any(|existing| {
            if let Some(existing_path) = &existing.path {
                if let Some(existing_name) = PathBuf::from(existing_path).file_name() {
                    let en = existing_name.to_string_lossy().to_lowercase();
                    let en_base = en.strip_suffix(".disabled").unwrap_or(&en);
                    if en_base == base_lower {
                        return true;
                    }
                }
            }
            if base_lower.starts_with("astra-client") && existing.id == "astra-client" {
                return true;
            }
            false
        });

        if already_present {
            continue;
        }

        let stem = base_name.strip_suffix(".jar").unwrap_or(base_name);
        let (id, name, version, source) = if base_lower.starts_with("astra-client") {
            (
                "astra-client".to_string(),
                "Astra Client".to_string(),
                builtin_mod::BUILTIN_VERSION.to_string(),
                "Wbudowany".to_string(),
            )
        } else if base_lower.starts_with("fabric-api-") {
            (
                "fabric-api".to_string(),
                "Fabric API".to_string(),
                stem.trim_start_matches("fabric-api-").to_string(),
                "Modrinth".to_string(),
            )
        } else {
            (
                stem.to_lowercase(),
                stem.replace(['-', '_'], " "),
                "-".to_string(),
                "Lokalny".to_string(),
            )
        };

        profile.mods.push(ModInfo {
            id,
            name,
            version,
            source,
            enabled,
            path: Some(path.to_string_lossy().to_string()),
        });
        changed = true;
    }
    changed
}

#[tauri::command]
fn get_launcher_state() -> Result<LauncherState, String> {
    let mut state = read_state()?;
    let mut changed = false;
    for profile in &mut state.profiles {
        if sync_profile_mods_from_disk(profile) {
            changed = true;
        }
    }
    if changed {
        let _ = write_state(&state);
    }
    Ok(state)
}

#[tauri::command]
fn save_launcher_state(state: LauncherState) -> Result<(), String> {
    write_state(&state)
}

#[tauri::command]
async fn login_with_microsoft(app: AppHandle) -> Result<AuthenticatedUser, String> {
    let (sender, mut receiver) = tokio::sync::mpsc::unbounded_channel::<DeviceCodeInfo>();
    let task = tauri::async_runtime::spawn(auth::authenticate_account(Some(sender)));

    while let Some(device_code) = receiver.recv().await {
        app.emit("auth-device-code", device_code)
            .map_err(|error| format!("Nie udało się przekazać kodu logowania do UI: {error}"))?;
    }

    let session: MinecraftSession = task
        .await
        .map_err(|error| format!("Proces logowania został przerwany: {error}"))??;

    let user = AuthenticatedUser {
        username: session.profile.name.clone(),
        uuid: session.profile.id.clone(),
        skin_url: session.profile.skin_url(),
    };

    let mut state = read_state()?;
    state.username = user.username.clone();
    state.uuid = user.uuid.clone();
    state.skin_url = user.skin_url.clone();
    state.account_id = Some(user.uuid.clone());
    state.authenticated = true;
    write_state(&state)?;
    Ok(user)
}

#[tauri::command]
async fn restore_microsoft_session() -> Result<Option<AuthenticatedUser>, String> {
    let state = read_state()?;
    let Some(account_id) = state.account_id.as_deref() else {
        return Ok(None);
    };

    let session = match auth::try_auto_login(account_id).await {
        Ok(session) => session,
        Err(error) => {
            let mut expired_state = state;
            expired_state.authenticated = false;
            expired_state.account_id = None;
            write_state(&expired_state)?;
            return Err(error);
        }
    };

    let user = AuthenticatedUser {
        username: session.profile.name.clone(),
        uuid: session.profile.id.clone(),
        skin_url: session.profile.skin_url(),
    };
    let mut refreshed_state = state;
    refreshed_state.username = user.username.clone();
    refreshed_state.uuid = user.uuid.clone();
    refreshed_state.skin_url = user.skin_url.clone();
    refreshed_state.account_id = Some(user.uuid.clone());
    refreshed_state.authenticated = true;
    write_state(&refreshed_state)?;
    Ok(Some(user))
}

#[tauri::command]
async fn get_minecraft_versions() -> Result<Vec<String>, String> {
    // Manifest trzymamy w cache (%APPDATA%\AstraLauncher\game), więc lista
    // wersji wczytuje się natychmiast i działa też offline.
    let (manifest, _from_cache) = minecraft::VersionManager::new().fetch_manifest_cached().await?;
    Ok(manifest
        .versions
        .into_iter()
        .filter(|version| version.kind == "release")
        .take(40)
        .map(|version| version.id)
        .collect())
}

#[tauri::command]
async fn search_modrinth(query: String, game_version: String, loader: String) -> Result<Vec<modrinth::ModrinthProject>, String> {
    modrinth::search(query, game_version, loader).await
}

#[tauri::command]
async fn install_modrinth_mod(
    profile_id: String,
    project_id: String,
    project_name: String,
    game_version: String,
    loader: String,
) -> Result<ModInfo, String> {
    modrinth::install(profile_id, project_id, project_name, game_version, loader).await
}

#[tauri::command]
fn logout_microsoft() -> Result<(), String> {
    let mut state = read_state()?;
    if let Some(account_id) = state.account_id.take() {
        auth::delete_saved_tokens(&account_id);
    }
    state.authenticated = false;
    state.username = "Gracz".into();
    state.uuid.clear();
    state.skin_url = None;
    write_state(&state)
}

#[tauri::command]
async fn add_mod(profile_id: String, mod_info: AddModInput) -> Result<(), String> {
    let mut state = read_state()?;
    let profile = state
        .profiles
        .iter_mut()
        .find(|profile| profile.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu dla nowego moda.".to_string())?;

    profile.mods.push(ModInfo {
        id: format!("mod-{}", profile.mods.len() + 1),
        name: mod_info.name,
        version: mod_info.version,
        source: mod_info.source,
        enabled: true,
        path: mod_info.path,
    });
    write_state(&state)
}

#[tauri::command]
fn import_mod(profile_id: String, path: String) -> Result<ModInfo, String> {
    let source_path = PathBuf::from(&path);
    if !source_path.is_file() {
        return Err("Wybrany plik moda nie istnieje.".into());
    }
    let is_jar = source_path
        .extension()
        .and_then(|extension| extension.to_str())
        .map(|extension| extension.eq_ignore_ascii_case("jar"))
        .unwrap_or(false);
    if !is_jar {
        return Err("Można dodawać wyłącznie pliki .jar.".into());
    }

    let file_name = source_path
        .file_name()
        .ok_or_else(|| "Nieprawidłowa nazwa pliku moda.".to_string())?
        .to_string_lossy()
        .to_string();
    let mut state = read_state()?;
    let profile = state
        .profiles
        .iter_mut()
        .find(|profile| profile.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu dla moda.".to_string())?;
    let mods_dir = minecraft::default_game_root().join("profiles").join(&profile_id).join("mods");
    std::fs::create_dir_all(&mods_dir).map_err(|error| error.to_string())?;
    let destination = mods_dir.join(&file_name);
    std::fs::copy(&source_path, &destination)
        .map_err(|error| format!("Nie udało się skopiować moda: {error}"))?;

    let name = source_path
        .file_stem()
        .map(|stem| stem.to_string_lossy().replace('_', " "))
        .unwrap_or_else(|| file_name.clone());
    let imported = ModInfo {
        id: format!(
            "mod-{}",
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .map(|duration| duration.as_millis())
                .unwrap_or_default()
        ),
        name,
        version: "Lokalny plik".into(),
        source: "Lokalny plik".into(),
        enabled: true,
        path: Some(destination.to_string_lossy().to_string()),
    };
    profile.mods.push(imported.clone());
    write_state(&state)?;
    Ok(imported)
}

fn mods_dir_for_profile(profile_id: &str) -> PathBuf {
    minecraft::default_game_root()
        .join("profiles")
        .join(profile_id)
        .join("mods")
}

fn enabled_path_for(stored: &std::path::Path) -> PathBuf {
    let text = stored.to_string_lossy();
    if text.ends_with(".disabled") {
        PathBuf::from(text.trim_end_matches(".disabled"))
    } else {
        stored.to_path_buf()
    }
}

fn disabled_path_for(enabled: &std::path::Path) -> PathBuf {
    let text = enabled.to_string_lossy().to_string();
    if text.ends_with(".disabled") {
        enabled.to_path_buf()
    } else {
        PathBuf::from(format!("{text}.disabled"))
    }
}

fn delete_mod_files(stored_path: Option<&str>, mods_dir: &std::path::Path) {
    let mut candidates: Vec<PathBuf> = Vec::new();
    if let Some(raw) = stored_path {
        let stored = PathBuf::from(raw);
        let enabled = enabled_path_for(&stored);
        let disabled = disabled_path_for(&enabled);
        candidates.push(stored);
        candidates.push(enabled);
        candidates.push(disabled);
        if let Some(name) = PathBuf::from(raw)
            .file_name()
            .map(|name| name.to_string_lossy().to_string())
        {
            let clean = name.trim_end_matches(".disabled").to_string();
            candidates.push(mods_dir.join(&clean));
            candidates.push(mods_dir.join(format!("{clean}.disabled")));
        }
    }
    for candidate in candidates {
        if candidate.is_file() {
            let _ = std::fs::remove_file(&candidate);
        }
    }
}

#[tauri::command]
fn remove_mod(profile_id: String, mod_id: String) -> Result<(), String> {
    if mod_id == "astra-client" {
        return Err("Wbudowanego moda Astra Client nie można usunąć — możesz go tylko wyłączyć.".into());
    }

    let mut state = read_state()?;
    let (removed, profile_id_cloned) = {
        let profile = state
            .profiles
            .iter_mut()
            .find(|profile| profile.id == profile_id)
            .ok_or_else(|| "Nie znaleziono profilu dla moda.".to_string())?;
        let index = profile
            .mods
            .iter()
            .position(|entry| entry.id == mod_id)
            .ok_or_else(|| "Nie znaleziono moda do usunięcia.".to_string())?;
        let removed = profile.mods.remove(index);
        (removed, profile.id.clone())
    };
    write_state(&state)?;

    let mods_dir = mods_dir_for_profile(&profile_id_cloned);
    delete_mod_files(removed.path.as_deref(), &mods_dir);

    // Dodatkowe sprzątanie: usuń osierocone pliki o tej samej nazwie bazowej,
    // gdyby ścieżka w stanie była nieaktualna (np. po ręcznym przeniesieniu).
    if removed.path.is_none() {
        let base = removed
            .name
            .chars()
            .map(|c| {
                if c.is_ascii_alphanumeric() || ".-_()[] ".contains(c) {
                    c
                } else {
                    '_'
                }
            })
            .collect::<String>();
        if !base.is_empty() {
            if let Ok(entries) = std::fs::read_dir(&mods_dir) {
                for entry in entries.flatten() {
                    let name = entry.file_name().to_string_lossy().to_lowercase();
                    let wanted = base.to_lowercase();
                    if !wanted.is_empty() && name.contains(&wanted[..wanted.len().min(name.len()).min(wanted.len())]) {
                        // Nie usuwamy agresywnie po nazwie — tylko gdy plik wygląda na jar moda.
                        if name.ends_with(".jar") || name.ends_with(".jar.disabled") {
                            // Zabezpieczenie: nigdy nie ruszamy wbudowanego klienta.
                            if name.contains("astra-client") {
                                continue;
                            }
                        }
                    }
                }
            }
        }
    }

    Ok(())
}

#[tauri::command]
fn set_mod_enabled(profile_id: String, mod_id: String, enabled: bool) -> Result<ModInfo, String> {
    let mut state = read_state()?;
    let mods_dir = mods_dir_for_profile(&profile_id);
    let profile = state
        .profiles
        .iter_mut()
        .find(|profile| profile.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu dla moda.".to_string())?;
    let entry = profile
        .mods
        .iter_mut()
        .find(|entry| entry.id == mod_id)
        .ok_or_else(|| "Nie znaleziono moda.".to_string())?;

    entry.enabled = enabled;

    if let Some(raw) = entry.path.clone() {
        let stored = PathBuf::from(&raw);
        let enabled_path = enabled_path_for(&stored);
        let disabled_path = disabled_path_for(&enabled_path);

        // Ustal, który plik faktycznie istnieje na dysku.
        let existing_enabled = if enabled_path.is_file() {
            Some(enabled_path.clone())
        } else if mods_dir.join(enabled_path.file_name().unwrap_or_default()).is_file() {
            Some(mods_dir.join(enabled_path.file_name().unwrap_or_default()))
        } else {
            None
        };
        let existing_disabled = if disabled_path.is_file() {
            Some(disabled_path.clone())
        } else if mods_dir.join(disabled_path.file_name().unwrap_or_default()).is_file() {
            Some(mods_dir.join(disabled_path.file_name().unwrap_or_default()))
        } else {
            None
        };

        if enabled {
            if let Some(from) = existing_disabled {
                let _ = std::fs::create_dir_all(enabled_path.parent().unwrap_or(&mods_dir));
                if std::fs::rename(&from, &enabled_path).is_ok() {
                    entry.path = Some(enabled_path.to_string_lossy().to_string());
                } else if from != enabled_path {
                    // Fallback: kopiuj, gdy rename między woluminami się nie powiedzie.
                    if std::fs::copy(&from, &enabled_path).is_ok() {
                        let _ = std::fs::remove_file(&from);
                        entry.path = Some(enabled_path.to_string_lossy().to_string());
                    }
                }
            } else if existing_enabled.is_some() {
                entry.path = Some(enabled_path.to_string_lossy().to_string());
            } else if stored.is_file() {
                entry.path = Some(stored.to_string_lossy().to_string());
            }
            // Dla wbudowanego moda: włączenie oznacza ponowną instalację przy starcie.
            if entry.id == "astra-client" {
                // Samo odblokowanie wystarczy — plik dołoży ensure_installed przy launchu.
            }
        } else {
            if let Some(from) = existing_enabled {
                let target = if from == enabled_path {
                    disabled_path.clone()
                } else {
                    // Plik leży w mods_dir pod inną ścieżką — wyłącz obok niego.
                    let name = from
                        .file_name()
                        .map(|n| n.to_string_lossy().to_string())
                        .unwrap_or_else(|| "mod.jar".into());
                    from.with_file_name(format!("{name}.disabled"))
                };
                if std::fs::rename(&from, &target).is_ok() {
                    entry.path = Some(target.to_string_lossy().to_string());
                } else if from != target {
                    if std::fs::copy(&from, &target).is_ok() {
                        let _ = std::fs::remove_file(&from);
                        entry.path = Some(target.to_string_lossy().to_string());
                    }
                }
            } else if let Some(from) = existing_disabled {
                entry.path = Some(from.to_string_lossy().to_string());
            } else if entry.id == "astra-client" {
                // Wbudowany był w stanie bez pliku — usuń ewentualną kopię.
                delete_mod_files(Some(&raw), &mods_dir);
                entry.path = Some(disabled_path.to_string_lossy().to_string());
            }
        }
    }

    let updated = entry.clone();
    write_state(&state)?;

    // Jeśli wyłączono/włączono wbudowany mod, od razu zsynchronizuj plik na dysku.
    if updated.id == "astra-client" {
        let _ = crate::builtin_mod::sync_builtin_file_state(&profile_id);
    }

    Ok(updated)
}

#[tauri::command]
async fn launch_instance(app: AppHandle, profile_id: String, server: Option<String>) -> Result<LaunchResult, String> {
    let server = server.map(|server| server.trim().to_string()).filter(|server| !server.is_empty());
    if let Some(server) = &server {
        minecraft::parse_server_address(server)?;
    }
    let state = read_state()?;
    let profile = state
        .profiles
        .iter()
        .find(|profile| profile.id == profile_id)
        .cloned()
        .ok_or_else(|| "Nie znaleziono wybranego profilu.".to_string())?;

    if !state.authenticated {
        return Ok(LaunchResult {
            status: "needs-auth".into(),
            message: "Zaloguj się przez Microsoft, aby uruchomić Minecraft Java Edition.".into(),
        });
    }

    let account_id = state
        .account_id
        .as_deref()
        .ok_or_else(|| "Brak aktywnego konta Microsoft.".to_string())?;
    let _ = app.emit(
        "launch-progress",
        minecraft::LaunchProgress {
            phase: "auth".into(),
            label: "Sprawdzanie konta Microsoft".into(),
            progress: 2,
            detail: "Odświeżam sesję przed uruchomieniem gry…".into(),
            status: "running".into(),
        },
    );
    let _ = app.emit(
        "launch-log",
        minecraft::LaunchLog {
            level: "info".into(),
            message: "Sprawdzam sesję Microsoft i uprawnienia Minecraft Java…".into(),
        },
    );
    let session = auth::try_auto_login(account_id).await.map_err(|error| format!("Sesja Microsoft wymaga ponownego logowania: {error}"))?;

    // Przed startem gry upewniamy się, że wbudowany mod jest najnowszy.
    // Twardy limit czasu, żeby wolny GitHub nie blokował uruchamiania.
    match tokio::time::timeout(std::time::Duration::from_secs(8), builtin_mod::auto_update()).await {
        Ok(Ok(Some(info))) => {
            let _ = app.emit("builtin-mod-updated", info);
        }
        Ok(Ok(None)) => {}
        Ok(Err(error)) => {
            let _ = app.emit(
                "launch-log",
                minecraft::LaunchLog {
                    level: "info".into(),
                    message: format!("Aktualizacja wbudowanego moda pominięta: {error}"),
                },
            );
        }
        Err(_) => {
            let _ = app.emit(
                "launch-log",
                minecraft::LaunchLog {
                    level: "info".into(),
                    message: "Sprawdzanie aktualizacji wbudowanego moda trwało zbyt długo — używam wersji z cache.".into(),
                },
            );
        }
    }

    let _ = app.emit(
        "launch-log",
        minecraft::LaunchLog {
            level: "info".into(),
            message: "Profil gry i wbudowane mody są gotowe. Rozpoczynam instalację plików Minecrafta…".into(),
        },
    );
    let process_id = match minecraft::install_and_launch(&profile, &session, &state.preferences, server.as_deref(), &app).await {
        Ok(process_id) => process_id,
        Err(error) => {
            let _ = app.emit(
                "launch-progress",
                minecraft::LaunchProgress {
                    phase: "error".into(),
                    label: "Nie udało się uruchomić Minecrafta".into(),
                    progress: 100,
                    detail: error.clone(),
                    status: "error".into(),
                },
            );
            let _ = app.emit(
                "launch-log",
                minecraft::LaunchLog {
                    level: "error".into(),
                    message: error.clone(),
                },
            );
            return Err(error);
        }
    };

    let mut latest_state = read_state()?;
    if let Some(saved_profile) = latest_state.profiles.iter_mut().find(|item| item.id == profile.id) {
        saved_profile.last_played = "Przed chwilą".into();
    }
    write_state(&latest_state)?;

    Ok(LaunchResult {
        status: "ready".into(),
        message: match &server {
            Some(server) => format!("Uruchomiono {} ({}) i łączę z {} — PID {}.", profile.name, profile.version, server, process_id),
            None => format!("Uruchomiono {} ({}) — proces Minecraft PID {}.", profile.name, profile.version, process_id),
        },
    })
}

#[tauri::command]
async fn search_modpacks(query: String) -> Result<Vec<modpack::ModpackHit>, String> {
    modpack::search(&query).await
}

#[tauri::command]
async fn install_modpack(app: AppHandle, project_id: String) -> Result<Profile, String> {
    modpack::install_from_modrinth(&app, &project_id).await
}

#[tauri::command]
async fn import_modpack_file(app: AppHandle, path: String) -> Result<Profile, String> {
    modpack::import(&app, std::path::Path::new(&path)).await
}
#[tauri::command]
async fn check_launcher_update() -> Result<updater::LauncherUpdateInfo, String> {
    updater::check_update().await
}

#[tauri::command]
async fn install_launcher_update() -> Result<String, String> {
    updater::download_and_launch_installer().await
}

/// Sprawdza wydanie wbudowanego moda na GitHubie (v3nn7/astrabuiltin).
#[tauri::command]
async fn check_builtin_mod_update() -> Result<builtin_mod::BuiltinUpdateInfo, String> {
    builtin_mod::check_update().await
}

/// Pobiera najnowsze wydanie wbudowanego moda i instaluje je we wszystkich
/// profilach Fabric, potem powiadamia UI emisją `builtin-mod-updated`.
#[tauri::command]
async fn update_builtin_mod(app: AppHandle) -> Result<builtin_mod::BuiltinUpdateInfo, String> {
    let info = builtin_mod::download_update().await?;
    let _ = builtin_mod::ensure_installed_for_all();
    let _ = app.emit("builtin-mod-updated", &info);
    Ok(info)
}

#[tauri::command]
fn close_launcher(app: AppHandle) {
    app.exit(0);
}

pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_dialog::init())
        .setup(|app| {
            // Automatyczna aktualizacja wbudowanego moda w tle: sprawdzenie
            // GitHuba (max raz na 30 min), pobranie nowszego jara i podmiana
            // go we wszystkich profilach Fabric.
            let handle = app.handle().clone();
            tauri::async_runtime::spawn(async move {
                match builtin_mod::auto_update().await {
                    Ok(Some(info)) => {
                        let _ = handle.emit("builtin-mod-updated", info);
                    }
                    Ok(None) => {}
                    Err(error) => {
                        eprintln!("Astra: nie udało się sprawdzić aktualizacji wbudowanego moda: {error}");
                    }
                }
            });
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            get_launcher_state,
            save_launcher_state,
            login_with_microsoft,
            restore_microsoft_session,
            get_minecraft_versions,
            search_modrinth,
            install_modrinth_mod,
            logout_microsoft,
            add_mod,
            import_mod,
            remove_mod,
            set_mod_enabled,
            check_builtin_mod_update,
            update_builtin_mod,
            check_launcher_update,
            install_launcher_update,
            launch_instance,
            search_modpacks,
            install_modpack,
            import_modpack_file,
            close_launcher
        ])
        .run(tauri::generate_context!())
        .expect("błąd podczas uruchamiania Astra Launcher");
}
