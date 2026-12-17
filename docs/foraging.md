# Foraging

| Feature | Islands | What appears |
| --- | --- | --- |
| [Tree progress](#tree-progress-303) (`foraging.tree_progress`) | Galatea (`foraging_2`), Torrhus Canyon (`foraging_3`) | Progress, speed, estimated time left, shared cuts and completion alerts |

## Tree progress (303)

The card follows the nearest tree whose second line names you or lists a player count.
A count suggests a shared cut but cannot prove you took part. The lines must be within
half a block horizontally and 2.5 blocks vertically. Turn on `any_tree` to fall back to
an unpaired tree within eight blocks. Its bar uses the warning colour.

Speed and time left use up to ten seconds of readings. They need at least a second of
progress and disappear when readings stay flat for a second. With `axe_only` on, the card
stays visible for five seconds after first sight or a progress change even if you switch
items. Turn on `compact` to keep just progress and the meter while cutting.

The bar turns green at `almost_percent` (90 by default, adjustable from 50 to 99).
Enable `almost_sound` for one ping per tree. A Tree Gift or TIMBER message confirms a fell.
A tag disappearing at 90% or higher within 12 blocks also counts. Below that, walking away
clears the card silently. Chat can still confirm that cut within five seconds of its last
reading. The disappearance threshold stays at 90 even if you adjust the ping.

A fell shows a three-second result card, a two-second title and a level-up sound. Switch
`title` and `sound` off independently. The time and personal best run from first sight,
so joining halfway can give a shorter time. A gift header counts immediately even without
a tag. The gift event waits up to two seconds for your share and a missing type, then
uses `unknown` if necessary. A gift within five seconds of a tag or TIMBER fell confirms
it unless another cut is active. A late share can update the card without firing another event.

### Values and rules

All names below start with `foraging.`.

| Names | Meaning |
| --- | --- |
| `tree_type`, `tree_percent`, `tree_own`, `tree_cutters` | Lowercase type, whole percentage, cutter match and number of cutters (0 if unknown) |
| `tree_percent_per_second`, `tree_seconds_left` | Measured speed and estimated remaining seconds when available |
| `tree_share` | Your last reported percentage for ten seconds |
| `trees_felled_session`, `trees_per_hour`, `tree_last_seconds` | Session count, rate per active hour after one active minute and last measured duration |
| `tree_started`, `tree_almost` | Triggers with `type` and `percent` |
| `tree_felled` | Trigger with `type`, `how` (`tag`, `gift`, `timber`), and `seconds` and `share` when known |

Tracker `foraging_trees` keeps `felled`, `felled_<type>` and the fastest measured
`best_seconds_<type>` per profile. Live readings clear on island changes. Session
counts survive island travel and are published again on returning.

## Not done yet

All [five patterns](game-state.md#foraging-trees-303) are **unverified**. Record two Fig
cuts and one Mangrove cut, including a shared cut and a walk-away. Also capture Helix in
Torrhus Canyon. Check plain names, cutter wording and offset, other players' tags within
48 blocks, whether 100% lingers or disappears, gift spacing and separators, whether a
10% share is required, and exact TIMBER wording.

Sweep details, wrong-style warnings, Tree Gift loot, logs and Foraging XP rates are separate work.
