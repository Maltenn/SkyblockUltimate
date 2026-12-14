# Comparison: SkyHanni, Skyblocker, SBO, and what Skyblock Ultimate should do

Written 2026-12-13 from the three studies in `docs/mods/`. Each claim there has file paths as
evidence; this page is the synthesis. Update it as we learn more.

## 1. At a glance

| | SkyHanni 9.8.0 | Skyblocker (main) | SBO 0.8.1 |
| --- | --- | --- | --- |
| Scope | Everything, garden-heavy | Everything, dungeons/tab HUD-heavy | Diana (mythological ritual) specialist + social extras |
| Loader / MC | Fabric, 26.2 + 26.3 | Fabric, 26.3 | Fabric, 26.2 + 26.3 |
| Language | Kotlin 2.4 | Java 25 | Kotlin 2.5 + Java mixins |
| Size | ~2,540 files, ~250k lines | ~1,290 files, ~66k lines | ~420 files, ~61k lines |
| Multi-version | Stonecutter (`//? if`, ~22 files) | single version | ReplayMod preprocessor + custom string-replace task |
| Registration | KSP finds modules + checks handler signatures at compile time | `buildSrc` bytecode rewrite: `@Init`, `@RegisterWidget` | KSP: `@SboModule`, generated direct-dispatch `@SboEvent` registry |
| Config | MoulConfig 4.8, one big `config.json` (profile data inside it) | Dandelion (own) on YACL types; DataFixerUpper migrations; 20 backups | Own framework, delegated properties, `config.jsonc`, atomic writes, migrations, presets, share codes |
| Location | Hypixel Mod API | Mod API, `/locraw` fallback | Mod API **and** scoreboard (duplicated) |
| Hypixel API | Keyless public endpoints only | Through their own authenticated proxy (no user key) | Keyless public endpoints |
| Backend | None (Elite, Soopy, GitHub data repos) | hysky.de: prices, API proxy, WebSocket | api.skyblockoverhaul.com: party finder, profile viewer, prices, telemetry, cloud sync |
| Remote kill switch | Yes, in data repo, version-scoped | Yes, remote config patches every 30 min + `/disableAll` | Master "toggle everything off" (local only) |
| Tests | Regex examples required; little feature testing | 75 unit + 3 screenshot-comparison render tests | 17 classes, pure logic + mixin audit |
| License | LGPL-2.1 | LGPL-3.0-or-later | Apache-2.0 (some files adapted from LGPL code) |

## 2. The shared shape of a Skyblock mod

All three are built from the same parts. Our mod needs every one of them, done once and well:

1. **Game-state layer**: island/server (Mod API), scoreboard, tab list (split into named widgets),
   chat, action bar/titles, inventories (screen title -> known menu), items (Skyblock ID, lore,
   custom data), entities (Hypixel mobs are several entities: SkyHanni groups them into one mob).
2. **Data layer**: static game data (NEU repo + own data repo, bundled fallback), prices
   (bazaar, lowest BIN), election/mayor, optional player profile.
3. **Event bus** carrying parsed, typed events (not raw strings) to features.
4. **Features**, each scoped to islands/situations.
5. **Rendering**: HUD elements with a position editor, world rendering (waypoints, boxes, lines,
   beacons), inventory overlays (slot text, highlights, tooltips).
6. **Config** with a searchable GUI, migrations and a way to turn things off remotely.

Where they differ is how cleanly each part is separated. All three let features read raw game
text and global config directly, which is the main source of their mess.

## 3. What to adopt (best idea from each, re-implemented in our own code)

