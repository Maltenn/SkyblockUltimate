# Round 11, part B: PR 1479 (looks) and PR 1478 (text), combat, dungeons and fishing

Read: every changed line of main code in `features/combat`, `features/dungeons` and `features/fishing` of both branches,
and the code around it where a value, status or tone changed its meaning.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `fishing.lootshare` card | "Your damage 40%" showed the creature's remaining health; a fresh creature read "Your damage 100%". The changed test expected the wrong word | "Health 40%" |
| `dungeons.teleport_maze` card | It asked for the state "Done", the state is "done": after the last jump it said "Reading the pads" until the tab list caught up | "Solved" |
| `fishing.rare_highlight` card | Only the amber tone held it up. Without that tone your own legendary creature left the card after 10 seconds and came back for its last minute | Your own creature, mythic too, keeps the card up while it lives; another player's still shows for a moment |
| `combat.crimson_minibosses` card | "Probably alive" became amber, and an amber card never rests. Without a sighting that state has no end | White, so the card rests |

Each has a test that fails without the fix.

## Open, not changed

- `Quiz`: the card looks for the words "waiting", "unknown" and "unsure", but gets "Waiting", "Not known" and "Not sure". So it says
  "Waiting" instead of nothing and "Not known" instead of "Answer not known". Not wrong for the player; which words are meant is a decision.
- `KuudraProfitCard`: with "coins only" key cost (always on Ironman) the note "coins only" is gone and a "~" stands there,
  also when the price was read from your own shop. The number is right.

## Checked, nothing to fix

- Numbers through `ShortNumber` with the real minus sign: nothing in these modules reads the text back expecting "-".
- `FishingAreas` splits the drop row at " · ": the row always has one.
- Pearl aim: up and down match the sign of the pitch. Meters without a tone are never white.
- PR 1478: the three-scroll rule of Etherwarp, the Croesus date line, the crystal subtitle and the wider death line match whole lines.

## Not covered

- The named references of PR 1478 were not opened: that each proof is real was not checked.
- Test changes were read only where a fix touched them. Nothing was run in the game.
- Saved HUD positions, packing, clicks and share codes live in `core` and `platform`, outside this part.
