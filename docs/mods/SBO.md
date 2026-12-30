# SBO (SkyblockOverhaul) — source analysis

Source: `G:\SkyblockUltimate\sources\SBO-dev\SBO-dev` (extracted from `SBO-dev.zip`, dev branch).
All paths below are relative to that folder. Kotlin sources live in `src/main/kotlin/net/sbo/mod/`
(abbreviated `k/`), Java mixins in `src/main/java/net/sbo/mod/` (abbreviated `j/`).
Read-only analysis; nothing was built or run.

## 0. Identity

| | |
|---|---|
| Real name | **[SBO] SkyblockOverhaul** (mod id `sbo`, display name "SBO"). README title: "SkyblockOverhaul: Mod for Hypixel SkyBlock" |
| Version in tree | `0.8.1` (`gradle.properties` → `mod.version`) |
| Authors | D4rkSwift/Saotzuri, RolexDE (`src/main/resources/fabric.mod.json`) |
| Home | github.com/SkyblockOverhaul/SBO, skyblockoverhaul.com, Modrinth `skyblock-overhaul` |
| Self-description | "the ultimate diana mod for Hypixel Skyblock! FPS friendly, and packed with QOL features!" |
| Size | ~61k lines: ~360 Kotlin files, ~55 Java (almost all mixins), 17 test classes |

It is a **Diana (Mythological Ritual) specialist mod** that has grown a Party Finder (with its own backend),
profile viewer, cloud sync, cosmetics ("Customizer"), trackers, a Diana gear guide and a Bobby-like chunk cache.

---

## 1. Platform, build, license

### Loader / versions / language
- **Fabric**, client-only (`"environment": "client"` in `fabric.mod.json`).
- **Minecraft 26.2 and 26.3** (the new year-based version scheme). Java **25** (`java.version.26.x=25`);
  CONTRIBUTING says CI builds with JDK 27.
