# Skyblocker: architecture and feature reference

Source analysed: `G:\SkyblockUltimate\sources\Skyblocker-main\Skyblocker-main` (main branch, `mod_version = 6.12.0-beta.2`).
All Java paths below are relative to `src/main/java/de/hysky/skyblocker/` unless they start with `src/`, `buildSrc/` or a repo-root file name.

Size: 1,292 Java files in `src/main` (about 66k lines), 0 Kotlin files, 75 unit-test files, 3 client game-test files, 483 resource files.

---

## 1. Platform, build and license

### 1.1 Loader, Minecraft, language

| Item | Value | Evidence |
|---|---|---|
| Loader | Fabric only (`fabricloader >= 0.20.1`) | `src/main/resources/fabric.mod.json`, `gradle.properties` |
| Minecraft | `26.3` (`"minecraft": "~26.3"`), the new year-based version line | `gradle.properties` (`minecraft_version=26.3`) |
| Mappings | Mojang official names (unobfuscated game): classes like `net.minecraft.client.gui.GuiGraphicsExtractor`, `ClientPacketListener` | all sources, `skyblocker.classtweaker` header `classTweaker v2 official` |
| Language | Java 25 (`options.release = 25`, `java >= 25`); uses records, sealed switch patterns, `_` unnamed variables, virtual threads, the `java.lang.classfile` API | `build.gradle`, `SkyblockerMod.java` |
| Kotlin | Not used in the mod, but `fabric-language-kotlin` is a hard dependency because the bundled MoulConfig (via Dandelion) is Kotlin | `build.gradle` comment "we are still a Java-exclusive mod" |
| Environment | Client only (`"environment": "client"`) | `fabric.mod.json` |
| Fabric API | `0.166.0+26.3` | `gradle.properties` |

### 1.2 Gradle setup (`build.gradle`, `gradle.properties`, `buildSrc/`)

- Plugins: `net.fabricmc.fabric-loom` 1.19-SNAPSHOT, a custom `de.hysky.skyblocker.annotation-processor` plugin from `buildSrc`, Spotless (import order, tabs, sorted `en_us.json` with blank-line grouping by key stem), Checkstyle (`checkstyle.xml`), `me.modmuss50.mod-publish-plugin` (GitHub, Modrinth, CurseForge release).
- Gradle config cache + parallel builds on.
- `sourceSets.main` excludes `compatibility/emi/**` (EMI integration currently dead code).
- Loom `fabricApi.configureTests` creates a `gametest` source set (`src/gametest`) run as client game tests with a selectable `--graphicsBackend` (the render tests compare screenshots against `src/gametest/resources/templates/*.png`, including an OIT variant).

**Bundled (`include implementation`) libraries**

| Library | Purpose |
|---|---|
| `net.azureaaron:dandelion` | Config library by one of the authors; wraps YACL and shades MoulConfig; gives one config definition two GUI backends |
| `dev.isxander:yet-another-config-lib` (YACL) 3.9.7 | Option/controller model used by the config categories |
| `net.azureaaron:render-chest` | Chest rendering helper lib |
| `net.azureaaron:hm-api` | Hypixel Mod API (plugin-message packets) client library |
| `meteordevelopment:discord-ipc` | Discord Rich Presence |
| `moe.nea:neurepoparser` | Parses the NotEnoughUpdates item repo (items, recipes, constants) |
| `moe.nea:nealisp` | Lisp parser used by the NEU repo stack |
| `net.azureaaron:networth-calculator` | Item/profile networth computation |
| `net.azureaaron:legacy-item-dfu` | Converts legacy (1.8 NBT) item data, e.g. from API inventories |
| `org.eclipse.jgit` | Clones and pulls the NEU repo from GitHub |
| Apache Commons Math 3 / Commons Text | Statistics (e.g. Diana/griffin estimation, fitting) and text utilities |

**Compile-only / optional integrations:** Mod Menu, REI, JEI, EMI (disabled), SkyBlock Item List API (`com.operationpotato`), McDev annotations. Entry points for these are in `fabric.mod.json` (`modmenu`, `rei_client`, `rei_common`, `jei_mod_plugin`, `skyblock-item-list`, `catharsis:imc/hidden_gui_elements`).

**Tests:** JUnit 5 + `fabric-loader-junit`, Guava testlib, Jazzer (fuzzing) in `src/test`; client game tests in `src/gametest` (`RoomDataTest`, `SkyblockerConfigTest`, `SkyblockerGameTest`).

### 1.3 Build-time bytecode processors (`buildSrc/src/main/java/de/hysky/skyblocker/`)

A notable piece: a Gradle plugin (`Processor.java`) runs after `compileJava` and rewrites the compiled classes with the JDK `java.lang.classfile` API (no runtime reflection or classpath scanning):

1. `init/InitProcessor` finds every `public static void` method annotated `@Init(priority = n)` (`annotations/Init.java`), sorts by priority then package, and writes calls to all of them into the empty `SkyblockerMod.init()` body. 219 `@Init` sites exist.
2. `hud/HudProcessor` finds classes annotated `@RegisterWidget` (37 of them) and injects their instantiation into `WidgetManager` (`skyblock/tabhud/screenbuilder/WidgetManager.java`).
3. `object/ObjectProcessor` implements `@GenEquals`, `@GenHashCode`, `@GenToString` (methods are declared `public native String toString();` in source, e.g. `skyblock/chat/ChatRule.java`, and filled in at build time).

Effect: zero-cost auto-registration at startup, no reflection, but the source of `SkyblockerMod.init()` is empty and misleading unless you know about the processor.

### 1.4 Mixins and access widener

- `src/main/resources/skyblocker.mixins.json`: 86 client mixins in package `de.hysky.skyblocker.mixins` (plus `accessors/`, `adaptivetooltips/`, `discordipc/`, `jgit/`), `JAVA_25`, `defaultRequire: 1`, MixinExtras `>= 0.5.0` (`@WrapWithCondition`, `@ModifyExpressionValue`, `@Local(name=...)` used heavily), plus a conditional `MixinPlugin` (`compatibility/MixinPlugin.java`) that switches mixins on or off depending on which other mods are present.
- Key mixins: `ClientPacketListenerMixin` (entity data, tab list, sounds, particles, map data, time), `ItemStackMixin` (caches Skyblock ID, API ID, NEU name, UUID, lore strings, abilities, pet info, rarity on the stack itself through the injected `injected/SkyblockerStack` interface), `HudMixin`, `PlayerTabOverlayMixin`, `AbstractContainerScreenMixin`, `GuiGraphicsExtractorMixin`, `LevelExtractorMixin`, `EntityRendererMixin`, `FogRendererMixin`, `CameraMixin`, `MultiPlayerGameModeMixin`, `ScoreboardMixin` (silences Hypixel log spam), `SkinTextureDownloaderMixin`.
- Injected interfaces (`injected/`): `SkyblockerStack` on `ItemStack`, `SkyblockerEntity` on entities, `RecipeBookHolder`.
- Access widener: `src/main/resources/skyblocker.classtweaker` (75 lines, class-tweaker v2 format): recipe-book internals (for the Skyblock recipe book), `GuiTextRenderState` / `Font$PreparedTextBuilder` (HUD text rendering), command argument examples, `CarpetBlock.SHAPE`.
- Several mixins exist only to suppress log spam caused by Hypixel's non-vanilla packets (`handleSetScore` warnings, unknown custom payloads, team packets, passengers).

