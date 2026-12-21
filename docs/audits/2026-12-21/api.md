# Pattern audit 2026-12-21: `api/` patterns

Scope: the 47 game-text patterns declared in `api/` (`MetalPatterns`, `CorpsePatterns`,
`NucleusPatterns`, `SackPatterns`, `DancePatterns`, `EssencePatterns`, `FishingPatterns`,
`WeirdoPatterns` with its 12 clause patterns, `DeployablePatterns`, `TreePatterns`), plus the override path
in `TextPattern`. Branch `claude/audit2-api`.

Ground truth: the testkit live recordings hold none of this text. Marc's raw recordings of
2026-12-17 hold sack summaries, "Added items:" and "Removed items:", deployable name tags
(Radiant, Mana Flux, Overflux, Plasmaflux, seconds only) and "You caught a Sea Walker.". Those
are now examples. No essence shop, corpse, nucleus, Dance Room or Weirdos text was recorded.

## Counts

| What | Count |
| --- | --- |
| Patterns checked | 47 (35 with fixed text, 12 Weirdo clauses) |
| OBSERVED confirmed against the reference | 24 |
| Fixed (regex or examples changed) | 9 |
| Relabelled (source corrected or added) | 10 |
| UNVERIFIED -> OBSERVED | 2 (`title.rift.dance_start`, `title.rift.dance_cheer`) |
| Still UNVERIFIED | 5 plus the 12 Weirdo clauses (`title.rift.dance_step`, `chat.mining.coords_share`, `items.essence_tab`, `world.deployable.owner`, `chat.dungeon.weirdos.failed`) |
| Hidden game-text reads in `api/` | 0 (the `contains`/`startsWith` calls there check commands, sound ids and item types, not game text) |

## Fixes

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| `chat.mining.crystal_found_name` | Did not allow trailing spaces after the centred name; SkyHanni allows them | SkyHanni CrystalNucleusChatFilter.kt | Trailing `\s*`, SkyHanni's padded lines as examples |
| `chat.mining.crystal_found_header` | Did not allow trailing padding | same | Trailing `\s*`, 23-space centred example |
| `chat.mining.structure_npc` | Examples were placeholders ("...") | SkyHanni CrystalNucleusChatFilter.kt | Real King Yolkar and Keeper lines added |
| `chat.fishing.loot` | Only a private-use icon before the catch; missed `⛃` and `♪`, `GOOD/GREAT/OUTSTANDING JUNK CATCH!` and `MUSICAL CATCH!` | Feesh ShardsCaughtPublisher.kt, TreasureCatchPublisher.kt | Icon `[\p{Co}\p{So}]`, junk and musical forms, 7 Feesh examples. Groups unchanged. FishingRecords already excludes junk |
| `items.essence_cost_label` | Only `Cost` and `Cost:`; missed `Costs`, `Cost to unlock:`, `Donation Cost:` | SkyHanni LoreCostUtils.kt | `(?:Donation )?Costs?(?: to unlock)?:?`, relabelled from Skyblocker EssenceShopPrice.java |
| `items.essence_shop_owned` | Fine; more examples | SkyHanni CurrencyApi.kt | 2 examples |
| `chat.sacks.summary` | Fine; no live examples | live 2026-12-17 | 5 live lines (`+1 item, -1 item`, `+1,187 items, -1,280 items`, ...) |
| `world.deployable.timer` | Fine; no live examples | live 2026-12-17, Feesh DeployablesTimer.kt | `Radiant 4s`, `Mana Flux 10s`, `Overflux 60s`, `Plasmaflux 58s`, `Umberella 300s/600s` |
| `chat.dungeon.weirdos.npc` | The six real answer lines were not examples | Skyblocker ThreeWeirdos.java | All four forms not yet covered added (the dungeons tests already split them) |

Relabelled only: `sidebar.rift.mirrorverse` (+SkyHanni RiftApi.kt), `chat.mining.metal_found` (+CrystalNucleusChatFilter.kt,
Skyblocker MetalDetector.java; the class had no Javadoc label), corpse patterns (+Skyblocker
CorpseProfitTracker.java), `world.deployable.timer` (+Feesh), sack patterns, `chat.fishing.loot` (+Feesh).
Javadoc `Source:` lines are now on every pattern in these files. The catalogue registrations in
`GameSession`, `ChatPatterns` and `MobReader` match them.

**Lead action needed:** `GameStateDocTest` (testkit) now fails until `docs/game-state.md` rows 1576
and 1577 say `observed` with source `SkyHanni DanceRoomHelperConfig.kt (title wording)` for
`title.rift.dance_start` and `title.rift.dance_cheer`. I did not edit that file, per the brief.

## Partly verified (label kept, gap named in the Javadoc)

