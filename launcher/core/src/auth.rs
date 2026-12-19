//! Signing in, behind one interface so the rest of the launcher does not care which kind it is.
//!
//! - [`MicrosoftAuth`]: the official chain every launcher uses (authorization code with PKCE in
//!   the system browser → Xbox Live → XSTS → Minecraft services → entitlement and profile). It needs
//!   our own Microsoft app's client id **and** Mojang's approval of that app (issue #80). Until a
//!   client id is configured it reports [`ProviderStatus::NotApproved`] and the launcher stays in
//!   profile mode, where the official launcher or Prism signs in.
//! - [`OfflineAuth`]: a development stub. Offline accounts cannot join Hypixel (online mode); it
//!   exists to start the game for local testing of the own-instance path, and is only offered in
//!   development builds.
//!
//! Tokens never go to our backend or the log; the app keeps them in the OS keychain through
//! [`SecretStore`].

use std::sync::Arc;

use base64::Engine;
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use sha2::{Digest, Sha256};

use crate::fetch::{FetchError, Fetcher, Request};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum AccountKind {
    Microsoft,
    Offline,
}

#[derive(Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Account {
    pub kind: AccountKind,
    pub name: String,
    /// Minecraft profile UUID without dashes.
    pub uuid: String,
    pub xuid: Option<String>,
    /// Minecraft access token (`${auth_access_token}`). Secret.
    pub access_token: String,
    /// Unix seconds.
    pub expires_at: u64,
    /// Microsoft refresh token. Secret.
    pub refresh_token: Option<String>,
    /// The active skin's texture URL (https), for the player head; none for offline accounts.
    #[serde(default)]
    pub skin_url: Option<String>,
}

impl std::fmt::Debug for Account {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Account")
            .field("kind", &self.kind)
            .field("name", &self.name)
            .field("uuid", &self.uuid)
            .field("expires_at", &self.expires_at)
            .finish_non_exhaustive()
    }
}

#[derive(Debug, Clone, PartialEq, Serialize)]
#[serde(tag = "status", rename_all = "kebab-case")]
pub enum ProviderStatus {
    Ready,
    /// No approved Microsoft app yet (issue #80): use profile mode.
    NotApproved {
        reason: String,
    },
}

/// The start of an interactive sign-in.
#[derive(Debug, Clone)]
pub struct SignInStart {
    /// Page to open in the system browser; `None` for the offline stub (asks for a name instead).
    pub browser_url: Option<String>,
    pub state: String,
    pub(crate) verifier: String,
}

#[derive(Debug, thiserror::Error)]
pub enum AuthError {
    #[error("Microsoft sign-in is not available yet: {0}")]
    NotApproved(String),
    #[error("the sign-in answer does not belong to this attempt")]
    StateMismatch,
    #[error("this Microsoft account has no Xbox profile; create one at xbox.com and try again")]
    NoXboxAccount,
    #[error("Xbox Live is not available in this account's country")]
    XboxRegion,
    #[error("this is a child account; an adult must add it to a Microsoft family first")]
    ChildAccount,
    #[error("this account does not own Minecraft: Java Edition")]
    NoGame,
    #[error("this account has no Minecraft profile yet; start the official launcher once to create one")]
    NoProfile,
    #[error("{0}")]
    Invalid(String),
    #[error(transparent)]
    Fetch(#[from] FetchError),
}

pub trait AccountProvider: Send + Sync {
    fn kind(&self) -> AccountKind;
    fn status(&self) -> ProviderStatus;
    fn begin(&self) -> Result<SignInStart, AuthError>;
    /// `input` is the `code` from the browser redirect (Microsoft) or the player name (offline).
    /// `state` is the redirect's `state` parameter (ignored offline).
    fn finish(&self, start: &SignInStart, input: &str, state: &str) -> Result<Account, AuthError>;
    fn refresh(&self, account: &Account) -> Result<Account, AuthError>;
}

/// Where tokens are kept: the OS keychain in the app, memory in tests.
pub trait SecretStore: Send + Sync {
    fn get(&self, key: &str) -> Option<String>;
    fn set(&self, key: &str, value: &str) -> Result<(), String>;
    fn delete(&self, key: &str) -> Result<(), String>;
}

#[derive(Default)]
pub struct MemorySecrets(std::sync::Mutex<std::collections::HashMap<String, String>>);

impl SecretStore for MemorySecrets {
    fn get(&self, key: &str) -> Option<String> {
        self.0.lock().unwrap().get(key).cloned()
    }
    fn set(&self, key: &str, value: &str) -> Result<(), String> {
        self.0.lock().unwrap().insert(key.into(), value.into());
        Ok(())
    }
    fn delete(&self, key: &str) -> Result<(), String> {
        self.0.lock().unwrap().remove(key);
        Ok(())
    }
}

fn random_token(bytes: usize) -> String {
    let mut buf = vec![0u8; bytes];
    getrandom::fill(&mut buf).expect("OS random source");
    base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(buf)
}

pub fn pkce_challenge(verifier: &str) -> String {
    base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(Sha256::digest(verifier.as_bytes()))
}

fn url_encode(s: &str) -> String {
    let mut out = String::new();
    for b in s.bytes() {
        if b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_' | b'.' | b'~') {
            out.push(b as char);
        } else {
            out.push_str(&format!("%{b:02X}"));
        }
    }
    out
}

