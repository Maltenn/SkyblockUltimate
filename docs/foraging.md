# Foraging

| Feature | Islands | What appears |
| --- | --- | --- |
| [Tree progress](#tree-progress-303) (`foraging.tree_progress`) | Galatea (`foraging_2`), Torrhus Canyon (`foraging_3`) | Progress, speed, estimated time left, shared cuts and completion alerts |
| [Wood](#wood-and-foraging-rates-323) (`foraging.wood_rate`) | Hub, The Park, private island, Galatea and Torrhus Canyon (including both raw modes) | Logs by wood, live and active rates, coins, Foraging XP and goal ETA |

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

## Wood and foraging rates (323)

The first inventory reading on each island or profile sets a baseline. Later readings
add up all stacks of each wood before comparing them. One enchanted log counts as
160 logs, so going from 159 Fig to one enchanted Fig and five regular Fig adds six.
Selling or dropping logs lowers the baseline without subtracting from your session.

By default a rise counts within 15 seconds of Foraging XP, while Tree progress reports
a tree, or while holding an axe (`axe_guard`). Set `guard_seconds` to zero to count
every rise. These clues cannot distinguish chopping from a trade or storage withdrawal
during the same interval. With `count_sacks` on, a sack summary can arrive up to
30 seconds after a chopping signal. We net signed hover rows per wood and count
positive changes at arrival. Items hidden by “and N other items” are missed.

The Wood card shows the top three woods by session (`hud_rows`, 0–9). The live rate
scales the last `live_seconds` (60) to an hour. After `pause_seconds` (20) without
a gain the card shows Paused and uses active rates. Each wood falls back independently.
With `axe_only` on, the paused card hides when you put the axe away. Switch `coins`
and `xp` off to hide those rows. `price_source` selects instant Bazaar sale
(`insta_sell`), Bazaar order (`sell_order`) or `npc`. Missing Bazaar prices fall
back to NPC. Only priced woods contribute, at current base-log prices.

Use `/sbu tracker reset foraging_wood` to restart. The tracker keeps `logs`,
`logs_<type>` and `xp` across island trips. Active rates need one active minute
and exclude gaps over three minutes. The separate tree tracker has its own reset.
Set `goal` for `goal_type` (default `all`) and `milestone_every` for per-wood
milestones. Both default to zero (off). Enable `milestone_chat` for local messages.

### Values and rules

Prefix each name with `foraging.`. Types are `oak`, `spruce`, `birch`, `jungle`,
`acacia`, `dark_oak`, `fig`, `mangrove` and provisionally `helix`.

| Names | Meaning |
| --- | --- |
| `wood_type`, `logs_session`, `logs_per_hour` | Last wood, total logs and active hourly rate |
| `logs_per_hour_live`, `wood_paused` | Recent rate (empty when paused) and pause flag for an existing session |
| `logs_session_<type>`, `logs_per_hour_<type>`, `logs_per_hour_live_<type>` | Total, active rate and live rate for one wood |
| `wood_coins_per_hour`, `wood_price_source` | Estimated hourly value when priced and selected source |
| `xp_session`, `xp_per_hour`, `xp_per_log` | Foraging XP only, active rate and session average when both counts are positive |
| `logs_per_tree` | Fig, Mangrove and Helix logs divided by Tree progress session fells when both are positive |
| `wood_goal_seconds` | Seconds remaining at the chosen active rate while a goal is pending and measurable |
| `logs_gained` | Trigger batched by type for one second with `type`, `count`, latest `source` (`inventory` or `sacks`) and per-wood `session` |
| `wood_milestone` | Trigger for each crossed multiple with `type` and `session` |
| `wood_goal` | Trigger on crossing with target `type`, `session` and active `seconds` |
| `wood_paused` | Trigger once per pause after one active minute with `logs_per_hour` and `session` |

## Not done yet

All [five patterns](game-state.md#foraging-trees-303) are **unverified**. Record two Fig
cuts and one Mangrove cut, including a shared cut and a walk-away. Also capture Helix in
Torrhus Canyon. Check plain names, cutter wording and offset, other players' tags within
48 blocks, whether 100% lingers or disappears, gift spacing and separators, whether a
10% share is required, and exact TIMBER wording.

Wood inputs are **unverified**. Record every regular and enchanted inventory ID and
price key, especially classic variants such as `LOG:1`, `FIG_LOG`, `MANGROVE_LOG`
and whether Helix drops `HELIX_LOG`. Confirm the 160 ratio for Fig and Mangrove.
Capture sack names (Fig Log, Oak Log or Oak Wood), delivery to sacks versus inventory
on Galatea, summary intervals and the row limit before “and N other items”.
Check action-bar Foraging XP per log in The Park and Galatea and how Tree Gift XP
appears. Gift logs entering inventory during chopping count today. Check whether
they do and whether to separate them. Sweep details, wrong-style warnings and
dedicated Tree Gift loot tracking remain open.
