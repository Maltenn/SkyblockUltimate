-- Quest progress per SkyBlock profile (decisions 2.2 flat XP, 2.4 per profile, 6.2 only confirmed
-- progress counts). The catalogue itself is data: the signed quests dataset of SkyblockUltimate-Data.

CREATE TABLE quest_done (
  uuid       TEXT NOT NULL,
  profile_id TEXT NOT NULL,
  quest_id   TEXT NOT NULL,
  via        TEXT NOT NULL,      -- live: seen as it happened; sync: read from a menu or the tab list
  at         INTEGER NOT NULL,
  PRIMARY KEY (uuid, profile_id, quest_id)
);
CREATE INDEX quest_done_recent ON quest_done (uuid, profile_id, at);

-- The last verified quest catalogue, so requests never wait on GitHub.
CREATE TABLE data_cache (
  name     TEXT PRIMARY KEY,
  sequence INTEGER NOT NULL,
  body     TEXT NOT NULL,
  fetched  INTEGER NOT NULL
);
