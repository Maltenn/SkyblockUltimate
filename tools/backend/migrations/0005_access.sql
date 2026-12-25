-- Who owns the client (issue #700; decisions 2026-12-19): one purchase, one Minecraft account.
-- A row is a purchase record. It needs no row in accounts, because a buyer may never have signed in,
-- and it outlives a deleted or unused account, because it was paid for.

CREATE TABLE client_access (
  order_ref TEXT PRIMARY KEY,      -- opaque reference of the purchase; one order can never grant twice
  uuid      TEXT NOT NULL,         -- the Minecraft account it belongs to now
  granted   INTEGER NOT NULL,
  revoked   INTEGER,               -- when it was taken back; NULL while it counts
  changed   INTEGER NOT NULL       -- last grant, move, revoke or restore
);
CREATE INDEX client_access_uuid ON client_access (uuid);
-- An account has access once or not at all, also when two requests arrive together.
CREATE UNIQUE INDEX client_access_one_active ON client_access (uuid) WHERE revoked IS NULL;