| Area | Adopt | From |
| --- | --- | --- |
| Registration | Compile-time discovery of features and handlers; bad handler signature fails the build; no runtime classpath scanning | All three (SBO's generated direct-dispatch registry is the leanest) |
| Event scoping | Handlers declare the island(s) they run on; the bus pre-sorts per island so off-island features cost nothing | SkyHanni |
| Text parsing | Every regex has a stable key, a local default, a test example and an optional override from our data repo, so a Hypixel wording change is fixed without a release | SkyHanni (RepoPattern) |
| Kill switch | Version-scoped feature disable from the data repo + a local "disable all" | SkyHanni, Skyblocker |
| Scoreboard/tab | Read only when a packet says it changed (not every tick), parse once, publish typed widgets; generic fallback widget for unknown tab sections | SBO (packet-driven cache), Skyblocker (generic tab widgets) |
| Items | Parse Skyblock ID / lore once and cache on the stack | Skyblocker |
| Inventory overlays | Choose the helpers for a screen once when it opens, not every frame | Skyblocker |
| World rendering | Collect shapes, cull off-screen, batch draws, see-through and transparent variants, screenshot tests | Skyblocker |
| HUD | One position editor for every element, linked back to its options; per-island layouts; anchoring | SkyHanni, Skyblocker |
| Config storage | Atomic writes with `.bak` recovery, versioned migrations, profile data in separate files (not in the main config), "What's New" from a `since` field | SBO (+ Skyblocker backups) |
| Settings declaration | Declare each setting once (SBO's delegated properties); avoid Skyblocker's field-plus-hand-built-option duplication | SBO |
| Robustness | Startup check that every mixin applied, plus a mod-conflict report | SBO (`MixinHealth`) |
| Shared building blocks | One profit-tracker base, one item-price model, one small UI toolkit reused by ~30 trackers | SkyHanni |
| Data shipping | Game data in a GitHub data repo, downloaded as a tarball, with a copy bundled in the jar | SkyHanni |

## 4. What to do better (the weaknesses all three share)

1. **No global singletons reading global config.** Features get their own config section and the
   services they need (state, prices, renderer) passed in. That makes them unit-testable and lets a
   disabled feature unregister its listeners entirely (all three keep them registered and check a
   flag on every event).
2. **A real feature lifecycle**: `enable()` / `disable()` / island scope, owned by the framework,
   instead of copy-pasted `if (!config.enabled) return` checks.
3. **Parse once, publish typed events.** One chat dispatcher matches each message against the
   registered patterns (SkyHanni runs 235 handlers that each test every message; Skyblocker has ~51
   classes bypassing its own chat framework). Match on unformatted text where possible (SBO matches
   colour codes, which breaks easily).
4. **Thread discipline.** Packet handlers only record facts and hand off to the client thread
   (SkyHanni runs packet events on the network thread with only a comment as protection).
5. **Small files, one way of doing each thing.** No 1,000-line managers, no second HUD-position
   system, no third JSON library.
6. **Test the parsers.** Every regex and every menu reader gets fixture tests (recorded chat lines,
   recorded menus: ShardMod's `/shardmod record` already does this).
7. **Keep the backend optional.** Everything core must work with no server of ours. Prefer keyless
   public endpoints; if we ever need player data without asking for a key, Skyblocker's proxy with
   Mojang session proof is the model.

## 5. Platform decision (recommendation, not yet decided)

- **Fabric, newest MC that Hypixel players use (26.3 now)**, Java 25. All three references are
  Fabric on 26.2/26.3, and ShardMod (26.1.2, Java) would need a version bump to fold in.
- **Language: open question.** Kotlin is what SkyHanni and SBO use (concise config DSLs, KSP for
  compile-time registration). Java matches ShardMod and Skyblocker and needs no Kotlin runtime.
  Recommendation: Java unless the friend prefers Kotlin; annotation processing works in either.
- **Single MC version at first.** Add Stonecutter only when we must support two versions.
- **Config: our own thin layer** (declare once, atomic writes, migrations) with a screen built on
  an existing library (YACL or MoulConfig) rather than writing a UI toolkit like SBO's WeaveUI.

## 6. Feature coverage to aim for

Everything below is covered by at least one reference mod; the studies list them in detail.

- **Garden/farming** (SkyHanni strongest): visitors, crop milestones, Jacob contests, pests, composter, farming weight, speed/fortune displays.
- **Dungeons** (Skyblocker strongest): secret waypoints, room detection, puzzle and terminal solvers, map, party finder helpers, score.
- **Slayer/combat**: boss timers, damage indicator, mini-boss alerts, Kuudra and Crimson Isle.
- **Mining**: commissions, powder, Crystal Hollows and Glacite helpers, fossil solver, events.
- **Fishing**: sea creature alerts, trophy fish, timers, bobber.
- **Diana** (SBO strongest): arrow and spade guesses, burrow detection, routing and warps, rare-mob alerts, trackers.
- **Rift, Foraging/Hunting, events, mayors.**
- **Inventory/items**: price tooltips, slot text, item list/recipes (NEU repo), storage overlay, search overlay, museum, accessories.
- **Economy** (ShardMod already): bazaar flips, order tracking, shard fusion, money-making advisor.
- **HUD/QoL**: fancy tab HUD, status bars, chat filters, waypoints, keybinds, quick-nav.

## 7. Licensing and Hypixel rules

- SkyHanni (LGPL-2.1) and Skyblocker (LGPL-3.0): copying their code makes those parts LGPL and
  requires publishing source. **Re-implement ideas; do not copy code.**
- SBO is Apache-2.0: code may be reused with notices, but check each file's header since some are
  adapted from LGPL sources.
- Avoid features that automate gameplay (SBO's Sphinx auto-answer, Fast AOTV with "tick jitter"):
  they risk bans under Hypixel's mod rules. Our rule: information and display only, no input
  automation.
- (Not legal advice.)

## 8. Suggested first steps

1. Decide language and MC version (section 5) with the friend; record it in `docs/decisions.md`.
2. Build the skeleton: compile-time feature registry, island-scoped event bus, config layer,
   game-state layer (Mod API location, packet-driven scoreboard/tab cache, chat dispatcher with
   keyed patterns), HUD element base with a position editor.
3. Fold ShardMod in as the first real feature set, since it already exists and is tested.
4. Then pick feature areas one at a time, each as GitHub issues.
