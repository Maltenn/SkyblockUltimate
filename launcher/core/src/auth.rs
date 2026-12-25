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
    /// Minecraft access token (`${auth_access_token}`). Secret: never serialized, so it cannot reach the
    /// page, a file or an event by accident.
    #[serde(skip_serializing, default)]
    pub access_token: String,
    /// Unix seconds.
    pub expires_at: u64,
    /// Microsoft refresh token. Secret: only in the OS keychain ([`save_token`]), never serialized.
    #[serde(skip_serializing, default)]
    pub refresh_token: Option<String>,
    /// The active skin's texture URL (https), for the player head; none for offline accounts.
    #[serde(default)]
    pub skin_url: Option<String>,
}

impl Account {
    /// Whether the game should not be started with this token. It lives about a day, and every time the player
    /// joins a server it is needed again, so it must outlast an evening, not only the start.
    pub fn is_stale(&self) -> bool {
        const EVENING: u64 = 6 * 3600;
        self.expires_at < now().saturating_add(EVENING)
    }

    /// The token does not work any more at all.
    pub fn is_expired(&self) -> bool {
        self.expires_at <= now()
    }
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
#[derive(Clone)]
pub struct SignInStart {
    /// Page to open in the system browser; `None` for the offline stub (asks for a name instead).
    pub browser_url: Option<String>,
    pub state: String,
    pub(crate) verifier: String,
}

/// Leaves out the PKCE verifier and the state (the URL carries the state too).
impl std::fmt::Debug for SignInStart {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("SignInStart").field("browser", &self.browser_url.is_some()).finish_non_exhaustive()
    }
}

#[derive(Debug, thiserror::Error)]
pub enum AuthError {
    #[error("Microsoft sign-in is not available yet: {0}")]
    NotApproved(String),
    /// Microsoft no longer accepts the saved sign-in: too old, the password changed, or access taken back.
    #[error("Your sign-in has expired. Sign in again.")]
    Expired,
    #[error("That was an older sign-in page. Try again.")]
    StateMismatch,
    #[error("This Microsoft account has no Xbox profile. Create one at xbox.com, then sign in again.")]
    NoXboxAccount,
    #[error("Xbox Live isn't available in this account's country.")]
    XboxRegion,
    #[error("This is a child account. A parent must add it to a Microsoft family first.")]
    ChildAccount,
    #[error(
        "This account can't play Minecraft: Java Edition: not bought, or its Game Pass has ended. Sign in with one that can."
    )]
    NoGame,
    #[error("This account has no Minecraft name yet. Choose one on minecraft.net, then sign in again.")]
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

/// Windows keeps at most 2560 bytes per entry, stored as UTF-16, and Microsoft sets no limit on how
/// long a refresh token is. One that is too long goes into several entries; otherwise the player would
/// have to sign in at every start and nobody would know why.
const PART: usize = 1000;
const PARTS: &str = "parts:";
const MOST_PARTS: usize = 16;

/// Saves a token under `key`, in parts if it is long.
pub fn save_token(store: &dyn SecretStore, key: &str, token: &str) -> Result<(), String> {
    if token.len() <= PART {
        return store.set(key, token);
    }
    let chars: Vec<char> = token.chars().collect();
    let parts: Vec<String> = chars.chunks(PART).map(|c| c.iter().collect()).collect();
    if parts.len() > MOST_PARTS {
        return Err("token too long".into());
    }
    for (i, part) in parts.iter().enumerate() {
        store.set(&format!("{key}.{i}"), part)?;
    }
    store.set(key, &format!("{PARTS}{}", parts.len()))
}

/// What [`save_token`] saved; `None` when it is missing or incomplete.
pub fn load_token(store: &dyn SecretStore, key: &str) -> Option<String> {
    let value = store.get(key).filter(|v| !v.trim().is_empty())?;
    match value.strip_prefix(PARTS) {
        None => Some(value),
        Some(n) => {
            let n = n.parse().ok().filter(|n| *n <= MOST_PARTS)?;
            (0..n).map(|i| store.get(&format!("{key}.{i}"))).collect()
        }
    }
}

pub fn delete_token(store: &dyn SecretStore, key: &str) -> Result<(), String> {
    for i in 0..MOST_PARTS {
        if store.get(&format!("{key}.{i}")).is_some() {
            store.delete(&format!("{key}.{i}"))?;
        }
    }
    store.delete(key)
}

impl AuthError {
    /// Microsoft and Mojang answered, and this account cannot play (any more), for one because its Game Pass
    /// ended. Unlike a broken answer, that also ends playing offline with it.
    pub fn cannot_play(&self) -> bool {
        matches!(self, AuthError::NoGame | AuthError::NoProfile)
    }
}