### 1.5 License

`LICENSE` is the **GNU LGPL v3** (`fabric.mod.json`: `"license": "LGPL-3.0-or-later"`). What that means for reuse (practical reading, not legal advice):

- Depending on Skyblocker as a separate library or mod, without copying its code, is allowed under any license for your own mod.
- Copying or modifying Skyblocker source files makes those files a modified "Library": they must stay under LGPL-3.0 (or GPL-3.0), keep the copyright and license notices, and the modified source must be made available to anyone you distribute the binary to.
- If you paste substantial Skyblocker code into a single combined mod jar, the safest route is to release that mod (or at least those parts, kept clearly separate) under LGPL-3.0 or GPL-3.0 with source. A closed-source or permissive-only (MIT) mod cannot absorb its code.
- Ideas, algorithms, data formats and API usage patterns are not covered by the copyright; reimplementing them from scratch is fine.
- Bundled third-party data has its own terms. For example `src/main/resources/assets/skyblocker/dungeons/catacombs/attribution.md` credits the dungeon room data, and the NEU repo is downloaded at runtime and not bundled.

---

## 2. Architecture and package layout

### 2.1 Top-level packages (`de.hysky.skyblocker`)

| Package | Role |
|---|---|
| `SkyblockerMod` | Single `ClientModInitializer`; defines `NAMESPACE`, `CONFIG_DIR` (`config/skyblocker/`), shared `GSON`, keybinding category, a `VIRTUAL_THREAD_EXECUTOR`; ticks the schedulers |
| `annotations/` | `@Init`, `@RegisterWidget`, `@GenEquals/@GenHashCode/@GenToString`, `@EnumDisabledValue` (marks an enum constant as "off" for Disable All) |
| `events/` | Custom Fabric-style events (see 2.3) |
| `injected/` | Interface-injection types for mixins |
| `mixins/` | 86 mixins + accessors |
| `config/` | Config POJOs, YACL categories, data fixers, backups, remote patches, legacy HUD editor |
| `compatibility/` | REI, JEI, EMI (off), Mod Menu, Iris, Caxton, ModernUI, Catharsis, SkyBlock Item List, Mac/Windows quirks, mixin plugin |
| `debug/` | Debug commands, snapshot debug, resource-pack downloader |
| `skyblock/` | All game features, one subpackage per area (about 70 subpackages) |
| `utils/` | Location/state (`Utils`), HTTP, API auth, NEU repo, item helpers, scheduler, render engine, chat framework, container framework, waypoints, websocket, data persistence, Discord RPC, commands |

### 2.2 Entry point and startup order (`SkyblockerMod.java`)

```
onInitializeClient():
  Utils.isOnSkyblock()                          // forces Utils class init
  ClientTickEvents.END_CLIENT_TICK -> tick()    // ticks Scheduler + MessageScheduler
  SkyblockerConfigManager.init()                // data-fix + load config (caller-checked via StackWalker)
  ConfigNullFieldsFix.init()                    // reflectively replace null fields with defaults
  ConfigBackupManager.init()
  init()                                        // body generated at build time: all @Init methods
  Scheduler cyclic: Utils::update (20t), DiscordRPC (200t), BackpackPreview::tick (50t), PlayerListManager::tryUpdateList (2t)
```

Feature classes are static-only "managers" with an `@Init public static void init()` that registers their Fabric API or custom event callbacks. Some are singletons (`INSTANCE`) when they must implement an interface (e.g. `CroesusProfit.INSTANCE`, `ChocolateFactorySolver.INSTANCE`). There is no feature object model, lifecycle, or dependency injection; dependencies are static calls.

### 2.3 Event system

Mostly **Fabric API events** (`ClientTickEvents`, `ClientReceiveMessageEvents.ALLOW_GAME`, `ScreenEvents`, `ItemTooltipCallback`, `HudElementRegistry`, `LevelExtractionEvents`/`LevelRenderEvents`, `ClientPlayConnectionEvents`, `AttackEntityCallback`, `UseItemCallback`, `ClientCommandRegistrationCallback`). Custom events use the same `EventFactory.createArrayBacked` pattern:

| Event class | Events |
|---|---|
| `events/SkyblockEvents` | `JOIN`, `LEAVE`, `LOCATION_CHANGE(Location)`, `AREA_CHANGE(Area)`, `PROFILE_CHANGE(prevId, id)`, `PURSE_CHANGE(diff, cause)`, `MAYOR_CHANGE` |
| `events/DungeonEvents` | `DUNGEON_LOADED`, `DUNGEON_STARTED_EARLY`, `DUNGEON_STARTED`, `DUNGEON_ENDED`, `PUZZLE_MATCHED(Room)`, `ROOM_MATCHED(Room)`, `SECRET_FOUND(Room, SecretWaypoint)`, `SECRET_COUNT_UPDATED(Room, fromWS)` |
| `events/WorldEvents` | `BLOCK_STATE_UPDATE(pos, old, new)` |
| `events/ParticleEvents`, `events/PlaySoundEvents` | Server particle / sound packets; `ALLOW_SOUND` can cancel |
| `events/ItemPriceUpdateEvent` | Fired after price tables refresh |
| `events/ServerTickCallback` | Server-tick counter (from time packets, `utils/ServerTickCounter`) |
| `utils/chat/ChatMessageListener.EVENT` | Ordered chain returning a `ChatFilterResult` (PASS, FILTER, ACTION_BAR, TOAST) |
| `utils/render/LevelRenderExtractionCallback.EVENT` | World render submission (see section 6) |

Hypixel Mod API packets arrive through `HypixelPacketEvents` from hm-api.

**Inconsistency:** not everything uses events. `mixins/ClientPacketListenerMixin.handleSetEntityData` calls about 11 features directly (SlayerManager, BeaconHighlighter, FirePillarAnnouncer, CorpseFinder, HealthBars, SeaCreatureTracker, FishingHelper, TreeBreakProgressHud, LassoHud, CompactDamage, FishingHookDisplayHelper). 51 files register `ClientReceiveMessageEvents.ALLOW_GAME` themselves instead of going through `ChatMessageListener`.

### 2.4 Pluggable registries ("adder" pattern)

Several subsystems use a manager plus a hard-coded array of small strategy objects, each matched against the open screen:

| Manager | Interface | Registration |
|---|---|---|
| `utils/container/ContainerSolverManager` | `ContainerSolver` / `SimpleContainerSolver` (+ `RegexContainerMatcher` for title regex) | Hard-coded list of about 31 solvers (terminals, Croesus, experiments, Chocolate Factory, fossil, bits, raffle, accessories, anvil, equipment) |
| `skyblock/item/tooltip/TooltipManager` | `TooltipAdder` with an int priority | Hard-coded array of about 28 adders, filtered per screen on `ScreenEvents.AFTER_INIT` |
| `skyblock/item/slottext/SlotTextManager` | `SlotTextAdder` | About 28 adders in `item/slottext/adders/` |
| `skyblock/item/background/ItemBackgroundManager` | background adders | `ItemRarityBackground`, `JacobMedalBackground`, `LegacyAttributeBackground` |
| `skyblock/entity/MobGlow` | `MobGlowAdder` (per island) | 13 adders in `entity/glow/adder/`; per-tick `Object2IntMap<Entity>` cache cleared on `END_LEVEL_TICK` |
| `utils/chat/ChatMessageListener` | `ChatMessageListener` / `ChatPatternListener` | Array in `ChatMessageListener.init()` (features + 20 filters) |

Good: per-screen pre-filtering means tooltip and slot-text work runs only for adders relevant to the current container. Less good: lists are hand-maintained, while `@Init` and widgets are auto-discovered.

### 2.5 Enabling and disabling features

- Each feature reads its own flag at call time from `SkyblockerConfigManager.get().<category>.<field>` (314 files call `SkyblockerConfigManager.get()`). There is no central feature registry or toggle API.
- `ContainerMatcher.isEnabled()` / `skyblockOnly()` gate solvers and adders.
- Location gating through `Utils.isInDungeons()`, `isInGarden()` and similar helpers, and `HudWidget.Information.available` (`Predicate<Location>`).
- `/skyblocker disableAll` (`DisableAll.java`, `DisableAllPopup.java`) walks the config object reflectively and sets every boolean to false and every enum to its `@EnumDisabledValue` constant.
- **Remote config patches** (`config/ConfigPatchLoader.java`): every 30 minutes, fetches `https://api.azureaaron.net/skyblocker/configpatches` and applies patches on top of the user config in memory (`ConfigManager.instance()` patched vs `unpatchedInstance()`). This works as a remote kill switch for features Hypixel bans or that break, without overwriting the user's saved settings. Manual refresh: `/skyblocker updateConfigPatches`.

### 2.6 Other cross-cutting utilities

- `utils/scheduler/Scheduler`: tick-based `schedule(task, delay)` / `scheduleCyclic(task, period)`, optional off-thread run, `queueOpenScreen` helpers for commands. `MessageScheduler` rate-limits outgoing chat commands (`sendMessageAfterCooldown`).
- `utils/data/JsonData<T>` and `ProfiledData<T>`: codec-backed JSON files, async load and save, keyed `UUID -> profileId -> T` for per-account, per-profile persistence (17 users, e.g. secrets tracker, Kuudra data, powder tracker).
- `utils/Http`: one shared `java.net.http.HttpClient` (HTTP/2, gzip, virtual-thread executor) that is recreated every 20 minutes to work around JDK-8361091; reports Cloudflare cache status and age.
- `utils/Resettable`, `utils/Tickable`, `utils/render/Renderable`: small lifecycle interfaces.
- Commands: everything hangs under `/skyblocker ...` (each class registers its own `literal("skyblocker")` branch and Brigadier merges them), plus `/pv`, `/rp`/`/reparty`, `/setmaxspeed`, and others.

---

## 3. Config system

| Aspect | Implementation |
|---|---|
| Library | **Dandelion** (`net.azureaaron.dandelion`) on top of **YACL 3** types (`ConfigCategory`, `Option`, controllers). Dandelion renders the same definition with either a **MoulConfig** GUI (default: `MiscConfig.configBackend = ConfigType.MOUL_CONFIG`) or a YACL GUI; user-switchable |
| File | `config/skyblocker.json` (main, `SkyblockerConfigManager.CONFIG_FILE`), pretty-printed Gson. Feature data lives under `config/skyblocker/` (e.g. `hud_widgets.json`, `item-repo/`, `config_backups/`, profiled data files) |
| Declaration | Plain mutable POJOs: `config/SkyblockerConfig` with 16 category fields (`general`, `uiAndVisuals`, `helpers`, `dungeons`, `foraging`, `crimsonIsle`, `mining`, `farming`, `hunting`, `otherLocations`, `slayers`, `chat`, `quickNav`, `eventNotifications`, `misc`, `debug`), each a class in `config/configs/*Config.java` with public fields, nested static classes and enums |
| GUI definitions | One hand-written builder per category in `config/categories/*Category.java` (e.g. `UIAndVisualsCategory` 1,153 lines, `DungeonsCategory` 1,091 lines). Each option repeats name key, description keys (`.@Tooltip[n]`), `binding(default, getter, setter)` and controller. Options carry tags such as `CommonTags.ADDED_IN_6_0_0` for "new" badges and search |
| Saving | `SkyblockerConfigManager.update(Consumer)` mutates the unpatched instance, backs up, saves; `updateOnly` skips the save |
| Migration | Mojang **DataFixerUpper**: `config/datafixer/ConfigDataFixer` with schemas 1 to 13 and fixes `ConfigFix1` to `ConfigFix12MoveWidgetOptions` (quick nav, chat rules object, farming, item list, event notifications, new HUD...). `CONFIG_VERSION = 13`. The old file is kept as `skyblocker.json.old`. A separate HUD data fixer is covered by `src/test/.../config/datafixer/HudDataFixerTest.java` |
| Null safety | `ConfigNullFieldsFix` reflectively fills nulls with defaults ("the mine field that is YACL's null handling") |
| Backups | `config/backup/ConfigBackupManager`: up to 20 rotating backups in `config/skyblocker/config_backups/`, made on every save and on client stop; `ConfigBackupScreen` to restore |
| Entry points | `/skyblocker config [search]`, `/skyblocker options`, Mod Menu, and a wrench button injected into Hypixel's "SkyBlock Menu" container (`SkyblockerConfigManager.init`) |
| Non-config data | Chat rules (`skyblock/chat/ChatRulesHandler`, codec JSON), waypoints, shortcuts, quick nav and custom item data have their own files and editor screens |

