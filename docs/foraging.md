# Foraging

Tree progress, Critters, Queen Ant and Safari keep text readings from the current and
previous scans. A pattern change invalidates the readings. Each scan still checks live
positions, IDs and filters. See [foraging costs](own-cost.md#foraging-results-windows-jdk-25-2026-12-22)
for the measurements and workloads.

| Feature | Islands | What appears |
| --- | --- | --- |
| [Park access quests](#park-access-quests-foragingquests) (`foraging.quests`) | Hub and The Park | Current gate, NPC, logs held and objective |
| [Tree progress](#tree-progress-303) (`foraging.tree_progress`) | Galatea (`foraging_2`), Torrhus Canyon (`foraging_3`) | Progress, speed, estimated time left, shared cuts and completion alerts |
| [Clean tree view](#clean-tree-view-foragingclean_trees) (`foraging.clean_trees`) | Galatea and Torrhus Canyon | Clears floating debris from the next cut |
| [Tree timers and next tree](#tree-timers-and-next-tree-foragingtree_regrow) (`foraging.tree_regrow`) | Galatea and Torrhus Canyon | When a cut tree is back, and the way to the next one |
| [Wood](#wood-and-foraging-rates-323) (`foraging.wood_rate`) | Hub, The Park, private island, Galatea and Torrhus Canyon (including both raw modes) | Logs by wood, live and active rates, coins, Foraging XP and goal ETA |
| [Heart of the Forest](#heart-of-the-forest-341) (`foraging.hotf`) | Any island | Perk levels, states, tokens, upgrade costs and affordable upgrades |
| [Lottery](#lottery) (`foraging.lottery`) | All islands | Lottery on Sweep and Beekeeper on Honeyhives |
| [Sweep](#sweep-349) (`foraging.sweep`) | Hub, The Park, Galatea, Torrhus Canyon (including both raw modes), Garden and private island | Expected logs, next log, penalties, session and perk |
| [Moonglade Beacon](#moonglade-beacon-361) (`foraging.beacon`) | Galatea including raw mode `foraging_2` | Live dial guidance, cooldown and ready cue |
| [Lasso](#lasso-374) (`foraging.lasso`) | Galatea and Torrhus Canyon including `foraging_2` and `foraging_3` | Target, progress to REEL, time left and catches |
| [Shards](#shards-384) (`foraging.shards`) | All SkyBlock islands | Shards by source, rates, value and lifetime counts |
| [Critters · Lotum](#lotum-frogs) | Lotus Atoll (`lotus_atoll`) | Named frogs, line to the last hit or nearest frog, shard counts |
| [Critters](#critters-395) (`foraging.critters`) | Galatea and Torrhus Canyon including `foraging_2` and `foraging_3` | Local critter marks, learned spots, catches |
| [Shulker colours](#shulker-colours-foragingshulker_colors) (`foraging.shulker_colors`) | Galatea and Torrhus Canyon | Optional vanilla dye per kind |
| [Honeyhives](#honeyhives-589) (`foraging.honeyhive`) | Torrhus Canyon (`foraging_3`) and optional reminders anywhere | Learned hives, per-hive refill timers, ready reminders, Queen Bee and Beekeeper |
| [Queen Ant](#queen-ant-611-foragingqueen_ant) (`foraging.queen_ant`) | Torrhus Canyon | Spawn alert, direction and session counts |
| [Desert Temple](#desert-temple-foragingdesert_temple) (`foraging.desert_temple`) | Torrhus Canyon (`foraging_3`), Desert Temple and Torrhus Springs | Button order with the next button, statue directions |
| [Forest Temple terracotta](#forest-temple-terracotta-foragingterracotta) (`foraging.terracotta`) | Galatea (`foraging_2`), Forest Temple | Turns remaining on each wrong floor block |
| [Phantom sounds](#phantom-sounds-621-foragingphantoms) (`foraging.phantoms`) | Galatea and Critter Safari | Quiet flaps and repeated cries |
| [Capsules](#critter-capsules-foragingcapsule) (`foraging.capsule`) | Critter Safari (`safari`) | Target, time to the result, reappear marker and catch record |
| [Safari visits](#safari-visits-foragingsafari_runs) (`foraging.safari_runs`) | All SkyBlock islands | What each Safari visit brought, `/sbu safari` |
| [Huntrap guard](#huntrap-guard-598) (`foraging.huntrap_guard`) | All SkyBlock islands | Chat warning before clicking an empty trap |
| [Invisibug](#invisibug-395) (`foraging.invisibug`) | Galatea including `foraging_2` | Sparkle trail marks (off by default) |
| [Hunting Box](#hunting-box-406) (`foraging.hunting_box`) | All SkyBlock islands | Whole-box value, surplus list, ready attributes and shard details |
| [Shard fusion](#shard-fusion-foragingfusion) (`foraging.fusion`) | All SkyBlock islands | Learned input counts, output progress, profit, repeats and fusion log |
| [Shard goals](#shard-goals-foragingshard_goals) (`foraging.shard_goals`) | All SkyBlock islands | Shards you picked, what is missing, what it costs and who drops them |
| [Attribute levels](#attribute-levels-foragingattributes) (`foraging.attributes`) | All SkyBlock islands | Levels, box coverage and cheapest upgrades in the Attribute Menu and Bazaar |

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
A tag disappearing at 90% or higher within 12 blocks also counts, but not on a tree that never named you or a
player count (`any_tree`). Below that, walking away
clears the card silently. Chat can still confirm that cut within five seconds of its last
reading. The disappearance threshold stays at 90 even if you adjust the ping.

A fell shows a three-second result card. `title` adds a two-second title and `sound` a level-up
sound, both off by default. The time and personal best run from first sight,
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
and `xp` off to hide those rows. `price_source` defaults to `auto`: instant Bazaar sale,
or NPC where only [NPC prices count](prices.md#item-values-pricesvaluation). `insta_sell`,
`sell_order` and `npc` fix it. Missing Bazaar prices fall back to NPC. Only priced woods
contribute. A log counts as 1/160 of the enchanted log it is sold as, and never less than an NPC pays. With NPC prices `+` marks a total that misses a wood.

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
| `wood_coins_per_hour`, `wood_price_source` | Estimated hourly value when priced, and the source in use (never `auto`) |
| `xp_session`, `xp_per_hour`, `xp_per_log` | Foraging XP only, active rate and session average when both counts are positive |
| `logs_per_tree` | Fig, Mangrove and Helix logs divided by Tree progress session fells when both are positive |
| `wood_goal_seconds` | Seconds remaining at the chosen active rate while a goal is pending and measurable |
| `logs_gained` | Trigger batched by type for one second with `type`, `count`, latest `source` (`inventory` or `sacks`) and per-wood `session` |
| `wood_milestone` | Trigger for each crossed multiple with `type` and `session` |
| `wood_goal` | Trigger on crossing with target `type`, `session` and active `seconds` |
| `wood_paused` | Trigger once per pause after one active minute with `logs_per_hour` and `session` |

## Heart of the Forest (341)

Open `/hotf` anywhere. The Heart shows unused tokens. Perks show level numbers
between zero and the cap, green at max and red when disabled. Locked slots stay
untinted. Missing status stays unknown. Under `foraging.hotf`, `disabled_highlight`,
`panel`, `hover` and `hud` default on. Set `levels` to 1–200 (default 10).

The panel is short: your whispers, up to five cheapest next whisper upgrades across pages
(ties by name) and what a reset gives back. Center of the Forest stays in a reset.
Hover a perk (`hover`) for its details: next level, the next N levels through the cap, to max, spent with
its percentage, and how many levels your funds cover. A row is left out when nothing is known.
A hint says “Estimate” after a single observation and for the tentative Daily Wishes rate.

Lore supplies the cap and replaces the next cost exactly once. Level one normally
uses a token. Sweep uses the cube of target level plus one. Daily Wishes projects
the visible fixed step only, pending confirmation. Center of the Forest costs
nothing, 50,000 and 100,000 Forest Whispers for levels 1 to 3; levels 4 and 5 cost Desert
Whispers. A price in Desert Whispers (perks of Tiers 4 to 8) is shown as the next level only: no line with their balance
is known, so they are in no sum, not among the cheapest and never called affordable. For other power
costs we round log(price) / log(target + 1) to three decimals and require the
floored prediction to match. One observation gives a tentative estimate. A different
level confirms it. Conflicts discard the estimate and show a warning. These estimates
can change when you see more prices.

### Values and rules

All keys below start with `foraging.`. Each profile remembers pages, observed prices
and learned exponents. The latest Heart or tab reading supplies `whispers`. The last
amount and time are saved, but a fresh reading is required for a live balance.

- `hotf_tokens`, `hotf_tokens_spent`, `hotf_tier`, `hotf_ability`, `hotf_perks` (one
  rank and state per line) and `hotf_disabled` (count) describe the tree.
- `hotf_spent_whispers` and `hotf_to_max_whispers` require every contributing rank
  and applicable cost. `hotf_refund` uses observed refunds where available.
  `hotf_cost_mismatch` lists discrepancies or `?` when none were seen.
- `hotf_cheapest`, `hotf_cheapest_cost` and `hotf_affordable` give the cheapest perk,
  its price and how many next upgrades the current whispers cover.
- `hotf_ability_changed` sends `ability` on selection. `hotf_reset` clears the tree.
  `hotf_upgrade_affordable` sends `perk`, `cost` and `whispers` once when covered,
  rearming on a balance drop or change of cheapest perk. Turn on `afford_alert`
  for local chat and a ping (off by default). The card appears below Wood on
  Galatea when an upgrade is affordable.

### Not verified yet

[Heart patterns](game-state.md#heart-of-the-forest-341) use SkyHanni’s menu and reset examples.
Spent totals, tier, disabled state and price lore still need confirmation. Run
`/sbu record`, open `/hotf`, scroll every page, hover the Heart and Reset items,
buy one Sweep level and stand on Galatea for 10 seconds with the tab list open.
Capture zero, mid and max ranks, a locked perk, a toggle on and off, each axe
ability selected, Center, the Cost line and balance drop, reset confirmation chat
and the Forest Whispers widget. Check bare levels, caps and Daily Wishes pricing.

Early Bird trees remaining and XP to the next tier are open: no reference mod reads their text.

## Lottery

Lottery reads both daily Heart of the Forest rolls in chat on any SkyBlock island.
Open `/hotf` to refresh from **Your Current Effect**. A missing heading after switching
trees keeps the last reading. Disabled and locked perks stay hidden. Rolls wait for
the profile ID and persist separately across warps and restarts. Chat in the last
90 seconds before midnight counts for the coming day, even if the menu still shows
the previous effect.

Hold an axe to see Lottery and its countdown on Sweep. Green means the bonus helps
here. Fig and Mangrove apply on Galatea, Helix in Torrhus Canyon and Sweep on both
and in The Park. The stat already includes the bonus. After a missed change the row
says **New day, open /hotf**. Honeyhives shows one Beekeeper hint for refill speed,
faster Critters, extra Honeycomb or a second Critter. Only the original refill
reader changes hive timers.

Under `foraging.lottery.`, `enabled`, `hud` (Sweep row) and `beekeeper` (Honeyhives hint)
default on. Turn on `arrival_line` for a three-second line the first time each SkyBlock
day you reach an island helped by a roll received elsewhere. No sound or banner.
See [customization](customization.md) for values and the change trigger.

### Not verified yet

Needs recording. Live chat confirmed the Lottery header, +10 Sweep and +50 Helix
Fortune. Record Fig and Mangrove, all Beekeeper messages and both menu items including
heading, bullet, wrapping, disabled and locked states. Check roll delivery in dungeons
and the Rift, and whether Sweep helps in The Park.

## Sweep (#349)

Show Sweep in `/tablist` Stats to see estimates before cutting. The card also reads
Sweep Details even when hidden. Within two seconds of details, tab must differ
by more than one to win. Unknown Sweep shows a setup hint. The
last result stays on the card for ten seconds and in values until travel.
The card shows the last swing first, with each penalty in percent under it. A throw and
wrong style normally halve Sweep each. The server’s last amount wins.
Start Fig at the trunk then cut branches. For Mangrove cut branches, trunk,
then roots. The style cue repeats at most once every three seconds.

Since 2026-08-24 every Galatea and Torrhus tree cuts whole logs, 20 at most, each at its own Sweep: Fig
from 7 to 234, Mangrove from 50 to 1,055, Helix from 150 to 2,190 (steps from Skyblocker's SweepOverlay,
LGPL-3.0-or-later; the foraging guide has the same). Other trees cap at 35. **Next log at** shows the
Sweep for one more. Branches are half as tough and follow steps nobody has published, so branch hits
teach the estimate nothing.
Each profile remembers 40 distinct Sweep readings per tree rounded to tenths.
Two agreeing samples confirm a curve. Until then a tilde marks documented
estimates. An error over 0.25 logs (2% above 12 logs) flags the largest
residual and switches to measured amounts, interpolation, then the curve
shifted by mean error outside the samples.

HotF Sweep adds one per level up to 50. We show the level beside Sweep
and estimate the next cost in Forest Whispers as (level + 2)³. We read
`foraging.hotf_perks` first and fall back to the Sweep menu item, saving
the reading and time per profile. This bonus is already in the stat.

### Values and rules

Prefix each suffix below with `foraging.sweep_`. The current number is
`foraging.sweep`. Missing numbers are absent, including next cost at cap.

| Suffix | Meaning |
| --- | --- |
| `source`, `best`, `hotf`, `hotf_next_cost` | Details or tab, profile high, perk level and estimated whispers |
| `expected_fig`, `expected_mangrove`, `expected_helix`, `next_fig`, `next_mangrove`, `next_helix`, `curve` | Clean logs, next whole-log targets and per-type documented, confirmed, observed or unknown confidence with mismatch size |
| `tree`, `toughness`, `logs_base`, `logs`, `penalty`, `tip` | Last tree, toughness, before and after logs, empty/throw/style/throw+style and server tip |
| `swings_session`, `style_misses`, `throws`, `clean_percent`, `logs_avg`, `logs_lost` | Session across islands. Header-only readings count as swings but do not dilute the measured average or clean share (five measured swings required) |

Rules can listen for `swing(tree, sweep, logs, penalty)`,
`wrong_style(tree, tip, lost)`, `too_low(tree, sweep, needed)` below one clean
log once per tree type per visit, and `changed(sweep, previous)` for a change
of at least one, at most once per five seconds. Unknown trigger amounts use
`?`. Settings under `foraging.sweep.` default to `hud`, `axe_only` and
`style_alert` on, `low_alert` and `compact_chat` off. Compact mode replaces
matched lines with one local summary and leaves other chat visible.

### Not verified yet

Record clean, thrown, wrong-style and combined hits on both Fig and Mangrove,
a classic Hub or Park tree, Helix in Torrhus Canyon and Garden cleanup.
Check whether Hypixel requires a chat option, the Stats line and the HotF Sweep
icon, whether Sweep Details now prints whole logs, and whether a throw halves the
Sweep or the logs (we halve the logs, as Skyblocker does). Both ∮ and the U+E023 icon work in chat and Stats.

Run `/sbu record`, enable Sweep in `/tablist` Stats and on Galatea hit a
Fig trunk, start another Fig at a branch, throw at a Fig and start Mangrove
at a root. Swap one armour piece, open `/hotf`, hover Sweep and hit a Hub oak.

Still open are equipment lore breakdowns and modelling Missile
and Precursor Drone. Thrown-axe previews are in [Throwing Axe](#throwing-axe-foragingthrowing_axe).
Only the swing-area highlight still needs a client-thread block reader for
the targeted position and ID plus bounded nearby ID lookups. Filled
WorldShapes outlines should respect walls.

## Throwing Axe (foraging.throwing_axe)

Hold a throwing axe in The Park, Galatea or Torrhus Canyon. Blue outlines
show likely cuts and amber marks one possible extra log. The label estimates
the full Sweep Details amount, including logs out of sight. Only visible logs
get marks. The hit log gets a mark even when the estimate is unknown (`?`).
Helix colours stay separate. Marks respect walls. There is no card or alert.

A nearby wax trail within one second, a predicted log changing or thrown
Sweep Details within three seconds confirms a throw. Violet marks last until
each log changes or the timer ends. Red fill means the next throw overlaps a
recent one. Putting the axe away or changing worlds clears pending throws.
[Clean tree view](#clean-tree-view-foragingclean_trees) can hide the sparks while keeping these marks.

The estimate starts with [Sweep](#sweep-349)'s per-profile clean count,
or with that feature off the Sweep in the tab list, falling back to the documented steps (20 logs at most, or 35 extra in The Park). The multiplier starts at 0.5. Each matched throw without
a style penalty gives final logs divided by base logs, limited to 0.05–1.5.
We use the median of the last five on this profile. Equipment and temporary
buff changes can take several throws to show up.

### Settings

| Setting | Default and effect |
| --- | --- |
| `foraging.throwing_axe.enabled` | On, display only |
| `foraging.throwing_axe.predict` | On, scan and mark while holding the axe |
| `foraging.throwing_axe.swing` | Off. Outline the visible logs that a normal swing at the log in reach cuts, with the whole amount instead of the thrown share. Works with every foraging axe, also Rookie, Promising, Sweet and Efficient Axe, and on oaks in the Hub |
| `foraging.throwing_axe.thrown` | On, track confirmed throws |
| `foraging.throwing_axe.overlap` | On, fill shared logs red |
| `foraging.throwing_axe.label` | On, show estimated extra logs |
| `foraging.throwing_axe.on_cooldown` | `dim`, also `hide` or `show`. Uses the item timer or one second after confirmation |
| `foraging.throwing_axe.range` | 50 blocks (10–50). Eight visible cubes can run out sooner, around 40 blocks straight ahead |
| `foraging.throwing_axe.min_distance` | 5 blocks (0–20), suppress close chopping previews |
| `foraging.throwing_axe.thrown_seconds` | 6 seconds (2–15) |
| `foraging.throwing_axe.max_marks` | 36 visible logs per prediction (8–64) |

### Values and rules

| Value | Meaning |
| --- | --- |
| `foraging.throwing_axe_tree`, `foraging.throwing_axe_distance` | Current kind and distance in blocks |
| `foraging.throwing_axe_predicted`, `foraging.throwing_axe_marked` | Expected extra logs and visible marks including the hit |
| `foraging.throwing_axe_overlap`, `foraging.throwing_axe_ready` | Shared marks and cooldown readiness |
| `foraging.throwing_axe_factor`, `foraging.throwing_axe_throws_session` | Profile multiplier and confirmed session throws |
| `foraging.throwing_axe_last_predicted`, `foraging.throwing_axe_last_actual` | Last paired estimate and result |
| `foraging.throwing_axe_accuracy` | Percent within one log after three comparable results |

`foraging.throwing_axe_thrown` carries tree, predicted, distance and overlap.
`foraging.throwing_axe_result` carries tree, predicted, actual and factor.
Unknown predictions use `?` in triggers and are absent in values.

### Not verified yet

- Record lore on every axe including Fig Hew, Figstone Splitter and Helix
  Chopper. Check whether another HotF ability replaces Throwing Axe.
- Record level and pitched throws at 10, 25 and 45 blocks to measure speed,
  drop, leaf and plant collisions and sneaking eye height. We assume standing
  eyes at 1.62 blocks. Unreported obstacles can make predictions miss.
- Check for two zero-spread `wax_on` particles near the start, log breaks
  reaching `BlockChanged` and the timing and reliability of Sweep Details.
- Check whether Logs excludes the hit and a fraction means a chance of one
  more log (amber from 0.05). Compare Helix, Missile, Precursor Drone,
  Grungle, Axe Toss, Chop and wrong-style results. We do not predict style.
- Compare Homing Axe and Ricochet paths with marks. Neither is modelled.
  We read no miss, cooldown, Axe Toss, Homing Axe or Ricochet messages
  and leave cooldown lore to `everyday.cooldowns`.

## Moonglade Beacon (#361)

In the South Reaches of Galatea (`galatea` or raw `foraging_2`), open Tune Frequency
to match the beacon's beat. Upgrade Signal Strength adds an enchanted set in the
same panel. Each update reads the moving panes and the current control lore again.
The upper pane is the target. A green control with ✓ matches, 3→ means three
forward, ←2 means two back and ? means the count is unknown. The helper only
displays guidance and never sends or changes a click.

A click on a button that already matches is stopped once (`stop_done`, on): it can only undo the match.
Click again within three seconds to do it anyway. The match is by the button's name, so when the plain and
the enchanted set share a name, nothing is stopped until both are right.

Colour uses control lore first and your pane as a fallback. The panel flags disagreement.
The starting cycle is White, Orange, Magenta, Light Blue, Yellow, Lime, Pink, Cyan,
Purple, Blue, Brown, Green, Red. Observed neighbours adjust it. While learning,
counts are provisional because skipped updates can look like a single step.

Timing needs at least two intervals between target moves. The median of up to six
intervals on your row teaches the helper each speed. Pause and gaps over six seconds
are excluded. One known speed gives faster, slower or same (within 10%). With more,
the nearest must be within 15%. Pitch compares bass notes with moves within 120 ms.
Your notes teach Low, Normal and High. A majority of the last five target notes
within 0.02 of a learned pitch gives its name. Until then expect a direction or
“Listening for the pitch…”. Simultaneous beats can leave pitch unknown. If sound observation is
unavailable, colour and timing still work. Calibration and colour order are saved
per profile.

### Values and rules

All names below start with `foraging.`. The plain set publishes signed integer
`beacon_color_steps`, `beacon_speed_steps` and `beacon_pitch_steps` when known,
`beacon_target` (colour speed pitch, ? for missing parts), `beacon_matched` (0–3)
and `beacon_state` (timing, listening, tuning, paused or tuned). Closing clears them.
`beacon_tuned` fires once per set per opening with `set` (plain or glint) and
`seconds` since opening.

Enable Moonglade Beacon in `/tablist` for the boolean `beacon_ready` and
`beacon_cooldown` in seconds when shown. The `beacon_ready` trigger fires on
a change from cooling down to available, at most once every ten minutes.
The first reading after joining is silent. The title and ping, panel, slot counts
and highlights default on (`foraging.beacon.ready_alert`, `panel`, `slot_text`,
`highlight` under the same prefix).

### Not verified yet

Use `/sbu record`, enable the Moonglade Beacon widget in `/tablist`, go to the South
Reaches and open tuning. Wait ten seconds untouched. Left-click each dial once,
right-click each once, pause, resume and finish tuning. Open Upgrade Signal Strength
too if available. Capture both titles, every row, glint and filler, both panes'
movement (especially whether and where yours moves), control lore and pause/resume
names, item ids and lore. Confirm the forward button (`LEFT_STEPS_FORWARD` assumes
left), colour order and whether speeds 1–5 and pitches wrap.

Check widget cooldown, ready wording and buff stacks. Note bass sound ids and
which rows play against the moves separately, as sound events are outside the fact
recording. Repeat with Stereo Pants. Their extra notes may confuse pitch even
though the timing window should exclude most of them.

## Lasso (374)

Throw a lasso at a forest creature and hold the line until the game says **REEL**.
Right-click then to capture an Attribute Shard. An early reel can fail. The HUD is
display only. It never clicks, times a click, sends anything or reels for you.
Automating REEL is bannable under Hypixel rules.

On Galatea and Torrhus Canyon the card picks the creature closest to your aim within
10 degrees and 24 blocks. It watches for a fresh stamina bar in the next 2.5 seconds.
If two qualify, it drops the bar estimate. A nearby REEL tag still gives a cue.
Without a known target, only a single cue within 16 blocks qualifies.

Your own leash settles whose bar it is. The client knows which entity it draws your
leash to (`Mobs.leashed()`, other players' leashes are left out). The bar closest to
that end within four blocks, the distance Skyblocker's `LassoHud.java` uses, is yours:
it is claimed even when two bars competed, and every other bar is ignored. While you hold
a leash, a fresh bar waits for the next read, at most 0.2 seconds, and counts from when it
appeared. The mob at the leash end replaces a wrong aim guess. Without a visible
leash, or when a bar has no known place for half a second, the timing rules above apply
and can still pick another player's bar.

The meter measures progress **to REEL**. A tilde marks an estimate based on the
initial 20% stamina guess or, without a readable bar, learned time. With neither
input the card shows elapsed time. Seconds left use up to three seconds of drain
readings at least 0.3 seconds apart. Each profile learns the last 20 valid REEL
fills and durations separately for each lasso. A new bar within four seconds of
REEL or the reel attempt advances the stage on the same creature.

Under `foraging.lasso`, `lasso_only` requires a held `*_LASSO` by default. Turn it off
to also cover the Hunting Toolkit. This allows a fresh bar to start a hold without
a detected throw and increases the risk of picking a neighbour's bar. `ready_sound`
pings once per stage. `lead_ms` moves that ping up to 1000 ms early based on the
estimate (default 0). The early ping can be wrong. Wait for the actual REEL cue.
`ready_title` adds a brief title on that cue (off by default). `session_row` shows
the catch rate (off by default) and `result_card` keeps results on screen for three
seconds (on by default).

### Values and rules

All names below use the `foraging.` prefix. Live values are `lasso_target`,
`lasso_progress` (whole percent), `lasso_seconds_left`, `lasso_ready`, `lasso_stage`
and `lasso_learning`. Session values are `lasso_caught_session`, `lasso_attempts_session`,
`lasso_early_session`, `lasso_catch_rate` (percent after one attempt),
`lasso_reaction_ms` (last) and `lasso_reaction_avg_ms`. An attached hunt counts once
even if it takes several bars or continues after an early click. The
`foraging_lasso` tracker also counts escapes and catches per creature.

| Trigger | Fields |
| --- | --- |
| `lasso_attached` | `target`, `lasso` |
| `lasso_reel` | `target`, `stage`, `progress_learned` (used a learned fill) |
| `lasso_caught` | `target`, `seconds`, `stages`, `reaction_ms` when known, `how` (`chat` or `gone`) |
| `lasso_lost` | `target`, `reason` (`early`, `escaped` or `gone`) |

After a ready click, capture chat or the target disappearing within three seconds
counts once. Disappearance is circumstantial evidence. If capture chat names the target within three seconds of a
click that looked too early, the click was in time: the result becomes a catch and that early click is not counted. Shard drops, the Hunting Box,
attributes, fusion, critters, nets and black holes are separate work. See [Huntrap guard](#huntrap-guard-598) for empty traps.
There is no in-world highlight or line.

### Not verified yet

Use `/sbu record` on Galatea with each lasso you own. Record three ordinary catches,
a deliberate early reel, an escape by walking away, a multi-bar Dreadwing or
Cinderbat, a hold beside another player using a lasso and a Hunting Toolkit throw.
Check the toolkit's held ID, whether `ItemUsed` fires on both clicks, the bar width,
two coloured runs and which shrinks, stand IDs and positions when REEL appears,
the learned fill per lasso, whether the lasso is a real leash on every creature and whether
another player's fresh bar gets claimed.
Check styled spans and local clicks separately if the recording omits them.
Confirm the [capture wording](game-state.md#lasso-374) and correct
`foraging.lasso.caught` in the data repo. The tag matcher uses the bundled
`foraging.lasso.reel` expression until the domain catalogue supports its overrides.

## Shards (384)

The Shards card counts [chat rewards](game-state.md#shards-384) anywhere on SkyBlock,
even with no tool in hand. Most shards go straight to the Hunting Box. Inventory copies
share the item ID `ATTRIBUTE_SHARD`, so the tracker uses the creature name in chat.
It never clicks, opens a menu or sends anything. All settings below start with
`foraging.shards.` and take effect immediately.

### Sources

Each of these switches starts on. Turning one off skips future lines for that source.

| Switch | Counts |
| --- | --- |
| `hunt` | Lasso, net and other plain hunting catches |
| `fishing` | CATCH shard rewards including GOOD and GREAT with the U+E025 icon |
| `loot_share` | Assists and another player's catches |
| `charm` | Charmed creatures, including Diana |
| `capture` | Captured creatures and hidden creature rewards |
| `floor` | Shards found on the ground |
| `boss` | Contribution rewards |
| `track_sent` | Transfers into the Hunting Box, separately from gains |

`count_fusion` starts off because fusion converts shards. Enable it to include outputs
as their own source. `ignore` takes comma-separated names without the Shard suffix,
ignores case and starts empty. If consecutive drops have the same name and quantity
but different sources within one second, only the first counts. Two catches from
the same source both count. Transfers and fusion stay outside this check.

### Other hunting drops

`items` (on) also counts what else a hunt brings in. No line says that an item came from a hunt, so the tool in
your hand decides: a lasso, a fishing net, a huntaxe or a Pocket Black Hole.

- **Inventory:** an item counts while you hold the tool and for ten seconds after, for example with a weapon in between.
  An axe, drill, hoe, shovel or fishing rod ends it at once. Menus never count.
- **Sacks:** a `[Sacks]` message counts when you held the tool in the time it sums up and no gathering tool. In doubt it
  counts nothing.
- What is dropped, used, compacted or taken out of a sack is subtracted, never below zero.
- Shards and the tools themselves are left out. An item without a price is counted without coins.

The card adds one row, **Other drops**, and its total covers both. The details name the three dearest. The row waits for
the first shard of the session. Items with no Bazaar price use the lowest BIN, then the NPC price. Values under
`foraging.`: `hunting_items_session`, `hunting_item_coins_session`, `hunting_coins_session` and
`hunting_coins_per_hour` (shards and the rest together). The `shard_coins` values stay shards only.
Known gap: the Hunting Toolkit used from its own menu item is not seen as a tool.

### Values and rules

`price_source` defaults to `auto`: instant sell, or NPC where only
[NPC prices count](prices.md#item-values-pricesvaluation). Choose `insta_sell`, `sell_order` for the
instant-buy quote or `none` to hide coins. If no shard of the session has an NPC price the card shows
counts without coins, and `value` ranks by count. The card revalues the session at current Bazaar prices.
Product IDs use `SHARD_` and the upper-case name with underscores, with 17 exceptions
from the list in SkyHanni-REPO (`shard_name_overrides`, MIT). A missing quote shows `no price` and the subtotal
ends in `+`. Set `alert_value` to a minimum gain in coins (0 disables it, up to
1,000,000,000) for a local three-second line. `alert_sound` adds a ping and starts off.

`sort` ranks by `value` (default), `count` or `recent`. `rows` selects 1–8 shards
(default 3). The HUD folds extra rows after two lines or four with details held.
Details also shows each visible shard's hourly rate. The latest gain hint includes
the shard's lifetime count when `lifetime_row` is on (default). The newest row is
green for three seconds, checked when the HUD rebuilds.

One shard gets one line: when it reaches a [goal](#shard-goals-foragingshard_goals) that says so, the value line and
**ready to level** of the Hunting Box stay silent with their sounds. The coins of found shards go to
[Earnings](everyday.md#earnings), which says what counts.

The `foraging_shards` tracker stores session and lifetime counts per profile for
each product and source. Published values use the `foraging.` prefix.

| Values | Meaning |
| --- | --- |
| `shards_session`, `shards_total`, `shard_kinds_session`, `shards_sent_session` | Gains this session, lifetime gains, distinct kinds this session and separate box transfers this session |
| `shards_per_hour`, `shard_coins_per_hour` | Rates after one active minute. Gaps longer than three minutes are excluded. |
| `shard_coins_session`, `shard_unpriced_session` | Current subtotal and number of individual shards without a price |
| `shards_per_catch` | Hunt and capture shards divided by hunt and capture events |
| `shard_last`, `shard_last_count`, `shard_last_source`, `shard_last_value` | Latest gain's name, quantity, source ID and whole coins when known |
| `shard_last_gap_seconds`, `shard_top` | Mean elapsed seconds between that shard's gain events after two or more, and the first ranked name |

`foraging.shard_gained` supplies `name`, `id`, `count`, `source`, `by` (who caught it, for loot share), `value` (−1 if unknown),
`session_count`, `total` and `first_ever` for that shard. `foraging.shard_sent` supplies
`name`, `id` and `count`. Fire `foraging.shards_reset` without fields, or use
`/sbu tracker reset foraging_shards`, to clear the session and keep profile totals.
With the feature off both still fire (`ShardCatches`), because the Safari checklist, Safari visits and
critter counts need the catch. Nothing is counted, shown or saved for the Shards card then.

### Not verified yet

Run `/sbu record` for three lasso catches and one net catch on Galatea, including a
multi-shard catch. Capture a fishing shard such as Water Snake, a party member's loot
share, a Diana charm, a hidden creature such as Hideyho, a forest floor drop, a boss
contribution, a Bazaar purchase sent to the Hunting Box and one fusion. Check each
line, including `LASSO!`, the icon before GOOD CATCH, punctuation after LOOT SHARE
and count placement. Does a lasso produce CAPTURE, You caught or both? Check the
one-second duplicate window and look for inventory gains without chat. Correct
wording in the data repo.

Beetle, Bogged, Earthworm, Field Mouse, Inferno Demonlord, Inkling and Packrat are sold under
older product names, for example `SHARD_SEA_ARCHER` for Bogged. No guessed mappings.

Separate work covers Hunting Box stock and value, attributes and syphon needs
(`hunt-box`, `hunt-attributes`), syphon and level tracking, goals and SkyShards imports.
Pickup logging and fishing profit are
unchanged. There is no reliable attempt count for drop chances or Magic Find odds.

## Critters (395)

Critters is SAFE and on by default. Look for Birries in Galatea ponds and Moonglade Marsh,
Hideonleaf in the canopy and Hideonsun in Torrhus Canyon. The current guesses are a tadpole,
a green shulker and a yellow, orange or brown shulker respectively. A matching SkyBlock mob name also works.
The [signals](game-state.md#critters-395) still need a recording.

Live outlines and names respect depth. A live critter never gets a beam. The card shows the
nearest of each kind with distance and, when facing is available, an eight-way direction arrow.
A local line announces a new sighting at most once per kind every ten seconds. An entity ID
becomes new again after 30 seconds out of the read.

Under `foraging.critters.`, switch `birries`, `hideonleaf` and `hideonsun` independently.
`range` starts at 32 blocks (8–48). A critter gets an outline while in sight; `mark` ([marks](marks.md)) adds its name. `alert` and `sound` start off. For custom
colours set `color` to pairs such as `birries=7AA2F7,hideonleaf=9ECE6A`.

### Local species

| Switch | Visible body | Island | Default colour |
| --- | --- | --- | --- |
| `shellwise` | Turtle | Galatea (`foraging_2`) | `45C8A6` |
| `coralot` | Axolotl | Galatea | `FF879D` |
| `blue_jay` | Blue parrot only | Torrhus Canyon (`foraging_3`) | `56B6FF` |

Each starts on. Use the switch name for colour overrides, rules and saved spots.
An unreadable parrot colour gives no mark. A conflicting mob name cancels the mark.
Visible riders, mounts and the end of your own leash are excluded. Other players' leashes
are unavailable. The first read shows marks quietly. Returning within 30 seconds suppresses
repeat alerts. Old spots load from either island spelling and unknown rows are skipped individually.

Skyblocker's GalateaGlowAdder and TorrhusCanyonGlowAdder supply the body checks, including
all three Hideonsun dyes already used by our shulker colours. SkyHanni's ModernIslandExceptions
identifies Coralot in Moonglade Marsh and treats Torrhus shulkers as Hideonsun. Skysoft's
SkyBlockMobEntityMatcher calls every Torrhus parrot Blue Jay and every shulker Hideonsun.
SkyOcean has a Galatea shulker recolour but no matching species finder. SBO's diana.json
lists Shellwise for its Shell attribute. **UNVERIFIED** whether other turtles, axolotls or
blue parrots occur here. Check pets and decorations on a live recording.

### Lotum frogs

On Lotus Atoll, `lotum` starts on. Look for a mint outline around a named frog.
The usual range and labels apply. Set `color` to `lotum=55D6A0` to use the default mint.
Roaming Lotums never teach spots, get beams or announce sightings. The spot settings
below apply to all six other local kinds.

With `lotum_line` set to `clicked` (default), left- or right-click a marked Lotum to follow it.
The last one hit gets a light fill, a depth-tested line and the first distance and arrow
on the Critters card. The nearest values still measure the closest frog. The line disappears
as soon as the frog leaves view. It can resume for the same body within three seconds.
A Lotum shard gain, warp or 30 seconds since the last click ends tracking.
Use `nearest` for the closest one instead. Choose `off`
to keep marks without a line.

### Spots

With `spots` on, each new sighting teaches a place shared across profiles. Sightings within
four blocks merge. The most recent 200 places per island and kind survive a restart.
When no enabled critter is in range, the card points to the next unchecked place.
Only these fixed places can show through walls. Set `spot_markers` (1, from 0 to 10),
`spot_range` (200 blocks, from 32 to 500) and `spot_beam` (off) to adjust the markers.

Walk within five blocks to check a place. If no critter of that kind is within six blocks
of it, the suggestion disappears for `recheck_seconds` (120, from 10 to 1800). The place you are led to is
also checked where the known way to it ends, at most nine blocks from it. A catch
checks the closest place of that kind within eight blocks. Checks last for the session only.

**Listed places.** 51 Hideonleaf and 28 Hideonsun places come with the mod, from
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, `hunt_places.csv`, built by `tools/foraging/build_places.py`).
Nothing is shown on arrival. Seeing a Hideonleaf or Hideonsun yourself opens the list for that kind, until
half an hour after the last one you saw; a warp does not close it. Listed places are suggested, checked off and
rechecked like your own. A find within five blocks replaces the one listed place nearest to it. Own finds
fill the limit of 200 first. Listed places are never saved or counted as learned.

**The next place.** Places are visited in a round by walking distance over [known ways](combat-fishing.md#guide-line-worldguide_line)
(`world.walked_paths`), so one across a cliff waits although it is nearer in the air. The round moves on when a place is
checked and is worked out again only when places come or go out of turn, or when you go another way. So two places about as
far do not take turns. A critter in sight hides the marks; afterwards the round goes on. Mark, card,
`critter_next_spot_distance`, beam and line always mean the same place, with `spot_beam` on or off. With `spot_markers`
above 1 the other marks are the following places of the round, then the nearest others.

A round covers the 40 nearest open places at most. New ones, and places open again, join within ten seconds. A place in the round
stays in it up to 32 blocks beyond `spot_range`. Places no known way leads to come after the round. Where no way is known at all, or with walked
paths off, the nearest place in a straight line is next.

With `spot_beam` on, a line leads there, hollow dots where you have not walked yet. Without a known way there is only the
beam. While [another guide](combat-fishing.md#one-line-at-a-time) leads, the round waits: there is no line, the nearest places are marked,
and only looking at a place yourself checks it. A way says nothing about dangers.

### Invisibug (395)

This GREY feature is off by default. It marks only the visible sparkles on Galatea and
never reads an invisible entity. It does nothing when particle capture is unavailable.
Crit sparkles near visible creatures, players, name tags, head stands or you are ignored.
Other sparkles join a trail within 1.5 blocks of its tip. A depth-tested filled box follows
the latest point after three sparkles in two seconds and disappears after 1.5 seconds
without another point. At most 12 trails and 200 particle checks per second are kept.

Under `foraging.invisibug.`, adjust `min_particles` (1–10), `mark` (outline, [marks](marks.md)), `alert` and
`sound` (off) or `color` (RRGGBB). Confirmed trails add a distance to the Critters card.

### Values and rules

The following names use the `foraging.` prefix.

| Values | Meaning |
| --- | --- |
| `critters_nearby`, `critter_nearest`, `critter_nearest_distance` | Visible count, nearest name and distance in blocks |
| `critter_spots_known`, `critter_next_spot_distance` | Learned places here and straight distance to the next place |
| `lotum_target_distance` | Blocks to the visible line target, rounded to one decimal |
| `critters_caught_session`, `critters_caught_total` | Session and lifetime shard counts for this profile |
| `invisibugs_nearby`, `invisibug_nearest_distance` | Confirmed trails and nearest sparkle distance |
| `critter_card` | Critters widget content while showing a target, a place or a catch in the last ten seconds |

Lotums use `kind=lotum` for both sighting and catch rules and add to `caught_lotum`.
`lotum_lost` supplies `seconds` since the last hit after three seconds missing without a catch.
It makes no sound or alert.

`critter_seen` fires with `kind`, whole-block `x`, `y`, `z` and `distance`.
`invisibug_seen` fires once per confirmed trail with the same coordinates and distance.
`critter_caught` supplies `kind`, `count` and that kind's `session` amount.
The `foraging_critters` tracker keeps `all` and `caught_<kind>` for all seven kinds.
Counts use the amounts in `foraging.shard_gained`, also with [Shards](#shards-384)
off, and can include multiple shards per catch.

### Not verified yet

Enable `foraging.invisibug` first. Use `/sbu record` near a Galatea pond with Birries,
a Hideonleaf in the canopy and an Invisibug. Catch one of each with the usual tools.
Repeat with a Hideonsun in Torrhus Canyon.
Capture video alongside the fact recording for sparkle timing, false marks and leaf visibility.
The recorder saves body facts. Particle events go straight to the event bus and do not appear
in the replay file.

- **Lotus Atoll needs recording.** Capture the mode, exact tag and height, and whether the
  frog keeps its ID across hops. Film both left and right clicks alongside the recording.
  Capture the shard gain and the exact exhaustion message and where it appears.
- Check the tadpole type, all four shulker colours and any name tags.
- Record Shellwise, Coralot and Blue Jay shard lines, plus any lookalikes without tags.
- Check whether `minecraft:crit` is the only visible Invisibug signal and count sparkles
  per second. Include nearby players fighting to test false marks.
- Check depth-tested outline readability among leaves and whether Hideonleaf sites repeat.
- Verify Birries, Hideonleaf, Hideonsun and Invisibug in shard lines. Correct wording in
  the data repository or this guide.

- **The listed places were not checked in the game by us.** Each is where a mapper stood, not the critter itself.
  Visit a few, note empty ones and any critter far from every listed place.
- **The round was not walked in the game.** Follow the marks for a few places: whether each can be reached and the order makes sense.

There is no list for Birries, Shellwise, Coralot or Blue Jay. Separate work covers Mossybit,
Safari and Hideyho (`hunt-safari`), capsules (`hunt-capsule`) and
catch flavour filtering in everyday. See Shulker colours below for optional recolouring.
There is no glow, through-wall mob highlighting or automation of lassos, nets or hits.

## Shulker colours (`foraging.shulker_colors`)

SAFE and off by default. Turn it on to pick out a green Hideonleaf among leaves.
The game draws the chosen vanilla shulker texture at any distance it normally draws
the mob. The Critters outline and label keep their own range and read the original dye.
Hidden mobs stay hidden. Hitboxes, catching, packets, boxes and bullets stay unchanged.
There is no card, alert or new trigger. Use `foraging.critter_seen` for sightings.

| Setting under `foraging.shulker_colors.` | Default | Which visible shulkers change |
| --- | --- | --- |
| `hideonleaf` | `magenta` | Green on Galatea (`foraging_2`) |
| `hideonsun` | `magenta` | Yellow, orange or brown in Torrhus Canyon (`foraging_3`) |
| `others` | `off` | Every other coloured shulker on both islands |

Choose any of the 16 vanilla dyes or `off` for each kind. Matching the original dye
leaves that colour alone. Safari and all other islands keep their colours.
Skyblocker's GalateaGlowAdder and TorrhusCanyonGlowAdder supply the dye evidence.
`others` gives the rest one colour, as SkyOcean does, without mixing them up with the two you hunt.

`foraging.shulker_colors_active` means a rule applies here.
`foraging.shulker_colors_available` reports renderer support, checked every 20 ticks.
Both are Boolean and publish changes only. Check **Shulker colours** in diagnostics
if the texture stays the same. A failed hook leaves vanilla colours in place.

**Cost.** Island and setting changes update the plan. The client tick rebuilds a
16-slot table only for changed rules. Extraction returns immediately when idle and
otherwise uses a dye lookup with no allocation, mob scan or chunk rebuild.

**Not verified yet.** Record both live modes and check that Hideonleaf is a green
shulker entity rather than a display. Note other Galatea shulkers and their colours.
Confirm all three Hideonsun dyes in Critters. Check magenta against the canopy and try packs with custom shulker textures.

## Hunting Box (#406)

`foraging.hunting_box` reads the Hunting Box menu (`/huntingbox`) page by page and keeps a copy per
profile, so the whole box is valued, not only the open page. It never clicks, sells or sends anything.

### Reading the box

- A page read replaces only the shards last seen on that page; a one-page box replaces everything;
  while a search is active only the shown shards are updated and nothing is removed.
- Shards sent to the box after a read (the Shards chat line) count as pending until the next read.
- Spare (surplus): for a maxed shard everything owned (`sell_maxed`), for a known rarity owned plus pending
  minus what is still needed to reach X minus `keep_extra`; never for a locked shard, an unknown
  rarity or a name in `keep_names`.
- Beside the box: a panel with whole-box value, surplus, ready-to-level count and the top shards; a
  hover card per shard (level, to next, to max, surplus, prices, and the Hunting level a shard above yours needs, which then does
  not count as ready and gives no alert); slot marks for ready and surplus
  shards with the surplus count. The card refreshes slot marks at once when a setting changes.

### Values and rules

Values: `foraging.box_value`, `box_shards`, `box_kinds`, `box_unpriced`, `box_surplus_value`,
`box_surplus_shards`, `box_ready`, `box_pages_unread`, `box_read_age_minutes`, `box_sent_pending`,
`box_top_sell` (all under `foraging.`). Triggers: `foraging.box_read` (page, pages),
`foraging.box_level_ready` (name, id, owned) and `foraging.box_forget` (clears the stored box).
With the feature off the box is still read and saved (`BoxKeeper`) and `box_read` and `box_sent_pending` go on, because
attribute levels, fusions and shard goals count from it. The panel, card, marks, alert and other values are gone.
`api.item.HuntingBoxStock` (`foraging.box_stock`) lets other modules, such as the storage search, count the shards.
HUD widget `foraging.hunting_box`, shown once the box was read on this profile.

### Settings

Under `foraging.hunting_box.`: `price_source` (`auto`, `insta_sell`, `sell_order`, `none`), `panel`, `hover`,
`require_shift`, `slot_marks`, `slot_text`, `rows`, `sort` (`surplus`, `value`, `count`, `name`),
`keep_extra`, `keep_names`, `sell_maxed`, `include_sent`, `stale_hours`, `alert_ready`, `sound`.

`auto` is instant sell, or NPC where only [NPC prices count](prices.md#item-values-pricesvaluation).
If no shard in the box has an NPC price, the box shows counts without coins, `value` and `surplus`
rank by count, and `box_top_sell` stays empty.

### Not verified yet

Both `Syphon 3 shards to level up!` and `Syphon 3 more to level up!` are supported.
Record a filtered page, a locked shard and a maxed shard to check the icon name, rarity,
shard code and maxed lore. The menu
patterns are feature-local, so they are not yet correctable from the data repository.

## Shard fusion (foraging.fusion)

Open the Fusion Machine in the Fusion House on Galatea or through Kysha's Abiphone contact
anywhere. The feature is SAFE and on by default. Nothing is clicked, sent or fused for you.

- **Fusion Box** shows how many fusions each stack covers. Visit Confirm Fusion to teach it
  the required count for a shard. A later reading replaces that count. Unknown requirements
  stay blank. The panel ranks positive counts and shows the value of one input set.
- For a minute after a fusion the Fusion Box and Shard Fusion pages begin with the shard you made: how many you
  own now, its progress, and how many Pure Reptile doubles came in a row.
- **Worth repeating.** Above that, up to three fusions you confirmed before, that your shards
  allow now and that earn coins at the current prices: result, repeats, what all of them earn
  and the two inputs. Hover a shard for the fusions it goes into. Without a market the list
  leaves out finished attributes instead of losses. What they earn is after the Bazaar tax on both sides. Each profile learns its fusions from
  Confirm Fusion (the last 300) and how many shards come out from chat; the smallest result
  seen counts, so a Pure Reptile double never raises it. Each takes two of the panel's `rows`.
- **Fusions you never did** are in the same list (`listed`), from a list of 69 fixed recipes and the Chameleon rule that
  comes with the mod. For each result it takes the cheapest shards you own and says **not tried yet**. As soon as you did one,
  what your own menus said counts, and a fusion you did always wins over the list. Without a market it only uses shards
  of finished attributes. About 3 in 100 are not offered by the machine for that very pair: look at its results before you
  confirm. What the list covers: [research/fusion-list.md](research/fusion-list.md).
- **Shard Fusion** ranks shard icons on this page by unit value. Hover for owned count,
  level and remaining shards for the next level. The layout may include inputs too.
- **Confirm Fusion** shows each input's cost, stock and remainder, the output and its
  progress after one shard, how many of it you own already, gross value in and out, profit, affordable repeats and their
  total profit. Two slots using the same shard share one combined requirement. An ambiguous
  result leaves the inputs visible and says `Result not read yet`.

### Values and rules

An `Owned:` line wins. Otherwise we use the profile's Hunting Box copy, including pending
transfers, adjusted for logged inputs and outputs since that page of the box was read. Counts stop at
zero. An old copy shows its age using the Hunting Box stale threshold. Missing stock leaves
repeats unknown. Only a complete copy can infer new shards from absence. The explicit
`NEW SHARD` flag also counts. Locked attributes have no level projection. A result that could level but needs a higher
Hunting level than yours says `needs Hunting 20` and is not ready.

Except in the list above, prices are gross Bazaar prices like the Hunting Box, before tax. Missing prices leave profit
unknown. Ironman, Stranded and Bingo show counts only. The preview counts the shards this
fusion gave you before. The first time it counts one and says so, because no menu line is known
to tell the number. There is no extra fee. Chat supplies the real quantity.

The log accepts `FUSION!` while a readable fusion menu is open or up to ten seconds later.
Lines before profile identification are dropped. A name matching the last confirmation
uses its inputs even for repeats. Other results count as inputs unknown. Only fully priced
fusions contribute to net value. One Pure Reptile message within ten seconds of both the
fusion and menu counts once. Lifetime totals, requirements and changes persist per profile.

All keys below start with `foraging.`. Unknown values are absent.

- `fusion_open` gives box, pick or confirm. Confirmation adds `fusion_output`, `fusion_new`,
  `fusion_profit`, `fusion_repeats` and `fusion_ready_to_level`.
- `fusions_session`, `fusions_total`, `fusion_shards_session`, `fusion_profit_session`,
  `fusion_unpriced_session`, `fusion_reptiles_session` and `fusion_learned` work off-menu.
- `fusion_read` carries output, new, profit, repeats and ready. `fusion_done` carries output,
  count, inputs_known, profit and session. Unknown profit and repeats use -1 in triggers.
  `fusion_pure_reptile` carries output. Fire `fusion_reset` to clear only the session.

### Settings

Under `foraging.fusion.`, panel, hover, slot_text, known (fusions worth repeating), listed (also those you never did) and log default on. require_shift
defaults off and is under “more”. rows defaults to 5 (1–12). price_source defaults to insta_sell (instant sell), with
sell_order (instant buy) and none available.

### Not verified yet

Record all three titles and the position of the Fusion Box page counter. Check
`Required to fuse: N`, the first result lore line with and without `NEW SHARD`, and whether
special results show a count of two. Check for `Owned:` on both earlier menus, the Fusion
Box shard count line, which Shard Fusion icons are results, input labels, confirm button and
insufficient stock wording. Capture the full `PURE REPTILE` tail and order relative to
`FUSION!`, including a repeat from Fusion Box. Check tooltip clearance on all three menus.

### Not done yet

The one-for-one fusions to "the next shard of the same kind" and about 30 fixed recipes: no source we may use has
them. SkyShards does, but its list is a wiki page under CC BY-NC-SA 3.0. No line of it is here, see
[research/fusion-list.md](research/fusion-list.md). No automated keys or loss guard.

## Shard goals (foraging.shard_goals)

Pick the shards you want; nothing shows until you do. Hover a shard in the Hunting Box, Attribute Menu, Fusion
Machine or Bazaar and press F9 (Controls, "Hovered shard as a goal"), once more to take it away. Over anything but
a shard the key is left to others on F9. Or type
`/sbu shard add <name> [amount|max]`, `remove <name>`, `list`, `clear`, or `/sbu shard edit` for the editor.
A goal is what the attribute still needs to its maximum, or a number of shards in the box. Up to 60 per profile.

- **Count:** the Hunting Box as last read, plus shards caught, sent and fused since, minus syphons. A catch that also shows in the
  inventory within two seconds counts once when it is sent to the box. The next read of a page settles that page. `?` means no menu told yet what the attribute needs: open the Attribute Menu.
- **Beside the shard menus:** each goal with have/need and what the rest costs at the Attribute levels price source.
  Hover a line for the missing number and who drops the shard, click it for its Bazaar page. No coins on Ironman,
  Stranded and Bingo. Enough to max comes first.
- **Fuse:** the same hover says how to fuse the shard with what you have to spare, the cheapest pair first and never shards of
  another goal, or else its recipe in words ("Shulker family + Cave Dweller family"). It knows your own fusions and the
  [list](research/fusion-list.md), marked "not tried yet".
- **HUD:** the card shows the goal that moved and hides `stay` minutes later (default 1). The details key adds the closest other goals.
- **Reached:** one line, once. What a menu read shows as reached is not announced, nor is anything after a warp.
  A maxed attribute leaves the list by itself.

Settings under `foraging.shard_goals.`: `panel`, `rows` (5), `stay` (1), `reached`. Values: `foraging.goals_open`,
`goals_missing`, `goals_cost`. Trigger: `foraging.goal_reached` (name, id, have, need).

Not in: importing a SkyShards list. Two mods read two different formats and there is no real export to test against.
Not verified yet: the key and panel in the live menus, and that a syphon line lowers the count once.

### Who drops a shard

`data/foraging/shards.tsv` lists the 326 shards of our recording of 2026-12-14 with their code and attribute, and for
152 of them the creature, place, needed Fishing level and chance from NotEnoughUpdates-REPO (MIT, notice beside the file).
The Safari's critters come from our own list. Rebuild it with `python -X utf8 tools/foraging/build_shards.py`. The hover
cards of the Hunting Box and Attribute Menu show up to three, those of this island first (`foraging.attributes.sources`).
It is not complete and not checked live: a shard without a creature says nothing there, and "not known who drops it" on
a goal.

## Attribute levels (foraging.attributes)

The API value `foraging.attr_table` shares observed levels by shard product ID, page completeness and the oldest reading time. Missing keys remain unknown.

Open your Hunting Box, then turn every page of `/attributemenu` (`/am`) with Advanced
Mode on and no filter. The feature is SAFE and on by default. Nothing is clicked, bought
or syphoned for you. Each profile learns its attributes and source shards from the menu.
The cloak planner also uses the bundled shard catalogue for attributes the menu omits.

The overview shows progress, remaining purchases, levels covered by your box and the
cheapest next levels. It also appears beside Oddities ➜ Shards in the Bazaar. Point at a row for its
details, click it to search that shard in the Bazaar (`/bz`, one command per click, only where you can buy).
On any Bazaar page every shard carries your level and the same card. Hover an
attribute for its category, rarity, level, stock, next and maximum costs and disabled state.
Icons carry their level and a tint when ready. One you unlocked and switched off is red: it gives nothing. Reptiloid cannot be syphoned and is excluded
from totals. Disabled attributes keep their levels.

**Hunting level.** A shard can be syphoned from Hunting 5 (Uncommon), 10 (Rare), 15 (Epic) or 20 (Legendary). An attribute
above your level is no next step: it leaves the list, the cheapest upgrade, **Ready to level** and **On order**, and its card says
which level it needs. It still counts in the way to the maximum. 34 shards need no level, as their attributes are older than the
skill (`open` in `shards.tsv`, from the item texts of NotEnoughUpdates-REPO, MIT). Your level comes from
[Skill XP](everyday.md#skill-goals); until that knows it, nothing is held back.

### David's Cloak (#1639)

Each different attribute takes one shard to unlock. The **David's Cloak** row shows how many
you can syphon now, how many are on order, what remains to buy and the next milestone's Sweep
reward. Choose **Cheapest for David's Cloak** to list just those purchases, cheapest first,
across all categories. Click a shard to search the Bazaar. Profiles without Bazaar access get
counts and no search buttons. An unknown price sorts last and a plus marks a subtotal.

Until every page is read without a filter and the copy is current, only the menu's Found total
can give a distance and reward. With Advanced Mode off, a complete read lets us fill in missing
unlocks from the shard catalogue. Reptiloid never counts as a purchase. If too few unlocks are
within reach, the row gives the Hunting level needed in place of a price. At 150 the row leaves.

The track comes from the Minecraft Wiki, David Hunterborough/UI, revision 856520, checked
2026-12-30. Milestones V, X, XV, XX, XXV and XXX total 5, 15, 30, 50, 75 and 100 Sweep.
The live track and whether rewards need claiming still need confirmation. We do not read
David's menu or infer equipped Sweep.

### Values and rules

The menu supplies profile totals and remaining shards, including partial progress. The
12-page replay matches all 3,154 levels and all eleven remaining costs in the shard table.
Syphon chat updates levels between reads. Unknown names and an omitted batch within three
seconds of a syphon mark the copy stale until a full unfiltered read. Filtered pages can
update individual entries. Menu reads never announce gains.

Open Bazaar buy orders count as bought: what they still bring (unfilled plus unclaimed) comes off every
purchase. A level they cover leaves the list and counts under **On order**. This needs the
[order watch](prices.md#bazaar-order-watch-403-itemsbazaar_watch).

Owned counts include pending transfers in the Hunting Box copy, less shards syphoned since
that page of the box was read. Without a copy, costs assume no stock. Costs use gross Bazaar prices
at the chosen source, without tax. Totals cover known entries and priced purchases only.
A plus marks a subtotal with missing prices. Ironman, Stranded and Bingo show counts only.

All keys below start with `foraging.`. Unknown values are absent.

- `cloak_target` is the next total of different attributes and `cloak_sweep` its reward.
  `cloak_buy` counts purchases after stock and orders. `cloak_coins` is the full quoted cost,
  absent for partial sums and when pricing is off. All four disappear at 150.
- `attr_found`, `attr_maxed`, `attr_total`, `attr_levels`, `attr_levels_max` and `attr_ready`
  give progress and the number of next levels already covered.
- `attr_shards_to_max`, `attr_cost_to_max`, `attr_unpriced`, `attr_cheapest` and
  `attr_cheapest_cost` give purchases and the first name and cost under the current sort.
- `attr_open` appears only in the Attribute Menu. `attr_pages_unread`, `attr_read_age_minutes`
  (oldest page at refresh) and `attr_stale` describe coverage.
- `attr_read` carries page, pages, found, maxed and complete. `attr_levelled` carries name,
  shard, id, level, from and need. `attr_maxed` carries name, shard and id. Fire
  `attr_forget` to clear the current profile's copy.

### Settings

Under `foraging.attributes.`, `focus` lists one category only (`all`, or `fishing`, `combat` and so on; totals still
count everything). panel, hover, slot_text, sources, bazaar_panel, use_box, use_orders and
hide_maxed default on. use_orders counts shards in your own Bazaar buy orders, still open or ready
to collect, as bought: the panel says how many levels they cover and the hover how many are on
order. They never make a level ready. Orders come from `items.bazaar_watch`; when a cancelled order
could not be told apart they are left out until you open your orders again. In a co-op only orders
whose setup line you saw count, since the menu lists everybody's. require_shift defaults off. rows defaults to 5 (1–12), subject to nine lines
including the header and hint. sort defaults to next, with max, level, name and cloak available.
The `cloak` switch starts on and hides only the reward row when turned off.
price_source defaults to insta_buy. buy_order uses the instant sell quote and none hides
coins. stale_hours defaults to 24 (1–720) for the box age hint.

### Not verified yet

Record single, maxed and mass syphons, any leading icon, whether each attribute gets a
line and the `and N more...` suffix. Capture a real attribute toggle, active Search lore
(currently tried with the Hunting Box query pattern), the Bazaar title and page counter,
Advanced Mode off and locked below 30 unique attributes. Check tooltip clearance beside
both menus. Kysha's permanent unlock message, Bazaar shard item names and any requirement
lines still need examples.

## Honeyhives (#589)

Honeyhives is SAFE and on by default. **No mark and no line until you click your first hive or pick Honeyhives** with B
([What you are doing](everyday.md#what-you-are-doing-everydayactivity), Marc 2026-12-30). In Torrhus Canyon (`foraging_3` or `torrhus_canyon`),
the client watches for visible bee nests within 32 blocks horizontally and 12 vertically.
A birch fence directly above marks a protected-tree nest. Missing overhead data limits
discovery to loot confirmations. Each profile remembers up to 64 positions across servers,
keeping confirmed hives ahead of older unconfirmed sightings.

A loot line goes to the nest you right-clicked in the past three seconds. Otherwise the
nearest known hive within six blocks wins, followed by a nearby nest from the latest scan.
Unmatched loot still counts.

**Live state.** Nests within 96 blocks with a clear line from your eyes show their honey level
(`VisibleBlocks.survey`). Level 5 is full, as in Skyblocker's highlighter, so a full hive counts
as ready even if you never looted it. A hive you can see that is not full never counts as ready,
whatever the timer says. What you see also narrows the refill time: empty after 40 minutes means
longer, full after 50 means no more than that. Out of sight the last seen state and the timer
take over; the state of a hive behind a wall is never used. A hive found full on arrival gives no
alert, only one whose timer was still running. A full hive that empties without a loot line
starts a new timer, which does not count for learning.

Some hives keep a honey level of zero whatever they hold (#1454). So zero counts only for a hive whose block has shown honey
before; for the others the timer decides. The text over a hive beats both: `Click to loot!` makes it ready and
`Refill in: 23m 10s` sets its countdown to the second. Both are remembered through a warp and a restart. A text you only read in
passing starts no round and no reminder as long as you have never looted a hive.

The estimate starts at 60 minutes (unverified). An unanswered click on a previously looted
hive raises the lower bound. A repeat loot at least a minute later lowers the upper bound.
With consistent bounds the timer uses the setting if it lies between them, else the upper one. A
lone upper bound below the setting replaces it. A lone lower bound exceeding the setting
adds a minute to that bound. Changing the setting resets both. A faster Beekeeper perk
shortens timers started during the perk by its stated percentage, normally 20%. The perk changes every
SkyBlock day, so one last heard on an earlier day no longer counts. Learning
converts those intervals back to ordinary time. Queen Bee immediately readies the most
recent hive looted within five seconds and excludes its next loot interval from learning.

**Listed places.** Eight places where a hive should be come with the mod, from
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, `hunt_places.csv`, built by `tools/foraging/build_places.py`).
Nothing is known about their state, so they are never ready, timed, saved or counted, and no reminder uses them.
**The next hive.** For half an hour after your last loot a line along known ground (`world.walked_paths`) leads to the next
hive: green to a ready one, grey to a listed place when none is ready. Hollow dots are mapped ground you have not walked
yet. The hives are visited in a round by walking distance, which only changes when a hive comes or goes out of turn, when you
leave one behind after a visit, or when you go another way. So two hives about as far away do not take turns. Line, beam,
“Next hive” on the card and `honeyhive_nearest_ready` always mean the same hive, also beyond `range`. While
[another guide](combat-fishing.md#one-line-at-a-time) leads there is no line, they mean the nearest one, and the round goes on afterwards. The line may end below
the hive, since it hangs on a tree. It says nothing about dangers on the way. While no way is known for a moment, as in a jump, the last one stays for about two seconds. Outside a round, where no known way leads or
with `beam` off, there is no line and the nearest hive counts, as the crow flies.

For half an hour after a loot, while no known hive is ready, “Honeyhive?” marks the next listed place and the card shows
“Look at” with distance and direction. Its look is `mark` ([marks](marks.md)), `beam` applies. `show_unknown` marks those within `range` with “Not checked” at any time.
A nest seen or looted within 10 blocks replaces the place: a hand reaches about six blocks, and the listed places are
at least 24 apart. A place where you stood for two seconds without a nest is left out until the game restarts.

Up to 24 nearby hives get depth-tested outlines and minute labels. Only Ready labels and
one beam over the next ready hive (outside a round the nearest, within `range`) can show through walls. The locations are fixed public
places, and readiness comes from your own history or from what you saw. The card shows ready versus known, nearest or
next hive with its direction, next and all-ready times, session counts and the current speed bonus.

The first ready hive prompts a line and ping. When all looted hives are ready and at least
two positions are known, a title appears. A shared five-minute throttle survives travel and
restarts. Optional reminders elsewhere use only local all-ready chat with `/warp torrhus`
as plain text. No reminders appear in dungeons, Kuudra, the Rift or outside SkyBlock.

### Settings

Under `foraging.honeyhive.`, `enabled`, `labels`, `beam`, `remind` and `queen_alert` default
on. `show_unknown` and `remind_elsewhere` default off. `range` defaults to 64 (16–128) and
`refill_minutes` to 60 (5–240). `ready_color` defaults to `FF55FF55` and `waiting_color` to
`FFAAAAAA`. Use six RGB or eight ARGB hex digits. Invalid colours use the defaults.

### Values and rules

All names below use the `foraging.` prefix.

| Values | Meaning |
| --- | --- |
| `honeyhives_known`, `honeyhives_ready`, `honeyhives_unknown` | Profile positions, ready confirmed hives and unlooted sightings |
| `honeyhive_next_ready`, `honeyhive_all_ready` | Seconds remaining. Next disappears when any are ready or none have been looted. All reaches zero when none are waiting. |
| `honeyhive_nearest_ready` | Straight distance in metres, to one decimal place, to the ready hive you are led to in the canyon: the next one of the round after a loot, else the nearest |
| `honeyhive_refill`, `beekeeper_refill_fast` | Current refill in seconds and whether the speed perk is active |
| `honeyhives_looted`, `queen_bee_procs` | Session counts |
| `honeyhive_scan` | `ok`, `scan_limited` or `off_island` |

`honeyhive_looted` supplies `x`, `y`, `z`, `matched` (click, nearest, scan or none),
`since_last` in seconds and `fast`. Unknown coordinates or intervals use -1.
`queen_bee` supplies the same coordinate fields. `beekeeper_buff` supplies `perk` and
`refill_fast`. `honeyhive_ready` supplies `ready`, `known`, `all` and `where` (island or
elsewhere) on first and all-ready transitions even when the reminder is throttled.

### Not verified yet

Use `/sbu record` in Torrhus Canyon to check the following.

- Follow the line for a whole round: whether it can be walked everywhere and ends within reach of each hive.
- Capture the loot line on a full hive and any response or silence on an empty one.
- Measure the refill time with and without the Beekeeper buff.
- Check that a hive's honey level reads 5 when full and drops after your own loot, and whether it differs per player.
- Visit the eight listed places, which we have not checked in the game. Note missing hives and any that are not listed. Check protected trees and whether `blockAbove` reports their birch fences.
- Stand beside a hive and compare the text over it (`Click to loot!`, `Refill in: …`, known from Skysoft and Safari Patron) with our label. Note a hive whose text says ready while its block looks empty.
- Capture the Queen Bee message and identify which hive it refills.
- Capture `New buff: …`, including any icon before Critters, and the new-day message. Determine whether the rotation follows SkyBlock days or real days.
- Check whether any Honeyhives exist outside Torrhus Canyon.

### Not done yet

This feature has no click-to-warp or command execution. Honeycomb quantities, loot breakdowns
and profit are outside this tracker. Other perk reminders belong to “Lottery and Beekeeper reminders”.
The bee nests of the Critter Safari belong to [its own helper](#critter-safari-foragingsafari).


## Huntrap guard (#598)

SAFE and on by default on every SkyBlock island. With an empty cursor in the Hunting
Toolkit, a pickup, shift-click or number-key swap on a trap marked `Status: EMPTY`
stops locally. Chat names the trap and explains how to proceed. Repeat within 3 s
to let your click through. The guard sends nothing and never clicks for you.

Use `foraging.huntrap_guard.enabled` to switch it off. To exempt individual tiers,
set `foraging.huntrap_guard.allow` to comma-separated IDs or names, for example
`RETIA_BASICA, astral huntrap`. Matching ignores case. Use names for plain menu icons.

| Value or trigger | Meaning |
| --- | --- |
| `foraging.huntrap_blocked` | Stops this session, starting at zero. Confirming leaves the count unchanged. |
| `foraging.huntrap_last` | Last stopped trap name, absent until the first stop |
| `foraging.huntrap_stopped` | Fires on each stop with `trap`, `id`, `tier` and session `count` |
| `foraging.huntrap_confirmed` | Fires on a repeat with `trap`, `id` and `tier` |

Plain icons report an empty ID. Known IDs give small, medium, large, greater or
astral as the tier. Unknown tiers are empty.

### Not verified yet

Record the live toolkit title including page suffixes, the exact empty status line,
other status words, whether slots carry `RETIA_*` IDs and what clicking an empty trap does.

## Queen Ant (#611, `foraging.queen_ant`)

SAFE and enabled by default in Torrhus Canyon (`foraging_3` or `torrhus_canyon`).
The whole chat line `You destroyed an anthill, angering the ants inside!` starts
a search centred on where you stood. The nearest new visible body tagged
`Queen Ant` wins. Queens already present are excluded. Both strings come from
Skysoft's QueenAntWarning.kt. Its 3 seconds and 10 blocks are estimates.

Under `foraging.queen_ant.`, set `search_seconds` (1–10) and `range` (4–24 blocks).
`title`, `sound` and `direction` default on. A find gives one small notice with
distance and arrow, and one sound. Turning off the title uses a line
instead. Enable `missed_line` for “No Queen Ant” on timeout (off by default).
`outline` and `line` default on, and `mark` ([marks](marks.md)) starts with the name, health when shown and distance.
All three respect depth. The line moves with each mob read.

Tracking ends on death, two seconds without a sighting, or beyond three times
the range. Leaving the canyon or switching servers clears marks and searches.
Breaking another anthill while tracking only increments the anthill count and
fires its trigger. A new break during a search restarts the window.

Values under `foraging.` include `queen_ant_active` (false when idle),
`queen_ant_distance` in metres, `queen_ant_direction` (for example `6m ↗`) and
`queen_ant_health` when shown. Divide `queen_ants_session` by `anthills_session`
after the first break for your observed rate. Missed sightings can lower it.
Counts survive a warp. They reset when the feature is turned off and when a different
known profile appears.

Triggers under `foraging.` are `anthill_destroyed`, `queen_ant_found` with
`distance`, `seconds_after` to tenths and optional `health`, `queen_ant_missed`,
`queen_ant_killed` with whole `seconds` since detection and `queen_ant_lost`.

### Not verified yet

Record the exact 26.x line and whether it appears in chat or the action bar.
Check the level, health format and parsed name. Measure spawn distance, delay
and lifetime. Check whether kills or catches (lasso or trap, if possible) fire
`MobDied` and capture any catch message. No reference reads a catch line yet.

## Phantom sounds (#621, `foraging.phantoms`)

On by default across Galatea (both `galatea` and `foraging_2`) and the Critter Safari.
Turn either place off with `galatea` or `safari` under `foraging.phantoms`.
Only local playback changes. Relative UI and alert sounds pass through, and other
features still receive watched sounds before filtering.

| Group | Exact ids after `minecraft:entity.phantom.` | Default |
| --- | --- | --- |
| `flaps` | `flap` | `mute` |
| `cries` | `ambient`, `swoop` | `thin` |
| `hits` | `bite`, `hurt`, `death` | `keep` |

Choose `keep` for normal playback, `mute` for silence or `thin` to hear the first
play and drop repeats of that same id for `gap_seconds` (4 by default, 1–60).
A swoop can still warn you immediately after an ambient cry.

`phantoms.active` means rules are in force. If the hook is missing or fails,
`phantoms.available` is false and playback continues. Widgets and rules can read
`phantoms.quieted` for the session and `phantoms.quieted_total` for the profile.
Use `/sbu tracker reset phantoms` to reset the session.

### Not verified yet

- Record which ids Phanpyres, Phanflares and other Galatea and Safari mobs play,
  how often, and any custom or resource-pack ids outside the six listed above.
- Listen in Torrhus Canyon and elsewhere. Neither reference includes the canyon,
  so this feature leaves it alone.
- Check whether hit and death feedback helps and whether four seconds suits cries.

## Floor Drops (`foraging.floor_drops`)

On by default (SAFE) on Galatea, including Moonglade Marsh, in Torrhus Canyon and in
the Critter Safari. Green `minecraft:happy_villager` sparkles mark the block containing
the particle at y − 1, the offset Skyblocker uses. Blocks with centres within 1.5 blocks
horizontally and one vertically share a spot. We process up to 200 sparkles per second
and keep 16 spots, dropping the oldest first.

A sparkle alone is not marked. While there is one to check, we read item displays within 48
blocks: exactly three of string in one block are a Floor Drop, the check Skyblocker and Skysoft
use. The box moves to that block, stays while the strings do, even without new sparkles, and
goes at the next read once they are gone. If displays cannot be read, or `confirm` is off,
sparkles are enough.

The filled amber box and optional “Floor Drop” distance label both respect depth.
There is no beam or tracer. Marks outside range or without a known player position
stay hidden. A mark expires after the last sparkle or sight of its strings, clears on use or break of its
block or the block above, and clears when you change islands. The pickup line
(`foraging.shards.floor`) removes the closest spot within four blocks of your feet.

**Places on the Safari.** Sparkles only show close by. Once you pick up a Floor Drop on the Safari, an amber line leads
to the next place where drops can lie, in walking order along [known ways](combat-fishing.md#walked-paths-worldwalked_paths),
with the words “Look for drops” there. It is no mark of a drop: there is no box, and nothing says that one lies there now.

- A pickup starts it, or `/sbu drops` at any time (`/sbu drops stop` ends it). Seeing or passing drops does not, so whoever ignores them sees nothing new.
- It ends five minutes after the last pickup or command, and when you leave.
- A place counts as looked at within six blocks with nothing in between, within two blocks in any case, and where the way ends.
  It is not named again this visit. Whether a drop comes back there is not known.
- A marked drop that you have had in sight comes first: the line is gone until that drop is taken or out of range. A drop
  behind a wall changes nothing, so the line does not give it away.
- It also gives way to a running Hideyho search, a thrown capsule and [a guide that goes first](combat-fishing.md#one-line-at-a-time), such as `/sbu area`. With a Fairy Soul hunt or the relics the one that led first goes on.
- Without a known way, or with `world.walked_paths` off, there is no line and no sign.

113 places come with the mod, from [SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, `hunt_places.csv`,
built by `tools/foraging/build_places.py`). They stand at the height of the paths beside them and some are only three blocks apart,
so each is where the mapper stood near a drop, not the block of the drop. There may be more.

Under `foraging.floor_drops.`, `range` defaults to 32 blocks (8–48), `linger_seconds`
to 20 (5–120) and `min_particles` to 1 (1–5 within five seconds). Raise the threshold
if unrelated sparkles cause boxes. Changing it clears existing spots. `mark` ([marks](marks.md))
starts as an outline without a name. `confirm` and `places` (the line on the Safari) default on. Set `color` to six RRGGBB digits or leave it blank for amber (`FFB454`).

Under `foraging.`, `floor_drops_nearby` counts confirmed spots in range and
`floor_drop_distance` gives the nearest distance to one decimal. Both clear when none
are in range. `floor_drops_found_session` counts pickup lines since activation, even
without a spot. If `floor_drops_available` is false, particle capture is unavailable
and the feature stops at startup. `floor_drop_seen` fires once on confirmation with
block `x`, `y`, `z` and `distance` when known. `floor_drop_found` carries `shard` on pickup.

### Not verified yet

Record the particle ID, offset, spread and repeat interval. Minimal particle settings
may suppress sparkles before capture. Check other green sparkles for false marks,
that all three strings sit in one block, visibility behind walls, drop lifetime and spawns in all three areas. Capture pickup
lines with counts, plurals or non-shard rewards if they exist. Only the single-shard
form has a reference.

On the Safari: whether drops lie near the 113 places, how far beside them, whether a taken one comes back during a
visit, and whether five minutes suit a tour.

## Critter Capsules (`foraging.capsule`)

On by default (SAFE) in the Critter Safari. The throw message opens a Capsule card for
the oldest pending target. A repeat throw number counts consecutive escapes of that
kind since its last catch this session. After three results the meter estimates time
left from the last 20 catches and escapes of that kind on this profile. Until then
the timer counts up. “Any moment” means the usual time has passed. The final result
stays for three seconds. The details key shows catches out of throws and both inventory counts.

### Aiming (`foraging.capsule_aim`)

On by default. With either capsule in hand and a critter roughly ahead (25 degrees, 50 blocks),
a line shows the flight from your eyes and turns with the crosshair every frame. It ends at the
first critter it meets, which gets a filled box, or at the first block, which gets an outline. Both
take the shard rarity colour of the critter (blue without one). Walls hide everything and stop the
path. Under `foraging.capsule_aim.`, `path` is `critter` (default), `always` or `off`; `target` and
`landing` default on. `capsule_aim` and `capsule_aim_distance` name the critter in the way and
how far along the path it is.

The curve is a fitted estimate within 0.14 blocks of Skyblocker's preview over 50 blocks. It
corrects itself: when your own capsule is read in the air (its item display, within 2.5 seconds
of your throw, new since then and within 0.6 blocks of the line sideways) the real fall is
compared with the estimate. From five samples on, the median of the last 30 scales the curve. The
samples are saved per profile (`aim` in the tracker).

### Hiding capsules (`foraging.capsule_filter`)

Off by default. `flying` hides capsules in the air `near` you (default), `always` or `off`; `near`
sets the distance (2 blocks from the camera, 0.5–6). A Masterful capsule is only ever hidden near.
`dropped` (on) hides plain capsules lying on the ground, never Masterful ones.

### Settings

Under `foraging.capsule.`, `marker`, `skip_sure` and `result_card` default on. `mark` ([marks](marks.md)) can add the name.
A blank `color` uses the critter's shard rarity, or blue with `rarity_colors` off or for an
unknown critter. RRGGBB overrides both. `crosshair_line` (off) draws a line from the crosshair to
the capture spot. Five catches
without a single recorded escape hide that kind’s marker until the first escape.
`timeout_seconds` defaults to 20 (5–60). `low_capsules` defaults to 3 (0–64, zero
disables it). Once the plain count falls to the threshold or below, five seconds
with no pending attempt give a missed capsule time to return. One quiet line appears
if still low. The count must rise above the threshold to arm it again.

### Values and triggers

Under `foraging.`, `capsule_target`, `capsule_throw` and learned `capsule_seconds_left`
follow the oldest attempt. `capsule_state` reads catching, caught or escaped.
`capsule_marked` counts marked attempts. `capsules_left` and `capsules_masterful_left`
appear after an inventory snapshot. `capsule_thrown_session`, `capsule_caught_session`,
`capsule_escaped_session` and `capsule_catch_rate` summarize the session. The percentage
uses only known results and appears after the first one.

`capsule_thrown` carries critter, throw and marked. `capsule_caught` and
`capsule_escaped` carry critter, throw, seconds and that kind’s profile totals for
caught and escaped. `capsules_low` carries left.

### Rules

Only visible name tags seen within the preceding three seconds qualify. A recent
throw direction breaks ties, otherwise the closest matching tag wins. The fixed
box uses the matching visible body or sits under the tag. Neither box nor label
shows through walls or beyond 48 blocks. No tag means no mark. Up to eight throws
can wait at once. Results close the oldest matching throw. Overflow, timeout,
leaving, switching profile or disabling quietly drop pending attempts without
adding a result. Nothing is sent, clicked or hidden.

### Not verified yet

Record the island mode `safari`, both item IDs and the three [chat lines](game-state.md#critter-capsules)
word for word with any leading glyphs, for both capsule types. Masterful attempts
currently require the same messages. Check whether armour stands supply the tags,
what comes between icon and name, whether names match chat, whether tags disappear
during capture and how high they sit above bodies. Check marker height, escape
location, timing by kind, missed capsule return and delay, and whether another
player’s throws produce messages for us. Miss, return, flee, title, action bar
and item lore text have no declared patterns. For aiming, check the drawn line against where
capsules land, that a flying capsule is an item display with the capsule's item ID, and after five
throws `aim` in the tracker file (1000 means the estimate was right).

### Not in this run

No bestiary, key bind, command, click or sound. Critter lists and the per-biome checklist
belong to the Safari card below. Critter highlights,
Honeybug hives, Hideyho and the Safari event belong to `hunt-safari`. Shard counts
and values stay with `foraging.shards`.

## Plants (#638, `foraging.plants`)

On Galatea, look for magenta Lushlilac bushes and cyan Sea Lumies in Moonglade Marsh.
In Torrhus Canyon, purple marks show Ruby Veilshrooms. The [block IDs](game-state.md#foraging-plants-638)
come from Skyblocker. This read-only feature is on by default. Boxes and distance labels
respect walls. The nearest 48 spots can be marked at once.

Plants in plain sight are found up to 96 blocks away, at any height within that range. The search
(`VisibleBlocks.survey`) goes round the loaded chunks, two per tick, and only reports a plant once
nothing stands between it and your eyes. Skyblocker scans every loaded chunk; we do not count
or mark what you have not been able to see that far out. A far plant keeps its last seen
state until it is in sight again.

Close by, a scan reaches 32 blocks sideways and 12 up or down and has the last word there. Spots stay in memory beyond that
scan until you move more than 64 blocks away, a scan covers the spot and finds it gone,
a server update replaces it, or you leave the island. Server updates also add regrowth.
A change in pickle count alone appears on the next scan. Experimental `Mobs.blockCount`
reads the placed block's own pickle count. By default, only stacks of three or four
qualify. Unknown counts still get a mark without the multiplier.

Breaking or using a marked plant hides it immediately. A disappearance or lower count
within two seconds confirms one pick. Otherwise the mark returns. The Plants card below
Critters shows the total, each kind's count and nearest distance and direction, then
confirmed picks if any. It disappears with the last mark.

### Settings

Under `foraging.plants.`, `lushlilac`, `sea_lumies`, `veilshroom` and `card` start on.
Changing a kind or `sea_lumies_min` (3, range 1–4) updates marks immediately.
`range` (32, 12–32) sets horizontal scan reach. `memory_range` (64, 16–128)
limits retained spots. `far_range` (96, 0–160, 0 turns it off) sets the search in plain sight.
`mark` ([marks](marks.md)) starts as an outline. With the name chosen, `labels` (3, 0–10) names the nearest marks, except Lushlilacs. `beam` (off)
adds one narrow depth-tested column at the nearest mark.
`lushlilac_color`, `sea_lumies_color` and `veilshroom_color` accept RGB or ARGB hex.
Blank or invalid input restores FF55FF, 55FFFF and AA00AA respectively.

### Values and rules

Plants publishes `plants_nearby`, `lushlilacs_nearby`,
`sea_lumies_nearby` and `veilshrooms_nearby` under `foraging.` for the marks shown.
`plant_distance` is the nearest distance to one decimal and absent with no marks.
`plants_picked_session` counts confirmed picks since activation. `plants_available` reports
placed scan support and `plant_counts_available` reports count support, false with unknown
Sea Lumies counts. `plant_seen` fires once per position per island visit (kind, x, y, z,
count when known). `plant_picked` carries kind and amount when the count drop is known.

### Not verified yet

Record all three block IDs live, decorative look-alikes, break versus use, replacement
states and regrowth times. Check whether Sea Lumies yield one pickle or a whole stack,
whether counts read 1–4 and how many turn up beyond the near scan.
Identify the source of Veilshroom Bunch before adding a mark.

## Desert Temple (`foraging.desert_temple`)

Near the glass floor, press the numbered buttons from lowest to highest. Blue marks the
next button and pressed buttons dim. The numbers stay after the last press until the
wheel indicates an open door. Within 10 blocks horizontally of the statue room centre,
follow the arrows labelled Bird, Snake, Frog and Fly. Walls hide the marks. There is
no card or alert, and the helper never clicks or turns anything.

We re-implemented the puzzle using map coordinates, stained glass and the fewest-first
rule from Skyblocker `DesertTemplePuzzle.java` (LGPL-3.0). At y 42 we follow glass
connected by sides to (-612, 42, 227). The player's feet block must be within eight
levels and every connected block at least two blocks inside the scan boundary. A partial
read keeps the last complete solution. Only a changed patch needs a new count.
Only colours with both glass and a button get numbers. Equal counts get a `?` on
each number in wheel order, starting at brown. Press tied buttons in either order.
We ignore repeats on the same button within 250 ms and assume a wrong press restarts
the sequence. Progress tracks local clicks without server confirmation.

### Settings

Under `foraging.desert_temple.`, `enabled`, `floor` (numbers), `progress` (track presses
and colour numbers) and `statues` (names and arrows) start on. Hiding numbers keeps
the values. With progress off all numbers are white. `range` sets horizontal floor
range and scan reach, 20 blocks by default, adjustable from 12 to 32.

### Values and triggers

`foraging.temple_order` lists colours separated by commas. `foraging.temple_next` is
the next label number when known and `foraging.temple_pressed` counts correct presses.
`foraging.temple_ties` counts tied colours and `foraging.temple_other_glass` counts
blocks without a matching button. `foraging.temple_open` is absent until the wheel
is seen, then false while shut and true once open.

`foraging.temple_wrong` carries `expected` and `pressed` colour names.
`foraging.temple_done` carries `presses` on the last button. `foraging.temple_open`
fires on opening with `seconds` since the first correct press of this attempt if known.

### Not verified yet

Record a run on an unfinished profile. Marc's profile may already have the door open.
Check whether it resets per server or stays solved per profile.

- Confirm the sidebar says `Desert Temple` at the floor and `Torrhus Springs` by the statues.
- Check the floor fits the scan, which colours occur and whether any lack buttons.
- Identify the wheel centre at (-612, 47, 233), its change on opening and the button
  block ID. Check label placement. We infer opening only when previously seen stained
  glass disappears in a complete scan covering the wheel. If it is never glass, the
  door stays unknown and numbers may remain even when open.
- Check wrong-press resets and capture any chat on correct presses, mistakes or opening.
- Identify the statues, how they turn and whether solved statues can be detected.
  Arrows currently stay up in the room even after solving.

## Forest Temple terracotta (`foraging.terracotta`)

Turn the 16 orange glazed terracotta blocks on the floor to match the wall. Blue
`Right ×1` and `Right ×2` mean right click once or twice. White `Left ×1` means left click once.
A label disappears as soon as the next scan sees the correct facing.

Skyblocker's `TerracottaPuzzle.java` supplies the coordinates and direction mapping.
Both grids span x = -633 to -640. Each column pairs by x. The wall at z = 85
uses y = 66 and 65, paired respectively with z = 76 and 75 on the floor at y = 59.
Wall north, east, south and west require floor west, south, east and north respectively.
If either block is missing, different or lacks a facing, only that pair loses its label.

Under `foraging.terracotta.`, `enabled` and `labels` default on. Turn off `labels`
to keep just the values and trigger. Turn on `reverse` to swap the single clicks
if right click turns anticlockwise. A half turn always uses two right clicks.

On Galatea the feature checks position every 10 ticks. Within 16 blocks horizontally
and 12 vertically of (-636.5, 62, 80), it requests the shared four-tick placed scan
with reach 16 and vertical range 8. The sidebar area is irrelevant. Each update
fills one of two reusable 32-entry arrays in a single pass. Unchanged facings skip
board and label work. The feature makes no world reads of its own.

`foraging.terracotta_available` says whether the scan and `Mobs.blockFacing` work
in reach. If false, labels and progress disappear. Complete reads publish
`foraging.terracotta_left` (wrong blocks), `foraging.terracotta_clicks` (minimum
clicks) and `foraging.terracotta_solved`. A complete unsolved board starts the timer.
The first subsequent complete match fires `foraging.terracotta_done` with elapsed
`seconds`. Arriving at a match is silent. Leaving reach, changing island or server,
or disabling the feature forgets the run.

### Not verified yet

Use the optional `forest_temple` step to record all 32 coordinates, row pairing,
block IDs, direction mapping and click directions. Check wall coverage from every
floor position at reach 16 and vertical range 8. Note the sidebar area, any completion
chat and whether solving or opening the Temple resets or replaces blocks.

### Not in this run

The player handles all clicks and rotations. The feature sends no packets, reads
no completion chat and adds no HUD card, route, donation guidance or Tilus hints.

## Critter Safari (`foraging.safari`)

On the Safari, visible critter tags get an outline and distance label until you catch
that kind. Live marks stop at walls. A Sparkling tag gets a gold mark and one short
alert per tag ID each run, even for a caught kind. Sightings expire after three seconds.
Enable the hidden Safari card in the HUD editor to see the active search, Sparkling
and nearest new critter, plus kinds caught. It stays quiet between sightings and searches.

The card also names the biome you are in and what is left there this run, rarest first
(“Icy: 5 left · Wumpa, Troodon, Nozzlenose”). The biome is the game's own (F3 shows it):
`hypixel:cavern`, `forest`, `haunted`, `icy` or `icy_caves`, so it is right on entry. `hypixel:torrhus` is the centre,
where nothing is listed. For any other id the sidebar area counts when it names a biome, else the nearest tagged critter
within 32 blocks, else the last biome known. The ids come from the code of Skysoft and Skyblocker and are not checked live. The 37 critters, their biomes and rarities come from NotEnoughUpdates-REPO (MIT).

**The centre** (`signs`, on): each of the four ways out carries the name of its biome and how many kinds you still miss
there, grey once all are caught. The labels show through walls, since the ways are always the same. When you come back
with a catch, the card lists what is left per biome. The four points come from SkyHanni-REPO (MIT).

The ice over your screen in the Icy biome is [`performance.frost`](performance.md).

**Skip key** (“Skip to the next place”, not bound, in Minecraft's key settings): checks off the place a line leads you
to and goes on to the next. It serves Hideyho, critter places, honeyhives and Floor Drops.

A [locked slot](prices.md#slot-locks-436-itemsslot_lock) lets go of Shining Coins in the Haunted biome, where they are thrown into the water.

**Critters without a tag** (`untagged`, on) are marked too: the Rockmite mound in the Cavern, Hideonfloor (a green
shulker or its box, moving or not) in the Forest, Bloodbat in the Haunted biome. Only what the game draws counts, in
the biome it belongs to, and not until that biome is known. They follow the same rules as
the other marks: kinds you still miss, in range, stopped by walls. A tagged critter is marked once. The card never
names one, since it cannot tell whether a wall is between. The signs come from Skyblocker (LGPL-3.0-or-later).

**Duplico is left out on purpose.** Skyblocker finds it by how many ticks its display takes to move, which no player can
see. Its disguise is the puzzle, and we reveal nothing the player cannot see ([rules](research/hypixel-rules.md)).
Once it shows its name it is marked like any other.

**Honeybug nests** (`nests`, on): bee nests in the Forest get an outline once you had them in sight, never before; the
nearest one says “Honeybug?”. A right click takes a nest off for this visit. The first one you search begins a round: a
line leads to the next nest you have seen, along known ways, until two minutes after the last click. A Hideyho search has
the line first. All of it ends when you catch a Honeybug, unless `mark` is `all`.

Keep Shards enabled for captures and shared finds. Each capture counts once regardless
of shard quantity. The card prefers Captured Mobs from the sidebar. Leaving, changing
server or switching profile starts a fresh checklist.

“No peeking!” starts the timer and marks where to look. 20 places come with the mod, from
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, `hunt_places.csv`, built by `tools/foraging/build_places.py`).
Your own finds on this computer, shared across profiles, come on top. Each replaces the listed place
nearest to it within six blocks; listed places are never saved or counted as known. We save
the nearest Hideyho tag within 12 blocks or use your feet, merging finds within four
blocks and keeping 40 places. The last find is excluded.

A line leads to the next place along [known ways](combat-fishing.md#walked-paths-worldwalked_paths), and the places are
visited in walking order. Marks, beam, line and card follow that one choice. It is worked out again only when you check a
place out of turn or go somewhere else. Where no known way leads to any place, or with `world.walked_paths` off, there is
no line: the nearest place comes first, then a short round over the others that counts climbing double. The line hides
while [`/sbu area`](combat-fishing.md#one-line-at-a-time) leads you; the marks stay. A [Fairy Soul hunt](combat-fishing.md#fairy-souls-worldfairy_souls)
hides its own marks and line until the search is over.
Only the next place has a beam and “Next Hideyho spot”.
When every place is checked off, only the timer stays.
Walking within six blocks checks one off unless Hideyho is within ten blocks of it. So does standing where the way ends,
up to nine blocks from it. Seeing his tag replaces place markers and line with his live mark and distance.

### Encounters on the Safari

**To do** (`encounters`, on): one row on the card for the biome you are in, gone when nothing is left. What it needs is
read from chat, your inventory and what you have seen.

| Biome | Row |
| --- | --- |
| Cavern | Gems you carry and have not placed, Gemzies out (three per opening; catches of others count when you get a loot share), Snoozle walls left, mounds you have seen |
| Icy | Wumpa in its cave, awake or enraged (for five seconds after the game says so), ice walls left (they need an Icebreaker) |
| Haunted | Candles lit out of 4, then the Doomspiral: seconds until a capsule can hit it, "catch now", "enraged, break the sensors" |

- A wall counts as broken only when you saw it stand and then saw its place empty. A place that was empty from the first
  look stays in the count without an outline: somebody broke it before, or the wall stands beside the listed block.
  A mound counts as there or gone once you had a clear line to its place. Walls near you get an
  outline that blocks hide. Walls go from the list when you catch their critter. Turn `mark` to `off` to have no outlines.
- The words also stand over the Doomspiral itself, and one line says "Catch the Doomspiral now". It rises for 6.7 seconds
  (134 ticks, Safari Patron; a Warden climbs out as long). Enraged lasts about five seconds by the wiki; the game's own
  "is enraged" line starts them again.

**Scrappy** (`scrappy_food`, on): "Eats Wholesale Wheat" over a Scrappy whose Hunter stands beside it, green when you have
the food. Luigi's eats Flavor-packed Fish, Jasper's a Lush Lily Pad, Reeves' Wholesale Wheat. The wiki says only that each
visit deals the foods anew; the pairs come from Safari Patron alone, which checked them by feeding.

**Trades** (`trades`, on): what Billy, Dennis, Harry and Melissa offer stays on the card for a minute and comes back, with one
line, when you find the item. A taken trade goes. The [Share key](everyday.md#share-key-everydayshare) offers it to the party
with its place; nothing is sent without your press.

**Ticket** (`ticket`, on): one line after 15 seconds at the start without a capsule in your inventory. The Safari Manager
sends you out after 30. Without a reading of the inventory there is no line.

Sounds for the Doomspiral and the ticket follow `sound` (off). The lines come from CritterMod (MIT) and Safari Patron
(Apache-2.0), which read them live, and stand on the wiki too ([keys](game-state.md#safari-encounters)). None of our
recordings holds a Safari visit. The places of the walls are CritterMod's; the wiki has the same three ice walls one block higher.

Left out: Wumpa's waking time (CritterMod says about 30 seconds, the wiki that it sleeps until a capsule hits it), its enraged
time (no source), the third Scrappy's food worked out from the other two (a guess), aim points for a Wumpa skip, and
anything that clicks, picks an item or holds back a throw.

### Safari visits (`foraging.safari_runs`)

Every visit with at least one catch is kept: how long it took, the kinds you caught, the kinds your group caught and what
the shards were worth. One small line sums it up when you are back out ("Safari: 21 kinds (12 yours) in 12m 4s, shards
worth 340k"), unless you left within a minute. `/sbu safari` lists the last five visits, how many kinds you get on average, and the kinds nobody caught in
the visits kept (30 per profile, on this computer only). The hidden "Safari visit" card counts along, with one row per biome.

- A kind counts once for everybody in the group, because each different critter gives the whole group its Hunting XP.
- The group's part is what the game shares with you ("LOOT SHARE!"). A catch that gives you no shard is unknown to us.
- **Who caught what:** those lines name the player ("from Finch catching an Areita", "for assisting Finch"). The card has a row per
  player, and `/sbu safari` says what each of them caught on the last visit. The names stay on this computer.
- The catches and their worth come from [Shards](#shards-384), so its price source, your profile's
  prices and its ignored shards count here too. With Shards off there is nothing to count.
- A reconnect to the same server goes on with the visit. A game closed in the middle ends it at the last catch, without a line.

Values: `foraging.safari_group_kinds`, `safari_seconds`, `safari_coins` and `safari_visits`. Trigger: `foraging.safari_ended`
with `kinds`, `own`, `seconds` and `value` (-1 without prices).

### Values and rules

All IDs below start with `foraging.`. `safari_captured` is the sidebar count when present.
`safari_captures_run` and `safari_kinds_run` count personal captures and distinct kinds.
`safari_biome` and `safari_biome_left` give the biome and how many of its kinds are left.
`safari_nearest_new`, `safari_nearest_new_distance` and `safari_sparkling` describe sightings.
`hideyho_searching`, `hideyho_seconds`, `hideyho_places_left`, `hideyho_places_known`
and `hideyho_distance` track the search and live distance in blocks.

`safari_new_kind` and `safari_sparkling` carry name. `hideyho_hiding` carries places_known.
`hideyho_found` carries seconds, places_checked and reason. A find or capture ends the
search as `found`, a shared Hideyho shard as `shared`, departure as `left` and the
local timer as `timeout`.

### Settings

Under `foraging.safari.`, `mark` defaults to `uncaught` with `all` and `off` available.
`range` (24 blocks, 8–48) and `max_marks` (8, 0–20) limit ordinary marks.
`sparkling`, `hideyho`, `hud`, `checklist`, `signs`, `encounters`, `scrappy_food`, `trades` and `ticket` default on, `sound` off. `spot_markers` (5, 0–10)
limits marked places. `spot_mark` ([marks](marks.md)) starts through walls; any other choice
removes the beams. `search_minutes` defaults to 5 (1–15). Hidden `spots_data` holds personal finds.

### Not verified yet

Record all three [Hideyho lines](game-state.md), including punctuation and the
`[MOB]` prefix. We reject `[NPC]`. Check his tag, round count, time limit and what
happens when another player finds him. No patterns cover expiry, another player's
find message, titles, action bar or sidebar area names. Confirm Captured Mobs, the
tag glyph and SPARKLING position, and compare tag names with `foraging.shard_gained`
for Mantis Shrimp and Hideyho.

Check that the four names stand over the right ways out of the centre and that a Shining Coin (`SHINING_COIN`) leaves a locked slot in the Haunted biome only.

Check that each critter without a tag gets one mark, that decorations gliding in the Haunted biome get none, and that
a nest loses its outline when you open it.
The biome ids come from the code of Skysoft and Skyblocker, not from a visit of ours.

The 20 listed places were not checked in the game by us, and there may be more. Note where he hides when it is at
none of them. No way on the Safari was walked by us on the live server: look for steps through walls, and for ways that
only open during a visit.

### Not in this run

No commands, clicks or outgoing chat. Moving Gimmiegold heads get a mark only with their tag.

## Park access quests (`foraging.quests`)

This follows Hypixel's own area unlocks, separate from mod progression. It stays
quiet in the Hub and The Park until a gate names a quest. The latest gate chat
or gate tag within 16 blocks opens that quest and marks earlier ones done.
The card shows for ten seconds when something about the quest changes and when you
arrive on its island: the Hub for the first quest, The Park for the others. The line and
the mark lead in between. A ✔ in Complete Objectives
lore or a Quest menu closes a finished quest. A ✖ corrects its done flag.
The helper never picks the next quest just because one finished.

The chain and amounts come from [The Park](https://hypixelskyblock.minecraft.wiki/w/The_Park)
and [Quests](https://hypixelskyblock.minecraft.wiki/w/Quests), 2026-12-22.
Levels describe the destination and stay off the card.

| Quest | Talk to | Area | Wiki request | Unlocks | Foraging |
| --- | --- | --- | --- | --- | --- |
| Foraging Tutorial | Lumber Jack | Hub Foraging Camp | 20 Oak Logs | Birch Park | I |
| Into the Woods | Charlie | Birch Park | 64 Birch Logs | Spruce Woods and Park Travel Scroll | II |
| A Helping Hand | Kelly | Spruce Woods | 128 Spruce Logs | Dark Thicket | III |
| The Campfire Cult | Ryan | Dark Thicket | Stand in the campfire for Trial of Fire I, then 256 Dark Oak Logs | Savanna Woodland | IV |
| The Rebuild | Worker Xavier then Melody | Savanna Woodland | 512 Acacia Logs | Jungle Island | V |
| Mole Problems | Molbert | Jungle Island | 512 Jungle Logs, then three traps to place | Galatea | XII |

Trial of Fire and Trials of Fire both match The Campfire Cult. Xavier also
matches Worker Xavier. The sidebar objective appears only when it names a
giver or the wood. If its progress target differs, the card uses both game
numbers. Stock values and alerts still measure plain logs against the wiki
amount. Hold the details key for unlocks and completed quests.

All switches under `foraging.quests.` default on. `enabled` controls the feature,
`card` the HUD and `marker` the NPC label. `count_sacks` adds known sack stock
to inventory. A question mark means inventory hasn't arrived. Missing sack
entries leave the inventory count alone and “about” marks estimates. `ready_line`
shows one small line on crossing the target, at most once a minute per quest.
Initial inventory and sack reads are silent. No input or chat is sent.

**The way there.** Once a gate has named a quest, a line leads along
[known ground](combat-fishing.md#walked-paths-worldwalked_paths) to its giver, also one you have never met. A live
tag comes first, then your own sighting, then a place that comes with the mod, marked “Charlie?” until you have seen
the NPC. The line shows whenever the giver is marked, also while you gather, and ends at the NPC.
While [another guide](combat-fishing.md#one-line-at-a-time) leads, only the mark shows.
Where no way is known, or with `world.walked_paths` off, only live tags and your own sightings are marked.
If the NPC is not at the ready-made place after two seconds within five blocks of it, that place is dropped for this
profile until the game closes. For The Rebuild the line goes to Worker Xavier, and to Melody once you have been within
six blocks of him, found his place empty, or the sidebar objective names her. An objective that names Xavier leads back to him.
On the other island nothing is marked and the card names the area.

The seven places in `data/foraging/park_givers.csv` are named nodes of SkyHanni-REPO's island graphs (MIT, commit in the
file), one block lower: where to stand, beside the NPC. Not checked live: record each giver's name tag, and
whether Worker Xavier stays after the hand-in.

Each profile stores its open quest, done flags and whether it met Xavier in `profile.<id>`, and its own
NPC sightings in `spots.<island>`. The live
label hides within six blocks. A beam and “seen here” label point to an earlier
sighting on this island when the NPC is out of view. Nearby sightings within
four blocks merge, with half-block precision and at most 16 spots per island.

Values under `foraging.quest_` are `name`, `index`, `npc`, `area`, `item`, `have`,
`need`, `ready`, `objective`, `done_count` (positive only) and the internal `card`.
Unknown values and closed quests publish nothing. Rules can use `foraging.quest_gate`
(quest, index, source chat/tag), `foraging.quest_ready` (quest, item, have, need)
and `foraging.quest_done` (quest, index).

Cost follows events. Only these islands request the shared mob scan. Gate tags
get a prefix check before matching. Inventory totals, objective reads and NPC
searches wait for an open quest. Shapes change only when their target changes.

### Not verified yet

- Record a fresh profile's gate chat and tags in each area, including “the The”.
- Capture each objective, arrow and progress line. Check all five wiki amounts.
- Capture the /quests title, item names, progress lore and SkyBlock Leveling task
  lore beyond line 14. Check when completion appears after a hand-in.
- Check plain NPC tags and CLICK lines, Xavier versus Melody, and the objective lines of the traps in Mole
  Problems after its 512 Jungle Logs (wiki, Molbert and Quests).
- We assume plain logs only. Verify whether NPCs accept enchanted logs or take logs from sacks.

### Not in this run

No position list, route to an unseen NPC, outgoing /warp park detection or
warp-failure inference. The world module already reads `world.warp.locked`.
Level gates, Trial of Fire stages, Mole Problems trap progress, Hina's Chapters
on Galatea and other islands' quests are outside this helper.

## Not done yet

The [five tree patterns](game-state.md#foraging-trees-303) are observed in SkyHanni and Skyblocker. Record two Fig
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
appears. Gift logs entering inventory during chopping stay in Wood. Check their delivery.

## Frog Mask (`foraging.frog_mask`)

Wear the mask in The Park. After you break two Park logs or wood blocks within ten seconds
in the same wrong area, a small line says “Frog Mask · Dark Thicket today”. The reminder
fires once per area per SkyBlock day, even if you change servers. Changing areas, taking
off the mask or warping clears the pair of breaks. A carried mask and clicks do nothing.

The reminder compares the helmet lore with the sidebar only for Birch Park, Spruce Woods,
Dark Thicket, Savanna Woodland and Jungle Island. Elsewhere it stays quiet. An unfamiliar
region goes to the unparsed report and can still appear in the expanded Wood card. The row
shows the region and time left, in the success colour when the names match. It never opens
the card. At midnight the old region disappears until the lore changes or 15 seconds pass.
Only fresh breaks can warn.

**Live check pending.** Only Dark Thicket and Jungle Island have lore examples. Record
The Park across SkyBlock midnight to check possible regions, exact sidebar names, bonus
coverage in caves and small areas, lore refresh delay and how many local breaks a tree
axe produces. The optional Frog Mask playtest checks the line and expanded row.

## Tree gifts (`foraging.tree_gifts`)

On Galatea and Torrhus Canyon a complete gift becomes one chat line. It shows the tree,
your percentage, the server's reward count and every bonus drop. Hover for the original
messages and reward details. Turn off **One line per tree gift** to keep the full chat.
The mod shows a small line for bonuses below 1% base chance if the summary didn't appear.
For example, Sweep Booster qualifies on Fig (0.5%) but misses the cutoff on Mangrove (1%).

The tree card adds the bonus to your share and hints at the next threshold. At 10% you
earn a gift, at 20% you get 50% more, and at 33% you get 100% more. Hold the details key
on Wood for each tree's gift count, equivalent whole trees (shares added up) and mean share.
With coin values on, **Tree gifts** uses the Wood price choice and lists unpriced drops separately.
**Whispers/h** counts Forest and Desert Whispers from gifts and says when the next Heart of the Forest upgrade is paid for.
Rates need 20 seconds of activity. Logs stay in Wood. Gift XP and whispers have separate
counters so skill XP stays unchanged.

Only a bordered header with your contribution starts a count. A timeout after four seconds
or a warp saves the confirmed part once. Unrecognized chat, clicks, signed lines and blocks
over 24 lines stay visible. A chance alone awards nothing. A range needs a matching inventory
gain or sack row within its maximum. A bonus already in the hover counts once.

**Optional live check.** Cut three trees, hover each summary and compare the drops with
the sacks. Record the order, blank lines, icons, Helix and Desert Whispers, whether fixed
amounts are awarded or potential, and whether bonuses repeat in the hover.

## Tree timers and next tree (`foraging.tree_regrow`)

Nothing shows until you have cut down a tree. From then on each fallen tree of that kind carries a countdown, trees
you can see standing get a quiet green outline, and a line leads to the next one. All of it ends two minutes after your
last log, or ten while you hold an axe. A warp or another lobby starts anew: every server has its own trees.

**What counts as down.** A half cut tree has no timer. A tree is down when its progress tag reaches 100%, when the tag goes
together with the last logs, or when the chat gives you a share. That covers thrown axes and the extra logs of Sweep: which
log went by which means does not matter. A log near a fallen tree that it never had belongs to a neighbor. A half grown tree
that is cut again loses its countdown and is not offered until you can see a log at its trunk. Trees somebody else cut get a timer too if you had a clear view of them, but
never start the feature and are never called yours.

**The time.** "Back within 43s" is the longest it may take, "~27s" is about, "27s" is certain. Until you saw a tree come back, a small Fig
Tree gets at most 43 seconds, a big one and every Mangrove Tree at most 55. In Skyblock21, where they are from, the first log comes back
within 30 seconds, often sooner, and the rest takes 13 or 25 more (not checked live). Then your own trees count, per kind and size and per profile:
the middle of the last seven, certain from three that agree within two seconds. A Helix Tree has no countdown before the first
one you saw come back. "Soon" means the time is up and you can see that the tree is not back.

**The next tree.** The round goes by walking distance over trees that stand or are back within five seconds. If all are down, it is the one
that is back first. Trees with a Tree Protection Order are left out: cutting one costs a fine of
1,000 coins. The order is looked for on name tags and on text displays, since nobody recorded which it is. A known one stays left out for the whole visit,
unless an order could be read on that server and this tree showed none for 20 seconds from within 24 blocks in clear view.
It carries no countdown either. Known trees: 65 on Galatea
(`data/foraging/trees.csv`, Skyblock21, LGPL-3.0; orders from SkyHanni-REPO, MIT), and any other you cut down yourself
this session, which is how it works in Torrhus Canyon. A tree the mod does not know is not marked. Rebuild with `tools/foraging/build_trees.py`.

**What it looks at.** Only block changes the server sends, name tags, text displays, and a clear line from your eyes to a log, at most six
every half second. Whether a tree behind a hill stands is not known, and it is not marked as ready. Neither
is anything read from ground the server does not show: there a tree, or a wall on the Safari, would look like air.

**The warning** "The tree grows back where you stand" comes once per tree, and only when a log of it was in the very blocks
you stand in: four seconds before the first log, or from five seconds after the fall while you have not seen such a tree come back. Whether that hurts or only blocks is not known yet.

| Setting under `foraging.tree_regrow.` | Default | Effect |
| --- | --- | --- |
| `ready` | on | The outline on trees that stand |
| `line` | on | The line to the next tree. The mark on it stays when off |
| `warn` | on | The small line before logs come back in your place |

Values: `foraging.tree_regrow_left` (seconds until the first cut tree nearby is back), `foraging.trees_growing` and
`foraging.tree_next_distance` (blocks). All are absent while the feature rests.

The Park is left out: nothing shows that its trees fall and come back as a whole, and they have no progress tag.

**Needs a recording:** the real times, whether logs come back in steps, the text of a Tree Protection Order, and whether it is a name tag or a text display (a recording keeps those apart: `text` is a display).

## Clean tree view (`foraging.clean_trees`)

On Galatea (`foraging_2`) and Torrhus Canyon (`foraging_3`), floating wood and leaves can
cover the next cut. This SAFE feature defaults on because it targets short-lived block
displays. Real blocks, mobs, name tags and sounds stay intact. Nothing is clicked or sent.
The Park (`foraging_1`) gets only the spark filter. Rune filtering is off by default.

| Setting under `foraging.clean_trees.` | Default | Effect |
| --- | --- | --- |
| `enabled` | On | Enable the filters that apply here |
| `debris` | On | Hide floating blocks from cuts |
| `ghost_logs` | On | Hide newly seen log or wood displays near a recent axe trail |
| `axe_trail` | On | Hide Throwing Axe wax sparks on all three islands |
| `runes` | Off | Hide rune-shaped tree blocks, including suspected Barkshatter effects |

The filter covers log and wood variants for Fig, Mangrove and both Helix trees, plus
mangrove, azalea and oak leaves. Break debris must be level (absolute pitch at most
0.000001), with all three scales in 0.4–1.0 inclusive and at most 0.0001 apart.
Other finite shapes count as runes. Missing render state or nonfinite geometry stays
visible and is retried, even with every switch on.

The client sends the particle event to throw tracking before hiding sparks. It checks
for two wax-on particles, speed one on all axes, no spread and no distance override.
Only a matching packet needs a hand check (cached by stack identity) or, if needed,
a search within four blocks for an invisible armor stand holding a throwing axe.
This also catches nearby players' throws. Keeping sparks visible still lets the
ghost filter remember the last 128 matching points.

Ordinary break shapes follow `debris`. On first seeing any other known shape, the
ghost filter checks log and wood displays within 12 blocks of a trail point up to
120 ticks old. It skips leaves. The decision stays with the display, so a later
throw leaves previously classified decorations alone. A new rune in range can
still look like a ghost log.

The feature updates its plan on island or setting changes. The client tick picks it up
for the next frame without rebuilding chunks or scanning the world. Block IDs resolve
when the set changes. After a type and block identity check, a single primitive lookup
reuses the shape, ghost decision and counted flag. The cache clears on disable, world
change or before exceeding 4,096 IDs. A surviving display could be counted again after a reset.

`foraging.clean_trees_active` says a switch applies here. Every 20 ticks the feature checks
`foraging.clean_trees_hidden` (displays hidden since startup, including ghosts),
`foraging.clean_trees_trail_hidden` (packets hidden since startup) and `foraging.clean_trees_available`
(entity hook health), publishing only changes. A missing hook leaves vanilla drawing in
place silently. Check `/sbu status` or `/sbu diagnostics`. The Axe trail line shows hook
health and packet count. Stopping clears all four values.

### Not verified yet

Check the level and scale rule on Fig, Mangrove and both Helix trees, whether log variants
appear, and whether Barkshatter and other runes classify correctly. Watch for Throwing Axe
flight logs and Moonglade or Galatea decorations using these same displays. Measure FPS
at a busy tree. No recording confirms the ghost shapes yet. They may all be ordinary
break debris. Check the estimated 12-block radius on large cuts, whether falling logs
should stay visible, the packet signature across axes and whether The Park has ghosts.

### Not in this run

Fading, thinning real leaves (requires a chunk rebuild), muting tree breaks and
filtering displays in The Park are outside this feature.

## Starlyn contests

On Galatea (Agatha) and in Torrhus Canyon (Miria), the sidebar countdown alone stays quiet.
Gain local logs in inventory or sacks, or beat a collection record, to see time left and the
best score seen on this profile. The first inventory reading sets a baseline. A log gain is a
proxy for participation, so moving logs into inventory can also count. The card clears when
the timer disappears, expires, or the result arrives. A warp starts a fresh attempt.

The result shows points, bracket, estimated coupons and Forest Essence, the claim place and,
when known, the change from the previous record or best seen. A new personal best needs the
server's previous score line. Hover the summary for the original messages. The same rule pairs
collection records with Sweep increases and mid-contest records with encouragement. Missing,
interleaved, interactive or unrecognised lines stay intact. Disable `foraging.contest.compact`
to keep the full text while still tracking results.

**Daily bonus · Open** on the running contest's card: the first three contests of a real day pay extra Heart of the
Forest XP. No source says whether both hosts count together or when the day turns, so the row shows only with fewer than
three results from both hosts in the last 24 hours, which is right either way (`foraging.contest_bonus`). It never says
"used up", and it stays away for the first day, because earlier contests are not known. Contests played without the mod are not seen.

The tracker keeps five results per sister and each highest observed score. Feesh's
StarlynContests.kt gives 10 to 45 coupons in steps of five from Common to Special.
Forest Essence runs from 10 to 80 for Agatha and 20 to 90 for Miria in steps of ten.
No reference identified a claim confirmation or the inner tab rows. The claim location
stays in the summary and there is no separate reminder. Record both contests through
claiming with the tab widget visible to verify those lines and the block order.

## Quiet foraging sounds

Both switches start off. `foraging.fusion_quiet` silences the near and far firework blasts
at source volume 20 on Galatea. Other volumes and relative sounds keep playing.
`foraging.tree_quiet` scales the creaking death sound after the game applies volume limits.
Set `custom` for Galatea and Torrhus Canyon and `volume` elsewhere on SkyBlock.
Both start at 25% when enabled. Zero mutes and 100% leaves the sound alone.
Use the optional sound check to compare machine and ordinary fireworks and both tree levels.

## Starlyn coupon shops

In Agatha's Shop or Miria's Shop, **Coupons** ranks the current page by coins per coupon.
Compare a reward with **Sell coupons** to see whether spending beats selling. The top positive
reward is green if it meets the sale rate. Losses and zero returns are red. **Best now** marks
the highest positive trade you can afford when it differs from the top reward.

Hover a reward row for the stack resale value, coupon count, coins, each material cost,
and profit per purchase and per coupon. A quiet tint marks the best priced reward even
with the panel off, unless that reward loses coins. Verify the mark and tooltip clearance in both shops.

The header counts the matching coupons in your last inventory snapshot plus exact sack stock.
Until an inventory reading arrives the balance and affordability stay unknown. **x2** means
enough coupons for two purchases on an entry with a purchase prompt. Hover a row to see how
many coupons are missing, so the card stays narrow enough for GUI scale 4. Check other ingredients, coins, limits and unlocks yourself.

The reader takes the last Cost block through the next blank or trade prompt. A missing prompt
or a can't-afford message still allows comparison. Prize-only offers are omitted. A broken
cost counts as unread. Account-bound and unpriced rewards count as no resale. If a material
has no price the row names it and gets no rate.

For each stack, subtract coins and the purchase cost of extra materials from resale, then
divide by the coupon count. For example, a Ring must cover the Talisman first. The coupon's
own sale price is a separate row. Bazaar sales use instant sell or sell offer less
`items.sell_method.tax_percent` (125 basis points by default). Auction estimates take the lower
of lowest BIN and the one-day median when both exist, less the BIN listing fee and claim tax on the whole stack
(experimental `api.price.AuctionFees`, wiki rates; the duration fee is extra). NPC sale is the fallback.
Materials use Bazaar instant buy or lowest BIN. NPC valuation uses NPC worth throughout and
omits the coupon sale row.

**Slow** means the reward units you can buy exceed the listed Bazaar buy orders (instant)
or a day's estimated instant buys (offer, weekly buys divided by seven). The API interpretation
of the weekly fields needs verification. No estimate for auctions or missing books.

Under `foraging.coupons`, `enabled`, `panel` and `baseline` start on. `rows` limits rewards
to 6 by default (1–14). `price` starts at `instant` and also accepts `offer`. Turning off
`baseline` hides the sale row. Turning off the panel restores the general Resale card.
Display only, with no clicks, commands or alerts. As with [Resale](prices.md#npc-shop-resale-603-itemsnpc_shop),
Hypixel gives no helper whitelist. See [rules](research/hypixel-rules.md).

### Recording needed

Use the optional Coupon shops playtest. Confirm both titles, Cost lines, locked and unaffordable
prompts, milestones, page count, sack support and the names and ids for prizes and shards.
SkyHanni confirms the titles and generic costs and prompts. The exact coupon and material
lines remain unverified. A shard needs its own name. Attribute labels such as Fig Sharpening
and Mangrove Sharpening alone cannot identify a Bazaar product.