/// What became of signing back in with the saved token.
#[derive(Debug)]
pub enum Restored {
    SignedIn(Box<Account>),
    /// Nothing is saved, or it does not count any more (and is forgotten now).
    Nothing,
    /// The servers cannot be reached, are busy or said no; the token is kept for the next try.
    NotNow(FetchError),
    /// Another answer, like an account without the game: kept, but trying again does not help.
    Refused(AuthError),
}

/// Signs back in with the refresh token saved under `key`. Only Microsoft's own no forgets it.
pub fn restore(provider: &dyn AccountProvider, store: &dyn SecretStore, key: &str) -> Restored {
    let Some(token) = load_token(store, key) else { return Restored::Nothing };
    let stub = Account {
        kind: provider.kind(),
        name: String::new(),
        uuid: String::new(),
        xuid: None,
        access_token: String::new(),
        expires_at: 0,
        refresh_token: Some(token),
        skin_url: None,
    };
    match provider.refresh(&stub) {
        // Signed out, or signed in as somebody else, while Microsoft was asked: this answer is not wanted any more.
        Ok(_) if load_token(store, key) != stub.refresh_token => Restored::Nothing,
        Ok(account) => Restored::SignedIn(Box::new(account)),
        Err(AuthError::Expired) => {
            let _ = delete_token(store, key);
            Restored::Nothing
        }
        Err(AuthError::Fetch(e)) => Restored::NotNow(e),
        Err(e) => Restored::Refused(e),
    }
}

