# Skyblock Ultimate

One all-encompassing, cohesive and efficient client mod for Hypixel SkyBlock. Two people work on it
(Marc, GitHub `Maltenn`, and a friend), each with their own AI assistant. This file is the shared
context for every assistant and every person working here; keep it current.

## Working rules (for people and assistants)

1. **Pull before you start**: `git pull --rebase`.
2. **Write findings down as you go**, in `docs/`, not only in a chat or a private memory.
   Decisions go in `docs/decisions.md`, research in `docs/research/` or `docs/mods/`.
3. **Commit and push between tasks**, so the other person can always pull the latest:
   small commits, clear messages. Work that changes code goes on a branch and through a pull request.
4. **Never commit other authors' mod code.** The reference mods are studied locally in `sources/`
   (git-ignored). Notes about them are fine; copied code is not, unless its license allows it and
   the file keeps its notice (see licenses below).
5. No secrets in the repo: API keys go in `.env` (git-ignored).

## Status

Research phase (December 2026). No mod code yet.

- **Language: Java** (decided 2026-12-13). Planned platform: Fabric, Minecraft 26.3, Java 25.
  See [docs/decisions.md](docs/decisions.md).

## Reference mods studied (docs/mods/)

| Mod | Loader / MC | Language | License | Doc |
| --- | --- | --- | --- | --- |
| SkyHanni 9.8.0 | Fabric, MC 26.2/26.3 | Kotlin | LGPL-2.1 | [docs/mods/SkyHanni.md](docs/mods/SkyHanni.md) |
| Skyblocker (main) | Fabric, MC 26.3 | Java 25 | LGPL-3.0-or-later | [docs/mods/Skyblocker.md](docs/mods/Skyblocker.md) |
| SkyblockOverhaul (SBO) 0.8.1 | Fabric, MC 26.2/26.3 | Kotlin + Java mixins | Apache-2.0 (some files adapted from LGPL code) | [docs/mods/SBO.md](docs/mods/SBO.md) |

The comparison and what we take from each: [docs/comparison.md](docs/comparison.md).

Research on optimization, UI, HUD editors and visuals from the best clients and mods (Sodium,
Lunar, YACL, owo-lib, Catharsis and more), with recommendations for the foundation:
[docs/research/README.md](docs/research/README.md). Proposed rule there: never open the Essential
source repository (its licence forbids using it as a reference).

To get the sources locally, download each project's source zip and extract it to `sources/<name>/`.
