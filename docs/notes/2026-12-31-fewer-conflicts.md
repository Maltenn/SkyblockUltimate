- **Pull requests that do not conflict (2026-12-31):** notes for the next session are files here, not lines in CLAUDE.md. For a new unproven game
  text add a row to `docs/audits/2026-12-24/text/unproven.tsv` (or `tools/playtest/unproven.py --add`) and **leave docs/unproven-text.md alone**:
  a review round builds it on main, and no check asks for it in a branch. An open branch that changed the page takes main's version.
- **`slayer.boss_slain` (2026-12-31)** comes from the reading `SlayerKills`, so the collection log and the player's rules hear of a kill while
  any slayer card is on. A trigger that another feature needs is fired by a `SharedReading`, never by a card.
