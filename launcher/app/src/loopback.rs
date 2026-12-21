//! Receives the Microsoft sign-in redirect on `http://localhost:28562/callback` (registered on our
//! Entra app as a public-client redirect). One request, then the listener closes.

use std::io::{BufRead, BufReader, Write};
use std::net::TcpListener;
use std::time::{Duration, Instant};

pub const PORT: u16 = 28562;
pub const REDIRECT_URI: &str = "http://localhost:28562/callback";

pub struct Listener(TcpListener);

pub struct Answer {
    pub code: String,
    pub state: String,
}

impl Listener {
    pub fn bind() -> std::io::Result<Self> {
        let l = TcpListener::bind(("127.0.0.1", PORT))?;
        l.set_nonblocking(true)?;
        Ok(Listener(l))
    }

    pub fn wait(&self, timeout: Duration) -> Result<Answer, String> {
        let deadline = Instant::now() + timeout;
        loop {
            match self.0.accept() {
                Ok((mut stream, _)) => {
                    stream.set_nonblocking(false).map_err(|e| e.to_string())?;
                    stream.set_read_timeout(Some(Duration::from_secs(5))).ok();
                    let mut line = String::new();
                    BufReader::new(&stream).read_line(&mut line).map_err(|e| e.to_string())?;
                    let parsed = parse_request_line(&line);
                    let (status, body) = match &parsed {
                        Some(Ok(_)) => ("200 OK", page(true)),
                        Some(Err(_)) => ("200 OK", page(false)),
                        None => ("404 Not Found", String::new()),
                    };
                    let _ = write!(
                        stream,
                        "HTTP/1.1 {status}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n{body}",
                        body.len()
                    );
                    match parsed {
                        Some(result) => return result,
                        None => continue, // favicon or another stray request
                    }
                }
                Err(e) if e.kind() == std::io::ErrorKind::WouldBlock => {
                    if Instant::now() > deadline {
                        return Err("Sign-in timed out.".into());
                    }
                    std::thread::sleep(Duration::from_millis(100));
                }
                Err(e) => return Err(e.to_string()),
            }
        }
    }
}

/// The page the browser shows after the redirect: our word mark (the island only as the tab icon), the result, and where to go next. It
/// says nothing from the request itself, so nothing a URL carries ends up in the page.
fn page(ok: bool) -> String {
    use base64::Engine;
    let logo = base64::engine::general_purpose::STANDARD.encode(include_str!("../../ui/img/logo.svg"));
    let (tone, title, text) = if ok {
        ("ok", "Signed in", "You can close this tab and go back to Skyblock Ultimate.")
    } else {
        ("bad", "Sign-in didn't finish", "Go back to Skyblock Ultimate and try again.")
    };
    include_str!("callback.html")
        .replace("{{LOGO64}}", &logo)
        .replace("{{TONE}}", tone)
        .replace("{{TITLE}}", title)
        .replace("{{TEXT}}", text)
}

/// `GET /callback?code=..&state=.. HTTP/1.1` to the answer; `None` for other paths.
fn parse_request_line(line: &str) -> Option<Result<Answer, String>> {
    let target = line.split_whitespace().nth(1)?;
    let query = target.strip_prefix("/callback?")?;
    let mut code = None;
    let mut state = None;
    let mut error = None;
    for pair in query.split('&') {
        let (k, v) = pair.split_once('=').unwrap_or((pair, ""));
        let v = percent_decode(v);
        match k {
            "code" => code = Some(v),
            "state" => state = Some(v),
            "error_description" | "error" => error = error.or(Some(v)),
            _ => {}
        }
    }
    Some(match (code, state, error) {
        (Some(code), Some(state), _) => Ok(Answer { code, state }),
        (_, _, Some(e)) => Err(format!("Microsoft refused the sign-in: {e}")),
        _ => Err("The sign-in answer was incomplete.".into()),
    })
}

fn percent_decode(s: &str) -> String {
    let bytes = s.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        let hex = bytes
            .get(i + 1..i + 3)
            .and_then(|h| std::str::from_utf8(h).ok())
            .and_then(|h| u8::from_str_radix(h, 16).ok());
        match (bytes[i], hex) {
            (b'+', _) => out.push(b' '),
            (b'%', Some(b)) => {
                out.push(b);
                i += 2;
            }
            (b, _) => out.push(b),
        }
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_the_redirect() {
        let a = parse_request_line("GET /callback?code=M.C1_x%2Fy&state=abc HTTP/1.1\r\n").unwrap().unwrap();
        assert_eq!((a.code.as_str(), a.state.as_str()), ("M.C1_x/y", "abc"));
        assert!(parse_request_line("GET /favicon.ico HTTP/1.1").is_none());
        assert!(
            parse_request_line("GET /callback?error=access_denied&error_description=user+said+no HTTP/1.1")
                .unwrap()
                .is_err()
        );
        assert_eq!(percent_decode("100%"), "100%");
        assert!(page(true).contains("Signed in") && !page(true).contains("{{"));
        assert!(page(false).contains("didn't finish"));
    }
}
