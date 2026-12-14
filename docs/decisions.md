# Decisions

Newest first. One entry per decision: date, what was decided, why.

- **2026-12-13**: The mod is written in **Java** (Marc). Java matches Skyblocker, needs no Kotlin
  runtime, and annotation processing covers compile-time registration. Planned platform: Fabric,
  MC 26.3, Java 25.
- **2026-12-13**: The project lives in a private GitHub repo shared by Marc and a friend. Findings
  are written to `docs/` and pushed between tasks so either side can pull them. Other mods' source
  stays local in `sources/` and is never committed.
