# Pattern re-audit: garden and performance (2026-12-21)

Scope: `features/garden/` and `features/performance/` (main and test). Second pass after the
2026-12-17 playtest: every `OBSERVED` or `VERIFIED` claim was checked against the named reference
file, and where possible against Marc's raw recordings from 2026-12-14 and 2026-12-17. Those
recordings are not committed. They are in the dev instance at
`%APPDATA%\PrismLauncher\instances\SkyblockUltimate-Dev\minecraft\skyblockultimate\recordings\`.
The main one is `2026-12-14_09-51-05.jsonl` (25 MB, Garden session).

The raw recordings hold live forms that the committed testkit fixtures lack: the Configure Plots
menu, the Crop Milestones menu (every crop), and these tab widgets: Composter, Jacob's Contest,
Pests, Pest Traps and Visitors. They also hold the Vacuum Bag lore and the Bestiary pest names.

## Counts

| | Count |
| --- | --- |
| Patterns checked | 80 (visitors 30, pests/plots/sprays/vacuum 22, milestones/composter/contest/greenhouse/feast/fever/sign 28); performance has no `TextPattern` |
| OBSERVED / VERIFIED confirmed as they were | 73 |
| Fixed: regex changed | 5 (`menu.garden.milestone`, `menu.garden.composter_upgrade`, `lore.garden.greenhouse_drops`, `garden.vacuum_bag`, `menu.garden.plot_pests`) |
| Fixed: examples added | 12 |
| Relabelled (source comment corrected) | 22 |
| UNVERIFIED -> OBSERVED | 1 (`garden.visitor.rune`) |
| Still UNVERIFIED | 2 (`garden.visitor.missing`, `menu.garden.plot_ready`), plus guessed variants in 4 confirmed patterns |
| Hidden game-text reads found | 27; 3 changed in code (VisitorStay rewards, FeastRead crop names, GreenhouseRead lore), the rest checked and kept (list below) |

## Fixes

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| `menu.garden.milestone` | Took only Arabic tiers (`Wheat 12`). Live item names are Roman (`Wheat XXIII`, `Potato XLV`, `Melon Slice XXI`), so slot numbers in Crop Milestones never showed. | Raw recording 2026-12-14_09-51-05; Skyblocker CropMilestonesAdder.java (Arabic, when Roman numerals are off) | Regex takes `\d{1,2}` or `[IVXL]{1,7}`; new `CropMilestones.tier` reads both. Six live examples added; the test covers Roman names. |
| `menu.garden.harvest`, `menu.garden.total` | Examples were SkyHanni's only | Raw recording | Live examples added: `Harvest Sugar Cane on your Garden`, `Harvest Melon Slice on your Garden`, `Total: 64,849,230`. Also checked: our bundled milestone table gives the same tier as the live menu for all 13 crops. |
| `menu.garden.composter_upgrade` | Only Roman levels. SkyHanni reads the level as Roman or Arabic (`romanToDecimalIfNecessary`). | SkyHanni ComposterUpgradesData.kt | Regex takes `[IVX]+` or `[0-9]{1,2}`; `ComposterLevels.roman` parses digits. Example `Composter Speed 12` added. |
| `lore.garden.greenhouse_drops` | Needed `Drops: ` with a trailing space, but CleanText strips trailing spaces from lore, so a bare `Drops:` line could never match | SkyHanni HarvestableHighlight.kt | `(Drops\|Rewards):(?: .*)?`; `Drops:` and `Rewards:` examples added |
| (hidden) GreenhouseRead | Next Stage, Status, Drops and water lines were matched without `strip()`, while menu lore keeps leading spaces | SkyHanni GrowthCycle.kt, HarvestableHighlight.kt | All four reads strip the line first |
| (hidden) FeastRead crop names | Took only our short names (`Melon`). SkyHanni maps menu names through `CropType.getByNameOrNull`, which also accepts `Melon Slice`, `Red Mushroom` and `Brown Mushroom`. | SkyHanni HarvestFeastManager.kt, CropType.kt | `FeastRead.crop` maps those names; new test `menuCropNamesLikeSkyHanni` |
| `tab.garden.number`, `tab.garden.contest_start` | Examples were from the references only | Raw recording (Composter `220k`, `60`; `Starts In: 8m`) | Live examples added; sources name the recording |
| `tab.garden.contest_crop`, `tab.garden.inactive`, `tab.garden.traps`, `garden.pest` | Label only | Raw recording (`○ Mushroom`, `Time Left: INACTIVE`, `Full Traps: #1`, all 15 pests in the Bestiary) | Source comments |
| `garden.vacuum_bag` | Allowed exactly one space before an optional icon. In cleaned menu lore the icon is removed, leaving `205  Pests` (two spaces), which did not match. | SkyHanni CurrencyApi.kt, ItemDisplayOverlayFeatures.kt, raw recording | `+(?:[\uE018\uE07F] +)?Pests?`; both forms are examples; VacuumRead strips; VacuumReadTest covers both |
| `menu.garden.plot_pests` | Needed an exact space count, and the visible glyph SkyOcean matches would break it | SkyHanni PestApi.kt, SkyOcean DeskPestHighlight.kt, raw recording | `(?:ൠ )?This plot has (?<count>\d+) +(?:ൠ +)?Pests?!`; DeskPestsTest feeds the raw captured line through MenuState |
| `sidebar.garden.plot_pests`, `menu.garden.configure_plots`, `menu.garden.plot_cost`, `menu.garden.plot_greenhouse`, `menu.garden.plot_preset`, `tab.garden.pest_bonus` | "SBU 2026-12-14 live recordings; VERIFIED" pointed at no file (the committed fixtures only have the sidebar line) | Raw recording 2026-12-14_09-51-05; SkyHanni GardenPlotApi.kt; Skyblocker GardenPlots.java | Comments name the raw recording and the references |
| `menu.garden.plot_cost_item`, `menu.garden.plot_requirement`, `menu.garden.plot_short` | Comments implied every example was captured | Raw recording, SkyHanni GardenNextPlotPrice.kt | Comments say which variants are guesses |
| (hidden) VisitorStay rewards | Literals `equalsIgnoreCase("Rewards:")` and `startsWith("+")`; bonuses after Copper were dropped | SkyHanni VisitorToolTipParserTest.kt, GardenVisitorTooltipTest.kt | Uses `garden.visitor.rewards` and `garden.visitor.bonus_amount`; Copper/Brass, other bonuses and known items are skipped. New test `referenceLoreKeepsBonusesAfterCopper` with SkyHanni's two captured lores. |
| `garden.visitor.rune` | Said "no reference" | SkyHanni DropsStatisticsConfig.kt, ChatFilter.kt, GiftProfitTracker.kt | OBSERVED; examples `◆ Ice Rune`, `◆ Pestilence Rune I` |
| `garden.visitor.reward`, `garden.visitor.charmed`, `garden.visitor.footer`, `garden.visitor.visits` | Few or invented examples | SkyHanni VisitorToolTipParserTest, GardenVisitorTooltipTest, Skyblocker VisitorHelper.java | Reference examples added (Jacob's Ticket, Flowering Bouquet, the heart forms, `Click to refuse!`, `Times Visited: 22`). The `(Charmed)` form is marked as having no reference. |
| `garden.visitor.brass`, `menu.garden.composter_upgrade_currency` | Brass was claimed as observed | SkyHanni GardenVisitorTooltip.kt and GardenComposterInventoryFeatures.kt show Copper only | Visitor comment says Brass has no reference. The composter comment already said "Brass from SBU sidebar": still a guess for that menu. |

Checked and correct as they were: all 7 spray/repellent patterns (SkyHanni GardenPlotApi.kt,
EffectApi.kt, NonGodPotEffect.kt, PestApi.kt), pest loot and pest rare drop (SkyHanni PestApi.kt,
PestProfitTracker.kt), pest trap menus (SkyHanni PestTrapApi.kt), Crop Fever start/end/drop (SkyHanni
CropFeverTracker.kt, RngDropEnum.kt), the Harvest Feast menus and lore (SkyHanni
HarvestFeastManager.kt), Crop Diagnostics and Next Stage (SkyHanni GreenhouseUtils.kt,
GrowthCycle.kt), composter `Upgrade Cost:` and `Click to upgrade!` (SkyHanni
GardenComposterInventoryFeatures.kt), the Rancher's Boots sign (SkyHanni SignUtils.kt: `Set your` /
`speed cap!` across two lines, which our line join handles), and the visitor patterns not listed
above.