**HUD position editing** (two generations):
1. New system: `skyblock/tabhud/config/WidgetsConfigurationScreen` edits every HUD widget, per `Location` and per layer (HUD, main tab, secondary tab). Positions are `screenbuilder/pipeline/PositionRule` records: optional parent widget, parent anchor point, own anchor point, relative x/y, so widgets can be chained to each other. Positioners such as `TopAlignedWidgetPositioner` and `CenteredWidgetPositioner` auto-lay out tab layers. `CopyTracker` copies layouts between islands. Saved in `config/skyblocker/hud_widgets.json` with a defaults version. Per-widget options are exposed through `HudWidget.getOptionWidgets(OptionWidgetCollector)`.
2. Legacy: `config/HudConfigScreen` (drag and reset), now only used for the title container (`utils/render/title/TitleContainerConfigScreen`). Status bars have their own editor (`skyblock/fancybars/StatusBarsConfigScreen`, anchored bars).

---

## 4. Feature list by category

Paths are under `skyblock/`. This is condensed from the code and cross-checked against `FEATURES.md`.

### 4.1 Dungeons (`dungeon/`, `dungeon/secrets/`, `dungeon/puzzle/`, `dungeon/terminal/`, `dungeon/device/`, `dungeon/partyfinder/`, `dungeon/preview/`)
- **Room detection and secret waypoints**: `secrets/DungeonManager` (1,144 lines) reads the dungeon map item (hotbar slot 9, `MapItemSavedData`) to find room segments and doors, then `secrets/Room` matches rooms by sampling blocks against compressed block "skeletons" shipped in `src/main/resources/assets/skyblocker/dungeons/catacombs/{1x1,1x2,1x3,1x4,2x2,l-shape,puzzle,miniboss}/*.skeleton`. Once matched it shows secret waypoints (chest, item, bat, lever, AOTV, pearl, stonk/Dungeonbreaker spots), supports custom waypoints and debug room recording (`DebugRoom`).
- **Secret sync / room sync** with party members via the Skyblocker WebSocket (`secrets/DungeonWebSocket`, `secrets/SecretSync`).
- **Player secrets tracker** (`secrets/SecretsTracker`, queries the Hypixel API through the proxy for secret counts).
- **Fancy dungeon map** (`DungeonMap`, `DungeonMapLabels`, `DungeonMapTexture`, `DungeonMapConfigScreen`): player heads, room names or secret counts, checkmarks, outline and blur.
- **Score calculation and HUD** (`DungeonScore`, `DungeonScoreHUD`), 270/300 title and sound, Mimic/Prince/Bat messages.
- **Splits widget** (`DungeonSplitsWidget`), **terminal HUD** (`TerminalHud`), **Goldor/F7 terminal and device waypoints** (`GoldorWaypointsManager`, `resources/.../dungeons/goldorwaypoints.json`).
- **Puzzles**: Three Weirdos, Blaze, Creeper Beams, Trivia/Quiz, Tic-tac-toe (`utils/tictactoe`), Waterboard one-flow (`puzzle/waterboard/WaterboardOneFlow`, `watertimes.json`), Silverfish (`IcePath`), Ice Fill, Boulder (`puzzle/boulder`), Teleport Maze.
- **F7/M7 devices**: Simon Says, Lights On, Arrow Align, Target Practice. **Terminals**: Order, Color, Starts With, Same Color, Lights On; blocks wrong clicks and hides wrong items (`terminal/*`, through `ContainerSolverManager`).
- **Croesus helper and chest profit** (`CroesusHelper`, `CroesusProfit`), **salvage helper**, **sellable item highlighter**.
- **Leap overlay** with keybinds and leap message (`LeapOverlay`), **blood camp helper**, **Fire Freeze Staff timer** (F3), **Guardian health** (F3), **Livid colour** (F5), **starred mob glow and class-coloured teammate glow** (`entity/glow/adder/DungeonGlowAdder`), **Wither/Blood door and key highlight**, **rare room alerts** (`RareRoomAlert`), **Reparty** (`Reparty`, `/rp`), **room preview** outside dungeons (`dungeon/preview/*`), **fancy Party Finder GUI** (`partyfinder/PartyFinderScreen`), **dungeon-item texture recolouring** resource pack (`src/main/resources/resourcepacks/recolored_dungeon_items`), **rare drop special effects** (`special/*`).

### 4.2 Kuudra and Crimson Isle (`crimson/`, `crimson/kuudra/`, `crimson/dojo/`)
- Kuudra waypoints: supplies, supply piles, fuel cells, safe spots, pearl spots (`KuudraWaypoints`); phase tracking (`KuudraPhase`); arrow poison none/low warnings; danger warning; Kuudra glow; Vesuvius/Croesus profit; per-profile Kuudra data.
- Dojo helper for all 7 tests (Force, Stamina, Mastery, Discipline, Swiftness, Control, Tenacity), `dojo/*TestHelper`.
- Faction tracking (`CrimsonFaction`), fog radius tweak (`FogRendererMixin`).

### 4.3 Slayers (`slayers/`)
- `SlayerManager` (580 lines): detects quest and boss from the scoreboard, chat and armor-stand names; tiers and types (`SlayerTier`, `SlayerType`); XP to level.
- Slayer HUD widget, custom boss bar (`SlayerBossBar`), boss and miniboss spawn alerts, kill timer with personal bests (`features/SlayerTimer`), highlight bosses and minibosses (glow or hitbox), unclaimed reward highlight, "call Maddox" prompt on fail or kill, miniboss spawn chat filter.
- Voidgloom: beacon highlighting, Yang glyph notice, Nukekubi heads, laser timer. Inferno Demonlord: attunement colours, fire pillar countdown, Hellion shield filter. Riftstalker: mania, stake, twinclaws indicators. Mute sounds for Blaze, Wolf (plus Sven pup nametags), Spider, Enderman.

### 4.4 Mining: Dwarven Mines, Crystal Hollows, Glacite (`dwarven/`, `dwarven/fossil/`, `dwarven/profittrackers/`)
- Commission HUD (tab widget `CommsWidget`), commission highlights and labels/waypoints (`CommissionHighlight`, `CommissionLabels`), powder HUD and powder mining tracker (`PowderMiningWidget`, `profittrackers/`), corpse finder and corpse profit tracker (`CorpseFinder`, `profittrackers/corpse`), Glacite cold overlay.
- Crystal Hollows: map HUD (`CrystalsHudWidget`), locations manager with chat-parsed and shared waypoints (`CrystalsLocationsManager`, shared over WebSocket), metal detector solver, wishing compass triangulation, nucleus waypoints, treasure chest highlighter.
- Fossil Muncher (`mine-muncher`, our `mining.fossil_muncher`). Skyblocker's `fossil/FossilMuncher.java` replaces the NPC line with the answer to one of eight clues. Unknown clues keep their wording.
- Solvers: Fetchur, Puzzler, Fossil Muncher, fossil excavator solver (`fossil/FossilSolver`), unbreakable carpet highlighter, Pickobulus helper and HUD, **block break prediction** (`BlockBreakPrediction`), "redial on bad signal" (abiphone), `CallMismyla`.

