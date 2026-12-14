//! The network seam. Everything that downloads goes through [`Fetcher`], so tests and the
//! offline build use [`MemoryFetcher`] and only the app wires in [`HttpFetcher`].

use std::collections::HashMap;
use std::sync::Mutex;

#[derive(Debug, thiserror::Error)]
pub enum FetchError {
    #[error("{url}: HTTP {status}")]
    Status { url: String, status: u16, body: String },
    #[error("{url}: {message}")]
    Network { url: String, message: String },
    #[error("{url}: not available offline")]
    NotFound { url: String },
}

impl FetchError {
    pub fn status(&self) -> Option<u16> {
        match self {
            FetchError::Status { status, .. } => Some(*status),
            _ => None,
        }
    }
}

/// One HTTP request. Only what the launcher needs: GET, and POST with a JSON or form body.
#[derive(Debug, Clone, PartialEq)]
pub enum Request {
    Get { url: String, bearer: Option<String> },
    PostJson { url: String, body: serde_json::Value },
    PostForm { url: String, form: Vec<(String, String)> },
}

impl Request {
    pub fn get(url: impl Into<String>) -> Self {
        Request::Get { url: url.into(), bearer: None }
    }
    pub fn url(&self) -> &str {
        match self {
            Request::Get { url, .. } | Request::PostJson { url, .. } | Request::PostForm { url, .. } => url,
        }
    }
}

pub trait Fetcher: Send + Sync {
    /// Sends the request and returns the body of a 2xx answer; anything else is an error.
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError>;

    fn get(&self, url: &str) -> Result<Vec<u8>, FetchError> {
        self.send(&Request::get(url))
    }

    fn json<T: serde::de::DeserializeOwned>(&self, request: &Request) -> Result<T, FetchError>
    where
        Self: Sized,
    {
        let body = self.send(request)?;
        serde_json::from_slice(&body)
            .map_err(|e| FetchError::Network { url: request.url().to_string(), message: format!("bad JSON: {e}") })
    }
}

/// Answers from a fixed table, and records what was asked. For tests and offline runs.
#[derive(Default)]
pub struct MemoryFetcher {
    answers: HashMap<String, Result<Vec<u8>, (u16, String)>>,
    pub requests: Mutex<Vec<Request>>,
}

impl MemoryFetcher {
    pub fn new() -> Self {
        Self::default()
    }
    pub fn with(mut self, url: &str, body: impl Into<Vec<u8>>) -> Self {
        self.answers.insert(url.to_string(), Ok(body.into()));
        self
    }
    pub fn with_status(mut self, url: &str, status: u16, body: &str) -> Self {
        self.answers.insert(url.to_string(), Err((status, body.to_string())));
        self
    }
    pub fn requested(&self) -> Vec<Request> {
        self.requests.lock().unwrap().clone()
    }
}

impl Fetcher for MemoryFetcher {
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
        self.requests.lock().unwrap().push(request.clone());
        let url = request.url().to_string();
        match self.answers.get(&url) {
            Some(Ok(body)) => Ok(body.clone()),
            Some(Err((status, body))) => Err(FetchError::Status { url, status: *status, body: body.clone() }),
            None => Err(FetchError::NotFound { url }),
        }
    }
}

/// Real HTTP through ureq (rustls, no OpenSSL).
#[cfg(feature = "http")]
pub struct HttpFetcher {
    agent: ureq::Agent,
}

#[cfg(feature = "http")]
impl HttpFetcher {
    pub fn new(user_agent: &str) -> Self {
        let config = ureq::Agent::config_builder()
            .user_agent(user_agent)
            .http_status_as_error(false)
            .timeout_global(Some(std::time::Duration::from_secs(120)))
            .build();
        Self { agent: config.into() }
    }
}

#[cfg(feature = "http")]
impl Fetcher for HttpFetcher {
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
        let url = request.url().to_string();
        let net = |e: ureq::Error| FetchError::Network { url: url.clone(), message: e.to_string() };
        let response = match request {
            Request::Get { url, bearer } => {
                let mut r = self.agent.get(url);
                if let Some(token) = bearer {
                    r = r.header("Authorization", &format!("Bearer {token}"));
                }
                r.call().map_err(net)?
            }
            Request::PostJson { url, body } => self
                .agent
                .post(url)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .send(serde_json::to_vec(body).expect("JSON value"))
                .map_err(net)?,
            Request::PostForm { url, form } => {
                let pairs: Vec<(&str, &str)> = form.iter().map(|(k, v)| (k.as_str(), v.as_str())).collect();
                self.agent.post(url).send_form(pairs).map_err(net)?
            }
        };
        let status = response.status().as_u16();
        let body = response.into_body().with_config().limit(512 * 1024 * 1024).read_to_vec().map_err(net)?;
        if (200..300).contains(&status) {
            Ok(body)
        } else {
            Err(FetchError::Status { url, status, body: String::from_utf8_lossy(&body).chars().take(500).collect() })
        }
    }
}
