use serde::{Deserialize, Serialize};
use sha1::{Digest, Sha1};
use std::collections::{HashMap, HashSet};
use std::fs::{File, OpenOptions};
use std::io::{BufRead, BufReader, Read, Write};
use std::path::{Path, PathBuf};
use std::process::{Child, Command, Stdio};
use std::sync::{Arc, Mutex};
use std::thread;

use crate::auth::MinecraftSession;
use tauri::{AppHandle, Emitter};

const VERSION_MANIFEST_URL: &str =
    "https://launchermeta.mojang.com/mc/game/version_manifest_v2.json";
const FABRIC_META_URL: &str = "https://meta.fabricmc.net/v2/versions/loader";

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct LaunchProgress {
    pub phase: String,
    pub label: String,
    pub progress: u8,
    pub detail: String,
    pub status: String,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct LaunchLog {
    pub level: String,
    pub message: String,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct LaunchExit {
    pub success: bool,
    pub code: Option<i32>,
    pub log_path: String,
}

#[derive(Clone)]
struct LaunchReporter {
    app: AppHandle,
}

impl LaunchReporter {
    fn new(app: AppHandle) -> Self {
        Self { app }
    }

    fn progress(&self, phase: &str, label: &str, progress: u8, detail: impl Into<String>) {
        let _ = self.app.emit(
            "launch-progress",
            LaunchProgress {
                phase: phase.into(),
                label: label.into(),
                progress: progress.min(100),
                detail: detail.into(),
                status: "running".into(),
            },
        );
    }

    fn complete(&self, phase: &str, label: &str, detail: impl Into<String>) {
        let _ = self.app.emit(
            "launch-progress",
            LaunchProgress {
                phase: phase.into(),
                label: label.into(),
                progress: 100,
                detail: detail.into(),
                status: "success".into(),
            },
        );
    }

    fn log(&self, level: &str, message: impl Into<String>) {
        let _ = self.app.emit(
            "launch-log",
            LaunchLog {
                level: level.into(),
                message: message.into(),
            },
        );
    }

    fn exited(&self, success: bool, code: Option<i32>, log_path: String) {
        let _ = self.app.emit(
            "launch-exit",
            LaunchExit { success, code, log_path },
        );
    }
}

fn write_log_line(log_file: &Arc<Mutex<File>>, level: &str, message: &str) {
    if let Ok(mut file) = log_file.lock() {
        let _ = writeln!(file, "[{level}] {message}");
        let _ = file.flush();
    }
}

fn stream_process_output<R>(stream: R, reporter: LaunchReporter, log_file: Arc<Mutex<File>>, level: &'static str)
where
    R: Read + Send + 'static,
{
    thread::spawn(move || {
        for line in BufReader::new(stream).lines() {
            match line {
                Ok(message) => {
                    write_log_line(&log_file, level, &message);
                    reporter.log(level, message);
                }
                Err(error) => {
                    let message = format!("Nie udało się odczytać strumienia Minecrafta: {error}");
                    write_log_line(&log_file, "error", &message);
                    reporter.log("error", message);
                    break;
                }
            }
        }
    });
}

fn monitor_process(mut child: Child, reporter: LaunchReporter, log_file: Arc<Mutex<File>>, log_path: String) {
    thread::spawn(move || {
        let result = child.wait();
        match result {
            Ok(status) => {
                let success = status.success();
                let code = status.code();
                let message = if success {
                    format!("Minecraft zakończył działanie poprawnie (kod {}).", code.map_or_else(|| "brak".into(), |value| value.to_string()))
                } else {
                    format!("Minecraft zakończył się błędem (kod {}). Sprawdź konsolę poniżej.", code.map_or_else(|| "brak".into(), |value| value.to_string()))
                };
                write_log_line(&log_file, if success { "info" } else { "error" }, &message);
                reporter.log(if success { "info" } else { "error" }, message);
                reporter.exited(success, code, log_path);
            }
            Err(error) => {
                let message = format!("Nie udało się obserwować procesu Minecrafta: {error}");
                write_log_line(&log_file, "error", &message);
                reporter.log("error", message);
                reporter.exited(false, None, log_path);
            }
        }
    });
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct VersionManifest {
    pub latest: LatestVersions,
    pub versions: Vec<VersionEntry>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct LatestVersions {
    pub release: String,
    pub snapshot: String,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct VersionEntry {
    pub id: String,
    #[serde(rename = "type")]
    pub kind: String,
    pub url: String,
    #[serde(rename = "releaseTime")]
    pub release_time: String,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct VersionDetail {
    pub id: String,
    #[serde(rename = "mainClass")]
    pub main_class: String,
    #[serde(rename = "assetIndex")]
    pub asset_index: AssetIndexRef,
    pub assets: String,
    pub downloads: Downloads,
    #[serde(default)]
    pub libraries: Vec<Library>,
    #[serde(default)]
    pub arguments: Option<Arguments>,
    #[serde(rename = "minecraftArguments", default)]
    pub minecraft_arguments: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct AssetIndexRef {
    pub id: String,
    pub sha1: String,
    pub size: u64,
    pub url: String,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct Downloads {
    pub client: DownloadArtifact,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct DownloadArtifact {
    pub sha1: String,
    pub size: u64,
    pub url: String,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct Library {
    pub name: String,
    #[serde(default)]
    pub downloads: Option<LibraryDownloads>,
    #[serde(default)]
    pub rules: Option<Vec<Rule>>,
    #[serde(default)]
    pub natives: Option<HashMap<String, String>>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct LibraryDownloads {
    #[serde(default)]
    pub artifact: Option<LibraryArtifact>,
    #[serde(default)]
    pub classifiers: Option<HashMap<String, LibraryArtifact>>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct LibraryArtifact {
    pub path: String,
    pub sha1: String,
    pub size: u64,
    pub url: String,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct Rule {
    pub action: String,
    #[serde(default)]
    pub os: Option<OsRule>,
    #[serde(default)]
    pub features: Option<HashMap<String, bool>>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct OsRule {
    #[serde(default)]
    pub name: Option<String>,
    #[serde(default)]
    pub arch: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct Arguments {
    #[serde(default)]
    pub game: Vec<ArgumentValue>,
    #[serde(default)]
    pub jvm: Vec<ArgumentValue>,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
#[serde(untagged)]
pub enum ArgumentValue {
    Plain(String),
    Conditional {
        rules: Vec<Rule>,
        value: ArgumentValueInner,
    },
}

#[derive(Debug, Clone, Deserialize, Serialize)]
#[serde(untagged)]
pub enum ArgumentValueInner {
    Single(String),
    Multiple(Vec<String>),
}

fn current_os_name() -> &'static str {
    if cfg!(target_os = "windows") {
        "windows"
    } else if cfg!(target_os = "macos") {
        "osx"
    } else {
        "linux"
    }
}

fn rules_allow(rules: &Option<Vec<Rule>>) -> bool {
    let Some(rules) = rules else { return true };
    let enabled_features: HashSet<&str> = HashSet::new();
    let mut allowed = false;

    for rule in rules {
        let os_matches = rule
            .os
            .as_ref()
            .and_then(|os| os.name.as_deref())
            .map(|name| name == current_os_name())
            .unwrap_or(true);
        let features_match = rule
            .features
            .as_ref()
            .map(|features| {
                features.iter().all(|(name, expected)| {
                    enabled_features.contains(name.as_str()) == *expected
                })
            })
            .unwrap_or(true);

        if os_matches && features_match {
            allowed = rule.action == "allow";
        }
    }

    allowed
}

pub struct VersionManager {
    client: reqwest::Client,
}

impl VersionManager {
    pub fn new() -> Self {
        Self { client: reqwest::Client::new() }
    }

    pub async fn fetch_manifest(&self) -> Result<VersionManifest, String> {
        self.client
            .get(VERSION_MANIFEST_URL)
            .send()
            .await
            .map_err(|error| format!("Nie udało się pobrać listy wersji: {error}"))?
            .json()
            .await
            .map_err(|error| format!("Nieprawidłowa lista wersji Minecrafta: {error}"))
    }

    pub async fn fetch_version_detail(&self, entry: &VersionEntry) -> Result<VersionDetail, String> {
        self.client
            .get(&entry.url)
            .send()
            .await
            .map_err(|error| format!("Nie udało się pobrać informacji o wersji: {error}"))?
            .json()
            .await
            .map_err(|error| format!("Nieprawidłowe dane wersji {}: {error}", entry.id))
    }
}

pub struct Downloader {
    client: reqwest::Client,
    game_root: PathBuf,
}

impl Downloader {
    pub fn new(game_root: PathBuf) -> Self {
        Self { client: reqwest::Client::new(), game_root }
    }

    fn libraries_dir(&self) -> PathBuf { self.game_root.join("libraries") }
    fn assets_dir(&self) -> PathBuf { self.game_root.join("assets") }
    fn versions_dir(&self) -> PathBuf { self.game_root.join("versions") }

    pub fn client_jar_path(&self, version: &str) -> PathBuf {
        self.versions_dir().join(version).join(format!("{version}.jar"))
    }

    fn native_dir(&self, version: &str) -> PathBuf {
        self.versions_dir().join(version).join("natives")
    }

    async fn download(&self, url: &str) -> Result<Vec<u8>, String> {
        self.client
            .get(url)
            .send()
            .await
            .map_err(|error| format!("Pobieranie nie powiodło się: {error}"))?
            .bytes()
            .await
            .map(|bytes| bytes.to_vec())
            .map_err(|error| format!("Odczyt pobranego pliku nie powiódł się: {error}"))
    }

    async fn download_verified(&self, url: &str, dest: &Path, expected_sha1: &str) -> Result<(), String> {
        if !expected_sha1.is_empty() && dest.exists() {
            if let Ok(bytes) = std::fs::read(dest) {
                if sha1_hex(&bytes) == expected_sha1 { return Ok(()); }
            }
        }

        let bytes = self.download(url).await?;
        if !expected_sha1.is_empty() {
            let actual = sha1_hex(&bytes);
            if actual != expected_sha1 {
                return Err(format!("Suma SHA-1 pliku {} się nie zgadza.", dest.display()));
            }
        }

        if let Some(parent) = dest.parent() { std::fs::create_dir_all(parent).map_err(|e| e.to_string())?; }
        std::fs::write(dest, bytes).map_err(|error| format!("Nie udało się zapisać {}: {error}", dest.display()))
    }

    async fn install_version(&self, detail: &VersionDetail, reporter: &LaunchReporter) -> Result<(), String> {
        reporter.progress("minecraft", "Instalowanie Minecrafta", 10, format!("Sprawdzam klienta {}…", detail.id));
        self.download_verified(
            &detail.downloads.client.url,
            &self.client_jar_path(&detail.id),
            &detail.downloads.client.sha1,
        ).await?;
        reporter.progress("minecraft", "Pobieranie klienta Minecraft", 17, format!("Klient {} jest gotowy.", detail.id));

        let version_json = self.versions_dir().join(&detail.id).join(format!("{}.json", detail.id));
        if let Some(parent) = version_json.parent() { std::fs::create_dir_all(parent).map_err(|e| e.to_string())?; }
        std::fs::write(&version_json, serde_json::to_vec_pretty(detail).map_err(|e| e.to_string())?)
            .map_err(|e| e.to_string())?;

        let library_total = detail.libraries.len().max(1);
        for (index, library) in detail.libraries.iter().enumerate() {
            reporter.progress(
                "libraries",
                "Instalowanie bibliotek",
                20 + (((index + 1) * 38) / library_total) as u8,
                library.name.clone(),
            );
            if !rules_allow(&library.rules) { continue; }
            let Some(downloads) = &library.downloads else { continue };
            if let Some(artifact) = &downloads.artifact {
                self.download_verified(&artifact.url, &self.libraries_dir().join(&artifact.path), &artifact.sha1).await?;
            }
            if let Some(classifiers) = &downloads.classifiers {
                if let Some(native_key) = library.natives.as_ref().and_then(|natives| natives.get(current_os_name())) {
                    if let Some(artifact) = classifiers.get(native_key) {
                        self.download_verified(&artifact.url, &self.libraries_dir().join(&artifact.path), &artifact.sha1).await?;
                        self.extract_natives(&self.libraries_dir().join(&artifact.path), &self.native_dir(&detail.id))?;
                    }
                }
            }
        }

        let index_dir = self.assets_dir().join("indexes");
        std::fs::create_dir_all(&index_dir).map_err(|e| e.to_string())?;
        let index_path = index_dir.join(format!("{}.json", detail.asset_index.id));
        self.download_verified(&detail.asset_index.url, &index_path, &detail.asset_index.sha1).await?;
        let index: serde_json::Value = serde_json::from_slice(&std::fs::read(&index_path).map_err(|e| e.to_string())?)
            .map_err(|e| format!("Nieprawidłowy indeks assetów: {e}"))?;
        let objects = index.get("objects").and_then(|value| value.as_object()).ok_or_else(|| "Brak obiektów assetów Minecrafta.".to_string())?;

        let total_objects = objects.len().max(1);
        let progress_step = (total_objects / 100).max(1);
        reporter.progress("assets", "Przygotowywanie assetów Minecrafta", 60, format!("Sprawdzam {} plików…", total_objects));
        for (index, object) in objects.values().enumerate() {
            let Some(hash) = object.get("hash").and_then(|value| value.as_str()) else { continue };
            let prefix = &hash[..2];
            let dest = self.assets_dir().join("objects").join(prefix).join(hash);
            let existing_is_valid = dest.exists()
                && std::fs::read(&dest)
                    .map(|bytes| sha1_hex(&bytes) == hash)
                    .unwrap_or(false);
            if !existing_is_valid {
                let url = format!("https://resources.download.minecraft.net/{prefix}/{hash}");
                self.download_verified(&url, &dest, hash).await?;
            }
            if index == 0 || index + 1 == total_objects || (index + 1) % progress_step == 0 {
                reporter.progress(
                    "assets",
                    "Pobieranie assetów Minecrafta",
                    60 + (((index + 1) * 30) / total_objects) as u8,
                    format!("Asset {}/{}", index + 1, total_objects),
                );
            }
        }

        reporter.progress("minecraft", "Minecraft jest zainstalowany", 90, "Pliki klienta i assety są gotowe.");
        Ok(())
    }

    fn extract_natives(&self, jar: &Path, destination: &Path) -> Result<(), String> {
        std::fs::create_dir_all(destination).map_err(|e| e.to_string())?;
        let file = std::fs::File::open(jar).map_err(|e| e.to_string())?;
        let mut archive = zip::ZipArchive::new(file).map_err(|e| format!("Natives jar jest nieprawidłowy: {e}"))?;
        for index in 0..archive.len() {
            let mut entry = archive.by_index(index).map_err(|e| e.to_string())?;
            if entry.is_dir() || entry.name().starts_with("META-INF") { continue; }
            let file_name = Path::new(entry.name()).file_name().ok_or_else(|| "Nieprawidłowa nazwa pliku natives.".to_string())?;
            let destination = destination.join(file_name);
            let mut output = std::fs::File::create(destination).map_err(|e| e.to_string())?;
            std::io::copy(&mut entry, &mut output).map_err(|e| e.to_string())?;
        }
        Ok(())
    }

    pub async fn download_maven_artifact(&self, url: &str, relative_path: &str, expected_sha1: Option<&str>) -> Result<(), String> {
        let destination = self.libraries_dir().join(relative_path);
        if let Some(sha1) = expected_sha1 {
            self.download_verified(url, &destination, sha1).await
        } else if destination.exists() {
            Ok(())
        } else {
            self.download_verified(url, &destination, "").await
        }
    }
}

#[derive(Debug, Deserialize)]
struct FabricLoaderEntry { loader: FabricLoaderInfo }

#[derive(Debug, Deserialize)]
struct FabricLoaderInfo { version: String, stable: bool }

#[derive(Debug, Deserialize)]
struct FabricProfile {
    #[serde(rename = "mainClass")]
    main_class: String,
    #[serde(default)]
    arguments: Option<FabricArguments>,
    libraries: Vec<FabricLibrary>,
}

#[derive(Debug, Deserialize)]
struct FabricArguments { #[serde(default)] game: Vec<String>, #[serde(default)] jvm: Vec<String> }

#[derive(Debug, Deserialize)]
struct FabricLibrary { name: String, url: String, #[serde(default)] sha1: Option<String> }

fn maven_coord_to_path(coordinate: &str) -> Result<String, String> {
    let parts: Vec<&str> = coordinate.split(':').collect();
    if parts.len() < 3 { return Err(format!("Nieprawidłowa współrzędna biblioteki: {coordinate}")); }
    let group = parts[0].replace('.', "/");
    let artifact = parts[1];
    let version = parts[2];
    let file = if parts.len() >= 4 { format!("{artifact}-{version}-{}.jar", parts[3]) } else { format!("{artifact}-{version}.jar") };
    Ok(format!("{group}/{artifact}/{version}/{file}"))
}

async fn install_fabric(vanilla: &VersionDetail, downloader: &Downloader, reporter: &LaunchReporter) -> Result<VersionDetail, String> {
    reporter.progress("fabric", "Konfigurowanie Fabric", 91, format!("Pobieram loader Fabric dla {}…", vanilla.id));
    let client = reqwest::Client::new();
    let loaders: Vec<FabricLoaderEntry> = client
        .get(format!("{FABRIC_META_URL}/{}", vanilla.id))
        .send().await.map_err(|e| format!("Nie udało się pobrać wersji Fabric: {e}"))?
        .json().await.map_err(|e| format!("Nieprawidłowa odpowiedź Fabric: {e}"))?;
    let loader = loaders.iter().find(|item| item.loader.stable).or_else(|| loaders.first()).ok_or_else(|| format!("Brak loadera Fabric dla {}.", vanilla.id))?;
    let profile: FabricProfile = client
        .get(format!("{FABRIC_META_URL}/{}/{}/profile/json", vanilla.id, loader.loader.version))
        .send().await.map_err(|e| format!("Nie udało się pobrać profilu Fabric: {e}"))?
        .json().await.map_err(|e| format!("Nieprawidłowy profil Fabric: {e}"))?;

    let mut merged = vanilla.clone();
    merged.main_class = profile.main_class;
    let fabric_library_total = profile.libraries.len().max(1);
    for (index, library) in profile.libraries.into_iter().enumerate() {
        let path = maven_coord_to_path(&library.name)?;
        let url = format!("{}/{}", library.url.trim_end_matches('/'), path);
        downloader.download_maven_artifact(&url, &path, library.sha1.as_deref()).await?;
        reporter.progress(
            "fabric",
            "Instalowanie Fabric",
            91 + (((index + 1) * 5) / fabric_library_total) as u8,
            library.name.clone(),
        );
        merged.libraries.push(Library {
            name: library.name,
            downloads: Some(LibraryDownloads {
                artifact: Some(LibraryArtifact { path, sha1: String::new(), size: 0, url }),
                classifiers: None,
            }),
            rules: None,
            natives: None,
        });
    }
    if let Some(arguments) = profile.arguments {
        let target = merged.arguments.get_or_insert(Arguments { game: Vec::new(), jvm: Vec::new() });
        target.jvm.extend(arguments.jvm.into_iter().map(ArgumentValue::Plain));
        target.game.extend(arguments.game.into_iter().map(ArgumentValue::Plain));
    }
    Ok(merged)
}

fn sha1_hex(bytes: &[u8]) -> String {
    let mut hasher = Sha1::new();
    hasher.update(bytes);
    hasher.finalize().iter().map(|byte| format!("{byte:02x}")).collect()
}

fn resolve_argument_values(arguments: &[ArgumentValue]) -> Vec<String> {
    let mut values = Vec::new();
    for argument in arguments {
        match argument {
            ArgumentValue::Plain(value) => values.push(value.clone()),
            ArgumentValue::Conditional { rules, value } if rules_allow(&Some(rules.clone())) => match value {
                ArgumentValueInner::Single(value) => values.push(value.clone()),
                ArgumentValueInner::Multiple(items) => values.extend(items.clone()),
            },
            ArgumentValue::Conditional { .. } => {}
        }
    }
    values
}

fn substitute(value: &str, vars: &HashMap<&str, String>) -> String {
    let mut result = value.to_string();
    for (key, replacement) in vars { result = result.replace(&format!("${{{key}}}"), replacement); }
    result
}

fn classpath(detail: &VersionDetail, game_root: &Path) -> String {
    let separator = if cfg!(target_os = "windows") { ";" } else { ":" };
    let mut libraries = detail.libraries.iter().filter(|library| rules_allow(&library.rules)).filter_map(|library| library.downloads.as_ref()?.artifact.as_ref()).map(|artifact| game_root.join("libraries").join(&artifact.path).display().to_string()).collect::<Vec<_>>();
    libraries.push(game_root.join("versions").join(&detail.id).join(format!("{}.jar", detail.id)).display().to_string());
    libraries.join(separator)
}

fn build_launch_args(detail: &VersionDetail, session: &MinecraftSession, game_root: &Path, profile_dir: &Path, memory: u32) -> Vec<String> {
    let cp = classpath(detail, game_root);
    let mut vars = HashMap::new();
    vars.insert("auth_player_name", session.profile.name.clone());
    vars.insert("version_name", detail.id.clone());
    vars.insert("game_directory", profile_dir.display().to_string());
    vars.insert("assets_root", game_root.join("assets").display().to_string());
    vars.insert("assets_index_name", detail.assets.clone());
    vars.insert("auth_uuid", session.profile.id.clone());
    vars.insert("auth_access_token", session.access_token.clone());
    vars.insert("user_type", "msa".into());
    vars.insert("version_type", "release".into());
    vars.insert("natives_directory", game_root.join("versions").join(&detail.id).join("natives").display().to_string());
    vars.insert("classpath", cp);
    vars.insert("launcher_name", "Astra Launcher".into());
    vars.insert("launcher_version", detail.id.clone());
    vars.insert("resolution_width", "1280".into());
    vars.insert("resolution_height", "720".into());

    let mut args = vec![
        format!("-Xms{}M", (memory / 3).max(512)),
        format!("-Xmx{}M", memory.max(2048)),
        format!("-Dastra.minecraft.version={}", detail.id),
    ];
    let jvm = detail.arguments.as_ref().map(|arguments| resolve_argument_values(&arguments.jvm)).unwrap_or_else(|| vec!["-Djava.library.path=${natives_directory}".into(), "-cp".into(), "${classpath}".into()]);
    args.extend(jvm.into_iter().map(|value| substitute(&value, &vars)));
    if !args.iter().any(|value| value == "-cp") { args.extend(["-cp".into(), vars["classpath"].clone()]); }
    args.push(detail.main_class.clone());
    let game = detail.arguments.as_ref().map(|arguments| resolve_argument_values(&arguments.game)).or_else(|| detail.minecraft_arguments.as_ref().map(|value| value.split_whitespace().map(ToOwned::to_owned).collect())).unwrap_or_default();
    args.extend(game.into_iter().map(|value| substitute(&value, &vars)));
    args
}

pub fn default_game_root() -> PathBuf {
    dirs::data_dir().unwrap_or_else(std::env::temp_dir).join("AstraLauncher").join("game")
}

pub fn detect_java(preferred: &str) -> Option<PathBuf> {
    let preferred = preferred.trim();
    if !preferred.is_empty() && !preferred.starts_with("Automatycznie") {
        let path = PathBuf::from(preferred);
        if path.exists() { return Some(path); }
    }
    let executable = if cfg!(target_os = "windows") { "java.exe" } else { "java" };
    if let Ok(path) = std::env::var("PATH") {
        for directory in path.split(if cfg!(target_os = "windows") { ';' } else { ':' }) {
            let candidate = Path::new(directory).join(executable);
            if candidate.exists() { return Some(candidate); }
        }
    }
    if let Ok(java_home) = std::env::var("JAVA_HOME") {
        let candidate = Path::new(&java_home).join("bin").join(executable);
        if candidate.exists() { return Some(candidate); }
    }
    None
}

pub async fn install_and_launch(
    profile: &crate::Profile,
    session: &MinecraftSession,
    preferences: &crate::Preferences,
    app: &AppHandle,
) -> Result<u32, String> {
    let reporter = LaunchReporter::new(app.clone());
    reporter.progress("prepare", "Sprawdzanie środowiska", 3, "Szukam Javy 21 i przygotowuję instalację…");
    let java = detect_java(&preferences.java_path).ok_or_else(|| "Nie znaleziono Javy. Zainstaluj Java 21 i dodaj ją do PATH.".to_string())?;
    reporter.log("info", format!("Wybrana Java: {}", java.display()));
    let game_root = default_game_root();
    let manager = VersionManager::new();
    reporter.progress("manifest", "Sprawdzanie wersji Minecrafta", 6, format!("Szukam wersji {}…", profile.version));
    let manifest = manager.fetch_manifest().await?;
    let entry = manifest.versions.iter().find(|entry| entry.id == profile.version).ok_or_else(|| format!("Wersja {} nie istnieje w manifeście Mojang.", profile.version))?;
    reporter.progress("manifest", "Pobieranie informacji o wersji", 8, format!("Odczytuję manifest {}…", profile.version));
    let vanilla = manager.fetch_version_detail(entry).await?;
    let downloader = Downloader::new(game_root.clone());
    downloader.install_version(&vanilla, &reporter).await?;
    let detail = match profile.loader.as_str() {
        "Fabric" => install_fabric(&vanilla, &downloader, &reporter).await?,
        "Vanilla" => vanilla,
        "Forge" | "NeoForge" => return Err("Automatyczna instalacja Forge/NeoForge jest jeszcze w przygotowaniu. Fabric i Vanilla są obsługiwane.".into()),
        _ => vanilla,
    };

    let builtin_profiles = crate::builtin_mod::ensure_installed_for_all()?;
    if !builtin_profiles.is_empty() {
        reporter.log("info", format!("Wbudowany mod Astra Client zainstalowany w profilach: {}", builtin_profiles.join(", ")));
    }

    let profile_dir = game_root.join("profiles").join(&profile.id);
    let mods_dir = profile_dir.join("mods");
    std::fs::create_dir_all(&mods_dir).map_err(|e| e.to_string())?;
    let logs_dir = profile_dir.join("logs");
    std::fs::create_dir_all(&logs_dir).map_err(|e| e.to_string())?;
    let log_path = logs_dir.join("latest-launch.log");
    let log_file = Arc::new(Mutex::new(
        OpenOptions::new()
            .create(true)
            .truncate(true)
            .write(true)
            .open(&log_path)
            .map_err(|error| format!("Nie udało się utworzyć konsoli uruchomienia: {error}"))?,
    ));
    write_log_line(&log_file, "info", &format!("Astra Launcher uruchamia Minecraft {} ({})…", profile.version, profile.loader));
    let args = build_launch_args(&detail, session, &game_root, &profile_dir, preferences.memory);
    let mut command = Command::new(java);
    command.args(args).current_dir(&profile_dir).stdout(Stdio::piped()).stderr(Stdio::piped());
    #[cfg(target_os = "windows")]
    {
        use std::os::windows::process::CommandExt;
        command.creation_flags(0x0800_0000);
    }
    reporter.progress("launch", "Uruchamianie Minecrafta", 98, "Przekazuję sterowanie do procesu gry…");
    let mut child = command.spawn().map_err(|error| format!("Nie udało się uruchomić Minecrafta: {error}"))?;
    let process_id = child.id();
    if let Some(stdout) = child.stdout.take() {
        stream_process_output(stdout, reporter.clone(), log_file.clone(), "stdout");
    }
    if let Some(stderr) = child.stderr.take() {
        stream_process_output(stderr, reporter.clone(), log_file.clone(), "stderr");
    }
    monitor_process(child, reporter.clone(), log_file, log_path.to_string_lossy().to_string());
    reporter.complete("launch", "Minecraft uruchomiony", format!("Proces Minecrafta działa (PID {process_id}). Konsola pozostaje aktywna poniżej."));
    Ok(process_id)
}
