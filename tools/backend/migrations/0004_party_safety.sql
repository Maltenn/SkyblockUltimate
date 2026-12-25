-- Party finder safety (docs/backend.md §7 and §10): one open listing per player, voice invites that
-- can be taken back, and reports. Safe on a database with data: it only adds.

-- The one open listing of a player, over all activities. The listing itself lives in the lobby.
CREATE TABLE party_open (
  uuid         TEXT PRIMARY KEY,
  activity     TEXT NOT NULL,
  listing_id   TEXT NOT NULL,
  claimed      INTEGER NOT NULL,
  expires      INTEGER NOT NULL,            -- 0 once the listing is closed
  window_start INTEGER NOT NULL,            -- counts how many were opened in the last minute
  opened       INTEGER NOT NULL
);
CREATE INDEX party_open_listing ON party_open (listing_id);

-- The code of the invite that is out for a channel, so it can be deleted when the party ends.
ALTER TABLE voice_channels ADD COLUMN invite TEXT;
ALTER TABLE voice_channels ADD COLUMN invite_expires INTEGER;
-- When the channel was given back; the one free the longest is lent next.
ALTER TABLE voice_channels ADD COLUMN released_at INTEGER;

-- Reports of party listings. The text is copied, because a listing is gone after a short time.
-- Kept for a year at most.
CREATE TABLE reports (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  activity    TEXT NOT NULL,
  listing_id  TEXT NOT NULL,
  target      TEXT NOT NULL,                -- uuid of the leader who wrote the listing
  target_name TEXT NOT NULL,
  tier        TEXT NOT NULL,
  note        TEXT NOT NULL,
  earlier     TEXT NOT NULL DEFAULT '[]',   -- JSON: notes the leader had replaced before the report
  reason      TEXT NOT NULL,                -- one of REPORT_REASONS, never free text
  reporter    TEXT NOT NULL,                -- uuid, or 'deleted:<id>' after a privacy delete
  at          INTEGER NOT NULL,
  status      TEXT NOT NULL DEFAULT 'open', -- open, closed
  outcome     TEXT,
  closed_by   TEXT,
  closed_at   INTEGER,
  UNIQUE (listing_id, reporter)
);
CREATE INDEX reports_status ON reports (status, id);
CREATE INDEX reports_reporter ON reports (reporter, at);
CREATE INDEX reports_target ON reports (target);
