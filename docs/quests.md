# Quests and island chapters (`world.quests`)

`/sbu quests`, or the key "Open the quests" in Controls: Hypixel's own Quest Log and the chapters of seven islands (`/chapters`). Pick one
and a small card shows the step to do now, with the way there. Issue #1687. Nothing shows until something is followed.

| Island | Chapters | Tasks |
| --- | --- | --- |
| Golemforge (Gold Mine) | 3 | 19 |
| Deep Caverns | 4 | 20 |
| Fishing Outpost (Hub) | 3 | 9 |
| Backwater Bayou | 7 | 38 |
| Lotus Atoll | 7 | 47 |
| Moonglade Marsh (Galatea) | 7 | 69 |
| Torrhus Canyon | 7 | 65 |

## Following

- **List:** the step to do now, the seven islands with how far you are, the quests of your Quest Log, and other quests with who gives them.
  Words search all 267 tasks and 50 quests. A press on a task does that one next.
- **Card:** the chapter with "5/6", the task, how far its place is, and one short line on how. On another
  island it begins with where to go and the warp. One line shows, the details key shows them all.
- **Way:** a marker and one guide line (rank `STARTED`), gone once you were there. Never on the Alpha network.
- **What is done** comes from the game's own menus, whenever you open them: `/chapters` (the sum), an island's page (each chapter), a chapter's page
  (which tasks) and `/quests` (the steps). While only a number is known, the step is to open the page that says more. Nothing is guessed.
- **Ticked off live** (`world.quests.auto`, on): an NPC spoke, an area or island was entered, a collection rose, a sea creature or shard was caught,
  an item is held or a set worn. Only on islands whose menu was read once. The rest is yours to tick: `/sbu quests next`.
- When the page of a chapter does not say which tasks are done, its tasks become the steps one by one: `next` ticks one off, `skip` shows another. Both
  words also do that before the page was opened.
- A quest whose giver was asked and that is not in the whole Quest Log ends with "not in your Quest Log": it was finished long ago or cannot begin yet.
- What can be done anywhere, such as a craft, never sends the player to the island.
- When a menu knows of fewer done tasks than we do, the menu is right and our ticks of that chapter go.
- A quest that was in the Quest Log and is not any more is done. When the sidebar had the step we show and goes on, the card asks for `/quests`.
- "OBJECTIVE COMPLETE" in chat names its quest and steps only in the text under the mouse; from there the card goes on by itself. When all steps have
  a tick, the card asks for `/quests`, which says whether the quest is over. The ✔ or ✖ decides, never the count: a done step can read "(0/512)".
- `/sbu quests <name>`, `next`, `skip` (another task first), `stop`. Progress is kept per profile. The mod never clicks, warps or types for you.

Values: `world.quests_name`, `world.quests_step`, `world.quests_done`, `world.quests_total`, absent while nothing is followed. Triggers:
`world.quests_step_began` (`quest`, `step`) and `world.quests_finished` (`quest`).

## For other modules: `skyblock.chapters`

`SkyblockValues.CHAPTERS` holds a `ChapterProgress` (experimental): every task and quest with its id, `DONE`, `OPEN` or `UNKNOWN`, and for a done one how we
know: `LIVE` (it just happened), `FOUND` (a menu or a held item says so, whenever that was) or `HAND` (only the player says so). `UNKNOWN` is
not open: the first look at a menu is no news. Absent before the profile is known and while the feature is off.

**Ids never change**, because progress is saved under them: `QuestCatalogTest` compares them with `quest_ids.txt`. A new task gets a new line there.

## Data

In `features/world/src/main/resources/data/world/`: `chapters.tsv`, `quests.tsv` and `chapter_catches.tsv` (the same lines as fishing's table;
`ChapterCatchesTest`). Task and quest names are the game's. Hints are our own words, at most 42 letters. Places are names of `area_places.csv`.
Facts were compared with both wikis on 2026-12-30.

A task without a goal is ticked by hand or by the menu: "Catch Verdant Shards" does not say how many, and a Golemheart can be bought.

## Not checked live

The menu Chapters, an island's page and the Quest Log are proven by the live recording of 2026-12-14, the Quest Log again and "OBJECTIVE COMPLETE" by one of 2026-12-30. **The page of a single chapter and the page
Completed Quests were never recorded.** A chapter's page is known by the names of its tasks, a done one by a lime icon or words such as CLAIMED. When no
task on it reads as done although the game counts some, the page is left alone and the player ticks by hand. Playtest step `quests`.
