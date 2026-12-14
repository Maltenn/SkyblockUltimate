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

Foundation phase (December 2026). No features yet: the foundation is built and proven first.

- **Foundation design: [docs/architecture.md](docs/architecture.md).** Read it before writing any
  code. It sets the layers, the feature lifecycle, threading, data, customization, add-on and
  Hypixel-rule constraints.
- **Language: Java 25**, Fabric, Minecraft 26.3. Decisions: [docs/decisions.md](docs/decisions.md).
- **Names (defaults, changeable until first release):** mod id `skyblockultimate`, package
  `io.github.maltenn.skyblockultimate`, command `/sbu`, data repo `SkyblockUltimate-Data`.
- Research: [Hypixel rules](docs/research/hypixel-rules.md),
  [why features do not touch Minecraft code](docs/research/minecraft-isolation.md).

## Code layout and build

Gradle multi-project. Build and test everything: `./gradlew build` (needs JDK 25; with an older
JDK the pure-Java modules build with `./gradlew build -PjavaRelease=21`).

| Project | What | May use Minecraft |
| --- | --- | --- |
| `api/` | Public API: ids, events, feature lifecycle types, scheduler, module descriptors | No |
| `core/` | Kernel: event bus, tick scheduler, feature manager, module graph, services | No |
| `domain/` | SkyBlock state from captured game facts; so far the chat dispatcher with keyed, overridable text patterns | No |
| `platform/` (not yet created) | The only code that touches Minecraft, Fabric and mixins | Yes |
| `features/<area>/` (not yet created) | Features, using `api` only | No |

Rules that the build enforces: warnings are errors; `api` and `core` have no Minecraft on the
classpath. Every public API type carries `@Experimental`, `@Stable` or `@Internal`.

Done so far, all with tests: kernel (feature lifecycle with owned resources, scoped activation,
circuit breaker, event bus, scheduler, thread guard, module graph), keyed text patterns with
remote overrides, chat dispatcher, crash-safe file storage, value registry, typed settings with storage, overrides
and feature toggles. Next, in the order of architecture
section 14: annotation processor, platform capture and replay test kit (needs a machine that can
reach Fabric's and Mojang's servers), more domain state, settings schema.

## Reference mods studied (docs/mods/)

| Mod | Loader / MC | Language | License | Doc |
| --- | --- | --- | --- | --- |
| SkyHanni 9.8.0 | Fabric, MC 26.2/26.3 | Kotlin | LGPL-2.1 | [docs/mods/SkyHanni.md](docs/mods/SkyHanni.md) |
| Skyblocker (main) | Fabric, MC 26.3 | Java 25 | LGPL-3.0-or-later | [docs/mods/Skyblocker.md](docs/mods/Skyblocker.md) |
| SkyblockOverhaul (SBO) 0.8.1 | Fabric, MC 26.2/26.3 | Kotlin + Java mixins | Apache-2.0 (some files adapted from LGPL code) | [docs/mods/SBO.md](docs/mods/SBO.md) |

The comparison and what we take from each: [docs/comparison.md](docs/comparison.md).

To get the sources locally, download each project's source zip and extract it to `sources/<name>/`.