fn now() -> u64 {
    std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0)
}

// ---------------------------------------------------------------------------------------------
// Microsoft

pub const MS_AUTHORIZE: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize";
pub const MS_TOKEN: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
pub const XBL_AUTH: &str = "https://user.auth.xboxlive.com/user/authenticate";
pub const XSTS_AUTH: &str = "https://xsts.auth.xboxlive.com/xsts/authorize";
pub const MC_LOGIN: &str = "https://api.minecraftservices.com/authentication/login_with_xbox";
pub const MC_ENTITLEMENTS: &str = "https://api.minecraftservices.com/entitlements/mcstore";
pub const MC_PROFILE: &str = "https://api.minecraftservices.com/minecraft/profile";
const SCOPE: &str = "XboxLive.signin offline_access";

pub struct MicrosoftAuth {
    /// Our own Entra app's client id. `None` until Mojang approves it (issue #80).
    client_id: Option<String>,
    /// Loopback redirect, e.g. `http://localhost:28562/callback`, registered on the Entra app.
    redirect_uri: String,
    fetcher: Arc<dyn Fetcher>,
}

impl MicrosoftAuth {
    pub fn new(client_id: Option<String>, redirect_uri: impl Into<String>, fetcher: Arc<dyn Fetcher>) -> Self {
        Self { client_id: client_id.filter(|c| !c.trim().is_empty()), redirect_uri: redirect_uri.into(), fetcher }
    }

    fn client_id(&self) -> Result<&str, AuthError> {
        self.client_id
            .as_deref()
            .ok_or_else(|| AuthError::NotApproved("no approved Microsoft app is configured (issue #80)".into()))
    }

    fn post_json(&self, url: &str, body: Value) -> Result<Value, AuthError> {
        let bytes = self.fetcher.send(&Request::PostJson { url: url.into(), body })?;
        serde_json::from_slice(&bytes).map_err(|e| AuthError::Invalid(format!("{url}: {e}")))
    }

    fn get_bearer(&self, url: &str, token: &str) -> Result<Value, AuthError> {
        let bytes = self.fetcher.send(&Request::Get { url: url.into(), bearer: Some(token.into()) })?;
        serde_json::from_slice(&bytes).map_err(|e| AuthError::Invalid(format!("{url}: {e}")))
    }

    fn microsoft_token(&self, form: Vec<(&str, &str)>) -> Result<(String, Option<String>), AuthError> {
        let form = form.into_iter().map(|(k, v)| (k.to_string(), v.to_string())).collect();
        let bytes = self.fetcher.send(&Request::PostForm { url: MS_TOKEN.into(), form })?;
        let v: Value = serde_json::from_slice(&bytes).map_err(|e| AuthError::Invalid(e.to_string()))?;
        let access = v["access_token"].as_str().ok_or_else(|| AuthError::Invalid("no access_token".into()))?;
        Ok((access.to_string(), v["refresh_token"].as_str().map(str::to_string)))
    }

