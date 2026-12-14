-- Skyblock Ultimate backend, first schema (docs/backend.md §2).
-- Times are Unix milliseconds. UUIDs are Mojang's, lowercase hex without dashes.

CREATE TABLE accounts (
  uuid        TEXT PRIMARY KEY,
  name        TEXT NOT NULL,
  created     INTEGER NOT NULL,
  last_seen   INTEGER NOT NULL,
  flags       INTEGER NOT NULL DEFAULT 0,   -- 1 banned, 2 shadow, 4 board opt-in
  session_gen INTEGER NOT NULL DEFAULT 0    -- bumping it signs the account out everywhere
);

-- Single-use sign-in nonces, about 60 s each (docs/backend.md §3).
CREATE TABLE auth_nonces (
  nonce   TEXT PRIMARY KEY,
  name    TEXT NOT NULL COLLATE NOCASE,
  expires INTEGER NOT NULL
);
CREATE INDEX auth_nonces_name ON auth_nonces (name, expires);

-- SkyBlock profiles of an account. Progress is kept per profile (decisions 2026-12-14).
CREATE TABLE profiles (
  uuid       TEXT NOT NULL,
  profile_id TEXT NOT NULL,
  cute_name  TEXT,
  game_mode  TEXT,
  created    INTEGER NOT NULL,
  last_seen  INTEGER NOT NULL,
  PRIMARY KEY (uuid, profile_id)
);

-- Cosmetic unlocks belong to the account and carry over between profiles.
CREATE TABLE unlocks (
  uuid        TEXT NOT NULL,
  cosmetic_id TEXT NOT NULL,
  source      TEXT NOT NULL,
  at          INTEGER NOT NULL,
  PRIMARY KEY (uuid, cosmetic_id)
);

CREATE TABLE equipped (
  uuid        TEXT NOT NULL,
  slot        TEXT NOT NULL,
  cosmetic_id TEXT NOT NULL,
  PRIMARY KEY (uuid, slot)
);

-- Fixed pool of Discord voice channels for the party finder (decision 6.4).
CREATE TABLE voice_channels (
  channel_id   TEXT PRIMARY KEY,
  name         TEXT NOT NULL,
  listing_id   TEXT,
  leased_until INTEGER
);

-- Every admin action, for review.
CREATE TABLE audit_log (
  id     INTEGER PRIMARY KEY AUTOINCREMENT,
  actor  TEXT NOT NULL,
  action TEXT NOT NULL,
  target TEXT,
  detail TEXT,
  at     INTEGER NOT NULL
);
