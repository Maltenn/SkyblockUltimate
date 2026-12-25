# Game text audit: dungeons, first half (2026-12-24)

Rule 14 check of the text read by Quiz, class milestones, F3 Guardians, the chest reveal and rewards, Goldor tasks, the
map, rooms, relics, M7 dragons and the clean view. None of our recordings holds an example of these lines, so the
proof is a reference mod that reads the same text live. Method: reading and comparing; nothing was played.

| | Count |
| --- | --- |
| Patterns listed and checked | 89 |
| Read by a named reference | 86 |
| Regex changed | 1 |
| Label corrected to UNVERIFIED | 1, plus parts of 3 others |
| Without a proof as a whole | 3 |
| Hidden reads found / moved into a pattern | 1 (in two files) / 1 |

No pattern was found that is certainly dead live. 17 open checks remain, most of them parts of a pattern that has a
reference: a second wording, a value above zero, an id or a colour.

## Fixes

| Where | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `chat.dungeon.class_milestone` | A time not written as `1m 7s` after "so far!" lost the whole milestone | SkyHanni `DungeonMilestonesDisplay.kt` takes any text there | Any ending counts; the time is read when it has the known form |
| `ChestProfitReader`, `ChestReveal` | "Reroll Shard" was compared in the code, out of reach of a data fix | SkyHanni `InstanceChestProfit.kt` | Pattern `menu.chest_profit.reroll_shard`, OBSERVED |
| `QuizData` | Many question examples were invented, so the tests proved little | Skyblocker `Trivia.java`, Odin `quiz-answers.json` | The real questions; a test runs 31 cases with a right and a wrong answer for each |
| `QuizData` vote, done, failed, statue | Label only: all wordings said OBSERVED | Skyblocker `Trivia.java`, Odin `QuizSolver.kt`, `PuzzleSolvers.kt` | Comment names the wordings without a reference |
| `sidebar.dungeon.f3_guardian` and the four kinds in `mob.dungeon.f3_guardian` | Label only: the named SkyHanni file is not in our copy (10.0) | Not found in any source we have | UNVERIFIED |
| `JOURNAL_ENTRY` in `CleanupPlan` | Label only: SkyHanni knows the page by its name, not by an id | SkyHanni `DungeonHideItems.kt` | UNVERIFIED |

## Without a proof

- Quiz: the Gold Mine question and its answer, the older counts, the real spiders and dragons in the two "which is not" questions.
- Class milestones: the Healer line, "this run!", tab values above zero, the wiki's amounts per step.
- The Professor: the four Guardian kinds and their sidebar lines. If the names differ, the card stays empty.

## Checked against a reference, not live

Goldor terminals and their tags, Target Practice and Lights On blocks, Spirit Bear lamps, M7 dragon flames, relic ids and
cauldrons, map colours (the Fairy door colour is in Odin only) and rare reward lines.

## Logic faults for others (not changed)

- Quiz: a question pattern looks for a loose phrase, so another line with the same words can set the question for a moment
  while a round waits. The real question replaces it.
- `ChestProfitReader.open` shows nothing for a chest without a "Reroll Chest" button.
- `ChestProfitLedger` has no "Shiny" item names (Skyblocker `CroesusProfit.java` has them), so such a drop may show as unknown.
