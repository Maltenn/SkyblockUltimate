//! The network seam. Everything that downloads goes through [`Fetcher`], so tests and the
//! offline build use [`MemoryFetcher`] and only the app wires in [`HttpFetcher`].

use std::collections::HashMap;
use std::sync::Mutex;
#[cfg(feature = "http")]
use std::time::Duration;

#[derive(Debug, thiserror::Error)]
pub enum FetchError {
    #[error("{}", refused(.url, *.status))]
    Status { url: String, status: u16, body: String },
    #[error("Can't reach {}. Check your internet connection and try again. ({message})", host(.url))]
    Network { url: String, message: String },
    #[error("{url}: not available offline")]
    NotFound { url: String },
}

/// The server's name: enough for the player, and nothing from the rest of the address shows up.
fn host(url: &str) -> &str {
    url.split_once("://").map_or(url, |(_, rest)| rest).split('/').next().unwrap_or(url)
}

fn refused(url: &str, status: u16) -> String {
    let host = host(url);
    match status {
        408 | 429 | 500.. => format!("{host} is busy or down right now ({status}). Try again in a few minutes."),
        404 | 410 => format!("{host} doesn't have this file ({status}). Try again later."),
        _ => format!("{host} refused the request ({status}). Try again later."),
    }
}

impl FetchError {
    pub fn status(&self) -> Option<u16> {
        match self {
            FetchError::Status { status, .. } => Some(*status),
            _ => None,
        }
    }

    /// Worth asking again: the connection broke, or the server is busy or down.
    pub fn is_passing(&self) -> bool {
        match self {
            FetchError::Network { .. } => true,
            FetchError::Status { status, .. } => matches!(status, 408 | 429 | 500..),
            FetchError::NotFound { .. } => false,
        }
    }
}

/// One HTTP request. Only what the launcher needs: GET, and POST with a JSON or form body.
/// `Debug` shows the address and field names only: bearer tokens, refresh tokens and codes stay out.
#[derive(Clone, PartialEq)]
pub enum Request {
    Get { url: String, bearer: Option<String> },
    PostJson { url: String, body: serde_json::Value },
    PostForm { url: String, form: Vec<(String, String)> },
}

impl std::fmt::Debug for Request {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Request::Get { url, bearer } => {
                f.debug_struct("Get").field("url", url).field("bearer", &bearer.as_ref().map(|_| "<token>")).finish()
            }
            Request::PostJson { url, .. } => {
                f.debug_struct("PostJson").field("url", url).field("body", &"<hidden>").finish()
            }
            Request::PostForm { url, form } => f
                .debug_struct("PostForm")
                .field("url", url)
                .field("form", &form.iter().map(|(k, _)| k.as_str()).collect::<Vec<_>>())
                .finish(),
        }
    }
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
        // An answer may be set for the address without its query (a random `requestId`, for one).
        let answer = self.answers.get(&url).or_else(|| self.answers.get(url.split('?').next().unwrap_or(&url)));
        match answer {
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
    /// Waits before a GET that failed for a passing reason is sent again. A first install is
    /// thousands of files; one dropped connection must not end it.
    retries: Vec<Duration>,
}

#[cfg(feature = "http")]
impl HttpFetcher {
    pub fn new(user_agent: &str) -> Self {
        Self::with(user_agent, Duration::from_secs(30), vec![Duration::from_secs(1), Duration::from_secs(3)])
    }

    /// `silence` is how long a connection may bring nothing. There is no limit on a whole download: Java
    /// and the game are large files, and a slow connection that keeps going gets there.
    fn with(user_agent: &str, silence: Duration, retries: Vec<Duration>) -> Self {
        let config = ureq::Agent::config_builder()
            .user_agent(user_agent)
            .http_status_as_error(false)
            .timeout_resolve(Some(Duration::from_secs(15)))
            .timeout_connect(Some(Duration::from_secs(15)))
            .timeout_per_read(Some(silence))
            .timeout_per_write(Some(silence))
            .build();
        Self { agent: config.into(), retries }
    }

    fn once(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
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

#[cfg(feature = "http")]
impl Fetcher for HttpFetcher {
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
        let mut waits = self.retries.iter();
        loop {
            match self.once(request) {
                Err(e) if e.is_passing() && matches!(request, Request::Get { .. }) => match waits.next() {
                    Some(wait) => std::thread::sleep(*wait),
                    None => return Err(e),
                },
                result => return result,
            }
        }
    }
}

#[cfg(all(test, feature = "http"))]
mod tests {
    use super::*;
    use std::io::{BufRead, BufReader, Read, Write};
    use std::net::TcpListener;