### 4.5 Garden and farming (`garden/`, `garden/visitor/`, `barn/`)
- Farming HUD: counter, crops/min, coins/h, blocks/s, farming level and XP/h, yaw and pitch (`FarmingHud`, `FarmingHudWidget`).
- Visitor helper (click to buy from bazaar, copy amounts), garden plots widget and plot locations, speed presets for Rancher's boots (`speedpreset/`, `/setmaxspeed`), mouse lock (`LowerSensitivity`), pest highlighting for the current Jacob crop or Stereo Harmony vinyl (`CurrentJacobCrop`, `StereoHarmonyHelper`), greenhouse paste preview (`GreenhousePaste`, `SkyShardsLayout`), vacuum cache, Jacob contest and composter tab widgets.
- Barn: Treasure Hunter, Hungry Hiker, glowing mushrooms, pelt animal highlighting, call Trevor prompt.

### 4.6 Foraging and Hunting (`foraging/`, `foraging/galatea/`, `foraging/torrhus/`, `hunting/`)
- Sweep overlay and sweep details HUD, tree break progress HUD, tree felled notification, beacon tuner solver (`TunerSolver`), terracotta puzzle, Lushlilac, Sea Lumies, Invisibug highlighters.
- Torrhus Canyon: desert temple puzzle, Ruby Veilshroom and Honeyhive highlighters, critter capsule helper.
- Hunting: attributes and attribute levels (`Attribute*`), floor drops, hunting box helper and shard prices, lasso HUD, phantom silencer, Safari mob highlighting (`SafariUtils`, `SafariGlowAdder`).

### 4.7 Fishing (`fishing/`)
- Fishing helper (bite notification, sounds), rod timer, hide other players' rods, hook timer display, sea creature tracker by category, fishing HUD widget.

### 4.8 The Rift (`rift/`)
- Mirrorverse waypoints, Enigma souls, effigy waypoints, healing melon indicator, McGrubber updater, motes price tooltip.

### 4.9 The End, events, mayors, misc islands
- End: zealot and special-zealot counters, Endstone Protector stage and location (`end/EndHudWidget`), ender nodes helper, mute endermen.
- Events: calendar event notifications and toasts (`events/EventNotifications`, data from `hysky.de/api/calendar`), Jacob contest toasts, Great Spook math teacher helper, Chocolate Factory solver, egg finder and time tower reminder (`chocolatefactory/`), Carnival games (`carnival/`), Mythological Ritual (Diana burrow estimation, `waypoint/MythologicalRitual`), Jerry timer (`mayors/JerryTimer`), raffle task and reward highlights.
- Spider's Den relics (`waypoint/Relics`), fairy souls (`waypoint/FairySouls`).

### 4.10 Chat (`chat/`, `chat/filters/`, root autocompletes)
- **Chat rules** (`ChatRule`, `ChatRulesHandler`, editor screens): match text, partial or regex, case and formatting options, location filter; outputs: hide, replacement chat message, action bar, on-screen announcement, toast, custom sound.
- 20 filters (abilities, ads, AOTE, autopet, beekeeper, combo, critter capture, death, Dungeonbreaker, heal, implosion, lottery, mimic, molten wave, rare crop, `/show`, Sky Mall, Spirit Sceptre, teleport pad), each with PASS, FILTER, ACTION_BAR or TOAST output.
- Autocomplete for `/warp`, sack items, `/viewstash`, `/joininstance`, RNG meter, `/call`, `/chapters`, `/ahs`, `/bz` (`*Autocomplete.java` in `skyblock/`, data from `hysky.de/api/{locations,joininstances,rngmeters,chapters}`).
- Sack message prices, Skyblock XP messages, confirmation prompt helper, position share (`ChatPositionShare`), tips (`Tips`).

### 4.11 Inventory, items and tooltips (`item/`, `item/tooltip/`, `item/slottext/`, `item/custom/`, `auction/`, `bazaar/`, `museum/`, `accessories/`, `storageoverlay/`, `searchoverlay/`, `itemlist/`, `quicknav/`, `radialMenu/`)
- Tooltip adders: NPC price, George price, Bazaar buy/sell, lowest BIN, 1-day/3-day average BIN, essence shop price, craft cost, estimated item value (networth lib), dungeon quality, motes, obtained date, museum donation state, exotic colour/true hex, accessory status, date calculator, hunting box price, stacking enchant and evolving item progress, Croesus profit, supercraft reminder, bazaar reorder.
- Slot text overlays (about 28): pet, minion, collection, skill, catacombs, Skyblock level, enchantment level and abbreviations, potion level, HOTM/HOTF perk levels, bestiary, crop milestones, garden upgrades, chip level, essence, power stones, stats tuning, new year cake year, Rancher speed, prehistoric egg, wardrobe and more.
- Item backgrounds (rarity circle or square, Jacob medal, legacy attribute).
- Custom item looks: rename (`CustomItemNames`), armor dye colours and **animated dyes**, armor trims, helmet head textures (static and animated), custom item models, glint (`item/custom/*`, `CustomizeScreen`).
- Item protection, consumable protection, hotbar slot lock, item cooldowns, drill fuel and Pickonimbus in the durability bar, backpack/ender chest preview (shift-hover), compactor/deletor preview, equipment in inventory (`SkyblockInventoryScreen`), fancy crafting table, value breakdown popup, builder's wand preview, chest value, anvil helper, true quiver count, CTRL+F inventory search (`InventorySearch`).
- Custom replacement GUIs: auction browser and auction view (`auction/AuctionBrowserScreen` through `AbstractCustomHypixelGUI`), storage overlay (`storageoverlay/StorageOverlayScreen`), search overlay for AH, BZ and museum (`searchoverlay/`), party finder.
- Bazaar: quick quantities, order tracker, max helper, reorder helper; copy underbid price.
- Museum item cache and donation helper (`museum/*`, Hypixel API museum endpoint).
- Accessories helper and widget (magical power; data from `hysky.de/api/accessories` and `api.azureaaron.net/skyblock/magicalpowers`).
- Skyblock **recipe book** in the vanilla recipe book UI (crafting, forge, NPC shop, Kat upgrades) plus REI and JEI plugins (`itemlist/`, `compatibility/rei`, `compatibility/jei`).
- Quick navigation buttons (`quicknav/`), radial menus for SkyBlock menus (`radialMenu/menus/*`), wardrobe and loadout keybinds, shortcuts (command aliases and key-combo shortcuts, `shortcut/`), sign calculator and `/calc`.
- Wiki lookup (F1 independent wiki, F4 official wiki) for hovered items (`item/wikilookup`).

