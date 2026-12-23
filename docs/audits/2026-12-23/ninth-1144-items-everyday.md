# Ninth pass: PR 1144, items, everyday, foraging and Low air

Scope: `foraging.contest`, `foraging.fusion_quiet`, `foraging.tree_quiet`, `foraging.coupons` (#1124), `items.guardian_check`
and `items.npc_limit` (#1133), stash folding and `everyday.hub_selector` (#1134), `fishing.air` (#1137), and the chat fold and
sound level code they use in `api`, `core` and `platform`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `fishing.air` | On by default, it switches off the fixed warning of Extra Stats, which was a title and a sound (also on by default). What was left for someone about to drown was one bell and a small line in the fishing tracker's place. | The warning is a title ("Air 4s") with the bell and the line. Still once per dive. |
| `foraging.coupons` | The best reward got the green slot mark even when buying it loses coins, while the card showed the same reward in red. | No mark when the best reward makes no profit. The values and the card are unchanged. |

## Checked, nothing to fix

- **NPC limit:** the day turns at 00:00 UTC, as in SkyHanni (`NpcDayLimitTracker.kt`, "midnight GMT"), while playing, across a
  warp and on the next load. Buybacks before the profile id arrives, profile switches, a damaged save and the once-a-day warning hold.
- **Stash folding:** the five lines stay in chat until the last one arrives. The fold needs the same message objects at the top of
  chat, so a line in between, a warp, another mod's change or a missing link leaves everything visible. There is no timeout
  because nothing is ever held back. The summary carries the server's own click and hover.
- **Contest results:** same approach; signed, clickable or interleaved lines are left alone, the originals are in the hover, and
  the tracker reads the original facts, not the shown text. Rewards match Feesh `StarlynContests.kt`. Scores are kept per profile and sister.
- **Guardian reminder:** once per session until a Guardian was seen on the profile, also across warps.
- **Hub Selector:** counts, both tints and overlapping limits.
- **Quiet sounds:** off by default, closed on disable, recalculated on an island change, relative sounds untouched.
- **Air:** negative air cannot reach the feature, `PlayerVitals` clamps it.

## Needs a live check or a decision

- **Sidebar contest timer** (`sidebar.foraging.contest`) is marked OBSERVED from SkyHanni `ScoreboardPattern.kt`. That file is not in the
  local copy in `sources/`, so the text could not be checked again. If it is wrong the contest card never shows; results still work.
- **Stash block:** SkyHanni proves the three text lines, not the exact position of the blank lines. With another layout the fold does
  nothing. Playtest step `stash_summary`.
- **Stash repeats:** a warp forgets the last count, so an unchanged reminder shows again on each island. That is documented and is
  SkyHanni's default too ("Once Per World").
- **Low air after a short breath:** the title and bell come back only after refilling to 80%. A short gasp and a second dive show only
  the line. Documented; worth a decision.
- **Coupon mark below the sale price:** a profitable best reward is marked green even when selling the coupons pays more. The docs
  describe the mark as "best priced reward", so it stays.
- **No pet out:** the Guardian reminder is silent then, because "no pet" and "not read yet" look the same to it.
