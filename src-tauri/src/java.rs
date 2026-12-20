use std::fs::File;
use std::io::Write;
use std::path::{Component, Path, PathBuf};
use std::time::Duration;
use zip::ZipArchive;

const TEMURIN_JRE21_WINDOWS_X64: &str =
    "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse";

fn executable_name() -> &'static str {
    if cfg!(target_os = "windows") {
        "java.exe"
    } else {
        "java"
    }
}

pub fn managed_java_dir() -> PathBuf {
    dirs::data_dir()
        .unwrap_or_else(|| std::env::current_dir().unwrap_or_else(|_| PathBuf::from(".")))
        .join("AstraLauncher")
        .join("runtime")
        .join("java-21")
}

/// Finds `bin/java(.exe)` either directly inside `dir` or one folder deeper
/// (archives like Temurin wrap files in a versioned top-level directory).
fn find_java_in_dir(dir: &Path) -> Option<PathBuf> {
    let exe = executable_name();
    let direct = dir.join("bin").join(exe);
    if direct.exists() {
        return Some(direct);
    }
    let entries = std::fs::read_dir(dir).ok()?;
    for entry in entries.flatten() {
        let path = entry.path();
        if path.is_dir() {
            let nested = path.join("bin").join(exe);
            if nested.exists() {
                return Some(nested);
            }
        }
    }
    None
}

/// Searches Astra's managed runtime and common Windows Java installation folders.
pub fn find_existing_java() -> Option<PathBuf> {
    // 1. Astra's own downloaded runtime
    if let Some(found) = find_java_in_dir(&managed_java_dir()) {
        return Some(found);
    }

    // 2. Common install locations on Windows
    #[cfg(target_os = "windows")]
    {
        let roots = [
            PathBuf::from(r"C:\Program Files\Eclipse Adoptium"),
            PathBuf::from(r"C:\Program Files\Java"),
            PathBuf::from(r"C:\Program Files\Microsoft"),
            PathBuf::from(r"C:\Program Files\AdoptOpenJDK"),
            PathBuf::from(r"C:\Program Files\BellSoft"),
            PathBuf::from(r"C:\Program Files\Zulu"),
        ];
        for root in roots {
            if let Some(found) = find_java_in_dir(&root) {
                return Some(found);
            }
        }

        // Official Minecraft Launcher bundled runtime
        if let Some(local_app_data) = dirs::data_local_dir() {
            let mc_runtime = local_app_data
                .join("Packages")
                .join("Microsoft.4297127D64EC6_8wekyb3d8bbwe")
                .join("LocalCache")
                .join("Local")
                .join("runtime");
            if let Ok(entries) = std::fs::read_dir(mc_runtime) {
                for entry in entries.flatten() {
                    let sub = entry.path().join("windows-x64");
                    if let Some(found) = find_java_in_dir(&sub) {
                        return Some(found);
                    }
                    if let Ok(inner_entries) = std::fs::read_dir(&sub) {
                        for inner in inner_entries.flatten() {
                            if let Some(found) = find_java_in_dir(&inner.path()) {
                                return Some(found);
                            }
                        }
                    }
                }
            }
        }
    }

    None
}

fn safe_relative_path(raw: &str) -> Option<PathBuf> {
    let path = Path::new(raw);
    let mut clean = PathBuf::new();
    for component in path.components() {
        match component {
            Component::Normal(part) => clean.push(part),
            Component::CurDir => {}
            _ => return None,
        }
    }
    if clean.as_os_str().is_empty() {
        None
    } else {
        Some(clean)
    }
}

