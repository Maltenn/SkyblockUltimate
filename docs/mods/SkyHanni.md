# SkyHanni 9.8.0: reference analysis

Source analysed: `G:\SkyblockUltimate\sources\SkyHanni-9.8.0\SkyHanni-9.8.0` (read only; nothing was built or run).
All paths below are relative to that folder. `SH/` is short for `src/main/java/at/hannibal2/skyhanni/`.

Scale: about 2,540 Kotlin/Java files and roughly 250,000 lines in `src/main`. There are 946 `@SkyHanniModule` objects, 3,289 `@HandleEvent` handlers and about 1,110 repo-backed regex patterns.

---

## 1. Platform, build and licence

### 1.1 Loader, Minecraft and language

| Item | Value | Evidence |
|---|---|---|
| Loader | **Fabric only.** Forge 1.8.9 support was dropped in earlier versions; the changelog still mentions Forge-era refactors. | `versions/*/src/main/resources/fabric.mod.json`, `docs/CHANGELOG.md` |
| Minecraft | **26.2 and 26.3** (Mojang's new year-based version numbers). The VCS/primary target is 26.3. `versions/26.1/` holds only a leftover `fabric.mod.json`. | `settings.gradle.kts` (`versions("26.2", "26.3")`), `sharedVariables/src/ProjectTarget.kt` |
| Java | 25 toolchain. The mixin `compatibilityLevel` is `JAVA_21`. | `sharedVariables/src/MinecraftVersion.kt`, `src/main/resources/mixins.skyhanni.json` |
| Language | Kotlin 2.4.21 (language version 2.4) for everything. Java is used only for the mixin classes. | `gradle/libs.versions.toml`, `CONTRIBUTING.md` ("All new classes should be written in Kotlin") |
| Mod version | 9.8.0 | `buildSrc/PROJECT_VERSION` |
| Entry points | `main` → `SkyHanniModLoader` (Kotlin adapter); `modmenu` → `compat.ConfigModMenuInterop`; `rei_client` → `compat.SkyHanniReiPlugin`; `skyblockapi:imc/pv-profile` → `api.SkyBlockAPIEventWrappers::onPvLoad`; `fabric-client-gametest` → `test.RepoPatternDumpTest` | `versions/26.3/src/main/resources/fabric.mod.json` |
| Declared incompatibilities | `breaks`: clientspoofer, exordium, opsec, spoofified | same file |

### 1.2 Build setup

- **Gradle (Kotlin DSL)** with **Fabric Loom 1.19.3**. The root build is `stonecutter.gradle.kts` (renamed via `rootProject.buildFileName = "root.gradle.kts"`); the per-version build is `build.gradle.kts`.
- **Multi-version support uses the Stonecutter preprocessor (`dev.kikugie.stonecutter` 0.10).** Every version shares one source tree, and version-specific code sits in comment directives such as `//? if >= 26.3 {` and `//? if rei_compat {`. Only about 22 files use them, so version drift is small. Version-specific code also goes through compat wrappers in `SH/utils/compat/` (`MinecraftCompat`, `RenderCompat`, `ItemCompat`, `NbtCompat` and others).
- `sharedVariables/` is an included build. Its `ProjectTarget` enum holds, for each MC version, the loader, Fabric API, Fabric Language Kotlin, Hypixel Mod API, ModMenu, render-chest, REI and Modrinth coordinates. `MinecraftVersion` holds the Java version and MoulConfig overrides.
- **`buildSrc/` holds custom KSP processors and build tooling:**
  - `ModuleProcessor.kt` finds every `@SkyHanniModule` object, checks that every `@HandleEvent` function sits directly in a module and has a valid signature, and generates `LoadedModules` (the list of module instances). It has an incremental cache (`KspIncrementalCache.kt`).
  - `PrimaryFunctionProcessor.kt` generates `GeneratedEventPrimaryFunctionNames`, a map from a handler name such as `onTick` to its event class. A parameterless `fun onTick()` therefore subscribes to `SkyHanniTickEvent` without naming it.
  - `VersionConstantsProcessor.kt` generates `VersionConstants` (mod version and MC version).
  - Other tooling: `ChangelogVerification` (checks the PR title/body format), `PublishToModrinth`, `DownloadBackupRepo` (bundles tarballs of the SH repo and the NEU repo into the jar as offline fallbacks: `assets/skyhanni/shrepo.tar.gz` and `neurepo.tar.gz`), and build-progress probes.
- **Static analysis:** detekt 2.0 alpha with a **custom rule module** in `detekt/`. Rules include `RepoPatternRegexTestMissing`/`RepoPatternRegexTestFailed` (every regex needs `REGEX-TEST:` example comments that must match), `RepoPatternUnnamedGroup`, `StorageNeedsExpose`, `InSkyBlockEarlyReturn`/`IsInIslandEarlyReturn` (prefer annotation filters over manual checks), `PrivateEventListener`, `AvoidBritishSpelling`, import ordering, and `SkullTexturesUseRepo`. A baseline file is committed.
- **Tests:** JUnit 6 and MockK in `src/test/java/.../test/` (about 30 test classes: string utilities, item modifiers, RepoPattern, config, timing, renderables). There is also a `mixinTest` task (`MixinTest`) that audits mixin application under Fabric Loader, and a Fabric client game test that dumps all repo patterns (`SH/test/RepoPatternDumpTest.kt`).

### 1.3 Dependencies (`gradle/libs.versions.toml`, `build.gradle.kts`)

| Dependency | Use |
|---|---|
| Fabric API, Fabric Language Kotlin | base |
| **MoulConfig 4.8.0** (`org.notenoughupdates.moulconfig:modern-<mc>`), shaded | config GUI and annotations |
| **Hypixel Mod API** 1.0.2 (`net.hypixel:mod-api` plus the Fabric mod at runtime) | location packets |
| libautoupdate 1.3.1 (nea), shaded | self-updater |
| commons-net (shaded) | NTP clock-offset check (`SH/utils/ComputerTimeOffset.kt`) |
| keval (shaded) | `/shcalc` calculator |
| Apache httpclient (shaded) | HTTP |
| render-chest (jar-in-jar) | chest rendering helper |
| REI API (compileOnly) | REI plugin |
| ModMenu | config button |
| DevAuth (runtime, dev only) | Microsoft login in the dev client |
| kotlinx.coroutines (via fabric-language-kotlin) | async work |

### 1.4 Mixins and access wideners

- `src/main/resources/mixins.skyhanni.json` names the package `at.hannibal2.skyhanni.mixins.transformers` and the plugin `mixins.init.SkyHanniMixinPlugin`. **The JSON lists no mixins.** The plugin scans the mod's own jar or class directory and **discovers every class in the transformers package automatically**, so adding a mixin means only adding a file.
- There are 59 mixin classes in `SH/mixins/transformers/` covering the chat component and screen, the client packet listener, `Connection` (packet in/out), entity rendering, the GUI renderer, items, the keyboard and mouse, the sound engine, particles, fonts and the scoreboard. Policy (`CONTRIBUTING.md`): each mixin method makes **one call into a Kotlin hook** in `SH/mixins/hooks/`, and all logic lives there.
- The access widener is in the newer **ClassTweaker** format: `src/main/resources/skyhanni.classtweaker`, about 100 `accessible class/field/method` lines. Stonecutter processes it for each version.

### 1.5 Licence

- `LICENSE` is **GNU LGPL v2.1**.
- What it allows: you may use, study, modify and redistribute the code. If you **copy or modify SkyHanni code**, that code (and works derived from it) must stay under LGPL-2.1 (or GPL), the copyright notices must be kept, and you must provide the corresponding source. LGPL lets a non-LGPL program link to an LGPL *library*, but copying feature code into your own mod makes those files LGPL. A clean approach for a new mod is to **re-implement the ideas** (architecture patterns are not copyrightable), or to keep any copied code in clearly separated LGPL-licensed files with the source published. This is not legal advice.
- Project policy, separate from the licence (`CONTRIBUTING.md`): they ask contributors not to copy *features* from other live mods, and they treat collected *data* (coordinates, item lists) as fair to reuse with credit. Their repo data lives in a separate GitHub repo (`SkyHanniStudios/SkyHanni-REPO`); check that repo's own licence before reusing its data.

---

## 2. Architecture

### 2.1 Package layout (`SH/`)

| Package | Files | Role |
|---|---|---|
| `SkyHanniMod.kt`, `SkyHanniModLoader.kt` | 2 | entry point and global singletons |
| `api/` | 44 | the "backend" APIs that listen to Fabric events and re-post SkyHanni events (`minecraftevents/`), the event bus (`event/`), the Hypixel Mod API bridge (`hypixelapi/`), NEU repo access (`enoughupdates/`), pets, skills, HOTM/HOTF, collections, storage, and others |
| `events/` | 202 | event classes, grouped by domain (garden, dungeon, slayer, fishing, mining, inventory, render, minecraft/packet, hypixel/modapi, and more) |
| `data/` | 250 | state trackers: scoreboard, tab list, chat, island/location, profile storage, purse/bits/sacks, mayors/elections, mobs (`data/mob/`), repo managers (`data/repo/`), island navigation graphs, JSON models (`data/jsonobjects/`) |
| `features/` | 1,009 | the features themselves, one folder per domain (see §4) |
| `config/` | 584 | MoulConfig option classes (`config/features/**`), the ConfigManager, migration, commands (`config/commands/`), storage classes (`config/storage/`), HUD `Position` |
| `utils/` | 264 | utilities: rendering (`render/`, `renderables/`), RepoPattern (`repopatterns/`), trackers (`tracker/`), item/NBT, chat, HTTP (`api/`), coroutines, compat layers, collections |
| `mixins/` | 79 | `transformers/` (Java mixins), `hooks/` (Kotlin logic), `init/` (plugin) |
| `test/` (in main) | 60 | in-game developer tools: `/shdebug`, the error manager, the graph editor, packet logging, copy-scoreboard/tab/item/entity commands, the regex dump |
| `compat/` | 4 | ModMenu, REI, Iris |
| `shader/` | 1 | chroma and other shader uniforms. Shaders live in `assets/skyhanni/shaders/` (rounded rect, circles, gradients, textured translucent) |

### 2.2 Startup and module registration

1. Fabric calls `SkyHanniModLoader.onInitialize()` → `SkyHanniMod.preInit()` → `init()`.
2. `preInit()` iterates over **`LoadedModules.modules`**, a list generated at compile time by KSP from every `object` annotated with `@SkyHanniModule` (`SH/skyhannimodule/SkyHanniModule.kt`). Each object is added to `SkyHanniMod.modules`; this forces the class to load, which runs its `init {}` blocks and creates its repo patterns. Then `SkyHanniEvents.init(modules)` registers the handlers, and `PreInitFinishedEvent` fires.
   - `@SkyHanniModule(devOnly = true)` loads a module only in a dev environment.
   - The `versions/<v>/buildpaths-excluded.txt` file can leave modules out per version.
3. `init()` creates the `ConfigManager`, loads all config files, initialises the NEU repo and then the SkyHanni repo (download or unpack), and fires `InitFinishedEvent`.

There is no dependency-injection framework. **Every feature and API is a Kotlin `object` (singleton)**. Features call APIs directly (`GardenApi.inGarden()`, `SkyBlockUtils.currentIsland`, `FishingApi.isFishing()`) and read config through the global `SkyHanniMod.feature` (a TODO in the code admits it should be renamed `config`). Features typically keep a private `config` getter, for example `private val config get() = SkyHanniMod.feature.garden.visitors`.

### 2.3 Event bus (`SH/api/event/`)

A custom annotation-driven bus; it does not use Fabric events for feature logic.

- Base classes: `SkyHanniEvent` (with `post()`), `CancellableSkyHanniEvent`, `GenericSkyHanniEvent<T>` (listeners filter by type parameter, for example entity events for a specific entity class), and `RenderingSkyHanniEvent` (carries the `GuiGraphicsExtractor` draw context and sets/clears a thread-local draw context around dispatch).
- Handlers: functions annotated with `@HandleEvent`, declared directly inside a `@SkyHanniModule` object (KSP checks this at compile time and `SkyHanniEvents` checks it again at runtime). A handler takes one event parameter, **or none**, in which case the event comes from either:
  - the **primary function name** declared on the event class: `@PrimaryFunction("onTick") class SkyHanniTickEvent`, so `fun onTick()` subscribes automatically (102 events declare one), or
  - the deprecated `eventType`/`eventTypes` parameters.
- `@HandleEvent` options (`HandleEvent.kt`): `onlyOnSkyblock`, `onlyOnIsland`, `onlyOnIslands`, `onlyOnIslandTypeTag`, `onlyOnSkyblockOrFeatures` (outside-SkyBlock feature flags), `priority` (HIGHEST −2 to LOWEST 2), and `receiveCancelled`.
- **Dispatch performance design:**
  - Handlers become `Consumer`s through `LambdaMetafactory` (`SH/utils/ReflectionUtils.kt`), so dispatch avoids reflection.
  - `ListenerCollection` pre-buckets listeners **per island** (one bucket for "outside SkyBlock" plus one per `IslandType`). Posting an event iterates only the listeners valid on the current island. The bucket index changes only on island change, disconnect or repo reload (`SkyHanniEvents.markEventCacheDirty`).
  - The cached predicates (outside-SB feature flags, remote kill switch) are evaluated once per cache generation; only the cancellation and generic-type checks run per event.
  - Event handlers are built lazily per concrete class, and listeners on superclasses are included (`getEventClasses`).
- **Error isolation:** `EventHandler.post` catches each listener's exception, logs it through `ErrorManager.logErrorWithData` (the user gets a clickable chat message that copies a report to the clipboard), shows at most 3 errors per post, and keeps going.
- **Remote kill switch:** `SkyHanniEvents.onRepoReload` reads the repo constant `DisabledEvents`. It can switch off whole events (`disabledHandlers`) or single listeners (`disabledInvokers`), optionally limited to a mod-version range or MC version. A broken feature can be hot-disabled without releasing a new build.
- **Built-in profiling:** each handler counts invocations, and `/shdebug` prints per-event rates (per second over 10 s, 60 s and 5 min).

Main event types (in `SH/events/`, with Fabric/mixin sources in `SH/api/minecraftevents/`):

| Category | Events |
|---|---|
| Lifecycle | `PreInitFinishedEvent`, `InitFinishedEvent`, `ConfigLoadEvent`, `ClientShutdownEvent`, `RepositoryReloadEvent`, `NeuRepositoryReloadEvent`, `ConfigFixEvent` (migration) |
| Time | `SkyHanniTickEvent` (client tick, `isMod(n)`), `ServerTickEvent` (from ping packets, on the Netty thread), `SecondPassedEvent`, `DateChangeEvent` |
| World and connection | `WorldChangeEvent`, `ClientConnectEvent`/`ClientDisconnectEvent`, `IslandChangeEvent`, `AreaChangeEvents`, `HypixelJoinEvent`, `HypixelApiJoinEvent`, `HypixelApiServerChangeEvent`, `ProfileJoinEvent`, `ProfileDataReadyEvent` |
| Chat and HUD text | `SkyHanniChatEvent.Allow` / `.Modify` (235 `onChat` handlers), `ActionBarUpdateEvent`, `TitleReceivedEvent`, `BossbarUpdateEvent`, `MessageSendToServerEvent`, `TabCompletionEvent` |
| Scoreboard and tab list | `RawScoreboardUpdateEvent`, `ScoreboardUpdateEvent`, `ScoreboardTitleUpdateEvent`, `TabListUpdateEvent`, `WidgetUpdateEvent` (per tab widget), `TablistFooterUpdateEvent` |
| Inventory | `InventoryOpenEvent` / `InventoryFullyOpenedEvent` / `InventoryUpdatedEvent` / `InventoryCloseEvent`, `GuiContainerEvent.*` (slot click, background drawn, close), `ToolTipEvent`/`ToolTipTextEvent`, `RenderItemTipEvent`, `RenderInventoryItemTipEvent`, `ReplaceItemEvent`, `OwnInventoryItemUpdateEvent`, `ItemAddEvent` |
| Packets | `PacketReceivedEvent` (Netty thread), `PacketSentEvent` (cancellable) |
| Entities and mobs | `MobEvent.Spawn/DeSpawn/Hurt` (per category), `EntityEvents`, `CheckRenderEntityEvent`, `DataWatcherUpdatedEvent`, `SkyHanniRenderEntityEvent`, `RenderEntityOutlineEvent` |
| Rendering | `GuiRenderEvent.GuiOverlayRenderEvent` / `ChestGuiOverlayRenderEvent` / `GuiOnTopRenderEvent`, `GameOverlayRenderPre/PostEvent` (per vanilla layer), `SkyHanniRenderWorldEvent`, `ScreenDrawnEvent`, `DrawBackgroundEvent` |
| Domain | garden (visitor, pests, contests, farming), slayer, dungeon, fishing (`SeaCreatureFishEvent`), mining, diana, hoppity, kuudra, bazaar, pets, skills (`SkillExpGainEvent`), `SackChangeEvent`, `PurseChangeEvent`, `CollectionUpdateEvent` |
| Tooling | `CommandRegistrationEvent` (154 handlers), `DebugDataCollectEvent` (76), achievement registration |

Policy (`CONTRIBUTING.md`): only `api/` backend classes subscribe to Fabric events; features use SkyHanni events only.

### 2.4 Enabling and disabling features

There is no central feature registry and no per-module enabled flag. Each feature checks its config boolean at the top of each handler (`if (!config.enabled) return` or an `isEnabled()` helper), combined with annotation filters (`onlyOnIsland = GARDEN`). The 983 uses of `onlyOnSkyblock`/`onlyOnIsland` let the bus skip handlers cheaply. Reactive behaviour on config changes uses MoulConfig `Property<T>` plus `ConditionalUtils.onToggle(...)` (about 100 uses). `@FeatureToggle` marks booleans that are real feature toggles, which is used for "mass configuration" and default-options screens (`SH/features/misc/massconfiguration/`).

### 2.5 Commands

Commands are Brigadier based. `SH/config/commands/CommandsRegistry.kt` subscribes to Fabric's `ClientCommandRegistrationCallback` and posts a `CommandRegistrationEvent`. Each module registers its commands with a small DSL: `event.registerBrigadier("sh") { aliases = ...; literalCallback("gui") {...}; argCallback("search", BrigadierArguments.greedyString()) {...} }` (224 registrations). A `CommandCategory` sorts them for `/shcommands`.

### 2.6 Async

`SkyHanniMod` implements a coroutine manager (`SH/utils/coroutines/`) on a `SupervisorJob` scope. `CoroutineSettings("name").withIOContext().withMutex(m).launch { }` gives named, timed-out and mutex-guarded jobs. HTTP, repo download and config saving run off-thread.

---

## 3. Config system

- **Library:** MoulConfig 4.8 (from the NotEnoughUpdates authors). The root is `SH/config/SkyHanniConfig.kt`, which extends MoulConfig `Config` and has `@Category` fields: About, GUI, Garden, Crimson Isle, Rift, Fishing, Mining, Foraging, Hunting, Combat, Slayer, Dungeon, Inventory, Events, Skill Progress, Chat, Misc, Dev, plus a hidden `storage`.
- **Declaring options:** plain Kotlin classes with fields annotated `@Expose` (Gson), `@ConfigOption(name, desc)`, and an editor annotation such as `@ConfigEditorBoolean`, `@ConfigEditorSlider`, `@ConfigEditorDropdown`, `@ConfigEditorDraggableList`, `@ConfigEditorColour`, `@ConfigEditorKeybind` or `@ConfigEditorText`. Nested sections use `@Accordion` or a sub-`@Category`. `@SearchTag` adds search aliases. SkyHanni adds its own: `@FeatureToggle`, `@OnlyDebug`, `GuiOptionEditorBlocked`/`Hidden`, `@NoConfigLink`, a custom keybind editor (`ConfigEditorKeyMapping`, `GuiOptionEditorInputConstantsKey`), and `EnforcedConfigValues` (the repo can force values). Example: `SH/config/features/garden/GardenConfig.kt`.
- **Files** (Gson JSON in `.minecraft/config/skyhanni/`; `ConfigFileType` enum in `SH/config/ConfigManager.kt`): `config.json` (features **plus all per-player/per-profile storage**), `sacks.json`, `friends.json`, `known_features.json`, `jacob_contests.json`, `visual_words.json`, `pets.json`, `storage.json`, `routes.json`, `custom_todos.json`, `sea_creature_settings.json`, `achievements.json`, `seen_contributors.json`. Each file is also written to a backup copy, and old backups expire.
- **Saving:** saves are debounced. `saveConfig(type, reason)` queues a save that is flushed every 10 s on an IO coroutine. Features are saved every 60 s, on shutdown and when the GUI closes. A `ConcurrentModificationException` while saving causes a retry. Nothing is saved on the Hypixel Alpha network.
- **Loading:** lenient Gson, then `ConfigUpdaterMigrator.fixConfig`, then `fillMissingFromDefaults` (merges new default fields into the JSON tree recursively). A corrupt file is copied to a timestamped `-backup.json` and defaults are loaded. In a dev environment a failed load **shuts the game down on purpose** so that a missing migration cannot slip through.
- **Migration (`SH/config/ConfigUpdaterMigrator.kt`):** `CONFIG_VERSION = 149`. The migrator posts a `ConfigFixEvent(old, new, oldVersion)`, and **each feature module handles its own migrations** in `onConfigFix` (218 handlers) with `event.move(since, "old.path", "new.path") { transform }`, `event.transform(...)` and `event.add(...)`. Dynamic prefixes cover per-profile storage paths. Migration runs in passes, one version at a time.
- **Per-profile storage:** `config/storage/Storage.kt` → `players: Map<UUID, PlayerSpecificStorage>` → `profiles: Map<profileName, ProfileSpecificStorage>` (`ProfileSpecificStorage.kt` is 1,115 lines of nested data classes). `ProfileStorageData.profileSpecific` points at the active profile once the profile name is detected (tab list or chat). `Resettable`/`NoReset` mark which data is cleared.
- **GUI editor:** `/sh` (or `/sh <search>`) opens the MoulConfig editor through `ConfigGuiManager.openConfigGui`, which has search. ModMenu integration lives in `compat/ConfigModMenuInterop.kt`. A custom `BlockingMoulConfigProcessor` hides dev-only options from non-developers.
- **HUD position editor:** `SH/config/core/config/Position.kt` stores x, y (negative values anchor right/bottom), scale and centerX/Y. `GuiEditManager` (`SH/data/GuiEditManager.kt`) collects every position rendered in the last 15 s (via `Position.renderRenderable(...)`, which registers it). `/sh gui` or a hotkey opens `GuiPositionEditor` (drag, scroll to scale, reset), which also works on top of open inventories. Each `Position` field must carry `@ConfigLink(owner, field)`. At startup `ConfigManager.findPositionLinks` checks this, and **the dev build crashes if one is missing**. The link lets a user click a HUD element in the editor and jump to its config option.

---

## 4. Feature list (grouped)

Sources: the `SH/features/*` packages (file count per folder in brackets) and `docs/FEATURES.md` (about 2,000 lines, the maintained in-repo feature list). Smaller items are summarised.

### 4.1 Garden / farming (`features/garden`, 121 files; config `config/features/garden`)
- **Visitors:** needed-items display with bazaar/copper prices and sack counts, visitor highlight, new-visitor title/chat notification, visitor timer, rare-reward warning, refusal bypass key, "Craftable!" hint, super-craft button, compact summary, logbook stats, block accidental visitor interaction, colored visitor names, item preview, hide visitor chatter.
- **Crop milestones:** progress/ETA display, best-crop display, overflow milestones, wrong-milestone-step detection, warn-when-close, "Blocks/Second" (BPS), crop break tracker, money per hour (with advanced instant-sell/NPC prices).
- **Farming fortune:** true FF display, per-crop FF, FF breakdown for armor/equipment, tooltip tweaks (compact, breakdown hotkey), personal-best FF gain.
- **Jacob's contests:** contest timer and warning, next-contest display (synced through the elitebot.dev / Elite API), FF needed for medals, contest time needed, unclaimed rewards, stats summary, compact claim, Zorro's Cape protection.
- **Farming helpers:** optimal speed, optimal angles (Squeaky Mousemat), yaw/pitch display, mouse sensitivity reducer and mouse lock, custom farming keybinds, lane-switch notification, start location / last-farmed waypoints, plot borders, plot icons, plot price, crop-start location, prevent breaking crops with wrong tools, transparent farming.
- **Pests:** pest spawn title/message format, pest locations, plot-with-pest markers and waypoints, warp to nearest infested plot, pest profit tracker, bonus pest chance, Sprayonator attract-list and spray display/expiry, pest traps (full/no-bait warnings, release keybind), pest cooldown warning, vacuum stack size, damage-indicator support, sound changes and mutes.
- **Composter:** compact display, upgrade overlay, cheapest organic matter/fuel overlay with profit per hour, low-compost notification, inventory numbers.
- **Other:** garden level display (with fake level-up), farming weight and Elite leaderboards (crop collection, pest kills, monthly), Anita medal profit and shop, SkyMart copper price, greenhouse growth cycle and harvestability/water highlights, DNA analyser solver, Phantomleaf solver, crop fever tracker, Harvest Feast crop, dicer RNG counter, armor drop counter, Carrolyn fetch helper, Pesthunter shop profit, `/shcropspeedmeter`, `/shcroptime`, `/shcropsin`, `/shgardenuptime`, `/shfarmingprofile`, garden warp commands (`/home`, `/barn`, `/tp`).

### 4.2 Dungeons (`features/dungeon`, 32 files)
Clicked-block highlights, milestone display, death counter, clean ending (hides entities/particles after the boss dies), damage-splash hiding in boss rooms, dungeon chat filter and boss-message hider, item hiders (Superboom, blessings, revive stones, flesh, journals, skulls), healer orb/fairy hider, Dungeon Copilot (next-step hints), party finder improvements (class levels, available classes), Croesus (unopened-chest highlight, limit warning, profit overlay, most-profitable chest, Kismet tracking), teammate outlines, starred-mob and Fel skull highlights, deathmite highlight, secret chime, Secret Tracker 3000 guess, Livid finder, Terracotta phase helper, Shadow Assassin jump notification, architect-on-puzzle-fail notification, Trinity helper, Spirit Leap overlay and keybinds, low-health alert, F7 terminal waypoints and Spring Boots helper (`floor7/`), creation cooldown, blood camp timer and move message, dungeon hub race waypoints, item quality as stack size, Tic-Tac-Toe crash joke option.

### 4.3 Slayers and damage indicator (`features/slayer` 29, `features/combat/damageindicator`)
- **Damage Indicator** (`DamageIndicatorManager.kt`, 1,133 lines): a large boss-HP HUD for slayers, dungeon bosses, Kuudra, Arachne, Broodmother, pests, sea creatures and others. It shows DPS, time-to-kill, healing alerts, Voidgloom hit/laser phases, Revenant T5 "BOOM" timing, Vampire steak HP and mania timer, Bacte phases, and can hide vanilla name tags and damage splashes.
- **Slayer:** profit tracker, RNG meter display, mini-boss highlight and lines, boss-spawn-soon warning, wrong-quest warning, items-on-ground, Hyperion broken warning, expensive-drop title, kill timer and time messages, cocoon warning, active-boss transparency, hide irrelevant mobs or mob names, spawn particle hiders, remaining kills display, unspawnable-slayer block, gummy warning.
- **Per boss:** Blaze (daggers display with correct-dagger mark, fire pillar countdown/sound, fire-pit warning, particle hiding), Enderman (Yang glyph warnings, Nukekubi skull highlight and line, line to the boss), Spider (line to the Tarantula, egg-sac highlight, invincible T5 mark), Vampire (mania timer, steak).

### 4.4 Combat and mobs (`features/combat` 34, `features/nether` 36)
Ghost tracker, dragon profit tracker and dragon/protector weights, Broodmother spawn alerts and stages, deployables (overlay, display, reminder), flare display, ferocity display, armor stack display, bestiary data and overlay, instance-chest profit (dungeons and Kuudra), hide damage splashes, mob highlighters (Arachne keepers/boss, area bosses with spawn timers, Corleone, zealots/special zealots, runic mobs, corrupted mobs, voidlings, millennia blazes), Arachne countdown and kill timer, superior dragon notification. **Crimson Isle:** reputation helper (daily quests, kuudra keys), quest item helper, Pablo/Sirih/Avorius helpers, Dojo rank display, volcano explosivity, sulphur skitter box, geyser features, matriarch helper, miniboss respawn timers, rescue-mission waypoints, vanquisher waypoint sharing, Ashfang helpers (gravity orbs, blazing souls, underling timer, blaze colours), Exe/Wai/Zee hitboxes, Kuudra interaction prevention.

### 4.5 Fishing (`features/fishing`, 43 files)
Trophy fish counter, display and Odger features (duplicate hider, gold/diamond alerts, totals), sea creature tracker, rare sea creature highlight/alerts/party announcer, sea creature health overlay and kill time, lootshare sphere, cocoon warning, fishing hook display (bite timer), bobber timer, bait display and warnings, barn timer, shark counter (fishing festival), golden fish timer, hotspot radar guesser and line to hotspot, wormhole finder, totem overlay, thunder sparks highlight, lava replacement, chum bucket hider, Banshee mute, flay particle hider, profit tracker (`tracker/`), sea creature XML GUI.

### 4.6 Mining (`features/mining`, 63 files)
Commission mob highlight and commission block colours, mining event tracker (shared with Soopy's API), powder grinding tracker, HOTM perk level/enable display, powder per perk, Sky Mall display, Crystal Hollows area names/walls, Powder Chest timer, King talisman helper, Deep Caverns parkour, Fossil Excavator solver and profit, Glacite Tunnels maps and cold overlay, Mineshaft corpse/entrance locators, pity display, cave-in timer, corpse tracker and profit, precision mining highlight, Flowstate helper with personal best, gemstone money per hour, metal detector solver, ordered waypoints (Coleweight format, `/sho`), Crystal Nucleus run profit tracker, Golden/Diamond goblin highlight, goblin raid, Dark Monolith tracker, Don Expresso reminder, Fallen Star cult timer, `/shblockstrength`, many mutes.

### 4.7 Foraging and hunting (`features/foraging` 16, `features/hunting` 16)
Foraging quest helper, Moonglade beacon solver and alert, Heart of the Forest (HOTF) features and lottery display, foraging tracker, tree progress HUD, clean tree view, lasso display, Birries/Invisibug/Hideonleaf highlights and finders, phantom muter, attribute shards (overlay in `/am`, tier stack size, tracker, fusion display and keybinds, shard checklist), hunting box value, Huntrap misclick prevention, Safari (Hideyho finder), Agatha coupon profit, honeyhive reminder.

### 4.8 The Rift (`features/rift`, 44 files)
Rift timer, motes NPC price in lore and per session, Enigma Soul waypoints, highlight guide, shy warning, larva/odonata/blobbercyst/splatter-heart highlights, Volt Crux warning, Kloon hacking, crux talisman progress, laser parkour, Dance Room helper, upside-down/lava-maze parkour, living metal helper, defense-block lines, flying motes orbs, blood effigies, Wilted Berberis helper, Horsezooka hider, vermin tracker, punchcard overlay, crafting room helper, Bacte phase/tentacle waypoints/kill zone warning, rift snake, Sun Gecko helper, Timite helpers and tracker, Gunther race route, Ubik cube timer, real-time nametag format.

### 4.9 Events (`features/event`, 72 files)
- **Diana / Mythological** (`diana/`): burrow detection, guess logic (Soopy-style and precise prediction), smooth path between burrows, nearest-warp suggestion, Inquisitor highlight and sharing, mob tracker, profit tracker, Griffin pet warning, chat hider, spade music fix.
- **Hoppity and Chocolate Factory** (`hoppity/`, plus `inventory/chocolatefactory`): egg locator and waypoints, collection stats (`HoppityCollectionStats.kt`, 884 lines), event summary and live card, rabbit/hitman tracking, stray rabbit tracker, time tower warnings, upgrade advice, shop price and highlights, keybinds, party mode, many safety blocks (no closing meal eggs, require booster cookie, and so on).
- **Others:** Carnival (fruit solver, zombie shootout, goals, tickets), Great Spook (primal fear solvers/timers, trick-or-treat alert), Jerry (Jerrypocalypse highlight, line to Jerry), winter (Jerry's Workshop timer, Reindrake warp, frozen treasure tracker), anniversary (century tasks, cake team finder), lobby event waypoints (baskets, presents, eggs), Year of the Pig/Seal/Witch, stock exchange (stonks), event timing, gifting (unique gifting opportunities, gift profit tracker), New Year cake tracker.

### 4.10 Inventory and items (`features/inventory`, 127 files)
Hide not-clickable items (repo-driven rules), item stack-size numbers (`ItemDisplayOverlayFeatures`: star count, minion tier, pet level, potion level, bestiary level, attribute tier and many more), sack display and sack value, chest value, estimated item value (`features/misc/items/EstimatedItemValueCalculator.kt`, 948 lines), auction house (highlighter, outbid warning, price comparison, copy underbid price, Coflnet link), bazaar (order colours, best sell method, cancelled-order clipboard, update timer, craft materials from bazaar, daily limit tracker, hide order owner), anvil combine helper, enchant parsing and colouring (SBA style), ultimate enchant star, reforge helper, Power Stone guide and favourites, stats tuning, harp helpers, experimentation table (Superpairs, Chronomatron, Ultrasequencer helpers, profit tracker, dry streaks), custom wardrobe, loadout keybinds, page scrolling, focus mode, quick craft confirmation, shift-click equipment/brewing/NPC sell, super craft presets, middle-click fix, Get-from-Sacks keybinds, prevent item sell, NPC trade helper, trade value, museum highlights, essence/carnival shop helpers, old SkyBlock menu, improved SB menus, evolving item timers, Fann cost, XP in inventories, SkyBlock XP bar, Bonzo mask highlight, hub selector capacity, snake game WASD.

### 4.11 Chat (`features/chat`, 26 files)
Chat filter (`ChatFilter.kt`, 798 lines, many categories, partly repo-driven via `PlayerChatFilter`), player chat format editor (reorder/hide rank, level, emblem, faction, ironman/bingo symbols, level colour as name), compact potion messages, bestiary level-up shortening, sack change hider, SkyBlock XP in chat, bits gained, translator (Google Translate endpoint), right-click to copy chat, current-channel display, compact coin amounts, sound responses, Dark Auction winning item, `/shtodos` (NEU-compatible, community downloads), `/shcalc`, rainbow action bar, achievements (`features/achievements`, 35 files, `/shachievements`).

### 4.12 GUI and HUD (`features/gui`, 87 files)
**Custom Scoreboard** (`gui/customscoreboard/`, 36 element classes, each line type is a `ScoreboardElement` with its own regexes in `ScoreboardPattern.kt`, 1,035 lines; unknown-line handling, number differences, events section), tab widget display (render any tab widget as a HUD element), compact tab list (`misc/compacttablist`), mayor overlay, quiver display and low-quiver warnings, beacon power, Legion/Bobbin' Time, movable vanilla HUD (action bar, held-item tooltip, hotbar, XP bar editable), chroma (SBA-style chroma text through shaders), GUI scale options.

### 4.13 Misc (`features/misc`, 141 files)
Pet display and pet XP tooltip (`features/pets`), skill progress display (`features/skillprogress`), non-god potion effects display and expiry warnings, real time / in-game date, TPS and ping (`/shtps`, `/shping`), server restart title, kick duration, limbo time and stats, last servers notification, auto-join SkyBlock, Discord Rich Presence (own IPC implementation in `misc/discordrpc/`), marked players (`/shmarkplayer`), party member outlines and party commands (`!ping`, `!tps`, transfer, kick with reason, allinvite requests), custom text box, `/sendcoords`, visual words (`/shwords`, replace any text client-side), particle hider, hide far entities and dead entities, hide armour, fix ghost entities, glowing dropped items, Trevor the Trapper helpers, Tia relay helper, teleport pad names, fairy-soul pathfinder (NEU souls), area navigation (`/shnavigate`, `/shnavigateall`, using island graphs), carry tracker, Draconic sacrifice tracker, frog mask, fruit bowl, cake counters, user luck breakdown, magical power display, colour hex in lore, crash-on-death joke option, muted narrator warning, mod list command, auto-updater (`misc/update`, libautoupdate plus Modrinth), mass configuration / default options, contributor tags.

### 4.14 Smaller domains
Bingo (`features/bingo`, 20: bingo card display with hidden-goal tips, minion craft helper, compact chat, rank as stack size), minions (upgrade helper, XP from storage, inferno minion profit and fuel safety), item abilities (cooldowns as stack size and HUD, Fire Veil circle, Fire Freeze timer), summonings (soul display, summon HP list), fame, stranded, cosmetics (following line, arrow trail), commands (`features/commands`, 20: `/shcommands`, `/wiki` redirect, party transfer `/pt`, sack tab-complete, `/shremind`, command autocomplete and shortened warps).

---

## 5. How it reads Hypixel / SkyBlock data

### 5.1 Hypixel Mod API (packets)
`SH/api/hypixelapi/HypixelEventApi.kt` uses the official `net.hypixel:mod-api` (the Hypixel Mod API Fabric mod is a required dependency). It subscribes to `ClientboundLocationPacket` and handles `ClientboundHelloPacket`:
- **Hello** → `HypixelApiJoinEvent(isAlpha)` (the environment field detects the Alpha network).
- **Location** → `HypixelApiServerChangeEvent(serverName, serverType, lobbyName, mode, map)`.

`HypixelLocationApi.kt` turns these into `inHypixel`, `inSkyblock`, `island` (mapped from `mode` through `IslandType.apiName`, for example `"garden"`, `"mining_3"` or `"crystal_hollows"`), `serverId`, lobby, limbo and guest state. Changing `island` marks the event-bucket cache dirty. `data/hypixel/IslandDetectionWatcher.kt` and `data/LocationFixData.kt` (repo-driven fixes by coordinate box) refine this.

### 5.2 Hypixel public REST API (no key)
Only **keyless** v2 resource endpoints are used, through a wrapper in `SH/utils/api/` (`ApiUtils`, `ApiStaticPath`, typed responses and an option to disable an API):
- `https://api.hypixel.net/v2/skyblock/bazaar` (`data/bazaar/HypixelBazaarFetcher.kt`, polled periodically)
- `https://api.hypixel.net/v2/resources/skyblock/items` (`features/inventory/bazaar/HypixelItemApi.kt`, NPC prices)
- `https://api.hypixel.net/v2/resources/skyblock/election` (`data/ElectionApi.kt`, mayors)
- `https://api.hypixel.net/v2/resources/skyblock/bingo` (`features/bingo/BingoApi.kt`)

No player-data endpoints and no API key. Profile data comes from parsing the game (see below), and the mod can also receive data from a profile-viewer mod through the `skyblockapi:imc/pv-profile` entry point.

### 5.3 Third-party APIs (there is no SkyHanni-run backend)
| Host | Purpose | File |
|---|---|---|
| `api.eliteskyblock.com` (Elite farming) | lowest-BIN prices (`/resources/auctions/neu?mode=smooth`, every 2 min), farming weight, leaderboards, upcoming Jacob contests and contest sync, Harvest Feast | `SH/utils/ItemPriceUtils.kt`, `SH/api/EliteDevApi.kt`, `data/garden/FarmingWeightData.kt`, `data/garden/EliteFarmersLeaderboard.kt`, `features/garden/GardenNextJacobContest.kt` |
| `api.soopy.dev/skyblock/chevents` | crowd-sourced mining event tracking | `features/mining/eventtracker/MiningEventTracker.kt` |
| `translate.googleapis.com` | chat translation | `features/chat/translation/GoogleTranslator.kt` |
| `api.github.com` and `github.com/.../archive/<sha>.tar.gz` | repo updates | `data/repo/GitRepo.kt` |
| `api.modrinth.com` | update checks | `features/misc/update/` |
| `sky.coflnet.com`, `skyblock.bz`, `sky.shiiyu.moe`, wiki | links opened in the browser only | various |

### 5.4 Data repositories
`data/repo/AbstractRepoManager.kt` is a generic GitHub-tarball repo manager with these steps:
1. Fetch the latest commit SHA from the GitHub API.
2. Compare it with the stored commit (`RepoCommitStorage`).
3. Download `archive/<sha>.tar.gz`.
4. Unpack it to disk or **into an in-memory file system** (`MemoryRepoFileSystem`, config `unzipToMemory`).
5. Fire the reload event.

If anything fails it falls back to the **backup tarball bundled in the jar**. It includes status/reload/update commands, chat progress reporting and diagnostics. The user and branch can be changed in the Dev config, which enables testing of repo pull requests.

- **SkyHanni-REPO** (`SkyHanniStudios/SkyHanni-REPO`, `SkyHanniRepoManager`, `.minecraft/skyhanni/shrepo`): JSON "constants" read through `event.getConstant<T>("Name")` into Kotlin data classes in `data/jsonobjects/repo/`. Constants seen include: `regexesModern` (all regex overrides), `DisabledEvents` (kill switch), `Items`, `ItemDisplayNames`, `ItemAliases`, `Garden`, `Slayer`, `TrophyFish`, `Bazaar`, `Enchants`, `Pets`, `Mining`, `MinionXP`, `HoppityEggLocations`, `EnigmaSouls`, `EventWaypoints`, `Warps`, `HideNotClickableItems`, `PlayerChatFilter`, `ChangedChatErrors`, `ErrorManager`, `CrimsonIsleReputation`, `DianaDrops`, `misc/IslandGraphSettings`, island graphs, parkour routes, `sacks`, `leveling`, `petnums` and others. A lot of game knowledge (drops, waypoints, prices to track, NPC data) is **data, not code**.
- **NEU repo** (`NotEnoughUpdates/NotEnoughUpdates-REPO`, `api/enoughupdates/EnoughUpdatesRepoManager.kt` and `EnoughUpdatesManager.kt`): item definitions (display names, lore, textures, internal IDs), recipes (used for craft cost and the "craftable" logic), and constants. `NeuInternalName` (`SH/utils/NeuInternalName.kt`) is the item-ID type used everywhere, and `NeuItems`/`ItemResolutionQuery` resolve an `ItemStack` or display name to an internal name.

### 5.5 RepoPattern: remotely updatable regexes (`SH/utils/repopatterns/`)
This is the core parsing idea. Every regex is declared as a delegated property with a **stable key and a local default**:

```kotlin
private val patternGroup = RepoPattern.group("garden.visitor")
/** REGEX-TEST: §6§lNEW VISITOR §r§aJacob ... */
private val newVisitorPattern by patternGroup.pattern("new", "§6§lNEW VISITOR ...")
```

- At repo load, `RepoPatternManager.loadPatternsFromDump(getConstant("regexesModern"))` swaps in remote overrides by key. **Hypixel text changes can be fixed by a repo commit, with no mod release.** A remote pattern that fails to compile falls back to the local default.
- Groups, exclusive groups (one owner per namespace, checked by `checkExclusivity`) and list patterns (`ofList`) are supported. Patterns are bound during pre-init; keys must follow a strict shape (`verifyKeyShape`).
- A Fabric client gametest dumps all keys and defaults (`RepoPatternDump`) so CI can publish the default set to the repo.
- Detekt enforces `REGEX-TEST:` comments and checks that they match. `/shrepopatterns` (`RepoPatternGui`) shows which patterns are remote or overridden.
- Matching helpers live in `SH/utils/RegexUtils.kt` (`pattern.matchMatcher(text) { group("name") }`, `firstMatcher` over lists, `anyMatches`), plus `ComponentMatcherUtils` for matching on styled text components.

### 5.6 Chat
Fabric `ClientReceiveMessageEvents.ALLOW_GAME`/`MODIFY_GAME`/`GAME_CANCELED` are handled in `api/minecraftevents/ClientEvents.kt` and passed to `SH/data/ChatManager.kt`. The manager posts `SkyHanniChatEvent.Allow` (a listener can block the message with a *reason*, or replace it by chat line ID) and `SkyHanniChatEvent.Modify` (replace the component). Every decision is logged per reason to files (`chat/filter_blocked/<REASON>`) and to an in-game `/shchathistory`. Messages from other mods are tracked too. Messages the mod sends itself are tagged (`skyhanniCreated`) to avoid feedback loops. `data/hypixel/chat/PlayerChatManager.kt` parses player messages (all/party/guild/co-op/private) into structured events for the chat formatter. Messages are matched as formatted strings with `§` codes.

### 5.7 Scoreboard, tab list, action bar, boss bar, titles
- `SH/data/ScoreboardData.kt` reads the sidebar each tick (it listens to scoreboard packets to know the objective), cleans the lines (joining team prefix and suffix, stripping odd characters), and posts `RawScoreboardUpdateEvent`, `ScoreboardUpdateEvent(new, old)` and `ScoreboardTitleUpdateEvent` only when something changes.
- `SH/utils/TabListData.kt` reads the player tab overlay, sorted like vanilla, on tick and on packets, and posts `TabListUpdateEvent` and `TablistFooterUpdateEvent`. `SH/data/model/TabWidget.kt` is an enum of about 50 **tab widgets** (Area, Server, Profile, Bank, Pet, Commissions, Composter, Pests, Jacob's contest and more), each with a repo-backed header regex. It splits the tab list into widgets and posts `WidgetUpdateEvent` per widget (`onWidgetUpdate`). This is the main source of area, profile type, purse-like stats and skill data.
- `SH/data/HypixelData.kt`: profile name (tab widget or chat), player counts, ironman/stranded/bingo modes, SkyBlock area (`⏣` scoreboard line).
- `ActionBarData`/`ActionBarStatsData`: health, defence, mana and similar from the action bar. `BossbarData`, `TitleReceivedEvent` and `SH/data/title/` handle the boss bar and titles.

### 5.8 Inventories, items, NBT and lore
- `SH/data/OtherInventoryData.kt` watches `ClientboundOpenScreenPacket`, `ContainerSetContent` and `ContainerSetSlot` packets to detect when a chest GUI's contents have **fully arrived**. It then posts `InventoryFullyOpenedEvent` (title, size, `Map<slot, SafeItemStack>`) and later `InventoryUpdatedEvent` and `InventoryCloseEvent`. Features match the inventory *title* with a RepoPattern and read the slots (101 handlers). `InventoryDetector` is a reusable "am I in inventory X" helper.
- Item data: `SH/utils/ItemUtils.kt` (1,066 lines) and `SkyBlockItemModifierUtils.kt` read `DataComponents.CUSTOM_DATA` (the old `ExtraAttributes`): `id`, `uuid`, enchantments, reforge, stars, hot potato books, gemstones, attributes, pet info, timestamps and more. `CachedItemData` caches derived values (internal name, rarity, category) per stack. Lore parsing goes through `getLore()` plus RepoPatterns. `LorenzRarity` and `ItemCategory` are read from the last lore line.
- Own inventory: `OwnInventoryData` (item pickup/add detection, `ItemAddManager`, sacks through `SackApi` and sack chat messages).

### 5.9 Mobs and entities (`SH/data/mob/`)
`MobDetection` and `MobFactories`/`MobFilter` (439 lines) group Hypixel's multi-entity mobs (a base entity plus nametag armour stands and extra entities) into `Mob` objects with `category` (BASIC, DUNGEON, SLAYER, SUMMON, PLAYER, DISPLAY_NPC, SPECIAL, PROJECTILE…), name, level/tier, owner, star/attribute. They post `MobEvent.Spawn/DeSpawn/Hurt` and handle retries, island exceptions and watchdog checks. `MobData` holds the current sets (players, skyblock mobs, NPCs…). `LineToMobHandler` draws lines to mobs.

### 5.10 Locations and navigation
`IslandType` (enum with a display name and Mod API name, plus `IslandTypeTag` groups). `SkyBlockUtils.currentIsland`, `inSkyBlock`, `graphArea`. **Island graphs** (`SH/data/IslandGraphs.kt`, `data/model/graph/`): repo-supplied node/edge graphs per island with tagged nodes (NPCs, fairy souls, warps, areas) and Dijkstra pathfinding (`DijkstraTree`). They drive `/shnavigate`, area detection, the fairy-soul pathfinder and route rendering. An in-game graph editor (`SH/test/graph/GraphEditor*.kt`) is used to author them. Waypoint import/export supports Skytils and Coleweight formats (`data/model/waypoints/`).

---

## 6. Rendering and HUD

### 6.1 HUD elements
- Fabric `HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, "skyhanni:gui_render_layer")` → `RenderData.postRenderOverlay` → `GuiRenderEvent.GuiOverlayRenderEvent` (and `GuiOnTopRenderEvent`). Inside inventories `ChestGuiOverlayRenderEvent` is posted from the background-drawn event, with an optional separate "chest GUI" position offset (`GuiEditManager.withChestGuiPosition`). Rendering stops while the position editor or visual-words GUI is open, when F1 hides the GUI, or (optionally) when the F3 debug screen is open. A global `GlobalRender.renderDisabled` switch also exists.
- **Renderable system** (`SH/utils/renderables/`, `Renderable.kt` is 1,215 lines): a small retained-mode UI toolkit. Primitives (text, wrapped text, item stack, circle, placeholder), containers (vertical, horizontal, table, sliding window, searchable lists, inventory grid), decorators (background, border, hover, tooltip), interactables (clickable text and buttons, drag-and-drop lists, scroll input, search text input), animations (rotating/bouncing items, DVD logo, orbit). Features **build a `Renderable` when data changes** (event-driven, often in `onSecondPassed` or on events) and draw it each frame with `config.pos.renderRenderable(display, posLabel = "...")`. That call applies position and scale and registers the element with the GUI editor. Example: `SH/features/fishing/SharkFishCounter.kt`.
- Trackers (`SH/utils/tracker/`): `SkyHanniTracker`, `SkyHanniItemTracker`, `SkyHanniBucketedItemTracker` and `SkyhanniTimedTracker` provide a shared base for every profit/drop tracker. Each gets total and session views, per-item hide/remove, price-source selection, coins per hour, uptime, and storage in the profile JSON, which keeps about 30 trackers consistent.
- Vanilla HUD layer hooks: `GameOverlayRenderPre/PostEvent` per layer (hotbar, XP bar/number, action bar, held-item tooltip, tab list) through mixins on `Gui`/`Hud`, so the mod can move, scale or hide them.
- Custom GPU work: their own render pipelines and layers (`utils/render/SkyHanniRenderPipeline.kt`, `SkyHanniRenderLayers.kt`, `SkyHanniVertexFormats.kt`), shaders for rounded rectangles, circles, radial gradients and chroma, a picture-in-picture renderer (`SkyHanniPipCoordinatorRenderer`), and an item render atlas (`utils/render/item/SkyHanniItemRenderCoordinator`) for drawing many items cheaply. Text rendering helpers are in `GuiRenderUtils` and `DrawContextUtils`.

### 6.2 World rendering
- Fabric `LevelRenderEvents.COLLECT_SUBMITS` → `SkyHanniRenderWorldEvent(poseStack, cameraState, submitNodeCollector, partialTicks)` (115 `onRenderWorld` handlers).
- Extension helpers in `SH/utils/render/WorldRenderUtils.kt` (1,066 lines): `drawWaypointFilled`, `drawFilledBoundingBox`, `drawHitbox`, `drawEdges`, `outlineTopFace`, `fillFace`, `renderBeaconBeam`, `drawString`/`drawDynamicText` (billboard text with distance scaling), `draw3DLine`, `draw3DBezier2`, `draw3DPathWithWaypoint`, `drawLineToEye`/`drawLineToCrosshair`, `drawSphereInWorld`/wireframe, `drawCylinderInWorld`, `drawCircleFilled/Wireframe`, `drawPyramid`, and interpolation helpers (`exactLocation`, `exactBoundingBox` for entities). There are also `LineDrawer`/`QuadDrawer` batching helpers, `DeferredDrawer`, and `FrustumUtils` for culling.
- Block highlighting: `utils/blockhighlight/` (`SkyHanniBlockHighlighter`, timed highlights). Path rendering: `data/navigation/PathRenderer.kt`.
- **Entity highlighting:** `mixins/hooks/RenderLivingEntityHelper.setEntityColor(entity, color) { condition }` tints models or applies a glow/outline colour (`getEntityGlowColor`, through `RenderEntityOutlineEvent`). There are also `EntityTransparencyManager` (make entities transparent), `CheckRenderEntityEvent` (cancel to hide an entity), particle suppression (`ParticleSuppressionStore`, `ParticleEvent` cancel) and armour hiding (`HideArmorHook`).

### 6.3 GUI overlays
- Inventory overlays: `RenderItemTipEvent`/`RenderInventoryItemTipEvent` (stack-size text), `GuiContainerEvent.BackgroundDrawnEvent` plus `HighlightOnHoverSlot`/slot highlighting (`highlight(color)` on slots), `ToolTipEvent` (lore edits), `ReplaceItemEvent` (swap displayed items, for example in custom menus), `ScreenDrawnEvent`.
- Full custom screens: `SkyHanniBaseScreen`, `AbstractCustomMenuScreen`, `SkyHanniGuiContainer` (custom wardrobe, Hoppity stats, repo pattern GUI, visual words GUI, graph editor).

---

## 7. Assessment

### 7.1 Patterns worth adopting
1. **Compile-time module discovery with KSP plus annotation-based event handlers** (`@SkyHanniModule`, `@HandleEvent`, primary function names). There is no manual registration list, signatures are validated at build time, and `LambdaMetafactory` invokers make dispatch fast.
2. **Location-bucketed event dispatch** (`ListenerCollection`): handlers declare `onlyOnIsland`, and the bus pre-sorts listeners per island, so thousands of handlers cost almost nothing off-island. Island filtering is the bus's job, not each feature's.
3. **RepoPattern: every regex has a stable key, a local default and a remote override**, plus `REGEX-TEST` comments enforced by detekt and a CI dump. This is the most valuable idea for a mod that has to survive Hypixel text changes without releases.
4. **Remote kill switch** (`DisabledEvents` in the repo, scoped by version) and repo-enforced config values: broken or rule-breaking features can be disabled for every user within minutes.
5. **Data in a versioned GitHub repo, downloaded as a tarball with a bundled offline fallback** (and the option to point at a PR branch for testing). Waypoints, drop tables, item lists and graphs ship without a release.
6. **Backend/feature split:** only `api/` and `data/` touch Minecraft or Fabric events and parse raw game state. Features consume clean domain events (`WidgetUpdateEvent`, `InventoryFullyOpenedEvent`, `SackChangeEvent`, `MobEvent.Spawn`).
7. **Decentralised config migrations** (`ConfigFixEvent` handled by the owning feature, with a version number per move), plus fill-missing-from-defaults and corrupt-file backups.
8. **The `Position` + `@ConfigLink` + GUI editor trio:** every HUD element is movable and scalable for free, and clicking it in the editor jumps to its options. The dev build enforces the link.
9. **Reusable building blocks:** the `Renderable` toolkit, the shared `SkyHanniTracker` family, `NeuInternalName` with pricing (`ItemPriceUtils` with a selectable `ItemPriceSource`), and the `Mob` abstraction over Hypixel's multi-entity mobs.
10. **Developer tooling inside the mod:** `/shdebug` with `DebugDataCollectEvent` (each module adds its own debug section), per-event invocation statistics, `/shchathistory` with block reasons, copy commands for scoreboard, tab, items and entities, the graph editor, and clipboard error reports.
11. **Strict, automated conventions:** custom detekt rules, a mixin audit test, a changelog format check, and "one Kotlin call per mixin".

### 7.2 Weaknesses
- **Global mutable singletons everywhere.** 946 `object`s plus `SkyHanniMod.feature` (580 direct `SkyHanniMod.feature.` references in `features/`). There is no dependency injection and no interfaces, so features are hard to unit-test, and the test suite covers only utilities, not feature logic. Hidden coupling: features import each other's APIs directly (for example `ItemPriceUtils` → `BazaarApi`/`HypixelItemApi` in `features/inventory/bazaar`, so some "APIs" live inside `features/`).
- **No feature lifecycle.** Features cannot be loaded or unloaded; "disabled" means "every handler returns early". Per-feature state reset depends on remembering `onWorldChange`/`onIslandChange` handlers (163 `onWorldChange` handlers). The enable check is copy-pasted at the top of every handler.
- **Very large classes and files:** `Renderable.kt` 1,215 lines, `DamageIndicatorManager.kt` 1,133, `ProfileSpecificStorage.kt` 1,115, `ItemUtils.kt` 1,066, `WorldRenderUtils.kt` 1,066, `ScoreboardPattern.kt` 1,035, `EstimatedItemValueCalculator.kt` 948, `ChatFilter.kt` 798. There are 326 files with TODOs, deprecated APIs kept for compatibility (`HandleEvent.eventType`), a known "rename feature to config" TODO, and naming leftovers (`Lorenz*` classes).
- **Storage design:** per-profile storage lives inside the main `config.json` (`SkyHanniConfig.storage`), next to a separate `storage.json`. Feature settings and large, frequently changing game data share one file that is fully re-serialised on every save. The 13 separate JSON files have overlapping purposes.
- **Threading hazards:** `PacketReceivedEvent` and `ServerTickEvent` fire on the Netty thread and go through the same bus. Handlers must remember not to touch game state (the docs warn about it, but nothing enforces it).
- **Polling where events would do:** scoreboard and tab list are re-read every tick and diffed, and many features use `onTick`/`onSecondPassed` (about 270 handlers). Strings with `§` colour codes are matched after flattening components, which is fragile and allocates a lot.
- **Duplication:** many island features re-implement similar tracker/HUD/waypoint/highlight code with small variations. Some data is duplicated between FEATURES.md, the changelog and the config descriptions. Chat matching runs over 235 `onChat` handlers, each testing its own regexes against every message (no central dispatch by message prefix).
- **Dependence on third parties:** prices rely on the Elite API (lowest BIN) and on the NEU repo. The mining event tracker relies on Soopy's API. If they disappear, features degrade.
- **Size and build complexity:** KSP processors, Stonecutter, custom detekt rules, shading and jar-in-jar make it a heavy project to fork, although it is well documented in `CONTRIBUTING.md`.

---

## 8. Key files to read

| # | File | Why |
|---|---|---|
| 1 | `src/main/java/at/hannibal2/skyhanni/SkyHanniMod.kt` | entry point, global state, lifecycle |
| 2 | `buildSrc/src/main/kotlin/at/hannibal2/skyhanni/skyhannimodule/ModuleProcessor.kt` | KSP module discovery and handler validation |
| 3 | `SH/api/event/SkyHanniEvents.kt`, `EventHandler.kt`, `EventListeners.kt`, `ListenerCollection.kt`, `HandleEvent.kt` | the event bus, island buckets, kill switch |
| 4 | `SH/utils/repopatterns/RepoPattern.kt`, `RepoPatternManager.kt` | remotely updatable regexes |
| 5 | `SH/data/repo/AbstractRepoManager.kt`, `SkyHanniRepoManager.kt`, `SH/api/enoughupdates/EnoughUpdatesRepoManager.kt` | repo download, fallback, reload |
| 6 | `SH/config/ConfigManager.kt`, `ConfigUpdaterMigrator.kt`, `SkyHanniConfig.kt`, `config/core/config/Position.kt` | config, migration, HUD positions |
| 7 | `SH/data/GuiEditManager.kt`, `SH/data/RenderData.kt`, `SH/api/minecraftevents/RenderEvents.kt`, `ClientEvents.kt` | HUD pipeline and Fabric bridge |
| 8 | `SH/utils/renderables/Renderable.kt`, `SH/utils/render/WorldRenderUtils.kt` | 2D UI toolkit and 3D draw helpers |
| 9 | `SH/api/hypixelapi/HypixelEventApi.kt`, `HypixelLocationApi.kt`, `SH/data/IslandType.kt` | location detection through the Mod API |
| 10 | `SH/data/ChatManager.kt`, `SH/data/ScoreboardData.kt`, `SH/utils/TabListData.kt`, `SH/data/model/TabWidget.kt`, `SH/data/OtherInventoryData.kt` | the core game-state parsers |
| 11 | `SH/data/mob/MobDetection.kt`, `MobFilter.kt`, `Mob.kt` | mob abstraction |
| 12 | `SH/utils/ItemUtils.kt`, `SkyBlockItemModifierUtils.kt`, `NeuInternalName.kt`, `ItemPriceUtils.kt` | item and price model |
| 13 | `SH/utils/tracker/SkyHanniTracker.kt` | shared tracker base |
| 14 | `SH/data/IslandGraphs.kt`, `SH/data/model/graph/*` | navigation graphs |
| 15 | `SH/features/fishing/SharkFishCounter.kt` (small), `SH/features/garden/visitor/*` (large) | typical feature shape |
| 16 | `CONTRIBUTING.md`, `docs/FEATURES.md`, `detekt/` rules | conventions, full feature list, enforced rules |
| 17 | `stonecutter.gradle.kts`, `build.gradle.kts`, `sharedVariables/src/ProjectTarget.kt`, `src/main/resources/skyhanni.classtweaker`, `SH/mixins/init/SkyHanniMixinPlugin.java` | build, multi-version, access widener, mixin auto-discovery |