/// Seconds before try number `n` (from 0) to sign back in: quickly at first, then every five minutes for as long
/// as the launcher is open.
pub fn restore_wait(n: usize) -> u64 {
    [0, 10, 30, 60, 120].get(n).copied().unwrap_or(300)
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

/// A version 4 UUID with dashes, as other launchers send for a request id.
fn random_uuid() -> String {
    let mut b = [0u8; 16];
    getrandom::fill(&mut b).expect("OS random source");
    b[6] = (b[6] & 0x0f) | 0x40;
    b[8] = (b[8] & 0x3f) | 0x80;
    let h = crate::hash::to_hex(&b);
    format!("{}-{}-{}-{}-{}", &h[..8], &h[8..12], &h[12..16], &h[16..20], &h[20..])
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
/// The licences the account can play with now (Prism Launcher's endpoint). Unlike `entitlements/mcstore` it
/// lists Xbox Game Pass as `game_minecraft` while the subscription runs, and drops it when it ends. Sent with
/// `?requestId=<random UUID>`.
pub const MC_ENTITLEMENTS: &str = "https://api.minecraftservices.com/entitlements/license";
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
        let bytes = self.fetcher.send(&Request::PostForm { url: MS_TOKEN.into(), form }).map_err(|e| match &e {
            // OAuth's two answers for "ask the player again" (the body may be cut, so no JSON here).
            FetchError::Status { status: 400 | 401, body, .. }
                if body.contains("\"invalid_grant\"") || body.contains("\"interaction_required\"") =>
            {
                AuthError::Expired
            }
            _ => AuthError::Fetch(e),
        })?;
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

        let entitlements = self.get_bearer(&format!("{MC_ENTITLEMENTS}?requestId={}", random_uuid()), &mc_token)?;
        // A current licence is the proof: bought (`product_minecraft`) or playable now (`game_minecraft`, which is
        // also how a running Game Pass shows). A profile alone is not: it stays after Game Pass ends.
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

/// The URL of the profile's active skin, upgraded to https (the profile API answers with http). Only
/// `https://textures.minecraft.net/texture/<hex id>`: nothing else is fetched with it.
pub fn active_skin(profile: &Value) -> Option<String> {
    let skins = profile["skins"].as_array()?;
    let skin = skins.iter().find(|s| s["state"].as_str() == Some("ACTIVE")).or(skins.first())?;
    let url = skin["url"].as_str()?;
    let rest = url.strip_prefix("http://").or_else(|| url.strip_prefix("https://"))?;
    let id = rest.strip_prefix("textures.minecraft.net/texture/")?;
    (!id.is_empty() && id.len() <= 128 && id.bytes().all(|b| b.is_ascii_hexdigit()))
        .then(|| format!("https://textures.minecraft.net/texture/{id}"))
}

fn xsts_error(body: &str) -> AuthError {
    let code = serde_json::from_str::<Value>(body).ok().and_then(|v| v["XErr"].as_u64());
    match code {
        Some(2148916233) => AuthError::NoXboxAccount,
        Some(2148916235) => AuthError::XboxRegion,
        Some(2148916236..=2148916238) => AuthError::ChildAccount,
        Some(code) => AuthError::Invalid(format!("Xbox refused the sign-in (code {code}). Try again later.")),
        None => AuthError::Invalid("Xbox refused the sign-in. Try again later.".into()),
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
        assert!(!format!("{start:?}").contains(&start.verifier) && !format!("{start:?}").contains(&start.state));
        let json = serde_json::to_string(&account).unwrap();
        assert!(!json.contains("\"mc\"") && !json.contains("r1"), "tokens are never serialized: {json}");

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
    fn the_saved_sign_in_is_kept_until_microsoft_refuses_it() {
        let try_with = |fetcher: MemoryFetcher| {
            let store = MemorySecrets::default();
            save_token(&store, "k", "saved").unwrap();
            let auth = MicrosoftAuth::new(Some("id".into()), "http://localhost:1/callback", Arc::new(fetcher));
            let result = restore(&auth, &store, "k");
            (result, load_token(&store, "k").is_some())
        };
        let answers = || {
            MemoryFetcher::new()
                .with(MS_TOKEN, r#"{"access_token":"ms"}"#)
                .with(XBL_AUTH, r#"{"Token":"xbl"}"#)
                .with(XSTS_AUTH, r#"{"Token":"x","DisplayClaims":{"xui":[{"uhs":"h"}]}}"#)
                .with(MC_LOGIN, r#"{"access_token":"mc","expires_in":86400}"#)
                .with(MC_ENTITLEMENTS, r#"{"items":[{"name":"game_minecraft"}]}"#)
                .with(MC_PROFILE, r#"{"id":"u","name":"Player"}"#)
        };
        assert!(matches!(try_with(answers()), (Restored::SignedIn(a), true) if a.name == "Player"));
        assert!(matches!(try_with(answers().with_status(MC_LOGIN, 503, "")), (Restored::NotNow(_), true)));
        assert!(matches!(try_with(answers().with_status(MS_TOKEN, 429, "")), (Restored::NotNow(_), true)));
        assert!(matches!(try_with(answers().with(MC_ENTITLEMENTS, "{}")), (Restored::Refused(_), true)));
        let no = answers().with_status(MS_TOKEN, 400, r#"{"error":"invalid_grant"}"#);
        assert!(matches!(try_with(no), (Restored::Nothing, false)));
        assert!([5, 6, 500].iter().all(|n| restore_wait(*n) == 300), "it never gives up");
    }

    /// Microsoft answers, but meanwhile the player did something with the saved sign-in.
    struct Meanwhile<'a>(&'a MemorySecrets, fn(&MemorySecrets));

    impl AccountProvider for Meanwhile<'_> {
        fn kind(&self) -> AccountKind {
            AccountKind::Microsoft
        }
        fn status(&self) -> ProviderStatus {
            ProviderStatus::Ready
        }
        fn begin(&self) -> Result<SignInStart, AuthError> {
            Err(AuthError::Expired)
        }
        fn finish(&self, _: &SignInStart, _: &str, _: &str) -> Result<Account, AuthError> {
            Err(AuthError::Expired)
        }
        fn refresh(&self, account: &Account) -> Result<Account, AuthError> {
            (self.1)(self.0);
            Ok(account.clone())
        }
    }

    #[test]
    fn signing_out_while_microsoft_answers_stays_signed_out() {
        let after = |act: fn(&MemorySecrets)| {
            let store = MemorySecrets::default();
            save_token(&store, "k", "saved").unwrap();
            (restore(&Meanwhile(&store, act), &store, "k"), load_token(&store, "k"))
        };
        assert!(matches!(after(|_| {}), (Restored::SignedIn(_), Some(_))));
        assert!(matches!(after(|s| delete_token(s, "k").unwrap()), (Restored::Nothing, None)));
        let other = after(|s| save_token(s, "k", "other").unwrap());
        assert!(matches!(other, (Restored::Nothing, Some(t)) if t == "other"), "the other account's sign-in stays");
    }

    #[test]
    fn only_a_clear_no_ends_playing_offline() {
        assert!(AuthError::NoGame.cannot_play() && AuthError::NoProfile.cannot_play());
        assert!(!AuthError::Invalid("a login page of the hotel".into()).cannot_play());
        assert!(!AuthError::Fetch(FetchError::Network { url: "u".into(), message: "dns".into() }).cannot_play());
    }

    #[test]
    fn the_licence_request_has_a_uuid() {
        let fetcher = Arc::new(chain());
        let ms = MicrosoftAuth::new(Some("cid".into()), "http://localhost/cb", fetcher.clone());
        let start = ms.begin().unwrap();
        ms.finish(&start, "code", &start.state).unwrap();
        let requests = fetcher.requested();
        let id =
            requests.iter().find_map(|r| r.url().strip_prefix(MC_ENTITLEMENTS)?.strip_prefix("?requestId=")).unwrap();
        assert_eq!(id.split('-').map(str::len).collect::<Vec<_>>(), [8, 4, 4, 4, 12], "{id}");
        assert!(id.chars().all(|c| c == '-' || c.is_ascii_hexdigit()) && id.as_bytes()[14] == b'4', "{id}");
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
        // A profile alone (left after Game Pass ended) is no licence.
        let no_game = chain().with(MC_ENTITLEMENTS, r#"{"items":[]}"#);
        assert!(matches!(start_and_finish(ms(no_game)), Err(AuthError::NoGame)));
        let game_pass = chain().with(MC_ENTITLEMENTS, r#"{"items":[{"name":"game_minecraft","source":"GAMEPASS"}]}"#);
        assert!(matches!(start_and_finish(ms(game_pass)), Ok(a) if a.name == "Player"));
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
        for bad in [
            "https://evil.example/x",
            "https://textures.minecraft.net.evil.example/texture/abc",
            "https://textures.minecraft.net@evil.example/texture/abc",
            "https://textures.minecraft.net/texture/../../x",
            "https://textures.minecraft.net/texture/abc?x=1",
            "ftp://textures.minecraft.net/texture/abc",
            "https://textures.minecraft.net/texture/",
        ] {
            let elsewhere = serde_json::json!({"skins":[{"state":"ACTIVE","url":bad}]});
            assert_eq!(active_skin(&elsewhere), None, "{bad}");
        }
        assert_eq!(active_skin(&serde_json::json!({})), None);
    }

    #[test]
    fn only_a_refused_token_means_sign_in_again() {
        let account = |f: MemoryFetcher| {
            let ms = MicrosoftAuth::new(Some("cid".into()), "http://localhost/cb", Arc::new(f));
            let mut a = OfflineAuth.finish(&OfflineAuth.begin().unwrap(), "Player", "").unwrap();
            a.refresh_token = Some("r0".into());
            ms.refresh(&a)
        };
        let revoked = r#"{"error":"invalid_grant","error_description":"AADSTS70000: The provided value for..."#;
        assert!(matches!(account(chain().with_status(MS_TOKEN, 400, revoked)), Err(AuthError::Expired)));
        for (url, status) in [(MS_TOKEN, 429), (MS_TOKEN, 503), (MC_LOGIN, 429), (MC_PROFILE, 429), (XBL_AUTH, 400)] {
            let e = account(chain().with_status(url, status, "")).unwrap_err();
            assert!(matches!(&e, AuthError::Fetch(f) if f.status() == Some(status)), "{url} {status}: {e}");
        }
        assert!(matches!(account(chain().with(MS_TOKEN, "<html>")), Err(AuthError::Invalid(_))));
    }

    #[test]
    fn a_token_must_last_the_evening() {
        let mut a = OfflineAuth.finish(&OfflineAuth.begin().unwrap(), "Player", "").unwrap();
        assert!(!a.is_stale() && !a.is_expired(), "offline accounts never expire");
        a.expires_at = now() + 24 * 3600;
        assert!(!a.is_stale());
        a.expires_at = now() + 3600;
        assert!(a.is_stale() && !a.is_expired());
        a.expires_at = now() - 1;
        assert!(a.is_stale() && a.is_expired());
    }

    /// Refuses what Windows' Credential Manager refuses.
    struct WindowsLike(MemorySecrets);

    impl SecretStore for WindowsLike {
        fn get(&self, key: &str) -> Option<String> {
            self.0.get(key)
        }
        fn set(&self, key: &str, value: &str) -> Result<(), String> {
            if value.encode_utf16().count() * 2 > 2560 { Err("too long".into()) } else { self.0.set(key, value) }
        }
        fn delete(&self, key: &str) -> Result<(), String> {
            self.0.delete(key)
        }
    }

    #[test]
    fn long_tokens_fit_the_windows_keychain() {
        let store = WindowsLike(MemorySecrets::default());
        for token in ["short".to_string(), "abcdefghij".repeat(420), "M.C1_".to_string()] {
            save_token(&store, "k", &token).unwrap();
            assert_eq!(load_token(&store, "k"), Some(token));
        }
        save_token(&store, "k", &"x".repeat(3000)).unwrap();
        store.delete("k.1").unwrap();
        assert_eq!(load_token(&store, "k"), None, "a missing part");
        delete_token(&store, "k").unwrap();
        assert!(store.0.0.lock().unwrap().is_empty(), "nothing of the token stays behind");
        for damaged in ["", "  ", "parts:", "parts:x", "parts:999999999999"] {
            store.set("k", damaged).unwrap();
            assert_eq!(load_token(&store, "k"), None, "{damaged:?}");
        }
    }
}