- **Kotlin 2.5** (`kotlin.version=2.5.0`) with `fabric-language-kotlin` 1.14.4; mixins in Java.
- Entry point `net.sbo.mod.SBO` (Kotlin adapter). Extra entrypoints: `modmenu` → `k/compat/ModMenuCompat.kt`,
  `oneconfig:toggle` → `k/compat/oneconfig/SBOToggle.kt` (maps OneConfig's mod toggle to "Toggle Everything Off").
- Minecraft 26.x is unobfuscated, so the build disables remapping (comment in `build.gradle`: "All supported
  Minecraft versions are unobfuscated").

### Build setup (Gradle, Groovy + some Kotlin DSL)
- `settings.gradle` / `root.gradle`: multi-project. `:26.2-fabric` and `:26.3-fabric` share one `build.gradle`
  (`versionProject.buildFileName = "../../build.gradle"`); `versions/mainProject` names the source version (26.2).
- **Multi-version**: ReplayMod **preprocessor** (`com.replaymod.preprocess`, `//#if MC > 26.2 ... //$$` comments in
  sources) **plus** a custom string-replacement task `build-logic/.../ReplaceMinecraftSources.java` driven by a list of
  literal replacements in `build.gradle` (`versionedReplacements`, e.g. `com.mojang.blaze3d.pipeline.RenderPipeline` →
  `com.mojang.renderpearl.api.pipeline.RenderPipeline` for 26.3). Two mechanisms for the same job.
- `:sbo-common` (`versions/common/build.gradle.kts`): files marked `@file:CommonCode` (no Minecraft imports) are compiled
  once into a common jar and excluded from the per-version compiles (`root.gradle` scans for the marker).
- **KSP processor** `event-processor/` (`SboEventProcessor.java`) collects `@SboEvent` listeners and `@SboModule`
  objects into metadata; `build-logic/.../GenerateSboEventRegistry.java` turns that into generated Kotlin
  (`SboEventGeneratedRegistry`, `SboModules.initAll()`). Build fails if an `@SboModule` is not an `object` with a
  non-private `init()`.
- Plugins: Fabric Loom `1.19-SNAPSHOT` (`gradle/libs.versions.toml`), KSP 2.3.15, kotlinx-serialization, detekt
  2.0 alpha (opt-in `-PenableDetekt=true`, custom rules in `detekt-rules/`, e.g. forbids `System.currentTimeMillis`
  in favour of `TimeUtil`), ErrorProne (opt-in). Heavy Gradle perf tuning in `gradle.properties` (config cache,
  build cache, parallel, in-process Kotlin).
- Local composite-build hook: `settings.gradle` substitutes WeaveUI from `G:/SBO/SBO-WeaveUI` if that folder exists
  (developer machine path baked into the build).
- CI: `.github/workflows/build.yml` — build, detekt → SARIF upload to code scanning, release job "only from stable".
- Dev: DevAuth runtime (`.devauth/config.toml` present), optional spark profiler (`-Psbo.spark=true`).

### Dependencies (`build.gradle` → `dependencies`)
| Dependency | How | Purpose |
|---|---|---|
| Fabric API | required | events, commands, rendering hooks |
| fabric-language-kotlin | required | Kotlin runtime |
| **WeaveUI** `net.sbo:weaveui` 0.13.0 | **jar-in-jar** | SBO's own "web-style" UI library (HTML-like DSL + CSS) used for every screen and the new tracker HUD. Separate repo `SkyblockOverhaul/SBO-WeaveUI` |
| **hm-api** (AzureAaron) | jar-in-jar | Hypixel Mod API packets (hello, location, party info) |
| **render-chest** (AzureAaron) | jar-in-jar | entity glow API (`CustomGlowCallback`) for rare-mob highlight |
| java-vorbis-support, jlayer | jar-in-jar | custom sound files (ogg/mp3) |
| Mod Menu | compile + suggests | config button |
| Iris, Sodium | compileOnly | pipeline registration for shaders; showing fake chunks with Sodium |
| OneConfig mod-toggles | compileOnly | toggle integration |
| JUnit 6 + fabric-loader-junit | test | unit + mixin audit tests |

`fabric.mod.json` also declares `breaks` (noammaddons < 1.2.5, sodium-extra < 0.9.2, skysoft < 0.1.18) and
`conflicts` with `sbo-kotlin` (an older name of this project).

### Mixins and access widener
- `src/main/resources/sbo.mixins.json` lists **no mixins**; `j/mixinbase/SBOMixinPlugin.java` (adapted from SkyHanni)
  discovers every class under `net/sbo/mod/mixin/` by walking its own jar/directory and returns them from
  `getMixins()`. `-Dsbo.lite=true` drops all cosmetic ("customizer") mixins. (Its `shouldApplyMixin` returns `false`;
  plugin-supplied mixins do not go through that check, and `MixinTest` audits that they apply — worth confirming if you
  copy the plugin.)
- `j/mixinbase/MixinHealth.java`: after each mixin applies, scans the target's bytecode to confirm that watched handlers
  are actually called (hooks use `require = 0` so a conflicting mod costs a feature instead of a crash), and
  `k/general/ModConflicts.kt` reports broken hooks to the player.
- Mixin groups (`j/mixin/`):
  - `events/` – packet listener (chat/command sent, slot update, tab list and scoreboard dirty flags, particles,
    set-time, login), HUD render (`GuiMixin` → `RenderEvent`), screen render, sound, item drop, interact, attack start.
  - `hubcache/` – Bobby-style fake chunks (chunk cache, level, light engine, options render distance).
  - `customizer/` – name tags, chat, tab list, font, avatar renderer (player size), inventory screen.
  - `compat/` – `@Pseudo` mixins into **other mods**: disables Firmament's Diana burrow solvers and Skyblocker's
    ancestral spade / mythological ritual / temporary waypoints when SBO's equivalent is on; injects customizers into
    SkyHanni, Skyblocker, SkyblockAddons and Skysoft tab lists.
  - root – Fast AOTV (right-click delay), chat line access, keybind screens, pause-menu button, tab overlay visibility.
- Access widener (Fabric "classTweaker v2") `src/main/resources/sbo.classtweaker`: GUI render state internals,
  `RenderType.create`, `RenderPipelines.register`/`LINES_SNIPPET`, `Hud.title/subtitle/titleTime`,
  `CustomData.tag`, `LivingEntity.dead`, `ChatFormatting.code`.

### License
`LICENSE` is **Apache License 2.0** (`fabric.mod.json` → `"license": "Apache-2.0"`; Kotlin files carry
"Copyright 2026 Saotzuri and SkyblockOverhaul contributors, Licensed under the Apache License, Version 2.0").
For reuse this means: you may copy, modify and redistribute the code (including in a closed or differently licensed
mod) provided you **keep the copyright/attribution notices, include a copy of the license, state that you changed
the files**, and carry over any NOTICE file (none seen). It includes a patent grant and no trademark rights (don't use
the "SBO"/"SkyblockOverhaul" names/logo). Caveat: several files say they are adapted from other projects — SkyHanni
(LGPL-2.1: `SBOMixinPlugin`, `MixinTest`, `SboVec`, `RaycastUtils`, arrow guess logic credited to a SkyHanni PR,
`MuteBuggedSpadeSounds`), Odin (`LoadoutKeybinds`, `ServerStats` TPS), Skyblocker. Those parts inherit their origin's
terms; check each file's header comment before lifting it. Algorithm *ideas* are free to reimplement.

---

## 2. Architecture and package layout

```
net.sbo.mod
├── SBO.kt                 ClientModInitializer: TimeUtil → DataManager → SBOEvent → SboModules.initAll()
├── config/                own settings framework + WeaveUI settings screen (ConfigGui, presets, search, What's New)
├── settings/              Settings root + categories/ (Burrows, Spade, Warps, RareMobs, Trackers, Drops, ChatSettings,
│                          Tools, Performance, General, Privacy, Keybinds, Themes, Debug) + SettingsMigration
├── diana/                 the Diana feature set
│   ├── burrows/           particle burrow detection, chains, routing, travel time, burrow map upload
│   ├── guesses/           arrow guess, spade (curve) guess, guess optimizer, hub data
│   ├── tracker/           loot/mob/stats trackers, drop announcer, mayor reset, party "!" stat commands
│   ├── sphinx/            Sphinx quiz solver + chat hider
│   ├── guide/             /sboguide gear guide: menu readers, attributes, loadout and stat-source tabs
│   └── achievements/      ~200 SBO achievements + global stats
├── overlays/              HUD overlays (Diana loot/mobs/stats/MF, CoA, chains, bobber, legion, kill timer)
├── partyfinder/           SBO Party Finder (REST + WebSocket backend), Hypixel PF integration, GUI pages
├── profileviewer/         /sbopv GUI (data from SBO backend)
├── customizer/            cosmetics for supporters (name look, logo, colors, player size) + GUI
├── guis/                  hub screen, cloud sync, sounds, achievements, past-events charts, themes/look
├── general/ qol/          party commands, pickup log, mod conflicts/info report, Fast AOTV, loadout keys, message hider
├── compat/                Mod Menu, OneConfig, Iris
└── utils/                 events, chat, data (+cloud), game (World/TabList/ScoreBoard/items/prices/mayor), http,
                           hubcache, overlay, render, waypoint, math, input, medal, time, version
```

### Entry point and startup
`k/SBO.kt`: the `object SBO` runs folder migration and legacy reads in its Kotlin `init {}` (before config load),
loads `Settings` from `config/sbo/`, then `onInitializeClient()` calls `TimeUtil.start()` (NTP sync against
`time.cloudflare.com`), `DataManager.init()`, `SBOEvent.init()` and the generated `SboModules.initAll()`.

### Module registration
- A feature is `@SboModule object X { fun init() { ... } }` (`k/utils/events/annotations/SboModule.kt`). 74 files use
  it. Modules init in **alphabetical order of class name**; the docs forbid inter-module init dependencies.
- No central feature list: adding a feature means writing an annotated object (`DOCS.md` "A new feature needs no line in
  SBO.kt").
- Commands: `Register.command("name", aliases..., argName, completions) { args -> }` wraps Fabric client Brigadier with
  a single greedy string argument (`k/utils/events/Register.kt`). ~50 commands (including dev/test ones).
- Ticks: `Register.onTick(n) { unregister -> }` via `TickScheduler`; `Register.onTick {}` = every tick.

### Event system (`k/utils/events/`)
- Own bus `SBOEvent` with `emit(event: Any)` and `on<T>(priority) {}` returning an unregister lambda.
- `@SboEvent(priority)` on functions in objects; KSP + build task generate a **direct-dispatch registry**
  (`SboEventGeneratedRegistry.emit(eventId, event)`), so annotated listeners are called without reflection or lambdas.
  If an event type also has manual listeners it falls back to a priority-sorted copy-on-write snapshot list.
  Listener lookup per class uses `ClassValue`. 109 `@SboEvent` usages.
- Event sources: Fabric callbacks bridged in `SBOEvent.init()` (world change, disconnect, game close, entity
  load/unload, chat via `ClientReceiveMessageEvents.ALLOW_GAME`, tick, screen open/close/render/mouse, attack) plus
  mixins (packets, HUD render, sounds, slot updates, interactions).
- Event classes in `k/utils/events/impl/{entity,game,guis,packets,partyfinder,diana,render}`; e.g.
  `ParticleReceiveEvent`, `BurrowDugEvent`, `DianaMobDeathEvent`, `InventorySlotUpdateEvent`.
- Chat: `k/utils/chat/ChatHandler.kt` listens to `ChatMessageAllowEvent`, builds the formatted string once per message,
  then runs every registered regex handler (cancelable `Pattern` rules + non-cancelable `Regex` listeners). ~55
  registrations, matched linearly.

### Singletons and state
Everything is a Kotlin `object` (DianaState, WaypointManager, TabList, DataManager, PartyFinderManager...). State is
global and mutable; features reach into each other directly (e.g. `ItemPrices` calls `DianaLoot.updateLines()`,
mixins call `Burrows.INSTANCE.getCloseBurrowDetection()`).

### Enabling / disabling features
- No per-module lifecycle. Each listener checks its setting at the top (`if (!MySettings.x) return` — the "Feature
  Toggle Pattern" in `DOCS.md`). Listeners stay registered.
- Global kill switch "Toggle Everything Off" (`General.toggleEverythingOff`): `Config.useMasterToggle()` attaches it to
  every boolean entry, so all switchable settings read as off without losing their values (`k/config/Config.kt`).
- Settings "subs" (titled groups) can be switched off as a group (`sbo:disabledSubs` key).
- HUD elements have cheap requirement bitmasks (`HUD_IN_HUB`, `HUD_HAS_SPADE`) evaluated every 4 ticks.

---

## 3. Config system

- **Own framework**, not a library: `k/config/` (Config.kt, ConfigEntry.kt, Entries.kt, ConfigGui.kt ~1200 lines,
  ConfigPresets.kt, ConfigSearch.kt, WhatsNew.kt, ModVersion.kt). Uses Gson for JSON.
- **Declaration**: categories are `object X : Category("Id")` with delegated properties:
  ```kotlin
  var arrowGuess by boolean(true) { name = literal("Arrow Guess"); description = literal("..."); since = "0.8.1" }
  var color by color(0x9933CC) { depends(::arrowGuess); allowAlpha = false }
  ```
  Types: boolean, int/long/float/double (range, slider), color (alpha, presets), string, keybind, choice, strings
  (list), option (one enum), options (EnumSet), button. Builders support `depends(...)`/`dependsAny(...)` (UI
  visibility/requirements), `recommended`, `since` (drives "What's New"), `onChange`, `sub { title = ... }` groups,
  `section` (sidebar heading).
- **Root**: `k/settings/Settings.kt` registers 14 categories in order.
- **File**: `config/sbo/config.jsonc` (JSON with comments: descriptions written as comments), shared by all Minecraft
  accounts. Atomic save: write `.tmp` + fsync + atomic move, previous good file copied to `.bak`, unreadable file moved
  to `.broken` and the backup is loaded.
- **Named configs/presets**: `config/sbo/configs/<name>.jsonc`, save/load/rename/delete, diff vs current before
  loading, autosave into the selected preset.
- **Share codes**: `exportCode()` = deflate + base64url JSON of either changed-from-default values or chosen "parts"
  (category or sub). `importAs()` decodes.
- **Migration**: `version` stored in the file; `k/settings/SettingsMigration.kt` (`VERSION = 7`) has `toV1..toV7`
  JSON rewrites (moves between categories, splits, renames). Big folder-layout migration in `k/utils/data/SboFolder.kt`
  (per-account folders, zipped backups of old layouts with README for downgrades).
- **GUI**: `ConfigGui` built with WeaveUI + CSS (`assets/sbo/ui/config/config.css`), searchable (`ConfigSearch`),
  `/sbosettings [category|search]`, Mod Menu entry, "What's New" listing settings whose `since` is newer than last seen,
  option "New Settings Start Off".
- **Themes**: `k/guis/look/SboThemes.kt` — colors, font, window size, background blur for all SBO windows; user themes
  in `config/sbo/themes/`.
- **Non-setting data** is separate (see §5 "Persistence").
- **HUD position editing**: `/sboguis` opens `k/utils/overlay/OverlayEditScreen.kt` (drag, scale);
  positions saved to the per-account `overlayData`; `/sboresethudpositions`. Overlays are clamped on screen and can be
  collapsed to a small "eye" bar in the inventory.

---

## 4. Feature list (by category)

### Diana — burrow finding
- **Arrow Guess** (`k/diana/guesses/ArrowGuessBurrow.kt`, credited to a SkyHanni PR): after digging, reads the arrow
  particles and walks the arrow direction to the first valid grass block (grass with air above) inside measured Hub
  bounds; arrow **sub guesses** (other candidate blocks) in grey; arrow-fail title.
- **Spade Guess / Curve Spade Guess** (`PreciseGuessBurrow.kt`, `SpadeCurve.kt`, `SpadeTrailExtrapolation.kt`): models
  the dripping-lava trail as a cubic Bézier whose only unknown is the burrow block; claims the exact block from 2
  particles; cubic polynomial fit as fallback (`utils/math/PolynomialFitter.kt`, `Matrix.kt`). Removes spade guesses
  that particles disprove.
- **Close Burrow Detection** (`burrows/BurrowDetector.kt`, `ParticleTypes.kt`): classifies nearby burrows as
  Start/Mob/Treasure from particle types while a spade is held; `BurrowParticleClock.kt` models Hypixel's ~1.1 s
  hand-check cycle (fit from server time packets) to know when "no particles" really means "no burrow".
- **Avoid Dead Mob Hitbox** (`OpenBurrowFaces.kt`): computes the parts of a burrow block's faces not hidden by dying
  mob hitboxes (convex polygon clipping, `utils/math/ConvexPolygons.kt`) and only highlights those.
- **Chains** (`ChainTracker.kt`, `ExpiredChains.kt`, `overlays/Chains.kt`): assigns chain step (e.g. 3/10) to burrows
  and guesses, chain-end color, ongoing chains overlay (up to 7), chain-end "use spade" title.
- **Spade Guess Optimizer / "Look For Max Chains"** (`SpadeGuessOptimizer.kt`, WIP): ships every possible burrow block in
  the Hub (`assets/sbo/diana/hub_spots.bin.gz`, since 2026-12-27 `burrow_frequency.bin.gz` with how often each block has a burrow) and suggests where to stand to find new chains, tracking searched
  blocks.
- **Routing** (`BurrowRoute.kt`): "Group Nearby Burrows" picks the order of the next N stops minimizing total time;
  "Chain Ends Last"; hysteresis to stop the line flickering.
- **Travel time model** (`TravelTime.kt`): flight time from a shipped Hub surface heightmap/tree-top bitmap
  (`hub_surface.bin.gz`), per-warp costs **learned from the player's own trips**; `/sbotravel` shows them.
- **Warps** (`utils/waypoint/WaypointManager.kt` `getClosestWarp`, `WarpPoint.kt`, settings `Warps`): guess/rare-mob/
  general warp keybinds, extra warps (Wizard, DA, Castle, Stonks), don't-warp-if-close, block difference, ignore Y,
  bad-warp distance, warp title.
- **Burrow map upload** (`BurrowMap.kt`): while the backend says it is collecting, uploads particle-confirmed dug
  burrow blocks (anonymous count per block).
- **Mute bugged spade sounds** (`MuteBuggedSpadeSounds.kt`).
- **Chunk Cache** (`k/utils/hubcache/`, `j/mixin/hubcache/`): keeps unloaded chunks in memory (optionally on disk at
  `config/sbo/chunk-cache/<server>/<area>.dat`, streamed gzip NBT on a background thread) and renders them as fake
  chunks up to client render distance so arrow guesses can see far. Per-area, Hub-island-only options, pauses if Bobby
  is present. Dev tool `/sbodebughubscan` (`HubBoundsScan.kt`) regenerates the shipped Hub data files.

### Diana — waypoints and rendering
Guess & burrow line, rare-mob line, optimal-order lines, beacon beams (hidden when close), per-type colors, dynamic or
fixed opacity, text size/shadow, times-dug count, distance cutoff, "SkyHanni look", waypoints from chat coordinates
(`x: 20, y: 60, z: 80`), hide own shared waypoints, `/sboclearburrows`.

### Diana — rare mobs (Inquisitor, Manticore, King Minos, Sphinx)
- Detection (`k/diana/DianaMobDetect.kt`, ~740 lines): name armor stands parsed for HP, shuriken star, King hit phase;
  own-spawn matching; cocoon detection; spawn messages/titles; HP alerts; `DianaMobDeathEvent`.
- Share/receive rare-mob coords in party/public chat, per mob; scan loaded world for rare mobs.
- Highlight (glow via render-chest), per-mob color (`RareMobHighlight.kt`).
- **Lootshare Display** (`LootshareDisplay.kt`): counts your melee damage from damage-splash armor stands and shows
  whether you passed 1% HP; lootshare party message; **Lootshare Party Overlay** (`LootshareParty.kt`).
- **Fire Freeze Timer** above mobs in your Fire Freeze circle, freeze-again alert (`FireFreezeTimer.kt`).
- No-shuriken overlay, Mythos mob info, **Kill time** message/party message/overlay (`RareMobKillTime.kt`,
  `overlays/KillTimer.kt`), cocoon alert.
- **Sphinx Solver** (`k/diana/sphinx/`): answers from a question table, clickable answer that runs `/sphinxanswer N`;
  a "Sphinx Answer" keybind clicks it (README says "use at your own risk"); Sphinx chat hider.

### Diana — trackers, drops, stats
- Trackers (`k/diana/tracker/Tracker.kt` reads chat, pickup log and sacks): **Loot** (with prices/profit and playtime),
  **Mob**, **Stats** (mobs since Inquisitor, inqs since Chimera...), **Magic Find** (highest MF on drops), **CoA (Crown
  of Avarice)** session/event tracker. Each in three scopes: session / mayor (event) / total. AFK pause after 15 s
  (`SboTimerManager.kt`). Mayor reset at election end, old one archived as a past event (`MayorReset.kt`, `Mayor.kt`).
- Overlays (`k/overlays/DianaLoot.kt`, `DianaMobs.kt`, `DianaStats.kt`, `MagicFind.kt`, `CrownOfAvarice.kt`): new
  WeaveUI "box" look or legacy text look, compact look, sorting, hide unobtained, combine LS loot.
- Prices: Bazaar (instasell or sell offer) + AH (from SBO backend) + NPC values, NPC-only (Ironman) mode
  (`k/utils/game/ItemPrices.kt`).
- **Past events** `/sboevents` with charts (`k/guis/events/`): per-year Diana event stats, profit portfolio.
- Drop announcer (rare drops, Hilt of Revelations message, big on-screen loot for Chimera/Stick/Relic, Crown of Greed
  title, party drop messages, "Took N mobs to get X" stats message, custom drop messages with placeholders).
- **Medal clips** (`k/utils/medal/MedalIntegration.kt`): triggers clip events in the Medal.tv desktop app via its local
  API on `localhost:12665`.
- Drop/spawn chance calculators `/sbodc <mf> <rarity>`, `/sbosc [tracking]` (`DianaDropChances.kt`, `DianaRates.kt`).
- Diana party `!` commands: `!chim`, `!inq`, `!profit`, `!since <x>`, `!stats <player>` etc.
- **Achievements** (`k/diana/achievements/`): ~200 achievements, pause-menu button, global unlock percentages
  (opt-in sharing), backtrack/reset commands.

### Diana guide (`/sboguide`, `k/diana/guide/`)
Compares the player's gear to a recommended Diana setup: Magic Find / tracking sources with prices, attributes and shard
shopping, pets and pet rules, loadouts, tips. Reads Hypixel menus (`menus/*Reader.kt`: equipment, pets, pet rules,
stats, bestiary, event tasks, attribute menu) and highlights the path through menus (`MenuGuide.kt`). Guide data comes
from the SBO backend (`/guide`, versioned) with bundled fallback `assets/sbo/guide/diana.json`, `items.json`.

### Party Finder (`/sbopf`, `k/partyfinder/`)
Categories and requirements defined by the backend (Diana, Kuudra, fishing events, dragons, Safari, Scatha...);
create/list/join parties; requirement matching mirroring the backend (`ReqMatcher.kt`); auto invite, auto requeue,
auto kick (Kuudra); join requests over a WebSocket (`PartyFinderSocket.kt`, `/pf/ws`) with `/msg` fallback; buttons
injected into Hypixel's party finder menus and an offer to mirror a Hypixel Kuudra listing (`HypixelMenus.kt`,
`HypixelPartyFinder.kt`); party reminders (`PartyEventHints.kt`); blocked players synced with `/block`;
`/sbocheckparty`; onboarding and rules pages; burrows-per-hour stat reporting (`StatReporter.kt`, `EventRecord.kt`,
`BphGuard.kt`).

### Profile viewer (`/sbopv [name|party]`, `k/profileviewer/`)
Stats, networth, skill average, items (packed item data) from the SBO backend `/pv/players/stats`.

### Cloud Sync (`/sbocloud`, `k/utils/data/cloud/`)
Upload/download settings and data to backend slots, three-way diff and merge UI (`CloudDiff.kt` ~770 lines,
`CloudSyncGui.kt`), auto merge, per-profile handling.

### SBO Customizer (`/sbocustomizer`, `k/customizer/`)
Cosmetics for supporters/staff: custom name color/gradient, logo glyph, team tags, recolors, player model size;
rendered for everyone running SBO in chat, tab list (incl. other mods' tab lists) and above heads. List from backend
`/badges`.

### General QoL
Party commands (`!warp`, `!allinv`, `!transfer`, `!promote/!demote`, `!carrot`, `!time`, `!tps`) (`general/PartyCommands.kt`);
Bobber, Legion and Pickup Log overlays; Hide Messages (Diana spam groups, Autopet, Implosion, Sacks); Assume Muted;
resend refused duplicate messages (`ChatMessageQueue.kt`); Phoenix pet announcer; **Fast AOTV** (lower right-click delay
with optional "tick jitter", `qol/FastAotv.kt` + `FastAotvMixin`); loadout keybinds for `/loadouts`; custom sounds
per event with user files in `config/sbo/sounds/` (`utils/SoundHandler.kt`, mp3 via jlayer); themes; Toggle Everything
Off; update checker (Modrinth); info report `/sboinforeport`; auto particle-quality tweak on first SkyBlock join
(`general/SkyblockJoin.kt`); Alpha-network data separation (`utils/data/AlphaData.kt`).

### Debug/dev
Debug category (always-in-SkyBlock, debug messages, internal-state waypoints, disable auto tweaks...), dev-only
commands (`/sbodebughubscan`, `/sbodevsupporter`, `/sbotest*drop`, `/sbodebugburrows`, `/sbodebugentities`).

---

## 5. How it reads Hypixel / SkyBlock data

| Source | Where | Used for |
|---|---|---|
| **Hypixel Mod API** (via hm-api) | `k/utils/HypixelModApi.kt` | Hello (on Hypixel, Alpha vs production), Location (`serverType == SKYBLOCK`, mode for instanced Kuudra/dungeon), Party Info (members, roles, leader; requests spaced 5 s) |
| **Tab list** | `k/utils/game/TabList.kt` | cached lines rebuilt ≤ every 4 ticks only when a player-info packet marked it dirty; `World.updateLocation()` reads `Area: ` → `isInHub()` |
| **Scoreboard** | `k/utils/game/ScoreBoard.kt` | title contains "SKYBLOCK" → `World.isInSkyblock()`; purse; dirty flags from team/score/objective packets |
| **Chat** | `k/utils/chat/ChatHandler.kt` + `Register.onChatMessage*` | dig messages ("You dug out", "Griffin Burrow", chain n/m), RARE DROP, LOOT SHARE, cocoon, sacks, party messages, shared coords; most regexes match on the **§-formatted** string |
| **Particles** (packet mixin) | `ParticleReceiveEvent` | arrow guess, spade trail, burrow detection |
| **Entities** | `EntityLoad/Unload`, armor-stand names | rare mob detection, HP, damage splashes for lootshare |
| **Items** | `k/utils/game/ItemLookup.kt` | SkyBlock id/uuid/timestamp/enchants/reforge from `minecraft:custom_data`, lore lines (lazy cached) |
| **Container menus** | `InventorySlotUpdateEvent`, `diana/guide/menus/*Reader.kt`, `partyfinder/HypixelPartyFinder.kt`, `qol/LoadoutKeybinds.kt` | reading Hypixel GUIs by title + item names/lore |
| **Server time packets** | `k/utils/game/ServerStats.kt` | TPS and server-tick clock (burrow particle clock) |
| **Hypixel public API** | `ItemPrices.kt` (`api.hypixel.net/skyblock/bazaar`), `Mayor.kt` (`/resources/skyblock/election`) | prices, mayor/election timing. No API key needed |
| **Mojang API** | `partyfinder/BlockedPlayers.kt` | name → UUID |
| **Modrinth API** | `utils/version/UpdateChecker.kt` | update check |
| **NTP** | `utils/time/TimeUtil.kt` (`time.cloudflare.com`) + HTTP Date headers (`utils/http/Http.kt`) | trusted wall clock |

Location detection is split: `HypixelModApi.isOnSkyblock` (packet) exists, but `World.isInSkyblock()` (scoreboard
title, polled every tick) is what most features use; area comes from the tab list, not the Mod API's `mode`.

### Own backend: `https://api.skyblockoverhaul.com` (`SBO.API_URL`, client `k/utils/http/SboApi.kt`)
Headers on every call: `x-sbo-key` (if any), `X-SBO-Version`, `x-sbo-uuid` (account UUID).
**Auth**: `k/utils/MojangAuth.kt` performs a Mojang session "join" handshake like a server login (`/auth/mojang/start`
→ `serverId` → join session server → `/auth/mojang/finish`) to obtain a per-account SBO key; no Discord or password.
The key is kept outside the shared config, in `<game dir>/.sbo` (`LocalStore.kt`).

Endpoints and what is sent:
- `/countActiveUsers` every 4 min while in SkyBlock (`utils/http/ActiveUsers.kt`) — UUID + version via headers.
- `/ahItems` (AH prices), `/guide`, `/badges`, `/badge` (own customizer, authed), `/activeUsers`.
- `/achievements/global` (unlocked ids, opt-out in Privacy), `/achievements/stats`.
- `/burrows` (dug burrow block coordinates while collecting), `/burrows/collecting`.
- `/pf/*` party finder: categories, parties CRUD/refresh/report, members check, player stats/profile, event records
  (`/pf/stats/eventRecord`, `/pf/stats/report` — Diana burrows and playtime for burrows/hour; opt-out "Burrows per Hour"),
  rules; WebSocket `wss://api.skyblockoverhaul.com/pf/ws`.
- `/pv/players/stats` profile viewer (backend presumably proxies the Hypixel API, so the client needs no API key).
- `/cloudSync/{slot}` GET/POST/delete — full settings and tracker data.
- `/modConflicts` — info report (settings + conflicting mod names only, sent on user click).
Comments in `StatReporter.kt`/`SboTimerManager.kt` say modifying the reporting code "can get you banned from the SBO
API", i.e. the backend trusts client-reported stats.

### Persistence (`k/utils/data/`)
- `DataManager` (~1200 lines): reflection over `@DataField(fileName)` fields → one Gson JSON file each (SboData,
  achievements, past events, Diana stats, tracker total/session/mayor, party finder state, overlays, sounds). Atomic
  writes, backups (`backup/` zips), single executor.
- Per-account folders `config/sbo/<uuid>/`, per-SkyBlock-profile trees inside the Diana files (`ProfileData.kt`),
  Alpha copies in `alpha/`. Layout documented in the `SboFolder.kt` header.

---

## 6. Rendering / HUD

- **HUD hook**: `j/mixin/events/GuiMixin.java` emits `RenderEvent(GuiGraphicsExtractor)`; `OverlayManager` renders all
  `HudElement`s; also renders in allowed screens (chat, inventory) via `GuiPostRenderEvent`. Hidden when F1, tab list
  shown (also detects other mods' tab lists), debug overlay, or not in SkyBlock.
- **HUD element model** (`k/utils/overlay/`): `HudElement` (name, x, y, scale, allowed screens, requirement bits,
  saved position, collapse "eye") with two kinds:
  - `Overlay` — list of `OverlayTextLine`s (hover/click callbacks, per-line conditions), batched submission
    (`OverlayTextBatch.kt`), cached text widths (`CachedOverlayText.kt`), "dirty then flush" regeneration
    (`DirtyFlushableOverlay.kt`).
  - `WeaveUIOverlay` — a WeaveUI tree with CSS (`assets/sbo/ui/tracker/tracker.css`), laid out only when content
    changes, click/tooltip by CSS selector or element id.
  Example views for the editor (`exampleView`) so empty overlays can still be positioned.
- **World rendering**: Fabric `LevelRenderEvents.COLLECT_SUBMITS` (new submit-based renderer) registered by
  `WaypointRenderer`, `LootshareDisplay`, `FireFreezeTimer`. `k/utils/render/RenderUtils3D.kt` draws filled boxes,
  open-face polygons, lines from the crosshair, labels/billboard text, beacon beams. Custom pipelines
  `LINES_THROUGH_WALLS` / `QUADS_THROUGH_WALLS` (+ OIT variant for 26.3 improved transparency) in
  `SboRenderPipelines.kt`, registered with Iris when present.
- Waypoint lines are precomputed per tick (`WaypointManager.prepareGuessLines`) and only drawn in the render callback.
- **Glow**: render-chest `CustomGlowCallback` for rare mobs.
- **GUIs**: all screens are WeaveUI (HTML-like Kotlin DSL `div/span/button/scroll/modal/tabs`, CSS files under
  `assets/sbo/ui/**`, SVG icons, custom fonts in `assets/sbo/font(s)`). Hub screen `/sbo` (`k/guis/HubGui.kt`).
- **Titles/sounds**: uses vanilla title fields via access widener; custom sounds through its own audio path.

---

## 7. Assessment

### Patterns worth adopting
1. **Compile-time event registry** (KSP + generated direct dispatch) — no reflection at startup, no lambda per call,
   build-time validation of listener signatures; still allows dynamic `on<T>()` listeners with unregister handles.
2. **Annotation-collected modules** (`@SboModule`) so features self-register; build fails on malformed modules.
3. **Dirty-flag caches for tab list and scoreboard** driven by packet mixins (`ClientPacketListenerMixin`) instead of
   re-reading every tick.
4. **Robust config I/O**: atomic write + fsync + `.bak` + `.broken`; versioned JSON migrations; JSONC with descriptions
   as comments; `since` on every setting → automatic "What's New"; share codes; named presets with diffs; master toggle
   that preserves values; grouped sub-toggles.
5. **Physics-exact solvers instead of heuristics**: Bézier spade model, particle-clock modelling of Hypixel's hand
   check, shipped precomputed Hub data (`hub_spots.bin.gz`, `hub_surface.bin.gz`) with a dev command that regenerates
   it. Learned per-player travel/warp times.
6. **Mixin hygiene**: auto-discovered mixins, `require = 0` + `MixinHealth` bytecode check + user-facing conflict
   report; `MixinTest` audits mixins in unit tests; `sbo.lite` to strip cosmetic mixins; `@Pseudo` compat mixins to
   turn off duplicate features in other mods.
7. **Account/profile-scoped data** with an Alpha-network sandbox, so testing never pollutes real stats.
8. **Backend auth via Mojang session join** — gets a verified UUID without asking for any credential.
9. **`@file:CommonCode`** split: pure-logic files compiled once, version-independent, and testable without Minecraft.
10. **Lazy cached item lookups** (`ItemLookup`) and a single formatted-string pass per chat message.
11. **Spaced request queues** (`SpacedRequests`) for Hypixel party info and a chat send queue with duplicate-message
    retry.
12. **Privacy category** listing each upload with an opt-out, and info reports that exclude the full mod list.

### Weaknesses / tech debt
- **Global mutable singletons everywhere**, direct cross-feature calls (prices → overlay, mixins → settings objects).
  Hard to test or reason about ordering; module order is alphabetical by design.
- **No feature lifecycle**: disabled features keep listeners registered and early-return; cost is small per handler
  but adds up (~110 annotated listeners, ~55 chat regexes run linearly on every chat line).
- **Inconsistent conventions**: DOCS forbid work in Kotlin `init {}` yet `World` and `ChatMessageQueue` register ticks
  there; two classes both called `ConfigEntry` (`k/config/ConfigEntry.kt` vs `k/utils/data/ConfigEntry.kt`); three JSON
  stacks (Gson for data/config, kotlinx.serialization for HTTP, hand-written JSONC writer); setting property names mix
  `PascalCase` and `camelCase` (`ClosestGuessColor` vs `arrowGuess`) because ids are tied to saved JSON keys.
- **Location detection duplicated**: scoreboard-title polling for "in SkyBlock" though Mod API location packets are
  available; tab-list "Area:" for the island.
- **Chat regexes on §-formatted text** are brittle to Hypixel formatting changes.
- **God files**: `PartyFinderManager.kt` (1271 lines), `WaypointManager.kt` (1238), `CloudSync.kt` (1224),
  `DataManager.kt` (1218), `ConfigGui.kt` (1190), `ProfileViewerGui.kt` (1144), `DianaLoot.kt` (833).
- **Build complexity**: preprocessor comments *and* a literal string-replacement task for version differences;
  generated sources; a hard-coded local path `G:/SBO/SBO-WeaveUI` in `settings.gradle`; alpha detekt, snapshot Loom.
- **Heavy backend coupling**: prices (AH), guide data, party finder, profile viewer, cosmetics, cloud sync, achievements
  all depend on `api.skyblockoverhaul.com`; trust model for reported stats is "don't modify the client".
- **Rules-sensitive features**: Sphinx Answer keybind clicks the answer, Fast AOTV shortens the vanilla use delay with
  optional "tick jitter", auto-kick in party finder. README itself warns "use at your own risk" for the Sphinx key.
- **Testing**: 17 test classes (`src/test/kotlin/net/sbo/mod/test/`) cover pure logic (cloud diff, config master toggle,
  Diana tracking, lootshare damage/ownership, open burrow faces, profile data, folder migration, themes, chains,
  travel time) plus a mixin audit; no tests for guess solvers end-to-end, chat parsing, or rendering.
- Code borrowed from LGPL SkyHanni and others sits in an Apache-2.0 repo — licensing must be checked per file before reuse.

---

## 8. Key files to read

| File | Why |
|---|---|
| `DOCS.md`, `README.md` | developer guide (modules, events, settings, mixins) and full user feature/command list |
| `k/SBO.kt` | startup order |
| `k/utils/events/SBOEvent.kt`, `k/utils/events/Register.kt`, `event-processor/.../SboEventProcessor.java`, `build-logic/.../GenerateSboEventRegistry.java` | event bus + codegen |
| `j/mixinbase/SBOMixinPlugin.java`, `j/mixinbase/MixinHealth.java`, `j/mixin/events/ClientPacketListenerMixin.java` | mixin discovery/health, packet hooks |
| `k/config/Config.kt`, `k/config/Entries.kt`, `k/settings/Settings.kt`, `k/settings/SettingsMigration.kt` | config framework |
| `k/settings/categories/*.kt` | every user-facing option |
| `k/utils/HypixelModApi.kt`, `k/utils/game/{World,TabList,ScoreBoard,ItemLookup,ItemPrices}.kt` | game-state reading |
| `k/utils/chat/ChatHandler.kt` | chat dispatch |
| `k/diana/guesses/{ArrowGuessBurrow,PreciseGuessBurrow,SpadeCurve}.kt`, `k/diana/burrows/{BurrowDetector,BurrowParticleClock,ChainTracker,BurrowRoute,TravelTime}.kt` | Diana core algorithms |
| `k/diana/DianaMobDetect.kt`, `k/diana/LootshareDisplay.kt` | entity/name parsing |
| `k/utils/waypoint/WaypointManager.kt`, `k/utils/render/{RenderUtils3D,SboRenderPipelines}.kt` | world rendering |
| `k/utils/overlay/{HudElement,Overlay,OverlayManager,WeaveUIOverlay}.kt` | HUD system |
| `k/utils/hubcache/HubChunkCache.kt`, `FakeChunkManager.kt` | Bobby-like chunk cache |
| `k/utils/http/SboApi.kt`, `k/utils/MojangAuth.kt` | backend client + auth |
| `k/utils/data/{DataManager,SboFolder}.kt` | persistence and migrations |