## Hidden game-text reads kept as they are

- Tab widget names `Composter`, `Jacob's Contest`, `Crop Milestones`, `Pests`, `Pest Traps` and
  `Visitors`, plus the widget keys `Organic Matter`, `Fuel`, `Time Left`, `Stored Compost`, `Alive`,
  `Plots`, `Cooldown`, `Spray`, `Repellent`, `Bonus`, `Full Traps` and `No Bait`. All are in SkyHanni
  TabWidget.kt; all except Crop Milestones (an optional widget) were seen live.
- Menu types `crop_milestones`, `composter` and `composter_upgrades` come from domain MenuTypes
  (Composter and Composter Upgrades are verified there).
- The Garden `None` value in SprayBook was seen live.
- Farming tool and crop item ids (`THEORETICAL_HOE_*`, `MELON_DICER`, `PUMPKIN_DICER`,
  `CACTUS_KNIFE`, `COCO_CHOPPER`, `FUNGI_CUTTER`, sunflower and wild rose hoes) are matched by
  prefix, so the `_2` and `_3` tiers work. They match SkyHanni CropType.kt and Skyblocker
  FarmingHudWidget.java.
- `Melon Slice` becomes `Melon` in CropMilestones; live menus use `Melon Slice`.
- Vacuum ids contain `VACUUM`, and the `Compost Bundle` name comes from the plot cost pattern.
- Performance keeps name tags that contain `✯`, `spawned by`, `[lv`, `slayer` or `☠` (case
  ignored; RenderLimits.keepNames), and keeps mobs whose name lines contain `✯` (Exceptions). `✯`
  matches Skyblocker DungeonGlowAdder.java, and `Spawned by:` matches Feesh DeployablesTimer.kt.
  These only keep things drawn; they never hide anything, so a wrong entry costs FPS and does not
  hide information.
