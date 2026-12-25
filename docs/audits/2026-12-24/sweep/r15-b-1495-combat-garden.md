# PR 1495: combat, dungeons, garden, fishing, foraging

Scope: `git diff 416af89e3 HEAD` for the five modules and their data, compared with the guides in `docs/game/guides`.

| Where | What was wrong | Now |
| --- | --- | --- |
| `garden.contest` | With "medal" set, a warp to the Garden shortly before a contest warned of any contest, also when every medal was won: the tab list is read before the profile id, and the medals come with the id | The contest waits for the profile id, then it is judged once |

## Checked, nothing to fix

- `bestiary.csv`: built again from NotEnoughUpdates-REPO at the named commit with our tool, identical; the licence there is MIT. Brackets, milestones, Codex and Grandma Wolf steps match the guide.
- `BestiaryMemory`: old saves without "tiers" load, and an older number of tiers than the milestone is shown as "~".
- `FortuneBook`: saves with the old "chance" (-1, or without its label) load; the default table with the shift gives the recorded row of 118%.
- `DragonWeight.eyesFor`: every cell of the guide's table comes out. The altar card ends with the dragon, on leaving the Nest and when the eyes go.
- `MilestoneTargets`, `TurboCrop`, Pomtair's place and reputation, Peace Treaty, 30 sea creatures on Galatea: as the guides say.
- `shards.tsv`: eight shards looked up in the item texts, "open" right for each. Not all 34.

## Open

- `foraging.hunting_box` still says "Ready to level" for a shard whose Hunting level is missing, while `foraging.attributes` now says "Needs Hunting N". `BoxBook.Row.ready` does not ask `ShardCatalog.Shard.hunting`. Older than this pull request.
- `foraging.contest`: "Daily bonus: Open" counts results the mod saw. Contests played with the mod or the feature off are not known, so after a day of that it can be wrong.
- Bat and Enderman stand on two Bestiary pages and memory holds one entry, so the plan knows only the page opened last. A limit read on the island ("Capped at Tier V") stays when the page in The End names none. Older than this pull request.