    /// Microsoft access token → Minecraft account. Shared by sign-in and refresh.
    fn minecraft_account(&self, ms_access: &str, refresh: Option<String>) -> Result<Account, AuthError> {
        let xbl = self.post_json(
            XBL_AUTH,
            json!({
                "Properties": { "AuthMethod": "RPS", "SiteName": "user.auth.xboxlive.com", "RpsTicket": format!("d={ms_access}") },
                "RelyingParty": "http://auth.xboxlive.com",
                "TokenType": "JWT"
            }),
        )?;
        let xbl_token = xbl["Token"].as_str().ok_or_else(|| AuthError::Invalid("no Xbox Live token".into()))?;

        let xsts = match self.post_json(
            XSTS_AUTH,
            json!({
                "Properties": { "SandboxId": "RETAIL", "UserTokens": [xbl_token] },
                "RelyingParty": "rp://api.minecraftservices.com/",
                "TokenType": "JWT"
            }),
        ) {
            Ok(v) => v,
            Err(AuthError::Fetch(FetchError::Status { status: 401, body, .. })) => return Err(xsts_error(&body)),
            Err(e) => return Err(e),
        };
        let xsts_token = xsts["Token"].as_str().ok_or_else(|| AuthError::Invalid("no XSTS token".into()))?;
        let uhs =
            xsts["DisplayClaims"]["xui"][0]["uhs"].as_str().ok_or_else(|| AuthError::Invalid("no user hash".into()))?;
        let xuid = xsts["DisplayClaims"]["xui"][0]["xid"].as_str().map(str::to_string);

        let login = self.post_json(MC_LOGIN, json!({ "identityToken": format!("XBL3.0 x={uhs};{xsts_token}") }))?;
        let mc_token =
            login["access_token"].as_str().ok_or_else(|| AuthError::Invalid("no Minecraft token".into()))?.to_string();
        let expires_in = login["expires_in"].as_u64().unwrap_or(86_400);

        let entitlements = self.get_bearer(MC_ENTITLEMENTS, &mc_token)?;
        let owns = entitlements["items"].as_array().is_some_and(|items| {
            items.iter().any(|i| matches!(i["name"].as_str(), Some("game_minecraft" | "product_minecraft")))
        });
        if !owns {
            return Err(AuthError::NoGame);
        }
        let profile = match self.get_bearer(MC_PROFILE, &mc_token) {
            Ok(p) => p,
            Err(AuthError::Fetch(FetchError::Status { status: 404, .. })) => return Err(AuthError::NoProfile),
            Err(e) => return Err(e),
        };
        Ok(Account {
            kind: AccountKind::Microsoft,
            name: profile["name"].as_str().ok_or(AuthError::NoProfile)?.to_string(),
            uuid: profile["id"].as_str().ok_or(AuthError::NoProfile)?.to_string(),
            xuid,
            access_token: mc_token,
            expires_at: now() + expires_in,
            refresh_token: refresh,
            skin_url: active_skin(&profile),
        })
    }
}

/// The URL of the profile's active skin, upgraded to https (the profile API answers with http).
pub fn active_skin(profile: &Value) -> Option<String> {
    let skins = profile["skins"].as_array()?;
    let skin = skins.iter().find(|s| s["state"].as_str() == Some("ACTIVE")).or(skins.first())?;
    let url = skin["url"].as_str()?;
    let url = url.strip_prefix("http://").map_or_else(|| url.to_string(), |rest| format!("https://{rest}"));
    url.starts_with("https://textures.minecraft.net/").then_some(url)
}

fn xsts_error(body: &str) -> AuthError {
    let code = serde_json::from_str::<Value>(body).ok().and_then(|v| v["XErr"].as_u64());
    match code {
        Some(2148916233) => AuthError::NoXboxAccount,
        Some(2148916235) => AuthError::XboxRegion,
        Some(2148916236..=2148916238) => AuthError::ChildAccount,
        _ => AuthError::Invalid(format!("Xbox sign-in refused: {body}")),
    }
}

impl AccountProvider for MicrosoftAuth {
    fn kind(&self) -> AccountKind {
        AccountKind::Microsoft
    }

    fn status(&self) -> ProviderStatus {
        match self.client_id() {
            Ok(_) => ProviderStatus::Ready,
            Err(e) => ProviderStatus::NotApproved { reason: e.to_string() },
        }
    }

    fn begin(&self) -> Result<SignInStart, AuthError> {
        let client_id = self.client_id()?;
        let verifier = random_token(48);
        let state = random_token(16);
        let url = format!(
            "{MS_AUTHORIZE}?client_id={}&response_type=code&redirect_uri={}&scope={}&code_challenge={}&code_challenge_method=S256&state={}&prompt=select_account",
            url_encode(client_id),
            url_encode(&self.redirect_uri),
            url_encode(SCOPE),
            pkce_challenge(&verifier),
            state
        );
        Ok(SignInStart { browser_url: Some(url), state, verifier })
    }

