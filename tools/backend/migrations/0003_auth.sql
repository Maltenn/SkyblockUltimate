-- Sign-in nonces are signed now, so handing one out writes nothing. auth_nonces only remembers the ones that
-- were used, until they expire. Nothing looks them up by name any more, and an index costs a write per row.
DROP INDEX IF EXISTS auth_nonces_name;
