mod auth;
mod builtin_mod;
mod minecraft;
mod modrinth;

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

#[tauri::command]
fn get_launcher_state() -> Result<LauncherState, String> {
    read_state()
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
    let manifest = minecraft::VersionManager::new().fetch_manifest().await?;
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

#[tauri::command]
async fn launch_instance(app: AppHandle, profile_id: String) -> Result<LaunchResult, String> {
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
    let _ = app.emit(
        "launch-log",
        minecraft::LaunchLog {
            level: "info".into(),
            message: "Profil gry i wbudowane mody są gotowe. Rozpoczynam instalację plików Minecrafta…".into(),
        },
    );
    let process_id = match minecraft::install_and_launch(&profile, &session, &state.preferences, &app).await {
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
        message: format!("Uruchomiono {} ({}) — proces Minecraft PID {}.", profile.name, profile.version, process_id),
    })
}

#[tauri::command]
fn close_launcher(app: AppHandle) {
    app.exit(0);
}

pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_dialog::init())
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
            launch_instance,
            close_launcher
        ])
        .run(tauri::generate_context!())
        .expect("błąd podczas uruchamiania Astra Launcher");
}
