use async_trait::async_trait;
use serde::{de::DeserializeOwned, Deserialize, Serialize};
use std::error::Error;
use tokio::sync::mpsc;
use xal::url::Url;
use xal::{
    app_params, client_params, AccessTokenPrefix, AuthPromptCallback, AuthPromptData, Flows,
    XalAuthenticator,
};

const MC_LOGIN_URL: &str = "https://api.minecraftservices.com/authentication/login_with_xbox";
const MC_PROFILE_URL: &str = "https://api.minecraftservices.com/minecraft/profile";
const MC_ENTITLEMENTS_URL: &str = "https://api.minecraftservices.com/entitlements/mcstore";

#[derive(Debug, Clone, Serialize)]
pub struct DeviceCodeInfo {
    pub user_code: String,
    pub verification_uri: String,
    pub full_verification_uri: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MinecraftProfile {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub skins: Vec<MinecraftSkin>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MinecraftSkin {
    pub id: String,
    pub url: String,
    #[serde(default)]
    pub state: Option<String>,
    #[serde(default)]
    pub variant: Option<String>,
}

impl MinecraftProfile {
    pub fn skin_url(&self) -> Option<String> {
        self.skins
            .iter()
            .find(|skin| skin.state.as_deref() == Some("ACTIVE"))
            .or_else(|| self.skins.first())
            .map(|skin| skin.url.clone())
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MinecraftSession {
    pub access_token: String,
    pub profile: MinecraftProfile,
}

fn launcher_dir() -> std::path::PathBuf {
    dirs::data_dir()
        .unwrap_or_else(|| std::env::current_dir().unwrap_or_else(|_| std::path::PathBuf::from(".")))
        .join("AstraLauncher")
}

pub(crate) fn xal_tokens_path(account_id: &str) -> std::path::PathBuf {
    launcher_dir().join(format!("xal_tokens_{account_id}.json"))
}

fn save_xal_tokens(account_id: &str, token_store: &xal::TokenStore) -> Result<(), String> {
    let dir = launcher_dir();
    std::fs::create_dir_all(&dir).map_err(|error| error.to_string())?;
    let bytes = serde_json::to_vec_pretty(token_store).map_err(|error| error.to_string())?;
    std::fs::write(xal_tokens_path(account_id), bytes).map_err(|error| error.to_string())?;
    Ok(())
}

fn load_xal_tokens(account_id: &str) -> Option<xal::TokenStore> {
    let bytes = std::fs::read(xal_tokens_path(account_id)).ok()?;
    serde_json::from_slice(&bytes).ok()
}

async fn json_or_error<T: DeserializeOwned>(resp: reqwest::Response, context: &str) -> Result<T, String> {
    let status = resp.status();
    let body = resp.text().await.map_err(|error| format!("{context}: {error}"))?;
    if !status.is_success() {
        return Err(format!("{context} failed ({status}): {body}"));
    }
    serde_json::from_str(&body).map_err(|error| format!("{context}: unexpected response ({error})"))
}

fn create_authenticator() -> XalAuthenticator {
    // Public Xbox Live identity used by the Minecraft Nintendo Switch client.
    // This is the same SISU/XAL flow used by the reference DarkMatter launcher.
    XalAuthenticator::new(
        app_params::MC_BEDROCK_SWITCH(),
        client_params::CLIENT_NINTENDO(),
        "RETAIL".into(),
    )
}

struct LauncherAuthCallback {
    sender: Option<mpsc::UnboundedSender<DeviceCodeInfo>>,
}

#[async_trait]
impl AuthPromptCallback for LauncherAuthCallback {
    async fn call(
        &self,
        cb_data: AuthPromptData,
    ) -> std::result::Result<Option<Url>, Box<dyn Error>> {
        if let AuthPromptData::DeviceCode {
            code,
            url,
            full_verificiation_url,
            ..
        } = cb_data
        {
            let info = DeviceCodeInfo {
                user_code: code.secret().to_string(),
                verification_uri: url.as_str().to_string(),
                full_verification_uri: Some(full_verificiation_url.secret().to_string()),
            };

            if let Some(sender) = &self.sender {
                let _ = sender.send(info.clone());
            }

            let _ = copy_to_clipboard(&info.user_code);
            let url = info
                .full_verification_uri
                .as_deref()
                .unwrap_or(&info.verification_uri);
            let _ = open_in_browser(url);
        }

        Ok(None)
    }
}

fn copy_to_clipboard(text: &str) -> std::io::Result<()> {
    #[cfg(target_os = "windows")]
    {
        use std::io::Write;
        use std::process::Stdio;
        let mut child = std::process::Command::new("clip")
            .stdin(Stdio::piped())
            .spawn()?;
        if let Some(stdin) = child.stdin.as_mut() {
            stdin.write_all(text.as_bytes())?;
        }
        child.wait()?;
        Ok(())
    }

    #[cfg(not(target_os = "windows"))]
    {
        let _ = text;
        Ok(())
    }
}

fn open_in_browser(url: &str) -> std::io::Result<()> {
    #[cfg(target_os = "windows")]
    {
        std::process::Command::new("cmd")
            .args(["/C", "start", "", url])
            .spawn()
            .map(|_| ())
    }

    #[cfg(target_os = "macos")]
    {
        std::process::Command::new("open").arg(url).spawn().map(|_| ())
    }

    #[cfg(all(unix, not(target_os = "macos")))]
    {
        std::process::Command::new("xdg-open").arg(url).spawn().map(|_| ())
    }
}

async fn exchange_xsts_for_minecraft_token(identity_token: &str) -> Result<String, String> {
    let response = reqwest::Client::new()
        .post(MC_LOGIN_URL)
        .json(&serde_json::json!({ "identityToken": identity_token }))
        .send()
        .await
        .map_err(|error| format!("Minecraft login request failed: {error}"))?;

    #[derive(Deserialize)]
    struct MinecraftLoginResponse {
        access_token: String,
    }

    Ok(json_or_error::<MinecraftLoginResponse>(response, "Minecraft login").await?.access_token)
}

async fn fetch_profile(mc_access_token: &str) -> Result<MinecraftProfile, String> {
    let response = reqwest::Client::new()
        .get(MC_PROFILE_URL)
        .bearer_auth(mc_access_token)
        .send()
        .await
        .map_err(|error| format!("Minecraft profile request failed: {error}"))?;

    if !response.status().is_success() {
        return Err("To konto Microsoft nie posiada Minecraft: Java Edition.".into());
    }

    json_or_error(response, "Minecraft profile").await
}

async fn owns_minecraft(mc_access_token: &str) -> Result<bool, String> {
    let response = reqwest::Client::new()
        .get(MC_ENTITLEMENTS_URL)
        .bearer_auth(mc_access_token)
        .send()
        .await
        .map_err(|error| format!("Minecraft entitlements request failed: {error}"))?;
    Ok(response.status().is_success())
}

async fn build_session(mc_access_token: String) -> Result<MinecraftSession, String> {
    if !owns_minecraft(&mc_access_token).await? {
        return Err("To konto Microsoft nie posiada Minecraft: Java Edition.".into());
    }

    let profile = fetch_profile(&mc_access_token).await?;
    Ok(MinecraftSession {
        access_token: mc_access_token,
        profile,
    })
}

pub async fn authenticate_account(
    on_device_code: Option<mpsc::UnboundedSender<DeviceCodeInfo>>,
) -> Result<MinecraftSession, String> {
    let mut authenticator = create_authenticator();
    let callback = LauncherAuthCallback { sender: on_device_code };

    let mut token_store = Flows::ms_device_code_flow(&mut authenticator, callback, tokio::time::sleep)
        .await
        .map_err(|error| format!("Microsoft device code flow failed: {error}"))?;
    token_store.update_timestamp();

    let mut token_store = Flows::xbox_live_authorization_traditional_flow(
        &mut authenticator,
        token_store.live_token,
        "rp://api.minecraftservices.com/".to_string(),
        AccessTokenPrefix::None,
        true,
    )
    .await
    .map_err(|error| format!("Xbox Live authorization failed: {error}"))?;
    token_store.update_timestamp();

    let xsts = token_store
        .authorization_token
        .as_ref()
        .ok_or_else(|| "Brak tokenu XSTS w odpowiedzi Xbox Live.".to_string())?;
    let identity_token = xsts.authorization_header_value();
    let minecraft_token = exchange_xsts_for_minecraft_token(&identity_token).await?;
    let session = build_session(minecraft_token).await?;
    save_xal_tokens(&session.profile.id, &token_store)?;
    Ok(session)
}

pub async fn try_auto_login(account_id: &str) -> Result<MinecraftSession, String> {
    let mut token_store = load_xal_tokens(account_id)
        .ok_or_else(|| "Brak zapisanej sesji Microsoft dla tego konta.".to_string())?;

    let mut authenticator = Flows::try_refresh_live_tokens_from_tokenstore(&mut token_store)
        .await
        .map_err(|error| format!("Nie udało się odświeżyć tokenów Microsoft: {error}"))?;

    let mut token_store = Flows::xbox_live_authorization_traditional_flow(
        &mut authenticator,
        token_store.live_token,
        "rp://api.minecraftservices.com/".to_string(),
        AccessTokenPrefix::None,
        true,
    )
    .await
    .map_err(|error| format!("Xbox Live authorization failed: {error}"))?;
    token_store.update_timestamp();
    save_xal_tokens(account_id, &token_store)?;

    let xsts = token_store
        .authorization_token
        .as_ref()
        .ok_or_else(|| "Brak tokenu XSTS po odświeżeniu sesji.".to_string())?;
    let identity_token = xsts.authorization_header_value();
    let minecraft_token = exchange_xsts_for_minecraft_token(&identity_token).await?;
    build_session(minecraft_token).await
}

pub fn delete_saved_tokens(account_id: &str) {
    let _ = std::fs::remove_file(xal_tokens_path(account_id));
}