### 4.12 HUD, tab and visuals (`tabhud/`, `fancybars/`, `teleport/`, root)
- **Fancy tab HUD** (see 5.4 and 6.1): about 25 tab widgets parsed from Hypixel's tab list plus about 13 standalone HUD widgets, per-island layouts, a secondary tab layer on a key.
- **Fancy status bars** (health and absorption, mana, defense, XP, speed, oxygen, vitality), anchored or free placement, vanilla-style mana bar (`fancybars/*`, `StatusBarTracker` parses the action bar).
- Smooth AOTE / teleport prediction (`teleport/PredictiveSmoothAOTE`, `ResponsiveSmoothAOTE`, `TeleportOverlay`), compact damage numbers (`CompactDamage`), entity health bars (`HealthBars`), gyrokinetic wand overlay, hide status-effect overlay, fire overlay height, night vision strength, item pickup widget, swing animation tweaks, title container (`utils/render/title`), mob bounding boxes.

### 4.13 Misc and platform
- Discord Rich Presence (`utils/discord/DiscordRPCManager`), profile viewer (`profileviewer/`, `/pv`; a rewrite `profileviewer2/` is behind the debug flag), update notifications (Modrinth API), waypoints system with import and export for Skytils and Coleweight formats (`waypoint/Waypoints`, `WaypointsShareScreen`), individual waypoints and ordered waypoints, `/skyblocker sharePosition`, Iris shader support, skin transparency fix, fake players hidden in social interactions, "remove screens when switching island", Badlion packet warning suppression, cat pictures (`CatPicture`, `misc.cat`).

---

## 5. How it reads Hypixel / Skyblock data

### 5.1 Location and server state (`utils/Utils.java`, 701 lines)
- **Primary:** Hypixel **Mod API** via hm-api (`HypixelNetworking.registerToEvents` with `LocationUpdateS2CPacket`, `HypixelPacketEvents.HELLO / LOCATION_UPDATE / PLAYER_INFO`). `LocationUpdate` sets `server`, `gameType`, `locationRaw` (mode), `map`, `Location.from(mode)` and fires `JOIN`, `LEAVE`, `LOCATION_CHANGE`. `HELLO` gives the environment (production or alpha); `PLAYER_INFO` gives the rank.
- **Fallback:** deprecated `/locraw` JSON parsing (`parseLocRaw`) if it appears in chat.
- **Hypixel detection:** server address contains `hypixel.net` / `hypixel.io` or brand `Hypixel BungeeCord`. In a dev environment it pretends to be on Skyblock.
- `utils/Location` (25 islands keyed by mode string: `dynamic`, `hub`, `mining_3`, `crystal_hollows`, `dungeon`, `kuudra`, `mineshaft`, `foraging_2` Galatea, `foraging_3` Torrhus, `safari`, `lotus_atoll`...). `utils/Area` (21 sub-areas parsed from the scoreboard line that carries the area icon), fires `AREA_CHANGE`. The biome at the player's feet is also tracked.
- **Profile:** profile name from the tab list (`Profile: ` line) and chat; profile ID from the `Profile ID: ` chat message, with `/profileid` sent automatically 8 seconds after a server switch if not seen (and the reply hidden). Fires `PROFILE_CHANGE`. The profile ID gets an `-alpha` suffix on the alpha network.

### 5.2 Scoreboard
`Utils.updateScoreboard` runs every 20 ticks: reads the sidebar `Objective`, resolves each score holder's team prefix and suffix into `TEXT_SCOREBOARD` (Components) and `STRING_SCOREBOARD` (strings). Used for purse/piggy (fires `PURSE_CHANGE` with a `PurseChangeCause`), bits, area, slayer quest progress (`SlayerManager`), dungeon state, and others (8 files read it directly).

### 5.3 Chat
Fabric `ClientReceiveMessageEvents.ALLOW_GAME`. Two styles coexist: the structured `ChatMessageListener` / `ChatPatternListener` chain (regex patterns, results, unit-tested in `src/test/.../chat/filters/*Test.java`) and about 51 classes that register their own `ALLOW_GAME` handler with regexes (264 `Pattern.compile` calls across the codebase). Action-bar text is parsed for status bars (`StatusBarTracker`). `Utils.sendMessageToBypassEvents` re-injects messages without retriggering listeners.

### 5.4 Tab list (`skyblock/tabhud/util/PlayerListManager.java`)
- Triggered by `ClientPacketListenerMixin` on `handlePlayerInfoUpdate` (sets `shouldUpdateNextTick`), polled every 2 ticks; footer captured on `handleTabListCustomisation`.
- Sorts entries with the vanilla tab comparator (accessor), strips display names, and splits Hypixel's 4-column tab into named "widgets": skips the `Players (n)` / `Island` / `Coop (n)` columns, then each `Name: info` line that is not indented starts a new widget and the indented lines are its contents. A special case handles "Mining Event ... Ends in" and dungeons, which use a fixed widget set (`Dungeon Buffs`, `Dungeon Deaths`, `Dungeon Player 1-5`, ...).
- Output: `WIDGET_MAP` (name to `Widget(sideText, lines, entries)`), listeners per widget name (`registerTabWidgetListener`), and **auto-creation of a `DefaultTabHudWidget` for any Hypixel widget name not handled by a dedicated class**. New Hypixel tab widgets therefore show up automatically.
- `isPlayerListLoaded()` once 80 entries are present (or after 40 ticks).

### 5.5 Inventories, items and lore
- Container screens are identified by **title string or regex** (`RegexContainerMatcher`) on `ScreenEvents.BEFORE_INIT` / `AFTER_INIT`; solvers get slot callbacks and return `ColorHighlight` lists; `screenId` handles Hypixel re-opening the same GUI after each click (terminals).
- Items: `utils/ItemUtils` reads `minecraft:custom_data` (the old `ExtraAttributes`: `id`, `uuid`, `timestamp`, pet info JSON, ...), converts between Skyblock API ID and NEU ID (`getSkyblockApiId`, `getNeuId`), lore helpers (`getLoreLineIf`, `getLoreLineIfMatch`), head textures, sack and stash counts, prices and craft cost. Values are **memoised on the ItemStack** through `ItemStackMixin` fields (`skyblockId`, `skyblockApiId`, `neuName`, `uuid`, `loreString`, `abilities`, `petInfo`, `skyblockRarity`, durability).
- Legacy (1.8 NBT) items from the API go through `utils/datafixer/LegacyItemStackFixer` and `ItemStackComponentizationFixer` plus the legacy-item-dfu lib.
- Entities: armor-stand nametags (`MobGlow.getArmorStandName`, `getArmorStands(box)`), equipment packets, entity data packets.

### 5.6 External data sources and backend