    fn finish(&self, start: &SignInStart, code: &str, state: &str) -> Result<Account, AuthError> {
        if state != start.state {
            return Err(AuthError::StateMismatch);
        }
        let client_id = self.client_id()?;
        let (access, refresh) = self.microsoft_token(vec![
            ("client_id", client_id),
            ("grant_type", "authorization_code"),
            ("code", code),
            ("redirect_uri", &self.redirect_uri),
            ("code_verifier", &start.verifier),
            ("scope", SCOPE),
        ])?;
        self.minecraft_account(&access, refresh)
    }

    fn refresh(&self, account: &Account) -> Result<Account, AuthError> {
        let client_id = self.client_id()?;
        let token = account
            .refresh_token
            .as_deref()
            .ok_or_else(|| AuthError::Invalid("no refresh token; sign in again".into()))?;
        let (access, refresh) = self.microsoft_token(vec![
            ("client_id", client_id),
            ("grant_type", "refresh_token"),
            ("refresh_token", token),
            ("scope", SCOPE),
        ])?;
        self.minecraft_account(&access, refresh.or_else(|| account.refresh_token.clone()))
    }
}

// ---------------------------------------------------------------------------------------------
// Offline (development only)

pub struct OfflineAuth;

/// The UUID Minecraft gives an offline player: Java's `UUID.nameUUIDFromBytes("OfflinePlayer:" + name)`.
pub fn offline_uuid(name: &str) -> String {
    use md5::{Digest as _, Md5};
    let mut h: [u8; 16] = Md5::digest(format!("OfflinePlayer:{name}").as_bytes()).into();
    h[6] = (h[6] & 0x0f) | 0x30;
    h[8] = (h[8] & 0x3f) | 0x80;
    crate::hash::to_hex(&h)
}

