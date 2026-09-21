const BUILTIN_MOD: &[u8] = include_bytes!("../resources/astra-client-multiversion.jar");
const BUILTIN_ID: &str = "astra-client";
const BUILTIN_FILENAME: &str = "astra-client-multiversion.jar";

pub fn ensure_installed(profile_id: &str, version: &str, loader: &str) -> Result<bool, String> {
    let Some(family) = version_family(version) else {
        return Ok(false);
    };
    if !loader.eq_ignore_ascii_case("Fabric") {
        return Ok(false);
    }

    let mods_dir = crate::minecraft::default_game_root()
        .join("profiles")
        .join(profile_id)
        .join("mods");
    std::fs::create_dir_all(&mods_dir).map_err(|error| error.to_string())?;
    let destination = mods_dir.join(BUILTIN_FILENAME);
    let needs_write = std::fs::read(&destination)
        .map(|bytes| bytes.as_slice() != BUILTIN_MOD)
        .unwrap_or(true);
    if needs_write {
        std::fs::write(&destination, BUILTIN_MOD)
            .map_err(|error| format!("Nie udało się zainstalować wbudowanego moda Astry: {error}"))?;
    }

    let mut state = crate::read_state()?;
    let profile = state
        .profiles
        .iter_mut()
        .find(|profile| profile.id == profile_id)
        .ok_or_else(|| "Nie znaleziono profilu dla wbudowanego moda Astry.".to_string())?;
    let path = destination.to_string_lossy().to_string();
    if let Some(existing) = profile.mods.iter_mut().find(|item| item.id == BUILTIN_ID) {
        existing.name = "Astra Client".into();
        existing.version = format!("0.1.1 • {family} • {version}");
        existing.source = "Wbudowany mod".into();
        existing.enabled = true;
        existing.path = Some(path);
    } else {
        profile.mods.push(crate::ModInfo {
            id: BUILTIN_ID.into(),
            name: "Astra Client".into(),
            version: format!("0.1.1 • {family} • {version}"),
            source: "Wbudowany mod".into(),
            enabled: true,
            path: Some(path),
        });
    }
    crate::write_state(&state)?;
    Ok(true)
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