| Source | Endpoint(s) | Used for |
|---|---|---|
| **Skyblocker backend (hysky.de)** | `/api/npcprice`, `/api/bazaar`, `/api/auctions/lowestbins`, `/api/auctions/lowestbins/average?days=1|3`, `/api/motesprice`, `/api/georgeprices`, `/api/museum`, `/api/color`, `/api/accessories`, `/api/skyblock/election`, `/api/mayorperkoverrides`, `/api/calendar`, `/api/locations`, `/api/joininstances`, `/api/rngmeters`, `/api/chapters` | Prices (refreshed every minute while on Skyblock, and only the tables needed by enabled features; see `item/tooltip/info/TooltipInfoType`, `ItemTooltip.init`), mayor, calendar, autocomplete data |
| **Hypixel API proxy** | `https://hysky.de/api/hypixel/v2/<endpoint>` with header `Hysky-Authorization: Bearer <token>` (`utils/Http.sendHypixelRequest`) | `player` (secrets), `skyblock/profiles` (profile viewer, `utils/ProfileUtils`), `skyblock/museum`. **No user API key needed** |
| **Proxy auth** | `POST https://hysky.de/api/aaron/authenticate` (`utils/ApiAuthentication`) | Proves the player owns a Minecraft account by sending the Mojang-signed chat public key, its signature and expiry, plus random data signed with the player's private key. Returns a short-lived token, refreshed 5 minutes before expiry |
| Hypixel public API (direct) | `api.hypixel.net/v2/resources/{skyblock/items,skyblock/collections,games,packs}` | Item metadata, collections, game names, resource pack |
| **NEU repo** | `git clone https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO.git` into `config/skyblocker/item-repo` via JGit (`utils/NEURepoManager`); `/skyblocker updateRepository` | Items, recipes, constants, fairy souls and more, parsed by `neurepoparser` |
| Skyblocker-Assets | GitHub branch `images` zip (`config/ImageRepoLoader`) | Image assets |
| azureaaron.net | `/skyblocker/configpatches`, `/skyblock/magicalpowers` | Remote config patches, magical power data |
| Elite Skyblock | `api.eliteskyblock.com/leaderboards` | Farming leaderboards |
| Mojang | `api.minecraftservices.com/minecraft/profile/lookup/name/` | Name to UUID |
| Modrinth | version API | Update notifications |
| SkyShards | `greenhouse.skyshards.com` | Greenhouse layout link |
| **Skyblocker WebSocket** | `wss://ws.hysky.de` (`utils/ws/SkyblockerWebSocket`, `WsStateManager`) | Subscribe/unsubscribe per server or island; services `CRYSTAL_WAYPOINTS`, `DUNGEON_SECRETS`, `EGG_WAYPOINTS`; message types for room match, secret count, hidden waypoints, Mimic/Prince/bat killed, crystal and egg waypoints. Only on the production environment |

Bundled data in `src/main/resources/assets/skyblocker/`: dungeon room skeletons, `goldorwaypoints.json`, `watertimes.json`, `floorskulls.json`, `crimson/`, `rift/`, `spidersden/`, `constants/`, textures, the `box_blur.fsh` / `filled_box.vsh` / `outlined_box.vsh` shaders, and lang files (translated through `translate.hysky.de`).

---

## 6. Rendering

### 6.1 HUD widgets (`skyblock/tabhud/`)
- `widget/HudWidget` (abstract, implements vanilla `LayoutElement`): `Information(id, displayName, Predicate<Location> available)`, `extractWidgetRenderState` (render in game) and `extractWidgetRenderStateForConfig` (preview), `load/save(JsonValueInput/Output)`, `getOptionWidgets` for per-widget settings.
- `ElementBasedWidget` lays out `widget/element/*` building blocks (`IcoTextElement`, `IcoFatTextElement`, `ProgressElement`, `PlayerElement`, `TableElement`, `SeparatorElement`, `TextureTextElement`); `TabHudWidget` binds to a named Hypixel tab section; `TableWidget` gives grids.
- `WidgetManager` registers two Fabric `HudElementRegistry` layers: `fancy_tab_hud` (always-on HUD widgets, before the demo timer) and `fancy_tab` (shown while the player-list key is held, before the vanilla player list). Choice of layer: HUD, MAIN_TAB, or SECONDARY_TAB (a toggle key). A per-`Location` `ScreenConfig` is applied when the island changes; a global `tabHudScale`.
- `ScreenBuilder` / `LayerBuilder` / `TabLayerBuilder` / `WidgetPositioner` apply `PositionRule`s or auto-layout.

### 6.2 World rendering (`utils/render/`)
Built for MC 26.x's **extract, then submit** render architecture:
1. `RenderHelper.init` hooks Fabric `LevelExtractionEvents.END_EXTRACTION`: creates a fresh `PrimitiveCollectorImpl(levelState, cullFrustum)` and fires `LevelRenderExtractionCallback.EVENT` (50 registrations). Features implement `Renderable.extractRendering(PrimitiveCollector)` and call `submitFilledBox`, `submitOutlinedBox`, `submitFilledBoxWithBeaconBeam`, `submitLinesFromPoints`, `submitLineFromCursor` (tracer), `submitQuad`, `submitTexturedQuad`, `submitText`, `submitBlockHologram`, `submitCylinder`, `submitSphere`, `submitFilledCircle`, `submitOutlinedCircle`, or `submitVanilla(state, renderer)`.
2. The collector **frustum-culls on submit** (`FrustumUtils`), stores plain render-state records (`utils/render/state/*`) in separate lists for depth-tested and through-walls variants, then freezes.
3. `LevelRenderEvents.COLLECT_SUBMITS` dispatches the lists to custom **feature renderers** registered with `FeatureRendererRegistry` (`utils/render/primitive/*FeatureRenderer`).
4. **Batching / instancing:** filled and outlined boxes are drawn **instanced**: box data is packed into a uniform texel buffer (`AbstractUniformTexelBuffer`, `BoxDataUniform`, `OutlinedBoxDataUniform`) and drawn with one instanced call through custom vertex shaders (`shaders/core/filled_box.vsh`, `outlined_box.vsh`, `InstancingParameters`).
5. **Pipelines** (`SkyblockerRenderPipelines`) are built from vanilla snippets with variants for through-walls (no depth-stencil state), plus **OIT (order-independent transparency) pipeline sets**. It detects the Vulkan backend (`isVulkan`) for backend quirks. The game tests render-compare both OIT and non-OIT output.
- Waypoints: `utils/waypoint/*` (`Waypoint`, `NamedWaypoint`, `WaypointGroup`, ordered waypoints) render through the collector with configurable type (box, outline, beacon, highlight).
- Glow: entity outline colour via `MobGlow` + `EntityRendererMixin` / `EntityRenderDispatcherMixin`; the colour is computed once per entity per tick and cached.

### 6.3 GUI overlays
- Screen decorations through Fabric `ScreenEvents` (buttons, `Screens.getWidgets(screen).add`) and `AbstractContainerScreenMixin` for slot highlights (`ColorHighlight`), slot text and backgrounds.
- Full custom screens: `utils/render/gui/AbstractCustomHypixelGUI` (auction), storage overlay, party finder, crafting table, recipe book, profile viewer, config screens. Reusable widgets in `utils/render/gui/` (dropdowns, colour pickers, searchable grids, popups, toasts, item selection, sound selection), picture-in-picture renderers in `utils/render/gui/pip`.
- Tooltip components: `utils/render/text/GridTooltipComponent` and others, plus the compactor and backpack preview components.
- Titles: `utils/render/title/TitleContainer` (movable stack of on-screen titles).

