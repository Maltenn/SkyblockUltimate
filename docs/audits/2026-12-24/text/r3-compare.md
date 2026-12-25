# Round 3, `compare`: is the output right?

Round 2 replayed the recorded menus through every feature ([r2-replay1.md](r2-replay1.md)) and left 42 features
with "gave output, not compared". This round put the raw page beside what each of them showed. Nothing here was
played live; every proof is a private recording (2026-12-14 and 2026-12-17), scrubbed in the tests.

## Counts

| | |
| --- | --- |
| Features on the list | 42 (the report says 43, its list holds 42) |
| Really read a recorded page or line, compared number by number | 17 |
| Only showed start values (an empty card, a 0) on the recorded pages: no proof either way | 24 |
| Derived from the date, nothing to compare with | 1 (`mining.dailies`) |
| "Rightly silent" checked again | 11, all still rightly silent |
| Second look at features round 2 had compared | 10 |
| Faults fixed, each with a test | 3 |
| Rows for the unproven list | 33 |

Two things about the round 2 replay to know before reading its table:

- **"Gave output" counted start values.** A feature that publishes `0` or an empty card on every page was counted as
  having output on a real page. The 24 below never met their own menu in a recording.
- **It ran without the player's own name.** Co-op collection pages list shares by name, so `garden.weight` and
  `mining.weight` were compared without collections. With the name set they come to 1,116.55 (crops 1,016.55 + 100
  bonus) and 129.19 (33.05 experience + 96.14 collections); both recomputed by hand from the pages and right.

## Fixed

| Feature | What a player saw | Proof | Test |
| --- | --- | --- | --- |
| `items.sack_contents`, `sack_pins`, `sack_watch` (`SackBook`) | A stack taken out of an open sack was subtracted twice: the menu showed 5,488, then "[Sacks] -64 items. (Last 5s.)" arrived 118 ticks later and the count fell to 5,424 | recording 2026-12-17, Foraging Sack | `SackBookTest.aSummaryThatArrivesLateIsNotTakenOffTwice` |
| `everyday.mayor` | The card named the next special candidate one year early ("Derpy Y536"); the game says "Derpy, Year 537 Candidate", and its menu in Year 532 is "Election, Year 533" | recording 2026-12-17 | `MayorPanelTest.predictsSpecialElectionYears` |
| `items.npc_shop` | "Prismapump x4 ×4": Anita writes the count into the name of a slot that holds 4 | recording 2026-12-17 | `NpcShopProfitTest.stack` |

`SprayTable` and `PestBait` (garden) only got their comments corrected: the recorded Pest Handbook proves all 14 rows.

## Compared and right

items: `bazaar_fill` (860/10000), `bazaar_flip` (7,038,714 locked = 9,140 × 770.1), `bazaar_watch`, `museum`
(2,016/3,698 = 54.5 %), `pet_leveling` (XP left, to about 250 XP: it reads the percent), `reforge` (stone stats and
costs against NEU), `sack_pins`, `protect_use`, `dungeon_salvage` (see notes). everyday: `cakes`, `mayor` (leaders and
percent), `profile`, `weather`. garden: `level` (XV, 2,318 past the cap), `plots` (19 unlocked, 8,320 compost left),
`contest_medals`. foraging: `lottery`.

Second look, all right: `sack_contents` (after the fix), `mining.weight`, `garden.weight`, `garden.fortune`,
`magical_power` (1,290 MP, 129 tuning points), `chocolate_factory` with `time_tower`, `garden.shops`, `npc_shop`
(after the fix), `minion_helper` (marks, 668 crafts, 32 to the next slot, tier XII cost and seller against NEU),
`hitman` and `hoppity_rabbits`.

## Only start values, no page recorded

items `chocolate_shop`, `city_project`, `exp_share`, `experiment_profit`, `guardian_check`, `island_chests`,
`minion_storage`, `stonks`, `supercraft_max`, `supercraft_presets`, `tuning`, `sack_watch`; everyday `beacon`, `gifts`,
`griffin_check`, `collection_log`; garden `composter_upgrade`, `harvest_feast`, `visitor_log`, `contest_rewards`;
foraging `fusion`, `hotf`, `quests`, `sweep`. Each has a row in the unproven list.

## Noted, not changed (logic, for the owners)

- `items.dungeon_salvage` says "Salvage: safe" on dungeon accessories and tools (Treasure Artifact, InfiniPot,
  Dungeonbreaker) without asking `ItemUpgrades.salvageable`.
- `items.craft_cost` and `items.menu_value` take the Healer icon in Dungeoneering for a Water Bottle: Hypixel gives
  that icon the id `POTION` ("Craft cost 6 · NPC shop", "Value" panel).
- `items.protect_use` adds its line to icons of the stat breakdown and recipe pages.
- `items.bazaar_watch`: "Placed 0m ago" is the time since we first saw the order; the page said "5h ago".
- `garden.shops` values a Jacob's Ticket before Bazaar tax, `items.npc_shop` after it (1.25 % apart).
- `garden.contest_rewards` reads only Your Contests; Jacob's page already says "You have 1 unclaimed award!".
- `everyday.weather` shows "28m 58s" from the tab line "Rain: in 29m".
- `everyday.profile` shows a skill average with progress (51.58); the game's Your Skills says 51.2.
- The value `election.year` is one below the year the election menu names.
- "Co-op Bazaar Orders", "Order options", "Dungeoneering" and "Tasks ➜ Essence Shop" have no menu type.
- The recordings hold no item data (stars, reforges, pet XP), so "Reforge: none" in a replay proves nothing.

## Check

`/work/g.sh :features:items:test :features:everyday:test :features:garden:test`
