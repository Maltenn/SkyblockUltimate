# Pattern re-audit: features/world (2026-12-21)

Second pass after the 2026-12-17 playtest (rule 14). Scope: `features/world` main and test, plus
the four `api.skyblock.DancePatterns` entries that only world uses (read, not changed).
Reference sources: SkyHanni 9.8.0, Skyblocker, SBO, Feesh, Skysoft in `sources/`.

## Counts

| | |
| --- | --- |
| Patterns checked | 79 (75 in world after this pass, plus 4 Dance patterns in `api`) |
| `OBSERVED` confirmed unchanged against the named file | 49 |
| Fixed (regex or examples changed) | 6 (`chat.world.private_message`, `chat.diana.player_death`, `chat.rift.grubber_stacks`, `menu.rift.soul_item`, `mob.diana.tag`, plus the Enigma zone read) |
| New patterns (hidden reads moved, or a missed signal) | 3 (`sidebar.rift.west_village`, `sidebar.rift.stillgore`, `menu.rift.guide_tick`) |
| Removed | 1 (`menu.rift.soul_done`, a guess that is not needed with SkyHanni's rule) |
| Relabelled | 0 (one source list extended: `chat.diana.player_death`) |
| UNVERIFIED -> OBSERVED | 0 (none found in the references) |
| Still UNVERIFIED | 18 in world + 3 Dance in api |
| Hidden game-text reads found | 4: 2 moved into patterns, 2 listed below |

## Fixes

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| `menu.rift.soul_item` | Matched any item name ("Go Back", "Tough Bark"), so it relied on a guessed "Completed!" lore line to tell souls from buttons | SkyHanni `EnigmaSoulWaypoints.kt` (`(?:✔ )?Enigma: (?<name>.+)`) | Only `(✔ )Enigma: <name>` items are souls. Dropped the invented examples "✔ Enigma Soul: Tough Bark" and "Tough Bark" |
| `menu.rift.soul_done` (removed) | Unverified guess ("✔ Completed!", "Status: Found"); if the real found line differs, found souls were never counted | SkyHanni `EnigmaSoulWaypoints.kt` | SkyHanni's rule now: a soul item is missing only while its lore has "✖ Not completed yet!", otherwise found. Pattern deleted (docs/game-state.md still lists the key: lead to remove) |
| Enigma zone (`EnigmaSouls.navigationZone`) | Looked for "To Rift Guide ➜ Wyld Woods" in item names; Hypixel puts it in the back arrow's lore | SkyHanni `EnigmaSoulWaypoints.kt` (slot 39, first lore line) | Reads name and lore lines; zone names from soul items are no longer taken as the page zone |
| `menu.rift.guide_tick` (new) | Rift Guide marked an entry done only on a guessed "Completed" lore line | SkyHanni `EnigmaSoulWaypoints.kt` ("✔ Enigma: Woods Flower Pot") | A tick in front of the name marks an entry done (a missing line still wins). Test `tickInTheNameMarksAnEntryDone` |
| `chat.world.private_message` | Matched "From stash: Pufferfish" (a stash line) as a whisper from "stash" | SkyHanni `PlayerChatManager.kt` (REGEX-FAIL lines) | `From (?!stash: )...`, test added |
| `chat.diana.player_death` | Missed "burned", "froze", "drowned", "slain" deaths | SkyHanni `PlayerDeathManager.kt`, `DungeonDeathCounter.kt`, `MiningApi.kt`; SBO `WaypointManager.kt` | Verbs added, 8 SkyHanni examples added. Kept a verb list instead of SBO's "anything after the name" so "☠ Defeated Bonzo" and slayer name tags stay out |
| `chat.rift.grubber_stacks` | Full-line match on "You have N Grubber Stacks" only | SkyHanni `ShowMotesNpcSellPrice.kt` (`.*You have N Grubber Stacks.*`) | Allows text before and a clause after the count, as SkyHanni does; test added |
| `mob.diana.tag` | Examples did not include SBO's spaced and comma health forms | SBO `DianaTrackingTest.kt` | Added "Manticore 0.0M / 100M ❤", "Sphinx 10 / 9,500,000 ❤", "Empyrean Sphinx 20M/125M❤" and two more |
| `sidebar.rift.west_village` (new) | `RiftVermin` compared the area to "West Village"/"Infested House" literals | SkyHanni `RiftApi.kt` (`inWestVillage`) | Moved into a pattern |
| `sidebar.rift.stillgore` (new) | `RiftEffigies` checked the area starts with "stillgore"; missed the Oubliette | SkyHanni `RiftApi.kt` (`inStillgoreChateau`: "Stillgore Château" or "Oubliette") | Pattern with both areas (and "Chateau" without the accent) |

Confirmed unchanged (named file reads the same text from the same channel, examples match):
burrow dug and creature dug (SkyHanni `GriffinBurrowHelper.kt`), channel/public chat envelopes
(SkyHanni `PlayerChatManager.kt`, `RareMobWaypointShare.kt`), Inquisitor and `[SBO]` coords, coord
share refusal (SBO `ChatMessageQueue.kt`), Crux lore (SkyHanni `CruxTalismanDisplay.kt`), Diana share
note and dead (SkyHanni `RareMobWaypointShare.kt`, SBO `RareMobKillTime.kt`), effigy respawn/break/
sidebar (SkyHanni `RiftBloodEffigies.kt`), Enigma found/already/title/missing, Diana hits, shuriken
(`\uE01A`, `✯`) and type icon (`\uE07E`) (SBO `DianaMobDetect.kt`), lava maze and upside-down resets,
Motes orb/sell/grubber/lifetime/widget/balance (Skyblocker `McGrubberUpdater.java`, SkyHanni
`RiftMotesOrb.kt`, `MotesSession.kt`, `TabWidget.kt`, `ScoreboardPattern.kt`), teleport pad tags,
menu, warped and unset (SkyHanni `TeleportPad*.kt`, Skyblocker `TeleportPadFilterTest.java`), rare
Diana mob names (SkyHanni `DianaApi.kt`), cocoon (SkyHanni `CocoonAPI.kt`, Feesh), Rift Guide back
link (SkyHanni `EnigmaSoulWaypoints.kt`), guide missing (SkyHanni `HighlightRiftGuide.kt`), vermin
vacuumed, bin, bin line, consumables, burger progress, Fast Travel title (Skyblocker
`FastTravelMenu.java`), warp locked (SkyHanni `BurrowWarpHelper.kt`), Mirrorverse area.

Island scopes checked: `rift`, `hub`, `dynamic`/`private_island` and `crystal_hollows` are the Mod API
modes (SkyHanni `IslandType.kt`, Skyblocker `Location.java`); feature scopes compare the raw mode, so
they are live-correct. `WarpSuggest` compares through `Islands.id` on both sides.

## Still UNVERIFIED (playtest steps)

| Key | Feature | In-game step |
| --- | --- | --- |
| `chat.rift.soul_count` | Enigma Souls | Rift: unlock an Enigma Soul, record the chat line that gives the "found/total" count (if Hypixel sends one) |
| `chat.rift.collapsing` | Rift Time | Rift: let Rift Time run low, record the chat line when it ends |
| `menu.rift.guide` | Rift Guide | Rift: open the Rift Guide (Rift Time item or `/riftguide`), record the root and a chapter title |
| `menu.rift.guide_done` | Rift Guide | Same visit: record the lore of a finished objective (the tick in the name now covers most cases) |
| `menu.rift.guide_progress` | Rift Guide | Same visit: record the chapter items' progress lore on the root page |
| `menu.rift.guide_label`, `menu.rift.guide_close`, `menu.rift.guide_root`, `menu.rift.guide_zone` | Rift Guide | Same visit: entry names, the Close button and zone names |
| `world.warp.menu_command`, `world.warp.menu_locked` | Warp suggestions | Hub: open `/warp` (Fast Travel), record the lore of an unlocked and a locked destination; check whether "/warp <id>" is shown at all |
| `title.rift.dance_step`, `title.rift.dance_start`, `title.rift.dance_cheer` (api) | Dance Room | Mirrorverse Dance Room: record the titles. SkyHanni does not read them: it follows a fixed step list and note-block sounds |
| `item.diana.spade` | Diana | Only a fallback: ids ANCESTRAL/ARCHAIC/DEIFIC_SPADE are confirmed (SBO `ItemLookup.kt`) |
| `item.rift.crux`, `mob.rift.crux_word`, `mob.rift.volt` | Crux, Volt | Dreadfarm: check Volt's name tag. SkyHanni finds Volt by its skull texture, not by name |
| `chat.world.coord_format`, `coord_space`, `coord_edge` | Chat coords | Not game text (internal clean-up of player messages); no step needed |

## Hidden game-text reads

- Moved: `RiftVermin` area literals, `RiftEffigies` area prefix (see fixes).
- `PadTag.rewrite` pre-filters with `contains("Warp To ")`/`contains("No Destination")` before the
  `world.pad.*` patterns run: a cheap reject using the same literals as the patterns; a data-repo
  override that changes the wording would be skipped by it.
- `DianaShare` compares the death name to "You" (Hypixel's own-death form, SkyHanni
  `PlayerDeathManager.kt` does the same).
- Not game text: item ids (`TURBOMAX_VACUUM`, spade ids), `glass_pane` item ids, settings and saved
  labels.

## Live risks unit tests cannot catch

- Overrides: world features match menus, lore, sidebar and name tags with `pattern.compiled()`
  directly, so a data-repo override for those keys does not reach them (chat through `ChatPatterns.on`
  does get overrides). Only the Mirrorverse area goes through `SkyblockState.compiled`.
- Effigies: `EffigyPatterns.glyphs` counts all glyphs; SkyHanni tells standing (§c) from broken (§7)
  by colour, which the plain sidebar line loses. Only used to see the line, so no wrong count today.
- Enigma: found now means "an Enigma item without the not-completed line". If Hypixel shows another
  status line on found souls it is fine; if it hides found souls entirely, counts come from chat only.
- Rift Guide tick: taken from the Enigma page; other guide pages may mark done entries differently.
- Grubber Stacks: the trailing clause is guessed; SkyHanni accepts anything, so the risk is low.
- Volt: matched by name tag "Volt"; SkyHanni uses the skull texture. Check in Dreadfarm.
- Dance Room titles: unverified wording and timing (Hypixel's title packets).

## Branch and tests

Branch `claude/audit2-world`. `./gradlew :features:world:test -PskipPlatform --no-daemon` with the
Java 25 JDK: green (377 tests). No shared `api`/`domain` files changed.
