# Pattern re-audit: features/mining (2026-12-21)

Second pass over `features/mining` (main and test), after the first audit (#532). Every `OBSERVED`
label was rechecked against the named reference file, and the reference's REGEX-TEST and captured
strings were run against our compiled patterns. The references were SkyHanni 9.8.0, Skyblocker, SBO,
SkyOcean, Skysoft and Coleweight.

## Counts

| What | Count |
| --- | --- |
| Patterns declared in `features/mining` (after this pass) | 93 (91 before, plus 2 new) |
| OBSERVED rechecked against the reference and confirmed | 81 |
| Fixed: regex changed | 2 (`chat.mining.mayhem_scrap`, `mob.mining.worm`) |
| Fixed: reference examples added | 8 keys |
| Relabelled (comment narrowed) | 1 (`chat.mining.mineshaft`, the second form is ours) |
| UNVERIFIED -> OBSERVED | 0 |
| Still UNVERIFIED | 10 |
| New patterns that replace hidden reads | 2 (`area.mining.fossil_center`, `area.mining.mines_of_divan`) |
| Hidden game-text reads found / moved | 14 / 3 |
| Reader logic fixed | 1 (`RaidState.tab`, Mining Event widget layout) |

The shared api patterns that mining uses (`MetalPatterns`, `CorpsePatterns`, `NucleusPatterns`,
`SackPatterns`) belong to the domain/api audit and were not changed here.

## Fixes

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| `chat.mining.mayhem_scrap` | **Never matched live.** The real line is `MAYHEM! Your Suspicious Scrap chance was buffed by your Mineshaft Mayhem perk!`. SkyHanni matches `MAYHEM! (?<perk>.*)` first and only then the perk text, so our full-line match missed the prefix. The Mayhem flag on the scrap tracker never turned on. | SkyHanni `HotmData.kt` (`mining.hotm.mayhem`), `HotmApi.kt` (`MayhemPerk`) | Optional `MAYHEM! ` prefix. The prefixed line is now the first example, and a negative test covers the other Mayhem perks. |
| `mob.mining.worm` | The Crystal Hollows worm is now called **Stoneworm** (health 5; Scatha 10). The old pattern only knew `Worm`, so the worm alert and the Scatha counter would miss every worm. | Skysoft `mobs.json` (`WORM_MONSTER` = "Stoneworm (Monster)"), `bestiary.json` ("stoneworm", mob names Scatha), SkyOcean `SpawnedWorm.kt` | `Stoneworm` added, `Worm` kept. `WormRead` now treats anything but Scatha as the worm. Tests added. The name tag form itself is still UNVERIFIED (see below). |
| `RaidState.tab` (reads `tab.mining.event_widget`, `tab.mining.event_ends`) | It only looked at widget *headers*. Skyblocker's `PlayerListManager` sees `Mining Event: ...` and `Ends in: ...` as unindented headers, but SkyHanni's `MiningEventsApi` reads them as *lines* of the `Event:` widget. In the SkyHanni layout the raid timer was never found. | SkyHanni `MiningEventsApi.kt`, `TabWidget.kt` (`EVENT`); Skyblocker `PlayerListManager.java` | It now reads headers and lines in order and finds `Ends in` in the next two rows. `Goblins` also reacts to an `Event` widget change. Test `eventInsideTheEventWidget`. |
| `area.mining.fossil_center` (new) | `FossilProfit` compared the area with the literal `"Fossil Research Center"`. | SkyHanni `IslandGraphs.kt` (REGEX-TEST: Fossil Research Center) | New pattern in `MiningPatterns`. |
| `area.mining.mines_of_divan` (new) | `MetalDetector` reset on any area that did not *contain* `"Divan"`. | SkyHanni `MiningApi.kt` (`area.minesofdivan`) | New pattern in `MiningPatterns`. |
| (Crystal Nucleus area) | `NucleusProfit` compared the area with the literal `"Crystal Nucleus"`. | SkyHanni `DiscordLocationKey.kt` | Goes through `HollowsZone.of(...) == NUCLEUS` (`area.mining.hollows_zone`). |
| `tab.mining.forge`, `tab.mining.forge_free` | Some examples were ours (`Slot 2: ... Ready!`). | Skyblocker `ForgeWidget.java` (`N) Item: Ready!`, `N) LOCKED`, `N) EMPTY`) | Added `1) Refined Diamond: Ready!`, `3) Gemstone Mixture: 3h 59m 12s` and `3) LOCKED`. |
| `chat.mining.chest_reward` | The pattern's own examples were mostly made up (an audit test already covered the real ones). | SkyHanni `PowderMiningChatFilter.kt` | The SkyHanni examples are now pattern examples, so a remote override must keep them. |
| `chat.mining.event_started`, `chat.mining.event_ended` | No example had the long space padding. | SkyHanni `MiningEventTracker.kt` | Added `                    BETTER TOGETHER STARTED!` and `ENDED!`. |
| `tab.mining.event_widget` | Missing the passive events. | SkyHanni `MiningEventsApi.kt` (`widgetEventFallback`) | Added Raffle, Better Together, Gone with the Wind. |
| `chat.mining.pet_drop` | Missing the form without `%` and without a space before ✯. | SkyOcean `Scathas.kt` (`PET DROP! Scatha (+124✯ Magic Find)`) | Added as an example (it already matched). |
| `tab.mining.speed` | Skyblocker's icon is the private-use `\uE015`, not `⸕`. | Skyblocker `BlockBreakPrediction.java`, `SkyBlockIcons.java` | Added `Mining Speed: \uE0151234` (it already matched). |
| `chat.mining.mineshaft` | The comment called both forms OBSERVED. Only `WOW! You found a Glacite Mineshaft portal!` is in a reference. | SkyHanni `MiningNotifications.kt` | Comment says the `MINESHAFT!` form is ours. |

Confirmed unchanged (the reference reads the same text from the same place, and every reference example
matches):
- **Area and sidebar:** the Glacite and Base Camp areas, `sidebar.mining.cold`, the Gourmand and Raid
  sidebar keys.
- **Chat:** campfire with `\uE006`, froze to death, pickaxe ability used and ready, Pickobulus result,
  Sky Mall header, roll and bullet, King Talisman, Star Cult, Don Expresso, the treasure chest keys,
  the fossil keys, the Nucleus loot and Professor Robot keys, Pristine, the scrap find, Golden and
  Diamond Goblin spawns, the SBO worm spawn chat, Puzzler, Fetchur riddle and thanks (all 13 riddles
  are identical to SkyOcean `fetchur.json` and Skyblocker), Wishing Compass nothing found.
- **Tab list and menus:** powder, commissions, King's Scent, mineshaft pity, the HotM token, refund,
  level, state and cost keys, the Collector names.
- **Mobs:** the Golden Goblin, Superprotectron and Keeper mob names.

Island ids (`mining_3`, `crystal_hollows`, `mineshaft`, `mining_1`, `mining_2`) match SkyHanni
`IslandType.kt`. Every feature's scope fits where its text appears.

## Still UNVERIFIED (each needs a playtest step)

| Key | Feature | In-game step |
| --- | --- | --- |
| `mob.mining.worm` | Scatha / worm alert | Crystal Hollows, mine below Y 64 in the Magma Fields or Precursor Remnants until "You hear the sound of something approaching..." appears. Record the name tag: is it `[Lv5] Stoneworm 5/5❤`? |
| `tab.mining.ability` | Pickaxe ability cooldown | With `/tab` widgets on, hold a pickaxe in the Dwarven Mines, use the ability, and record the `Pickaxe Ability:` widget lines while it cools down and when it is ready. |
| `menu.mining.pity` | Mineshaft pity | Open whichever menu shows Glacite Mineshaft pity (if any) and record its title. The pattern `(?i).*pity.*` is very broad. |
| `menu.mining.hotm_spent` | HotM | `/hotm`, hover the Heart of the Mountain item, record the lore line with tokens spent. |
| `menu.mining.hotm_tier` | HotM | `/hotm`, record the lore that shows the tier (`Tier 7`?). |
| `menu.mining.hotm_price` | HotM costs | `/hotm`, hover an upgradeable perk and record the line under `Cost` (`1,234 Mithril Powder`). |
| `chat.mining.event_soon` | Mining events | Dwarven Mines, wait for the 20-second warning before an event (`⚑ The ... event starts in 20 seconds!`). |
| `chat.mining.fallen_star` | Rare alerts | Dwarven Mines, wait for a Fallen Star crash message. |
| `chat.mining.powder_ghast` | Rare alerts | Dwarven Mines, wait for a Powder Ghast spawn message. |
| `chat.mining.fetchur_tomorrow` | Fetchur | Talk to Fetchur again after handing in today's item. |
| `chat.mining.mineshaft` (second form) | Mineshafts | Mine in the Glacite Tunnels until a portal spawns, and note which wording appears. |

The zone words in `CommissionPlaces.ZONES` (automaton, sludge, thyst, and so on) are commission-name
data marked unverified in the code, not a pattern.

## Hidden game-text reads

Moved:
- `FossilProfit` "Fossil Research Center" -> `area.mining.fossil_center`
- `MetalDetector` contains "Divan" -> `area.mining.mines_of_divan`
- `NucleusProfit` "Crystal Nucleus" -> `HollowsZone`

Left as they are, and why:
- Tab widget names `Commissions`, `Forges`, `Powders`, `Pity`, `Pickaxe Ability`, `Stats`, `Crystals`,
  `Mining Event`, `Ends in`, `Event`. These are widget names that the domain splits off and compares
  as names. Each one matches SkyHanni `TabWidget.kt` or Skyblocker `PlayerListManager`.
- `Goblins` / `RaidState` `"Goblin Raid"`. The event group is compared with the SkyHanni widget
  fallback name.
- `CommissionTargets` and `CommissionPlaces` mob and commission names. This is a data table whose
  names match SkyHanni `HighlightMiningCommissionMobs.kt`, including Hypixel's typo "Treasuer
  Hunter". The zone words are marked unverified in the code.
- `CrystalNucleus` "King Yolkar" and "Kalhuiki Door Guardian". These are NPC names taken from the
  `NucleusPatterns.NPC` group; SkyHanni `CrystalNucleusChatFilter.kt` confirms them.
- `HotmCost` / `Hotm` "Reset Heart of the Mountain" and "Heart of the Mountain". These are item
  names, and SkyHanni `HotmData.kt` has the same `resetItemPattern` and `heartItemPattern`.
- `SkyMall` item "Sky Mall".
- The loot item names "Glacite Powder", "HOTM Experience", "Fossil Dust", "Enchanted Book (" and
  " Fossil" in `CorpseLoot`, `FossilLoot`, `NucleusLoot` and `CorpseLedger`. These are item groups
  taken from reward lines that already went through a pattern.
- `Mineshafts` "Tunnel Vision", from the `PickaxeAbility.USED` group.
- `Scatha` "Scatha", from the `PET_DROP` group.
- `WormRead` "SCATHA;" is a price key, not game text.
- `MiningHud.COMMISSION` parses our own published value, not game text.
- `MetalPatterns.FOUND` (api) has no `Source:` comment. It is outside this area; the domain/api audit
  should label it (Skyblocker `MetalDetector.java` checks `startsWith("You found")`).

## Live risks unit tests cannot catch

- **Chat dispatch:** it matches the whole message with `matches()`. If Hypixel ever sends the chest,
  fossil or nucleus loot block as one multi-line message instead of one line per packet, none of the
  reward lines match.
- **Tab layout:** RaidState now handles both layouts, but which one `TabList` produces for
  `Mining Event:` depends on the domain splitter and on Hypixel's indentation. Check in a recording.
- **Crystal Hollows sub-areas:** `HollowsZone.of` returns null in Jungle Temple, Mines of Divan,
  Lost Precursor City, Goblin Queen's Den and Khazad-dûm. In those areas the walls feature learns
  nothing, and the Nucleus profit card counts as "not in the Nucleus". That is correct for the
  Nucleus check.
- **Pickobulus with no blocks:** "Your Pickobulus didn't destroy any blocks!" (SkyHanni) is not
  handled, so Flowstate sees no result for an empty Pickobulus.
- **Sky Mall vs Lottery:** they share the "New buff:" line. The pairing with the header line must
  arrive within 3 s; if the foraging Lottery header is missed, a Lottery roll counts as an unknown
  Sky Mall roll, which is reported and not stored.
- **Mining speed:** the Stats tab widget must be turned on in `/tab` for breakpoints to read it
  (Skyblocker warns about the same thing).
- **Worm names:** we only know them from item and bestiary data. The floating name tag may differ
  (level, health format), so a recording is needed.

## Branch

`claude/audit2-mining`. Test: `./gradlew :features:mining:test -PskipPlatform --no-daemon` with the
Java 25 JDK passed: 447 tests, 0 failures, 0 skipped.
