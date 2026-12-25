# PR 1441 (batch 3): everyday, items and performance

Read: everything the batch adds or changes in `features/everyday`, `features/items` and `features/performance`.
It changes nothing in `features/garden` and `features/social`.

| Where | What was wrong | Now |
| --- | --- | --- |
| `Earnings` | Fishing counted before bait and other costs, while its own card and the other activities count after costs. | The costs come off. |
| `BingoMinions` | After a warp the inventory arrives before the profile id, and the id threw it away: the minion to craft was gone until the inventory changed. | Only a profile that goes away takes the inventory along. |
| `BingoMinions` | Crafted Minions was read again only when the total changed. The total is the same on every page, so minions on page 2 and later were still offered as new. | Every page is read. |

Each has a test that failed before.

## Checked, nothing to fix

Skill goals, Bingo card, reminders, Community Shop upgrades, Cake Counter, Advent Calendar, Derpy warning, PC clock check, level-ups in one line,
shards in the pickup log, profit periods, book routes, bulk sale check, `/last`, hunting tools in the storage search, minion payback, Museum resale, air fog.

## Needs a live check

- Huntaxe menu: its whole title and what it holds are unproven, so the storage search may miss the absorbed weapon.
- Bingo card: rows, columns, diagonal and community tiers rest on the wiki alone.
