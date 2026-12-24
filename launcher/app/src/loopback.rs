//! Receives the Microsoft sign-in redirect on `http://localhost:28562/callback` (registered on our
//! Entra app as a public-client redirect). One request, then the listener closes.

use std::io::{BufRead, BufReader, Read, Write};
use std::net::{TcpListener, TcpStream};
use std::time::{Duration, Instant};

pub const PORT: u16 = 28562;
pub const REDIRECT_URI: &str = "http://localhost:28562/callback";

pub struct Listener(TcpListener);

/// Connections read at the same time. Browsers open a handful; more is somebody else.
const MOST_OPEN: usize = 16;

pub struct Answer {
    pub code: String,
    pub state: String,
}

impl Listener {
    pub fn bind() -> Result<Self, String> {
        Self::on(PORT).map_err(|_| {
            format!("Sign-in needs port {PORT}, and another program uses it. Close that program or restart the PC, then try again.")
        })
    }

    fn on(port: u16) -> std::io::Result<Self> {
        let l = TcpListener::bind(("127.0.0.1", port))?;
        l.set_nonblocking(true)?;
        Ok(Listener(l))
    }

    /// Waits for the redirect that carries `state`. Browsers also open connections they never use, and
    /// any page or program can call this port; none of that ends the sign-in. `deadline` is asked
    /// each time, so it can move.
    pub fn wait(&self, state: &str, deadline: impl Fn() -> Instant) -> Result<Answer, String> {
        let (found, answers) = std::sync::mpsc::channel();
        let open = std::sync::Arc::new(std::sync::atomic::AtomicUsize::new(0));
        loop {
            match self.0.accept() {
                // A flood of connections gets no threads beyond a few; each one ends within its read timeout.
                Ok(_) if open.load(std::sync::atomic::Ordering::SeqCst) >= MOST_OPEN => {}
                Ok((stream, _)) => {
                    let (found, state, open) = (found.clone(), state.to_string(), open.clone());
                    open.fetch_add(1, std::sync::atomic::Ordering::SeqCst);
                    // One thread each: an unused connection must not hold up the real one.
                    std::thread::spawn(move || {
                        if let Some(result) = answer(stream, &state) {
                            let _ = found.send(result);
                        }
                        open.fetch_sub(1, std::sync::atomic::Ordering::SeqCst);
                    });
                }
                Err(e) if e.kind() == std::io::ErrorKind::WouldBlock => {
                    if let Ok(result) = answers.try_recv() {
                        return result;
                    }
                    if Instant::now() > deadline() {
                        return Err("Sign-in timed out. Try again.".into());
                    }
                    std::thread::sleep(Duration::from_millis(50));
                }
                // One connection broke before we took it.
                Err(_) => std::thread::sleep(Duration::from_millis(50)),
            }
        }
    }
}

