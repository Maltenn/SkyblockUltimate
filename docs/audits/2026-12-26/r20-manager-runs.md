# Review of PRs 1530, 1534, 1535 and 1538

| Where | What was wrong | Now |
| --- | --- | --- |
| Trade value (#1534) | While a player put their last offer back into a reopened trade, taking an expensive item out again gave no alert. | "Their offer dropped by" comes there too. Only a switch, which has its own alert, replaces it. |
| Hollows lobby age (#1535) | Seen as old earlier, then left and entered again in its last ten minutes: the closing line was marked as shown but never shown. | It is shown once. |
| Nucleus run list (#1538) | After a reset of the Hollows map, a robot part, key or egg handed in was forgotten at the next warp and listed under **Still to bring** again. | The reset forgets places and walked map, not hand-ins. |

## Checked, nothing to fix

- **Time fee (#1530) against [trading.md](../../game/guides/trading.md):** 20, 45, 100, 350 and 1,200 coins for 1, 6, 12, 24 and 48 hours, 200 per hour
  minus 12,000 from 84 hours to 14 days, and "unknown" between (3 days included). The listing steps at 10M and 100M and the 1% collect tax agree as well.
- Gem removal fees and the Grinder's place against item-upgrades.md, Museum milestones against museum.md, add-on limits (15 and 20) against enchanting.md.
- Panel, storage page and price caches: a new screen always asks the panels again.

## Open

- **King's Scent** ends after 20 minutes or in water, but the list keeps "Goblin Egg used" for that lobby. docs/mining.md says so on purpose; whether
  the tab list always shows the scent needs a recording.
- **Jungle Key:** any drop in the key count inside the Temple counts as used, also moving it with the cursor or throwing it away. Documented, needs a live check.
- Days, singular and mixed times on the Duration clock are still assumed, only "6 Hours" and "+45 coins" were seen live.