- `tab.mining.crystal_status`: only `✖ Not Found` has a reference (Skyblocker WishingCompassSolver.java). `✔ Found`, `✔ Placed` and `Missing` do not.
- `chat.mining.nucleus_bundle`: the `CRYSTAL NUCLEUS LOOT BUNDLE` banner is confirmed. The `You've earned a Crystal Loot Bundle!` alternative has no reference.
- `items.essence_perk_done`: `UNLOCKED` is confirmed. `Maxed out` and `max level` have no reference.
- `world.deployable.timer`: the `1m 5s` form has no reference. Both mods and the live capture show seconds only. Feesh also knows a **Golemheart Lantern**, which our regex and `DeployableKind` (combat) lack. Adding it needs a combat-side enum entry, so I left it for the combat area.
- `foraging.tree.cutters`: Skyblocker only tests `contains(playerName)` or `contains(" players")`, so the exact tag form (rank prefix, `1 player`) is not proven.

## Still UNVERIFIED (need a playtest step)

| Key | Feature | In-game step |
| --- | --- | --- |
| `title.rift.dance_step` | Rift Dance Room (`world`) | Rift, Mirrorverse, enter the Dance Room, record titles for one run (instruction titles like "Move!", "Sneak + Jump!") |
| `chat.mining.coords_share` | Crystal Nucleus waypoints, ChatCoords | Crystal Hollows: have a party member post `Jungle Temple 734 64 712` and `x: 734, y: 64, z: 712` in party chat |
| `items.essence_tab` | Essence values | Dungeon Hub with the Essence tab widget on, record the tab list |
| `world.deployable.owner` | Deployables | Place a Power Orb near another player and record the name tags (is there a separate `Name's` line?) |
| `chat.dungeon.weirdos.failed` | Three Weirdos | Open the wrong chest in the Weirdos puzzle |
| `chat.dungeon.weirdos.clause.*` (12) | Three Weirdos solver | Record several Weirdos rooms. Skyblocker lists only the truthful NPC's six lines; the liars' wording is ours |

## Risks unit tests cannot catch

- Crystal Nucleus: the name and header lines are centred with spaces. They match only if the capture keeps the padding (SkyHanni's lines start with `§f` plus spaces).
- Fishing: `You caught a Sea Walker.` (live) also matches `chat.fishing.loot`. Every consumer filters it through `SeaCreatureCatalog.catchName`; a new consumer must do the same.
- Essence: no essence shop menu was ever recorded. The menu title `Tasks ➜ Essence Shop` correctly does not match `items.essence_shop_title`. Kuudra and collection lore uses `Crimson Essence x1000`, which `items.essence_cost` does not read (that is right for shops; no shop capture yet).
- Dance Room: we cannot tell whether the step text arrives as a title or a subtitle (`TitleShown`). SkyHanni cancels all titles in the room without reading them.
- Corpse loot: the `▬` end bar is shared with other banners, so it only means "end" while a corpse header is open (state in CorpseLoot).

## Override path (cross-cutting)

**Found:** `PatternCatalog.compiled(p)`, `SkyblockState.compiled(p)` and `ChatPatterns.on(p, ...)`
apply data-repo overrides and the kill switch. But `TextPattern.compiled()` was the plain record
accessor, and about 730 feature call sites in 277 files match with `SomePatterns.X.compiled()`
directly. Overrides and kills never reached those, including keys that are in the catalogue
(for example `ArachnePatterns.START` in Arachne.java). Feature patterns outside the catalogue could
not be overridden at all, except through `chat.on`.

**Change made (small, in api, tested):**

- `TextPattern` keeps every pattern made with `of`/`anchored` (first one per key).
- A new `@Internal static applyRemote(overrides, isDisabled)` validates each override exactly as `withOverride` does (examples, same named groups) and publishes a volatile map from key to the expression in force. A killed key gets a match-nothing pattern.
- `compiled()` is now an explicit accessor. With no remote data it returns the field (one empty-map check). Otherwise it returns the live expression for its key, but only if the instance has the declared wording or the override's. An unrelated pattern that reuses the key keeps its own.
- Patterns declared later, when their class loads after the directives arrived, pick up their correction when they are declared.
- `GameSession.setPatternOverrides` (the one call the platform makes) now also calls `TextPattern.applyRemote` and merges its rejections into the report.
- Tests: `api/src/test/.../text/TextPatternRemoteTest.java` (8 cases: default, override, rejection, kill switch, late declaration, catalogue copy consistency, shared key, group guard).

**Watch:**

- The state is process-wide. A test that calls `setPatternOverrides` leaks the override to later tests in the same JVM. Today only testkit's `aRemoteOverrideFixesAReaderWithoutARelease` does that, and its override is a superset of the default. New tests should reset with `TextPattern.applyRemote(Map.of(), k -> false)`.
- A kill now really silences feature code that matches directly, which is what the kill switch promises.

## Result

- Branch `claude/audit2-api`, commits `5fd0d04b` (patterns) and `64785ba2` (override path), plus this report.
- `./gradlew :api:test :core:test :domain:test -PskipPlatform`: green.
- Feature tests `:features:{fishing,items,mining,world,combat,dungeons,foraging,everyday}:test`: green.
- `:testkit:test`: one failure, `GameStateDocTest`, which only needs the two doc rows above.
