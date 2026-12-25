# PR 1494: combat, items, fishing, mining, world

Read on 2026-12-25 at `c4aa1e6c2`. Each fix has a test that failed before.

| Where | What was wrong | Now |
| --- | --- | --- |
| Recipe book, "Can craft now" | Back to an earlier list, after the button had made a new one (Forge, parts, ready), threw an exception while drawing: the rows of the old list were gone | The list is made again when its rows changed |
| Fishing profit, new "count" switches (and the older "leave out") | A kind left out still marked the profit as missing a price on NPC-only profiles, and taking such an item out of a sack lowered the profit it was never in | Left out means no price mark and nothing to take back. The same for what came while the trackers were paused |
| Slayer profit | Loot picked up while the trackers were paused was not counted, but a later "-30" from the sacks took it off all the same, below zero | Remembered only when counted |

## Checked, nothing to fix

Chat, sack and inventory telling one slayer drop in any order; partial stacks; `/gfs` before or after the drop; a warp and another
profile in between; trades (a menu, so no pickup). NPC shops: stack buys, two clicks before the first line, failed buys, the
Shop Trading Options menu, late profile id, damaged saves. Chocolate place, Dojo quest marks, storage tag marks, Forge steps,
barn chest, breaking pace.

## Open, small

- Slayer: a `-N` row in the sack message also takes back loot from the inventory when the items left the sack through a menu or
  Supercraft. It needs inventory loot of the same item in the same minute, so a full sack.
- Slayer: `sack_window_seconds` below 30 can close a quest before the sack message that takes a `/gfs` stack back.
- Slayer: loot lost from the inventory (thrown, compacted, arrow poison shot) hides the same amount picked up within 15 seconds.
- NPC shops: a shift click is not seen by `MenuClick`, so a purchase made only that way says "cost not read".
