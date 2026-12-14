# Decisions

Newest first. One entry per decision: date, what was decided, why.

- **2026-12-14**: Project tracking lives in **GitHub Issues** (labels `idea`, `todo`, `doing`; closed =
  done) and is mirrored into Discord: a GitHub webhook feed, a live board message edited by a GitHub
  Action, and slash commands served by a Cloudflare Worker. No always-on PC needed. See
  [discord.md](discord.md).
- **2026-12-13**: The mod is written in **Java** (Marc). Java matches Skyblocker, needs no Kotlin
  runtime, and annotation processing covers compile-time registration. Planned platform: Fabric,
  MC 26.3, Java 25.
- **2026-12-13**: The project lives in a private GitHub repo shared by Marc and a friend. Findings
  are written to `docs/` and pushed between tasks so either side can pull them. Other mods' source
  stays local in `sources/` and is never committed.
