# Review of rounds 5 and 6

[What was checked](../audits/2026-12-31/feature-rounds-5-6.md). For every feature that remembers something per profile:

- What the player wears, holds, has out or reads in chat can come **before** the profile id. It comes only once, so keep the last one and use it again when the id arrives.
- An empty map is no "nothing worn": start with `null` until the first snapshot, or a warp erases what was known.
- What a menu left open to doubt has to live in `Kept`, because players warp within seconds of closing one.