- Performance island rules take raw Mod API modes and ids (`mining_3` mapped to `dwarven_mines`,
  `hub`, `dungeon_hub`, `crimson_isle`, `dungeon`, `kuudra`, `garden`, `dynamic`, `rift`, and so on).
  These match the Mod API names.

## Still UNVERIFIED (playtest steps)

| Key | Feature | Step |
| --- | --- | --- |
| `garden.visitor.missing` | Visitor offer (missing item marker) | On the Garden, open a visitor whose items you don't have, hover Accept Offer, and record whether each required line has a `✖` or `(Missing)` marker |
| `menu.garden.plot_ready` | Plot costs | With enough compost for a locked plot whose Garden Level requirement is met, open Desk > Configure Plots and record that plot's last lore line |
| `menu.garden.plot_cost_item` (`Compost xN`), `menu.garden.plot_requirement` (`✖`), `menu.garden.plot_short` (Bundles wording) | Plot costs | In Configure Plots, record the cheapest locked plot and a plot whose level requirement is above yours |
| `tab.garden.milestone` (live form) | Crop milestones from the tab | Turn on the Crop Milestones tab widget (/tab), farm, and record it; only SkyHanni's strings back it now |
| `menu.garden.composter_upgrade*` (menu itself) | Composter cost and upgrades | Open the Composter, then Composter Upgrades, while recording; no capture has these menus |
| `lore.garden.greenhouse_*` | Greenhouse | Open Crop Diagnostics on a Greenhouse crop (growing, then harvestable, then dry) while recording |
| `menu.garden.feast*` | Harvest Feast | During a Feast, open Ted's menu and All Crops while recording; check whether melon shows as `Melon Slice` |

## Live risks unit tests can't catch

- Held and inventory item lore reaches features through `GameTexts.plain()` without cleaning, so
  private-use icons stay in, while menu lore is cleaned. Patterns must accept both forms; this is
  what broke the vacuum read.
- Contest alerts are Garden-only (`islands = {"garden"}`), but the Jacob's Contest widget also
  shows in the Hub and on the Farming Islands (Skyblocker JacobsContestWidget.java).
- During an active contest the widget has lines with no reference example. Any line without a
  colon is read as a crop name, so a stray line could appear in the crop list while the contest
  runs.
- The visitor offer reader does not check slots: any Garden menu item with an `Items Required:`
  line is read as an offer (SkyHanni uses slot 29).
- SkyHanni's VisitorApiTest shows `Offers Accepted: ` with no number. Our pattern then reads
  nothing, so the first-offer count for that visitor is missing.
- VisitorMarks uses a fixed barn box; a barn skin that moves the desks may break the marks.
- Plot names can be custom (`Plot - CLEARED` was seen live). PlotGrid uses slot cells, but the
  sidebar and area matches use the name.
- The pest trail particle (`minecraft:angry_villager`) and `FLOOR_Y = 66` are not in any capture.
- SprayTable and PestBait call Moondew for Lunar Moth "unconfirmed". SkyHanni PestType.kt lists
  Moondew as its spray, so that label can be dropped.
- Damage numbers that carry `✯` are always kept by the performance name-tag rule (Skyblocker
  CompactDamage shows `✯` in damage tags). This costs some FPS savings and has no effect on
  correctness.

## Branch and tests

Branch `claude/audit2-garden-perf`. Test command:
`./gradlew :features:garden:test :features:performance:test -PskipPlatform --no-daemon` with the
Java 25 JDK. Result: garden 327 tests and performance 30 tests, all passed, none skipped.