/// Downloads and extracts Eclipse Temurin JRE 21 into `AstraLauncher/runtime/java-21/`.
pub async fn download_java_21<F>(mut on_progress: F) -> Result<PathBuf, String>
where
    F: FnMut(u8, String),
{
    #[cfg(not(target_os = "windows"))]
    {
        return Err(
            "Automatyczne pobieranie Javy 21 jest obecnie obsługiwane tylko na Windows. Zainstaluj Java 21 ręcznie."
                .to_string(),
        );
    }

    #[cfg(target_os = "windows")]
    {
        let target_dir = managed_java_dir();
        let runtime_root = target_dir
            .parent()
            .ok_or_else(|| "Nie udało się ustalić katalogu runtime.".to_string())?;
        std::fs::create_dir_all(runtime_root)
            .map_err(|error| format!("Nie udało się utworzyć katalogu runtime: {error}"))?;

        let temp_zip = runtime_root.join("java-21.zip.tmp");
        on_progress(3, "Pobieram Java 21 (Eclipse Temurin JRE)…".to_string());

        let client = reqwest::Client::builder()
            .timeout(Duration::from_secs(300))
            .user_agent(format!("AstraLauncher/{}", env!("CARGO_PKG_VERSION")))
            .build()
            .map_err(|error| format!("Nie udało się utworzyć klienta HTTP: {error}"))?;

        let mut response = client
            .get(TEMURIN_JRE21_WINDOWS_X64)
            .send()
            .await
            .map_err(|error| format!("Nie udało się pobrać Java 21: {error}"))?
            .error_for_status()
            .map_err(|error| format!("Serwer Adoptium zwrócił błąd: {error}"))?;

        let total = response.content_length().unwrap_or(0);
        let mut downloaded: u64 = 0;
        let mut last_percent: u8 = 0;
        let mut file = File::create(&temp_zip)
            .map_err(|error| format!("Nie udało się zapisać archiwum Java 21: {error}"))?;

        while let Some(chunk) = response
            .chunk()
            .await
            .map_err(|error| format!("Błąd podczas pobierania Java 21: {error}"))?
        {
            file.write_all(&chunk)
                .map_err(|error| format!("Błąd zapisu Java 21 na dysk: {error}"))?;
            downloaded += chunk.len() as u64;
            if total > 0 {
                let pct = ((downloaded as f64 / total as f64) * 100.0).min(100.0) as u8;
                if pct >= last_percent + 5 || pct == 100 {
                    last_percent = pct;
                    let mb_done = downloaded as f64 / (1024.0 * 1024.0);
                    let mb_total = total as f64 / (1024.0 * 1024.0);
                    let ui_pct = 3 + ((pct as f64 * 0.08) as u8); // 3% -> 11%
                    on_progress(
                        ui_pct,
                        format!("Pobieram Java 21… {mb_done:.1} / {mb_total:.1} MB ({pct}%)"),
                    );
                }
            }
        }
        drop(file);

        on_progress(11, "Rozpakowuję Java 21…".to_string());

        let extract_dir = target_dir.clone();
        if extract_dir.exists() {
            let _ = std::fs::remove_dir_all(&extract_dir);
        }
        std::fs::create_dir_all(&extract_dir)
            .map_err(|error| format!("Nie udało się utworzyć katalogu Java 21: {error}"))?;

        let zip_file = File::open(&temp_zip)
            .map_err(|error| format!("Nie udało się otworzyć archiwum Java 21: {error}"))?;
        let mut archive = ZipArchive::new(zip_file)
            .map_err(|error| format!("Uszkodzone archiwum Java 21: {error}"))?;

        for i in 0..archive.len() {
            let mut entry = archive
                .by_index(i)
                .map_err(|error| format!("Błąd odczytu wpisu w archiwum Java 21: {error}"))?;
            let Some(rel_path) = safe_relative_path(entry.name()) else {
                continue;
            };

            // Strip the single top-level wrapper folder (e.g. jdk-21.0.x+y-jre/)
            let stripped: PathBuf = rel_path.components().skip(1).collect();
            if stripped.as_os_str().is_empty() {
                continue;
            }
            let out_path = extract_dir.join(stripped);

            if entry.is_dir() {
                std::fs::create_dir_all(&out_path)
                    .map_err(|error| format!("Nie udało się utworzyć folderu: {error}"))?;
            } else {
                if let Some(parent) = out_path.parent() {
                    std::fs::create_dir_all(parent)
                        .map_err(|error| format!("Nie udało się utworzyć folderu: {error}"))?;
                }
                let mut out_file = File::create(&out_path)
                    .map_err(|error| format!("Nie udało się wypakować pliku: {error}"))?;
                std::io::copy(&mut entry, &mut out_file)
                    .map_err(|error| format!("Błąd zapisu rozpakowanego pliku: {error}"))?;
            }
        }

        let _ = std::fs::remove_file(&temp_zip);

        find_java_in_dir(&extract_dir)
            .ok_or_else(|| "Po rozpakowaniu nie znaleziono pliku java.exe.".to_string())
    }
}