    /// A server that gives one answer per connection, in order: raw bytes, each after a wait.
    fn serve(answers: Vec<Vec<(u64, String)>>) -> (String, std::thread::JoinHandle<usize>) {
        let listener = TcpListener::bind("127.0.0.1:0").unwrap();
        let url = format!("http://{}/file", listener.local_addr().unwrap());
        let server = std::thread::spawn(move || {
            let mut served = 0;
            for answer in answers {
                let (mut stream, _) = listener.accept().unwrap();
                let mut reader = BufReader::new(stream.try_clone().unwrap());
                let mut line = String::new();
                let mut body = 0;
                while reader.read_line(&mut line).unwrap() > 2 {
                    if let Some(length) = line.to_ascii_lowercase().strip_prefix("content-length:") {
                        body = length.trim().parse().unwrap();
                    }
                    line.clear();
                }
                // Closing with a posted form still unread resets the connection on Windows, before the answer is read.
                reader.read_exact(&mut vec![0; body]).unwrap();
                served += 1;
                for (wait, text) in answer {
                    std::thread::sleep(Duration::from_millis(wait));
                    if stream.write_all(text.as_bytes()).is_err() {
                        break;
                    }
                }
            }
            served
        });
        (url, server)
    }

    fn answer(status: &str, body: &str) -> Vec<(u64, String)> {
        let len = body.len();
        vec![(0, format!("HTTP/1.1 {status}\r\nContent-Length: {len}\r\nConnection: close\r\n\r\n{body}"))]
    }

    fn fetcher(retries: usize) -> HttpFetcher {
        HttpFetcher::with("test", Duration::from_millis(400), vec![Duration::from_millis(1); retries])
    }

    #[test]
    fn a_slow_download_that_keeps_going_is_fine_but_silence_is_not() {
        let mut slow = vec![(0, "HTTP/1.1 200 OK\r\nContent-Length: 8\r\nConnection: close\r\n\r\n".to_string())];
        slow.extend((0..8).map(|_| (100, "x".to_string())));
        let (url, server) = serve(vec![slow]);
        assert_eq!(fetcher(0).get(&url).unwrap(), b"xxxxxxxx", "longer in all than one silence may be");
        server.join().unwrap();

        let silent = vec![
            (0, "HTTP/1.1 200 OK\r\nContent-Length: 8\r\nConnection: close\r\n\r\nxx".to_string()),
            (1500, "xxxxxx".to_string()),
        ];
        let (url, server) = serve(vec![silent]);
        assert!(matches!(fetcher(0).get(&url), Err(FetchError::Network { .. })));
        server.join().unwrap();
    }

    #[test]
    fn broken_connections_and_busy_servers_are_asked_again() {
        let cut = vec![(0, "HTTP/1.1 200 OK\r\nContent-Length: 10\r\nConnection: close\r\n\r\nhal".to_string())];
        let (url, server) = serve(vec![cut, answer("503 Busy", ""), answer("200 OK", "whole file")]);
        assert_eq!(fetcher(2).get(&url).unwrap(), b"whole file");
        assert_eq!(server.join().unwrap(), 3);

        let (url, server) = serve(vec![answer("404 Not Found", "")]);
        assert_eq!(fetcher(2).get(&url).unwrap_err().status(), Some(404));
        assert_eq!(server.join().unwrap(), 1, "a missing file is not asked for again");

        let (url, server) = serve(vec![answer("500 Oops", "")]);
        let form = Request::PostForm { url, form: vec![("code".into(), "c".into())] };
        assert_eq!(fetcher(2).send(&form).unwrap_err().status(), Some(500));
        assert_eq!(server.join().unwrap(), 1, "a sign-in step is never sent twice");
    }

    #[test]
    fn errors_are_plain_and_name_only_the_server() {
        let url = "https://cdn.example/data/a%20b.jar?token=secret".to_string();
        let busy = FetchError::Status { url: url.clone(), status: 429, body: "x".into() }.to_string();
        assert_eq!(busy, "cdn.example is busy or down right now (429). Try again in a few minutes.");
        let offline = FetchError::Network { url, message: "dns".into() }.to_string();
        assert!(offline.starts_with("Can't reach cdn.example. Check your internet connection"));
        assert!(!busy.contains("secret") && !offline.contains("secret"));
    }
}

#[cfg(test)]
mod debug_tests {
    use super::Request;

    #[test]
    fn secrets_stay_out_of_debug_output() {
        let get = Request::Get { url: "https://a/x".into(), bearer: Some("SECRET-BEARER".into()) };
        let form = Request::PostForm {
            url: "https://a/token".into(),
            form: vec![("refresh_token".into(), "SECRET-REFRESH".into()), ("code".into(), "SECRET-CODE".into())],
        };
        let json = Request::PostJson { url: "https://a/j".into(), body: serde_json::json!({"t": "SECRET-JSON"}) };
        let text = format!("{get:?} {form:?} {json:?}");
        assert!(!text.contains("SECRET"), "{text}");
        assert!(text.contains("https://a/token") && text.contains("refresh_token"), "{text}");
    }
}