---

## 7. Patterns worth adopting, and weaknesses

### 7.1 Worth adopting
1. **Build-time auto-registration** (`buildSrc` processors): `@Init(priority)` and `@RegisterWidget` give you "drop a class in, it registers" with no runtime classpath scan or reflection and deterministic ordering. Generated `equals/hashCode/toString` is a nice extra.
2. **Mod API first, scraping second**: location from Hypixel Mod API packets, with `/locraw` as a fallback; clean `SkyblockEvents` (`JOIN/LEAVE/LOCATION_CHANGE/AREA_CHANGE/PROFILE_CHANGE/PURSE_CHANGE`) as the single source of game-state changes.
3. **Generic tab-list widget parser** that auto-creates default widgets for unknown Hypixel tab sections, so the tab HUD keeps working when Hypixel adds sections. Combined with per-island layouts and anchor-based `PositionRule`s (parent widget + anchor points).
4. **Extract and submit world renderer with instanced boxes, frustum culling at submit time, through-walls and OIT pipeline variants**, plus screenshot-comparison game tests for rendering.
5. **Per-screen pre-filtered adder lists** (tooltips, slot text, solvers, glow): matching is done once per screen open, not per frame; priority-ordered.
6. **Per-ItemStack memoisation** of parsed Skyblock data (ID, API ID, NEU ID, lore strings, rarity) through an injected interface.
7. **Remote config patches** as a kill switch without touching user settings; DFU-based config migrations with tests; rotating config backups; `/disableAll` with an `@EnumDisabledValue` convention.
8. **Own backend for prices plus an authenticated Hypixel API proxy** (Mojang key-pair proof, no user API keys), only fetching price tables that enabled features need.
9. `ProfiledData<T>`: codec-backed per-account, per-profile persistence; WebSocket pub/sub keyed by server or island for crowd-shared waypoints and dungeon sync.
10. Dungeon room identification from the map item plus block skeletons (data-driven, with offline tooling in `src/test/.../dungeon/secrets/DungeonRoomsDFU.java`, `StructureToSkeleton.java`).

### 7.2 Weaknesses and tech debt
1. **Config boilerplate is huge**: every option is written twice (POJO field + hand-built YACL option with binding and translation keys). `UIAndVisualsCategory` and `DungeonsCategory` exceed 1,000 lines each. Annotation-driven option generation would remove most of it. Null handling needs a reflective repair pass (`ConfigNullFieldsFix`).
2. **Global static state and coupling**: features are static managers reading `SkyblockerConfigManager.get()` directly (314 files) and calling each other statically. Mixins call features directly (`ClientPacketListenerMixin.handleSetEntityData` fans out to about 11 features) instead of firing events. This is hard to test or disable per feature at runtime.
3. **Inconsistent abstractions**: the chat listener framework exists, but about 51 classes register raw `ALLOW_GAME` handlers; manual arrays for adders and solvers alongside annotation auto-discovery; two HUD position systems (legacy `HudConfigScreen` still used for titles); two profile viewers (`profileviewer/` live, `profileviewer2/` behind debug); EMI integration excluded from the build.
4. **Polling**: scoreboard parsed every 20 ticks (one second of lag for area or purse changes), tab list every 2 ticks when dirty, backpack preview every 50 ticks; string-based parsing everywhere (264 regexes). This is fragile when Hypixel changes text, though it is mitigated by unit tests for filters and solvers.
5. **Heavy dependency footprint**: Kotlin runtime required only for MoulConfig, JGit for the NEU repo clone, DFU, Commons Math, several author-owned libs (Dandelion, render-chest, hm-api, networth-calculator, legacy-item-dfu). Large jar, and you depend on the authors' own backends (`hysky.de`, `azureaaron.net`); features degrade if those are down.
6. **Very large classes**: `DungeonManager` (1,144 lines), `Room` (865), `ItemUtils` (804), `Utils` (701, mixing location, scoreboard, purse, profile and chat); 58 TODO/FIXME comments; comments like "I HATE THEM" around dungeon tab special-casing show brittle spots.
7. Testing covers parsers and solvers well (75 unit tests), but there are no tests for feature wiring, and the game tests cover only config, rendering and room data.

---

## 8. Key files to read

| File | Why |
|---|---|
| `SkyblockerMod.java` | Startup order, schedulers |
| `buildSrc/src/main/java/de/hysky/skyblocker/Processor.java`, `init/InitProcessor.java`, `hud/HudProcessor.java` | Build-time registration |
| `annotations/Init.java`, `annotations/RegisterWidget.java` | Registration contracts |
| `utils/Utils.java`, `utils/Location.java`, `utils/Area.java` | Mod API, scoreboard, profile, location state |
| `events/SkyblockEvents.java`, `events/DungeonEvents.java` | Custom events |
| `config/SkyblockerConfigManager.java`, `config/SkyblockerConfig.java`, `config/categories/SlayersCategory.java`, `config/datafixer/ConfigDataFixer.java`, `config/ConfigPatchLoader.java` | Config stack |
| `skyblock/tabhud/util/PlayerListManager.java`, `skyblock/tabhud/screenbuilder/WidgetManager.java`, `skyblock/tabhud/widget/HudWidget.java`, `skyblock/tabhud/screenbuilder/pipeline/PositionRule.java` | Tab parsing and HUD |
| `utils/render/RenderHelper.java`, `utils/render/primitive/PrimitiveCollector.java`, `PrimitiveCollectorImpl.java`, `SkyblockerRenderPipelines.java`, `primitive/FilledBoxInstancedFeatureRenderer.java` | World rendering |
| `utils/container/ContainerSolverManager.java`, `skyblock/item/tooltip/TooltipManager.java`, `skyblock/item/slottext/SlotTextManager.java`, `skyblock/entity/MobGlow.java` | Adder and solver frameworks |
| `utils/chat/ChatMessageListener.java`, `skyblock/chat/ChatRule.java` | Chat pipeline and rules |
| `utils/ItemUtils.java`, `mixins/ItemStackMixin.java`, `injected/SkyblockerStack.java` | Item parsing and caching |
| `utils/Http.java`, `utils/ApiAuthentication.java`, `skyblock/item/tooltip/info/TooltipInfoType.java`, `utils/NEURepoManager.java`, `utils/ws/SkyblockerWebSocket.java` | External data |
| `skyblock/dungeon/secrets/DungeonManager.java`, `Room.java` | Most complex feature |
| `mixins/ClientPacketListenerMixin.java` | Packet hooks (and coupling example) |
| `utils/data/ProfiledData.java` | Per-profile persistence |
| `FEATURES.md` (repo root) | Official feature list |
