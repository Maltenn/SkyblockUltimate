# Round 7: garden, world, domain and platform (rounds 14 and 15 of the rival gaps)

Checked: the text read by `git diff 27534c272 bec76272e` in garden, world, performance, domain, core and platform. 2 faults fixed,
4 labels raised to OBSERVED, 2 rows still unproven.

## Fixed

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `CompletionLearner`, `/call` | Every named button of the phone was a contact unless it stood in a guessed list. "Abiphone Minigames" did not, so it was offered as an own contact | live recording 2026-12-17: all 15 contacts have the lore line `Left-click to call!`, no button has it | `autocomplete.control` (guessed) is gone, `autocomplete.callable` asks for that line |
| `SpadeGuesser`, "no spade particles" | Casts next to a burrow that is already known draw no trail. They were counted, so the hint blamed the particle setting | SkyHanni `DianaFixChat.kt` | Silent casts count only while no guess, waiting trail or known burrow exists |

## Labels

- `autocomplete.warp`, `autocomplete.lock`: OBSERVED, live recording 2026-12-14 (`/warp moonglade`, `Click to warp!`,
  `Right-Click to warp!`, `Warp not unlocked!`). The other lock words are still guesses.
- Farming tool ids (`FarmingRate`): SkyHanni `CropType.kt`. Sprayonator ids and minutes (`SprayTable`): SkyHanni `SprayonatorType.kt`.

## Confirmed

- Lynx: SBO `LynxHighlight.kt` (angry villager particle, cat, Hub). `/pq extreme`: SkyHanni `HypixelCommands.kt`, Skysoft
  `DianaParticleQuality.kt`.
- `contacts.tsv`: all 15 recorded contacts are in it, the MIT notice is beside it, and Skyblocker `CallAutocomplete.java` builds its call
  names from the same file. NotEnoughUpdates-REPO is not in `sources/`: its rows and commit were not compared.
- `RecipeCommand`: SkyHanni `ViewRecipeCommand.kt`. `WarpCatalog`: the recorded Fast Travel menu.
- `WaypointReader`: field names of Skyblocker (`NamedWaypoint.java`, `WaypointGroup.java`), Skytils and Coleweight.
- Farming Toolkit (SkyHanni `GardenApi.kt`), DNA Analyzer slots (`DnaAnalyzerSolver.kt`), visitor times (`GardenVisitorTimer.kt`), contest
  gain (`FarmingPersonalBestGain.kt`), Mooshroom Cow (`GardenCropMilestoneDisplay.kt`).
- Crop Milestones: the totals in `milestones.csv` equal every recorded maximum.
- `ComposterAway`, `ComposterQuote`, `CropCoins`, `ContestEnd` and `CowMilestone` read no new game text.
- `VerminMarks` changed only its marker look.

## Rows of unproven.tsv

Two new rows, none to drop or replace.

## For others

- The game's own Crop Milestones lore already shows the progress to tier 46; our line there adds only the time.
- SkyHanni counts the sunflower hoe as Moonflower by the time of day, ours is always Sunflower.