/// Reads one request and shows the browser a page. `None` when it was not our redirect.
fn answer(mut stream: TcpStream, state: &str) -> Option<Result<Answer, String>> {
    stream.set_nonblocking(false).ok()?;
    stream.set_read_timeout(Some(Duration::from_secs(5))).ok()?;
    let mut reader = BufReader::new(stream.try_clone().ok()?.take(64 * 1024));
    let mut request = String::new();
    reader.read_line(&mut request).ok()?;
    // Read to the end of the request: Windows resets a connection closed with something unread, and
    // the browser would show an error instead of our page.
    let mut line = String::new();
    while reader.read_line(&mut line).is_ok_and(|n| n > 2) {
        line.clear();
    }
    let parsed = parse_request_line(&request, state);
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
    parsed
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

/// `GET /callback?code=..&state=.. HTTP/1.1` to the answer; `None` for other paths and for
/// another sign-in's state.
fn parse_request_line(line: &str, expected: &str) -> Option<Result<Answer, String>> {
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
            "error" => error = error.or(Some(v)),
            _ => {}
        }
    }
    // Microsoft sends our state back with the code and with an error. Without it the request is an old tab or
    // any web page calling the port: an `<img src=http://localhost:28562/callback?error=x>` must not end the sign-in.
    if state.as_deref() != Some(expected) {
        return None;
    }
    match (code, state, error) {
        (Some(code), Some(state), _) => Some(Ok(Answer { code, state })),
        (_, _, Some(e)) if e == "access_denied" => Some(Err("Sign-in was cancelled.".into())),
        // OAuth error codes are short snake_case words; anything else is not shown to the player.
        (_, _, Some(e)) if e.len() <= 64 && !e.is_empty() && e.bytes().all(|b| b.is_ascii_lowercase() || b == b'_') => {
            Some(Err(format!("Microsoft refused the sign-in ({e}). Try again.")))
        }
        (_, _, Some(_)) => Some(Err("Microsoft refused the sign-in. Try again.".into())),
        _ => None,
    }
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
        let a = parse_request_line("GET /callback?code=M.C1_x%2Fy&state=abc HTTP/1.1\r\n", "abc").unwrap().unwrap();
        assert_eq!((a.code.as_str(), a.state.as_str()), ("M.C1_x/y", "abc"));
        assert!(parse_request_line("GET /favicon.ico HTTP/1.1", "abc").is_none());
        assert!(
            parse_request_line(
                "GET /callback?error=access_denied&error_description=user+said+no&state=abc HTTP/1.1",
                "abc"
            )
            .unwrap()
            .is_err()
        );
        // Without our state an error is anybody's request, and must not end the sign-in.
        assert!(parse_request_line("GET /callback?error=access_denied HTTP/1.1", "abc").is_none());
        assert!(parse_request_line("GET /callback?code=x HTTP/1.1", "abc").is_none());
        // The player never sees what the URL carried, beyond a plain error code.
        let shown = |q: &str| match parse_request_line(&format!("GET /callback?{q}&state=abc HTTP/1.1"), "abc") {
            Some(Err(e)) => e,
            other => panic!("{q}: {}", other.is_some()),
        };
        assert!(shown("error=server_error").contains("server_error"));
        let odd = shown("error=%3Cimg%20src%3Dx%3E");
        assert!(!odd.contains('<') && !odd.contains("img"), "{odd}");
        assert!(parse_request_line("GET /callback?code=evil&state=other HTTP/1.1", "abc").is_none());
        assert!(parse_request_line("GET /callback?error=access_denied&state=other HTTP/1.1", "abc").is_none());
        assert!(parse_request_line("GET /callback? HTTP/1.1", "abc").is_none());
        assert_eq!(percent_decode("100%"), "100%");
        assert!(page(true).contains("Signed in") && !page(true).contains("{{"));
        assert!(page(false).contains("didn't finish"));
    }

    #[test]
    fn stray_connections_do_not_end_the_sign_in() {
        let listener = Listener::on(0).unwrap();
        let address = listener.0.local_addr().unwrap();
        let send = move |text: &str| {
            let mut s = TcpStream::connect(address).unwrap();
            s.write_all(text.as_bytes()).unwrap();
            let mut page = String::new();
            let _ = s.read_to_string(&mut page);
            page
        };
        let browser = std::thread::spawn(move || {
            let _unused = TcpStream::connect(address).unwrap(); // opened ahead by the browser, never used
            drop(TcpStream::connect(address).unwrap());
            assert!(send("\r\n\r\n").contains("404"));
            assert!(send("GET /callback?code=x&state=evil HTTP/1.1\r\nHost: localhost\r\n\r\n").contains("404"));
            send("GET /callback?code=good&state=mine HTTP/1.1\r\nHost: localhost\r\nCookie: a=b\r\n\r\n")
        });
        let started = Instant::now();
        let answer = listener.wait("mine", || started + Duration::from_secs(20)).ok().unwrap();
        assert_eq!(answer.code, "good");
        assert!(started.elapsed() < Duration::from_secs(4), "the unused connection held it up");
        assert!(browser.join().unwrap().contains("Signed in"));
        assert!(listener.wait("mine", || started).is_err());
    }
}