impl AccountProvider for OfflineAuth {
    fn kind(&self) -> AccountKind {
        AccountKind::Offline
    }
    fn status(&self) -> ProviderStatus {
        ProviderStatus::Ready
    }
    fn begin(&self) -> Result<SignInStart, AuthError> {
        Ok(SignInStart { browser_url: None, state: String::new(), verifier: String::new() })
    }
    fn finish(&self, _start: &SignInStart, name: &str, _state: &str) -> Result<Account, AuthError> {
        let name = name.trim();
        if !(3..=16).contains(&name.len()) || !name.chars().all(|c| c.is_ascii_alphanumeric() || c == '_') {
            return Err(AuthError::Invalid("a name has 3 to 16 letters, digits or _".into()));
        }
        Ok(Account {
            kind: AccountKind::Offline,
            name: name.to_string(),
            uuid: offline_uuid(name),
            xuid: None,
            access_token: "0".into(),
            expires_at: u64::MAX,
            refresh_token: None,
            skin_url: None,
        })
    }
    fn refresh(&self, account: &Account) -> Result<Account, AuthError> {
        Ok(account.clone())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fetch::MemoryFetcher;

    #[test]
    fn offline_uuid_matches_java() {
        // UUID.nameUUIDFromBytes("OfflinePlayer:Notch".getBytes(UTF_8))
        assert_eq!(offline_uuid("Notch"), "b50ad385829d3141a2167e7d7539ba7f");
        let a = OfflineAuth.finish(&OfflineAuth.begin().unwrap(), "Dev_Player", "").unwrap();
        assert_eq!(a.kind, AccountKind::Offline);
        assert!(OfflineAuth.finish(&OfflineAuth.begin().unwrap(), "no spaces!", "").is_err());
    }

    #[test]
    fn microsoft_is_not_approved_without_a_client_id() {
        let ms = MicrosoftAuth::new(None, "http://localhost:28562/callback", Arc::new(MemoryFetcher::new()));
        assert!(matches!(ms.status(), ProviderStatus::NotApproved { .. }));
        assert!(matches!(ms.begin(), Err(AuthError::NotApproved(_))));
    }

    fn chain() -> MemoryFetcher {
        MemoryFetcher::new()
            .with(MS_TOKEN, r#"{"access_token":"ms","refresh_token":"r1"}"#)
            .with(XBL_AUTH, r#"{"Token":"xbl","DisplayClaims":{"xui":[{"uhs":"h"}]}}"#)
            .with(XSTS_AUTH, r#"{"Token":"xsts","DisplayClaims":{"xui":[{"uhs":"h","xid":"123"}]}}"#)
            .with(MC_LOGIN, r#"{"access_token":"mc","expires_in":86400}"#)
            .with(MC_ENTITLEMENTS, r#"{"items":[{"name":"product_minecraft"},{"name":"game_minecraft"}]}"#)
            .with(MC_PROFILE, r#"{"id":"0123456789abcdef0123456789abcdef","name":"Player"}"#)
    }

    #[test]
    fn microsoft_chain_end_to_end() {
        let fetcher = Arc::new(chain());
        let ms = MicrosoftAuth::new(Some("cid".into()), "http://localhost:28562/callback", fetcher.clone());
        let start = ms.begin().unwrap();
        let url = start.browser_url.clone().unwrap();
        assert!(
            url.starts_with(MS_AUTHORIZE)
                && url.contains("code_challenge_method=S256")
                && url.contains("scope=XboxLive.signin%20offline_access")
        );
        assert!(matches!(ms.finish(&start, "code", "wrong"), Err(AuthError::StateMismatch)));
        let account = ms.finish(&start, "code", &start.state).unwrap();
        assert_eq!((account.name.as_str(), account.access_token.as_str()), ("Player", "mc"));
        assert_eq!(account.xuid.as_deref(), Some("123"));
        assert!(!format!("{account:?}").contains("mc\""), "tokens stay out of Debug output");

        let requests = fetcher.requested();
        match &requests[0] {
            Request::PostForm { form, .. } => {
                assert!(form.contains(&("code_verifier".into(), start.verifier.clone())));
            }
            other => panic!("{other:?}"),
        }
        match &requests[3] {
            Request::PostJson { body, .. } => assert_eq!(body["identityToken"], "XBL3.0 x=h;xsts"),
            other => panic!("{other:?}"),
        }
        let refreshed = ms.refresh(&account).unwrap();
        assert_eq!(refreshed.refresh_token.as_deref(), Some("r1"));
    }

    #[test]
    fn microsoft_errors_are_explained() {
        let ms = |f: MemoryFetcher| MicrosoftAuth::new(Some("cid".into()), "http://localhost/cb", Arc::new(f));
        let start_and_finish = |m: MicrosoftAuth| {
            let s = m.begin().unwrap();
            m.finish(&s, "code", &s.state.clone())
        };
        let no_xbox = chain().with_status(XSTS_AUTH, 401, r#"{"XErr":2148916233}"#);
        assert!(matches!(start_and_finish(ms(no_xbox)), Err(AuthError::NoXboxAccount)));
        let child = chain().with_status(XSTS_AUTH, 401, r#"{"XErr":2148916238}"#);
        assert!(matches!(start_and_finish(ms(child)), Err(AuthError::ChildAccount)));
        let no_game = chain().with(MC_ENTITLEMENTS, r#"{"items":[]}"#);
        assert!(matches!(start_and_finish(ms(no_game)), Err(AuthError::NoGame)));
        let no_profile = chain().with_status(MC_PROFILE, 404, "{}");
        assert!(matches!(start_and_finish(ms(no_profile)), Err(AuthError::NoProfile)));
    }

    #[test]
    fn pkce_is_base64url_sha256_without_padding() {
        assert_eq!(
            pkce_challenge("dBjftJeZ4CVP-mJ92K1jYUDJ_sDy0qdM2UXDpgAQtFk"),
            "2rVXEYzJTwOx4ZxCXXeD5c_pMm1SL12X1KXrZzLIiMg"
        );
    }

    #[test]
    fn active_skin_is_https_and_from_mojang() {
        let p: Value = serde_json::from_str(
            r#"{"skins":[{"state":"INACTIVE","url":"http://textures.minecraft.net/texture/old"},
                {"state":"ACTIVE","url":"http://textures.minecraft.net/texture/abc"}]}"#,
        )
        .unwrap();
        assert_eq!(active_skin(&p).as_deref(), Some("https://textures.minecraft.net/texture/abc"));
        let elsewhere: Value =
            serde_json::from_str(r#"{"skins":[{"state":"ACTIVE","url":"https://evil.example/x"}]}"#).unwrap();
        assert_eq!(active_skin(&elsewhere), None);
        assert_eq!(active_skin(&serde_json::json!({})), None);
    }
}
