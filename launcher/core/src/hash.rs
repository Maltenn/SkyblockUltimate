//! File hashes. Our manifest uses SHA-512 (what Modrinth publishes); Mojang's files use SHA-1.

use sha1::Sha1;
use sha2::{Digest, Sha512};

/// A hash a downloaded file must match.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Expected {
    Sha1(String),
    Sha512(String),
}

impl Expected {
    /// Whether `bytes` match this hash. Hex is compared case-insensitively.
    pub fn matches(&self, bytes: &[u8]) -> bool {
        match self {
            Expected::Sha1(hex) => hex.eq_ignore_ascii_case(&sha1_hex(bytes)),
            Expected::Sha512(hex) => hex.eq_ignore_ascii_case(&sha512_hex(bytes)),
        }
    }
}

pub fn sha1_hex(bytes: &[u8]) -> String {
    to_hex(&Sha1::digest(bytes))
}

pub fn sha512_hex(bytes: &[u8]) -> String {
    to_hex(&Sha512::digest(bytes))
}

pub fn to_hex(bytes: &[u8]) -> String {
    const HEX: &[u8; 16] = b"0123456789abcdef";
    let mut s = String::with_capacity(bytes.len() * 2);
    for b in bytes {
        s.push(HEX[(b >> 4) as usize] as char);
        s.push(HEX[(b & 15) as usize] as char);
    }
    s
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn known_hashes() {
        assert_eq!(sha1_hex(b"abc"), "a9993e364706816aba3e25717850c26c9cd0d89d");
        assert!(sha512_hex(b"abc").starts_with("ddaf35a193617aba"));
        assert!(Expected::Sha1("A9993E364706816ABA3E25717850C26C9CD0D89D".into()).matches(b"abc"));
        assert!(!Expected::Sha512(sha512_hex(b"abd")).matches(b"abc"));
    }
}
