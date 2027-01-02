# Milestone 3: slayer, sea creatures, command keys, highlights and waypoints

Built 2026-12-14. Everything here is display only or one command per key press, as Hypixel allows
([hypixel-rules.md](research/hypixel-rules.md)). The [combat pattern audit](game-state.md#combat-pattern-audit)
lists the reference file and recording status for every combat text key. Fishing text was checked
against SkyHanni, Skyblocker and SBO on 2026-12-17; [the fishing pattern table](game-state.md#sea-creature-species-276)
lists its sources. A live recording is still needed to verify wording and timing.

## Combat client cost (2026-12-21)

The [cost results](own-cost.md) cover the combat replay and a separate Kuudra scan.
Mob highlights parse the name list when it changes. Health labels look up tags by text
within the current update, using distance and original order to resolve duplicates.
Individual readings still expire after ten seconds. The normal health lookup resets with
its island, server and profile history.

Bestiary reuses matchers only within a page. Slayer slot marks remember the menu title
and active pattern, then check the current item and reward state. Kuudra readers use
`TextMemo` for tag meanings only. Pattern changes invalidate the memo, and each scan
uses current positions, even when many crates or piles share the same text.

## World feature cost

The [client-thread measurements](own-cost.md#world-results) cover the Hub and Rift scans.
Volt, Blood Effigies, Motes and Diana reuse text matches across reads. Each scan still checks
current positions, health and deadlines. Changing the configured names also invalidates misses.
The Diana trackers keep names by ID only for custom encounters that may still need to be
reclassified, including recent results and suspended fights. The server-local history of rare
IDs remains separate so a trailing tag cannot start a second timer.

Chat coordinates skip parsing lines with fewer than three digits. When comparing shares with
existing waypoints, only the actual temporary markers are excluded. A separately saved waypoint
with identical fields still prevents a duplicate.

## Combat text audit (2026-12-17)

- Slayer keeps the same quest history for Atoned Horror, Conjoined Brood and Bloodfiend.
  The owner stays known when a read misses the line or a player in the boss stands closer to it.
  An owner tag such as `Ernor's SLAYER BOSS` and a tiered `94 Hits` shield identify the
  same player and boss through the health transition. The sidebar accepts kills or Combat XP.
- RNG storage and menu progress accept grouped and abbreviated XP. Auto-Slayer bank costs
  include `Took 1.9k coins from your bank for auto-slayer...`. A Magic Find bonus can omit
  the percent sign without becoming part of the priced item.
- The eighth eye can say `Brace yourselves!`. Dragon state also comes from the tab list.
  Elle's POW line starts the lair on Infernal and ends the lower tiers.
- Reference evidence covers wording. Record the remaining menu, phone, ability, owner,
  Zealot, timer and Kuudra details with the steps in the audit table. The comparison
  verdicts stay unchanged until those checks are complete.

## For players

### Kuudra arrow poison (#319, `combat.kuudra_poison`)

On entering Kuudra's Hollow, the first inventory snapshot starts one supply check. It adds
Toxic and Twilight Arrow Poison across your hotbar and storage and reads arrows from Quiver.
Missing poison, fewer than 32 poison or fewer than 256 arrows prompt a chat breakdown (`title` and
`sound` add a banner and a sound, both start off). Unknown arrows show as `?` on the card and never cause a warning. Hold the HUD
details key to see the full breakdown.

Kuudra Basic and Hot end with the Ballista, so poison is not asked for there: no warning, no numbers. Low arrows still
count, since mobs have to be shot too, and the card shows only then. The check waits up to three seconds for the tier
in the sidebar. Without one it checks everything, as on Burning and up.

- Adjust `poison_min` (0–2048) and `arrow_min` (0–2880) independently. Zero still warns
  for missing poison. The arrow threshold applies only in Kuudra and leaves Quiver's own alert alone.
- The default `scope` is `kuudra`. Choose `bow_held` to also see the card and poison
  warnings elsewhere with a bow held. Switching back to the bow or warping won't repeat a warning.
  Restocking to the threshold re-arms the low warning. Running out gives a separate warning.
- Turn off `prerun_check` to skip the arrival check, or enable `prerun_summary` to get
  the chat breakdown even when stocked. Toggle `title`, `sound` and `hud` separately.

Rules can read `combat.arrow_poison`, `combat.arrow_poison_toxic`, `combat.arrow_poison_twilight`
and `combat.arrow_poison_state` (`ok`, `low`, `missing`) after the first snapshot on any island.
`combat.arrow_poison_low` fires on each warning with `poison`, `toxic`, `twilight`, `arrows`
(-1 if unknown) and `state`. Every enabled arrival check fires `combat.kuudra_check` with
the same fields plus `level` (`danger` for missing poison, `warning` for either low supply,
`ok` otherwise).

### Kuudra supplies (#373, `combat.kuudra_supplies`)

In Kuudra's Hollow, follow the cyan beam to the nearest supply. Orange beams mark the
others. Once you pick one up, the beams switch to the nearest open drop-off, or to the pile that
[crate priority](#kuudra-crate-priority-combatkuudra_priority) names as long as it is open. Green labels
show other open spots. Filled spots disappear. The six drop-off spots are known from the first
run (from Odin, BSD-3-Clause, not checked live by us). Each counts as open until its tag says
**SUPPLIES RECEIVED** or the last delivery comes in. A tag anywhere else adds a spot of its own.

The **Supplies** card shows the party count, phase, distance to the target and whether
you're carrying. During build the markers disappear. The **Fuel** card counts visible
cells. Carrying fuel points you to the middle of the ballista. On Basic and Hot it says **Nearest fuel** and **Carrying a
Fuel Cell**, from the game's own pickup line until your own charge line.
A dash means there's no known target. All guidance is display only.

- Under `combat.kuudra_supplies.`, set `show` to `nearest` for just the closest pile
  (default `all`). Turn on `line` for a connecting line. Toggle `markers`, `drop_spots`,
  `fuel` and `hud` separately. These four start on.
- `alert_done` shows **Supplies done** once per run in a corner notice. There is no sound.
  Set `color_pile`, `color_target` and `color_drop` in AARRGGBB hex. Defaults are
  `FFFFAA00`, `FF55FFFF` and `FF55FF55`.
- `times` lists who brought each supply and when, counted from Elle's start line. Your own read **You** in
  green. `after` (default) shows the list during the build, where the nearest crate used to be a dash.
  `live` also shows it while supplies come in, `off` never. Joining after the start line shows no times.
- Pickup is an estimate if chat is silent. A pile disappearing within four blocks of
  you counts, even if a teammate took it. Your delivery, a phase change or 60 seconds
  clears the estimate.
- A Giant under the lava holds the crate about four blocks beside its feet. The mark follows the way
  the Giant faces and lies between the places Skyblocker and Odin compute, which are 1.3 blocks apart.
  Without that reading (older recordings) it stands above the Giant's feet.
  Check in a recording that the beam goes through the crate.

Rules can read `combat.kuudra_phase` (`arrival`, `supplies`, `build`, `fuel`, `boss`, `done`),
`combat.kuudra_supplies_done`, `combat.kuudra_supplies_total`, `combat.kuudra_piles`,
`combat.kuudra_carrying` and `combat.kuudra_target_distance` (metres to one decimal,
absent without a target). All clear on exit. The `combat.kuudra_phase` trigger reports
`phase` on changes. The phase, the counts and `combat.kuudra_carrying` come from the shared reading `KuudraPhase`
and stay there with this feature off, as long as another Kuudra feature needs them (ballista, danger, health,
Fresh Tools or overview). Switched off in the middle of a run, it goes on from the same phase. Only `arrival` needs the feature: without it the
phase is absent until the first line of a run.
`combat.kuudra_supply_recovered` reports `player`, `count`, `total`
and `self` (true for your delivery) on each recovery line, plus `seconds` since the start when it is known.

### Share mana used (`combat.kuudra_mana`)

In Kuudra's Hollow, an End Stone Sword use (`Used Extreme Focus! (1200 Mana)`) puts one party line on the
[Share key](everyday.md#share-key-everydayshare) for 15 seconds: `Used 1200 mana (2 players nearby)`. Your press sends it.
Players within 7 blocks count, never yourself. With nobody in reach nothing is offered. Players are read only while
the sword is in your inventory. If they could not be read, the line leaves the count out. On by default, no other settings.

### Boss Collection rewards (`combat.boss_rewards`)

Marks what is left to claim: the boss in **Boss Collections**, the tier on the boss's page and the reward itself, and
the Boss Collections icon in **Collections**. What the menus last showed is kept per profile. If you left rewards
behind, one small line says so once per game start, on the Hub, Dungeon Hub or Crimson Isle. Looking at the menus
yourself counts as the reminder. Only those menus tell the count, so a reward earned since your last look is unknown.

Settings under `combat.boss_rewards.`: `marks` and `reminder`, both on. `combat.boss_rewards_waiting` holds the
number for widgets and rules. A claim lowers the count on the page at once and the line goes with the last one (recorded).

### Kuudra overview

**Kuudra overview** (`combat.kuudra_overview`, SAFE, on by default) appears when Elle
goes fishing and hides at completion. Whoever joins late or comes back after a disconnect gets it with the next step.
It is the one card of a run: the title is the number of the step (**Supplies 2/6**, **Ballista 62%**, **Fuel 50%**), the line under it
what to do (**Next crate**, **Place at**, **Nearest fuel**, **Stunner leaves**). Seconds in the
step, run time, your best and the next step wait for the details key. Supplies, Ballista build and Kuudra health are cards to add
in `/sbu hud`; Crate order shows only with the overview off, and a pearl throw takes its place while you hold a pearl.
The title warns of floor danger. The card reads crate
priority, supply counts, ballista progress and boss damage from the existing combat
features. Splits adds the signed split difference and projected run time when available.
Under `combat.kuudra_overview.`, `hud` and `route` start on. Turn on `alert_step` for
one short line per step change.
**Short waits and the stunner.** `clocks` (on) counts down on the card, one at a time: **Supplies in** (8.9 s after
Elle's start line, gone as soon as she says they fell), **Building in** (5.1 s after she thanks you) and, only after
your own `You purchased Human Cannonball!`, **Swallowed in**. That one starts at the titles 3, 2 and 1 (95, 75 and
55 ticks) and is corrected when your view goes dark (9 ticks left). All count server ticks, so lag makes them wait too.
`pods` marks the three pods while you are inside Kuudra on T3 and up, until one is destroyed: `any` (default), `left`,
`middle` or `right` (that one green with the block to aim at, the others pale) or `off`. Marks do not show through walls.
**Who did what.** With `recap` on (off by default) the card stays for 20 seconds after the run and lists supplies, fuel
cells, Fresh Tools, pods and deaths per player, you first. Fresh Tools counts the perk's own line for you and a **FRESH** in party chat
for the others, so a teammate who says nothing is not counted. Your own line also has the arrows that left your quiver, from the
Quiver feature. The game does not say how many arrows a teammate shot. It counts from Elle's start line and stays on your screen: nothing goes to chat.
Widgets can read `combat.kuudra_countdown` (seconds) and `combat.kuudra_countdown_to` (`supplies`, `build` or
`swallowed`). Lengths and pod places come from Athen (BSD-3-Clause) and IQ (Apache-2.0); none is checked live.

Every route opens with `pre`, `supplies` and `build`. Basic and Hot end with
`fuel`: **Bring fuel to the Ballista**, **Load the Ballista** while you carry a Fuel Cell and **Fire the Ballista** once
the chat says 100% (or Elle says Kuudra has re-emerged, a line only the wikis have). The title shows the last percentage from
chat and is left out until one was read. On these two tiers the phase stands on this card alone: the Supplies and Kuudra
cards leave their Phase row out while it is up.
Burning and Fiery combine stun and damage under `stun` unless chat confirms
`pods` or `dps`. Infernal continues through `eaten`, `pods`, `dps` and `lair`.
POW keeps the shared phase at `boss` on T5 until Elle's farewell. While the tier is
unknown the route ends with `dps`. KUUDRA DOWN also ends the overview.

Widgets can read `combat.kuudra_step`, `combat.kuudra_objective`,
`combat.kuudra_step_seconds`, `combat.kuudra_fuel_percent` (Basic and Hot), `combat.kuudra_tier_name` and
`combat.kuudra_steps_left` (remaining objectives excluding `done`). All clear on exit.
The `combat.kuudra_step` trigger carries `step`, numeric `tier` (0 if unknown),
`previous`, `seconds` spent in that previous step and, for pods, `player`.
`combat.kuudra_eaten` carries `player` and `self` (true when your own name is
known and matches).

Skyblocker Kuudra.java and Odin SplitsManager.kt place POW before the Infernal
finish. Odin gives eaten and pod message shapes only. Record rank prefixes, whether
those lines appear on T3 and T4, T5 POW and lair order, lair health scaling and
Elle's exact final line.

### Kuudra health (#448, `combat.kuudra_health`)

On by default in Kuudra's Hollow (SAFE). The outline and label follow one visible Magma
Cube and never show through walls. Only bodies already rendered by the client qualify,
up to 128 blocks away. We start with the widest cube at least eight blocks wide, break
ties by distance and keep that body while it qualifies, even if a larger cube appears.
This tolerates small size changes. The feature sends nothing and clicks nothing.

The Kuudra card below Supplies shows percentage, a meter, current and maximum health,
recent DPS and estimated seconds left when known. The maximum is the larger of the
client attribute and the highest reading this run. A `~` marks an estimate from the peak.
In the Infernal lair the last 25k of the shown 100k stand for Kuudra's own 240M (as Odin reads it), so
there the card, the label, the overview and the big message count from 240M, and team damage follows. The trigger
`combat.kuudra_boss_step` keeps to the shown 100k. Not checked live.
Joining late can overstate the percentage. A body without health data gets only an outline.
When the body disappears, shapes vanish immediately and the card says “Out of sight”.
The last readings expire after ten seconds. A failed reader shows “Cannot find Kuudra right now”.

The card reads the shared `combat.kuudra_phase`. It shows Supplies, Build, DPS during
`fuel` (Fuel on Basic and Hot), Lair during `boss`, or Done. The row is left out until the phase is known. The sidebar
supplies the tier when known. Returning to `arrival` or changing islands resets the run.

#### Settings

Under `combat.kuudra_health.`, `box`, `label` and `hud` default on. The outline
`color` is AARRGGBB (default `FFFF55FF`). Label `style` is `percent` by default
or `numbers` for current/max. Set `alert_percent` to 1–99 for one local title per run
at or below that percentage. Zero disables it (default). Try 25 as an Infernal lair cue.

#### Values and triggers

Widgets and rules can read these values. All clear on exit.

- `combat.kuudra_boss_health`, `combat.kuudra_boss_max_health`, `combat.kuudra_boss_dps`
  and `combat.kuudra_boss_time_to_kill` are whole numbers (time in seconds).
- `combat.kuudra_boss_max_exact` indicates whether the client maximum covers the run peak.
  `combat.kuudra_boss_percent` and `combat.kuudra_boss_distance` (metres to the box centre)
  have one decimal place. `combat.kuudra_lair_health` and `combat.kuudra_lair_percent` hold
  Kuudra's own health in the Infernal lair and are absent elsewhere; there `combat.kuudra_boss_dps`
  uses the same measure. `combat.kuudra_boss_seen` reports the current scan and
  `combat.kuudra_tier` is 1–5 when known. With this feature off, the other Kuudra features
  and the daily quests read the tier from the sidebar themselves.
- `combat.kuudra_boss_spotted` fires once per run with `distance` and `tier`.
  `combat.kuudra_boss_step` fires once each at 75, 50, 25 and 10 percent, including
  skipped steps, with `percent` (the step), `health` and `tier`. Both use -1 for unknown tier.

#### Not verified yet

Record a full run at each tier. Check body width and helper cubes (size and visibility),
client health and max clamping, whether health falls from a fixed starting value per phase,
and whether the Infernal lair resets or rescales it. Check visibility while submerged and
from the ballista platform, the sidebar tier text and the outline and label placement.
The width threshold, colours and milestone choices are provisional.

Outside this feature are true HP multipliers below Infernal, chat or stomach
detection of stun and submerge, tentacle and danger warnings (`kuudra-danger`), safe spots
and pearl markers (`kuudra-safe`), records and profit (`kuudra-records`, `kuudra-profit`)
and boss bar reading.

### Kuudra danger (#468, `combat.kuudra_danger`)

Enabled by default in Kuudra's Hollow only. Rated `SAFE`. All alerts and markers are local.
Nothing clicks, sends commands or talks to the server. The Danger card sits below Kuudra health.
Its header shows the highest floor level underfoot, its rows the nearest overhead Dropship and the horizontal gap
to Kuudra. A dash means no current reading or threat. Check the availability hints before relying
on “Safe”, which means no threat detected by the active readers.

Server block changes update the warning immediately using the last known feet position.
All four corners of the player's footprint count, one to five blocks down. The **unverified**
terracotta order is green (1), lime (2), yellow (3), orange (4), pink (5), red (6).
The title repeats at most once a second unless the level rises. Levels 5 and 6 say “Move!”, 3 and 4 “Floor breaks soon”.
Outlines mark the tops of up to 64 nearby tiles within six blocks vertically so you can see
where to step. They never show through walls. Tiles expire after 60 seconds or beyond 48 blocks.

“Dropship overhead” means a matching mob more than two blocks above your feet is in horizontal
range. It must leave for three continuous seconds before another warning. Only a visible body
gets an outline and distance label. “Kuudra close” measures to the edge of the visible boss,
using Kuudra health's body watch and the build, fuel and boss (lair) phases.
Moving two blocks beyond the threshold rearms it. Kuudra health owns the only boss outline.

#### Settings

All keys start with `combat.kuudra_danger.` and apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `floor`, `min_level` | on, 1 | Warn at or above this level (1–6). The card and outlines can still show lower levels. |
| `tiles`, `tile_range` | on, 4 | Draw nearby tiles within 1–8 blocks horizontally. |
| `floor_scan` | off | Also scan a 25 × 25 × 25 cube for placed tiles. Helps with missing updates and chunk loads but can flag static decoration. |
| `dropship`, `dropship_range` | on, 10 | Watch for overhead Dropships within 2–40 blocks. |
| `title_dropship` | off | Use a title in place of the local line. |
| `kuudra_close`, `kuudra_range` | on, 6 | Warn within 0–32 blocks of Kuudra's footprint. |
| `sound` | on | Sound on floor entry, a level rise or a new overhead warning. |
| `hud` | on | Show the Danger card. |
| `color_low`, `color_high` | `FFFFCD65`, `FFFF687A` | Linear tile colour ramp from level 1 to 6. |
| `color_dropship` | `FFFF9E64` | Dropship outline and label. All colours accept AARRGGBB or opaque RRGGBB. |

#### Values and triggers

- `combat.kuudra_danger_floor_available` (Boolean) reports whether either floor reader works.
  `combat.kuudra_danger_level` (Long, 0–6) and `combat.kuudra_danger_tiles` (Long, 0–64)
  give the level underfoot and nearby tile count when readable.
- `combat.kuudra_dropship_distance` and `combat.kuudra_boss_gap` are horizontal metres
  (Double, one decimal). Unknown readings clear. Run state resets on arrival, completion or exit.
- `combat.kuudra_danger` fires on a new warning or a floor level rise. Fields are `kind`
  (`floor`, `dropship`, `kuudra`), `level` (Long, 0 for mobs), `distance` (Double, −1 for floor)
  and `phase` (`unknown` while no phase is read). Repeated titles do not fire it.

#### Not verified yet

Use `/sbu record` through a full high-tier run. Check the block ids and order before a slam,
whether they arrive as server block updates or chunk reloads, lead time, layer depth below the
feet and whether TNT zones share those tiles. Capture the Dropship tag, height and body visibility.
Check Kuudra's footprint in build, fuel and the lair to tune `kuudra_range`.

The API cannot read tentacle entities or primed TNT. Pre-slam sound cues need recorded ids
before using `api.world.Sounds`. This feature excludes a safe-direction arrow, stun and submerge
detection from chat or the stomach, Infernal lair tentacle paths, safe spots and pearl markers
(`kuudra-safe`), and build and stun helpers (`kuudra-build`).

### Kuudra build (#477, `combat.kuudra_build`)

The **Ballista** card follows the build phase in Kuudra's Hollow. Sneak and punch unfinished
piles to build. The card shows overall progress, unfinished/visible piles, helpers, positive
progress per second over the last ten seconds, time to completion and nearest unfinished pile.
A dash means unknown. The rate needs at least 1.5 seconds of samples. Losses can delay completion.

We assume the shared 48-block armor stand scan sees a numeric progress line stacked with each
prompt, a completion word or disappearing tags at finished piles, and a separate total above the
ballista, possibly with a helper count. We group lines within 1.5 blocks horizontally and three
vertically and use the lowest position. The highest duplicate total wins. Without a total,
`~` marks the rounded-down mean of visible known percentages, counting finished piles as 100.
At least one numeric pile reading is required. Changes in visible piles can move the estimate
and cause alerts. While the phase is unknown (joined late with Kuudra supplies off), a numeric tag keeps tracking active
for three seconds. The card lingers for three seconds after completion.

Phase times and personal bests: [Kuudra splits](dungeons.md#kuudra-splits-dungeonskuudra_splits).

#### Settings

Enabled by default, rated SAFE. All settings use the `combat.kuudra_build.` prefix.

- `markers` (on) labels and outlines up to 16 unfinished piles within `marker_range` (32 blocks,
  4–48). Each shows its own percentage or **Build** for a prompt alone, never through walls.
  `beam` (off) adds one beam at the nearest. `color_low` (`FFFF8A65`) and `color_high`
  (`FF6EE7B7`) set the AARRGGBB ramp from zero to 100.
- `tags` defaults to `keep`. Experimental `compact` shortens numeric tags and leaves prompts alone.
  `hide` removes matching build lines from rendering. Both leave entities and readers untouched.
- `stun_percent` (0 off, up to 100) counts down to **Go stun** for the player heading to the
  stomach. The title and optional `sound` (on) fire once at Burning or higher or if tier is unknown.
- `drop_alert` (5 points, 0 off, up to 50) warns of lost progress, at most once every three seconds.
  A drop may be a slam or mob damage. `done_alert` (on) announces completion at 100% or on
  entering fuel from build. `hud` (on) controls the card. All alerts are local. Nothing clicks
  or sends anything to the server.

#### Values and triggers

Under `combat.kuudra_build_`, widgets can read `percent`, `estimate` (boolean), `helpers`,
`piles_left`, `piles_total`, `rate` (%/s), `eta` (seconds) and `pile_distance` (metres).
Rate and distance use one decimal. Unknown readings clear. The `combat.kuudra_build` trigger
carries `kind`, `percent`, `delta` (loss in points, otherwise zero) and `tier` (-1 unknown).
`step` reports 25, 50, 75 and 100 once each, including skipped thresholds. `stun` accompanies the
title. `drop` reports each qualifying new low even during the line cooldown. `done` fires once
even with the completion alert off.

#### Not verified yet

Use `/sbu record` through build at Basic and Burning+. Check exact pile lines, prompt order,
numeric percentages versus coloured bars, completion text versus disappearance, total tag existence,
position and helper wording, marker offset from blocks, slam loss and the sidebar as a second source.
Check `compact` and `hide` in game. The three keyed patterns are local and use their built-in
expressions. Live corrections from the data repository would need catalogue support.

Sidebar, title and boss bar readings need a recording and domain reader. Colour-only bars need
spans in the read API. Players aren't readable as mobs, so there are no occupancy or free-pile
hints. This excludes stunner roles and perks, stomach pods and stun detection,
crate priority (`kuudra-crate-priority`), safe spots and pearls (`kuudra-safe`)
and party sharing of build progress.

### Kuudra Fresh Tools (`combat.kuudra_fresh`)

The Ballista card adds **Fresh** while a builder has double speed. Your timer comes first
in green. The measured team
rate and ETA already reflect progress, so the bonus does not multiply those estimates.
The next timers to expire come first after yours. Three names fit, then a count like
**+2**. Seconds round up and the row disappears when the last timer ends.

Your perk message sets the duration. Party members have to call **FRESH** in party chat.
Their timers use your last duration this run or 10 seconds by default. Mixed case, one
exclamation mark and a profile symbol are accepted. Calls from the same player within
two seconds count once, including your own echo. Later calls restart that player's timer.
We never send chat or commands.

Timers can start anywhere in Kuudra's Hollow. Only the build phase shows the row.
Leaving build or changing islands clears timers silently. The feature, row and party
reading start on. The optional personal alert is a small silent line and starts off.

Record the exact perk line at different perk levels, any glyphs, a ranked party call
with a profile symbol and any activation outside build.

### Kuudra perk dimming (`combat.kuudra_perks`)

Off by default. In Kuudra's Hollow, open **Perk Menu** to see a translucent black
tint on perks you want to skip. Hover for the usual tooltip and click to buy as
usual. Only the menu slots change appearance. The feature never infers your role.

All three groups start on. Turn a group off to keep its perks bright.

| Group | Perks dimmed |
| --- | --- |
| `supplies` | Steady Hands, Elle's Lava Rod |
| `stun` | Human Cannonball, Mining Frenzy, Elle's Pickaxe |
| `extras` | Bomberman, Auto Revive |

For example, turn off `stun` to see both stomach entry and pod mining perks at
full brightness. Add names to `also_dim` for your route. Names in `keep` always
stay bright. Both lists start empty and accept the first 32 nonblank comma-separated
names, ignoring case and surrounding spaces. A name can include its tier or match
the name before a space and a Roman or numeric tier. Set `strength` from 20 to 85
percent (default 55). The whole-number value `combat.kuudra_perks_dimmed` counts
dimmed slots while this menu is open. There are no triggers.

**Needs recording.** Odin's RemovePerks.kt checks the exact title and seven names.
Record the full menu on each route and in the remote shop. Check page titles, tier
suffixes, purchased and maxed names, and hover and purchase behavior before adding
route presets. Tiered examples such as `Steady Hands IV` are unconfirmed.

### Cells Alignment (combat.cells_alignment)

The **Alignment** meter follows the latest expiry of casts that affected you. Times never stack.
Up to five of ten tracked casters appear, with cooling casters first in readiness order.
Each active row counts down independently. A tilde marks an estimated cooldown. Your own
Gyrokinetic Wand timer takes precedence only for Cells Alignment. **You aligned** counts
other players. That message alone starts your cooldown. A self message within 500 ms in either
order belongs to the same cast. Server, island and profile changes clear the card.

#### Settings

SAFE and enabled throughout SkyBlock. Under `combat.cells_alignment.`, `only_kuudra` defaults
off. Set `duration_seconds` (6, range 1–15) and `cooldown_seconds` (10, range 1–60).
Both `hud` and `casters` default on. With `warn` on, crossing `warn_seconds` (1.5, range 0.5–5)
shows a local line and plays a `sound` by default. Turn on `title` for a title instead.
An extension can rearm the warning. Nothing is sent to chat or party.

#### Values and triggers

Under `combat.alignment_`, `active`, `tenths`, `by` (current source or empty), `casters`
and `aligned_others` (zero without a count) clear when the last timer ends.
Triggers are `started` (self, seconds), `ending` (seconds) and `ended` (no fields).

#### Not verified yet

Coleweight's archived gyroGui.js read 1.8.9 chat. Record all three lines with `/sbu record`,
including the inferred subject **You**, singular **1 other player**, and the spacing between
the two outgoing messages. Check the six-second effect, ten-second cooldown and whether
a second cast extends the first.

### Kuudra spots and pearls (`combat.kuudra_spots`)

Hold an Ender Pearl during supplies. Face a pile and line up your crosshair with the small box
in the air. The Pearl card shows the distance, required pitch, how far to turn and estimated
flight time. Green means both angles are within tolerance. Without a look reading it gives
absolute angles for the nearest pile. A local throw attempt replaces the rows with a countdown
and predicted miss for that throw. Switching items hides the guide while the prediction remains
until one second after landing. Nothing turns the camera, throws or sends anything.

**The pile of your place.** Stand within four blocks of a known throwing place and the guide aims at its pile, which
the marker names: Shop, Triangle, X, X Cannon, Equals or Slash. Square has no pile of its own and takes the one from
[crate priority](#kuudra-crate-priority-combatkuudra_priority), as does the place of the crate you were sent to. A full pile
or any other place falls back to the pile you look at.

The six drop-off places are known from the first run, and nothing is aimed at between Elle's start
line and the fall of the supplies. Tags within the 48-block scan mark places as filled and add new ones. The guide
remembers up to 12 places per profile and separates known tiers. It prefers open piles and
falls back to all when every pile looks filled. Each run reopens them. Three runs within
40 blocks without confirmation retire a stale spot. Safe markers work without holding a pearl
within 60 blocks. While you hold one, the nearest known place to throw from is marked too.
The target and aim take priority in the 16-shape budget.

`kuudra_spots.csv` ships three safe spots and eight places to throw from, from
[Skyblocker](https://github.com/SkyblockerMod/Skyblocker) (`crimson/kuudra/safe_spot_waypoints.json` and
`pearl_waypoints.json`, commit 4cf5ff1a, LGPL-3.0-or-later). Its ten pearl entries in the air are left out: they are
fixed aim marks, and the guide works out the aim from where you stand. Your own spots come first. A place within two
blocks of one already marked is not marked again. The mark says which pile it is for (**Throw · Shop?**), from
Odin's `PearlWaypoints.kt` (BSD-3-Clause).

#### Values and rules

Under `combat.kuudra_pearl_`, read `distance` (blocks to one decimal), `pitch` (degrees),
`flight_tenths`, `aligned` and `landing_tenths` (only in flight). The `thrown` trigger carries
`distance`, `flight_seconds`, `miss` (horizontal blocks) and `on_target`. Use
`combat.kuudra_spots_known` for the count or `combat.kuudra_spot_learned` for each new pile
(`known`). All readings clear outside Kuudra.

#### Settings

Enabled by default, rated SAFE. Under `combat.kuudra_spots.` use the following controls.

- `markers`, `aim`, `hud`, `safe_spots`, `stand_spots` (the nearest place to throw from) and
  `supplies_only` start on. Turn off the last one
  to keep markers and guidance after supplies. Set `color_target`, `color_aim` and `color_safe`
  as AARRGGBB.
- `target` defaults to `place`, as above. `look` always takes the pile you look at, `nearest` the nearest. `min_distance` skips close piles (8 blocks,
  range 0–40). `arc` defaults to `high`. Choose `low` for a flatter throw or `both` for a dim
  second low marker. `pitch_offset` adds −5 to 5 degrees to the guide (default 0).
- `tolerance_degrees` defaults to 1 (0.2–5). `aligned_sound` can ping on entering that range
  (off by default). `landing_line` starts on and reports misses beyond `tolerance` (2 blocks,
  range 0.5–6).
- In Kuudra, stand on a safe spot and switch on `add_here` to append your block as “Spot n”.
  `clear_own` empties the personal list. Both reset themselves. Edit `own_spots` as up to 16
  semicolon-separated `x y z label` entries with optional labels up to 16 characters.
  A question mark marks an unverified bundled row.

#### Not verified yet

Record throws from 30, 60 and 90 blocks. Compare the predicted miss with your actual landing
and note any “Out of reach” result. Legacy vanilla motion gives about 53 blocks on level
ground. The estimate ignores spread, obstacles and server rejection. Check the pearl item ID,
`mob.combat.kuudra_drop_open`, the height of received tags relative to piles, teleport offset,
and whether learned places match across tiers and persist next run. Stand on each safe spot,
use Add here and send the list with the recording.

No shipped spot was checked live by us, and Skyblocker names no tier for them. Odin (`PearlWaypoints.kt`) has the same
eight throwing places at the same heights, seven of them one block further north-west (x and z one lower) and the one at
-113 77 -68 two lower in x. Note which block is the right one. The list does not claim to be complete.

#### Not in this run

Party missing-pile
calls belong to `kuudra-crate-priority`. A throw-before-pickup hint needs recorded pickup timing.
There is no flight path, guidance outside Kuudra, party sharing or remote motion tuning.

### Kuudra crate priority (`combat.kuudra_priority`)

During supplies, stand at your pre spot when Elle calls everyone to the main platform.
If you arrive late, the first pre spot you reach before the crates fall counts. After the fall,
the Crate card and a depth-tested label point to your next pickup. A second label shows where
to place Square when it covers a missing crate. You get one short title per step. Without a
route the feature stays quiet. It never sends party chat or controls your movement or aim.

A party call such as `No Shop!` marks a missing crate. For three seconds after the first
fall or lava line, a visible pile overrides a call. At the end of that window, an empty spot
within 40 horizontal blocks of any player position sampled gets marked `seen`. If six piles
were visible, the seventh spot is `inferred` even at a distance. With several missing spots,
the first report that gives a route with available pickups wins.

Advice clears when the drop fills, a previously visible pickup disappears for two seconds,
you deliver, or supplies end. On a two-step route your first delivery switches the target to Shop.

Spots and strategy from Odin `Supply.kt` and `NoPre.kt` (BSD-3-Clause), unverified.
Elle's lines and drop checks also use Odin `KuudraUtils.kt` and `SupplyHelper.kt`.

| Spot | Pickup | Drop | Pre radius | Pile radius |
| --- | --- | --- | --- | --- |
| Triangle | -67, 77, -122 | -94, 78, -106 | 15 | 18 |
| X | -142, 77, -151 | -106, 78, -112 | 30 | 18 |
| Equals | -65, 76, -87 | -98, 78, -99 | 15 | 18 |
| Slash | -113, 77, -68 | -106, 78, -99 | 15 | 18 |
| Shop | -81, 76, -143 | -98, 78, -112 | — | 18 |
| X Cannon | -143, 76, -125 | -110, 78, -106 | — | 16 |
| Square | -143, 76, -80 | Missing drop | — | 20 |

#### Settings

Under `combat.kuudra_priority`, `hud`, `title`, `markers`, `use_calls` and `infer` default on.
`sound` adds a ping and `advanced` changes the party strategy, including pulling X Cannon
alongside Square when your own crate is missing. Both default off. Set `pre` to `auto`
(default) or override it with `triangle`, `x`, `equals` or `slash`.

#### Values and triggers

`combat.kuudra_pre`, `combat.kuudra_priority_pickup` and `combat.kuudra_priority_drop` give spot
ids. The drop appears only for an explicit placement. `combat.kuudra_missing` lists ids in
report order separated by commas. `combat.kuudra_priority` gives the advice text.

- `combat.kuudra_pre_set` (spot, late, manual)
- `combat.kuudra_crate_missing` (spot, source of `seen`, `inferred` or `party`)
- `combat.kuudra_priority_advice` (pickup, drop or empty string, text, step 1 or 2)
- `combat.kuudra_priority_done` (pickup, how of `delivered`, `filled`, `taken` or `ended`)

#### Not verified yet

Record each pre spot and tier. Check the Giant's held item (`minecraft:player_head` or
`minecraft:chest`), its reported position and visibility during the three-second window
and the 40-block range. Check all seven pickups, six drops and radii, and whether exactly
one spot stays empty. Capture Elle's exact start, platform, `Not again!` and lava lines in
order, including repeats. Check Odin party calls and whether `✓ SUPPLIES RECEIVED ✓`
appears within 2.5 horizontal blocks of the drop.

### Kuudra keys (#768, `combat.kuudra_keys`)

The Paid Chest takes one key of the run's tier. Open your faction's Emissary to compare
all five tiers. The green row is the highest you can buy with the stock and reputation
we know about. On the Isle the card hides once you hold enough of your target key.
In the Hollow it follows the run tier and warns once per server if the first inventory
after arrival has no matching key. It waits for both the sidebar tier and inventory.

#### Values and rules

Keys count **in your inventory only**. Coins come from your purse. The bank is excluded.
Materials include inventory and, by default, sacks. The card asks you to open your
sacks while their count is unknown. We count only what we can see. A tilde marks an estimate.
Buy rest prices only the missing items, using Bazaar buy then lowest BIN. The purse
shortfall is separate. Missing prices suppress the affected estimate. Ironman, Stranded
and Bingo get quantities without market estimates.

The open shop determines faction, then the Reputation widget, then the saved faction.
Without a faction we still check stars and purse. Each profile remembers both factions'
reputation and shop readings separately. Auto follows the last sidebar tier, otherwise
the highest wiki gate met, otherwise Basic. Either faction opens a tier to play, so for that
we use the higher known number. The right to buy a key and the discount look only at the reputation
with that Emissary's faction ([titles](game/guides/crimson-isle.md#reputation-titles)): 5% off at 1,000, 10% at 3,000,
15% at 7,000 and 20% at 12,000. The list price below gets that discount until your shop was read, and a saved
shop price moves along when you reach a new title: a price that is the list price at the old title becomes the one at the new title, a price that already is the new one stays (the shop was open before the tab list showed the reputation), and any other is forgotten, so the list price with your discount stands in until the shop is open again. Affordable counts
whole recipes from stock alone. Unknown reputation allows only Basic in the recommendation.

| Tier | List coins | Enchanted Mycelium (Mage) or Enchanted Red Sand (Barbarian) | Nether Stars | Wiki reputation |
| --- | ---: | ---: | ---: | ---: |
| Basic | 200,000 | 2 | 2 | 0 |
| Hot | 400,000 | 4 | 2 | 1,000 |
| Burning | 750,000 | 16 | 2 | 3,000 |
| Fiery | 1,500,000 | 40 | 2 | 7,000 |
| Infernal | 3,000,000 | 80 | 2 | 12,000 |

A trailing `?` marks fallback prices or amounts. Skyblocker's KuudraProfileData.java
supplies list coins. Odin's Vesuvius.kt assumes a fixed discount and NEU's Mage Basic
price is an outlier. Skyblocker's ChestValue.java, Odin and NEU's Emissary files agree
on amounts for both factions. The [wiki table](game/crimson-kuudra-rift.md) gives
2 / 6 / 20 / 60 / 120 Red Sand instead. Your shop wins. Without a Cost header we can
learn coins alone. An unrecognized cost line leaves the previous offer untouched.

#### Settings

`hud`, `panel`, `count_sacks`, `cost` (Buy rest) and `run_warning` start on. `sound`
adds a ping and starts off. `tier` defaults to `auto` or choose Basic through Infernal.
`keep` defaults to 1 (0–64, zero hides the Isle card).

#### Not verified yet

Record both shop titles and every key's full lore, including locked keys, cost header,
coin, material and star order, trade hints and refusal text. Check Barbarian amounts,
that prices move with reputation as in the guide and that buying is gated by the Emissary's own
faction. Record the Reputation widget header, number, extra lines, whether it needs
enabling and any reputation-gain chat. Check whether all three ingredients reach
`SackStock` and whether the sidebar shows the tier before the run starts.

#### Not in this run

Chest profit and the paid-chest decision, reputation and daily quests, crafting from
four lower keys, backpacks, Ender Chest, bank, waypoints, slot or tooltip text,
purchases and API additions are outside this feature.

### Kuudra chest profit (`combat.kuudra_profit`)

Open Free and Paid in the Hollow to compare the rewards after key cost. The panel
uses the actual stacks, including upgraded gear, and shows the most valuable drops
first. At Vesuvius, open a run to compare both icons from lore. Green marks the
best complete net, including ties. In the list of runs those with nothing left to open are dimmed (`dim_finished`, on).
A loss gets a skip hint. A question mark and
the missing names flag incomplete prices. The Crimson Isle has no profit HUD.

The key uses the faction offer saved by Kuudra keys, plus the buy cost of material
and Nether Stars. Without a learned offer, **usual price** uses the tier amounts and
the cheaper priced material if faction is unknown. NPC valuation counts coins only.
Free costs zero. What you sell counts after its fees (experimental `api.price.SaleFees`: the Bazaar tax, or
listing and collecting at the Auction House), what you buy at its whole price.
The tracker of opened chests takes loot at its price ([why](prices.md#before-or-after-fees)). For Crimson Essence we use the last Kuudra reading available from
pet history. At level 100, Rare adds 15%, Epic and Legendary 20%; Common and Uncommon have no such perk
since patch 0.24.2. Scale by level and add the larger of the manual percentage and the known,
enabled Lava Leech level (1% each, capped at 10%). These bonuses apply to direct
Crimson Essence drops only.

**Best use.** With `salvage` set to `compare` (default, or `off`), the panel puts
the salvage price beside the sale price when salvage wins. “With salvage” is
the net after choosing the higher value for each piece. “Only if salvaged” means
sales would lose coins but this combination would turn a profit. Sale prices
exclude selling fees. Missing sale or essence prices never decide a winner.
Without a coin price for essence (including NPC mode), look for the essence count.
The green mark, chest difference, HUD, claims, best and session still use sales.

Hypixel's item list supplies base returns for unstarred Molten equipment, Aurora
Staff, Hollow Wand, Tormentor and Kuudra Mandible. A `~` marks an estimate for
base Crimson, Terror, Aurora, Fervor or Hollow armor. Unknown stars, prestige
tiers and pieces with detected upgrades such as gems, enchantments, attributes
above level one or a recombobulator get no recommendation. Vesuvius only gives
names, so check the actual item before salvaging. Nothing is clicked.

A complete Paid view arms a ten-second window for one matching key to leave inventory.
The first inventory after travel sets the baseline. An affordability failure cancels
the pending key check. A later “Already opened!” also confirms a previously offered
chest and is required for Free. Opening old history alone counts nothing. Each kind
counts once per run. The session survives travel, and `/sbu tracker reset combat.kuudra_profit`
starts a new one. Expand the card for the tier's
lifetime total and best on this profile.

`card`, `panel`, `slot_marks`, `essence` and `pet_bonus` start on. The card itself waits hidden
in `/sbu hud` until you show it, as it is a session statistic.
`extra_essence_percent` defaults to 0 (0–50), `key_cost` to `full` (also `coins`
or `off`), and `result_seconds` to 30 (0–300). No alerts or automatic clicks.

Under `combat.kuudra_profit_` the values are `chest` (net), `chest_value`, `key_cost`,
`incomplete`, `last_run`, `session`, `session_runs`, `per_run`, `per_hour` and `total`.
When best use improves a complete net, `salvage_net` gives that net and
`salvage_gain` the difference. The chest trigger then includes `salvage_profit`.
Hourly profit uses time since the first claim after two claims or ten minutes.
`combat.kuudra_chest_value` reports tier, kind, value, key_cost, profit and complete
on a view or changed valuation. Unknown numbers are absent. A confirmed claim fires
`combat.kuudra_run_profit` with tier, profit, session and runs.

**Reroll.** After a reroll the button reads `You already rerolled a chest!` and the Kismet Feather's price (what buying one costs: the Bazaar's buy price) comes off
(`kismet_cost`, on). It counts in the profit and in the history, but never in which chest is best or whether to skip:
the feather is gone either way. `reroll_below` (0, off) shows `Reroll?` with the feather's price under a Paid Chest
worth less than that, never over a reward you want. The run menu does not say that a chest was rerolled, so it
knows only what you opened before. The Wheel of Fate has no known line and is not counted.

**Rewards you want.** Name them in `favorites` (`Aurora Staff, Fatal Tempo`), or point at one in the open chest and press
the **Pin or star hovered item** key (unbound at first). They get a ★ on the slot, on the chest at Vesuvius and at
the top of the panel, and a chest with one never says skip.

Changed menus and stack snapshots drive the calculation. Vesuvius caches by lore,
menu, valuation and active patterns. Slots reuse prepared marks. Price updates and
settings changes reprice the view. A one-second timer checks expiry and rates.

#### Not verified yet

Record Paid and Free button slots and lore order, especially the line below Cost,
the doubled title, reward stack IDs and whether both chests can be claimed. Check
the key actually leaves inventory and “You cannot afford this!” appears. Record
Vesuvius icon names and the `Kuudra - <Tier> Tier` title. Compare received essence
to lore to rule out applying a bonus twice. Both rivals multiply it. SkyHanni
gives Common and Uncommon zero, as we do; Skyblocker still has the table from before patch 0.24.2. Pet history only exposes
the last pet per profile, so another pet can leave the Kuudra bonus unknown.

UNVERIFIED until recorded in game are the armor amounts by star, bonuses on
salvage, extra essence on starred catalogue pieces and star colours at Vesuvius.
Optionally note offers in Salvage Items for clean and starred armor and a Molten
piece, plus the pet and shard levels. Leave without confirming.
The reroll line comes from SkyHanni and has not been seen by us in a Kuudra chest.

#### Not done yet

A history screen and party profit remain open. Kuudra history still needs the chest value trigger.

### Area boss timers (#287, `combat.area_bosses`)

The **Bosses** card follows your island. Timers are estimates. Server, island and profile changes
clear the readings. Enable the relevant tab widgets for stage and eye updates.
When enabled, `combat.broodmother` refines the Broodmother row and owns its soon alert.
See [Arachne](#arachne-639-combatarachne) for the altar countdown, fight phases and Keeper tracking.

- In the Spider's Den, Broodmother shows the estimated earliest and latest spawn times left
  in the current stage. The window starts when you first see that stage, so joining midway can
  overestimate the wait. Arachne appears on the final Calling or Crystal message, counts down
  about 20 or 40 seconds and stays until one minute after defeat. Without a defeat it goes when she
  gets bored, at the next summoning, or after eleven minutes. At zero the card assumes
  she's alive. Only her first boss message confirms the spawn for alerts. What she says while
  the countdown runs does not count, except her two arrival lines. Her last words do not either.
- In The End, the Protector shows progress out of five stages, as a number or by its word (Dormant, Agitated,
  Disturbed); nothing while it rests. Zealot kills set the pace.
  The Dragon appears in the Dragon's Nest or once eyes are placed. Check the count out of
  eight, then the kind of dragon when it spawns.
- Each boss has a switch (`broodmother`, `protector`, `dragon`, `arachne`) for its row and alerts.
  An alert is a small line. `title` turns it into a banner and `sound` adds a sound (both off).
  Enable `chat` for a local warning. Broodmother warns at
  `remind_seconds` (default 30, range 0–300) or Imminent, whichever comes first. Protector
  warns at Imminent, Dragon at eight eyes and Arachne at summoning.
- Rules keep working with rows off. Under `area_boss.`, read `broodmother_stage`,
  `broodmother_earliest_seconds`, `broodmother_seconds` (latest), `protector_stage`,
  `dragon_eyes`, `dragon_kind`, `dragon_state`, `arachne_seconds` and `arachne_state`.
  `area_boss.next` compares the latest estimates in the Den. In The End it prioritizes
  eight eyes, then an imminent Protector, then the larger fraction completed.
  Triggers are `area_boss.spawning` (boss, seconds), `area_boss.spawned` (boss, Dragon kind)
  and `area_boss.killed` (boss, seconds_alive). Unknown durations use zero.

### Superior Dragon (#558, `combat.superior_dragon`)

In the Dragon's Nest, a Superior gets a small **Superior Dragon** card at the top right, a bell and a rare sound
six ticks apart and, with `chat` on, a local summary such as “Your eyes: 2/8 · Alex 3, Steve 2, 1 unknown”.
Hover the line for the number of dragons since your previous Superior and your Superior
count and percentage. Compare that share with the usual roughly 4% chance.

The Bosses card keeps its single Dragon row and its own alerts.
Both features read the same altar totals, egg, spawn, defeat and tab text. For a Superior the
Superior title replaces the generic “Dragon spawned” line, or takes the shared title slot one tick after
the generic banner if you turned that on. If the Dragon tab widget names
a Superior first, you get “Superior Dragon up” for two seconds, one bell and a late-join
message. A later chat spawn for that fight cannot count it or alert you again here.

Recovering an eye lowers your count. Placers appear in first-seen order. Missed placements
are unknown. If the total falls below the attributed count, uncertain names are dropped.
Each profile keeps counts by kind, total dragons, Superiors, dragons since the last Superior,
the last Superior time, the newest ten kinds, fights you contributed to and your eyes spent.
Late sightings count toward dragon history but give no contribution credit.

**Settings** under `combat.superior_dragon.` apply immediately. `enabled`, `title`, `sound`
and `late_join` default on, `chat` (the eye summary) off. `title_seconds` defaults to 3 (1–10). `every_kind` defaults
off and adds a short local line for other kinds.

**Values** for `/sbu widget` under `dragon.` include `kind`, `superior`, `my_eyes`, `eyes_by`,
`seen_total`, `superior_total`, `since_superior`, `superior_share` (percent), `with_eyes_total`
and `recent` (comma-separated kind ids, newest first). Live data clears on defeat or a
server, island or profile change.

| Trigger | Fields |
| --- | --- |
| `dragon.eye_placed` | `player`, `eyes` (altar total), `mine` |
| `dragon.spawned` | `kind`, `my_eyes`, `eyes_total`, `late` |
| `dragon.superior` | `my_eyes`, `since_last` (before reset), `late` |
| `dragon.down` | `kind`, `seconds_alive` (from first sighting) |

**Not verified yet.** Use `/sbu record` in the Dragon's Nest through a full summon with
other players. Check names, rank tags and whether their recoveries are announced. If a
Superior appears, capture its spawn line and Dragon tab widget, including which arrives
first, and check for a single Superior alert.

**Not done yet.** [Dragon profit](#dragon-profit-combatdragon_profit) covers loot, weight and eye costs.
M7 dragons belong to `dungeon-dragons`. This feature cannot identify recombobulated eyes. It sends
no party messages or other chat.

### Draconic Altar (`combat.sacrifice`)

In The End (`combat_3`, data id `the_end`), your own sacrifice wakes the card for one minute
in the dragon profit slot. The first row shows the gear, essence and signed net coins, with a
warning colour for a loss. Hold HUD details for session and all-time totals, the five most
frequently sacrificed names in each period and bonus counts. A warp closes the card and the
bonus window. Within 12 blocks of the altar the card shows the piece in your hand before it is gone:
its essence, the instant sell proceeds after Bazaar tax less what the piece sells for, and the same with an average bonus. In The End its tooltip
says so too (`estimate` and `tooltip`, both on). The amounts and odds are the wiki's
([table](game/guides/dragons-and-the-end.md#the-draconic-altar-and-dragon-essence)); once you sacrificed a
piece, your own average replaces them. The bonus is left out for Ender pieces, whose odds nobody lists, and while one of its prices is missing.
The sacrifice tooltip takes priority over Sell method while active. Ender Nodes and Clean out use the same
guaranteed amounts from `DraconicAltar`. Personal averages and bonus estimates stay with this tracker.
The tracker saves totals and the last result per profile. A restart or profile
switch starts a fresh session without firing old triggers.

Net uses the profile's `prices.valuation` at each message. Multiply Dragon Essence
(`ESSENCE_DRAGON`) by its unit worth, subtract the gear's sale value and add bonus loot received
within five seconds of the most recent own sacrifice. Later or standalone bonuses count only
in the loot list. NPC valuation uses NPC sale prices throughout. A missing price or ambiguous
catalogue name leaves the affected net blank and marks the unpriced item. Decorated names
stay intact. The tracker cannot infer the value of upgrades from chat.

Live check pending in the Void Slate. Record exact gear and drop names, including stars and
reforges, and confirm that bonus lines follow the sacrifice within five seconds. The altar's place (-597, 5, -272) and
the essence table are unchecked too.

### Dragon profit (`combat.dragon_profit`)

The card opens at spawn with your net eyes or when you deal damage. A dragon already up
on arrival starts as late with no eye charge. The live minimum uses 10 base weight or 70
once you deal at least one damage, plus 100 per eye. The first ten seconds after dragon
death accept the leaderboard and your summary. The [wiki snapshot](game/combat-slayers.md)
gives 300/250/200 for places 1–3 and a bonus of 100 times your share of first damage,
rounded. During the fight the tab list's damages give your place: the number of players above
your own sidebar damage, plus one. The card then shows `~#2` beside the damage and the weight the fight
would give if it ended now. Below the listed players it says `~#4+` and counts the base for no place.
Without the Dragon tab widget the weight stays a lower bound. Qualified items can roll at that
weight. The hover compares expected leftover fragments and pearls with measured counts.

Pickups in the Dragon's Nest include Crystal Fragments and Remnants from spawn onward.
After the kill, matching inventory gains and positive sack rows count at their value on
receipt, including NPC valuation. Sacks may arrive outside the Nest. A Zealot kill stops
further pearls and makes the result partial. The next own eye, spawn or Protector death
ends collection early. Leaving or disabling saves partial progress quietly.
One local chat line has the full breakdown. The card lingers for 20 seconds.

**While the altar fills**, in the Dragon's Nest with an eye in your inventory or one of yours in the altar, the card says how many
eyes of your own are enough for any armor piece and for the Legendary pet at the place you usually take. That is the middle place
of your last ten fights, so it needs three with a known place. The numbers are the [guide's table](game/guides/dragons-and-the-end.md#how-many-eyes-to-place):
enough even far behind the first place. No card before somebody places an eye, so that Zealot farmers with eyes see nothing.

The card starts hidden in `/sbu hud`. Under `combat.dragon_profit.`, `enabled`, `card`, `chat`, `count_no_eyes` and `essence`
default on. Turning off `count_no_eyes` keeps fight counts but excludes future no-eye
profits and their time from averages. Essence is an estimate from SkyHanni DragonFeatures.kt
(≈5, ≈10 for Superior). `eye_cost` freezes sell value at spawn or uses Bazaar buy with
sell fallback. `loot_seconds` defaults to 45 (15–120). Unpriced items retain counts.
The profile keeps ten recent results, records, kind totals and the own-eye split.
Session profit per hour uses fight seconds only, starting at 20 seconds.

| Values and triggers under `dragon.` | Contents |
| --- | --- |
| Live | `fight_damage`, `fight_weight_min`, `fight_place` and `fight_weight` (with the tab list), `fight_eye_cost`, `card`, `profit_recent` |
| Last booked | `last_place`, `last_weight`, `last_damage`, `last_loot`, `last_eye_cost`, `last_profit`, `last_kind` |
| Book | `profit_session`, `profit_total`, `profit_per_fight`, `profit_per_hour`, `profit_fights`, `profit_eyes` (count), `best_weight`, `best_place` |
| `result` | kind, place, damage, top_damage, weight, eyes, late |
| `loot` | item, id, count, value, source (pickup, sack or essence) |
| `profit` | kind, loot, eye_cost, profit, eyes, items, partial |

**Cost.** End only. Sidebar checks the Dragon HP prefix and adjacent damage during a
fight. Item IDs are filtered before pricing. Sack hovers are read only in the loot window.
No entity scan or per-frame price lookup.

**Not verified yet.** Record the damage list in the tab during a fight (`tab.combat.dragon_damage`, from SkyHanni) and
whether it updates as fast as the sidebar. Record the order after DRAGON DOWN!, no-damage and NEW RECORD
lines, the first three base weights against SkyHanni's 200/175/150, sack names such as
Old Dragon Fragment, pearl and fragment routing, one Remnant per net eye, crystal
pickups and the essence amount or chat line.

**Not done yet.** Ground items, M7 dragons,
altar sacrifices, party messages and a reset command are outside this tracker.

### End Stone Protector (#562, `combat.end_protector`)

In The End, the Bosses card adds the spot to its existing Protector row, for example
**Stage 4/5 · North-east**. Area bosses still owns that stage text, title and sound.
The Protector card below it shows Zealot kills until 100 and your damage during the rise and fight, then the
result for 60 seconds. Its health is on the scoreboard only. All reads are passive.

Four sources update the Protector values. The latest signal wins during the buildup.

- The tab line (`Protector:` under `Area: The End`) gives a late joiner a starting point. Numbers give the stage directly.
  The provisional order is Resting 0, Dormant 1, Agitated 2, Disturbed 3, Awakening 4
  (imminent), Summoned alive. Imminent means stage 5 and Alive also starts the fight.
- A tremor advances a known stage up to 4. A single tremor cannot establish a baseline.
  The ground shaking marks stage 5 and BEWARE marks the spawn.
- A placed head at Y 5–9 gives stages 1–5. Server block changes and a nearby scan every
  second correct both the count and spot, even after a missed tremor.
- The living Protector confirms the fight and fills a missing spot within 12 horizontal
  blocks. The spot stays fixed during the fight. DOWN opens a 15-second summary window,
  then the stage returns to 0 and the spot clears.

| Spot | X | Z |
| --- | ---: | ---: |
| South | -649 | -219 |
| East | -644 | -269 |
| Centre | -689 | -273 |
| West | -727 | -284 |
| North-east | -639 | -328 |
| North | -678 | -332 |

At imminent, chat shows **End Stone Protector rising · North-east · 74 blocks** with coordinates
on hover. Distance is horizontal. Missing distance is omitted. With an unknown spot nothing is
said, since the game already announces the rise. With this line on, Area bosses leaves out its own
"End Stone Protector soon". The temporary waypoint lasts from imminent through the fight.

Your Zealot kills since joining this lobby or the last DOWN estimate your contribution, also with the Zealot tracker off.
The card caps the count at 100, uses sidebar HP with the body as fallback and shows your
sidebar damage. The summary supplies the actual contribution.

**Protector · #5 · 88,966 (0.9% of #1) · 27/100 Zealots · weight 137** is one example.
Weight is the place base plus up to 100 Zealots plus 50 times your share of first-place
damage, rounded down. The [game notes](game/combat-slayers.md) stop at eighth, so later
places use the Dragon table and show ~. Missing first-place damage also gets ~ and
contributes no bonus. Hover lists thresholds reached for Tier Boost Core (250),
Protection VII and the End Stone Protector Shard (240), plus fights and best place.
The Golem pets are gone from its drops ([guide](game/guides/dragons-and-the-end.md)).
Only summaries with both personal damage and Zealots count toward profile history,
which also tracks top-three finishes, best weight, average capped Zealots and last fight time.

#### Settings

Under `combat.end_protector.`, all switches default on. `enabled` controls the feature,
`rise_alert` the location message, `waypoint` the marker, `result` the summary message
and `location` the world reads and Bosses label. Changes apply immediately.

#### Values and triggers

Under `protector.`, live values are `stage` (absent until known), `phase`, `location`,
`x`, `z`, `distance`, `zealots` (uncapped), `hp` and `damage`. The last result supplies
`last_place`, `last_weight` and `last_damage`. Profile totals are `fights_total`,
`top3_total`, `best_place` and `best_weight`.

| Trigger | Fields |
| --- | --- |
| `protector.stage` | `stage`, `location`, `source` (tab, chat or head) |
| `protector.rising` | `location`, plus `x`, `z`, `distance` when known |
| `protector.spawned` | `location` |
| `protector.down` | `place`, `damage`, `zealots`, `weight`, `seconds_alive` on a complete result |

#### Not verified yet

Run `/sbu record` in The End through one cycle. Capture the Protector widget at each
stage to check words against numbers, the head ID and height after each tremor, distant
block updates, the rise and BEWARE lines, sidebar Protector HP and Your Damage, and the
full summary including ranks, your damage and Zealots. Confirm all six spots as they appear.

#### Not done yet

Loot and profit tracking (including Golem pets and Tier Boost Core) belong to later work.
Dragon profit now uses `EndFightPatterns` for dragon weight. Live weight would need other
players’ damage before the summary. No body highlighting, party messages or chat sending.

### Broodmother (#567, `combat.broodmother`)

The Spider's Den **Bosses** row shows the earliest and latest expected spawn. A measured
window within two seconds shows one time. During the fight, a visible boss within 48 blocks
adds HP, for example **Alive · 3.2k/6k**. The island-wide Broodmother tab widget wins ties
in the same second with the Top of the Nest sidebar. Otherwise the newest stage wins.
The boss body can also establish Alive with an unknown start. Unknown words leave the last
reading intact. Imminent within ten seconds of Alive is ignored.

She returns 2.5 minutes after her death since 0.27.2 ([guide](game/guides/bestiary.md); SkyHanni counts the
same); how that splits into stages has no live timing check here. Until there is enough
evidence, the row keeps the existing BossClock estimates. A consecutive change gives the
new stage a known start. Seeing both ends of a stage gives one sample. For each stage
we keep the last ten durations between 5 and 900 seconds. After two samples for **each**
remaining stage, add their observed ranges with three seconds of margin on each side per
stage. Subtract elapsed time for a known start. For a late join the current stage could
end immediately, so only later stages contribute to the earliest time.

The last eight named lobbies survive hops and restarts for 15 minutes by default. A return
keeps the stage start and labels the arrival estimate **from your last visit**. With
`arrival` on, the first known stage gets one local chat line once the server or profile is known. An optional slain
line gives time alive and the next window. A matching sidebar line in the last ten seconds
can silence that line at the nest. A nearby death counts with Slain or after 30 seconds
without confirmation. History belongs to the profile and includes spawns, kills seen,
nearby kills, fastest timed kill and average uninterrupted Slain-to-Alive cycle.

The soon warning moved here. It fires once when the latest bound reaches the reminder or
Imminent arrives, whichever comes first. The existing `combat.area_bosses` switches
`broodmother`, `title`, `sound`, `chat` and `remind_seconds` still apply. Area bosses
keeps the spawn title, rare sound and its own rule events.

**Settings** under `combat.broodmother` are `enabled`, `nest_quiet`, `learn` and
`mob` (on), `arrival` and `slain_line` (off) and `forget_minutes` (15, range 1–60). Turning off learning
suspends sampling and uses the original windows. Turning off mob reads releases the request.

**Values** under `broodmother.`

- `stage` (slain, dormant, soon, awakening, imminent or alive), `exact`, `source` (tab,
  sidebar, restored or mob), `stage_seconds` for known starts and `at_nest`.
- `earliest_seconds`, `latest_seconds` while waiting, `precise`, `hp` and `max_hp` while visible.
- `cycle_seconds`, `learned_stages`, `spawns_total`, `kills_total`, `kills_near_total`,
  `fastest_seconds` and `last_kill_ago_seconds`.

**Triggers**

| Event | Fields |
| --- | --- |
| `broodmother.stage` | `stage`, `previous`, `exact`, `source` |
| `broodmother.soon` | `earliest`, `latest`, `precise` |
| `broodmother.slain` | `seconds_alive`, `near` |
| `broodmother.arrived` | `stage`, `earliest`, `latest`, `restored` |

**Not verified yet**

Use `/sbu record` in the Spider's Den for one full cycle, ideally two. Capture each tab word,
whether it appears in the header or a line, and every change timestamp to settle the timing.
Check the Mound sidebar and how far away it disappears, the normal and runic name tags
(possibly `[Lv12] Broodmother 6,000/6,000❤`), any Imminent flicker after Alive, and any
spawn or death messages.

**Not done yet**

No reference reads spawn or death chat, so neither is parsed. This is display only.
There is no click to warp, loot tracking (Luxurious Spool or Tarantula pet), boss or cave
spider highlighting, party or chat sharing, custom sound or repeat count.

### Arachne (#639, `combat.arachne`)

Enabled by default in the Spider's Den. The Bosses card keeps its Arachne row and owns the
summon, spawn and kill alerts. This read-only helper adds an encounter card and a label at
(-283, 51, -179) in Arachne's Sanctuary or within 64 blocks of the altar.

The final Calling starts at ~19 seconds. A Crystal shows 0:21–0:37 until the first eligible
dust burst. Starting three seconds after placement, count dust within 30 blocks for 60 ms
from the first particle. Up to 20 means short, more means long. The watch stops after
refinement or cancellation. With no dust, the measured delay goes to the nearer default
(short through 29 seconds). For each of Calling, short Crystal and long Crystal, the profile
keeps eight placement-to-arrival samples between 5 and 90 seconds. Two samples enable the
median and remove the approximate marker. An awakening alone shows an unknown-kind window
of 19–37 seconds and teaches nothing. Timers expire ten seconds past the upper bound.
Server, island and profile changes discard the encounter silently.

The arrival speech starts the clock, and so does any other boss line when no countdown runs, but such a
line only gives a lower bound: she talks through the whole fight. Awakening lines and her last words never start a fight.
A first sighting alone shows a lower bound (≥) and cannot set a record. Placement identifies
the kind, then arrival speech, then the tag. Levels 500 and 143 or at least 100k maximum HP
indicate Crystal. Calling includes levels 300 and 87. Runic means 80k or 400k maximum HP
within 1% for the respective kind.

The card shows health, next split, elapsed time and a ten-minute despawn clock. Crossing
50% or 20% from above warns once per threshold. A rise in visible Brood or Brood without
the boss replaces health with the count. Losing the last Brood before she reappears gives
a small “returns” line. Venom hits count during the fight. The optional compact line keeps the
original on hover and all readers still receive it.

At ARACHNE DOWN the card shows the time for 30 seconds. Known times and bests are stored
per profile and kind, with separate Runic records. With `recap` on, the local recap includes damage and
position if they arrive within 15 seconds, otherwise it prints just the timing result.
A bored message shows Despawned and saves nothing. In the Burrow or near Keepers the card
also works alone, showing their count, nearest distance and any credited session kills.

#### Quiet chat outside the Sanctuary (`quiet_outside`, off by default)

Elsewhere in the Spider's Den this hides other players' Callings (any count) and Crystals, every
`[BOSS] Arachne:` line and her result. In Arachne's Sanctuary, or while the area is unknown,
everything shows. Hidden lines still reach timers, records and rules.

The result starts at ARACHNE DOWN!. From there only blank lines, damagers, the final blow and the
closing bar are hidden. The first line that is anything else ends it and shows, and so does all that
follows, so a slayer or another boss's summary is never swallowed. It also ends at the closing bar,
after 2 seconds, on entering the Sanctuary, and on a server, island or profile change.

- **The bar above ARACHNE DOWN! stays.** It arrives first, looks like every other bar and cannot be
  taken back once shown.
- Always shown: your own Calling or Crystal, your place among the damagers, your final blow, Your
  Damage and any loot, with the blank line or closing bar right after them. Until your name is
  known, every placement, damager and final blow shows.
- If her result has no closing bar and another summary starts within 2 seconds, that summary's first
  bar is taken for hers. Its text always shows.
- Only the fourth Calling starts the countdown. Counts 1/4 to 3/4 are read for hiding alone.

#### Settings

All keys use `combat.arachne.`. The defaults enable `hud`, `altar_label`, `particle_refine`,
`learn`, `phase_alert`, `keepers`, `outline_arachne`, `outline_brood` and `outline_keepers`.
Set `dust_threshold` from 1 to 200 (20) and `range` from 8 to 96 blocks (48). Nearest targets
come first, capped at 30 shapes. ARGB defaults are `arachne_color` FFFF5555, `brood_color`
FFFFAA00 and `keeper_color` FF5555FF. The boss-only `tracer`, `recap`, `venom_alert`, `compact_venom`
and `quiet_outside` start off. **Only enabling `through_walls` shows mobs, tracer or altar label behind walls.**

`hide_brood_tags` starts off. During a fight it keeps the nearest Arachne's Brood name and health
visible and hides the other Brood names in range. Arachne, Keepers, counts and outlines stay
unchanged. Switching it off, ending the fight or warping restores the tags. The shared mob reader
handles level, icons and health before the exact family match. The Brood name is OBSERVED in
SkyHanni's ArachneMinisNametagHider.kt. The full live Brood tag (level, symbols and health)
remains **UNVERIFIED** pending a recording.

#### Values and triggers

Under `arachne.`, widgets can read `state` (summoning, alive, brood, down or bored, absent at idle),
`kind` (calling or crystal when known), `runic`, `countdown_seconds` (upper bound),
`countdown_min_seconds`, `hp`, `max_hp`, `percent`, `brood_left`, `fight_seconds`, `despawn_seconds`,
`last_seconds`, `best_seconds`, `damage`, `position`, `venom`, `keepers_near`, `keeper_distance`
(rounded blocks) and `keeper_kills` (session).

Rules receive `arachne.summoning` (`kind`, `seconds`, `exact`), `arachne.started` (`kind`, `runic`),
`arachne.brood` (`threshold`), `arachne.returned`, `arachne.down` (`kind`, `seconds`, `best`, `new_best`,
`start_known`), `arachne.bored` (`kind`), `arachne.venom` (`source`, `damage`) and `arachne.keeper_killed`.
A trigger can report `unknown` before a kind is available. A later tag can reveal Runic after the start trigger.

#### Not verified yet

Record placement delays, awakening order, both Crystal bursts, current levels, Runic health,
Keeper and Brood tag formats, split thresholds and counts, damage and damager lines, all
three venom sources and the wiki-only bored wording. ParticleSeen lacks speed, so the dust
threshold needs calibration. Keeper kills and their trigger count your own kills, also with a bow or an
ability ([how a kill is credited](game-state.md)); whether a Keeper shows Combat XP needs a recording.
No reference reads the final blow line, and the wording of the 1/4 to 3/4 Calling lines is ours.

#### Not done yet

Brood name-tag hiding, Keeper fragment counting, loot
tracking, party sharing and aligning BossClock's separate 20/40 second estimates with the
learned countdown remain follow-ups.

### Magma Boss phases (`combat.magma_boss`)

In the Magma Chamber on the Crimson Isle, one card (hidden until you show it with `/sbu hud`,
because the scoreboard has the same bars) takes the area boss slot ahead of the miniboss timer. It reads the fight from the sidebar. Boss health can appear alongside
Soaked or Magmas. Each bar shows its coloured fraction as a percentage. Empty bars
add no number. During a split the card says **Kill the magmas**. Forming and reforming
share one phase. The last phase shows the server's remaining health out of 10M.

**Boss return alert** starts off. Turn it on for one local line when the boss becomes
active after forming, provided you saw a fight phase before formation on this visit.
Walking out or warping clears the visit. The separate miniboss timer still handles respawns.
Use the optional Magma Boss phases playtest to check the bars and transition order live.

### Crimson miniboss timers (#381, `combat.crimson_minibosses`)

On the Crimson Isle the **Minibosses** card puts `Up` and `Spawning` first, followed by
the soonest respawns, **Probably alive** and **Not seen**. A warning announces a spawn once. Seeing the
boss afterward confirms it silently. A sighting without a warning can alert on its own.
A kill announcement or nearby mob death starts a countdown. Signals within ten seconds
count once. A missed deadline leaves **Probably alive** until new evidence arrives or the server expires.

Nobody has timed the respawns for us. Until your own kills teach them, four bosses start at 120 seconds and Bladesoul at 300 (the wiki, 2026-12-28: "around 5 minutes"). A `~` on the card and "about" in the chat lines mark such a time.
For each boss we time confirmed kills to the next warning on that server, accepting 30–900
seconds. After three samples, the card shows the shortest to longest of the last ten,
with five seconds of padding at each end. Samples and learned locations follow the profile.
Swapping servers or visiting the Hub keeps up to eight recent servers' timers, keyed by
the sidebar server ID. Away time counts toward the countdown.

Mob reads run only in Stronghold (Bladesoul), Ruins of Ashfang (Ashfang), Courtyard
(Mage Outlaw), The Dukedom (Barbarian Duke X), Magma Chamber (Magma Boss) or within
32 blocks of a known spot. The unverified seeds are (-295, 83, -518) and (-485, 137, -1016)
for Bladesoul and Ashfang. The other spots come from first sightings. Moving a learned
spot takes two consecutive sightings over 16 blocks away. Three empty reads spanning
at least three seconds near a spot suggest a window from now to the maximum delay.
After a sighting we allow 20 seconds unseen for splits. Empty spots never replace a
confirmed kill, teach a duration or produce a reminder.

#### Settings

Under `combat.crimson_minibosses.`, `enabled`, `show_unknown` and all five boss switches
default on. Turning off `bladesoul`, `ashfang`, `mage_outlaw`, `barbarian_duke_x` or
`magma_boss` hides and silences that boss while keeping its individual values and triggers.

- A reminder is a small line. `title` makes it a banner and `sound` adds a sound (both off).
  `chat` defaults off and adds local kill and reminder lines.
  `remind_seconds` defaults to 15 (0–120). `alert_scope` defaults to `zone`:
  the local boss, or the next boss outside those areas. `all` covers every enabled boss. `off` silences all alerts.
- `respawn_seconds` defaults to 120 (30–900); Bladesoul starts at 300 while it stands at 120, and a time you set counts for all five. `learn` defaults on. Turning it off ignores
  saved samples and stops collecting them. `forget_minutes` defaults to 15 (1–60) away.

#### Values and triggers

Under `crimson_miniboss.` each switch ID above supplies `<id>_state` (`unknown`, `waiting`,
`due`, `spawning` or `alive`) and, only while waiting, `<id>_earliest_seconds` and `<id>_seconds`
(latest). `next` names the next enabled boss, spawning first, and `next_seconds` gives its
earliest delay. `zone_boss` names the local boss. `learned` counts bosses with learned times.

Triggers use the same prefix and the display name in `boss`. `soon` and `spawning` include
`seconds` (zero for spawning). `spawned` carries only `boss`. `killed` adds `seconds_alive`
(zero if unknown), `respawn_min` and `respawn_max` in seconds, and the boolean `learned`.

#### Not verified yet

Use `/sbu record` on the Crimson Isle for a kill and respawn of each boss, plus a server swap
and return. Check announcement wording and spacing, whether each boss has both lines,
and who sees them at a distance or without dealing damage. Verify the five sidebar zones,
seed coordinates, three missing spawn points, levels, ☠, Barbarian Duke X spelling and
Magma Boss tags during splits. Check actual intervals, whether Magma Boss follows a global
schedule and whether `SkyblockValues.SERVER` reliably follows swaps. Learning refines
durations and missing spots. Correct zone names and seeds from the recording.

### Ashfang (`combat.ashfang`)

On by default, display only. Reads mobs in the Ruins of Ashfang or within 40 blocks of
Ashfang's seed on the Crimson Isle. A damaged boss, a minion or a Cryogenic Blast starts
the fight. A full-health boss alone stays quiet. The first scan after travel draws live
markers without announcements. The fight ends on a local Ashfang death or ASHFANG DOWN!,
with a ten-second duplicate guard. After 20 seconds without the boss the fight is lost.
The miniboss timers above still own respawns.

Punch the brighter green Soul toward Ashfang. A disappearance within four blocks counts
when HP drops by 1.5–2.5M on that read or the next. Avoid the red disc under a
Gravity Orb (3.5 blocks around it). Markers respect walls. The card tracks HP, DPS, time to kill, elapsed
time, deaths, delivered souls, blaze counts and session kills per active hour. The finish
line stays for eight seconds. Profile totals keep kills, best and average times and souls.
A fight that was already running when you came counts as a kill without a time.

New blaze sightings start a 46.1-second recall estimate with a ten-second guard.
When all remaining blazes vanish together within four blocks of the boss, the estimate
restarts from that observation. A predicted recall shows “any moment” for
five seconds, because the wiki says 50 seconds.
A Follower's Cryogenic Blast starts a three-second freeze chip.

#### Settings

Under `combat.ashfang.`, `hud`, `souls`, `orbs`, `blazes`, `recall`, `freeze`, `orb_line`
and `kill_line` default on. `orb_sound` defaults off, as does `hide_particles`, which clears every particle within
24 blocks of Ashfang while the fight runs. `orb_warn` defaults to 4 blocks
(2–8), once per orb. Set ARGB with `soul_color` (FF55FF55), `orb_color` (FFFF5555),
`follower_color` (FF8A8A8A), `underling_color` (FFFF5555) and `acolyte_color` (FF5599FF).
`soul_textures` and `orb_textures` accept comma-separated additional skin hashes.
Both start empty. Unknown heads never get markers. A head at most 40 ticks old within
three blocks of a recently dead minion supplies a candidate to verify before adding it.

#### Values and triggers

All use the `combat.ashfang_` prefix. Values clear on travel or loss. During the recap
only the state, card, recent flag and profile numbers remain.

- `state` (on or done), `card`, `recent`, `health`, `max_health`, `fight_seconds`,
  `recall_seconds`, `frozen`, `frozen_ms`.
- `souls`, `souls_delivered` this fight, `soul_candidate`, `orbs`, `nearest_orb` in blocks,
  `followers`, `underlings`, `acolytes`.
- Profile `kills`, `best_seconds`, `average_seconds`.
- Triggers are `started`, `killed` (seconds, souls, best in seconds), `recall` (seen
  true for a pull, false for a prediction), `frozen`, `orb_close` (distance in blocks)
  and `soul_delivered`.

#### Not verified yet

Record all four tags including level, colour and skull and check the stripped names.
Confirm worn versus held heads and both hashes, the freeze wording, damage formats
and casters, recall appearance and interval, and the HP step per delivered soul.
A last minion dying near Ashfang can resemble a pull. The timer comes from SkyHanni
9.8.0. No barrier, absorption or recall chat is assumed.

Outside #381 are daily kills and reputation (`crimson-reputation`), the 1,000,000-damage
drop meter, waypoints and world markers, Ashfang, Magma Boss and Vanquisher fight helpers
(orbs, souls and Glare), party or player sharing and a global Magma Boss schedule.
The placed-block scan reaches only 12 blocks. Beacon detection at range needs a later API
and platform change. All alerts are local and nothing is sent to the server.

### Vanquisher (#439, `combat.vanquisher`)

On the Crimson Isle, a spawn line opens a ten-second claim at your feet. A wither spawn sound
within three seconds and 24 blocks can refine the spot. Sound alone never announces a spawn.
Each new Vanquisher within 12 blocks takes the closest open claim, so two lines can account for
two mobs. Yours gets a title and a sound. If the mob never appears, both and the
count still apply and the spot is approximate. Other Vanquishers get a nearby alert and a ping.

Only bodies in the current read get an outline and a short health label, both hidden by walls.
The card below the miniboss timers shows distance, your mob's health when known, recent shares,
estimated kills and your session spawns. Death ends tracking. After 15 seconds missing within
40 blocks we mark it gone. At range we forget it silently after five minutes. Changing server
or leaving the island clears sightings and claims.

The [game notes](game/crimson-kuudra-rift.md#vanquisher) put base odds at 1 in 640 per kill,
then x2 at 640, and certain after 750 (patch 0.27.2); from 640 on the card counts down to that. The estimate counts your own non-Vanquisher kills,
resets on your spawn and saves per profile every 25 kills, on reset and on deactivation.
Your own kill is a mob you left-clicked within about ten seconds of its death, or a bow or ability kill
that shows Combat XP (#1360). The multiplier is an estimate of the streak bonus only.

#### Sharing

Type `/pc !vq` for party or put `!vq` in a message in your current channel. The hint shows the
target, range and destination. Press Enter once to fill the first standalone token locally,
review the whole line (for example `/pc x: 12, y: 70, z: -30 | Vanquisher`), then press Enter
again yourself to send. Or press the [Share key](everyday.md#share-key-everydayshare): its card shows
the same line and one press sends it. The mod sends nothing by itself. The fill also understands
`/p chat`, `/party chat`, `/gc`, `/oc`, `/cc`, `/ac`, `/msg`, `/w` and `/r`. Unknown commands get
no hint. Missing targets and messages over 256 characters get a warning without a replacement.

Your newest living mob comes first, then an approximate spot for 60 seconds after an unmatched
claim expires, then the nearest other Vanquisher seen in the last minute if allowed.
Trusted [chat coordinates](#formats) markers with Vanquisher in the note give a small line
and a 60-second card row. Your own echo is ignored and repeat alerts are muted for 30 seconds.
The original line stays visible. `world.chat_coords` handles trust, merging, expiry and arrival.
Turning it off also turns off received-share alerts here.

#### Settings

Under `combat.vanquisher`, the feature and `title`, `sound`, `nearby_alert`, `party_alert`,
`outline`, `share`, `share_others`, `kills_since` and `hud` default on. `chat` (off)
adds a chat message for yours with the way to share it, which the Share card shows anyway. Empty `color`
keeps the default pink for yours. Use RRGGBB or AARRGGBB to change it. The case-insensitive
`token` takes 2–8 characters without spaces and falls back to `!vq`. Enable `share_server`
to append the server ID when known. It defaults off. `share_channel` is where the Share key sends:
`party` (default), `guild`, `co-op` or `all`.

#### Values and triggers

Under `vanquisher.`, `state` is `none`, `yours` or `nearby`. `distance` (metres to one decimal)
and `health` clear when unknown. `kills_since` and `multiplier` are estimates. `spawned_session`
and `spawned_total` count yours. The tracker also records `killed` for yours.

| Trigger | Fields |
| --- | --- |
| `vanquisher.spawned` | `owner`, `distance` (−1 if unknown), `approximate`, `kills_since` before reset |
| `vanquisher.killed` | `owner`, `seconds_alive` |
| `vanquisher.gone` | `owner`, `seconds_seen` |
| `vanquisher.share_filled` | `owner`, `channel` when the next input matches the edit. Sending is unobservable |
| `vanquisher.share_sent` | `channel`, after the Share key sent it |
| `vanquisher.share_received` | `sender`, `channel`, `distance` |

None carries coordinates. Automatic sharing and death posts are excluded.
Outside #439 are a crosshair line, a below-half-health arrow immunity warning and other fight
helpers, the real server count and pet, perk or attribute bonuses, Nether Star loot and profit,
cross-session hourly rates beyond tracker counters and changes to the chat coordinates reader.

#### Not verified yet

Use `/sbu record` on the Crimson Isle until you spawn one, ideally with a party member who
also spawns or shares one. Check the exact line and who receives it, whether the wither sound
is global and where it plays, the level, ☠ and health format, body visibility, time to despawn
and whether `MobDied` fires. Compare `KillCredited`
with actual kills. Check the `/pc !vq` edit, second Enter and party echo becoming a chat marker.

### Pablo, Sirih and Avorius (#776, `combat.crimson_npcs`)

Pablo can ask for a flower by Abiphone anywhere in SkyBlock. On the Crimson Isle,
pig Sirih asks for Sulphur and Avorius for a Cup of Blood. SkyHanni's three helpers
offer a clickable sack fetch when the item is absent from inventory. They track no phases.
When your sacks hold the item, our chat line ends in **[Fetch 1]**: one click takes one out. The
[Help key](everyday.md#help-key) does the same from anywhere for ten minutes.
Our display remembers one request per NPC per profile. Without a known profile it lasts
only for the session. The card shows the newest request first and the others in details.

#### Values and rules

Under `combat.crimson_npcs_`, `open` counts requests and `list` names them. The newest
sets `npc`, `item`, `item_id` when resolved, `held`, `sacks` when known, `phase` and
occasionally `cost`. A flower uses its exact name ignoring case until the item ID resolves.
Inventory wins (`ready`), then positive stock (`in_sacks`, ~ for estimates), then
`missing`. Unknown stock stays blank. A missing item can show the price of one from
Bazaar buy or lowest BIN. Ironman, Stranded and Bingo get no price. All values disappear
with the last request.

A new request or different flower fires `combat.crimson_npc_asked` with `npc`, `item`,
`held`, `sacks` (−1 if unknown) and `phone`. A repeated request keeps its original time
and can repeat the five-second line after a minute. Already holding the item silences
the line and ping. Moving into ready fires `combat.crimson_npc_ready`. Losing the item
on the isle closes the request and fires `combat.crimson_npc_given`. Both carry `npc`
and `item`. **Given is inferred** from inventory loss. Dropping the item or using
Sulphur elsewhere on the isle can close it too. Another request reopens it.

The latest Reputation header is saved per profile. Known Mage excludes Sirih and
known Barbarian excludes Avorius. Both work with unknown faction. This separate
faction read remains until the manager combines it with `combat.kuudra_keys`.

#### Settings

Under `combat.crimson_npcs`, `hud`, `line`, `pablo`, `sirih`, `avorius`, `count_sacks`
and `cost` start on. Turning off an NPC clears that request. `sound` and `everywhere`
start off. Enable them for a ping with the line or for the card away from the isle.
`forget_hours` defaults to 24 (1–72). Older requests expire silently on load or
at the next minute check.

#### Not verified yet

Record all three face to face and by Abiphone, including the exact spacing around
✆ and whether it remains a plain character. Check Pablo's four forms for additions
and collect the flower names. Avorius might repeat the same lines while declining a cup.
No reference establishes an Avorius call, a thank-you, refusal, early return or
reputation-gain line. Record those, the Reputation header, how much Sulphur Sirih
takes, whether hand-ins fire `ItemLost`, and whether each flower, Sulphur and Cup
of Blood appears in `SackStock` and under what name.

The wiki lists Pablo under Mage extras. Like SkyHanni we accept any faction, but the
reward may be Mage-only. Check with a Barbarian. The Abiphone guide and SkyHanni
changelog disagree on Sirih's pronoun, so the display uses the name. Rewards and
repeat intervals are wiki-only and the meaning of a day is unclear. Neither is shown.

#### Not in this run

No waypoint, menu or tooltip changes, reputation totals,
daily quests, other faction one-shots, reward timers or API changes.

### Matriarch (`combat.matriarch`)

In the Belly of the Beast, follow the blue line to the blue Heavy Pearl pile.
Other piles have green outlines. The route starts low to stay ahead of rising acid.
Within 1.5 blocks of height it favours the nearer pile. Marks respect walls.
The route redraws when piles, order or settings change or you move over a block.

**The way out.** With [walked paths](#walked-paths-worldwalked_paths) on, the line goes on from the last pile to the mouth,
faint while piles are left. After the last pickup it starts at you, in full strength. It follows ground you have walked, else
the ready-made way (hollow dots): over the ledges, up to the "tonsils" you punch and through the mouth above them. A ready-made
way exists in the data from all 179 places there, from the floor at y 12 up; between ledges it dips by up to 3 blocks. A way
that leads further down than 4 blocks is not shown. It belongs to `route` and ends when the sidebar leaves the Belly or you
die. Without a known way there is only `Pearls done · exit`, as before. A pickup counts after the pile is gone for a second,
so the bright line comes with those words. It goes before [every other line](#one-line-at-a-time), also one you asked for. Not checked live: where real piles lie, and how the ledges read in the acid.

The helper keeps the three lowest candidates. Once a visible slime appears, each
pile needs a slime touching its pearl column. Without readable slimes, two or more
stacked Heavy Pearl heads suggest a pile. A pile missing for a second counts once
if you were nearby when it disappeared. The last pickup shows `Pearls done · exit`
for two seconds. Entry, individual pickups and death stay quiet. There is no card.

Outside the Belly the only encounter inputs are the sidebar area and two chat lines.
Own deaths count for three seconds after leaving and Cubs bonuses for ten.
Clearing predicts the next midnight UTC, all year ([crimson-isle.md](game/guides/crimson-isle.md)). Death predicts a ten-minute wait,
unless every pile was already taken. Then the daily reset still counts.
The profile remembers both waits and the daily count. Re-entry cancels either wait.
Walking into Matriarch's Lair early shows the wait at most once in five minutes.
The first area after travel stays quiet. A ready line appears only if the wait ends
while you are on the Crimson Isle.

#### Values and triggers

Under `combat.matriarch_`, `in_belly` reports presence on the isle. During a visit,
`piles` and `belly_seconds` track progress and `pile_source` identifies `body` or
`stack` while piles remain. Known `state` is `ready`, `cleared` or `cooldown`.
`ready_in` gives seconds while waiting. `pearls_today` resets at midnight UTC.
`pearls_session` includes Cubs bonuses. `value_session` uses the profile's current
Heavy Pearl price and stays absent without a price.

Triggers share that prefix. They are `entered` (`piles`, zero after three seconds
without a sighting), `pearl` (`left`), `bonus` (`count`), `done` (`pearls`, `seconds`),
`died` (`pearls`, `cooldown_minutes`) and `ready` (`reason` of `reset` or `cooldown`).

#### Settings

Under `combat.matriarch`, `enabled`, `outline`, `route`, `done_title`, `lair_line`
and `ready_line` start on. `sound` starts off. `near` defaults to 8 blocks (3–16)
and `death_cooldown_minutes` to 10 (1–60). `pearl_textures` accepts comma-separated
skin hashes alongside the known skin in `HeadSkins` and starts empty.

#### Not verified yet

Pile detection, the ten minutes and the midnight UTC reset are estimates pending
a recording. Check both sidebar spellings, the apostrophe and any server change.
Record the head item IDs, heights and stand counts for real and decorative piles.
Check whether the slime appears in `bodies()`. Invisible slimes leave the stack
estimate vulnerable to decorative piles. Check what disappears on collection,
inventory versus sack delivery, and a multi-pearl Cubs message. Capture any pull-in,
no-pearls, collection, Perfume, acid or exit lines and all Belly titles. None of
those messages drive detection. Record a death and confirm reset time and zone.

#### Not in this run

No exit route, profile API lookup, Perfume item or menu detection, price card,
commands, clicks, camera movement or automatic actions.

### Atoms (`combat.atoms`)

In the Mystic Marsh, hold an Atominizer, Charminizer or any lasso to outline Exes
(green), Wais (orange) and Zees (purple). The marks stay for five seconds when
you switch away. An Atominizer adds the harvest to each name, for example
`Exe · X`. A Charminizer joins the closest matching pair with a line and names
the result at its midpoint. Two Exes make a Wai and two Wais make a Zee.
The guide considers pairs over one and up to twelve blocks apart. It keeps a
valid pair until another is at least one block closer.

The shared scan checks worn skins every four ticks within 48 blocks. Same-type
stands linked by gaps of at most one block share a label above their highest
box. Each stand keeps its own outline, using normal stand size if dimensions
are missing. Only the nearest 24 groups are marked. Blocks hide the marks.

Under `combat.atoms`, `enabled`, `tool_only`, `exe`, `wai`, `zee`,
`labels_gives` and `pair` start on, `mark` ([marks](marks.md)) as an outline. Turn off `tool_only` for continuous marking
on the Crimson Isle. Set `color_exe`, `color_wai` and `color_zee` to change the
colours. Invalid entries use the defaults.

The nearest selected type (`combat.atom_nearest`) and distance in blocks
(`combat.atom_distance`, one decimal) are available only within six blocks.
The head read cannot check line of sight, so even this short range can include
a stand behind a wall. There are no counts, triggers or onscreen distances.

#### Not verified yet

Needs a recording on 26.4. Check all three skins, whether visible name tags
exclude stands from the read, how many stands belong together and their spacing.
Check whether clicks hit the stand or another entity with different dimensions.
Measure the actual merge distance and test merging with another player's charmed
atom. The guide's distance limits are estimates.

### Trevor hunts (`combat.trevor`)

On the Farming Islands, Trevor's chat starts a hunt and gives its rarity and zone.
The card below the vanilla sidebar shows where to go, when you arrive, the time
left if known, and session pelts with a rate once measured. The sidebar balance
is separate. A Trapper tab timer or sidebar location can restore a hunt silently
after travel. Without a chat rarity the guide skips animal detection. Chat wins
for five seconds, then the tab zone takes priority over the sidebar.

The nearest boxed mob matching the rarity gets a depth-tested outline and label.
Its ID stays selected for three missing reads, but the outline vanishes on the first.
Same-rarity animals can still be confused. Only the first sighting and the end of
a pending cooldown can give a small line. Reward, return and timeout messages end
the hunt, as does losing the tab timer for ten seconds. Travel cancels reminders.

Within 15 blocks Trevor himself shows what he offers: green **Ready**, blue
**Ready in 12s** or red **Hunt running**. The wait goes on while you visit another
server. We take the NPC body within four blocks of the place that NotEnoughUpdates-REPO
gives for him (`TREVOR_NPC.json`) and read bodies only within 24 blocks of it.

With blindness or darkness, an animal more than five blocks away is not in sight: no
line, no outline and no trigger until the view clears, as the fog hides it.

Walking in one of the six hunt zones teaches a mean position from up to 200 samples.
The zone beacon disappears on arrival or sighting. Before the first visit it stands at a
ready-made place in `trevor_zones.csv`; learned positions take priority.

The ready-made places are path nodes of `island_graphs/THE_FARMING_ISLANDS.json` in
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (commit cf1cf3a7, MIT). Its area nodes carry exactly
the six zone names Trevor uses. Each path node belongs to the area node nearest along the paths, and the anchor is the
most central node of its zone, so it is a place to walk to and not an average (`tools/combat/build_places.py`).
The height is one below the node's: the mapper's feet, not the eyes (#1300).

Talbot's Theodolite gives a height from your feet plus the signed height difference.
The latest range is the absolute difference divided by the tangent of the elevation.
Zero degrees and ranges above 500 blocks are ignored. Exact height draws no ring.
The last two circles give candidate intersections or the midpoint of their closest
edges. Up to six readings score the candidates by squared range error, with the
zone anchor breaking ties. The likely spot is an estimate and can be ambiguous.

| Setting under `combat.trevor.` | Default | Effect |
| --- | --- | --- |
| `enabled`, `hud` | on | Feature and hunt card |
| `outline`, `zone` | on | Animal outline and label, zone pointer |
| `rings`, `spot` | on | Latest range and estimated point |
| `seen_line`, `ready_line` | on | Sighting and ready reminders |
| `npc` | on | Outline and label on Trevor within 15 blocks |
| `cooldown` | 20 | Estimated seconds from start, 0–120 |
| `learn`, `bundled` | on | Sample positions and use ready-made ones until then |
| `forget` | off | Choose all to erase learned anchors, then resets |
| `color` | FFC8915A | ARGB for the world guide |
| `zones` | empty | Hidden whole-block means and sample counts |

Values under `combat.trevor_` are `active`, `rarity`, `zone`, `in_zone`, `animal`,
`distance` (animal, spot, then zone in blocks), `height`, `time_left` and `ready_in`
(seconds), `pelts`, `session_pelts` and `pelts_per_hour`. Triggers under the same
prefix are `start` (rarity, zone), `seen` (rarity, animal, distance), `end` (rarity,
zone, how, pelts, seconds) and `ready`. End reasons are `killed`, `died`, `returned`,
`timeout` and `gone`. Only chat starts count toward hunts and rarity totals.

Cost stays island-scoped. Position sampling runs every 40 ticks, distance every
10 ticks during hunts, the distance to Trevor every 20 ticks. Chat uses anchors, sidebar reads skip duplicate lines and
only Trapper tab changes matter. Mob demand lasts one hunt or a visit to Trevor. The 48 ring segments
are retained across frames and animal movement.

#### Not verified yet

Record all start rarities and zones including colours, bare or prefixed tab zones,
the Time Left format, sidebar balance and location pair, animal level/name/health
tags and other hunters' animals. Capture kill, random death, return and timeout
ordering, all Theodolite replies including 0° and 90°, actual cooldown, busy and
abort lines, and Finnegan Pelt-pocalypse species. The six ready-made zone places were
not checked live by us: note when the sidebar names another area there.

#### Not done yet

Trevor's `CLICK` stand is not hidden. No commands, automatic
acceptance, clickable prompts or between-hunt card.

### Faction reputation and quests (`combat.crimson_quests`)

SAFE, display only, on by default. Turn on Reputation and Faction Quests in /tab.
The HUD editor shows the faction, reputation, gap to the next title and two sample
quests below Ashfang. The live card keeps the full quest list and optional daily rows.
It wakes on the Crimson Isle after a live reputation change,
quest progress or a recognized Town Board page. It stays while quests are outstanding.
On arrival or a profile switch, the first readings set a silent baseline.
Only positive live changes count towards Reputation today. The current faction determines
the title, while the higher of the two saved counts determines Kuudra access.
Friendly, Trusted, Honored and Hero share the Hot through Infernal gates.

Tab supplies the list and checkmarks. Fetch adds inventory and known sack stock.
Fishing uses rises in `fishing.trophy_total` and the fish in `fishing.trophy_last`.
Dojo and Rescue can turn ready from completion chat. A miniboss kill counts
once for daily reputation but can advance a quest twice across two kills.
When Tab omits the amount, the first kill provisionally sets a target of two.
Slot 22 on the Miniboss page can correct it. A category page with COMPLETE there
marks a claim only within 8 blocks of a board. The board has five separate pages (Fetch, Miniboss, Fishing, Kuudra, Dojo), one quest each. Kuudra completion comes
from `combat.kuudra_phase` and `combat.kuudra_tier` in the Hollow. A higher tier counts too.

A per-profile tracker label remembers counts, quests and daily marks.
A list that lost a quest and gained another is a new day and resets daily progress, also when a
name such as Rescue Mission comes back.
A recording of 2026-12-30 (Mage) proved the pages, `COMPLETE`, "1 time" and the tab lines. The reset time, the Barbarian
board, a rescue mission and the Hero widget still need one.

**From the board through the day's quests** (`lead`, #1700). Arriving on the Isle draws nothing. Open any page of the Town Board and a line
along known ground leads to one quest after another, with a beam and its name at the place:

- **The order** is a round by walking distance ([walked paths](#walked-paths-worldwalked_paths)). A quest that can be done in many places
  uses the nearest one. What cannot be done now (a dead miniboss, Blaze Ashes at noon, Gusher outside its time) and the rescue mission come last.
- **Once you are there** beam and line go, and the small card stays while you work. Walk 40 blocks away and they are back.
- **A quest gets ready:** the next one follows by itself. When all are done, the line leads to the board of your own faction.
- **Another one first:** click it in the list beside the board, or type `/sbu faction <quest>`. `/sbu faction next` skips to another, `/sbu faction stop` ends it.
- A warp, a death or a Kuudra run does not end it: it goes on within the hour, for the same profile.
- It ends on a new day, after two minutes without coming nearer, and when nothing is left. The two minutes wait during a rescue
  mission, in the Matriarch's belly and while [another guide](#one-line-at-a-time) leads.

**Without opening the board** only a quest that gets ready while you are on the Isle draws a line, to the board. A Kuudra quest finished in the
Hollow counts when you come back within 10 minutes. The name of the profile arrives seconds after the items; a way that began before it stays (on
2026-12-30 a ready Fetch quest had no line, most likely for this reason).

**What a quest needs** (`plan`, `panel`). The small card on the way (value `combat.crimson_quests_next`) says what is missing first, then where, then what is good to know.
Beside the board stands the whole list with one line each: the first thing missing, else the place. Hover a quest for all of it, click it to go there next.

| Quest | Checked live | Otherwise told |
| --- | --- | --- |
| Fishing | A rod for lava; Vanille: a Starter Lava Rod without enchantments; Mana Ray: 1,200 mana; Obfuscated 1 to 3: the bait; Gusher: its time after an eruption | Where, the chance, and the way to catch it: how high, how near, how long |
| Fetch | What you carry and what is in the sacks, Blaze Ashes: the hour | Which mob or block drops it, the chance, the Bazaar price of what is missing (not on Ironman) |
| Miniboss | Alive, spawning or how long it stays dead | One line on how to beat it |
| Dojo | Armor still on; the test and its rank | The points the rank needs |
| Kuudra | | A higher tier counts too, and the run itself needs no key |
| Rescue | | The recruiter; from there on [its own guide](#rescue-missions-combatrescue) |

**The other open places** (`others`, off by default since #1700) get their name and distance while the way shows, half as strong and without a beam or line: up to
three, quests before minibosses, nearest first. The list beside the board says the same without marks in the world.

**This is not a safe way.** Boards stand in the factions' towns, and we do not know where guards or hostile mobs are.

**Known places.** `quest_places.csv`: both boards, the Dojo, Kuudra, the five minibosses and four fish with one place. `quest_spots.csv`: where the other
fish and all Fetch items are found, up to 40 places each; ways from both boards to every one of them are tested. Only Sulphur has no place, as it lies all over the Isle.
Both use path nodes of SkyHanni-REPO's Crimson Isle graph (MIT) at foot height; who drops what comes from our
[how-to guides](game/guides/README.md). Built by `tools/combat/build_places.py` and `build_quest_spots.py`. The Mage board was compared with a recording (2026-12-30); no other place was.

**Pomtair** stands in the same list for Barbarians: one Enchanted Bone Meal a day gives 50 reputation. The line goes when the tab list
shows exactly 50 more while you are within 12 blocks of him or were in the last 10 seconds (the tab list is late, and you may have
walked on), and comes back with the next day's quests. The window is short because a quest at the board can give 50 too. His words are not
recorded, so we do not read them. The duel with Rollim or Kaus is not in the list: it ends after seven wins, and we cannot tell who
is done with it (there is a to-do template). Suus is left out too: the wikis disagree on 2 or 5 days.

**Fetch quests** count your inventory and sacks. Once both hold enough and the tab still says open, chat offers the missing
number (**[Fetch 8]**) and the [Help key](everyday.md#help-key) does the same. It follows what you carry and ends with the hand-in.

The switches under `combat.crimson_quests.` default on, only `others` is off. `lead`, `plan`, `panel` and `others` are above. Use `hud` for the card,
`hide_claimed` to omit collected quests, `daily_rows` for remaining reputation
sources, and `ready_line` and `title_line` for the two short alerts.

| Values cleared off the Isle | Meaning |
| --- | --- |
| `combat.crimson_faction`, `combat.crimson_reputation`, `combat.crimson_title` | mage or barbarian, current count and title |
| `combat.crimson_rep_to_next`, `combat.crimson_rep_today` | Remaining to next title (zero at Hero) and observed gains |
| `combat.crimson_next_kuudra_tier`, `combat.crimson_rep_to_kuudra` | Next locked tier and remaining reputation, absent at Infernal |
| `combat.crimson_quests_open`, `combat.crimson_quests_ready`, `combat.crimson_quests_claimed` | Counts by state |
| `combat.crimson_daily_kuudra_left`, `combat.crimson_daily_minibosses_left` | Eligible tiers and bosses still worth reputation |
| `combat.crimson_quests_card`, `combat.crimson_quests_recent` | Card content and 20-second activity signal |

| Trigger | Fields |
| --- | --- |
| `combat.crimson_quest_ready`, `combat.crimson_quest_claimed` | `category`, `name`, `faction` |
| `combat.crimson_title` | `faction`, `title`, `reputation` |
| `combat.crimson_quests_new_day` | None |

### Rescue missions (`combat.rescue`)

Talk to the Rescue Recruiter to show the card and a distance beam at the Undercover Agent.
The reputation header supplies your faction. If unknown, a recruiter within 16 blocks
identifies it. The Rescue menu supplies the circled tier from any slot. Faction and
tier are remembered per profile. Completion or a new UTC day clears the tier.
A route already under way keeps it until the mission ends.
Missing information gets a short tab or menu hint.

With [walked paths](#walked-paths-worldwalked_paths) on, a line along known ground leads to the agent too, until the briefing.
It belongs to `agent` and uses `color`. Without a known way the beam stands alone, as before.
It waits while [another guide](#one-line-at-a-time) leads.

**After the briefing a line leads on to the first stop** (`route`), and again after a capture. It ends once you are on the route,
where the stops take over. It goes before a line you asked for, which is back afterwards. The first stop is that of the route in use, ready-made or learned; without a route there is no line.
For Barbarians it keeps three blocks away from four guard places in and outside the Cathedral, on your own ground too. Only this line avoids them:
`/sbu line` and every other guide go on as before. Where nothing leads around them there is no line, only the beam. If you stand in
such a place, the line leads out and not back in.

Ways over the ready-made paths from the agent, measured in a test (2026-12-24), not walked live:

| Route | Blocks | Shortest way, places not avoided | The stops take over at |
| --- | --- | --- | --- |
| Barbarian D | 84 | 84, clear of them | 2 |
| Barbarian C | 133 | 121, through one | 2 |
| Barbarian B | 166 | 159, through one | 4 |
| Barbarian A | 151 | 151, clear of them | 2 |
| Barbarian S, layout 1 | 166 | 159, through one | 7 |
| Barbarian S, layout 2 | 234 | 212, through one | 5 |
| Mage D / C / B / A | 31 / 152 / 57 / 57 | the same, no guard place known | 2 |

Where the stops take over after 2, the way meets the route further on and the guide continues from there.

**Neither line is a safe way.** Barbarians are led to the agent through Scarleton, the Mages' town (Community Center and Plaza);
Mages end inside The Bastion. We do not know where guards walk. **For the Mages' mission no guard place is known**, so their line
is simply the shortest known way through The Bastion. The Barbarians' four places are only those SkyHanni closes for the same
stretch; ours are the nodes of SkyHanni-REPO's graph (MIT) that this closes. The line to the agent avoids nothing: from both recruiters
and quest boards it stays more than 15 blocks away from them, but from elsewhere, such as from inside the Cathedral, it can pass them.
The mission routes are drawn as recorded, and some pass within three blocks of a guard place themselves.

The [Crimson Isle NPC table](https://hypixel-skyblock.fandom.com/wiki/Crimson_Isle)
by Hypixel SkyBlock Wiki contributors (CC BY-SA) supplies all four positions in
`rescue_places.csv`. Dragontail sends Barbarians to the Cathedral. The Community
Center sends Mages to The Bastion. SkyHanni-REPO's graph agrees within 2 blocks for the Barbarians' agent, and within
2.5 for the Mages', which it puts one block lower.

The agent briefing starts the route. **A trail along the ground** in your own guide line style runs through all stops that are left, to the hostage (#1700).
The next stop has an outline; walls hide both. `ahead` adds outlines for the stops after it. A nearer later stop within
8 blocks lets you pick up partway. The last target stays until completion.
Only stops up to 40 blocks further along the route count, as the Mage A route ends beside its
start. If you take another way, three later stops in order move the guide there.
A capture returns to stop 1 and drops the failed attempt. Leaving the area, declining
or timing out ends the guide silently. A world or island change clears it too.

Ready-made routes in `rescue_routes.csv` come from `RescueMissionWaypoints.json` in
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (commit cf1cf3a7, MIT): tiers D to A for both factions
and two layouts for Barbarian S. The source has none for Mage S. Its `barb` and `mage` mean your own faction, as here:
the `barb` routes run through the Cathedral by the Barbarians' agent. A beam marks the start until you reach it, and
again after a capture. If the Barbarian S way looks wrong, switch `layout`; the card shows which one is on.

Without a ready-made route (Mage S), find the hostage yourself. Every 10 ticks the guide keeps a point
if you moved at least 3 blocks. Completion saves 4–149 stops from the latest clean
attempt with known faction and tier. Hitting 150 discards the attempt. A replacement
must cut total segment length by at least 10% unless you choose record. A save gives
one small line. Learned integer routes take priority over bundled ones. There is one
slot per faction and tier, including Mage S and Barbarian S.

#### Settings

| Under `combat.rescue` | Default | Effect |
| --- | --- | --- |
| `enabled`, `hud`, `agent`, `route` | on | Guide, card, agent marker with its line, and the way from the agent to the start and along the route |
| `ahead` | 0 | Outlines for the stops after the next one, 0–10 |
| `radius` | 3 | Reach distance, 1–6 blocks |
| `learn` | on | Save clean runs automatically |
| `bundled` | on | Use ready-made routes until you have your own |
| `layout` | 1 | Which of the two ready-made Barbarian S routes, 1 or 2 |
| `record` | off | Replace on the next completed run, then switch off |
| `forget` | off | Remove a faction and tier or all learned routes, then reset |
| `color` | FFFF8A94 | ARGB target colour, half opacity ahead |
| `learned`, `profiles` | empty | Hidden route and profile memory |

Under `combat.rescue_`, values include `active`, `phase` (agent or route), `faction`,
`tier`, `stop`, `stops`, `caught` when positive, `distance` in blocks and `source`
(learned, bundled, recording or none). The Faction Quests widget alone sets `open`
(✖ true, ✔ false, absent when missing). It never starts the guide.

Triggers with that prefix are `start` (faction, tier, source) at the briefing,
`caught` (previous stop, caught), `failed` (reason timeout, afraid or left),
`done` (faction, tier, seconds since recruitment, caught) and `learned`
(faction, tier, stops, how run or record).

Cost stays event driven with anchored chat, changed tab text, title-gated menu scans
and two CSVs loaded once. Only active missions sample position. Shapes change with
the guide or settings. Distance labels update in the renderer.

#### Not verified yet

Record where Rescue opens (Town Board or recruiter), slot and glyph, all chat in order,
whether completion happens at the hostage or agent, where capture sends you and the
timeout duration. Check all four wiki positions, both tab marks and both reported
Barbarian S layouts. A learned route describes the layout you ran and replaces both. Without `record` it has to
be shorter than both.
No ready-made route was run live by us: check that each tier starts at the beam and ends at the hostage. Check too that the
line to the start gets you there uncaught, whether the four guard places are right and wide enough, and where a capture puts you.

#### Not done yet

No ready-made Mage S route. No hostage name-tag detection, terrain routing,
timeout guide to the Quest Board, clickable retry, clicks, warps or other faction quests.


### Zealots (#229, `combat.zealots`)

In The End (`combat_3`), including Dragon's Nest and Zealot Bruiser Hideout, the card shows
your kills since the last Summoning Eye, kills and eyes per active hour, profile eyes and your
average kills per eye. That last figure appears after your first confirmed drop.

**Special Zealot** shows the average and maximum kills still to go together. After 239 kills
without a spawn, expect **135 kills avg, 162 max**. After 400, it says **next kill**.
The estimate starts at 259 kills using the plain 1 in 420 chance and the guarantee on kill 401
([guide](game/guides/dragons-and-the-end.md)). A Legendary Enderman pet, Zealuck and Bruisers
can bring the average down a little.

Both numbers use `since_special`, including Bruisers even when excluded from the eye stats.
Only a spawn message resets them. If the count reaches 401 without one, the row and both values
disappear until the next spawn message. Check `/pity` for the server count if the tracker missed kills.

- Zealot Bruisers count by default (#510); turn off `combat.zealots.count_bruisers` to skip them. Special Zealots count as kills.
- A special spawn gets a small card at the top right and a rare bell by default (`combat.zealots.spawn_alert`).
  Only a Summoning Eye rare drop in chat increments eyes and resets the streak.
- The `zealots` tracker keeps session and profile counts for `kills`, `eyes`, `since_eye`, `since_special` and
  `specials_spawned`. Rates need a minute of activity and exclude gaps over three minutes.
  `/sbu tracker reset zealots` clears the session and rates. Profile totals and streak survive.
  Opening the Zealot Bestiary in The End saves its summary as `bestiary_kills` without
  changing live counts or active time.
- Widgets and rules can read `zealots.special_average_left` (rounded kills) and `zealots.special_left`
  (maximum), profile `zealots.kills`, `zealots.since_eye`, `zealots.eyes`,
  `zealots.kills_per_eye` and session `zealots.kills_per_hour`, `zealots.eyes_per_hour`.
  Rules can use `zealots.special_spawned` and `zealots.eye_dropped` (field `kills_since_previous`).
- **Outlines.** The Special Zealot gets a red outline and a line from the crosshair (`special_box`, `special_line`,
  both on) from its first read until it dies. It is known by the End Portal Frame it carries, whoever spawned it, so we
  never say the Eye is yours. Chest Zealots (`chest_box`, they carry an Ender Chest) and all others (`plain_box`,
  Bruisers too) are off. Blocks in front hide every outline, and the line needs a clear view from your eyes.
  Carried blocks come from the experimental `Mobs.watchCarried`, which reads Endermen only and never scans placed blocks.

Only your own kills count (#1358): a Zealot you left-clicked within about ten seconds of its death,
or one that dies within 48 blocks while the action bar shows Combat XP and no other visible player
stands closer to it. The second rule covers bows and abilities. In the live recording of 2026-12-17
it credits 9 of 66 Zealot deaths, the nine within three blocks of the player that Combat XP
followed. Before, every death in sight counted, up to 130 blocks away. Counts saved until then stay
as they are. A mob that dies between reads can be missed. Record a crowded End run with
normal and Bruiser tags, spawn and drop chat (including Magic Find), and the Bestiary summary
to verify attribution limits, wording, slot 4 and whether chat precedes the death read.
Check for **259 kills avg, 401 max** at the spawn message and confirm that picking up the eye
doesn't reset that row again. Warp out and back to check the remaining counts.

### Area minibosses (`combat.area_minibosses`)

Golden Ghoul, Old Wolf, Soul of the Alpha, Voidling Extremist and Millennia-Aged Blaze: an outline in plain sight, and
with `timer` (off by default since 2026-12-30, Marc wants no such labels) the seconds until the next where one died (**Golden Ghoul ~5s**, then **any moment**). The first to return has the outline's
colour, the others are grey, at most five within 48 blocks. A place where one stands has no label.

- **Quiet** until you have a slayer quest or killed one yourself in the last five minutes. A warp stops all clocks.
- **Places are learned**, never bundled: where a miniboss is first seen is its place, equal within 8 blocks. A place is kept
  (`learned`, for all profiles) once two different ones started there, so a spot somebody led one to is forgotten.
- **Times are learned** per miniboss from death to return, only when you stayed within 32 blocks. Until three are seen the
  label has a `~` and counts 7 seconds. After that it is the median of the last eight. If none came 10 seconds after the
  longest time seen, the label leaves.
- In the recordings of 2026-12-17 a Golden Ghoul came back 4 to 9 seconds after the last one died, and two places in the Crypts
  hold two or more at once. Old Wolf, Soul of the Alpha and Millennia-Aged Blaze are not in our recordings: names from SkyHanni.

### Loot on the ground (`combat.ground_loot`)

Name, amount and worth above dropped items within 16 blocks, from 50,000 coins (`show_from`), at most five (`max`), best first.
Equal items within 3 blocks share one label with their total, so many small drops count together. Prices follow
`prices.valuation`. Epic and rarer items without a price, and all of them under NPC prices, always show. Off on your
island, in the Garden, dungeons and the Dungeon Hub. We never say a drop is yours: the game does not tell. Dropped items
come from the experimental `GroundItems`, read five times a second only while a feature asks. Items that hang still or ride
a stand (shops) are left out. A feature that names some drops itself says so through `GroundItems.label()`, and those get no
second label here.

### Ender Nodes (#786, `combat.ender_nodes`)

In The End, purple outlines mark up to 16 nearby nodes, nearest first. A server particle
packet counts once at its base position, before spread, Minimal or local filters. Endermen's
client effects never count. A quarter or three quarters along an axis points to the block
on the lower or higher side respectively (check Y, X, Z in order). Five portal and five witch
packets across the block's faces in three seconds confirm it. Outlines respect depth and
the 32-block range limit even for long-distance packets. Range and expiry refresh every ten ticks.

- A block change removes the outline. Mining chat removes the targeted node or the nearest
  within six blocks. A first hit alone leaves it up. Server, island and profile changes clear it.
- The first `ENDER NODE!` with a known profile starts the card. Earlier lines are discarded.
  Each line counts one node and either a Nest or the named quantity. The first 64 names get
  separate counters per profile, then extras share Other. The card ranks up to three by session
  value then quantity. Profit uses prices at discovery (NPC on Ironman, Stranded and Bingo).
  For a Gauntlet the higher of its normal worth and three Dragon Essence at instant sell after tax
  counts toward loot, hourly profit and `ender_nodes.mined`. **Profit incl. altar** marks sessions that used
  essence. No bonus is assumed. Missing essence prices and NPC profiles leave ordinary worth alone.
  Changing prices never revalue old drops.
  Unpriced drops, including Enderman pets of unknown rarity, add no estimate.
- Mite Gel from the Endermites of a Nest counts for three minutes after it, picked up or straight into the sack. What goes from
  your bag into a sack was counted already and does not count again.
  `/sbu tracker reset ender_nodes` clears session counts and active-hour rates, keeping totals.
- The card starts hidden in `/sbu hud`. Under `combat.ender_nodes.`, `enabled`, `outline`, `tracker` and `hud` start on. `filled` starts
  off, `color` is ARGB `FFC77DFF`, `range` defaults to 32 blocks (8–32) and `hold` to five
  seconds (2–15) after confirmation. Tracking works without the packet hook or outlines.
- Under `ender_nodes.`, widgets read `near`, `nearest`, `mined`, `mined_total`, `per_hour`, `nests`,
  `drops`, `profit`, `profit_per_hour`, `unpriced` and `npc`. Rules receive `found` (x, y, z, distance),
  `mined` (item, amount, value or −1, session) and `nest` (session).

**Not verified yet.** Record single, 5x, rune, Enderman pet and Nest lines with glyphs and hover
to verify wording and pet rarity. Record portal and witch packet coordinates, fractions, counts,
spread, rate per face and always-show flags. Check confirmation delay and false positives at
5 + 5 in three seconds, block changes on mining, the next spawn and frame time with several outlines.

### Ghosts (#619, `combat.ghosts`)

In The Mist in the Dwarven Mines, the Ghosts card shows session kills, drops, coins and
profit, plus rates per active hour for kills, coins, profit and Combat XP. Enabled by default.

- `kill_source` defaults to `auto`. The tracker compares the Ghost count in the Bestiary
  tab widget with the previous profile reading. A first reading, decrease or jump over 50
  sets the baseline. Readings elsewhere in the mines update only the baseline.
- Missing, MAX or over 60 seconds old? Each positive Combat XP gain up to 10,000 estimates
  one kill (`~`). Fast kills can share a gain. Choose `xp` to always estimate or `bestiary`
  to count only numeric changes. Add Bestiary in `/widget` for exact counts.
- Rare drop chat counts Sorrow, Plasma, Volta and Ghostly Boots. Only lines showing Magic
  Find enter the average. `sack_loot` adds other positive sack rows;
  what a sack compacts counts once, as the raw item. Prices use Bazaar instant
  sell, then lowest BIN, then NPC. A `~` on profit means some loot had no price.
- `coins` counts purse gains from 2 through `coins_cap` (default 15,000). Open menus, the
  three seconds after a menu closed and collected auctions are sales and never count.
  Other gains in that range can slip in. The million-coin bag counts separately from chat.
  `bag_alert` shows a small line. `alert_value` sets the threshold for a line about rare drops
  (default 1,000,000, zero includes unpriced drops). Sorrow also shows the previous streak.
- `/sbu tracker reset ghosts` clears session counts and rates. Profile totals, the streak
  since Sorrow, the best expired Kill Combo and the Bestiary baseline survive.
- Widgets read `ghosts.in_mist`, `kill_source`, `bestiary_level`, `bestiary_kills`, `kills`,
  `kills_total`, `since_sorrow`, `sorrows`, `drops`, `average_magic_find`, `best_kill_combo`,
  `coins`, `profit`, `profit_unpriced`, `kills_per_hour`, `coins_per_hour`, `profit_per_hour`
  and `combat_xp_per_hour` (all under `ghosts.`). Rules can use `ghosts.drop`, `ghosts.sorrow`,
  `ghosts.bag_of_cash` and `ghosts.kill_combo_ended`.

**Recording needed.** On 26.x check The Mist boundaries, Ghost level digits or Roman numerals,
MAX and widget update frequency. Capture all four drops with and without Magic Find, the icon
(U+E01A or ✯), and whether sacked Sorrow, Plasma and Volta still print chat. Compare purse
gains with and without Scavenger against the cap, match the bag line to its purse jump, check
single and rapid Combat XP gains, and record a grouped Kill Combo expiry.
The tracker reads both `1,187` and `1.187` as 1187 kills.

### Bestiary (#654, `combat.bestiary`)

Add Bestiary in `/widget` for a card showing the latest family gaining kills, its tier,
kills left to the next tier and max, pace and estimated time to tier. Only server counts
give credit. Two tab readings at most 60 seconds apart establish a gain. Pace needs three
kills and 30 seconds, uses up to five minutes per family and resets after a 90-second gap.
Focus expires after a minute. Max shows for ten seconds. Ghosts takes precedence in The Mist.

Open `/bestiary` and visit areas to compare them across the profile. The panel ranks known
families, accents this page and totals its known progress. It shows the milestone and the first
suggestion's current Magic Find when available. A milestone is 10 tiers and gives +1 Health
(live recording: `+293 Health` at milestone 293), more in the [reward notes](game/skills-collections-progression.md#bestiary).

**The way to the next reward.** Below that stands the next milestone that gives more than Health: Grandma Wolf's upgrades at 5, 10, 15
and 20, and the +10 SkyBlock XP of every tenth milestone, from 10 to 510. The Beastslayer's Codex gets its next rarity at every 50 up
to 300, which are tenth milestones, so it is named there: `Milestone 50 · Common Codex, +10 SkyBlock XP`. (Until the review of
2026-12-25 the goal between 20 and 300 was the next Codex only, up to 49 milestones and four rewards of SkyBlock XP away.) The numbers
are from the [Bestiary guide](game/guides/bestiary.md); the recorded menu at milestone 293 shows only `+1 Health` for 294, which fits. With it the tiers still missing, about how
many kills they take at the least, and the three places with the most of those tiers; on a place's own page its mobs instead.
`/sbu bestiary next` says the same in chat with the mobs of four places. Mobs not met yet count too: they are the cheapest.

- Only places whose page you have opened count, since we do not know your kills elsewhere. If those are not enough for the
  milestone, the panel says so and names no sum of kills.
- Left out: mobs of an event (Spooky Festival, Diana, Jerry, winter, sharks, Shiny Pig) and rare finds (the bracket of Mythic
  catches, Legendary critters, Plhlegblast, Littlefoot, Queen Ant, Tewtil). Few kills say nothing about the time those take.
- The kill goals are in `bestiary.csv`, built by `tools/combat/build_bestiary.py` from NotEnoughUpdates-REPO (MIT), with six
  families corrected there. They hold 5,135 tiers, the game counts 20 more. A family whose next goal in the menu differs from the list is left out.
- `~` before the tiers means the menu's `Total Tiers Unlocked` was not read yet.

[Text sources](game-state.md#bestiary-654) cover SkyHanni's menus and Ghost widget plus SBO's
cap and Magic Find. Search and other parent titles need supporting lore. Area counts and
level variants stay separate. Subtract the fraction under next tier, using exact kills for
a matching rounded count. Overall supplies the max threshold. Hidden progress leaves it
unknown unless previously learned. Tab updates preserve higher readings and retain kills
at MAX. Exact menu readings can correct them. A tilde marks estimates and readings over
seven days old in the panel.

Under `combat.bestiary.`, `hud`, `panel` and `hide_locked` default on. Choose `rows` (1–10,
default 5) and `sort` (`next` by default, `max`, `share` or `time`). Optional local lines
are `near` (0 off, up to 1,000 kills left) and `tier_line` (off). No chat reminders.

Under `bestiary.`, focus publishes `family`, `tier`, `kills`, `to_next`, `to_max`, `percent`,
`per_hour` and `minutes_to_next` when known. Profile values are `milestone`, `closest`,
`closest_left`, `known_families` and `complete_families`. Rules receive `tier_up` (family,
from, to, kills, complete) and `near` (family, left, target tier) once per tier after a baseline.

**Not verified yet.** Use `/sbu record` across areas for tab order, multiword names, digits,
apostrophes, cumulative counts, lag and jumps. Compare spelling with menus. Capture area,
in-progress, complete, locked and tier-zero families with Overall Progress shown and hidden,
variant slot 4, Fishing titles, Search Results, milestone claims, Magic Find and Strength.

#### Highlight a Bestiary mob

Open a mob's own page and press **Highlight mob** beside the menu, or type `/sbu bestiary <mob>`
anywhere for a mob whose page you have seen. The same again turns it off. `/sbu bestiary` lists
your mobs and `/sbu bestiary off` clears them. A green ✓ marks them in every Bestiary menu and
the panel names them. Nothing in Hypixel's menu is clicked.

Picks match the whole mob name, so Spider does not catch Cave Spider. The names listed on the
mob's own page count too, as do corrupted mobs and mobs with a modifier such as Runic. They are
kept in `combat.mob_highlight.names` in quotes, next to your `/sbu highlight` names, and use the
same colour. `/sbu highlight add <mob>` and `remove <mob>` change one name. `/sbu highlight <names>` and `/sbu highlight clear` replace that whole list, picks
included. Boxes need `combat.mob_highlight` on and never show through walls. Under
`combat.bestiary.`, `highlight_button` and `highlight_marks` default on.

**Check live.** That the button's command runs from an open menu, how ✓ sits beside the tier
label, and that name tags use the names on the mob's page.

**Not in this run.** Estimates without the widget, area routes, future stat rewards and
unclaimed milestone reminders.

### Summons (#632, `combat.summons`)

The card appears while your summons are nearby. It sorts by remaining health percentage,
lowest first. Each row shows current and maximum health from the tag. Without a printed
maximum the highest reading so far is our estimate, so a damaged summon can look full
at first. The meter and up to 16 visible body outlines use green above 50%, amber from
25% through 50% and red below 25%. The last row counts labelled souls nearby.

A valuable summon triggers a title and sound once at or below the warning threshold.
It must recover more than ten percentage points above that threshold to warn again.
When a tag disappears, we wait at least one second and check again. A returning tag
cancels the notice. A despawn or Seraph recall in the two seconds before disappearance
or during the wait explains the loss. Changing context clears the roster silently.
Otherwise a summon last seen in range gets a local death message with its name and
maximum health. A more distant summon counts as lost.

A soul is known by the skin of its head, also without a spawn message (#1321). The skin comes from
SkyHanni-REPO (MIT); your own `soul_textures` count beside it. Until the first soul with a known skin
since the game started we may guess instead, and after it never again. A guess
requires a spawn message this session, an itemless head at most 40 ticks old
and a death within 2.5 blocks in the past two seconds. A mob disappearing within 16
blocks also counts as a possible death. The nearest such mob supplies the name, level
and health when known. A confirmed head without a nearby death reads “Soul”. Labels
follow the head until it disappears. Crowded fights can produce wrong matches.

#### Settings

All keys start with `combat.summons.`. The feature is on by default on SkyBlock.

- `hud` and `outline` start on. `range` defaults to 16 blocks (4–64).
- `warn_percent` defaults to 25 (5–90). `valuable_health` sets the minimum maximum HP
  (0–2,000,000,000, default 0). An empty `valuable_names` accepts any name. Otherwise
  one comma-separated substring must also match, ignoring case.
- A low summon gives a small line. `warn_title` and `warn_sound` (both off) make it a banner
  and a sound. `death_alert` (on) tells a death in local chat, with a title and sound only once
  you set `valuable_health` or `valuable_names`.
- `soul_labels` and `soul_guess` start on. `soul_textures` takes comma-separated hashes of further
  skins, initially empty.
- `compact_chat` and `short_tags` start off. Compact chat shows the name and mana cost
  with the original on hover and hides despawn and recall lines. Readers still see them.
  Short tags remove your ownership prefix and keep the remaining colours. `hide_tags` (off) hides
  the tags altogether.

#### Values and triggers

Widgets can show `summons.count`, `summons.lowest_percent`, `summons.lowest` (name and
percentage), `summons.total_health`, `summons.souls`, `summons.deaths` this session and
`summons.mana` for the last spawn. Both lowest values disappear with the last summon.
[Rule fields](customization.md) cover `summons.low`, `summons.died`, `summons.spawned`
and `summons.gone`.

#### Not verified yet

Record the ownership tag with levels, icons and optional maximum, mana above 999,
despawn timing, silent deaths, Seraph recall and how often souls appear and how long they stay.
Nobody has checked the soul's skin live with our mod, nor whether you also see other players' souls.

#### Not done yet

The summon cap is unknown. Coverage of Seraph recall in other contexts needs recordings.

<a id="deployables"></a>
### Runic and corrupted mobs (#583, `combat.special_mobs`)

Dark purple (§5) at the start of a basic mob tag signals Runic. A Diana name starting
with “Runic” alone means nothing here. Corrupted tags wrap “Corrupted” and the mob name
in two obfuscated characters. We strip both for alerts and the card. On a corrupted tag
without a level, the first character could supply the purple colour, so we ignore it.
The feature stays quiet in the Rift and dungeons.

The smallest ordinary maximum health seen for each name and level confirms Corrupted
at 3×, Runic at 4× and both at 12×, allowing 1% for rounding. When tag colours are
unavailable, 4× and 12× can identify Runic and both respectively. A 3× ratio alone
never identifies Corrupted. Changing island, server or profile clears the comparison.

Only the nearest 30 visible bodies get outlines or labels, never through walls.
Loose tags can still count and alert. With an alert switched on, a first sighting gives one title and sound,
with a shared ten-second cooldown. Sightings, attributed kills and chat rune drops
count by session and profile. A dual sighting or kill counts in both categories.
Add **Special mobs** in the HUD editor for nearby counts, nearest mob, session kills
and runes. The card starts hidden.

#### Settings

Under `combat.special_mobs.`, `enabled` and `box` start on.
`alert_runic` and `alert_corrupted` start off, `mark` ([marks](marks.md)) as an outline. `range` defaults to 32 blocks (4–64).
`runic_color`, `corrupted_color` and `both_color` accept RRGGBB or AARRGGBB,
defaulting to `FFFF55FF`, `FFAA00AA` and `FFFF5555` respectively.

#### Values and triggers

Under `combat.`, `runic_near` and `corrupted_near` count nearby mobs.
`special_nearest` and `special_distance` give the closest name and rounded blocks
when present. `runic_kills`, `corrupted_kills` and `runes_dropped` are session counts.

- `combat.special_spotted` carries kind, name, level (−1 if unknown), distance, source
  (tag, name or health) and confirmed. Muting alerts leaves this trigger active.
- `combat.special_killed` carries kind, name and level (−1 when no tag said it) for your own kill: a mob you left-clicked within about
  ten seconds of its death, or a bow or ability kill that shows Combat XP (#1360). That proof comes up to
  a second later, so `after_runic` can miss a rune whose chat line is faster.
- `combat.rune_drop` carries rune, tier, count and `after_runic`. This flag requires
  an attributed runic kill in the previous five seconds. Slayer rune drops count too.

#### Not verified yet

Use `/sbu record` during playtest step `special_mobs` with each kind, including both if possible.
Capture exact tag text and each part's colour, whether the level remains and starts in §5,
and the corrupted glyphs and their colours. Compare maximum health to ordinary mobs of
the same level (3×, 4×, 12×), including under Derpy. Check runic sea creatures, Zealots,
Diana “Runic” names and purple Rift and dungeon tags. Record rune, Corrupted Fragment
and Sulphur drop chat to compare with the known slayer rune format.

#### Not done yet

Runic area bosses (Arachne and Broodmother), slayer miniboss support, dungeon attributes
(`dungeons.starred`), name hiding, rune prices and profit are outside this feature.
No reference reads the Fragment or Sulphur drop lines, so neither is counted.
Fishing's Totem counts are unchanged. The Target card and `combat.health` labels still
show names like `aCorrupted Zombiea`. Non-letter glyphs need a domain `mob.name` fix
before those tags can have outlines.

### Deployables (#261, `combat.deployables`)

One card below the sidebar shows nearby power orbs, flares, Umberella, lanterns and Black Hole.
Each timed row has an icon and a meter. The strongest in-range tier wins within each category.
“Radiant covered by Plasmaflux” means Radiant takes over immediately if Plasmaflux ends or
leaves range. An orb head alone shows a name.

**Mana regeneration.** One line under the rows says what covers you now: "+125% mana regen". Alert Flare and
Mana Flux give 50, Overflux 100, SOS Flare and Plasmaflux 125. Warning Flare, Radiant and the rest have none.
The numbers are from the items' own lore as of patch 0.28 (NotEnoughUpdates-REPO `a8b83fa`, 2026-12-19); the
community wiki has the same. The lore also says "Only one deployable buff applies", but not which. So two that agree
are said once, and when an orb, a flare, an Umberella or a lantern differ the line reads "Up to +125% mana regen".

**Where the reach ends** (`show_range`, off by default) draws a low fence, 12 blocks to each side of you, once you
are within 8 blocks of the edge. It is blue while you are covered and red when you left your own and nothing as good
took over. Only the deployable that counts gets one, never a covered one or somebody else's you walked away from.
Your own shows its whole edge for five seconds after you place it. The reach is a ball around the stand, so the fence
is where that ball ends at your feet: nearer than 40 blocks under a flare that hangs high. Blocks hide it.

**Flares** (#1321) have no name and no timer. We know the three by the skin on their stand, worn or held;
the skins come from SkyHanni-REPO (MIT). A flare burns for three minutes and reaches 40 blocks from its stand.

- **Launched near you:** the stand appears within 24 blocks while you have been there for three seconds.
  The time is exact, and stays so when you walk off and come back.
- **Already burning** when you arrive, on foot, by teleport or by warp: the client cannot tell its age.
  The card says "up to 2m 10s left", without a meter. It gives no `flare_seconds`, no `placed` trigger and no
  warning before the end.
- **Yours** is the one that appears within three seconds of your click with that flare. One click claims one
  flare; a neighbour's is mistaken for yours only when it appears between your click and your own flare.
  Only your own counts for the reminder and warns before the end (`warn_others` adds
  the rest).
- Of two equal flares the row follows yours, then one with a known time, then the one that lasts longer.
  The same goes for two equal orbs or lanterns, and equal ones give no "covered by" line.

Only your own deployable shows a red "out of range" row, orbs as well as flares. The `placed` trigger fires for one
that appears within 24 blocks once you have been there for three seconds, or right after your click with that item.
It waits for the time to show (a Black Hole's takes a second). What stands there when you arrive or warp in is no news.

**Whose it is** (#1334). Orbs, lanterns and Umberellas never say, so only your own click decides: a new one of the kind
you clicked with, within 8 blocks of where you stood and three seconds, is yours. New means its time is full, so a
stranger's half-spent orb that comes into view after your click is not. Of two new ones the nearest to the click counts,
and one click claims one. "This ability is on cooldown" takes the click back. After a refusal the game does not
tell in chat, a neighbour who places the same kind right beside you within those three seconds still fools it.
A Black Hole names its owner half a block under its timer (`Spawned by: `), and that line wins over any click. It is
kept apart from the same line of a slayer boss or a mob the hole pulls in. Yours stays yours when you walk off and
its stand comes back as another entity. After a warp only a Black Hole can still be known as yours.

**Full time:** 60 s for every orb, 180 s for a Black Hole, five minutes for Umberella and lanterns. One that starts higher
(120 s orbs and 600 s Umberellas exist) gets twice that for its meter.

Under `combat.deployables` in `/sbu settings`, adjust the following options.

- `warn_seconds` defaults to 10 (0–60). A small line fires once. Set it to 0 to silence
  expiry alerts. `warn_title` and `warn_sound` make it louder and default off, as does `warn_others`.
- `range_warning` defaults on. Leaving your active deployable for two seconds gives one line.
  `show_covered` defaults on and controls overlap hints. `show_range` defaults off (see above).
- `hide_flames` defaults off. It hides flame particles within 2.5 blocks of every flare we see, and no others.
- `remind` defaults on. After your slayer boss appears, you enter a Mineshaft or your trophy
  total rises on Crimson Isle, the mod waits `remind_delay_seconds` (5 by default, 0–30).
  It suggests the last kind used in the most recently used missing category on this profile,
  only for placements in the past seven days. Each reason has a one-minute cooldown.

Widgets can use `deployable.active`, `orb`, `orb_seconds`, `flare`, `flare_seconds`,
`umberella_seconds`, `lantern`, `lantern_seconds`, `soonest_seconds` (your active timers)
and `out_of_range`, all under `deployable.`. Rules can listen for `placed`, `expiring`,
`expired`, `left_range` and `missing` under the same prefix. See the
[recording checklist](game-state.md#deployables-261) for unverified assumptions.

**Not verified yet.** Nobody has checked the three flare skins live with our mod. Also open: whether the
effect is centred on the stand, whether a new flare removes the old one, from how far a stand stays in view, and
whether the stand carries a visible name (then we would not read its head). The fence has not been compared with
where the buff really stops, and which buff wins between an orb and a flare is not known. Orb lifetimes are settled:
the lore and the recordings of 2026-12-17 say one minute (Radiant only by its lore and by tags of 37 and 32 s, more than
the wiki's 30). Those recordings hold only other players' deployables, so your own click has not been seen live yet.

### Ragnarock (#491, `combat.ragnarock`)

This SAFE feature starts enabled on every SkyBlock island. The Ragnarok mana spend must
arrive while you hold a Ragnarock axe (`RAGNAROCK_AXE` or another `RAGNAROCK` variant).
That keeps the Berserk ultimate and the fishing creature separate. The card below Damage
shows a channel meter and “Don't get hit”. Losing health adds “hit taken”. Only a chat
cancellation interrupts the cast, even if the line arrives up to half a second into Active.
Cancelled stays visible for five seconds and the warning includes the time to recast.

The action bar sets the phases when it shows them: its `CASTING IN 3s` countdown keeps the
channel open and its bare `CASTING` starts the buff at that moment, not at the timer's guess.
The words come from SkyHanni `ItemAbilityCooldown.kt`. Without them the timer decides:
after the configured channel plus half a second of grace, the card counts down the buff.
The success alert and card use the flat Strength gain in the ability description or its
percentage of the displayed Strength stat. That first stat number already includes the
displayed bonuses. We never add the bracketed figures or multiply by stars again. A tilde
marks an estimated gain. Unknown gains get a generic active alert.

This is the casting follow-up to [Item ability cooldowns](everyday.md#item-ability-cooldowns-308).
Ready in uses its deadline, including corrections. With no entry, `~` marks a fallback
from cast start. The cooldown tracker owns the ready ping.

#### Settings

Under `combat.ragnarock.`, `show` defaults to `auto` during phases and cooldowns.
`always` also shows Ready while holding the axe. `off` hides only the card.
`cast_alert`, `cancel_alert`, `title` and `sound` start on. Turn off titles for local lines.
`end_alert` starts off and adds a silent line when the buff ends.
`channel_seconds` defaults to 3 (0.5–10), `buff_seconds` to 10 (1–60) and
`cooldown_seconds` to 20 (1–120). `fallback_percent` defaults to 150 (0–500) when
the description gives no gain. Zero disables that estimate.

#### Values and triggers

Under `combat.ragnarock_`, widgets get `phase` (channel, active, cancelled or idle),
`strength` (current or last successful gain when known), `seconds_left` during a phase,
`ready_seconds` while cooling down and session `casts` and `cancels`. Island, server
and profile changes clear the session silently. Rules with the same prefix can use
`cast` (strength, estimate, island), `active` (strength, seconds), `cancelled`
(after_seconds, ready_seconds) and `ended` (strength). Missing trigger numbers use -1.

Feedback stays local. Rules can announce locally. Nothing sends party chat, clicks or draws
in the world. Confirming success by sound
needs a recorded sound ID and `Sounds.watch`. Phase colours on hotbar slots belong to the
items overlay. The API lacks total Strength. Wither Shield and other channels are outside #491.

#### Not verified yet

Use `/sbu record` on Crimson Isle with a Ragnarock for five clean casts, two while
taking hits, one without enough mana and one swap away mid-channel. Check the wording
and timing of the mana spend at channel start, the exact cancellation line, whether
cancelling consumes the cooldown, and whether swapping or putting the axe away cancels.
Measure channel, buff and cooldown lengths with and without cooldown reductions.
Check the gain description and how reforges and stars affect it, and that the
action bar shows `CASTING` for the whole buff.

### Fire Freeze (#516, `combat.fire_freeze`)

Enabled by default anywhere in SkyBlock. Right-click the Fire Freeze Staff to mark the
circle at your feet. The movable card shows time to impact and how many mobs are inside,
then the frozen count and shortest time left, or **Missed** for two seconds. The ring
stays where you cast. Mob labels follow each target. In the Hub, `world.diana_info`
keeps its own labels and these labels start hidden.

**Other players' circles** (`others`, on by default) come from the sounds at their middle: a thinner ring with **Freeze 3.2s**,
then the time left above each mob it froze. They never open the card, alert or fire a trigger. One charging sound in the
middle of its fall proves nothing, so a circle first shows at the first or second sound. Walls hide ring and labels.

The action-bar mana spend confirms a click when its ability contains the word “freeze”
in any case, and so does the first charging sound at your feet. The sounds that follow set the time to the
impact, so lag moves the countdown too. A covered action bar without sound leaves **~Charging** and the estimate still runs.
With no click event, the mana line can start a circle while you hold the staff.
The shared `cooldowns.state` deadline takes priority and blocks early clicks. A tilde
on the cooldown marks the local fallback. On F3/M3 the Professor's Guardians weakness
line starts a separate **Cast in** countdown, then **Cast now** for three seconds.
All alerts are local. Nothing is sent to the server.

#### Settings

All keys below use `combat.fire_freeze.` and take effect immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `show` | `auto` | Active timers and misses. `always` adds Ready while holding the staff. `off` hides the card only. |
| `others` | on | Circles of other players |
| `ring`, `labels`, `hub_labels` | on, on, off | Charging ring, individual timers and permission to label in the Hub |
| `delay_seconds`, `freeze_seconds` | 5, 10 | Time to impact (1–10) and frozen duration (1–30) |
| `radius`, `height` | 5, 5 | Horizontal radius (2–10 blocks) and tolerance above or below the centre (1–10) |
| `cooldown_seconds`, `confirm_ms` | 10, 1500 | Fallback cooldown (1–60 s) and mana confirmation window (0–5000 ms) |
| `again_seconds`, `again_alert` | 5, on | Remind once per batch at 0–15 seconds left (0 disables). Toggle the local “Freeze again” alert. |
| `immune` | `Manticore` | Comma-separated names, case-insensitive, also with a word before them ("Empyrean Manticore"). Bosses count unless listed. |
| `professor`, `professor_seconds`, `professor_alert` | on, 3.0, on | Dungeon cue, delay in tenths (0–15 s) and “Cast Fire Freeze” alert |
| `title`, `sound` | off, on | Use a title instead of a line and play a ping |

#### Values and triggers

Use the prefix `combat.fire_freeze_`. Values include `phase` (charging, frozen, cooldown
or ready), `lands_tenths`, `in_circle`, `frozen` (count), `frozen_tenths` (shortest),
`ready_seconds`, `confirmed` (current or last circle), `casts` (confirmed this session)
and `professor_tenths`. Island, server and profile changes clear the session.
Triggers are `cast` (confirmed, island), `landed` (caught, island), `ending` (count,
seconds_left) and `professor_now` (seconds of delay). Muting alerts keeps triggers active.

#### Not verified yet

The two sounds are SkyHanni's reading (`FireFreezeFeatures.kt`): `entity.elder_guardian.ambient` at volume 0.2 whose pitch
falls from 2 to 0 with `2 × pitch + 1` seconds left, and `block.anvil.land` at volume 0.6 and pitch 0.492 at the impact. Stand
next to a teammate's cast and compare. Use `/sbu record` while casting into a crowd. Check the mana-line ability name, ring
alignment, horizontal radius, vertical reach, label height on tall mobs, and the
5 s delay, 10 s freeze and 10 s cooldown. Check immunity for Manticore, dungeon bosses
and Guardians. We restart a second freeze from its impact. Check whether it extends
the first instead. On F3/M3 verify the exact Professor line and best cast delay.
The 5/10/10 timings and 3.0 s Professor delay (Odin, 2026-10-24) remain adjustable estimates.

#### Not in this run

Hiding or replacing Hypixel's particles needs a platform hook. Frozen mobs get labels only, without boxes
or glow. Item tooltips and slot cooldown text belong to `features/items`.

### Etherwarp (`combat.etherwarp`)

On by default across SkyBlock (SAFE). Hold an Etherwarp Conduit or sneak with an
Aspect of the End or Void carrying `ethermerge=1`. The accent outline marks the
first landing block. A warning outline says **No room** or **Mana**. The latter
requires both a known mana reading and the Ether Transmission cost in the held
item's lore. The shared ability reader keeps Instant Transmission's cost separate.
No cost means no mana prediction. Soulflow and server-side restrictions are not checked.

The Helpers marker look controls the box and label. Even “always” keeps this
preview behind walls. Turn off `label` or `show_fails` to simplify the mark, or turn on
`distance` for rounded metres. A miss publishes **Too far** without a world mark
or HUD hint. Aiming into empty sky is common and gives no honest anchor for a label.
An unloaded chunk or an invisible barrier clears the prediction. No sounds, inputs or camera changes.

Like the wand preview, this queries `VisibleBlocks.etherwarp` once a tick while
equipped. It uses player position and look, independent of smooth teleport,
with eye heights 1.62 standing, 1.27 sneaking and 0.4 swimming. The limit is 57
plus 0–4 from `tuned_transmission`. The walk crosses voxel boundaries, advancing
all tied axes together. Distance measures entry into the target cell. The outline
uses the bounds of the vanilla selection shape. Feet start at the next whole cell
above the collision top (minimum one up). Both that cell and the next must be free.

**Short teleports** (`short`, off) get a faint outline on the block you would stand on: Aspect of the End and
Void (8 plus tuning), Wither Impact (10, a blade with all three scrolls), Sinseeker (4 plus tuning) and Leech (3, 4, 5). Nothing shows when the
jump ends in the air or against a wall. The steps follow Skyblocker's prediction (LGPL-3.0-or-later), without its
rules for diagonal walls, so a corner can differ. Not checked live.

**Verify live.** Slabs and carpets catch the ray. Fences need two cells above
their 1.5-block collision. Flowers and buttons let the ray and player through.
Signs, banners, tripwire hooks and pressure plates catch the ray but allow standing.
Heads, pots, ladders, comparators and repeaters allow the ray but block standing.
Piston heads are treated as passable for both. Check these exceptions, exact corner
ties and the range boundary against server landings, especially connected fences
and ceiling edges. Compare a merged Aspect and a Conduit on the private island.

### Ability areas (`combat.ability_areas`)

Enabled by default across SkyBlock. Right-click the Fire Veil Wand to start a ring
that follows your feet even after you swap items. A faint ring and **Maybe burning**
mean the cast is an estimate. The Fire Veil mana line confirms it. A covered action
bar leaves the estimate running. A second click during a confirmed burn only restarts
the timer if confirmed. A mana line alone can start a burn while you hold the wand.

Hold the Gyrokinetic Wand to preview a flat ring just above the first surface you
aim at. A miss clears it. While Gravity Storm cools down the ring is grey: the cast is known by its
sound (SkyHanni), as the action bar no longer has a mana line for it (Odin). Both rings respect walls.
The card below Fire Freeze shows the remaining burn time and separate visible mob
counts. Gyro appears on the card when at least one mob is in range. Counts use the
nearest point of each body or its feet when only a name tag is available.

On the Crimson Isle, the three nearest Wisp pools in range get ground rings
that respect walls. The nearest turns green and says **Heal** at or below the
health threshold. Unknown health leaves the rings cyan. Step inside any pool
to hide the label and dim that ring. No card, sound or automatic alert.

**Ichor Pool** (`ichor`, on): the Hollow Wand's `Casting Spell: Ichor Pool!` puts a ring of 8 blocks where you stand,
with the seconds left of 20 above it. Cast again on the same spot, the time starts again. The ring turns pale while you are in it. In Kuudra your place is offered on the
[Share key](everyday.md#share-key-everydayshare) for 8 seconds as `Ichor pool casted at -101 79 -106`, and that line from a
teammate (Athen writes it too) puts a ring there, within 100 blocks. Nothing is sent by itself. Radius and time are the wikis'.
The pet check reads the summoned name (`pet.combat.extinguish_wisp`, SkyHanni
`GeorgeHelper.kt` and Skysoft `pets.json`). Frost, Glacial and Subzero Wisps
have Extinguish. Droplet does not. Until the pet is known, detection stays on.
Switching pets, dismissing one or warping clears the rings and partial bursts.

#### Settings

All keys use `combat.ability_areas.` and apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `veil`, `gyro` | on, on | Switch each preview independently |
| `pool`, `pool_any_pet` | on, off | Show Wisp pools. The second switch allows another pet or no pet |
| `pool_line` | off | While **Heal** shows, a line from the crosshair to that pool |
| `pool_range`, `pool_low` | 24, 60 | Centre distance in blocks (8–48) and health percentage for **Heal** (0–100, zero disables it) |
| `pool_color`, `pool_low_color` | FF55FFFF, FF55FF7F | Normal and highlighted ring colours, RGB or ARGB hex. Invalid colours fall back to defaults |
| `ichor`, `ichor_color` | on, FFFFC83D | Ichor Pool rings with their time, and the ring's colour |
| `veil_radius`, `veil_seconds`, `confirm_ms` | 3.5, 5, 1500 | Radius (1–10 blocks), duration (1–15 s) and confirmation window (0–5000 ms) |
| `gyro_radius`, `gyro_reach` | 10, 24 | Radius (2–20 blocks) and aim range (4–48 blocks) |
| `height`, `count`, `card` | 5, on, on | Maximum vertical gap (1–15 blocks), mob counting and HUD |
| `veil_style`, `gyro_style` | ring, ring | `ring`, `disc` (flat, lightly filled, with an outline) or `sphere` (a wire globe of the same radius). Disc and sphere are hidden by blocks |
| `veil_color`, `veil_ending_color`, `gyro_color` | FFFFA340, FFFF4646, FF62D6FF | RGB or ARGB hex for the burn, final second and Gyro. Invalid entries use the default |
| `hide_flames` | off | Suppress `minecraft:flame` particles within the burn radius plus one block of you, so another player's wand and flames further off stay. A boss burning beside you is inside too. Always disabled in Dungeons and Kuudra’s Hollow (`kuudra` / `kuudras_hollow`) |

#### Values and triggers

`combat.fire_veil_tenths`, `combat.fire_veil_confirmed` and `combat.fire_veil_mobs`
describe the burn. `combat.gyro_mobs` and `combat.gyro_distance` describe the target,
with distance from your feet in tenths of a block (e.g. 12.3 blocks). Inactive
values disappear. Turning off counting also removes both counts.
`combat.fire_veil_cast` carries `confirmed` (true) and `island` once per confirmation.
`combat.fire_veil_ended` carries `seconds` on expiry. Island, server and profile
changes clear the preview silently.

`combat.ichor_pool_seconds` is the time left of the Ichor Pool you stand in, else of the one that lasts longest.
`combat.ichor_pool_inside` is true while you stand in one. Both disappear with the last pool.
`combat.healing_pools` counts all pools in range (up to six), even when only
three are drawn. `combat.healing_pool_distance` gives the nearest centre distance
in blocks rounded to tenths. `combat.healing_pool_inside` is true within 1.5
blocks horizontally and vertically of any centre. All three disappear when
none are in range. `combat.healing_pool` carries `distance` once per new pool.
`combat.healing_pool_entered` fires once per pool, even if you step back in.

#### Not verified yet

Record both radii, Fire Veil duration and the exact `Fire Veil` mana line
(SkyHanni `ItemAbility.kt`, `FireVeilWandParticles.kt`). Check Gyro reach,
whether it centres on a block or the surface hit, and whether a wall hit drops
to the ground (Skyblocker `GyroOverlay.java`).

Ichor Pool: whether it lies at your feet or where you aim, and its cast line (Athen `IchorPool.kt`, IQ).
**Wisp pools need a screen recording** of the optional Crimson Isle step.
`/sbu record` omits particles. Skysoft `HealingPoolLine.kt` is the only packet
reference. Check for 12 evenly spaced long-distance cloud packets at radius
1.5, the actual healing edge, repeat interval and lifetime. We require ten
distinct points in 150 ms and expire the ring one second after the last hit.
Check whether this flickers, whether other effects match and whether another
player's pool heals you before changing the any-pet default. No spawn countdown.

#### Not in this run

Filled discs, spheres and filtering just your own flame particles.

### Armor stacks and Ferocity (#629, `combat.stacks`)

Enabled by default across SkyBlock. The card below Fire Freeze appears while stacks
or a positive Ferocity bonus are active. It shows the bonus name and glyph, count
and limit, the next loss and Ferocity. Hold HUD details for peak and time at max. Green means full and amber marks
losses; **Next loss in** counts down to the first one. A `~` marks estimates when worn lore is missing (10 stacks, 4 seconds).

Each gain restarts the first loss countdown. After two consecutive losses the
measured gap predicts later losses for that symbol this session. The count always
comes from the bar. Three missing bars end the fight.

Add Ferocity to Stats in `/widget`. If Stats lacks that line, the first active
stack card gives a hint. The last value held steady without stacks for 30 seconds
becomes the baseline. Only increases above it show as a bonus.

#### Settings

Under `combat.stacks.`, `stacks` and `ferocity` show their respective rows by default.
`full_alert` (off) announces reaching max once until a drop, with a ping if `sound`
(on) is enabled. `dropping_alert` (off, since it came 38 times in three hours of slayers) warns once at max with `warn_seconds` left
(default 1.5, range 0.5–4). `lost_alert` (off) announces a drop from at least three
to zero. `baseline_seconds` defaults to 30 and accepts 5–300.

#### Values and triggers

The armor card publishes `combat.stacks`, `combat.stacks_max`, `combat.stacks_set`,
`combat.stacks_symbol`, `combat.stacks_decay_tenths`, `combat.stacks_peak`,
`combat.stacks_full_seconds`, `combat.ferocity`, `combat.ferocity_base` and
`combat.ferocity_bonus`. Rules can use `combat.stacks_full` (`set`, `max`),
`combat.stacks_dropping` (`set`, `seconds`) and `combat.stacks_lost` (`set`, `from`)
even when local alerts are off.

#### Not verified yet

Record `armor_stacks` with the current stat glyphs. Check the tiered bonus and piece
count, symbol, limit and decay lines, especially Fervor and Hollow. Check whether
zero appears, whether losses happen together, and the decimal Ferocity glyph line.

#### Not done yet

The timer estimates the next loss. Refreshes at a capped count are invisible to
the value observer. The card cannot identify which buff caused a Ferocity gain.

### Slayer (`features/combat`, feature `combat.slayer`)

- HUD widget **Slayer** (move it with `/sbu hud`), no title: the quest and its
  progress are on the sidebar, so the card leaves them out. It is quiet until something matters: the boss within 5 kills (or your
  warning, if that is more), a phase or an attack, `Dies in`, the last 30 seconds of the boss. Bosses killed and the session profit wait for the details key.
  The rest (boss health, average time from quest start to kill, profit per hour, last drop, RNG meter, slayer level)
  shows while the HUD details key (Left Alt) is held and in the editor. It fades after 10 s
  without quest progress, a kill, a new quest, a boss hit or a drop (design-system.md, "When active").
- A small card at the top right and a warning sound when the boss spawns (setting `combat.slayer.spawn_alert`).
- **Tier V wolf** (Hypixel 0.28): the Packmaster Soul counts as Sven tier V everywhere: quest,
  minibosses (Follower Soul, Primal Soul), 100,000 coins, 1,500 XP, kill records and the collection
  log. The menu suggests a tier V only from that line's level 7. Which name the sidebar shows is not
  recorded, so both are read.
- `combat.boss_highlight.line` and `combat.slayer_minibosses.line` (both off) draw a line from the crosshair
  to your boss or your nearest miniboss while you can see it, never to one behind a wall. To a [Packmaster Soul](#packmaster-soul-combatpackmaster)
  it follows into the wolf it possesses.
- `slayer.boss`, `slayer.progress` and `slayer.xp_current` stay when the card is off, as the other slayer
  features follow your quest through them.
- Values for your own widgets and rules: `slayer.boss`, `slayer.progress`, `slayer.bosses_session`,
  `slayer.bosses_per_hour`, `slayer.average_seconds`. Triggers: `slayer.boss_spawned` (field `boss`)
  and `slayer.boss_slain` (fields `boss`, `seconds`). Kill counts are kept per profile (tracker
  `slayer`).

#### Yang Glyphs and Nukekubi skulls (#329, `combat.void_glyph`)

In The End, **Glyph in hand** warns you when your Voidgloom picks up a beacon. Follow the flight
trail and the line to the nearest landing. **Break the glyph** means left-click the marked block.
The Slayer card shows how many are down, the nearest countdown, distance to its centre and
**reach** within 4.5 blocks. Reach is a distance estimate, without a line-of-sight check.
Under two seconds the row turns red and an out-of-reach glyph pings once a second.
Markers respect walls. If placed blocks cannot be read, the card says **Glyph marker unavailable**.

The first watched scan excludes existing beacons. A new block must be within three blocks of the
last flight sample or within `link_range` (12 blocks) of your boss. A new flying stand must start
in that range or appear within three seconds of release. Nearby simultaneous fights can overlap.
Your own break (`BlockMined`) within one block and one second of disappearance counts as a clear.
Without a break, disappearance from 0.75 seconds before expiry onward counts as a likely explosion.
Earlier losses and blocks still present three seconds after expiry count as neither. The timer starts
at five seconds, then uses the median of the last five inferred explosions, limited to 3–8 seconds.
Leaving scan range late can look like a miss. Counts and learning reset on profile change.

**Heads** shows the count and nearest distance within 20 blocks. A skull is known by its skin (#1321), from
SkyHanni-REPO (MIT); Skyblocker uses the same one. `skull_textures` adds comma-separated hashes of further skins.
Until the first known skin since the game started, `skull_guess` marks **guessed** skulls: unknown heads first
seen under 60 ticks old within eight blocks of your boss. After it, or with your own hashes, nothing is guessed.
Skulls count only during your own fight. One that first shows more than eight blocks from your
boss and nearer to another player's Voidgloom is left to that player.

Settings under `combat.void_glyph` include `warn_carried`, `title`, `sound`, `urgent`, `marker`, `line`,
`skulls`, `glyph_color` and `skull_color`. Optional `miss_chat` and `skull_alert` start off.
`glyph_tenths` (50) and `reach_tenths` (45) use tenths of a second and a block respectively.

Rules can read `slayer.void_glyph_state`, `slayer.void_glyph_seconds`, `slayer.void_glyph_distance`,
`slayer.void_glyph_in_reach`, `slayer.void_glyph_count`, `slayer.void_glyph_lifetime`,
`slayer.void_glyph_learned`, `slayer.void_glyphs_cleared`, `slayer.void_glyphs_missed`,
`slayer.void_skulls` and `slayer.void_skull_distance`. Triggers under `slayer.void_` are
`glyph` (state carried/thrown/placed, seconds, distance), `glyph_cleared` (seconds_left, cleared),
`glyph_missed` (missed, lifetime), `skulls` (count on first appearance) and `skulls_clear` (last gone).

#### Voidgloom laser (#393, `combat.void_laser`)

In The End, the Slayer card follows your own Voidgloom Seraph. **Laser** shows seconds left
to the nearest tenth and a draining meter. The row turns green below two seconds. The same
time floats above the boss while you can see it. A title and warning sound mark the start.
Wait for **Laser over** and the ping before going back in. The timer can reach zero while
the boss is still riding.

**Phases** follow the hit shield, normal damage and Broken Heart Radiation. A laser starts
when the boss rides a new seat. Its age tells us how much time has already passed, even on
a late arrival. Two consecutive reads without the seat confirm the end. We measure from the
seat's birth to the first missing read only if we saw it within ten ticks of birth and the
boss stayed in view. After two measurements the timer uses the median of the last five
valid lengths in this profile's session, limited to 4–15 seconds. Until then it uses
`laser_tenths` (initially 8 seconds).

With Tier IV and maximum HP known, `2/3` means the second of three lasers. The default
`laser_at` points correspond to 175M, 105M and 35M out of 210M HP. **Laser in** shows
the damage left to deal within `soon_percent` of a point. Hold HUD details to see **Next
laser** earlier. A warning repeats only after healing beyond twice that margin. If riding
cannot be read, a leading `~` marks an estimate. Unshielded health must hold steady within
0.3% of maximum HP of a point for a second. The estimate ends more than 0.5% below the
point or three seconds past the expected end. Estimates never train the timer.

**Settings** under `combat.void_laser` are on by default. `title` and `sound` announce the
start, `end_alert` announces the end and `soon` shows the advance warning. `soon_percent`
defaults to 3 (1–15). `label` and `label_color` control the floating time (ARGB `FF7DCFFF`).
Turn off `learn` to always use `laser_tenths` (80, range 40–150). `estimate` enables the
health fallback. `laser_at` accepts comma-separated fractions or decimals between zero
and one, highest first after sorting. Invalid lists revert to `5/6,3/6,1/6`.

**Values and triggers** use `slayer.void_laser_` followed by `state` (soon or laser),
`seconds`, `length`, `index`, `total` (when known), `next_health` (HP to deal), `source`
(ride or health), `learned` and `last_seconds` (last measurement). `slayer.void_lasers_session`
counts ended lasers and `slayer.void_fight_phase` reports shield, damage or laser. Triggers
with the same `slayer.void_laser_` prefix are `start` (index, total, seconds, source),
`soon` (index, health_left) and `end` (index, lasted, measured).

**Not verified yet**. Use `/sbu record` for all three Tier IV lasers and a Tier III fight.
Check the ride, seat type and initial age near zero, each laser's duration, health pinned
at 175M/105M/35M, and whether the shield returns between lasers and at what HP. Check for
rides on lower tiers, whether moving tags break `ownBoss()`, any start or end chat or tag
lines, label clearance above the tags and riding failures in `/sbu status` and the client log.

Beam directions and dodge cues need a recording of the beams, hit and Vitality counts need
player health or effects, and particle hiding, a general damage indicator, glyph or Nukekubi
changes and ride timers for other bosses remain separate work.

#### Nukekubi heads (#407, `combat.void_heads`)

On by default in The End during your own Voidgloom fight, including Tier IV lasers.
The Slayer card counts the heads; the Heads card (below Slayer) is one to add in `/sbu hud`. It uses the same unnamed player-head stands within
20 blocks as [the glyph feature](#yang-glyphs-and-nukekubi-skulls-329-combatvoid_glyph).
Configure detection once under `combat.void_glyph`. Heads are known by their skin. `skull_guess`
is only a fallback until the first known skin since the game started. A warp during a fight
does not repeat the warning or count the same wave twice.

The card estimates damage per second as `base × n × 2^(n−1)` for n live heads. The
unverified base is 800 at Tier III and 2,000 at Tier IV. With a known tier and maximum
health, two Tier IV heads against 40,000 health show **~8k/s · 20%**. A local warning
fires once per upward crossing of `warn_count` (2, range 1–5) or `warn_percent`
(25, range 0–100, zero disables it). One head stays quiet unless the count threshold
is 1. Damage wins simultaneous crossings. A placed glyph keeps its title and the
warning moves to a two-second line. `sound` controls the warning sound.

Turn toward the head closest to your crosshair, with the nearer head winning ties.
The line disappears when you face it. Hold the dot until the gaze meter fills.
The compact card puts the cue beside the count. Hold the HUD details key for
separate rows and the oldest head's age.
Labels below the heads show age since detection or hold percentage on the selected
head. With no view direction, ages and damage still work. `gaze_tenths` defaults to
5 (2–20 tenths of a second). `aim_tolerance_tenths` adds 20 (0–100 tenths of a degree)
to the head's apparent radius. `hud`, `labels`, `line` and `sound` default on.
`color` and `aim_color` default to `FFE0AF68` and `FF9ECE6A`. No marker draws
through walls. All cues are local and send nothing to the server.

New arrivals join the current wave. A full second empty confirms a clear, timed
to the first empty read. The card shows the last and best times for three seconds.
Session totals follow your profile across island visits. A disappearance counts as
your break if you held the gaze within 150 ms of the target duration in the last
second. Heads last seen beyond 18 blocks drop out of the totals. Other departures
count toward wave size without crediting a break.

Rules can read the values in [customization](customization.md). Triggers are
`slayer.void_heads_wave` (count), `slayer.void_heads_danger` (count, plus dps and
percent when known), `slayer.void_head_broken` (age in seconds, left) and
`slayer.void_heads_cleared` (seconds, heads, broken).

**Not verified yet**. Use `/sbu record` through a Tier III and a Tier IV fight.
Check the skin (known from two mods, never seen live by ours) and stand height, movement
after arrival, how far from the boss heads appear, gaze duration, damage at each count,
delay before a broken stand disappears and heads per wave by tier.

This feature never aims, moves the camera or clicks. Particle hiding, total fight
damage, Tier V and Riftstalker heads are out of scope. The existing Slayer card
Heads row stays unchanged.

#### Fire pillars and pits (#363, `combat.blaze_fire`)

On the Crimson Isle the **Fire** card follows an Inferno Demonlord quest. For a T2+ pillar,
left-click until the hit count reaches zero. The usual target is eight hits in seven seconds.
The card reads hits from the tag, so a Wisp helping with hits should count too. Each new
whole-second reading starts a clock that advances at most one second. Repeated tags and changes
to hits alone keep that clock running. Without a pillar or a pit the card is empty, also when the details key opens it. The card prioritizes your most urgent pillar by time
left, then other players' pillars if enabled, then pits.

Ownership is an estimate. A tag within `link_range` (16 blocks) of your boss counts as yours.
We keep its last position for four seconds during demons, then use half range around you.
Other players' pillars are silent unless `others` is on, including outside a quest. Only your
pillar gets a visible-only outline (`marker`, `marker_color`, `urgent_color`). The first warning
is followed by pings from `warn_at` (5 seconds). A second warning sounds at two seconds or
earlier if you need more than `pace_hits` (3 hits per second). Use `title`, `sound` and `urgent`
to adjust alerts. Zero hits ends the warning immediately. A missing tag counts as broken above
one second and missed otherwise if hits remained. Session counts are estimates.

For T3 and T4, [Fandom's Inferno Demonlord guide](https://hypixel-skyblock.fandom.com/wiki/Inferno_Demonlord)
puts DDR Apocalypse at one third health (15M of 45M and 50M of 150M). Up to five pits appear
repeatedly and ignite after 1.5 seconds. With `pits` enabled, a drop through `pit_percents`
(default 33, a shared comma list of whole percentages from 1 to 99) warns once per crossing
when both boss health values are available. Healing more than five percentage points above
the threshold re-arms it. Health alone cannot locate pits or detect later waves below it.

The guide mentions orange terracotta. Until a recording confirms the block, `pit_blocks` is
empty. Adding comma-separated block IDs enables red outlines for nearby placed blocks and
a fresh warning when new ones appear within eight blocks. Move before `pit_lead` (15 tenths)
expires. During the next six seconds, standing in a detected pit for over half a second
repeats the warning at most once a second. All outlines respect walls. All advice is local.
The player aims, clicks and switches items.

Rules read `slayer.fire_pillar_seconds`, `slayer.fire_pillar_hits`, `slayer.fire_pillar_distance`,
`slayer.fire_pillar_own`, `slayer.fire_pillar_behind`, `slayer.fire_pillars_broken`,
`slayer.fire_pillars_missed`, `slayer.fire_pits`, `slayer.fire_pits_seconds` (zero while burning)
and `slayer.fire_in_pit`. Triggers under `slayer.fire_` are `pillar` (seconds, hits, own, distance),
`pillar_urgent` (seconds, hits, reason of time or pace), `pillar_broken` (seconds_left),
`pillar_missed` (hits_left), `pits` (source of health or blocks, percent for health) and
`in_pit` (once per wave).

#### Riftstalker Bloodfiend (#597, `combat.vampire`)

In the Rift, the Slayer card follows your own Bloodfiend while its quest is active.
It shows health even when the boss tag lacks the skull used by the general boss tracker.
The helper is on by default and never clicks or uses an item.

- **Twinclaws** counts down from the seconds on the tag. A plain tag shows **Now**.
  The title adds **Ice** when you carry Holy Ice. This checks inventory only.
  `twinclaws_cue_seconds` (0 is off, up to 3) adds a second message, **Holy Ice now**, that long before the hit.
- **Mania** starts on the tag or after 40 ticks of riding. The ride supplies the countdown.
  The same row shows whether your feet are over green terracotta. Stepping off gives
  **Back on the green**. An unreadable floor leaves the status blank and gives no warning.
- **Steak** shows the HP left to reach 20% of maximum health. Wait for **Use the steak!**, and
  the green outline if you turned `outline` on. Only the ready glyph on the health tag confirms the timing.
- **Killer Spring and Blood Ichor** show counts and the distance to the nearest effect.
  A ping marks the first effect in a group. Labels and outlines respect walls.

**Settings** under `combat.vampire` include `twinclaws_title`, `mania_title`, `steak_title`,
`ring_check`, `ring_alert`, `effect_alert`, `effect_guess`, all on, and the boss `outline`, off.
`mania_ride_seconds` sets the total ride duration (26 seconds, range 10–40).
`steak_soon_hp` defaults to 300 (0–3,000, with 0 always showing the estimate).
The ARGB defaults for `outline_color`, `steak_color` and `effect_color` are
`FFFF5555`, `FF55FF55` and `FFFFAA00`.

Both heads are known by their skins from the first fight (SkyHanni-REPO `Skulls.json`, MIT, notice in
`data/combat/head_skins.LICENSE.txt`). An unknown young, itemless head first seen within eight blocks of the boss is
still guessed while Hypixel may have changed a skin: **Spring?** means a likely Spring on tiers III–IV or either
effect on V. Tiers I–II never guess, and `effect_guess` turns it off. For a new skin, copy the **bare hash** shown by
`/sbu values slayer.vampire_last_head_texture` into `ichor_textures` or `spring_textures`: they add to the known ones.
Separate multiple hashes with commas and omit the `texture:` prefix.

**Values and triggers** use `slayer.vampire_`. Rules can read phase, tier, health, timers,
ring safety, Steak readiness, effect counts and distance. Triggers announce Twinclaws,
Mania start and end, leaving the ring, Steak readiness and the first effect.
See [customization](customization.md#bloodfiend-rules) for keys and event fields.

**Not verified yet.** Record a tier III+ fight and a tier V Ichor at Stillgore Château.
Check the ownership line, tag heights and grouping, missing skull, full Mania text,
Twinclaws timing, Steak glyph and `HOLY_ICE` item ID. Compare the vehicle type and 26-second
ride estimate with landing and the reported 22 seconds of immunity. Check safe and unsafe
floor blocks, both head hashes and false positives from nearby heads.

**Not done yet.** Impel, Clotgoyles and ring-coloured titles remain open. MobReader still needs to flag skull-less Bloodfiends as bosses
for the shared highlight and timer.

#### Healing Melon (`combat.melon`)

In the Rift (live mode `rift`, island ID `the_rift`), the Hearts card shows current and
maximum hearts, a red meter and the best heal you carry while low. The count includes
all three kinds across hotbar and backpack. Skysoft’s item list gives `HEALING_MELON`
7❤, `JUICY_HEALING_MELON` 9❤ and `LUSCIOUS_HEALING_MELON` 12❤. No melon shows as
“None”. The reminder never selects, moves or uses an item.

Enabled by default. Set `where` to `chateau` (Stillgore Château and Oubliette, default),
`quest` (active Vampire quest) or `rift` (anywhere). Leaving that scope clears the card
and values. Every two ticks we halve vanilla health and maximum health, ignoring absorption.
At or below `hearts` (4 by default, range 0.5–20), one warning sounds and a title appears
for 1.5 seconds. Full health never warns. Recover more than half a heart above the threshold
to re-arm. Set `repeat_seconds` to 1–30 for reminders while low (0 disables repeats).
Turn off `title` for a three-second line, `sound` to mute it or `without_melon` to skip
warnings when carrying none. See [Healing Melon rules](customization.md#healing-melon-rules)
for heart and inventory values and low and safe triggers.

**Not verified yet.** Record the heart bar against vanilla health, including extra Rift gear
hearts and the Oubliette. Capture both sidebar area lines, all three item IDs, lore and
actual heals, whether a bite consumes the melon or has a cooldown, and any chat or action
bar feedback when healing.

**Not done yet.** Inventory reads give no slot for a hotbar check or highlight. The reminder
doesn’t check the 50 mana cost, Slayer requirements or cooldown.

#### Atoned Horror explosion (`combat.revenant`)

On your own tier V Revenant quest, the first `Boom!` tag starts a countdown on the Slayer
card and above the boss. A title and sound warn you. The ring turns red at or inside the
horizontal radius. Step outside it. If you are still inside with two seconds or less left,
you get one “Back off” line, and a ping when `sound` is on. The ring and label respect walls.

**Settings** under `combat.revenant` default to on for `title`, `sound`, `back_off`, `label`,
`ring` and `learn`. The [wiki snapshot](game/combat-slayers.md) suggests 5 seconds
(`boom_tenths` 50, range 10–100) and 7 blocks (`radius`, range 3–15). Ring and label use
`color_danger` (FFFF5555) inside and `color_safe` (FF7DCFFF) outside.

**Timing.** SkyHanni’s DamageIndicatorManager.kt confirms the tag. We follow the same
boss ID even if the health line disappears. Two consecutive reads without the tag confirm
the end at the first absence. Reads can lag by 0.2 seconds. Only complete observations
lasting 1–10 seconds count. After two, the median of up to five replaces the estimate
and its `~` on this profile (tracker `revenant`, label `boom`). At zero the display stays
on “now” until the tag disappears.

**Values and triggers** use `slayer.revenant_`. See [customization](customization.md).
`boom_last` includes short flashes. `boom_gap` measures seconds from first sight to the
first charge, then between charge starts. Neither predicts the next blast.

**Not verified yet.** Record two charges in the Hub Crypts. Check whether the tag starts
at the freeze or the blast, its duration, repeats, height and whether it replaces health.
Check the owner line, body visibility, actual radius and whether bedrock appears in block
reads early enough to warn.

**Not done yet.** Advance predictions, TNT circles (no TNT entity read), a TNT-safe spot,
tier III/IV Enrage, other players’ bosses and party messages.

#### Sven's pups (`combat.sven_pups`)

On a tier I to IV Wolf quest in the Hub or The Park, the Slayer card shows **Pups 3 · boss resists 75%**
while your boss's pups live. Since Hypixel 0.28 the boss can be hurt during the call: its menu says each
pup gives it 25% damage resistance, so this is no "invulnerable" warning. When the last pup has been gone
for a second and your boss is still there, one small line says **Pups dead · hit the boss** (`alert`, on).
Tier V has no pups. Other players' pups never count: the owner line decides, else the nearest Sven within
12 blocks at first sight.

Values `slayer.sven_pups` and `slayer.sven_resistance`, trigger `slayer.sven_pups_dead`.

**Not verified yet.** The pups' name tag since 0.28: we read Sven Pup, Alpha Chief Pup and Alpha Pup, and
show nothing for any other. Also open: whether they carry an owner line, and how far from the boss they appear.
#### Packmaster Soul (`combat.packmaster`)

Patch 0.28 gave the wolf line a tier V, the Packmaster Soul: 60M health and four Alpha Chiefs (Warrior, Ranger,
Howling and Explosive Wolf). It sits in one of them, without a body of its own. Killing that wolf leaves the boss open to
damage, killing another one hurts you and shields the boss. On your own quest the Slayer card says what to do now:

- **Kill** names the possessed wolf, which also gets a "Possessed" label (and an outline with `combat.boss_highlight.box` on). Never through walls, and no name
  until the mod is fairly sure. A wolf out of your sight is not named anywhere, also not on the card or as a value.
- **Hit the boss** counts the seconds in which it takes damage, with the protection it has left.
- **Phase** 1 to 3: it possesses wolves, turns invisible in between from 66%, attacks itself from 33%.
- **Bloodfrenzy** counts its stacks, also on tiers I to IV if the tag shows them. With an Edible Mace, Shaman Sword or Pooch
  Sword in hand the row adds "right-click", which takes half of them away.

**How it knows.** The boss's name tag floats on while its body is gone. The wolf closest under it (1.5 blocks sideways), soul
particles at a wolf and attacks only a possessed wolf makes (Evoker fangs, three quick spits, a teleport) add up. An
explosion at an Explosive Wolf that has not teleported rules that one out. Old evidence fades within a second, and a wolf that
the boss only passes does not take over the mark.

**Only what you could see or hear yourself** (2026-12-31, after a forum thread called such marks doubtful, [verdict](research/hypixel-rules.md#the-possessed-wolf-of-sven-tier-v)).
All of these clues are only taken from a wolf with a clear line from your eyes to its middle or head. What happens at a wolf behind a
wall counts for nothing, and never for another wolf. The mark lasts one second longer, for a tree in between.

**Settings** under `combat.packmaster`: `mark` on (`combat.boss_highlight.line` adds a line, off), `color` FF55FFFF. Both warnings start off: `vulnerable_alert` (title
and ping) and `frenzy_alert` (stacks from 1 to 20, one small line and a ping, 0 is off).
`mute_repellent` (off) silences the Wolf Repellent's two sounds while you have a wolf quest of any tier: a riptide whoosh
at pitch 113/63 and an extinguished fire at 100/63. The same sounds at another pitch stay.

**Everything else for slayers knows tier V too:** 1,500 Slayer XP, 100,000 coins, the fight record, minibosses Follower Soul
and Primal Soul, and the time left when the tag also carries the boss's state. The chiefs wear the boss's skull and your name;
they no longer count as your boss, so its health and outline stay right.

**Values and triggers** use `slayer.packmaster_`. See [customization](customization.md).

**Not verified yet.** Names, tag and sound ids come from SkyHanni (WolfSlayerFeatures.kt), the rest from the boss's own item
text in NotEnoughUpdates-REPO. Record one tier V fight: the whole state tag with its glyphs, whether the tag stays over the
wolf in phase 2 (without a visible tag the mod names no wolf there), and whether tiers I to IV show the stacks. Use a Wolf Repellent too: its sounds and pitches come from SkyHanni.

**Not done yet.** Telling a possessed Warrior Wolf by its speed.

#### Tarantula Broodfather (`combat.tarantula`)

In Spider’s Den or the Crimson Isle, the Slayer card adds rows only during your own
Spider fight. The first blocked hit gives a “Kill hatchlings” title, a yellow outline if `outline` is on,
and an Invulnerable row with elapsed seconds. Repeated messages keep the original start.
Horizontal movement over 0.75 blocks, health loss, death, Conjoined Brood or a 60-second
limit ends the warning. Tier V shows both phases in order. A missing boss gets three
seconds to return or change form. Hatchlings themselves have no known reference names
so we leave them unmarked.

Egg sacs shows the count and lowest visible seconds. A `SHOOT ME!` tag pairs with a
timer within two blocks. Their midpoint must be in horizontal range of your boss.
Nearby head stands get orange outlines, otherwise we estimate the position below the tag.
Both colours respect walls. Overlapping fights can share the same range. Sacs visible
on the first read stay quiet. Later arrivals give one small “Egg sac” line per read.

**Settings** under `combat.tarantula` default to on for `enabled`, `title`,
`egg_sacs` (sac outlines) and `sac_alert`. `outline` (the boss) is off. The `sound` ping defaults off.
`sac_range` defaults to 16 blocks (6–32).

**Values and triggers** are scoped to the fight. Read `slayer.tarantula_tier`,
`slayer.tarantula_phase` (tier V only, `broodfather` or `conjoined`),
`slayer.tarantula_invulnerable`, `slayer.tarantula_invulnerable_seconds`,
`slayer.tarantula_last_invulnerable` (seconds), `slayer.tarantula_egg_sacs` and
`slayer.tarantula_egg_sac_seconds`. Triggers are `slayer.tarantula_invulnerable` (`tier`),
`slayer.tarantula_vulnerable` (`lasted`, `reason`), `slayer.tarantula_egg_sac` (`count` new,
`total`, `seconds` lowest or -1) and `slayer.tarantula_conjoined` (`tier`).

**Not verified yet** — Record a tier V fight for the exact hatchlings message and how
often it repeats, whether the boss stays still, and the movement and timeout limits
(`MOVE`, `MAX_MS`). Check the sac tiers, range (`sac_range`), exact `SHOOT ME!` and timer
tags, what a/b means, heads versus plain stands and the estimated 1.4-block drop
(`SAC_DROP`). Capture hatchling names, the death-to-Conjoined gap (`GONE_MS`) and
whether the new boss carries `Spawned by:`.

#### Slayer level (#306)

**Slayer level** (`combat.slayer_level`) tracks Zombie, Spider, Wolf, Enderman, Blaze and
Vampire on every island, including the Rift. Open Maddox for an overview, then open a boss
to read its XP before your first kill. The boss panel shows exact XP remaining and compares
boss counts, total quest fees (Motes in the Rift) and estimated time at your current pace.
Green marks the lowest cost per XP. Tiers are assumed available until their lore shows
a lock. Hover a tier for its boss count. During a quest the Slayer card shows progress,
bosses remaining and an ETA from average quest time or bosses per hour.

After a kill, the remaining XP comes directly from chat. The last quest tier stays available
for 15 seconds after the sidebar clears. Cumulative XP and the meter disappear if the total
goes backwards or the menu goal matches neither the cumulative threshold nor the level gap.
Each tier learns from positive gains up to four times base XP, weighting each new sample at
30% after the first. Until then a changed menu reward takes precedence over base XP with
Aatrox, Aura and the extra `xp_bonus_percent` (0–200). SLASHED Pricing halves fees, and they are 4% lower
once Zombie, Spider and Wolf are all at level VII.
The `slayer_level` tracker saves levels and measured rewards per profile once its ID arrives.

The `hud`, `panel` and `tooltip` switches default on, `alert` off. Set `near_bosses` to 0–20
(default 1, zero disables the near warning). An alert is one small line. Turning it off keeps rule triggers
`slayer.level_up` (type, level reached) and `slayer.level_near` (type, current level, bosses,
tier). Both fire once per line and level during a session. Under `slayer.level.`, rules can
read `type`, `current`, `xp`, `xp_to_next`, `percent`, `xp_per_boss`, `bosses_to_next`,
`eta_seconds` and `maxed`, plus each known level by key (`zombie`, `spider`, `wolf`,
`enderman`, `blaze`, `vampire`). Combat XP for spawning and RNG storage remain separate.

#### Slayer profit (#338)

The slayer card shows session net and active coins/hour across all bosses and tiers. Hold the
details key for coins per boss, income by source, fees and the best tier by net per boss
(at least three kills). Pin **Slayer profit** in the HUD editor for up to five tiers by session
net, their kills and per-boss results, the total and fight rate. A `~` marks missing prices.
Reset the shared session with `/sbu tracker reset slayer`. Profile totals survive a reset.

- Rare drops count during a shown quest and for 15 seconds after a kill. `You dug out` and
  `You dropped` lines (Diana, Crop Fever) are left out. Positive sack hover
  rows count during a quest and briefly after a kill or failure, anywhere. No hover means no
  estimate. Both sources use the item's Bazaar sell price, lowest BIN or NPC fallback.
  Unpriced loot adds zero coins but still counts toward token quantities where applicable.
- Without a sack for them, the boss's own items land in the inventory with no message. Those count too, under drops.
  Chat, inventory and sack may all tell the same drop, in any order: it counts once. What a sack gave out by command
  (its `-` row) is taken off again, what you craft out of the sacks (Revenant Viscera from flesh and string) is no loot, and items you threw down and picked up within 15 seconds are no loot.
- Local pairs are Revenant Flesh and Foul Flesh, Tarantula Web and Toxic Arrow Poison,
  Wolf Tooth and Hamster Wheel, Null Sphere and Twilight Arrow Poison, Derelict Ashe and
  Enchanted Blaze Powder, Covenant Seal (also Coven Seal) and Bubba Blister. Names learned
  from this quest's drop lines also qualify. Matching chat and sack quantities cancel once
  within 60 seconds of each other in the same quest. A delayed stack can belong to an earlier
  tier. When both quests accept it, the first ambiguous batch goes to the previous kill.
  Aggregated stacks spanning kills cannot be split reliably.
- At kill or failure the tracker subtracts one fee. Within five seconds of the start, the
  first bank message or purse loss within 5% of the full or half fee supplies the amount.
  A matching half purse loss teaches the session discount until a full purse payment. Otherwise
  use the table, including for a quest joined midway. SLASHED Pricing or manual half price
  halves the estimate once. Riftstalker costs Motes and contributes zero coin fees.
- Mob coins are an estimate. Small purse gains during a shown quest can include unrelated
  income. Open menus, the three seconds after a menu closed and collected auctions, gains above the cap, the two seconds after a kill and the 1 or 5 coins a
  talisman pays each minute are excluded.

**Values** use the `slayer.` prefix.

- `profit_session`, `profit_total` (profile), `profit_drops`, `profit_sacks`,
  `profit_mob_coins`, `profit_fees` (negative), `profit_tokens`, `profit_unpriced`, `last_drop`.
- `profit_per_boss` divides session net by successful kills. `profit_per_hour` uses active
  tracker time. `profit_per_hour_fight` projects coins per boss over `slayer.average_seconds`
  from start to kill. Idle time and travel between quests can make these rates differ.
- `profit_tier` (e.g. `revenant_4`), `profit_tier_session`, `profit_by_tier` (all session
  rows), `profit_best_tier` and `profit_breakdown` (details enabled).

**Triggers**

- `slayer.drop` (`item`, `count`, `value`) and `slayer.sack_loot` (same plus `family`, `tier`)
  report counted quantities. Unknown prices give zero.
- `slayer.quest_profit` (`family`, `tier`, `profit`, `fee`, `seconds`) settles when the sack
  window closes or a sack batch credits the next quest. A shorter window can settle before
  the final chat drop. Later chat still updates the session.
- `slayer.profit_goal` (`profit`) fires once per session with a title and level-up sound.

**Settings** under `combat.slayer_profit`

- `alert_value` defaults to 1M for a small line about a priced drop. The banner for rare drops
  belongs to `everyday.chat_alerts`. `half_price` defaults off.
  `learn_fee` defaults on. It knows the 4% of three Slayers at level VII, the 5% of the Bartender's Brewery project and
  the half price, alone or together: 45,600 instead of 100,000 for a Tier V (live captures 2026-12-30 and 31). Turn it off to use only the table with manual or mayor discounts.
- `sack_items` defaults to `slayer`. Use `all` for every positive row, including unrelated
  loot. What a sack compacts counts once, as the raw item. `sack_window_seconds` defaults to 45 (10–120).
- `mob_coins` defaults on with `mob_coins_cap` at 5,000 (100–100,000). Turn it off to
  exclude estimated gains. `goal` accepts 0 (default, off) through 10 billion coins.
  `breakdown` defaults on for the extra details rows.

**Not verified yet**

- Record three Revenant or Voidgloom quests with a sack using `/sbu record`, one with
  auto-slayer enabled. Check item and sack names, delay, stacks split across summaries
  and which rare drops appear in both chat and sacks.
- Check exact auto-slayer bank wording, whether the purse loses one exact fee (half under
  Aatrox), typical Scavenger gains and whether Riftstalker's Covenant Seal enters a sack.
- Follow-ups outside #338 include Motes accounting, an item list with per-item drop rates and a reset button in a screen.

#### Fight timer and records (#416, `combat.slayer_best`)

**Fight** times your own boss from spawn to kill. The Slayer card still averages the whole
quest, including the time spent spawning the boss. Fight sits below Slayer, or below Nukekubi
heads when that card is installed on The End. Compare the clock with your best for this tier.
The meter turns to warning once you pass it. After a kill the card shows tenths and the gap or
a **New best** chip. Hold the details key for the average, fight count and this profile's
records, highest tier first within each line.

`/sbu bosses` prints all records of the profile, and `/sbu bosses forget revenant 5` forgets one of them with its
average, for example after a change of gear.

**After every kill** (Marc, 2026-12-30) a small card comes at the top right for five seconds: the whole quest, from its start line to
the kill, and the boss alone, from its spawn to its death, each with your best. A new best turns the card green, says the time before and
plays a sound. The quest has a best of its own, in whole seconds, because both ends are chat lines. A boss that dies before the sidebar
told of it has only the quest time. It uses `Alerts.toast(itemId, title, text, best, seconds)`, so it shows also while small notices are off.

**Kills per boss and tier** are always counted (`SlayerKills`, tracker `slayer_kills`): while any slayer feature is on, and also while
the trackers are paused. A slain boss and its later claim line are one kill, also with a warp or a restart between. The count begins with what
slayer profit and the fight records had seen before it. Hypixel shows no such number, so kills from before the mod are not in it.
Maddox's menu shows all bosses by tier, and a boss's own menu its tiers with the best boss and quest time.
**Profit** shows this profile's average net per tracked boss, including the fee actually paid. A loss is red.
We show **–** until ten tracked bosses so one lucky drop carries at most a tenth of its value into the average.
Luck still matters. Of this month and this mayor's term, we try the one that began later first, then the other,
then all time. Each tier uses the first period with ten bosses and divides its net by that period's tracked bosses.
Kills keep counting during a pause. Saved results remain visible with profit tracking off. **~** means some loot
in that period lacked a price, possibly on another tier. **NPC prices** indicates the current valuation setting.
Saved amounts keep their original prices. Bloodfiend costs Motes, so it has no Profit column.

**Estimate** (#1730, `SlayerTierEstimate`) fills that gap for Tiers III to V you have slain fewer than ten times: the average per boss from the
chances of all drops your slayer level opens, at your Magic Find plus what the level adds against its boss, sold after fees, less
the fee (Aatrox's half price and the 4% for three lines at level VII count). It says under it what it rests on: "At 100 Magic Find, rare drops
in, RNG meter not". At prices of 2026-12-31 a Revenant V brings −54k without Magic Find, −11k at 100 and breaks even near 125, which fits our
178 recorded ones. Those also show that Magic Find counts for tokens: 123 Revenant Flesh each instead of 48. Most of it is rare drops: a
short run usually ends below the average. Left out: dyes, the 5% of the Bartender's Brewery project, loot of the mobs before the boss.
Nothing is shown while the slayer level is unknown, on Ironman, in the Rift, or when fewer than 7 in 10 drops have a price.

Quest progress arms the clock. Timing starts when your own boss appears and ends when its name tag shows 0 health.
In Marc's recording of 2026-12-30 (178 Revenant Horror V) the sidebar's `Slay the boss!` came 0.9 s before the boss and the kill message
1.4 s after 0 health, so neither may be used while the boss is in sight. A boss not seen within two seconds of the sidebar line counts
from that line, and one whose death was not seen until the message. Joining an active fight gives an estimate marked
`Start of the fight not seen`. A body seen up to two seconds before that first active sidebar can improve
the estimate. The first countdown also disqualifies a fight if more than five seconds are
missing from the expected three minutes for Revenant or Tarantula, or four for Sven or
Voidgloom. The other two lines have no assumed countdown. Estimates never enter the records,
count or average.

Only `NICE! SLAYER BOSS SLAIN!` confirms a kill. A death of the latest body up to three
seconds before that message supplies the finish time. A replacement body keeps the original
start and discards the earlier death. Failure, a missing quest for over five seconds, a
different tier or boss, a server or profile change, or switching the feature off cancels timing.
Auto-Slayer can arm the next fight immediately. Times count in tenths, as they are shown. Boss times saved before 2026-12-30 were
about two seconds too long and are not compared: the first boss of a tier after that starts its record again.
The name tag can move to another mob id at 0 health; the first moment at 0 stays the end. After the kill message the
falling body and a sidebar that still says `Slay the boss!` start no new fight.

##### Settings

The feature is on by default across SkyBlock. All feedback stays on your client.
Under `combat.slayer_best`, `hud`, `pace`, `popup`, `menu` and `sound` default to on, the rest to off.

| Setting | Effect |
| --- | --- |
| `hud` | Show the Slayer fight time card. |
| `pace` | Change the clock and meter tone when slower than the best. |
| `popup` | A small card at the top right after every kill, see below. |
| `menu` | Kills and best times beside Maddox's menus. |
| `announce` | Off since 2026-12-30, as the pop-up says it. Also tell a record in local chat. Hover for the old time and date. |
| `sound` | A level-up sound with a new best, on by default. |
| `announce_first` | Print the first clean time for a tier in local chat. No title or sound. |

##### Values and triggers

- During a fight, `slayer.fight_seconds` updates every four ticks and `slayer.fight_clean`
  says whether the fight still qualifies. A late first countdown can change it to false.
- `slayer.fight_best_seconds` and `slayer.fight_average_seconds` follow the quest tier.
  `slayer.fight_records` lists the profile's bests.
- `slayer.fight_last_seconds` includes estimates. `slayer.fight_last_delta` is the signed
  difference from the previous best, absent for estimates and first times.
  `slayer.fight_record` is true only for an improvement.
- Each trigger carries `boss` (name) and `tier` (number). `slayer.fight_started` adds
  `clean`. `slayer.fight_ended` adds `seconds`, final `clean`, `best` (previous or zero)
  and `record`. `slayer.fight_record` adds `seconds` and `previous`. Times use tenths of a second.

##### Not verified yet

Use `/sbu record` through several quests on two lines. Compare the sidebar change with
the first body sighting, check the exact countdown text and starting value for each line
(including whether Inferno Demonlord and Riftstalker have one), and check whether
`MobDied` precedes kill chat. Capture Tarantula V's phases, an Auto-Slayer chain and a timeout.

**Not in this run** — resetting one record needs a feature menu or command API. Cocoon and
quest-complete endings need recorded wording. Slayer profit's **Fight/h** still uses the
quest average. Party or guild sharing, history graphs and timers for Arachne, area bosses,
dungeons and Kuudra are outside this feature.

#### Slayer rewards and Maddox (#430, `combat.slayer_rewards`)

When chat points you to Maddox, the **Maddox** card remembers the Slayer line on this
profile across sessions. Follow the green **!** in Slayer, then the highlighted **Boss
Leveling Rewards** icon, then each highlighted level. A hint means at least one reward.
Opening the populated level menu replaces the estimate with the number of claim prompts,
including zero. A level-up subtracts one if possible. An empty opening frame changes nothing.

Returning to the Hub gives one reminder per waiting line per session. Entering the Rift
also checks Vampire. After a kill, failure or cancellation the card counts seconds without
a quest. `Boss slain!` in the sidebar (SkyHanni SlayerApi.kt) is no quest, and claiming that boss does not
remind again. A new quest in chat or fresh sidebar progress cancels the reminder, giving
Auto-Slayer time to restart. Dungeons and Kuudra suppress the quest reminder.

With a Batphone or Abiphone in your inventory the hint suggests calling Maddox. A call
or unanswered attempt starts a 20-second estimate. The card shows the countdown, then
**Maddox can be called** while another row remains. With no phone or no reception, visit Maddox
in the Hub tavern basement. A dead zone lasts until the island changes. In the Rift look
for Maddox in Stillgore Château.

When you can call, the reminder is one chat line, `No slayer quest [Call Maddox]`, and nothing on the HUD; while the phone still
rings it waits for it. Without a phone it is a HUD line that sends you to Maddox. One click sends `/call slayer` (Skyblocker `CallMaddox.java`), and the
[Help key](everyday.md#help-key) does the same. It waits for the phone's cooldown, is not offered without a phone, in a dead zone
or in the Rift, and goes when a quest starts, on a warp or after two minutes. Nothing calls by itself. We see the
Abiphone item only, without checking contacts. Wrong-quest and grinding-without-a-quest
warnings belong to [`slayer-wrong`](#wrong-quest-warnings-570-combatslayer_wrong). Bestiary and other rewards, a waypoint to Maddox and
Slayer XP tracking (`combat.slayer_level`) are outside this feature.

##### Settings

Under `combat.slayer_rewards.`, the feature, `hud`, `menu_marks`, `claim_reminder` and
`quest_reminder` default on. `on_kill` and `on_fail` also default on, with cancellations
under `on_fail`. `delay_seconds` defaults to 4 (0–30). `sound` adds a ping to the quest
reminder and defaults off. `color` takes `RRGGBB` with default opacity or `AARRGGBB`.
Empty or invalid text uses `6060D394`.

##### Values and triggers

| Value | Meaning |
| --- | --- |
| `slayer.rewards_pending` | Number of lines with unclaimed rewards |
| `slayer.rewards_lines` | Lines in order, e.g. `zombie,wolf`. Absent when empty |
| `slayer.no_quest_seconds` | Seconds since an unanswered quest end. Absent before one or during a quest |
| `slayer.phone_seconds` | Seconds left, zero when ready. Absent before the first observed call |

`slayer.rewards_unclaimed` fires once when a line becomes pending (`type`, `source` and
`levels` for an exact menu count). `slayer.rewards_claimed` fires when it clears (`type`).
`slayer.no_quest` accompanies a reminder with `reason` (`slain`, `failed` or `cancelled`),
`boss`, `island` and `rewards` (whether that boss line has a reward).

##### Not verified yet

Record a threshold kill, another kill before claiming, and the claim itself. Check the
hint wording and frequency, whether level-up chat arrives at the kill or the claim,
the level menu title, the claim prompt and whether the boss icon also carries one.
Capture cancellation, answered and failed calls, reception errors and the actual phone
cooldown. Time an Auto-Slayer restart to tune `delay_seconds`.

#### Wrong quest warnings (#570, `combat.slayer_wrong`)

- **Gummy bear.** With Active effects enabled, open /effects to establish whether Smoldering
  Polarization is missing. Attack with a Slayer weapon in the quest area to get one chat
  reminder on a Blaze quest or while wearing Habanero Tactics on another non-Vampire quest.
  It mentions a bear in your bag. It comes once per Slayer until the effect
  ran again, not with every quest of a grind. Warps preserve that. Turn off Include Habanero Tactics for Blaze only.
- **Wrong area.** The Slayer card shows where to go. One local line appears per boss and
  island each session. The sidebar area takes priority over the tab area. An unknown area
  or a stale area from another island falls back to the island. In the Hub, for example,
  an unknown area rules out Tarantula but leaves Revenant and Sven undecided. A slain boss
  that waits to be claimed has no wrong area.
- **Wrong target.** Two kills in 30 seconds from another Slayer line with no progress
  prompt a warning. Mob names come from observed tags and the names `slayer_mobs` learned
  when your own quests advanced. A name shared with your current line is allowed.
- **Kills not counting.** Three consecutive kills within a minute without progress prompt
  a warning even for unknown mobs. It waits 6 seconds after the third: the sidebar counts in jumps, up to 4 s late. A
  new goal (6/51 to 6/26, it depends on the kind of mob) is progress too. Rounded current XP such as `4.2k` disables this check.
  A rounded goal alone is fine. Rift kill counts are exact.
- **No quest.** After a kill, failure, cancellation or the quest disappearing from the sidebar,
  Auto-Slayer gets five seconds to restart. Two more Slayer mob kills in 30 seconds warn
  once per gap. If the timed `combat.slayer_rewards` reminder fired within 20 seconds, the
  extra chat line is omitted.

Only your own kills qualify, also with a bow or an ability once Combat XP shows (#1360). Minibosses and skull tags are excluded.
A progress increase from 1.5 seconds before to two seconds after death counts the kill.
The feature stays quiet outside SkyBlock and in Dungeons, Kuudra and the Garden.
In Maddox's menus red means the boss cannot spawn here and grey means a locked tier.
These are display marks only. Clicks always pass through.

##### Settings

A warning is one local chat line. `title` and `sound` add a banner and a sound and default off.
Under `combat.slayer_wrong`, `enabled`, `chat`, `row`, `wrong_target`,
`uncounted`, `no_quest`, `menu_marks` and `learned` default on. `arrival` (a line when you land on an
island without your quest's mobs) is off. Set `kills` (2, range 1–10)
for wrong targets and gaps, `uncounted_kills` (3, 2–20), `grace_seconds` (5, 0–30) and the
shared active warning interval `cooldown_seconds` (60, 10–600).

##### Values and triggers

`slayer.wrong_state` shows `wrong_area` with `slayer.wrong_where`, or `wrong_target`,
`uncounted` or `no_quest` for up to 30 seconds. Progress or a new quest clears the active
warning. `slayer.area_line` lists local types separated by commas. `slayer.area_ok` indicates
whether a quest fits when known. `slayer.uncounted_streak` and `slayer.wrong_kills` (this quest)
are absent at zero. Triggers work with all alert outputs muted.

| Trigger | Fields |
| --- | --- |
| `slayer.wrong_area` | `quest`, `line`, `island`, `area` |
| `slayer.wrong_target` | `quest`, `mob`, `mob_line`, `kills` |
| `slayer.kills_not_counting` | `quest`, `kills`, `seconds` |
| `slayer.need_quest` | `line`, `mob`, `reason`, `seconds_since` |

##### Not verified yet

Use `/sbu record` through `slayer_wrong`. Check every reachable `sidebar.combat.slayer_area`
spelling, especially Graveyard, Crypts, Ruins, Spider Mound, Burning Desert, Stronghold and
Howling Cave. Confirm The Park is `foraging_1` and has Sven mobs. Check whether
`[Lv30]  Crypt Ghoul 2,000/2,000❤` yields `Crypt Ghoul` in `MobDied.name()`, including added
prefixes. Measure death to sidebar delay, capture the Vampire icon lore outside the Rift
and a locked tier, and check for server chat on a wrong kill.

**Not in this run.** Blocking clicks on unspawnable bosses or locked tiers needs a guarded
click API and a decision. Bestiary and mob-level requirements, per-tier lists, fight warnings,
party quests and hiding unrelated mobs are out of scope. Minibosses have their own feature.

#### Slayer fight cleanup (combat.slayer_cleanup)

Off by default. This only skips drawing and playback on this computer. It sends nothing
and adds no alerts or card. Bodies, your boss's labels, timers and hit counts stay visible.
Hiding a name wins over new text from another feature, such as `combat.mob_types`.

##### Settings

Under `combat.slayer_cleanup`, `when` defaults to `fight`. Your own boss must be seen on
a matching island. `linger_seconds` keeps the last sighting for 5 seconds (0–30) through
teleports and demon phases. `quest` also accepts a local quest, giving your fight priority.
`island` follows the quest line anywhere on its island. Unknown lines do nothing.

All sounds start on **keep**. Choose `mute` or `thin` for each line's positional sounds.
Thin allows one play per exact id every `thin_seconds` (2 by default, 1–30). Relative
alerts, XP pickups, notes, level-ups, explosions and dragon growls are spared.

| Setting | Sounds affected when selected |
| --- | --- |
| `zombie_sounds` | Zombie calls, hurt, death and steps, plus zombie villager calls |
| `spider_sounds` | Spider and skeleton calls, hurt, death and steps, silverfish calls, hurt and death, bat hurt |
| `wolf_sounds` | Classic wolf calls, death, growl, hurt, pant, shake, whine and step |
| `enderman_sounds` | Calls, hurt, scream and stare. Teleports stay audible. |
| `blaze_sounds` | Blaze burn, calls and hurt, ghast shots, fire, lava pops, thunder and lightning impacts |
| `wither_dedupe` | Optional 50 ms gap for wither spawn during Vampire cleanup in the Rift only. Vanquisher cues elsewhere stay audible. |

`other_bosses` hides other players' slayer labels. List owners to spare in `keep_names`
(comma-separated, case ignored). `sven_pups` hides pup labels on the wolf line in the
Hub and Park. Both switches start on. `full_names` (off) hides the names of ordinary mobs nobody has hit.
Rare mobs, bosses, minibosses, corrupted mobs and `keep_names` keep theirs. Mob type names give way to it.

`enderman_particles` and `blaze_particles` start on. In every mode they require your own
fight within `radius` of its last position (16 blocks, adjustable from 4 to 48).
The filter then skips matching ids around your own boss, up to 32 blocks, so what burns at another player's boss stays.

##### Not verified yet

Record the actual Hypixel sound ids for all lines, especially wolf variants, blaze and
spider sounds. Minecraft 26.4 has no separate classic wolf bark event. Check the
particle ids below, whether mob lines equal stand text, and the live Sven Pup name.
Ids use the `minecraft:` namespace.

- Spider (Skyblocker MuteSpiderSounds) uses `entity.spider.{ambient,death,hurt,step}`,
  `entity.skeleton.{ambient,death,hurt,step}`, `entity.silverfish.{ambient,death,hurt}`
  and `entity.bat.hurt`.
- Wolf (Skyblocker MuteWolfSounds, narrowed to exact classic ids) uses
  `entity.wolf.{ambient,death,growl,hurt,pant,shake,whine,step}`.
- Blaze (Skyblocker MuteBlazeSounds) uses `entity.blaze.{burn,ambient,hurt}`,
  `entity.ghast.shoot`, `entity.lightning_bolt.{thunder,impact}`, `block.fire.ambient`
  and `block.lava.pop`.
- Our optional groups use `entity.zombie.{ambient,hurt,death,step}`,
  `entity.zombie_villager.ambient` and `entity.enderman.{ambient,hurt,scream,stare}`.
  Vampire uses `entity.wither.spawn` (SkyHanni VampireSlayerFeatures).
- Voidgloom (SkyHanni EndermanSlayerHideParticles) uses `large_smoke`, `flame`, `witch`.
- Demonlord uses `flame`, `small_flame`, `smoke`, `large_smoke`, `lava`, `soul_fire_flame`.
  Dust and explosion warnings stay.

##### Values and triggers

While active, `slayer.cleanup_active`, `slayer.cleanup_line`, `slayer.cleanup_available`
(sound hook), `slayer.cleanup_sounds` (plays stopped this activation across fights),
`slayer.cleanup_tags` (selected stands) and `slayer.cleanup_particles` (filtered ids)
feed widgets and rules. They clear when idle. `slayer.cleanup_on` carries line and when.
`slayer.cleanup_off` carries line and reason (`fight_end`, `island`, `quest` or `off`).

##### Not done yet

Chat and damage numbers are outside this feature. See `combat.damage` for damage limits.
Names of unhurt mobs are in [Less slayer quest clutter](#less-slayer-quest-clutter-combatquest_cleanup),
spawn particles in [Calm boss spawns](#calm-boss-spawns-combatspawn_effects),
bodies and fireballs in [Clear view of your boss](#clear-view-of-your-boss-combatslayer_focus).

#### Clear view of your boss (combat.slayer_focus)

Off by default. While your own slayer boss lives, what stands near the line between you and it is drawn
see-through. All is solid again with the first read without your boss (every 4 ticks), after a warp and when
switched off. Drawing only: hits, positions and what other features read stay the same.

| Under `combat.slayer_focus.` | Default | Effect |
| --- | --- | --- |
| `look` | `fade` | `hide` leaves the bodies and their names out |
| `opacity` | 30 | Percent that stays, 15 to 70. Below 15 the game drops most pixels. |
| `distance` | 6 | Blocks around the line to your boss, 2 to 16 |
| `mobs` | on | Mobs with a level and other players' slayer bosses |
| `players` | on | Real players, never your party |
| `fireballs` | on | No fireballs within 10 blocks of your Demonlord |

These always stay: your boss, your party and its bosses, the mob you aim at or hit in the last 5 seconds, minibosses,
Sven Pups, your summons, NPCs, armor stands (Voidgloom heads, beacons, egg sacs) and every mob without a level.
In a Broodfather fight only known slayer mobs and mobs that were there before the boss fade, since its hatchlings
have to be killed and no reference names them. With a party request on its way players wait up to 2 seconds.

A faded body fades with its armor and held items. An invisible body stays invisible.
The rule is `RenderLimits.veil()`. Its see-through bodies are drawn by the same optional hooks as `BodyFades`
(`BodyFadeHook`), so a body two features name is faded once, to the fainter of the two. Without the hooks nothing fades.
`/sbu diagnostics` shows **See-through bodies**.

**Not verified yet.** Live look with Sodium, Iris and a shader pack, FPS in a crowd, the name of the hatchlings
and whether the two demons of a Demonlord carry your `Spawned by:` line. Playtest step `slayer_view`.

#### Calm boss spawns (combat.spawn_effects)

**On by default** (Marc, 2026-12-30). For 3 seconds these places draw next to no particles:

- within 2.5 blocks of quest mobs you hit or killed, 8 places at most, since your slayer boss and its minibosses come up
  where a mob died. While your boss is up these places are not touched.
- within 5 blocks of a boss or miniboss that just came into sight: slayer bosses (anybody's) and minibosses, the ones that keep coming
  back in slayer areas, Arachne and the Crimson Isle's. Whoever stood there with the first read is not spawning.

Smoke, fire, blast, portal and spell kinds go. Dust, crits and hearts stay, because they are warnings and hits. After the
3 seconds a boss keeps all its cues ([Quiet Slayer fights](#slayer-fight-cleanup-combatslayer_cleanup) thins those).
Dungeons and Kuudra are left alone. SkyHanni hides three kinds, only near dead mobs, and only when asked to.

**Seen live** (captures of 2026-12-31, 163 Revenant V spawns): `witch`, `enchant` and `entity_effect` from about 1.5 s before the boss,
one `explosion_emitter` as it appears; a miniboss comes with `explosion`. All are hidden. `angry_villager`, `mycelium`,
`happy_villager` and black dust belong to the living boss or miniboss and stay. **Not verified yet:** the other bosses.

#### Calm Crimson armor (combat.armor_effects)

**On by default** (Marc, 2026-12-30). With two or more Crimson pieces of any tier, the flames within 4.5 blocks of your
head are not drawn, in first and third person. The Dominus swipes hit as before. A kind that another feature reads to
help you stays.

A swipe is drawn with `minecraft:flame`: in the live captures of 2026-12-31 (four Burning pieces) 97% of 2,343 hit readings at ten
stacks came with 5 or more flames, and none of 21 below ten. Dust, crits, sweeps and lava never came with a swipe, so they
stay in sight. Not seen yet: the other tiers.

#### Less slayer quest clutter (combat.quest_cleanup)

Off by default. It works while the sidebar shows a quest that belongs to this island.

- `full_names` hides the name of a mob of your quest at full health. It returns when the mob is hurt or you aim at
  it. Quest mobs come from our slayer mob list and from those learned from your own kills, not from a fixed list of tags.

Playtest step `slayer_view`.

**Left out: the Enderman teleport.** SkyHanni cancels `Enderman.teleport`, which on 26.4 only the server calls, so
nothing changes on a client. The glide itself is the position the server sent, and hiding it would move the hitbox.
Portal particles can be reduced with [the particle filter](performance.md#particle-filter-457-performanceparticles).

#### Boss spawn warning (#219)

Everything here is off until the player turns it on (Marc, 2026-12-30: the scoreboard counts the quest already).
`show_kills_left` puts **Boss in** with the estimated kills and time on the card for the last five kills, with the details
key always. With `spawn_soon` the first threshold reached gives one small line per quest. Under `combat.slayer`,
`spawn_soon` defaults to off, `spawn_soon_percent` to 85 (50–99), `spawn_soon_seconds` to 10
and `spawn_soon_kills` to 2. Set seconds or kills to 0 to disable that threshold. A full bar or
a jump straight to “Slay the boss!” leaves the alert to `spawn_alert`.

- `slayer.progress` keeps the sidebar wording without parentheses. `slayer.xp_current`,
  `slayer.xp_needed` (total), `slayer.xp_left` and `slayer.spawn_percent` use the displayed
  amounts. In the Rift the units are kills.
- Without a learned target, `slayer.xp_per_kill` averages positive sidebar steps for the same boss and tier across
  quests while the tracker is active. `slayer.kills_left` rounds up. Rounded sidebar numbers
  and multiple kills in one update can skew this estimate. Rift kills count directly.
  `slayer.spawn_eta_seconds` uses the last minute of this quest, including idle time.
- `slayer.spawn_soon` sends `boss`, `percent`, `xp_left`, `kills_left` and `eta_seconds`
  (−1 for unavailable estimates). The warning resets on quest start, failure, kill, a change
  of boss or tier, or falling progress. Losing the sidebar hides the values without resetting
  the warning. The values also clear when the boss spawns.

##### Kills left by mob (#248)

With `combat.slayer.kills_by_mob` on (default), that row can show **Boss in ~6 Revenant · ~24s**.
It turns warning-coloured at the kill threshold. One hint lists up to `kills_by_mob_rows` other
mobs (default 1, range 0–3). Turning per-mob estimates off restores the sidebar mean and XP pace.

- The tracker pairs a positive Combat XP step with deaths up to 1,500 ms apart in either order.
  It prefers your own kills and accepts an unattributed death only when alone. When several mobs died
  and none is known to be yours, it waits for the Combat XP that proves a bow or ability kill (#1360). It splits a
  gain evenly across matching kills. Mixed attributed names, mixed boss or miniboss groups,
  missing deaths, resets and Rift kill bars never train a mob estimate.
- Each profile keeps the 24 most recently sampled mobs per boss type across tiers and restarts.
  The `slayer_mobs` tracker stores `boss type|mob name` as `average;samples`. Each new sample
  contributes 30% after the first. Once there are three prior samples, a change over 30% fires
  `slayer.mob_xp_changed` once per mob per quest with `boss` (including tier), `mob`, `old`
  (previous average) and `new` (measured XP).
- `slayer.kill_target` uses the latest paired mob this quest, falling back to the most frequent
  recent own kill. With history, `slayer.kill_target_xp` and `slayer.xp_per_kill` give its
  learned XP. `slayer.kill_target_left` and `slayer.kills_left` round up after capping each kill
  at 75% of the quest total. The ETA uses that count and the last minute's kill pace, counting
  one kill per step unless a paired group supplies a count. Both estimates feed the warning.
- `slayer.kills_left_by_mob` lists up to three learned mobs killed this quest or seen dying in
  the last five minutes, fewest kills first, e.g. **Revenant 6 · Crypt Ghoul 9**.

**Unverified in game.** Record the delay and order of sidebar changes and death packets to check
the 1,500 ms window, the names and tags reported by `MobDied`, and whether area attacks combine
several kills into one sidebar step. A step is consumed as soon as both sides arrive, so additional
deaths arriving after that match can skew a sample.

### Cocoons (`combat.cocoon`)

A cocooned Slayer boss gets a small line, since it is about to come back. The sidebar drops the quest meanwhile: for ten
seconds the returning boss is the same one, with no second "Boss spawned!" and no new fight time. Titles and bells for it
and for your own catches are switches. Nothing goes to party chat.
Outside the Rift, labels above nearby stands show the mob and remaining time, then **hatching**
if the stand stays longer. Walls hide labels. The card counts up to eight within 32 blocks,
shows the nearest four and keeps your last catch for 20 seconds even without a stand read.

For four seconds after either alert line, one new unknown head aged at most 20 ticks within
two blocks of a mob can identify a cocoon. Two separate matches confirm its texture for other
players. Learning stays in memory and resets on context changes. Your chat name takes priority
over the nearest named mob seen in the past two seconds. Unknown contents display as **Mob**.

After three samples the timer uses the median of the last 20 stand lifetimes in this context,
limited to 2–15 seconds. Lifetimes outside 1–30 seconds are discarded, and so is a cocoon first
read more than 20 ticks after it appeared: its timer starts from its real age. A disappearance counts
as a hatch only when a same-name mob appears within three blocks within one second.

While a rare mob of yours (rare sea creatures, Diana's rare mobs) or your slayer boss is in a cocoon, our own
command keys, the wheel, quick navigation and the warp screen ask before a warp: press the same one again within five
seconds. Commands you type always go, and so do buttons that already asked. The hold ends when the mob hatches, a second after it
should have, or when you leave. A warp behind your own `/sbu alias` word is not recognized.

#### Settings

`hud`, `labels`, `others`, `guess` and `warp_guard` (the question before a warp) default on, `own_title`, `own_sound`, `slayer_title` and
`slayer_sound` off. `warn_names` filters own warnings by comma-separated, case-insensitive parts of
names. Empty allows all. `slayer_only` (off) keeps to your quest's boss and minibosses. Paste confirmed textures into `cocoon_textures` separated by commas.
`default_hatch` sets the initial estimate in tenths of a second (64 by default, 20–150).

#### Values and triggers

Read `cocoon.count`, `cocoon.last_name`, `cocoon.session` (own catches), `cocoon.hatch_seconds`,
`cocoon.texture` (first learned candidate), `cocoon.slayer` (true for six seconds) and `cocoon.rare` (the mob that
holds your warp keys).
Rules receive `cocoon.caught` (`name`), `cocoon.slayer` and `cocoon.hatched` (`name`, `seconds`).

#### Not verified yet

Record the texture, worn versus held skull, tag visibility, real burst timing, slayer chat
order and other players' stand ages. A nearby unrelated skull or mob can mislead detection.

#### Not done yet

Belt and reforge checks and a per-species editor remain open. Diana hatch links belong to
`diana-share`.

### Low air

`fishing.air` samples local vitals every client tick on every SkyBlock island. After half a
second of samples it estimates time from air lost over up to six seconds, including ticks
when Respiration saved a breath. The estimate rounds up to whole seconds. A title and
a short bell warn at four seconds by default. A card in the fishing tracker’s place is off by default (`/sbu hud`). The title is there because
drowning starts within seconds. `fishing.air.sound` (on) rings the bell. This is the only warning for air:
the one of Extra Stats is gone and its saved settings move here. The line clears on
surfacing, recovery or loss of the reading. A refill restarts measurement and reaching 80%
rearms the bell. Water Breathing, Conduit Power, creative and spectator silence the warning.

Joining, warping or respawning low gives a fresh baseline without a bell. The dive latch
survives warps. Extra Stats can show the measured time. No game text, equipment guesses or server requests are involved.

### Rare sea creatures (`features/fishing`, feature `fishing.sea_creatures`)

- A title and a bell for each rare catch line, including Double Hook. The 23 rare rows in
  [the catalogue](../features/fishing/src/main/resources/data/fishing/sea_creatures.csv) share the settings
  `fishing.sea_creatures.title` and `fishing.sea_creatures.sound`. A Double Hook says `2× Lord Jawbus!`.
- `fishing.sea_creatures.creatures` picks which ones: `thunder, squid` alerts for just those, common ones included,
  `-yeti` leaves one out of the rare ones. Counts, values and triggers do not change with it.
- Value `fishing.rare_catches` (per profile) and trigger `fishing.rare_catch` (field `creature`), so
  a rule can do more, for example post a party message.

### Rare sea creature highlight (#294, `fishing.rare_highlight`)

- On by default while fishing, and stays active while creatures are tracked. Skips Dungeons
  and Kuudra. Every species marked rare in the catch catalog qualifies. Lower `min_rarity`
  from `legendary` to include more species. Raising it never excludes a marked rare.
- Each visible body gets an outline; its own name tag says name and health. Immune, shield and the last minute are written over it
  with every mark style, the name only with "Outline and name". Yours stand
  out at full brightness. Others have half opacity. Neither boxes nor
  labels show through walls. The **Rare** card lists up to four, yours first, then nearest. It, the Golden Fish, the
  Slugfish and the Totem cards take turns in the fishing tracker’s place, in that order.
- Ownership is an estimate. After your catch line, the nearest new matching creature within
  12 blocks and 1.5 seconds counts as yours (two for Double Hook). A crowded spot can fool
  this check. Other catches get one nearby title and bell after 1.5 seconds. Your catch
  alerts still come from `fishing.sea_creatures`.
- `Immune 4s` over the creature and on the card: this boss takes no damage yet, so save the big hit. Fourteen species
  have it for five seconds after they appear: Blue Ringed Octopus, Wiki Tiki, Great White Shark, Yeti, Phantom Fisher,
  Grim Reaper, Fiery Scuttler, Thunder, Abyssal Miner, Nessie, Loch Emperor, Frog Prince, Silkbreeze and Giant Isopod
  (Feesh `SeaCreatures.kt`, which calls it not fully exact). It shows only when the spawn was seen: your own catch, or
  someone else's that turns up at full health within 20 blocks once you have been here two seconds. A hit that takes health
  ends it early. The Fights card says the same. Nessie's second immunity at half health is left out: nothing readable says
  when it ends.
- **Lord Jawbus's shield.** While his followers live he takes no damage: the name above him and the card say
  `shielded · 2 followers`, then `shield ends ~2s` once the last one is dead. A follower counts when first seen within
  8 blocks of him, and goes to the nearest Jawbus. One that leaves your sight more than 30 blocks away promises nothing.
  The Fights card also names the next shield five percent of health ahead (`shield near 40M`). The three shields at
  60, 40 and 20 percent are the Minecraft Wiki's; the Fandom wiki speaks of every fifth, so 80 percent is not named.
  The follower's name is from Feesh. Marks and the two seconds are not checked live.
- The clock starts when first seen. The six-minute estimate is unverified, especially for
  creatures already nearby. Set `despawn_minutes` from 1 to 15. Your creatures get one
  warning with a minute left. Timers can continue out of sight, but boxes disappear immediately.
- Under `fishing.rare_highlight`, toggle `box`, `others` (drawing only), `others_title`,
  `others_sound` (off) and `despawn_alert` separately. A creature a party line told of a moment ago gets
  neither a second title nor a sound. `max` limits boxes to 10 by default (1–30).
  Set `color_mythic` (pink), `color_legendary` (gold) and `color_epic` (purple, also used for
  lower tiers) in RRGGBB or AARRGGBB hex.
- `creatures` takes names with a comma between them, such as `jawbus, thunder`, and then only those
  count. `-Name` leaves one out of the rarity rule instead. Lootshare range and Fights have the same box.
- `CAUGHT! You cocooned a Lord Jawbus!` keeps ownership: what hatches within five blocks of where yours
  stood is yours again. After a Double Hook the twin that still stands is never taken for the one in the cocoon. The Species card counts cocoons.
- `fishing.creature_cocooned` fires with `species`, `name` and `rarity`.
- Rules can read `fishing.rare_nearby`, `fishing.rare_own`, `fishing.rare_nearest` and
  `fishing.rare_despawn_seconds` (earliest of yours). All three triggers carry `species` and
  `name`. `fishing.rare_seen` adds `rarity` and `own`, `fishing.rare_despawn_soon` adds `seconds`,
  and `fishing.rare_gone` adds `own`, `seconds_alive` and `reason` (`killed`, `gone` or `despawned`).

### Sea creature fights (#449, `fishing.fights`)

**Fights** starts hidden: add it in the HUD editor, below Rare. It covers every rarity across SkyBlock except
Dungeons and Kuudra. It shows health, percent when the maximum is known, and seconds since first damage.
Your most recently damaged creature gets the meter. Before any hit, the nearest of yours gets
it. Other players' creatures appear last with an “other player” label if enabled. The card hides when
there are no rows and no kills this session. All feedback is local. Nothing is sent or clicked.

Your catch line claims the nearest new matching body within 12 blocks of you and 1.5 seconds,
or two for Double Hook. Water Hydra body changes can stay in one fight. While fishing is active
or a track remains, the feature reads the existing mob snapshots. The card can retain the last
known health while a creature is out of sight. Island, profile and server changes clear tracks.

Time alive starts at first sight. Fight time starts at the first damaged reading. A death ends
the fight at zero health, below 2% of maximum or on a matching `MobDied` event. A direct kill
between reads shows “one hit” and uses the interval since the last full reading as an upper
bound. Only kills first seen at full health enter profile averages and bests. Other confirmed
kills still count. A creature missing nearby for five seconds counts as unsure. Neither a
disappearance nor an estimated despawn gets a kill time.

Below the live rows, species with clean kills this session are ranked by session kills, with
profile average and best. The last line marks a record. `/sbu tracker reset sea_creature_fights`
clears the session only, keeping profile totals, averages and records.

#### Settings

Under `fishing.fights.`, `rows` limits each list separately (4, range 1–8). `others` starts off
and affects only the card. `min_rarity` starts at `common` and uses Rare's rarity filter,
including its always-rare entries. `forget_minutes` sets the estimated lifetime (6, range 1–15).
`line` shows your result for two seconds. `record_alert` shows a title and plays a level-up
sound for a faster time after at least three earlier clean kills of that species. Both start off.

#### Values and triggers

All names below use the `fishing.` prefix.

- `fights_own` and `fights_nearby` count your creatures and all tracked creatures respectively.
  `fights_pool_health` sums known health across yours for area weapons.
- `fight_target`, `fight_health`, `fight_max_health`, `fight_percent` (0–100) and `fight_seconds`
  describe your target and clear when none remains. Unknown health fields stay unset.
- `kill_last` names your last species. `kill_last_tenths`, `kill_avg_tenths` and `kill_best_tenths`
  give the last fight and that species' profile average and best in tenths of a second (−1 if
  unavailable). `kills_session`, `kills_per_hour` and `fights_unsure` report session progress.
- `creature_killed` supplies `species` (key), `name`, `rarity`, `own`, `tenths` (−1 unless clean),
  `alive_tenths`, `one_hit`, `clean`, `record`, `avg_tenths`, `best_tenths` and `count` (profile
  kills for this species). Others' kills never update your history or give alerts.
- `creature_lost` supplies `species`, `name`, `reason` (`gone` or `despawned`) and `alive_tenths`
  for your creatures only.

#### Not verified yet

Record common and rare fights to check each common health tag and whether the maximum always
appears, the sampling interval for one-hit area kills and whether area weapons produce
`MobDied`. Check crowded catches, Double Hook ownership, ordinary mobs with matching names,
Hydra phase swaps, cocoons and card placement beside Rare and Species.

This version has no cocoon detection or timer pause, per-species switches, party messages,
tracking of Magma Slug babies or other split or summoned children, learned despawn times, or
kill-history command or menu. It adds no common-creature labels or boxes. Existing Target
labels and Rare boxes remain separate.

### Lootshare range (#465, `fishing.lootshare`)

On by default (SAFE) with its ring and leaving line. The Lootshare card starts hidden. Added in the HUD editor it shows the nearest damaged creature
someone else caught, then the nearest other catch, then yours. Read the distance in blocks
beside its name, the margin, health percent when known and the distance meter. Your own
catch says “yours” because its loot does not depend on assisting. With several bodies the
card counts how many are in range. A flat ring marks the estimated boundary at the creature’s
feet. Only visible bodies get rings, never through walls or farther than 16 blocks outside
the radius. The first draw deep inside can wait one tick. The edge label rounds down.

Lootshare, Barn, Fights and rare highlights reuse species lookups for repeated mob names.
Each update still checks rarity, position and health. Existing IDs get first claim on their
bodies before missing creatures can link to replacements.

The estimate uses 3D distance and a one-block buffer against repeated warnings. After an exit
you must move more than one block back inside to re-enter. A damaged creature can trigger a
leaving warning. Each tracked kill uses the last visible sample, even for a one-hit kill.
The next LOOT SHARE line confirms the oldest waiting kill. With several simultaneous kills
this is an estimate. Only an unconfirmed outside kill of someone else's creature counts as
missed. A confirmed share beyond the estimate adds a **Farthest share** row. Adjust the radius
yourself after checking repeated results. A party call shows your local range or “no creature
seen” at most every five seconds. Your own call can also alert. No chat or commands are sent.
Dungeon, Kuudra and Kuudra's Hollow are excluded.

#### Settings

Under `fishing.lootshare.` the `radius` starts at 30 blocks (5–64). `min_rarity` starts at
`legendary` and catalogue rares always qualify. Lower it to try other species. `helper` (off)
keeps reading without a rod. `forget_minutes` sets the detector lifetime (6, 1–15), while
distance samples expire after ten seconds unseen. `confirm_seconds` allows 5 seconds (1–15).

`ring`, `edge_label`, `hud`, `left_alert` and `call_alert` start on.
`missed_alert` and `sound` start off. `rings` selects 1–3 circles of 48 lines each (default 1).
`color_inside`, `color_edge` and `color_outside` accept RRGGBB or AARRGGBB. Empty uses green,
amber within three blocks of the edge and translucent pale blue. Own catches use half-alpha green.

#### Values and triggers

The `fishing.` values are `lootshare_target`, `lootshare_distance` (tenths of a block),
`lootshare_margin` (negative outside), `lootshare_in` (also true for yours), `lootshare_visible`,
`lootshare_inside`, `lootshares_session`, `lootshare_missed_session` and `lootshare_farthest`.
The tracker counts `shared` including `unmatched` lines, `missed` and `in_range_kills`.
`/sbu tracker reset fishing_lootshare` clears the session and keeps the profile best `farthest`.

`fishing.lootshare_left` carries species key, name and distance. `fishing.lootshare_result`
adds `own`, `in_range` and `received`. `fishing.lootshare_received` gives `matched` and
distance. `fishing.lootshare_called` gives `in_range`, distance and creature name. Unknown
distances use -1 and missing names are empty. No player names are published.
With the feature off, `fishing.lootshare_received` still fires (`matched` false): Diana profit and the drop alerts need it.

#### Not verified yet

Use `/sbu record` with a party killing Thunder or Lord Jawbus once inside and once just
outside 30 blocks. Check the exact LOOT SHARE punctuation, wording and possible item name,
party call wording, whether `MobDied` fires, the actual radius, flat versus 3D measurement,
feet versus centre, which rare species share and which lower rarities qualify.

Separate work covers a deliberate key to post a call (`fish-share-key` / `nav-share`),
roster marks (`hud-party`)
and hiding share lines (`chat-hide`). There is no per-species picker. RareHighlight,
SeaCreatureFights and RareCreatures remain unchanged.

### Party catches (`fishing.party_catches`)

On by default, without a sound. When a party member's mod writes a rare catch to the party, a notice says who, what and
how far: `Finch caught Thunder · 24 m`, `River caught 2x Yeti`, `Finch cocooned Water Hydra`. It reads the lines of Feesh,
SkyHanni, RFU and our own share key. Only species marked rare in the catch catalog count, and the Vanquisher, which Feesh
shares in the same words, so a joke like "I caught a cold!" stays chat. Nothing is ever sent.

- The distance is to your friend, when they are drawn in your lobby, or to the place in our own share line.
- A friend in another lobby gets a small line instead of a notice: there is nothing to run to yet.
- Your own lines are left alone, and two mods writing about one catch count once (five seconds).
- The rare creature highlight and this feature tell about one creature once: after the party line there is no second
  `Thunder nearby`, and after that notice the party line only adds a small line with the name.
- Silent in Dungeons and Kuudra.

Under `fishing.party_catches.`: `cocoons` (on) and `sound` (off, the "something rare is near" sound). The trigger
`fishing.party_catch` has `species`, `name`, `rarity`, `count`, `cocooned` and `distance` (-1 when not known). Player names
are not published.

**Not verified yet.** Record one party line of each mod, with a rank and without, and one with an icon behind the name.

### Slugfish timer (`fishing.slugfish`)

A Slugfish bites only when the bobber was in the lava for 20 seconds, down to 10 with a level 100 Slug (each level takes off
a tenth of a second). The card counts down to the first bite that can be one: `in 8s`, `in 8s · skip this bite` when the
game's own bite countdown ends too soon, `Next bite counts`, `Reel in`. A bite that comes too early also gets a small line.

It is there only on the Crimson Isle, with the bobber in lava, while you want a Slugfish:

- a faction quest in the tab list asks for one that you have not caught yet,
- your Slug is out, or
- it is one of the last three kinds that your next trophy rank needs.

Under `fishing.slugfish.`: `when` (`wanted`, or `always` for any lava on the isle), `early` (on) and `sound` (off, two soft
notes when the time is reached). The value is `fishing.slugfish_seconds`, the trigger `fishing.slugfish_ready` with `seconds`.

**Not verified yet.** Whether the 20 seconds start at the cast or in the lava: the timer takes the later one, so it can be a
little late and never too early. Whether a bite you let go keeps the time running. Whether other pets or gear change it.
The Slug's effect is Skyblocker's (`FishingHudWidget.java`).

### Fishing areas (#475, `fishing.areas`)

One SAFE card follows your fishing spot. It starts enabled below Lootshare range. The header
shows catches/h. The first two rows show catches since each tracked creature and session coins
with coins/h. Hold the details key for the leading drop and the last rare's profile count and
average catches per encounter. The editor previews Crimson Isle.

Each profile has a tracker per area. A Hub catch leaves the Jawbus count alone. Double Hook
uses the species setting and counts both before clearing the caught creature's drought.
Seasonal Hub rares appear after the first local catch. An average divides all area catches
by the number of that creature caught there. Catches/h and coins/h use each tracker's own
active time. Only positive changes in `fishing.profit` count, less all costs. A decrease sets a
fresh baseline, and the coins row hides when the profit value is unavailable.

`fishing_areas.csv` lists island ids, modes and liquids. Water in the Hub uses `hub`, with its own
rares Water Hydra and Hub Guardian. The Park, the Garden, a private island, the Farming Islands, the Dwarven Mines and
Spider's Den use `water`: the Hub's creatures do not live there, so its card shows the catches and, in season, the festival's rares.
(Before #1490 they counted toward the Hub; those old counts cannot be told apart and stay in `hub`.)
A hotspot catch in Hub, Spider's Den, The Park, `bayou` or `jerry` starts or extends `hotspot`
for water or unknown liquid. Lava hotspots stay in `crimson`. The last bobber liquid
selects `hollows_lava` or `hollows_water` (default). Changing island or profile clears both
memories. Galatea uses `moonglade`. `torrhus` tracks Silkbreeze and Giant Isopod, `lotus` tracks
Puddle Jumper and Frog Prince, the creatures Feesh tracks there (TorrhusCanyonTracker.kt,
LotusAtollTracker.kt). Catch lines come from Skyblocker SeaCreature.java. Chances are those of
patch 0.27.3 (2026-11-17, Minecraft Wiki). Shards are no drops any more, so none is listed.

The keyed drop pattern reads raw chat before display compaction. Only names in the current
area's `fishing_drops.csv` count, ignoring case. Each drop tracks eligible catches since the
last announcement. The row with most eligible catches wins, with table order breaking ties.
It shows the dry count before the first drop, then observed items per eligible catch as
one in N, alongside the known percent when available. Bobbin' Scriptures come
from Lord Jawbus on the Crimson Isle. Carmine Dye has no single known chance.

#### Settings

Under `fishing.areas.`, `hud`, `coins` and `drops` default on and control display only.
`show` defaults to `auto`. Choosing any area key pins that view even while idle. Rules
and credit still follow your location. `hotspot_minutes` defaults to 2 (1–10).
`warn_factor` defaults to 200% (100–1000%). After three catches of a species, its drought
at or above that fraction of its average highlights Since. `dry_alert` defaults off and
adds one silent local line per species and area on the first crossing in a session.
`/sbu tracker reset fishing_area_<key>` resets session counts and rates, keeping profile
totals, dry counts and last rare. TODO for platform: add `hud.fishing.areas` (Fishing areas).

#### Values and triggers

Rules can read `fishing.area` (key), `fishing.area_name`, session `fishing.area_catches`
and `fishing.area_coins`, `fishing.area_catches_per_hour`, `fishing.area_coins_per_hour`,
`fishing.area_since` (row text), `fishing.area_since_top` (first listed rare, absent
without rares) and `fishing.area_last_rare` (name). They clear outside known areas.

- `fishing.area_changed` while fishing carries `from` and `to`, empty for no area.
- `fishing.area_rare` carries `area`, `species`, `name`, `since` including this catch,
  `average` and `count`.
- `fishing.area_drop` carries `area`, `item`, `source` (species or `*`), `count`,
  `since` in source catches and `chance` in percent or -1 when unknown.

#### Not verified yet

Use `/sbu record` in Hub water, a hotspot, Backwater Bayou, Crimson lava and Crystal
Hollows lava. Check ISLAND modes versus ids, liquid timing and hotspot duration. Check
whether shards, Radioactive Vial, Carmine Dye and pets appear in chat and the exact
wording. Identical lootshared lines would inflate the rate. Record a session in Torrhus
Canyon and on Lotus Atoll to confirm the catch lines, the island modes and the four drops.

This scope excludes inventory-only pickups, distinguishing shared loot, predicting rare
odds from bait, hooks and Magic Find, a history menu, Barn fishing (`fish-barn`), dedicated
Fishing Festival shark tracking (`fish-sharks`) and treasure (`fish-treasure`). Nothing
is sent to the server. Party sharing requires a separate deliberate key (`fish-share-key`).

### Barn fishing timer (#480, `fishing.barn_timer`)

Barn fishing means leaving catches alive and clearing the pile together with an area weapon.
This SAFE card starts enabled below Fishing areas and follows you anywhere except Dungeons
and Kuudra. It works without coordinates. It never clicks, draws in the world or sends anything.

The clock starts at first sight of your first creature. Killing the oldest leaves the clock
running while you still have others. Three seconds with none of yours confirms the clear,
dated to the start of that gap. Other players' leftovers cannot keep your cycle open.
The card shows the last duration and kills, then the session average after two clears.
Island, server and profile changes discard the pile, history and learned cap.

A private tracker matches catch lines (including Double Hook) to nearby named bodies.
Nearby includes yours and other tracked creatures. Anything outside name-tag range can
go unseen, so the lobby count is an estimate. The despawn row estimates the time left
for your oldest creature. The hint **Some creatures are older** flags ages measured from the first
snapshot after reset.

#### Settings

All keys start with `fishing.barn_timer.` and apply immediately.

- `show` defaults to `auto`. Once the pile reaches `show_from` nearby creatures (5, range 1–20),
  the card stays through the cycle and for up to 60 seconds after clearing. A new pile must
  qualify again. `always` follows fishing activity and `off` hides only the card.
- `time_alert` warns once at `alert_seconds` (240, range 30–900) if the pile reached `show_from`. Turn the switch off to mute it.
- `own_cap` (10, range 1–50) sets the meter. `learn_cap` uses your current positive count
  when the game reports the limit, but never fewer than 10 (or `own_cap` if lower): then the lobby
  is full or some creatures are out of sight, and a limit of 3 would warn at every third creature. `near_cap_alert`
  gives a silent line one below cap. `cap_alert` catches jumps to or past the cap.
- `total_cap` (60, range 0–200) sets the nearby threshold. Zero hides the row and disables
  its warning. On Galatea the lobby holds 30 (wiki), so 30 is the most there. `total_alert` starts off. Both cap defaults are community estimates.
- `forget_minutes` (6, range 1–15) estimates lifetime. `despawn_alert` warns at
  `despawn_warn_seconds` (30, range 5–120) remaining.
- `near_cap_alert` and `despawn_alert` start off. All other switches start on. `title` shows two-second titles with a two-second minimum gap.
  Other warnings use three-second local lines. `sound` adds a warning sound except at one below cap.

#### Values and triggers

Counts are `fishing.barn_own`, `fishing.barn_nearby`, `fishing.barn_cap` and `fishing.barn_cycles`.
`fishing.barn_at_cap` is boolean. `fishing.barn_seconds` and `fishing.barn_despawn_seconds`
clear between piles. `fishing.barn_last_cycle_seconds` and `fishing.barn_last_cleared` appear
after a clear. All numeric values and trigger fields are longs.

- `fishing.barn_alarm` carries `kind` (`time`, `near_cap`, `cap`, `total`, `despawn`),
  `own`, `nearby`, `seconds` (−1 between cycles) and `area`.
- `fishing.barn_cleared` carries `seconds`, `cleared` (confirmed kills), `lost` (estimated
  despawns), `peak` (yours) and `area`. Unexplained disappearances count toward neither
  kills nor losses. Both triggers use `fishing.area` or an empty string.

Lootshare radius stays in `fishing.lootshare`. This version omits weapon readiness,
party-wide counts, per-area cap data, a world marker for the oldest creature and party sharing.

#### Not verified yet

Use `/sbu record` for at least ten minutes each in the Hub and on Crimson Isle with a friend
fishing nearby. Confirm the personal cap and notice wording, lobby cap and whether despawn
times vary by species. Check whether every kill shows zero health or a `MobDied` event before
disappearing and whether area weapons end every track within the three-second grace period.

### Fishing card (`features/fishing`, feature `fishing.tracker`, #119)

- HUD widget **Fishing** (shows while you fish, hides 3 minutes after the last catch; no title
  and no bobber timer, which the game shows over the bobber): `Caught 148  412/h` and
  `Since rare 37`; the last rare and, after any trophy fish, `Trophy 132 · Moldfin SILVER` show
  while the HUD details key is held. It fades after 10 s without a catch.
- The session and species panels recognize the same 89 species. The session tracker uses
  ten groups of common messages and one key per rare. Double Hook counts twice.
- Trophy fish (`TROPHY FISH! You caught Lavahorse SILVER!`): counted per fish and tier, per profile
  (tracker `trophy_fish`). The notice for a new fish or tier belongs to Trophy Fish
  (`fishing.trophy_collection.catch_alert`).
- Values `fishing.caught_session`, `fishing.caught_per_hour`, `fishing.since_rare`,
  `fishing.last_rare`, `fishing.trophy_total`, `fishing.trophy_last`, `fishing.active`; trigger
  `fishing.trophy` (`fish`, `tier`, `first`).
- `fishing.active` (a cast or a counted catch in the last three minutes) stays when the panel is off, as the
  other fishing cards and alerts follow it.
- Casting shows the panel. The Caught row shows `!!!` during a bite.

#### Bite alert (#262)

`fishing.bite` alerts once per cast. The old tracker title preference is ignored.
Under `fishing.bite.` the settings are

- `title` (off) shows `title_text` for one second. Text is trimmed to 24 characters and
  blank text uses the default `!!!`.
- `sound` defaults to `ping`. Choices also include `level_up`, `bell`, `rare`, `warning`
  and `none`. Set `lava_sound` separately or leave it on `same`.
- `early_tenths` (0–10, default 0) can warn up to a second early from Hypixel's countdown.
  Without a countdown the alert waits for `!!!`.
- `hide_marker` (off) hides the selected stand each frame while a title or base sound
  is enabled. If the optional entity hook is unavailable the marker stays visible.
- `stats` (on) adds a Reaction row after Caught, for example `312ms  avg 340  · 2 missed`.
  Switching it off keeps [values and rule triggers](customization.md) available.

The **Bite timer** card (hidden until you add it with `/sbu hud`) counts down to the bite from Hypixel's own
countdown, says how long the bobber is out while there is none, and turns green when it is time to reel in.

Wait is the time from settling to the actual bite. Hook removal during a bite counts as
a reel. Reactions over 3,000 ms still count but are excluded from the average and the
profile best (`fishing_bites` tracker, label `best`). A bite ending with the hook still
out for another half second counts as missed unless a new bite arrives in that window.
These are client-side estimates. [Marker text, ownership and tick timing](game-state.md#fishing-marker-262)
need live verification.

#### Bait

`fishing.bait.enabled` adds a row to the Fishing card, for example **Bait  Fish Bait 212 · 14m**.
The row uses the warning tone when low. The rod's selected bait wins, followed by hotbar slot 9
and then the first hotbar bait. A small exclusion list filters garden and pest IDs ending in
`_BAIT`. Inventory counts include every matching stack. Add the live remaining reserve once,
or use the last Bait Bag and sack readings for that profile when reserve lore is missing.
Menu readings take effect on close. Reopen storage after moving bait to refresh estimates.

Each baited cast deducts one until the game's own count catches up, five seconds at most, so casts
that give their bait back no longer wear the number down. The last 20 intervals
between baited casts give casts/min, ignoring gaps over three minutes. Time left appears after
the first usable interval and rounds up on the card. Cancelled casts and refunds need live checks.

- Values under `fishing.` are `bait_type` (display name), `bait_left`, `bait_is_low`,
  `bait_casts_per_minute`, `bait_minutes_left` and `bait_bag_left` (last known bag count).
- `fishing.bait_low` carries type, left and minutes (-1 before pace is known). It fires once per
  type at 16 remaining or five minutes by default. A refill must exceed 1.5 times both applicable
  thresholds to rearm. Adjust `fishing.bait.warn_at` and `fishing.bait.warn_minutes`.
- Low and empty only fire while your bobber is out, never for just holding a rod.
- `fishing.bait_empty` fires once until bait returns. `fishing.bait_changed` carries from and to.
  `fishing.bait_mismatch` carries type and place. Title switches under `fishing.bait.` are
  `no_bait_alert` and `mismatch_alert` (on) and `change_alert` (off). Rules still receive events.
- Only what a bait's own text says is called wrong: Hot Bait in water, Ice and Frozen Bait outside Jerry's Workshop,
  Worm Bait outside the Crystal Hollows, Shark and Spooky Bait outside their festival. Fish Bait works in lava too.
  Liquid comes from the bobber, with island estimates for Crimson Isle, Hub, Park and Winter. Shark Bait uses the Fishing Festival sidebar line, the tab's Event widget
  and the calendar with the mayor's perks. Spooky Bait uses the calendar with Foxy's extra festival.

#### Fishing profit (#203)

After the first priced catch, the compact panel leads with **Profit** (session coins and coins/h, after costs) and
**Top** (up to three earners ranked by their combined session value). **Bait used** follows with the count and its
cost, and **Costs** once Shurikens or Moby-Ducks are in it. Hold the details key for the catch counts, rare drought
and trophies. Before any priced loot the counts lead as usual.

- **Loot value** is taken at catch time, before tax: the better of NPC and Bazaar **instant sell**, as in the Garden.
  Without a Bazaar quote we compare NPC with median lowest BIN over one day, falling back to the three-day median.
  Missing prices contribute nothing. Direct coin catches count at face value.
- `fishing.tracker.leave_out` takes parts of item names split by commas, such as `sponge, raw fish`.
  Those catches add nothing from then on.
- **By kind** in the details adds up Fish, Trophies (Trophy Fish and Frogs), Creature drops, Shards, Gear, Other and
  Coins, the most first, once two kinds came in (`fishing.profit_kinds`). `fishing.tracker.count_fish`, `count_trophies`,
  `count_creatures`, `count_shards`, `count_gear` and `count_other` leave a kind out, for catches from then on.
- On Ironman, Stranded and Bingo ([Item values](prices.md#item-values-pricesvaluation)) a catch counts at its
  NPC price. `+` marks a total that misses catches without one, also per fishing area, and
  `fishing.profit_unpriced` counts them. Earlier catches keep their value.
- The `fishing_profit` tracker keeps lifetime totals per profile and session amounts until
  restart, profile switch or `/sbu tracker reset fishing_profit`. Reset preserves lifetime
  totals. Rates start after one active minute and exclude gaps over three minutes. The panel
  refreshes every five seconds and on rewards.
- The `fishing.valuable_catch` trigger carries `item`, `count` and
  `value` when one reward exceeds `fishing.tracker.catch_value` (default 100,000 coins).
- `chat.fishing.loot` recognizes You caught and You found in GOOD, GREAT and OUTSTANDING CATCH
  rewards, including items sent directly to sacks when the chat names them. The platform
  reports net inventory gains outside menus. The panel accepts known fishing items within
  two seconds of your bobber disappearing, a catch line or a sea creature death signal. What
  only sea creatures drop counts up to 30 seconds after the bobber was out.
  It matches chat and inventory quantities in either order to avoid counting the same loot twice.
- A `RARE DROP!` line for a listed item counts with the pickup that follows within 30 seconds, once, doubled or deleted
  as the High Class Archfiend Helmet says. A shard from a lasso or net does not count.
- **What counts.** `data/fishing/fishing_loot.csv` lists 464 items from Feesh (Apache-2.0) and SkyHanni-REPO (MIT), each as
  `fish`, `drop`, `common` (other activities give it too) or `gear`; rebuild it with `tools/fishing/build_loot.py`. Shards count
  by their catch line at the Bazaar price. Trophy Frogs count at their Lotus value. A `CHARM!` line counts for
  your own sea creature, a shared shard never does. A charge bottle counts once it is full, for its price less that of
  the empty one (`fishing.charge_bottle` sees it). Bait counts only when a catch line names it: the preview beside the rod and returned bait look like loot.
- **Starlyn contests.** A bracket line of Agatha or Miria adds its coupons and Forest Essence, by the table in Feesh's
  StarlynContests.kt, when you fished within the last three minutes: sea creatures give points like logs do. They are booked
  under Other as "Miria's Coupon" and "Forest Essence", so `count_other` and `leave_out` leave them out. They count when the
  contest ends, not when you claim them, are no valuable catch and do not speak for a bait. Prizes, Safari Tickets and
  whispers are not in it. A contest you only fished at the end of counts whole.
- **Trophy fish** count from their TROPHY FISH! line at their fillet in Magmafish, or at a sale price if there is a
  better one. Until 2026-12-24 they never counted: the filter looked for ids that do not exist.
- **Sacks.** The `[Sacks]` message is read when you fished in the time it covers. What chat or the inventory already
  counted is not counted again, an item a sack compacted is no second drop, and loot taken out by command is taken back.
  `common` items also need a catch in the last 12 seconds. A message is skipped when a menu that can fill sacks (Bazaar,
  Supercraft, Odger, a sack, any unknown menu) was open in its time, so a little loot is missed rather than a
  claimed order counted.
- **Compactors and the stash.** What a Personal Compactor or a sack made from caught items is no second catch: the raw items counted
  when they came in, and the bundled recipes say how many make one (80 for ink, prismarine and Magmafish, 160 for fish). The catch that
  fills the last stack is missed when it goes in the same tick. Items named by a `From stash:` line do not count, so loot that
  overflowed into the stash without a catch line is missed.
- **Gear** (`gear`: the six Crimson pieces, Fairy armor, Squid Boots, Rabbit Hat) counts at the better of NPC price and its essence
  from Hypixel's salvage list, never at Auction House listings: a Taurus Helmet is listed at 300k and brings 50k.
- **Costs.** Bait counts at the Bazaar instant-buy price (NPC price where only that counts), Extremely Real Shurikens after a
  throw, a Moby-Duck: Collector's Edition from its chat line. Bait use comes from the `Bait Remaining` preview in the
  last hotbar slot, else from the inventory, else from the sack message; Hypixel gives some bait back, and what returns within a
  minute lowers the costs again. Steps above four, or any change after a menu, are bait being moved and do not count. `~` marks
  costs without a price. `fishing.tracker.bait_costs` (on) turns all costs off.
- **Bait at a loss** names the bait in use once 100 of it cost more than everything caught with it this session. It stays
  away while a catch has no known price.
- **Values.** `fishing.profit`, `fishing.profit_per_hour` and `fishing.profit_total` are before costs; `fishing.profit_net`,
  `fishing.profit_net_per_hour` and `fishing.profit_net_total` after them. `fishing.bait_used`, `fishing.bait_cost`,
  `fishing.costs`, `fishing.costs_per_hour`, `fishing.costs_unpriced`, `fishing.bait_loss` and `fishing.top` tell the rest.
  Fishing areas subtract all costs too.
- **Limits.** Death detection tracks your announced creatures for up to two minutes. It looks for a
  matching zero-health name or a Fishing XP gain outside an existing pickup window.
  These signals cannot prove ownership in a crowd. A simultaneous pickup of another fishing
  item can slip through. Unlisted drops, delayed pickups and items hidden behind "and N other items" can be missed.
  Record ordinary fishing, treasure, creature kills and fast recasts to verify the wording
  and timing. Current coverage uses synthetic events in `FishingProfitTest`.

### Sea creature species (#276)

On any island, **Sea Creatures** appears below Fishing while fishing is active and at least one
sea creature has been logged this session. The header shows distinct species seen on this
profile out of the catalogue size. Most caught ranks the last catch's category by session count.
Caught by area ranks all categories caught this session. Last shows the catch and its profile count.
Double counts doubled catches. Trophy fish stay separate.

- Drought shows the longest gap in the current category among rare species you've already
  caught on this profile. Every sea creature counts toward the gap, even in another area.
  The warning tone starts at 501. Before the first session catch only a lava bobber on the
  Crimson Isle selects a category (`crimson`).
- Under `fishing.species`, `rows` sets the number of leaders (1–8, default 2, so the row stays short).
  Hold the details key for one row each with its share of the catches in that area, such as **42 · 55%**.
  `count_double` defaults on. Inline Double Hook or a standalone announcement up to one
  second before the next catch counts two, even if both signals appear. Another recognized
  catch consumes the announcement. `first_alert` (off) adds a new species title and
  level-up sound. The rare alerts retain their own title and sound controls.
- `/sbu tracker reset sea_creature_species` clears this session. Profile counts, collection
  and droughts survive. Stable `species.<key>` counters support session, total and active
  hourly rates. Add alternate text to the same [CSV row](../features/fishing/src/main/resources/data/fishing/sea_creatures.csv)
  to keep history when wording changes.
- Values under `fishing.species_` are `total`, `per_hour`, `last`, `last_category`,
  `last_total` (profile), `last_per_hour` (that species this session), `top`, `categories`,
  `seen`, `known`, `double_hooks` and `drought`.
- `fishing.species_caught` supplies `species` (key), `name`, `category`, `rarity`, `count`,
  `first` and `since` (intervening creatures, −1 if unknown). `fishing.species_first`
  supplies `species`, `name` and `category` once per profile and species.

The replay covers all 86 Skyblocker catch messages and retains earlier spellings. It also checks
that a standalone “It's a Double Hook! Woot woot!” pairs once. Record the interval before the
next catch, event variants and the three unconfirmed species (Sea Guardian, Night Squid and
Sea Emperor). The guided route also checks selected bait lore, the festival sidebar, the cap
notice, party lootshare calls and Odger's fillet button and rank rewards.
TODO for platform after #267 — add `hud.fishing.species` (“Species”) to the language file.

### Trophy fish collection (#340, `fishing.trophy_collection`)

The Crimson Isle fishing card shows the next Odger rank, the easiest missing fish by base
chance (special conditions last), and the nearest guarantee among fish already caught. Green
letters mark caught tiers and the warning colour marks the tier to aim for. The card appears
while fishing is active or the bobber is in lava. The panel beside Trophy Fish names the six likeliest fish that still count for the next rank and
also works through the Abiphone. The panel appears on menus with a Fillet Trophy Fish button too.

Slot marks and the panel share one menu check until a new snapshot arrives or the title or
fillet pattern changes. Both fish and frog readers skip items with fewer than four lore lines
because each tier needs its own line. The frog reader remembers names across consecutive
reads and always checks current lore for counts.

The [catalogue](../features/fishing/src/main/resources/data/fishing/trophy_fish.csv) uses the
[fishing snapshot](game/fishing-foraging-hunting.md). Novice needs 15 species at any tier.
Adept, Expert and Master need 18 at Silver+, Gold+ and Diamond respectively. A higher tier
qualifies without filling lower cells. Each rank upgrades Hunter Armor, Odger's Tooth and the
sack. Novice unlocks Thunder, Adept unlocks Lord Jawbus and Master adds Diamond the Fish.

#### Pity (#1522)

After 100 catches of one fish without a Gold the next catch is Gold, and after 600 without a Diamond it is Diamond. A Gold
starts only the Gold count again, a Diamond only the Diamond count, so it repeats for a tier you own. The rule is in
Hypixel's own `/pity` text (Fandom wiki, *RNG Meter/UI/Pity*, 2026-02-24) and on the Minecraft Wiki's Pity page.

- **Next pity** on the card and beside Odger's menu is the closest certain catch, tiers you miss first: `Moldfin Gold within 6`.
- The card also has the last fish you caught, `Vanille: Gold within 37 · Diamond within 412`. The same line stands under
  each fish in Odger's list and under the mouse on the count behind a catch message.
- **"Within" is the most it can take, never the exact number.** The mod counts what it saw. Catches from before it was
  installed or from another PC are missing until Odger is read. He adds them to a tier with no catch since he was last read. If the
  mod saw a Gold since then, they may have come before it and add nothing (`<fish>.gold_fresh`), and a Gold it did not see starts at zero.
- **Where it can still be too low:** a Gold caught without the mod is unknown until Odger is read, and a double catch the mod missed
  or counted before #1522 is in the totals as two.
- A count past the limit contradicts the rule, so nothing is shown for that tier until it is caught.
- `x2` in a catch line is two fish in the totals but one catch here: whether the game's pity counts both is not known. A Gold counts as a
  catch without a Diamond and the other way round, as the rule is worded; no recording shows it.
- Kept per profile in the tracker (`<fish>.gold_since`, `<fish>.diamond_since`), so warps and restarts change nothing.

The game's `/pity` menu has the exact numbers. We do not read it: no recording of ours shows it, and the only mods that read it
are GPL. The playtest steps `fishing.trophy` and `fishing.trophy_frogs` record it.

The profile tracker seeds known counters from `trophy_fish` once (`seeded=v1`), then counts
shared catch messages independently. Odger replaces each complete four-tier row, even downward.
Incomplete rows and grey dye leave history intact. A successful read records `synced_at` in
epoch milliseconds. A conflicting reward count takes precedence on the card for that rank
and shows **Odger counts differently**. Opening rewards alone does not refresh the collection timestamp.

**Move bait and AH sales to storage before filleting.** Collection credit survives removing
the item. Odger may consume the entire inventory of trophies. Keep Obfuscated 1 or 2 while
the next fish in that chain still needs the target rank's tier or better. Otherwise compare
lowest BIN with Magmafish instant sell, before fees. Only fish recommended for filleting
contribute to the Magmafish and coin totals. A missing Bazaar quote leaves coins absent.

Where only NPC prices count ([`prices.valuation`](prices.md#item-values-pricesvaluation): Ironman,
Stranded and Bingo by default) no fish is marked or listed for sale, and Magmafish count at their
NPC price. Without an NPC price the coins are left out. A price setting switch changes marks,
tooltip and panel within a second, a profile switch at the next inventory reading. Bait advice
never depends on prices. Not checked live yet.

Hover anywhere for one fish, or hold Shift for the stack. Inventory marks distinguish bait
and sales near Odger. The panel uses the latest inventory snapshot, which refreshes outside menus.

**Settings** under `fishing.trophy_collection` default to on for `hud`, `rank_alert`,
`keep_bait`, `slot_marks`, `fillet_tooltip` and `menu_panel`. Set `rows` to 1–6 (default 3),
`sell_margin` to 0–500% (20%, strictly exceeded), and `stale_hint_days` to 1–60 (7).
Never synced also prompts a visit. `catch_line` defaults to `count` for running tier counts.
`compact` hides duplicate Bronze lines without losing catches, `silver` Silver ones too, and `off` leaves chat alone.
The line keeps its own colours. Hold the mouse over the count for all four tiers, the fillet and how to catch it.

`fishing.trophy_collection.gold_alert` (off) announces every Gold, not only a new tier or a Diamond.

`odger` (on) marks Odger with a beam and the distance while you carry fish to fillet and have had no bobber out and no
lava rod in hand for 30 seconds. His place is from SkyHanni-REPO, not checked live.

**Rule values** use the `trophy.` prefix.

| Values | Meaning |
| --- | --- |
| `cells`, `fish_found`, `total`, `session_new`, `last_new` | Filled cells, species, profile catches, new cells caught this session and latest new fish/tier |
| `rank`, `next_rank`, `next_progress`, `next_goal`, `next_missing` | Earned rank and next target with up to `rows` names. Next fields are absent at Master |
| `odger_rank`, `odger_progress`, `mismatch` | Last observed rank and count, and whether a current comparison disagrees |
| `pity`, `pity_left` | The closest certain catch and the most catches it can take |
| `pity_fish`, `pity_gold_left`, `pity_diamond_left` | The last fish caught and the most catches to its next certain Gold and Diamond |
| `duplicates_held`, `keep_held`, `sell_held`, `fillet_magmafish`, `fillet_coins` | Item counts by recommendation and projected fillet proceeds |
| `synced`, `synced_minutes`, `stale` | Profile read status, minutes since last read if known, and reminder status |
| `hud_enabled`, `tier_masks` | Display switch and one hex digit per catalogue row with Bronze through Diamond in bits 0–3 |

**Triggers** are `trophy.new_tier` (fish, tier, cells, new_fish), `trophy.duplicate` (fish,
tier, count), `trophy.rank_ready` (rank, progress, goal) only on a qualifying catch,
`trophy.complete` on reaching 72 cells, and `trophy.synced` (changed fish count) once per
changed menu opening. Rank alerts give a title and level-up sound, completion a rare sound.
The original tracker owns first-tier and Diamond titles. A tier read at Odger is known there too, so
catching it again is not called new.

**Not verified yet**

- Record `/pity` on the Crimson Isle and compare it with the numbers here: ours may be higher, never lower.
- Record both possible Trophy Fish titles, Odger's main menu, marks and tier lore, hidden fish,
  reward items and Caught lines. Check Diamond of all 18 against the snapshot's all-tiers Master rule.
- On an Ironman profile, check that no fish is marked for sale and that the coins match what an NPC
  pays for the Magmafish.
- Check inventory names and IDs, `MAGMA_FISH`, each tier's yield, and whether bulk filleting
  includes Obfuscated bait. Check the Obfuscated and Steaming-Hot Flounder chat spellings.
  Spaced and hyphenated Flounder and Obfuscated names share counters, as do Lava Horse and Lavahorse.
- On the Crimson Isle start `/sbu record`, open Odger's Trophy Fish and rewards, hover several
  fish, catch a few trophies, store anything valuable, then fillet.
- Separate work covers API or viewer import (no profile service), an Odger waypoint, Golden
  Fish timer, geyser and Sulphur Skitter help, Trophy Fish Chance, quest-aware keeps and
  undiscovered slot marks. Check FishingProfit's trophy ID prefix separately.

### Trophy frogs (#640, `fishing.trophy_frogs`)

The read-only collection tracks 12 frogs across Bronze, Silver, Gold and Diamond on each profile.
The catalogue follows Skyblocker's `TrophySpecialEffects.java` order. The Hypixel pack's
`fishing/trophy/frog/` model filenames supply the item bases and tier suffixes.

A catch adds one. A discovery for the same frog and tier within three seconds counts only once,
in either order. A second catch can still count. An inventory ID fills an empty tier with one
regardless of stack size. Items count only once the profile id is known. If inventory arrives first, matching chat within three seconds shares
that first count. Later snapshots leave it alone. Fish discoveries are ignored.

Hovering a frog adds what Ribery gives for it, `Ribery: 16 Lotus (~16k)`: Lotus for its tier and the coins
that Lotus sells for on the Bazaar (the NPC price where nobody trades). Shift counts the whole stack, and the
Trophy Frogs card adds the Lotus for all frogs you carry. The amounts are the wiki's table, the same as Feesh
`TrophyFrogs.kt`, and are not checked live. There is no slot mark: it would sit on every frog alike.

While fishing is active, the Trophy Frogs card appears on Galatea or Torrhus Canyon, or anywhere for
ten minutes after a frog chat catch or discovery. It shows species and tier totals, the last new
tier and unseen frogs in catalogue order. Once all 12 are known, frogs with the most empty tiers
come first. Highlighted B S G D letters mark collected tiers.

The first frog of each kind (“New frog: Common Frog”) and every Diamond (“Common Frog DIAMOND”) get a
title and rare sound. A new tier of a known
frog gets a local chat notice. Completing 48/48 plays the level-up sound once per profile.
Nothing is shared or sent to the server.

**Next pity** works as for [Trophy Fish](#pity-1522), but only for tiers you never caught: Gold after 50 catches and
Diamond after 150, a Common Frog after 100 and 300. The Minecraft Wiki's Trophy Frog page gives the rule, patch 0.28
(2026-12-08) halved the Diamond numbers, and its table still has the old ones. Whether the count starts again for a tier you own is
written nowhere, so nothing is shown there. A frog first seen in your inventory is no catch for this count, nor is the second of an `x2`
line. A save from before this count does not know which tiers came from the inventory, so it leaves out one catch for each tier you own
until the collection is opened.

The first missing frog on the card and in the menu panel says how to catch it, commonest first
(NotEnoughUpdates-REPO item texts).

Open the collection to sync. A matching title or three distinct frogs with complete tier lore
identifies the menu. Each complete row replaces all four counts, including zeroes. Gray dye and
partial rows are ignored. The side panel shows all 12 rows. The first complete read per opening
records the sync time, and the first change fires a sync event.

#### Settings

Under `fishing.trophy_frogs.`, `hud`, `new_frog_alert`, `item_fallback`,
`lotus_tooltip` and `menu_panel` default on, `new_tier_alert` off. `rows` defaults to 3 (1–6). `catch_line` defaults to `count`, which adds
`(#1 · new)` or `(#3 · duplicate)`. `compact` also hides duplicate Bronze lines from display while
readers still count them, `silver` Silver ones too. The mouse over the count shows all four tiers. `off` keeps the original line.

#### Values and triggers

The `trophy_frogs` tracker stores profile totals. Values under `trophy_frog.` include `cells`
(out of 48), `found` (out of 12), `total`, `session_new`, `last_new`, `missing` (names joined by
` · `), `tier_masks` (one hex digit per frog, Bronze in the low bit), `synced`, `synced_minutes`
(absent until sync), `held_lotus` (Lotus for the frogs in your inventory), `pity` and `pity_left` (the closest certain catch), `recent` and `hud_enabled`. Triggers share the prefix and include
`new_tier` (frog, tier, cells, new_frog, source of chat/discovery/item), `duplicate` (frog, tier,
count), `complete` and `synced` (changed row count).

#### Not verified yet

Compare the Lotus on a frog with the trade at Ribery. Record the catch icon, wording and punctuation, discovery tiers and order, menu title, item
names, hidden rows and lore. Confirm live item IDs, inventory versus sack delivery and where
each frog bites. The two island checks are provisional.

#### Not done yet

Rarities, odds, locations, rewards and Trophy Frog King emblem requirements lack evidence. So does whether a frog's pity
starts again after a Gold or Diamond.
Fishing profit excludes frog items and catch streaks exclude frog lines.

### Command keys (platform, `/sbu key`)

Ten keys, unbound at first, each sending one command per press.

1. `/sbu key set 1 warp garden` (the leading `/` is optional).
2. Bind "Command key 1" under Options, Controls, Skyblock Ultimate.
3. `/sbu key list` shows every key, its binding and its command; `/sbu key clear 1` empties it.

A key does nothing while a screen (chat, inventory) is open, and holding it does not repeat the
command. The commands are the settings `keybinds.key_1.command` to `keybinds.key_10.command` (an id part may not start with a digit).
See [Command keys](customization.md#command-keys) for combinations, the editor, conditions, fallback commands, the global gap and reviewed key imports.

### Part 2 (built 2026-12-14): highlights and waypoints

- **Slayer profit** (`combat.slayer_profit`, #118, [#338](#slayer-profit-338)) combines chat
  drops, sack loot and optional mob coins minus quest fees on the slayer card. Hold details
  for the breakdown or pin the tier comparison. A `~` flags unpriced loot.
- **RNG meter** (#204, part of `combat.slayer`). Open the boss's RNG Meter menu once with a drop
  selected. The panel shows the drop, its price when known (Bazaar sell, lowest BIN or NPC),
  stored and required XP, a percentage bar and estimated bosses to fill. The time estimate uses
  the panel's current session bosses/hour and appears once that rate is available. This estimates
  time to fill the meter. The drop can arrive earlier.
  - Each positive, uncapped change in stored XP after a baseline counts as one boss. Divide
    remaining XP by what the last boss gave and round up: an average over older tiers stays wrong for hundreds of bosses. Duplicate lines, resets and the first total
    after a restart without a fresh menu reading don't count.
  - The profile tracker `rng.slayer.<type>` keeps the selection, XP and samples across sessions
    and tiers. A future dungeon meter can use its own namespace. Until the profile UUID arrives
    readings stay in memory. Switching boss types restores the corresponding meter.
  - Widget values include `slayer.rng.percent` (0 to 100), `slayer.rng.bosses_left`,
    `slayer.rng.drop` and `slayer.rng.xp`. A small line and a trigger fire once
    on reaching 90% (`slayer.rng.near`) and full (`slayer.rng.full`, with a soft bell), with fields `type`, `drop`, `percent`.
    Jumping straight to full gives only the full alert.
  - The selected drop is also read from the RNG Meter button in Maddox's menus, so opening the meter itself
    is not needed. Other bosses' meters are remembered without bringing their rows up.
  - **No drop selected** (`rng_empty`, on): after a boss, one line such as "Zombie RNG meter · no drop chosen, see Maddox",
    once a day per boss type, and only when a menu has shown that nothing is selected. An unknown selection
    stays silent. The memory survives warps and restarts, and a selection ends it. Trigger `slayer.rng.empty`
    (`type`). `rng_hide_chat` (off) hides the stored XP line while the card shows that meter.
- **RNG meter: which drop to choose** (#1730, `combat.slayer.rng_panel`, on; `MeterChoice`). Beside the boss's own RNG Meter page a small
  card, **Worth choosing**: the five drops that add the most coins per boss at your tier, best first, and the chosen one marked ▶.
  - **Per boss** is the price after fees, times the amount your tier drops, times the XP one boss gives, divided by the XP goal.
    **Bosses** is how many until it drops for sure: those that fill the meter and the one after, 1 when it is full.
  - A full meter guarantees one drop and takes its goal off the stored XP; the rest stays, and choosing another drop keeps it too.
  - **The better chance on the way is left out.** Hypixel's example (33% filled, 1% becomes 1.65%) and the Minecraft Wiki say it rises up to
    three times, but nobody has shown how that works together with Magic Find since patch 0.27.3. It does not change the order:
    every goal is 50,000 divided by the chance in percent, so a cycle is equally long for every drop. Our sums put what the
    meter adds in all at 0.96 (Tier V) to 1.2 (Tier IV) times the number shown, and up to 1.7 times in Tier III.
  - The tier is that of the running quest, else the one the last boss's meter XP fits, else the highest one you have slain. The XP is
    what the last boss really gave (Aatrox counts), else the tier's own. Without a Tier III boss or higher it only says so.
  - A drop without a price is not ranked, only counted ("No price: 2"), and so are drops of higher tiers. On Ironman there are no
    coins: the eight hardest drops with their bosses, soonest first.
  - Amounts, tiers and chances: `slayer_drops.csv` (dyes left out: they count as one at any tier). Drops the page does not offer for
    choosing are not named. The Catacombs meter has its own page helper in [dungeons.md](dungeons.md#catacombs-rng-meter).
- **Rare bosses** (`combat.mob_highlight.rare`, on) get a gold outline without being on your list, each on its own
  island: Golden Ghoul, Old Wolf, Soul of the Alpha, Voidling Extremist, Millennia-Aged Blaze and Boss Corleone.
- **A miniboss's tag outlives its body** by about a second, with its old health for up to 4 ticks: a tag within 4 blocks of
  where a body of that name was in the last 2 s is no new one.
- **Miniboss alert and highlight (#293, `combat.slayer_minibosses`)** checks your current slayer
  and tier. Tiers I and II and all Riftstalker quests stay quiet. Your spawn message gives a
  small line and ping even without a visible mob (`title` makes it a banner, off). The nearest matching body first seen within three
  seconds either side of that message is yours, with `box` on in a blue outline (`own_color`).
  Boxes are off by default since 2026-12-30. Turn on `others`
  to include other players' minibosses in aqua (`color`) and hear their alerts too. A loose
  name tag without a body can still give the original one-time alert, but gets no outline.
  - Outlines never show through walls. Up to eight appear, yours first and then nearest.
    Set `range` from 4 to 64 blocks (default 24). Toggle `box`, `title` and `sound` independently.
  - Use `slayer.minibosses_near` (before the cap), `slayer.miniboss_nearest` (name),
    `slayer.miniboss_distance` (whole blocks when known) and `slayer.miniboss_own` (any yours)
    in `/sbu widget` and rules. The slayer card stays the same.
  - `slayer.miniboss` fires once with `name`, `type`, `tier` and `own`. With `others` on, a sighting
    can fire before chat confirms ownership. The outline and values then update without a repeat.
    `slayer.miniboss_killed` gives `name`, `type`, `own` and `seconds_alive` since first sighting.
- **Boss phase** shows Voidgloom's hit shield (`12 hits`) from its name tags using `slayer.boss_phase`.
- **Blaze daggers (#275, `combat.blaze_daggers`)** adds Shield and Dagger rows to the slayer
  card on the Crimson Isle. Your tagged Inferno Demonlord takes priority, then the nearest
  shielded mob without a different owner. That second one needs your own Blaze quest or a dagger
  you hold or held in the last ten seconds, so other players' demons stay quiet. A strike prompt fills gaps for up to three seconds.
  The card reads the held item's lore and tells you to hit, right-click, swap to the highest
  matching tier (and flip it if needed), or wait through immunity. It flags missing daggers
  and shows `next soon` with two hits or fewer when ready. Unknown held mode shows just
  the family name under `switch`, without prompting a click.
  Values are `slayer.blaze_attunement`, `slayer.blaze_hits_left`, `slayer.blaze_dagger`,
  `slayer.blaze_dagger_mode`, `slayer.blaze_action`, `slayer.blaze_advice` and
  `slayer.blaze_wrong_hits`. They clear with the shield. The wrong-hit count resumes until
  you leave the island. Rules can use `slayer.blaze_attunement` (`attunement`, `previous`,
  `action`) and `slayer.blaze_wrong_hit` (`attunement`, `dagger`). A change that needs
  attention pings once (`sound` on, `title` off). Optional `hide_chat` hides both warnings
  without losing events. All readings await a live capture.
  - `box` (off by default since 2026-12-30) colours the box around your Demonlord by the attunement it needs (Ashen light grey, Auric
    yellow, Spirit white, Crystal aqua) and boxes your own demons the same way. A light fill means the
    dagger in your hand already matches. Immunity goes back to the normal boss box, and an immune demon
    has none. It is the same single box as `combat.boss_highlight`, whose switch still turns the boss's
    box off. Never through walls.
  - A demon is yours when its `Spawned by` line says so. Without that line, the nearest Demonlord within
    8 blocks at first sight decides, remembered for the fight. A demon no Demonlord of yours was near
    stays unmarked, and the card and its alerts do not follow it either. Whether demons carry an owner line is not recorded.
  **Vengeance** (`vengeance`, on): your first hit with a fire dagger on a new Ashen or Auric shield starts six
  seconds in server ticks, on your own boss only. Burning Vengeance strikes again then only if the shield has changed,
  so the row says `break shield` with the time until it has, and just the time after that. Values are
  `slayer.blaze_vengeance` (seconds) and `slayer.blaze_vengeance_ready`. Six seconds from the dagger's own text, counted from the first hit as Athen does.
- **Time to kill**: your damage per second on the boss over the last 5 s (from its shown health;
  healing or a new phase starts over) and the seconds left at that rate, shown as `~8s` after the
  health. Values `slayer.boss_dps`, `slayer.boss_time_to_kill`.
- **Your slayer boss** (`combat.boss_highlight`): its health and timer in the slayer HUD. No box around it: like every box on a
  slayer mob it is off by default (Marc, 2026-12-30). `combat.boss_highlight.box` draws it, only in sight, in `combat.boss_highlight.color` (hex, `AARRGGBB` or `RRGGBB`). Values
  `slayer.boss_health`, `slayer.boss_max_health`, `slayer.boss_timer`.
- **Highlight mobs by name** (`combat.mob_highlight`): `/sbu highlight Voidling Extremist, Shadow
  Assassin` boxes every visible mob whose name contains one of the names (at most 30);
  `/sbu highlight add <mob>` marks one more, `/sbu highlight clear` stops it. A name in quotes must match the whole name; the
  [Bestiary button](#highlight-a-bestiary-mob) writes those. Colour: `combat.mob_highlight.color`. Entities are read only while
  there is a name to look for.
- **Waypoints** (`world.waypoints`, module `features/world`): `/sbu waypoint add <name>` marks the
  block you stand on, on the island you are on (a name you already use moves that waypoint and keeps
  its colour, opacity and mark); `/sbu waypoint list` and
  `/sbu waypoint remove <name>`. Each waypoint shows a beam, a box and its name with the distance,
  through walls (they mark places, not entities). Kept in `config/skyblockultimate/waypoints.json`.
  Setting `world.waypoints.beams`. Coordinates shared in chat become temporary markers: see Chat coordinates (#375).
  Their look (opacity, fade, distance, beam, labels) is set in [Waypoint look](#waypoint-look-worldwaypoint_style).
- New value for everyone: `skyblock.island` (the Mod API's island id, such as `hub`).

### Chat coordinates (#375, `world.chat_coords`)

On by default across SkyBlock. A trusted share marks the block on your current island with
an outline, a beam and a label showing the sender, optional note and distance. The channel
sets the colour. These places appear in `/sbu waypoint list` and are never saved to disk.
Everything stays local. The feature sends no messages or commands.

Each sender gets one destination. Calls within three blocks of one another on the same island
refresh the first marker and keep its position, channel and note. Labels show `Alice + Bob`
or `Alice +2` for three callers, clipped to 32 characters including an ellipsis if needed.
In the Hub a place sent in the middle of a jump goes down to the ground, by the map of its highest blocks. Below a roof or a
tree nothing moves. A saved waypoint or another feature's temporary marker within three blocks takes priority.
Mining handles named Crystal Hollows structure shares matched by `chat.mining.coords_share`.

Markers keep counting down while you're away and reappear on return, even on another server
for the same island. Leaving `dungeon`, `kuudra` or `mineshaft` discards that instance's markers.
Disabling the feature clears everything.

#### Formats

The [keyed chat patterns](game-state.md#chat-coordinates-375) identify the channel and player.
With levels hidden, public shares need labelled axes (including [SBO]) or the Inquisitor Coords line. Emblems, guest ranks and guild
tags stay out of the sender name. NPC, boss and outgoing private messages are excluded.
The player-written body uses a scanner in code. Try `x: 12, y: 70, z: -30 | Hub`,
`X:12 Y:70 Z:-30`, `x=12 y=70 z=-30`, `boss here 12 70 -30`, `(12, 70, -30)` or
`[12 70 -30]`. Decimal coordinates round down to the block, so `-12.5` becomes `-13`.
The first labelled triple wins. Otherwise there must be just one bare triple.

Bare commas require a following space to avoid prices like `1,250,000`. Longer runs,
three numbers all below 10 in magnitude and suffixes like `25k` are rejected. All formats
require Y from -64 to 319 and X and Z within ±10,000. If ordinary numbers in chat still look
like places, turn off `bare`.

#### Settings

Under `world.chat_coords.`, changes take effect immediately.

- `party`, `coop` and incoming `private` are on. `guild`, `officer` and `public` are opt-in.
  `ignore` starts empty and accepts comma-separated names, ignoring case. `bare` starts on.
- `seconds` defaults to 180 (15–1800) from the last share. Markers fade to 25% opacity over
  the last ten seconds. `max_markers` defaults to 6 (1–20) across islands. The least recently
  refreshed marker goes first.
- `clear_on_arrival` is on. After three seconds, coming within four blocks horizontally and
  six vertically clears the marker, including your own shares.
- `beam` is on. `notify` (a three-second local line with distance when known) and `sound`
  (a local ping) are off.

#### Values and triggers

`world.chat_markers` counts all live markers. On the current island, `world.chat_marker`
shows the newest label and `world.chat_marker_distance` gives metres to the nearest marker
to one decimal. Both clear when none are visible. Distance also clears without a position.
`world.chat_marker_added` supplies `sender`, `channel`, `x`, `y`, `z`, `note`, `merged` and
`distance` (-1 if unknown), including merges. `world.chat_marker_reached` supplies the first
`sender` and `x`, `y`, `z` only on arrival.

#### Not verified yet

Use `/sbu record` with party, guild and co-op members posting labelled and bare coordinates
and notes, an incoming private share and a minute of busy public Hub chat. Check Co-op spelling,
guild rank placement, party levels, public emblems and false positives with `bare` on.
Check whether local mod output reaches `ChatPatterns` and confirm it never creates markers.
Verify the `kuudra` and `mineshaft` island ids and inspect labels and fading at 10, 50 and 200 m.

Outside #375 are sending your coordinates and clicking to keep or hide a share (`nav-share`,
which needs local chat actions in the API), a manual clear subcommand for `/sbu waypoint`
(platform work), ground snapping (needs block queries), inferring another island from a note,
Diana or rare-mob special cases and route imports (`nav-import`).

### Mob health bars (#347, `combat.health`)

A small bar appears below the name of each damaged mob with a visible body on any island.
It never draws through walls or changes the original name. The nearest 12 within 16 blocks
get one, with the Target larger, outlined in the accent colour and given the first slot. Open `/sbu hud` to move or
hide **Target**. Turning off `labels` still leaves the card and rules running.

The card follows the nearest mob whose health fell within 12 blocks. It stays with that mob
until another takes damage after 1.5 seconds of quiet, the target is missing for a second,
dies, leaves range or goes six seconds without losing health. Other players' hits count too.
The meter, health, five-second DPS and estimated seconds left describe the fight as a whole.
Healing resets the rate. It takes at least 1.5 seconds of samples to show a rate.

A displayed maximum wins. For current-only tags we borrow a maximum shown for the same
name and level if it covers the current reading. Otherwise we use the highest health seen
for that mob or family and mark the number with `~`. A first reading alone cannot tell us
if a mob is damaged. Buffs and dungeon variants may make siblings differ. Changing islands
clears the history.

Settings under `combat.health` include `range` (4–48 blocks), `max` (1–40 labels),
`target_range` (3–32, also limited by `range`), and `style`. The default `shape` is a framed bar in the world, a dark track
with the fill lit from above, drawn as flat pieces that never overlap, with `number` beside it
(`percent`, `health` or `off`). The older text styles stay: `percent`, `numbers` and `bar` (ten cells). `full` adds undamaged mobs. `own_boss` includes your slayer boss, already on
the slayer card. `others` includes mobs tagged as someone else's. All three start off.
`color_high` applies from 50%, `color_mid` from 25% and `color_low` below that.

Rules can read `combat.health_bars` and the `combat.target_` values `name`, `level`,
`health`, `max_health`, `max_exact`, `percent`, `distance` (blocks), `dps` and
`time_to_kill` (seconds). Target values clear when the fight ends.

- `combat.target_changed` gives name, level if shown, max_health and exact.
- `combat.target_low` gives name and percent once below `low_percent` (1–99, default 0 disables).
- `combat.target_killed` gives name, seconds since the first drop and max_health on a death
  event or disappearance at 2% or less. This can be an inferred death and gives no kill credit.

Deferred work includes shortening or hiding vanilla numbers, boss phase splits and
mechanics such as thorn hits (Voidgloom hits already use `slayer.boss_phase`),
twilight markers, and crosshair targeting, which needs look direction. See
[Summons](#summons-632-combatsummons) for summon health and soul warnings.


### Low enough to catch (`combat.catch_ready`)

With a huntaxe or a Pocket Black Hole in hand, mobs below 10% health get an outline: stop hitting and place
the Black Hole. A huntaxe never kills, so without this you keep hitting past the point. Nothing is read,
drawn or played with any other item in hand.

- The outline is hidden by blocks in front and leaves when the mob is caught, dies or heals.
- One soft sound, once per mob, when a mob **you hit** with the tool in hand drops under 10%. Other players'
  hits and mobs already low at first sight only get the outline. A warp starts over.
- Only name tags that show a maximum count, so the share is never a guess. Your own slayer boss and mobs
  spawned by other players are left out. At most 12 outlines.
- It reads health only. **Not every mob has a shard, and a capture is not certain.** We do not filter by known
  shard mobs: the open lists miss some, and a missing outline would look like a fault.

Settings under `combat.catch_ready`: `sound` (on), `range` (16 blocks, 4 to 32), `color`.

The limit is in the lore of all three Black Holes ("Monsters below 10% HP can even get their Shard captured!"),
and the item ids come from live recordings of December 2026 (`VENATOR_GENESIS`, `SILVA_DOMINUS`, `CURSUS_FERAE`,
`APEX_PRAEDATOR`, `NEX_TITANUM`), the small Black Hole's from SkyHanni-REPO. No other mod we studied has this. **Not verified live:** how close a mob must be
to the Black Hole, and whether rounded tags hide the exact moment. Optional playtest step `catch_ready`.

### Shuriken marks

Carry an Extremely Real Shuriken (`FAKE_SHURIKEN`) to see **No shuriken** at a listed
mob’s feet after one second, with the item's picture above a red ✖. The delay gives the server time to load the mark. A trailing
✯ or U+E01A after health or hits turns the mark into a green ✔, even among other icons.
Without the picture (`icon` off, or the item list not loaded yet) it reads **No shuriken** and ✯.
Only that mob’s own line counts. The original line stays visible. There is no sound or card.

Holding a shuriken also shows stars on unlisted mobs. Reminders skip other players’ slayer
bosses and stop immediately when the bag runs out. Existing stars stay for the fight.
A missing star on a later read cannot undo a tag. Two seconds without seeing the mob
forgets it. A warp clears all marks. Dungeons stay quiet.

| Setting under `combat.shuriken.` | Default and effect |
| --- | --- |
| `icon` | On. The shuriken's picture with a tick or cross instead of words. |
| `enabled`, `missing`, `tagged` | All on. Switch the feature, reminders or stars independently. |
| `names` | 23 comma-separated names including Minos Champion, slayer bosses and rare sea creatures. Match the full name ignoring case, allowing one extra word in front and stripping corruption lettering. Diana mob info already covers Minos Inquisitor, Sphinx, Manticore and King Minos. Add them here to opt in. |
| `range` | 24 blocks (4–48). Up to 12 labels, nearest first, hidden by walls. |
| `color_missing`, `color_tagged` | ARGB hex. Invalid entries fall back to red `FFFF5555` and green `FF55FF55` respectively. |

`combat.shurikens` is the carried count, absent at zero. `combat.shuriken_tagged` is true
or false for the nearest listed living mob within 12 blocks, absent without one.
`combat.shuriken_applied` supplies `name` once when a previously unmarked mob gains a star
within 12 blocks. A first sighting with a star is silent. These reads have no sight check
and cannot identify the thrower.

**Not verified yet.** Check the icon and spacing on slayer and ﴾ … ﴿ names, what two
stars mean, whether tags expire, whether a shielded Voidgloom accepts a tag during hits,
and whether the label is readable at the feet of wide mobs. Use the optional Shuriken
marks playtest step.

### Damage numbers (#355, `combat.damage`)

On every SkyBlock island, including dungeons, Kuudra and the Rift, `compact` (on) turns
`1,234,567` into `1.23M` only while drawing. Readers, other mods, recordings and the performance
cap still get the original name. Set `digits` to 2–5 significant digits (default 3). Rounding
carries across k/M/B/T, so 999,950 becomes 1M. Numbers below `min` (default 1,000, range
0–1,000,000) keep their appearance and stay out of merges to protect small numeric holograms.
`crit_style` defaults to `game`, sampling the original digit and comma colours and bold styles
across the shorter number. `plain` uses the first digit's style. Both preserve independent opening and closing
stars and stacked source symbols. The parser accepts grouped integers and compact k/M/B amounts.

Optional `merge` (off pending recordings) groups hits within 0.8 blocks horizontally and one
vertically of the first hit for one second. Only the newest shows the compact sum and count
(e.g. `6k ×3`), with the count in the source or digit colour. With merging on, individual hits
also compact. Groups update every four ticks, so a new hit may appear alone for up to three ticks.

The **Damage** card sits below Target and can be switched in the HUD editor. It counts original
splash ids once within `dps_range` (8 blocks, adjustable from 2 to 32), including small hits.
Nearby players' hits and numeric holograms may count too. This measures nearby splashes across
mobs. Target measures one mob's health drops. The card disappears after five quiet seconds.

**Ability hits.** The game's line `Your Implosion hit 7 enemies for 4,452,817.4 damage.` adds a row for five seconds:
the ability, its damage and mobs, and from the second hit on the average and best of that ability this session. It also shows
the card alone when the mobs stood too far away to count. The totals last over warps and go with a profile switch or
`/sbu tracker reset`. The **Chat filter** can hide the line itself. Values: `combat.ability_hit`, `combat.ability_hit_mobs`,
`combat.ability_hit_damage`, `combat.ability_hit_average` and `combat.ability_hit_best`.
- Rules can read `combat.damage_dps` (sum divided by five, or by elapsed seconds
  while the first hit is one to five seconds old), `combat.damage_hits` and `combat.damage_crit_percent` (at least five hits). Changing
  islands clears this window. `combat.damage_last` is the largest new hit in the latest read.
- `combat.damage_biggest` and `combat.damage_session` give the session high and total.
  `combat.damage_best` stores the profile high, including hits seen before profile identification.
- `combat.damage_big_hit` supplies `amount` and `crit` at or above `big_hit` (0 disables it by
  default, maximum one trillion). The `combat.damage_best` trigger supplies `amount` and
  `previous` only when a live hit beats an existing profile record.

`hide` (never by default) takes the numbers away in boss fights (within 12 blocks of your own Slayer boss,
Ashfang or any Minos Inquisitor, King Minos, Manticore or Sphinx, whose health everybody around reads) or always. The card keeps counting.

Outside #355 are per-mob attribution and lootshare thresholds,
healing numbers, rewriting other tags including #347 health text, and textured world bars.

### Best hit moment (`combat.best_hit`)

A hit that beats the best of this profile lands large beside the crosshair, with "Your best hit" under it, for under three
seconds and at most twice a minute; the record itself (`combat.damage_best`) always counts. The first hit of a profile beats
nothing and stays quiet. It never covers the crosshair, waits behind menus, makes no sound and stands still with Reduce motion.
`combat.best_hit.look` is `heavy` in Overhaul and Lite, `off` in Vanilla. **Whose hit it is, the game does not say:** as on the Damage card, a number that first
shows within `dps_range` blocks counts, so a teammate's hit on the same mob can be taken for yours. A smaller range makes that
rarer. The counting is one shared reading (`HitReading`), so this works with `combat.damage` off and the other way round.

### Mob type names (#588, `combat.mob_types`)

**Off by default since 2026-12-30** (Marc: "Just leave it to the default hypixel symbols not the words"): names keep Hypixel's symbols
until **Write the type above mobs** (`tags`) is on. The Types card and the values work either way.

With it on, a Graveyard Zombie's tag reads `[Lv1] Undead Graveyard Zombie 100/100❤` even without the
SkyBlock resource pack. Only the drawn text changes. The entity and every reader keep the
original name and icons. Each word inherits its icon's colour and bold weight. You can keep
the glyph directly before the word, choose short names or override individual colours.

If a tag would exceed 64 characters or 16 styled spans, the display tries short names, then
short names without icons, then the original tag. The name and health are never cut. Unknown
glyphs stay visible. Corrupted tags stay unchanged to preserve obfuscation. Dungeons are quiet
by default because only one new text can show on a tag.

The hidden **Types** card, headed by the mob's name, sits below Target. It follows the nearest match for the health
tracker's target name and level, falling back to the nearest typed mob within range. Each
row gives an enchant or tool when known.

Rules can read `combat.target_types` (`Undead, Skeletal`), `combat.target_type_ids`
(`undead,skeletal`) and `combat.target_enchant` (`Smite` here). `combat.mob_types_unknown`
collects up to 32 sorted code points such as `U+E08A` until the profile changes.
`combat.mob_types_bad_colors` counts ignored colour entries.

| Glyph / alias | ID | Long | Short | Enchant or tool | Evidence |
| --- | --- | --- | --- | --- | --- |
| `\uE070` | `airborne` | Airborne | Air | Gravity | order |
| `\uE071` | `animal` | Animal | Ani | — | order |
| `\uE072` / `⚓` | `aquatic` | Aquatic | Aqua | Impaling | order |
| `\uE073` / `♃` | `arcane` | Arcane | Arc | — | order |
| `\uE074` | `arthropod` | Arthropod | Arth | Bane of Arthropods | order |
| `\uE075` | `construct` | Construct | Cons | — | order |
| `\uE076` | `cubic` | Cubic | Cube | Cubism | order |
| `\uE077` | `elusive` | Elusive | Elus | — | order |
| `\uE078` | `ender` | Ender | End | Ender Slayer | order |
| `\uE079` | `frozen` | Frozen | Froz | — | order |
| `\uE07A` | `glacial` | Glacial | Glac | Needs a pickaxe or drill | order |
| `\uE07B` | `humanoid` | Humanoid | Hum | — | order |
| `\uE07C` | `infernal` | Infernal | Inf | Smoldering | order |
| `\uE07D` | `magmatic` | Magmatic | Mag | — | order |
| `\uE07E` / `✿` | `mythological` | Mythological | Myth | — | anchored (SBO) |
| `\uE07F` / `\uE018` | `pest` | Pest | Pest | Needs a vacuum | anchored (SkyHanni) |
| `\uE080` | `shielded` | Shielded | Shld | — | order |
| `\uE081` | `skeletal` | Skeletal | Skel | Smite | order |
| `\uE082` | `spooky` | Spooky | Spky | — | order |
| `\uE083` | `subterranean` | Subterranean | Sub | — | order |
| `\uE084` | `undead` | Undead | Und | Smite | anchored (Skyblocker and SkyHanni) |
| `\uE085` | `wither` | Wither | Wthr | Smite | order |
| `\uE086` | `woodland` | Woodland | Wood | Woodsplitter · axe | order |
| `\uE087` | `critter` | Critter | Crit | — | order, and critter tags on the Safari |
| `\uE088` | `timid` | Timid | Tim | — | order |

Name tags in our recordings of December 2026 show twelve of the icons on mobs of that type: Airborne, Animal, Aquatic, Arcane, Arthropod,
Construct, Elusive, Ender, Humanoid, Skeletal, Undead and Wither. The list of another mod (Devonian, GPL-3.0: compared only, nothing taken)
has all 25 in the same order.

#### Settings

Under `combat.mob_types.`, `enabled` and `values` start on, `tags` off. Turn off `values` to release
this feature's mob reads. `range` defaults to 8 blocks (2–32). Set `names` to `long` (default)
or `short`. Both `keep_icon` and `dungeons` start off. Leave `colors` empty for game colours
or enter e.g. `undead=55FF55, ender=AA00AA` (RRGGBB or AARRGGBB, alpha ignored).

#### Not verified yet

Use `/sbu record` for playtest step `mob_types` in the Graveyard, Spider's Den, The End,
Crimson Isle, Dwarven Mines, Glacite areas and Galatea. Include a sea creature, a Garden pest
and a Jerry. Match each code point and colour to its mob to check the remaining order
rows. Look for legacy ⚓, ♃, ✿ and the unmapped ☃. Check alignment and
readability with and without the pack. Check whether corrupted mobs carry icons and stay
unchanged. Include Diana, Rift and Kuudra tags.

#### Not done yet

Corrupted tags need an obfuscated flag on `NameTagText.Span`. Dungeon rewriting is opt-in
because Livid and starred tags have their own readers. World and dungeon features are unchanged.
This covers name tags only. Chat, sidebar, menus (including bestiary), tab list, hover legends
(name tags have no hover), type filters and type-based highlights are outside this feature.
Adding types to `combat.mob_highlight` would be separate work.

### New mob types (#1573, `combat.new_mob_types`)

Ike in the Spider's Den pays once for each of 25 mob types ([first-day.md](game/guides/first-day.md), part 3). The reward has to be claimed in
`/mobtypes`, and nothing in the game says at a mob that it is a new one.

- **The list is remembered** per profile once `/mobtypes` was open and believed: which types are open and which wait to be claimed. Before that nothing shows.
- **Believed** means that something proven agrees with it, once per profile: the number of types in SkyBlock Leveling (Ways to Level Up, Slaying, *Collect Mob Types*)
  fits the icons that are not gray and does not fit the gray ones, or a coloured icon says that it was collected. A list read before SkyBlock Leveling waits for it,
  and the menu then has one line beside it: *Open Ways to Level Up once*.
- **Beside the menu:** *Easiest next*, up to six open types with the easiest mob and where it is. First what the player can surely reach (the Hub, and islands
  that ask only for the Combat level they have), then places that ask for something we do not read (the Barn, Fishing V, the Dwarven Mines, the Garden,
  Galatea, rare goblins), then what needs a higher Combat level (level from the tab list or Your Skills), and event mobs last. Places are in `TypeSpot.java`.
- **On mobs:** `Undead (new)` in the name tag, written by [Mob type names](#mob-type-names-588-combatmob_types), so it needs **Write the type above mobs** there, which starts off. It goes with the first kill.
- **After your kill** of an open type one line: `New mob type: Undead · claim it with /mobtypes`. After a run or boss fight it comes on the card with the others.
- **To claim:** a row in [Waiting for you](everyday.md#waiting-for-you-everydaywaiting), or one line per game start on your island, in the Hub or the Spider's Den.
- **Ike himself** is named once, in chat, when SkyBlock Leveling shows 0 XP for Collect Mob Types and he has not taken you on: only from
  Combat I to XIV, as far as the tab list or Your Skills showed your level, and never on the Alpha network.
- **Finished:** with nothing open or waiting it is silent.

Settings: `marks` (on) and `reminder` (on, both reminders). Values: `combat.mob_types_open` (ids, absent with the marks off) and
`combat.mob_types_waiting`. No amounts are named: 1,000 Combat XP and 1,000 coins stand on one wiki page only. The 1 SkyBlock XP is in our recording.

**Not proven:** the text of `/mobtypes`. No recording and no mod has it. We expect a title with "Mob Types", 25 icons named after the types, gray dye
for an open one and "Click to claim" on a waiting one, from the wiki's picture of the menu. With other text nothing is read. A list is also refused when it leaves
less room than the types SkyBlock Leveling counts, or shows all 25 open to a player of SkyBlock Level 15. Should gray dye mean claimed, the count
does not fit and the feature stays silent: a player with 5 claimed would otherwise see those 5 marked as new. So a player who never opens Ways to Level Up
gets nothing from this feature, and one whose 12 or 13 types fit both ways round waits for the next claim. What is left: a count read long ago that by
chance equals the number of coloured icons, and a waiting type without the words "Click to claim", which then counts as open until it is claimed.
Whether a kill from before the first talk counts is not known, nor whether SkyBlock Leveling counts a type from the kill or from the claim (both fit).
Should it count from the kill, the number to claim is cut down to 0 and the reminder to claim never comes (`TypeBook.waiting`): silence, no wrong claim.
Playtest step `new_mob_types`.

## Player tags (`combat.player_tags`)

**Outline party members** works even with an empty tag list. It starts off. Outside Dungeons,
visible real players with a matching roster UUID get an outline in aqua, green, gold, red or
white. A tagged member gets one outline in their saved colour. The combined limit is 30
outlines and walls hide them. Dungeon teammate outlines stay under Dungeon settings.

Turn on `combat.player_tags.enabled` (off by default) and use `/sbu tag Friend carry, owes 2m`.
Your note follows Friend’s existing nameplate wherever vanilla draws it. If Hypixel hides
that nameplate, the note disappears too. A colour-only tag shows ✦. A long nameplate
leaves less room for the note, which shortens with … or disappears if the mark cannot fit.
The note also stands behind the name in the tab list (`tab`, on), in our list and in the game's own,
and ✦ behind the name in chat with the note on hover (`chat`, on). Both only draw: nothing reads
or sends the changed text, and Streamer mode's hidden names get no mark.

| Command | Effect |
| --- | --- |
| `/sbu tag` or `/sbu tag list` | List tags, or show an example when there are none |
| `/sbu tag edit` | Open the [editor](ui-toolkit.md#editor-for-the-players-own-lists) to add, change and delete tags, also **Edit** at **Your tags** in the settings |
| `/sbu tag Friend` | Look up one tag |
| `/sbu tag Friend <note>` | Add or replace a note, keeping its colour |
| `/sbu tag Friend color aqua` | Pick a chat color, also accepts `colour` |
| `/sbu tag Friend off` | Remove one tag |
| `/sbu tag * off` | Remove all tags |
| `/sbu tag export` | Copy all tags |
| `/sbu tag import` | Add tags from the clipboard: an export, `Name note` lines, or names alone with commas or line breaks. Nothing you have is removed, and a list never moves a tag to another account |

The command completes names from your tags and the tab list, then the actions and colours for a tag.

The local `entries` setting holds up to 100 tags. Notes allow 24 characters without § codes.
New tags default to yellow. The command reserves `list`, `edit`, `import` and `export`, so tag a player of that name
in the editor. Exact names ignore case until a real player is seen. The saved UUID then takes
priority, follows renames silently and prevents another account inheriting a nameplate tag.

- `highlight` defaults on. Outlines use each tag’s colour and never draw through walls.
- `lobby_alert` defaults off. The first player list in each lobby is silent. Later arrivals
  get one local line per name with the note on hover and fire `combat.player_tag_lobby`
  with `name`. Tab rows give names only. A known conflicting player-list UUID suppresses the line.
- `leave_alert` defaults off and tells when a tagged player leaves. Changing lobby yourself says nothing.
- `combat.player_tags_count` counts saved tags. `combat.player_tags_nearby` and
  `combat.player_tags_names` cover up to 30 visible tagged bodies, nearest first. Empty values
  disappear. Try `/sbu widget add Tagged {combat.player_tags_names}`.

**Cost.** An empty book releases player capture and rewriting. Settings edits rebuild the
indexes. Cached nameplates use profile lookups on a cache miss. Body reads batch UUID changes
into one save. Lobby checks reuse parsed rows and skip unchanged tab snapshots.
Recordings with player bodies include names and UUIDs. Scrub them before sharing.

**Not verified yet.** Check team prefixes and suffixes reach vanilla player nameplates in the
Hub, on private islands and in dungeons. Check sneaking, v4 UUIDs and list membership for
real players, nicked players and Hub NPCs. Inspect 24 characters beside rank colours and
levels. Record tab emblems, ♲, Ⓑ and dungeon classes. Check compatibility with Skyblocker
and SkyHanni together.

**Not in this run.** An extra line, self tags and entity tints.

## Carries (`combat.carry`)

Counts what you carry other players through: Slayer bosses, dungeon floors and Kuudra tiers, per customer. Off by
default (Marc, 2026-12-28). **It sends nothing**: no message, no advert, no price text, and no Share key line. Hypixel's
rules list boosting as disallowed ([rules](research/hypixel-rules.md)), so whether to carry is the player's own call.

| Command | Effect |
| --- | --- |
| `/sbu carry` or `list` | Your customers, what is done, paid and still to pay |
| `/sbu carry add Steve eman4 5 1.2m` | Five Voidgloom IV for 1.2M each. Without a price it only counts. Again adds to the order |
| `/sbu carry done Steve eman4 [amount]` | Count by hand, `-1` takes one back |
| `/sbu carry paid Steve 3m` | Note coins, `-1m` takes them off |
| `/sbu carry price Steve eman4 1m` | The price of one, afterwards |
| `/sbu carry remove Steve [eman4]` | Take a customer or one order away |
| `/sbu carry undo` | Take back one of the last ten changes, also a counted one, until the game closes |
| `/sbu carry clear done` | Take away who is finished and paid |
| `/sbu carry clear confirm` | Delete everything for good |

Carries: `rev1` to `rev5`, `tara1-5`, `sven1-5`, `eman1-4`, `blaze1-4`, `vamp1-5`, `f1-7`, `m1-7`, `k1-5`. Up to 20
customers with 6 orders each, kept per profile over restarts.

- **Slayers** count when a boss with the customer's name under it dies near you, once per boss, and only the tier in its
  name tag. A tag without a tier counts nothing. Tier V Tarantula counts at the Conjoined Brood, not at the Broodfather.
  A Packmaster Soul counts about five seconds after its death, as it hides in wolves during the fight. A boss that dies
  out of sight is not counted: use `done`.
- **Dungeons and Kuudra** count after a win for each customer who was in the run in its last two minutes. They come from
  Dungeon stats and from Kuudra splits or Kuudra records, which have to be on.
- **Trades** with a customer add the coins you get and take off those you give (`payments`, on).
- A small line says each count (`lines`, on). A finished order gets a line in your own chat and a sound.
- **The card** comes with a customer's boss, a count, a payment or a command, and leaves by itself.

**The names are other people's.** They are saved in the profile's tracker file on your PC and nowhere else. A pack, a style
code or a shared widget never holds them, and no value or event does: `carry.open` (orders not finished), `carry.left`
(carries left), `carry.counted` (`type`, `done`, `wanted`) and `carry.finished` (`type`, `wanted`) are numbers and kinds.
Discord status refuses values that begin with `carry.`. A removed name leaves the file and its backup at once; undo keeps it in
memory until the game closes, `clear confirm` does not. In Streamer mode the card, lines and answers say Customer 1, and
`#1` works in the commands in place of the name.

**Not verified yet:** the whole feature live, above all the line for coins you give (`chat.carry.coins_given`) and whether the
Packmaster Soul's end reads as one death. **Not in this run:** an outline on a customer's boss.

## For developers

- #373 · While a block watch is active, `EntityCapture` checks live Giants within 128
  blocks before filtering invisible or distant mobs. `BlockScan.held` emits one watched
  `carried_block` at the feet, main hand first. No fact format change. During build the
  chest watch closes, so the fallback for missed ballista announcements needs another
  chest watcher or a replay supplying carried chests.

- `NameTagText.add` registers an owned client-thread display rewriter. Hiding wins, then the first text edit. Call
  `Handle.refresh()` when decisions change. `/sbu status` reports missing or failed hooks,
  which leave vanilla text intact. No entity changes or server traffic.

Hold `Mobs.need()` and subscribe with `Mobs.watchBlocks(Set.of("minecraft:beacon"))` only for
the fight. Close the subscription when the boss leaves. Requests share reference counts.
The next four-tick read supplies the baseline. `blocks()` is nearest first. Polling checks loaded
blocks within 12 on each axis (at most 15,625 reads), unnamed stand helmets and Enderman hands
independently. Each failed path logs once and stops for the session. Check `blocksAvailable()`
before inferring disappearance from missing placed blocks. No packet hook is involved.

Hold `Mobs.need()` and subscribe with `Mobs.watchBodies(Set.of("minecraft:shulker"))`.
Requests are reference-counted. Close yours when finished. While `bodiesAvailable()` is true,
`bodies()` gives the watched living bodies nearest first, with vanilla type id and variant
(shulker dye colour or empty). Invisible entities and armour stands are never reported.

- #287 · `AreaBosses` feeds keyed tab and chat matches and a 20-tick clock into the per-server `BossClock`. No particles, coordinates, mob tracking or warp commands.
- #294 shares the catalog and keyed catch dispatcher. `RareCreatures` relinks missing IDs within two blocks and one second, treats health below 2% as a kill, and drops unseen creatures after five continuous seconds within 20 blocks. Island, server and profile changes clear all tracks and claims.

- `MinibossRoster` maps `slayer.boss` to cumulative tier lists. Only a nonempty roster requests `Mobs.need()`.
- While a feature holds `Mobs.need()`, read `nameTags()`, `heads()` and `player()` together on
  `MobsUpdated`. The event carries `self()` for matching ownership.

- Both modules use `api` only and are tested through `ReplayHarness` (`CombatTest`, `FishingTest`).
- The slayer quest is read from the sidebar: the line `Slayer Quest`, then `<Boss> <tier>`, then the
  progress line (brackets removed). The average time counts only kills whose quest start was seen.
- `CommandKeys` lives in `platform` because it sends the command through Minecraft
  (`player.connection.sendCommand`).

- **Mobs** (`api.world.Mobs`, `ENT`): call `context.own(mobs.need())`; `platform` then reads the
  entities near the player every 4 ticks (48 blocks) into an `entities` fact, which
  `domain/world/MobReader` turns into `Mob` records (see [game-state.md](game-state.md#mobs-name-tags)).
  Invisible bodies are never read.
- **World shapes** (`api.world.WorldShapes`, `WORLD`): a closed set (`Outline`, `Line`, `Beam`,
  `Label`), added as a group whose handle can replace them (`set`) or remove them (`close`).
  `platform/world/WorldShapeRenderer` draws them with Minecraft 26.4's own **gizmos**
  (`Gizmos.cuboid`, `line`, `billboardText`) from Fabric's `LevelRenderEvents.BEFORE_GIZMOS`, so no
  custom render pipeline has to follow Minecraft's renderer changes. Shapes that follow a mob must
  not use `throughWalls` (Hypixel rules). At most 2,000 shapes a frame.
  With an Iris shader pack in use, marks that show through walls need the game's second way of drawing them, against a
  depth of their own: `platform/world/ThroughWalls` asks for it. If Iris cannot be asked, walls hide those marks while the
  pack is on, and `/sbu status` says so.
- **Waypoints** (`api.world.Waypoints`): stored per island by `core/world/WaypointStore`.
- The client game test draws a test waypoint and takes `sbu-gametest-world-shapes.png`.

## Rift time (#274)

`world.rift_time` adds a Rift card on island `rift`. Time is compared with the highest reading
this visit or the saved profile maximum, whichever is larger. Fire `world.rift_reset` after
changing gear to clear the `world_rift` tracker label `max` and start again from the current reading.

Under `world.rift_time`, `thresholds` accepts comma-separated positive seconds (default and
fallback `60, 20`, #1118). Each downward crossing fires a rule trigger, including on low
entry. Only the lowest crossed threshold alerts. The last one is a banner with a warning sound,
the ones before are a small line without a sound. Recover 10 seconds above a threshold to arm it again. The card turns warning at the
highest threshold and danger at the second lowest. All four switches default on. `title` and
`sound` control alerts independently, `changes` shows jumps for four seconds and `real_time`
shows real time during slow drain when the difference reaches ten seconds.

- Values under `world.rift_` include `seconds`, `max_seconds`, `percent` (0–100), `rate`
  (Rift seconds per real second), `state`, `real_seconds`, signed `last_change`,
  `gained_session` and `lost_session` (positive totals). Drain starts at 1 until four seconds
  of readings, then uses up to twelve seconds, correcting for jumps of at least two seconds
  beyond expected drain. Rates below 0.25 mean `paused`, below 0.75 otherwise mean `slow`,
  and higher rates mean `draining`. Five seconds of silence means `stale`. Both paused and
  stale keep the last time and omit the real estimate.
- Triggers under `world.rift_` are `warning` (seconds, threshold, real_seconds when known),
  `change` (signed seconds, left), `paused`, `resumed` and `collapsing` (final chat warning
  once per visit).

**What a zone needs (`gates`, on).** Some zones let nobody in below some Rift Time. Two moments are worth a word:

- You ask for a way (`/sbu area`, `/sbu line`, a click in the Rift Guide) and it leads through such a zone's entrance: one chat line, for example
  `Village Plaza needs about 8:00 · about 7:40 left when you get there`. The walk is counted at sprinting speed and at the speed the time
  really runs. Without a known way only the zone you asked for itself is checked, by the straight line.
- You walk up to a zone this profile has been in before, with too little time: one small line for each zone and visit, within 30 blocks
  and only while you come closer. Zones you never entered stay silent, and so do those you have passed on this visit.

The times are from the wikis, not observed: Black Lagoon 4:00, West Village 3:00, Mirrorverse 3:00 (Fandom still has the older 3:30), Village Plaza 8:00,
Living Cave 5:00, Mountaintop 9:00. Correct them in `gate_times`. The Colosseum has none: its 15:00 stands in one source only and equals
what the zones before it add up to. Not known: whether the time is only needed or also taken, and whether it is asked for once
for each visit, as we assume. No other mod has this.

**Live checks.** Skyblocker reads both time glyphs. Record feature activation on `rift`, the exact glyph (U+E020 or ф), spacing,
`Left`, times over an hour, paused visibility and grey text, Gunther's race, the collapse line,
and actual drain in the Colosseum, upper Wizard Tower, Rift Gallery and Mirrorverse.

## Temporal Pillar (`world.rift_pillar`)

The big enderman of the Rift takes all your Rift Time. While one is in sight, every guide line of the mod keeps 8 blocks away from it
(experimental `WalkedPaths.dangers`, for all trails at once), and for ten seconds after it was last seen. Where no way around is known
there is no line, and marks stay. Coming within 10 blocks shows one small line; each pillar is named once.
`avoid` and `warn` turn off either half.

SkyHanni switches path nodes within 7 blocks off and reroutes every second, for its own path finder only, and does not warn. Ours looks for a new
way only when the pillar has moved a block. This does not make a way safe: a pillar out of sight is not known.
**Live check:** that the name tag reads `Temporal Pillar`, and from how far it takes the time.

## Ubik's Cube (`world.rift_ubik`)

Opening Split or Steal in the Rift starts a two-hour estimate if no timer is running.
The server's wait message replaces it with the exact duration. The Rift card shows
`~` for estimates and a green Ready when the wait ends. No row appears until this
profile has opened the menu or received a wait message.

The `world_ubik` tracker saves `ready_at` in epoch milliseconds, `exact` and `announced`.
One quiet line can appear outside the Rift too. Dungeon and Kuudra runs suppress it.
Coming back more than two minutes late silently marks the cycle announced.

**Needs recording.** Check whether the timer starts on opening or finishing, whether
the wait message is a single chat line, and the split, steal and Motes results.
We leave the menu alone and do not estimate profit.

## Hoppity calls and Rabbit the Fish

**Hoppity calls** (`world.hoppity_call`) gives one small line when Hoppity rings to sell a rabbit.
A ring by itself can be an outgoing call. Only his header starts the timer, even outside Spring.
Pickup ends it. After seven seconds (adjustable from 3 to 20) a rule can react to a missed call.
Changing island, server or profile cancels it silently. The optional banner and ping start off.
The [confirmation prompt](everyday.md#confirmation-prompts-422) shares the ping and handles pickup.

**Rabbit the Fish** (`world.hoppity_fish`) checks every update to a meal egg, including late rewards.
While the fish is inside, its slot glows gold, the factory button glows dim red and a reminder
sits beside the menu. Slot 22 is excluded as a fish source. Taking the fish clears the reminder.
With `hold` (on) the first close or factory click waits and says so in chat; the second within three seconds goes
through. The server can always close the egg. Leaving the fish anyway gives one small line.
The optional ping sounds once per egg. Both features start on and keep no saved state.
See [rule values and triggers](customization.md#hoppity-egg-rules).

## Hoppity eggs (`world.hoppity_eggs`)

**Egg jingle** keeps the game sound by default. Mute stops nearby meal notes. Soft
plays the same notes locally at one fifth volume and keeps their pitch. Both apply
through two seconds after the menu closes.

**Mythic Rabbit reminder** starts off because the current chocolate bonus still needs
confirmation. First show the Mythic Rabbit in Pets or summon it with its rarity visible.
During the Hunt, use an Egglocator with another pet summoned to see “Mythic Rabbit is
not out”. The line needs a live pet reading and a known server. It appears once per
server per game, with at least ten minutes between reminders across warps.

Safe, on by default. The Spring Hunt lasts 93 SkyBlock days. At 07:00, 14:00 and 21:00
the game spawns Breakfast, Lunch and Dinner on odd days, Brunch, Déjeuner and Supper on even
days. Each meal returns after 40 real minutes. Its final egg lasts until the Hunt ends.

The card appears anywhere on SkyBlock once a meal is known ready. A spawn announcement confirms
one meal. A find or repeat click confirms collection, and an empty Egglocator reply clears all six.
After that first collection evidence, later scheduled spawns count as ready. The profile remembers
finds and warnings across warps and restarts. Details show unknown meals as **not seen**, the next spawns,
Hunt end, Hitman coverage and found places per island (`hub · 3/18 found`). A server rejection suspends the clock for this session.

A ready egg about to be replaced gets one small line per cycle after the first ten seconds.
Open Hitman slots suppress it, and so do slots [worked out as full](prices.md#hitman-slots-after-the-last-look): one line said so already.
In a dungeon run, Kuudra or a slayer boss fight neither this line nor `all_out` comes, also not afterwards; the trigger does. Missing slot data gives no assurance of cover. The last spawn
of each meal has no replacement warning. Set `card`, `warn` (off), `warn_minutes` (3, range 1–15)
and `warn_sound` (off). `all_out` (off) adds one line when the last of the six eggs has come out.

**Missed eggs.** The profile keeps what became of each egg of this Hunt: found, missed, or not sure. Sure means that the game ran on this
profile from the spawn to the replacement without a find. A gap of over 90 seconds, a login or another profile in between leaves it at not sure;
a warp does not. The Hitman uses them (`api.skyblock.MissedEggs`). The card adds `Hitman · full since 20:40` once he is.

**Egglocator** (`locator`, on). During the Hunt, a use marks the one place it points at instead of all egg places: `Egg · Castle`
with a beam and the distance, and a line along known ground (rank `SEARCH`). The first six particles are enough when they are exact.
We fit a cubic to them and work out where the curve ends, with the launch of Diana's spade (4 blocks ahead, 3 up).

- A listed or learned place within five blocks of that end is the answer. While the fit is loose, places up to 15 blocks away count
  and the mark says `Egg?`. Two places that fit about equally are both marked, the second as `Or here`; after five seconds at the
  first the line goes to the second. No known place near a clear end gives `Egg near here` at the end itself.
- `found before` is added for a place this profile already found an egg at.
- The mark goes when an egg is collected there, when you see that no egg is there, when you were there for a second and left, when an egg that may have been this one is
  replaced, when no eggs are left, on a warp, and after ten minutes. Collecting another egg on the way keeps a sure mark.
- A trail that says nothing gives one small line, `Egglocator trail unclear: use it again`. A use without a trail (cooldown) says nothing.
- Repeated positions, jumps over three blocks and particles at a bobber are left out, and a click during the flight does not cut it.

Particle, count 1, speed 0 and the five seconds are from SkyHanni's `HoppityEggLocator.kt`. Never recorded by us, so the launch
geometry and the start of the trail within five blocks of the eyes need a live check (playtest `hoppity_locator`).

**No egg there (#1650).** A mark, a shared egg and the line to it go as soon as the player has looked at the place and saw no egg: three
looks, 0.6 seconds in all, from within 44 blocks with nothing solid in between (`EggLooks`, `VisibleBlocks.figureInSight`). Going there is not
needed. The place an egg was taken from goes with the egg, and so does the grey "Found here before".

- Only a look tells. A place behind a wall keeps its mark whether or not an egg stands there, and never comes back because of one.
- Any head stand within 1.5 blocks of the place keeps the mark, also with a skin we do not know. For a place known roughly it is an egg skin within 7 blocks. An
  egg of a meal this profile already found counts as none.
- The next egg of any meal can be anywhere, so it opens the cleared places again. A taken egg stays cleared until its own meal is
  replaced. A cleared place where the player does see an egg gets its mark back. A warp or another profile starts anew.
- The Egglocator then picks among the places that are left. If its trail still ends within five blocks of an empty one, nothing is marked and one line says
  `Egglocator points where you saw no egg`. A share for an empty place is ignored.
- Heads are read only while a place to look at is within 44 blocks.
- Measured in Marc's capture of 2026-12-30 (Dwarven Mines, four eggs): each stand is 0.5, -1.45, 0.5 from the corner of a listed block, the
  three skins are right, the client knew the stands from 85 to 107 blocks on, and had them within 0.4 seconds after a warp. Not recorded yet: whether a stand stays after the egg is taken.

**Built-in places.** `data/world/hoppity_eggs.csv` holds 228 places on 15 islands (15 each, 18 in the Hub)
from SkyHanni-REPO (MIT, commit `cf1cf3a7`, notice beside the file, rebuilt with `tools/world/build_places.py`). They are places where an egg may be: nothing on the
mark, card or list says which one holds an egg now, and a place you have not found an egg at
never counts as found. Outside the Hunt nothing shows. The names are Hypixel's own internal ones.

**Places left on Fast Travel.** During the Hunt each island on the Fast Travel menu shows a small number: how many of its
15 different egg places are left for that island's rabbit. A finished island and one we know nothing about show none. Hover
for the count. Hoppity's Collection says how many the server counts, so eggs from before this mod count too: open its pages
once per profile. Places visited since then are added, marked `~` because the server may have known them already, and only
a real count of 15 finishes an island. `warp_count` turns it off. Not checked live: the collection's lines (SkyHanni).

On eligible islands a find or repeat opens a two-second capture. A single matching nearby
head gives its block plus two up. Otherwise the rounded player position is approximate.
An exact observation within three blocks replaces the known place, a built-in one too. An
approximate one within six blocks of a known place marks that place. Your own finds are saved in
`learned` and shared locally across profiles; built-in places are not copied there, so a later
correction reaches you. Visits belong to one profile. While hunting a ready egg, unseen spots get
a depth-tested outline and `Egg spot · <name>`. Visited spots get only “Found here before” within eight blocks. Rule 3 applies throughout.
No live stand becomes a marker. A chat share within 400 blocks can supply one guide destination
for two minutes or until collection. Nothing is sent or clicked.

Set `locator`, `markers`, `marker_range` (48, range 16–128), `mark` (outline, [marks](marks.md)), `shared`, `islands`,
`textures`, `spots_per_island` (15) and [`learned`](game-state.md#hoppity-eggs).
[Rule values and triggers](customization.md#hoppity-egg-rules) cover meal timers, progress,
spawns, finds, replacement warnings and new locations.

**Not verified yet.** Record the plain chat lines and prefixes, both Déjeune spellings, Skyblocker
shares, the stand’s visibility, name, hash and offset before and after a repeat, the island list
and place counts, day parity and reset hours, a Hitman catch and its chat, and the off-season
rejection. No built-in place was checked by us. 223 of the 228 lie within five blocks of a `hoppity` node of the same project's
island graphs; the Park's Race and Nyko, the Farming Islands' Oasis (on top of the Desert Mountain) and
the Crimson Isle's Forgotten skull have no node, and its Colosseum is 13 blocks from one.


## Fairy Souls (world.fairy_souls)

On by default, SAFE and local. It works on the 17 islands of the bundled list and stays silent elsewhere.

**The list** is `features/world/src/main/resources/data/world/fairy_souls.json`: 278 places, 276 as they are in
[NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) `constants/fairy_souls.json`, commit
d4765041f8a1c2bc9b0e817265a3ba722a6cd00b (MIT, notice in `fairy_souls.LICENSE.txt` beside it; allowed by Marc on
2026-12-24, [decisions.md](decisions.md)). To take a newer one, run
`python tools/fairysouls/build_fairy_souls.py NEU_CHECKOUT` on a local checkout: it checks the licence and that the file
equals its commit, sorts the positions, writes one line per island and refuses unknown keys.
**Two places are ours**, from [our guide](game/guides/fairy-souls.md): the last soul of The Park (-475 100 -65, moved on the wiki
on 2026-12-18; NEU still has -479 107 -60) and the one in the Rift (253 123 90, there only after [YEET FAIRY] in the
Fairylosophy Tower). `OURS` in the script holds them, and it stops when NEU takes one over. Neither is checked live.

**It is not complete.** The same file counts 295 souls in all, so 17 have no place on the list and the card's details
say "17 not on our list". By [our guide](game/guides/fairy-souls.md) those are 8 in dungeon rooms, 5 from fishing, 2 from Garden
visitors, and one each in a Fairy Mineshaft and a Placeable Fairy Soul.

**Compared on 2026-12-24** with the `fairy_soul` nodes of SkyHanni-REPO's `constants/island_graphs` (MIT, commit cf1cf3a7,
also 277) and the wiki positions in our guide. Nothing was taken from either:

- Same number on every island, with Glacite Tunnels (3) and Dwarven Mines (12) as one island here. 276 of the 277 lie
  within 4.3 blocks of each other: the graph's nodes are where you stand, NEU's the soul itself.
- The Park: NEU has -479 107 -60, the graph a node 9.4 blocks away at -475 101 -66. The wiki agreed with NEU until
  2026-12-18 and has the graph's place since, so ours does too.
- Our guide's wiki table is older in six places: Hub 25, 31, 40, 41 and 43, and the Moonglade Marsh soul added in 0.28, which it
  lacks. Both mods agree on the newer places, so the list has those.

**Quiet until you look for souls.** Walking through the Hub draws nothing. A first find shows the card only,
since it may be chance. Opening the Fairy Souls Guide, importing or a second find within 30 minutes starts the marks and
the line. They last across warps, until 30 minutes after the last find or look at the guide. Turn `hunting_only`
off to see them always.

**A Hideyho search goes first.** While one runs on the [Safari](foraging.md#critter-safari-foragingsafari), marks and line of the souls are hidden, also with `hunting_only`
off. They come back by themselves when it ends. The card stays, without the metres.

**A hunt goes before commissions, Park quests and a gem to farm,** and gives way to the [guides above it](#one-line-at-a-time), such as `/sbu area`. With `hunting_only` off and no hunt every other guide goes first. While the souls wait they draw no line. Marks and card stay
and show the nearest soul.

Small outlines and distance labels mark the nearest missing souls. The line starts at your
feet and visits the souls in a [round by walking distance](#which-place-a-guide-leads-to). Where no way is known it takes the closest
first and shortens the remaining order in one pass. To the first soul it follows
[known ground](#walked-paths-worldwalked_paths) around walls, and [holds that soul](#which-place-a-guide-leads-to) on the way. Where no way is known, and between later souls
(`route_length` above 1), it is straight. When you stood at a place (5 blocks) and walked on (15 blocks) without a find, the line leaves it for last, so
a wrong position never holds you up. Its mark stays. Without a known way, a find or 24 blocks from the start give a new order. The card
hides on a completed island and shares its place with Enigma Souls.
The card shows this island, the next soul and the overall count. Hold HUD details for the four other islands with the most souls left and
how many earlier finds still lack a location. Where the Guide counts more souls on an island than the list holds, the card says so ("2 here not on our list"),
and a new soul more than 10 blocks from every listed place raises that island's count at once. Where the list already has as many
as the Guide, such a soul came from fishing or a visitor, so only the tab list's overall count moves. A completed Guide entry clears the whole island. A partial count leaves uncertain
locations visible. A repeat click can confirm a location silently.

In the Fairy Souls Guide menu each place with missing souls carries their number (`guide_marks`, on), Miscellaneous too; a finished
one stays plain.

**Souls ready for Tia.** Found souls pay only once Tia in the Hub has them: 10 SkyBlock XP for five, and a backpack slot at 17 steps up to 220 souls
([table](game/guides/fairy-souls.md#tias-exchanges)). With five or more waiting, the card says **Ready for Tia: 7 souls** and what they give, for example
"+10 SkyBlock XP · next backpack slot at 65", also on a finished island while you collect. The same line stands on the Hub in the Fairy Souls Guide and on the
Fairy Souls task in Ways to Level Up. Found is the sum of the Guide, Miscellaneous included; handed in is the XP of that task. So both menus must
have been open once on the profile, and until then it says nothing. An exchange counts at once through "+10 SkyBlock XP (Fairy Souls)" in the action bar; that
reason is not recorded live, and the next look at the task corrects it.

Settings start with `world.fairy_souls.`. Defaults are `hunting_only`, `markers` and
`route` on, `show_found` and `find_line` off, `max_markers` 3 (1–40), `route_length` 1 (1–10) and
`through_walls_range` 48 blocks (0–200, zero disables it). Paste the contents of
`config/skyblocker/found_fairy_souls.json` into `import` (empty by default) for the current
profile. Only exact locations in the bundle count. Use the one-shot switches `found_here`
or `reset` to mark all or clear this island. The next Guide reading can restore completed
islands. The tracker stores progress separately on Alpha. Rift Fairy Souls are independent
of Enigma Souls.

Rules can read `world.fairy_souls_island_found`, `world.fairy_souls_island_total`,
`world.fairy_souls_island_missing`, `world.fairy_souls_found`, `world.fairy_souls_next` and
`world.fairy_souls_next_distance`. Only live chat can fire `world.fairy_soul_found` or
`world.fairy_souls_island_complete`. See [customization](customization.md#fairy-souls).

**Not verified yet.** No position was checked in the game by us. Record both chat lines including glyphs and colours, an exchange with Tia, orb visibility after a find and whether Glacite Tunnels counts towards
Dwarven Mines. On the Safari, whether the change between a Hideyho search and the soul line reads well. Use the optional World step of the guided playtest.

## Enigma Souls (#382)

`world.enigma_souls` is on by default in the Rift. Open each zone's Enigma Souls page in
the Rift Guide to sync that profile's checklist. Each page replaces the status of the names
shown, including clearing mistaken finds. Two zones have a soul called Fleespook, so finds are kept by zone and name. The HUD shows the larger of the named finds and
the running chat count, the nearest missing destination and progress in the current zone.
The total starts at 52 and follows the game's count. A new unlock updates the estimate
immediately, before the count line arrives.

**Quiet until you look for souls.** The mod comes with 52 places, but the first visit to the Rift shows no card and
draws nothing. A first find shows the card. A zone's souls are marked once its Guide page was read. Places you imported or
learned are marked at once. Without the Guide, marks start at your second find, and only while the game's own count is no higher than what
the mod saw: if you found 30 before installing it, nobody knows which, so the card asks for the Guide. A name with
`?` was not checked in the Guide yet. Three marks at once, one beam at the next one.

**Only what you can get.** The parts of the Rift open one after the other with the Timecharms. A soul in a part behind the furthest
one you have been to waits, and the card counts those: `10 more further in`. Having been there means that the
sidebar named the zone, or a place in it that the [Rift guide](game/guides/rift.md) puts there (Mirrorverse, Infested House, Barry Center,
Half-Eaten Cave, Living Stillness, Photon Pathway, Oubliette, Walk of Fame, Cerebral Citadel, Wizardman Bureau), or that you have a soul of it,
kept per profile (from this version on; if that leaves nothing, all count). The card does not say "not visited": a player who was there
before this version has been, we just did not see it. Barrier Street, the Rift Gallery and Around Colosseum prove nothing yet: nobody
showed us on which side of their gates the sidebar names them.
We do not read the charms themselves: no recording has their text. Places you imported always count. Turn `visited_only` off for all.

Some souls ask for something in your inventory: a Berberis Blowgun (the four balloon souls), a Silkwire Stick with 2 Larva Silk (the four "Between"
souls), a Horsezooka
(Behind a Living Wall, Walk of Fame), 20 Muted Bark (Tough Bark) or a second player (Two Plates, 2 Players Soul). Without it the guide
leads to the others first, and such a soul gets a dim mark within 48 blocks that says what is missing, such as
`needs Silkwire Stick and 2 Larva Silk`. The order of the zones and
the items are from the [Rift guide](game/guides/rift.md).

**And quiet again afterwards.** Card, marks and line leave 30 minutes after the last find, Enigma Souls page or import, so a later
trip for Motes or a Vampire is not a soul hunt. They last across warps, and opening a page brings them back at once. Meanwhile a missing
soul within 24 blocks gets a small outline, only while it is in sight. The checklist, the marks in the Guide and all values except
`world.enigma_guiding` go on. Turn `hunting_only` off for a guide on every visit.

**The way there.** A line in the marks' colour follows [known ground](#walked-paths-worldwalked_paths) to the soul with the beam, around walls, and
[holds that soul](#which-place-a-guide-leads-to) on the way. The souls come in a round by walking distance. No line where no way is known: from 40 of the 52 places the ready-made
paths lead on to others, twelve (Stillgore Château, parts of the Mountaintop) have none or only one among themselves, so they come last. It ends with the marks, so `markers` off
or a soul outside `range` or `zone_only` has no line. While [another guide](#one-line-at-a-time) leads, this one is hidden.

A new message checks the closest missing block centre within eight blocks. An already-found message means the closest soul,
so a second click never ticks its neighbour (Cake House #1 and #2 are six blocks apart).
With no match, the feature remembers where you stood, including for NPC grants. Without a
player position only the count can advance. Places within three blocks merge. Reopen the
Guide after a find to name it. One newly completed name and one unnamed find since the
previous reading must agree on zone (any area if the page gives no zone). Ambiguous finds
keep their location label. The Guide marks missing entries with `●` for mapped or `?` for
unmapped. Found entries have no mark.

**The 56 wooden buttons** have [their own guide](#wooden-buttons-worldrift_buttons). It takes over when the way to the Buttons soul comes near.

**Left out: the drop to the Rose's End flower pot.** SkyHanni marks where to jump down, but the place stands only in its LGPL-2.1 code,
not in its MIT data, and we have no recording of our own. The optional playtest step asks for it.

Skyblocker draws 52 positions at once and infers finds by proximity. SkyHanni tracks
Guide clicks for the session. SBO has no equivalent. Here the Guide corrects guesses per
profile, positions carry across profiles, and the nearest named markers appear automatically.
Temporary markers appear in `/sbu waypoint list` and prevent duplicate chat markers.
All feedback is local. Nothing goes to the server.

### Data sourcing

`features/world/src/main/resources/data/world/enigma_souls.csv` (`zone,name,x,y,z,source,note`) holds 52 places in 9 zones from
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) `constants/EnigmaSouls.json`, commit cf1cf3a7, MIT,
Copyright (c) 2022 hannibal2 (`enigma_souls.LICENSE.txt`), built by `tools/world/build_places.py` (`SKYHANNI_REPO`). `WIKI` and
`RECORDED` rows are accepted too. Leave all three coordinates empty for a checklist-only name. Personal finds take
precedence over imports, then bundled data. Names join the Guide's without case, accents or a trailing "Soul".

Compared with Skyblocker's `rift/enigma_soul_waypoints.json` (52 positions, no names): 47 are the same block. Four on the
Mountaintop differ by one block (Rose's End Flower Pot y 98, Ubik's Averages z 16, Ubik's Boxes y 108, Ubik's Tit for Tats half a
block), and Sun Gecko by four (z 20 there, z 16 here). Eight blocks cover either.

Moving the list into a `waypoints` data set in SkyblockUltimate-Data needs a future core
DataService change. This release has no Guide click tracking (no menu click
API), pre-find entity or head detection (needs orb recordings), bulk mark commands
(platform work, use Guide sync), or export string. Montezuma pieces, Timecharms,
and other Rift helpers are separate work.
(platform work, use Guide sync), or export string. Timecharms and
other Rift helpers are separate work. The buttons have [their own guide](#wooden-buttons-worldrift_buttons), and so has [Montezuma](#montezumas-soul-worldmontezuma).

### Settings

All keys start with `world.enigma_souls.`.

- `hunting_only` defaults on: card, line and marks only while you look for souls.
- `markers` and `beam` default on. `max_markers` defaults to 3 (1–52): the one the guide leads to, then the nearest. The beam is on the first.
  `range` is 0–500 blocks with 0 for unlimited. `zone_only` defaults off and compares
  the sidebar area with the zone. `show_found` defaults off and adds dim outlines within
  30 blocks. `color` accepts `RRGGBB` or `AARRGGBB`. Empty uses the default purple.
- `visited_only` defaults on: souls behind the furthest zone you have been to wait.
- `hud`, `menu_marks`, `alert` and `buttons` default on. `sound` defaults off.
- Paste `[zone/]name=x,y,z` into `import`, separating entries with semicolons or newlines.
  Example syntax with illustrative coordinates is `Wyld Woods/Tough Bark=10,70,-20; Some Soul=1,2,3`.
  Spaces around parts are fine. Use integers, Y from -64 to 319 and X/Z from -10000
  to 10000. Bad rows are skipped. Import clears after use. The internal `learned` setting
  keeps imported and learned positions with separate source tags across profiles.

### Values and triggers

- `world.enigma_found`, `world.enigma_total`, `world.enigma_missing` and `world.enigma_known`
  are counts. Known counts mapped places. `world.enigma_zone_left` is available for read zones.
- `world.enigma_later` counts missing souls in zones further in than the mod saw you, and is absent without any.
- `world.enigma_guiding` is true while the guide is up: during a hunt, or on every visit with `hunting_only` off.
- `world.enigma_nearest` and `world.enigma_nearest_distance` (one decimal, straight) are the soul the guide leads to,
  the next of the round, or without known ways and outside a hunt the nearest. They clear when no
  eligible destination or player position is available.
- `world.enigma_soul_found` fires on a new unlock only, with `name` (empty if unknown),
  `zone`, `found`, `total`, `learned` (new position) and `x`, `y`, `z` when available.
  `world.enigma_all_found` supplies `total` on completion.

### Not verified yet

No way to a soul was walked by us in the Rift. None of the 52 places was checked in the game by us. Use `/sbu record` for a new orb, an already-found click, an NPC grant and two Guide zones.
Check all three chat lines, titles, zone source, names and status lore. Compare feet with
the orb to test eight blocks. Check `rift` activation in the Wizard Tower and Mirrorverse,
sidebar sub-areas against Guide zones for binding, and five labels at 10 and 100 m.

## Spider's Den relics (world.relics)

Ticks off the 28 relics per profile and leads to the next one you miss. On by default in the Spider's Den.

**Quiet until you click a relic.** Before that, a relic within 24 blocks gets a small outline and name when it is in plain
sight. No card, no beam, nothing through walls. The first relic line on a profile starts the card (found, next, finds
without a place) and marks for the three nearest missing relics, with a beam at the first. They shine through walls within
48 blocks. Card and marks leave 30 minutes after the last relic line, so a slayer trip to the Den stays quiet; `/sbu relics` or
another click brings them back. After the last relic everything goes away.

**The way there.** While the card shows, a line in the marks' colour follows [known ground](#walked-paths-worldwalked_paths) to the relic with the beam, around
walls, and [holds that relic](#which-place-a-guide-leads-to) on the way. The relics come in a round by walking distance. No line where no way is known: some places are on ledges the ready-made paths have no
way up to. `markers` off also removes the line. While [another guide](#one-line-at-a-time) leads, this one is hidden.

**How a find is matched.** `+10,000 Coins! (2/28 Relics)` ticks the closest place within eight blocks of your feet and
takes over the game's count. "You've already found this relic!" ticks it silently, so clicking an old relic again repairs the
list. A place that is ticked already never passes the tick on to its neighbour. "You've already found all the relics!" ticks
everything. When the game counts more than we saw, the card says how many are not ticked: their marks stay until you click them again.

**Places.** `data/world/spider_relics.csv`, 28 nodes tagged `SPIDER_RELIC` in
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) `constants/island_graphs/SPIDER_DEN.json`, commit cf1cf3a7, MIT,
Copyright (c) 2022 hannibal2 (`spider_relics.LICENSE.txt`), built by `tools/world/build_places.py`. They are where the mapper's eyes were, so a mark is a
step beside its relic, at the relic's own height in 24 of 28 cases. That is why they are not lowered to the feet (#1300). Compared with Skyblocker's `spidersden/relics.json`: the same 28 relics, each 1 to 3.2 blocks from our place and one 4.1
(-300, 50, -218 there, -297, 52, -220 here). We do not use that file: it names a wiki under CC BY-NC-SA as its origin.

Settings under `world.relics.`: `markers` (on), `max_markers` (3, 1–28), `beam` (on), `show_found` (off, dim outlines),
`find_line` (off, a line per find and at the end) and `sound` (off). `/sbu relics` shows the count, `/sbu relics all` and
`/sbu relics none` correct the list. The command works in the Spider's Den.

Values: `world.relics_found`, `world.relics_total`, `world.relics_left`, `world.relics_unknown` (finds without a place),
`world.relics_done` and `world.relic_nearest_distance` (one decimal, straight, to the relic the guide leads to: the next of
the round, or without known ways the nearest; absent when done). Triggers: `world.relic_found`
(`index`, 0 without a place, `found`, `total`, `left`, and `x`, `y`, `z` when matched) and `world.relics_all_found` (`total`), once.

**Not verified yet.** No place was checked in the game by us. Record a new relic, a second click and the line after the
last one, and whether the first or last find adds other lines. Check that eight blocks cover a click from below or above.
No way was walked by us either.

**Not done yet.** Ready-made paths reach 20 of the 28 relics from the warp. The other eight come last, without a line, until you have walked there.

## Presents in the lobbies (world.lobby_hunt)

In December Hypixel hides presents in its lobbies, outside SkyBlock: 40 in the main lobby and three to five in each game's lobby. On by
default, and the only world feature that also runs outside SkyBlock.

**Quiet until you click a present.** Then a card says how many are left in this lobby and how far the next one is, the three nearest get
a mark (through walls within 48 blocks), the next one a beam and a line. It goes on in the next lobby and leaves 30 minutes after the last
present, so passing through a lobby on the way to SkyBlock stays quiet. When none is left here, the card names the lobby with the most left.
On SkyBlock, in games, in Limbo and on the Alpha network nothing shows.

**The way.** There are no known ways in lobbies, so the line points straight at the next present, the nearest as the crow flies, and hides
behind blocks. It takes part in [one line at a time](#one-line-at-a-time). Seven presents in closed places have a way in: beam, line and the
mark "Way in" lead there first. A place you stood at and left without a find comes last.

**How a find is matched.** A new present and "You have already found this present!" both tick the place within seven blocks of your feet
(no two are closer than 15). Clicking an old one again repairs the list, and never ticks its neighbour. "You found all the presents in every
lobby!" ends it for this winter. Finds are saved per Minecraft account, not per SkyBlock profile (the experimental `Trackers.account`).

**Only for its own winter.** `data/world/lobby_presents.csv` holds the 95 places of **winter 2026** in 18 lobbies, from
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) `constants/EventWaypoints.json`, commit cf1cf3a7, MIT
(`lobby_presents.LICENSE.txt`), built by `tools/world/build_places.py`. The file's history has a list for each year since 2023, and not one
place of 2025 was used again in 2026. So the feature does nothing in another winter (January and February count to the one before) until the
list is taken over again: set `WINTER` in the script. **Your own finds win:** three more finds beside our places than at them, and the list is not used for that lobby.

**Halloween baskets and Easter eggs are left out.** The baskets in SkyHanni-REPO's `MAIN_LOBBY.json` are those of 2025, which replaced
the ones before, and nobody updated them for 2026. The eggs are of 2024 and stand in SkyHanni's own code (LGPL-2.1), which we do not copy.

Settings under `world.lobby_hunt.`: `markers` (on, off also removes the line), `max_markers` (3, 1–40), `beam` (on) and `line` (on).
Values: `world.lobby_presents_left` (this lobby), `world.lobby_present_distance` (one decimal) and `hypixel.lobby`. Trigger:
`world.lobby_present_found` (`lobby`, `found` and `total` as the chat says, `left` in this lobby on our list, and `x`, `y`, `z` when matched).

**Not verified yet.** No place, way in or chat line was checked in the game by us. SkyHanni has only the expression for a found present, no
example of the line. Record a new present, a second click and the lobby's name in `/sbu record`.

## Rift Guide (#401)

`world.rift_guide` is on by default in the Rift. Open the Guide at the Wizard on the
top floor of the Rift Wizard Tower or type `/riftguide` yourself. The feature only reads
menus you open. It never clicks, opens menus or sends anything to the server.

The main page supplies chapter counts. Open a chapter to replace its count with the
individual objectives shown. Each later visit replaces that chapter's checklist.
Percentage-only chapters show the percentage left until exact counts are available.
Totals include only known counts. Progress stays on the current profile after closing
the Guide. A title or a link back to the Guide in any slot identifies a page. The last
status found anywhere in the lore wins.

The card shows overall progress, chapters with the most left and how many objectives
name your current sidebar area. The next suggestion favours that zone, then the chapter
with the fewest unfinished objectives, breaking ties in Guide order. Open the Guide
to sync a new profile or refresh a reading more than a day old. Hold the HUD details
key for more rows. If a page number appears, open chat and click the HUD card to
cycle through the remaining rows locally.

**The way to an objective** (`places`, on by default). While a page of the Guide is open, **Still to do** beside it lists up to five open
objectives that name a place, nearest first. A click starts the line of [`/sbu area`](#areas), so that feature has to be on. A place counts
only when the lore says what to do there ("Talk to", "Visit", "Find", "Defeat" and the like) directly before the name of exactly one
bundled Rift place. Everything else shows nothing: we do not guess. An NPC with several known points is left out. The lore of the
objectives was not recorded yet, so how many match is not known.

Hand-written waypoints per objective need a position list, which nobody publishes under a usable licence. Mirrorverse,
Shen, Wizardman and Timecharms solvers are separate work, [Montezuma](#montezumas-soul-worldmontezuma) has its own guide. Enigma Soul pages
belong to `world.enigma_souls`. Progression and mod-level rewards remain Lucas's area.

### Settings

Under `world.rift_guide.`, `menu_marks` and `hud` default on. Missing objectives get
a tint and `!`. Chapter icons show the remaining count. Set `color` to `RRGGBB` or
`AARRGGBB`, or leave it empty for the default. `hud_rows` limits chapter rows to
1–8 (default 3). `alert` shows one local summary per sync with new completions and
`sound` plays one ping. Both default off.

### Values and triggers

After the first sync, `world.rift_guide_done`, `world.rift_guide_total`,
`world.rift_guide_left` and `world.rift_guide_categories_left` report counts.
`world.rift_guide_left_here` requires a known objective in the area and
`world.rift_guide_next` requires a known unfinished objective.

`world.rift_guide_objective_done` fires for each previously missing objective now
complete with `category`, `name`, `zone` (empty if unknown), `done` and `total`.
First readings and profile loads produce no objective events.
`world.rift_guide_complete` supplies `total` when remaining work drops to zero.

### Not verified yet

Use `/sbu record` in the Rift. Open the main page and two chapters, including one
partly done. Finish an objective and reopen its page. Check titles and title detail,
the back item, status wording and lore positions, the main progress format, zone
mentions, activation in the Wizard Tower and that Enigma pages stay untouched.

## Crux Talisman and Volts (#447)

Both features are SAFE, on by default and active only in the Rift. They display information
and play local alerts. They never click, open a menu, move the player or send anything.

**Crux** reads the first matching accessory in each inventory snapshot or player-opened menu.
The name or SkyBlock id must contain `crux` and the lore must include a progress or maxed
line. A crafting drop such as Scribe Crux alone cannot replace the book. Changed lore replaces
the estimates. Identical lore leaves them intact. Each profile remembers confirmed counts,
the sync time and the kind last killed in each sidebar area, even with the accessory put away.
Nothing shows until a Crux has been read once.

The card shows maxed kinds, the local kind's remaining kills and the closest unfinished
tiers first. A tilde marks estimates from deaths credited by a recent player hit. At the
threshold a single hint asks you to check the accessory. Only lore confirms a tier.
The meter averages each kind's fraction, with maxed kinds worth 100%. For example, 42/50
contributes 84%. SkyHanni's inventory scan runs every two seconds and treats that count
as 42%. Our event-driven reader also works in bags and storage when the menu shows lore.

**Volt** pairs a name tag with one nearby head up to 1.5 blocks away horizontally and
0–3.5 blocks below. On each entity update the stand's current texture identifies the mood.
A swap starts a new episode even outside the strike radius. Entering during a charge
gives the same one-time title and bell as starting inside it. The ring turns from amber
to red inside. Nearby outlines, the 32-segment ring and the countdown respect walls.
The HUD tracks the nearest Volt within 20 blocks and the nearest available countdown.
SkyHanni uses fixed textures and timing and starts its timer only on an in-range swap.
Here the scan runs on entity updates, with no per-frame entity search. Skyblocker and
SBO have no equivalent Crux or Volt helper in the versions reviewed.

The three moods are known by their skins from the first visit (SkyHanni-REPO `Skulls.json`, MIT). `textures` comes
before them, and what follows only runs for a skin that neither knows.

Strike sounds vote for the closest paired Volt within the radius plus four blocks.
A recent swap allows a delayed sound to identify the previous texture for two seconds.
Two votes and a unique lead identify a charging texture. A tie suspends the inference.
The countdown uses the median of up to ten observed episodes per texture. Votes and durations
stay with the profile. Manual mappings take priority, then the known skins. Sound-based guesses can be wrong,
especially with several Volts or unrelated lightning nearby.

### Settings

- `world.rift_crux.` has `hud`, `estimate` and `alert` on, `sound` off and `hud_rows` at 4 (1–8).
- `world.rift_volt.` has `names` set to `Volt`, `radius` to 8 blocks (3–20) and
  `charge_seconds` to 12 (2–30, SkyHanni VoltHighlighter.kt, which draws a 7 block radius).
  `textures` starts with the three skins in SkyHanni-REPO Skulls.json. Use `charging=<hash>, hostile=<hash>, friendly=<hash>`
  and repeat a state for additional hashes. `strike_sounds` defaults to
  `minecraft:entity.lightning_bolt.thunder, minecraft:entity.lightning_bolt.impact`.
  `learn`, `guess`, `title`, `sound`, `ring`, `outline`, `countdown` and `hud` start on.
  When no charging texture is set or learned, `guess` gives only a nearby mood-change line.

### Values and triggers

All names below use the `world.` prefix.

- `crux_overall` is a percentage to one decimal. `crux_kinds` and `crux_maxed` count kinds.
  `crux_next` and `crux_next_left` identify the closest tier. `crux_here_left` clears in unknown areas.
- `crux_tier_likely` (`kind`, `tier`) is an estimate. `crux_tier_up` (`kind`, `tier`, `left_next`)
  and `crux_maxed` (`kinds`) require a change from a previously synced book.
- `volt_nearby`, `volt_nearest_state`, `volt_nearest_distance`, `volt_charging_in_range`,
  `volt_strike_seconds` clear when no Volt is nearby, `volt_strikes_session` stays. Distance
  and seconds use one decimal. The counter counts matching sounds heard inside the radius
  during this session. Thunder and impact may both count for one bolt.
- `volt_charging` (`distance`, `seconds`, `guessed`) fires once per charge inside the radius.
  `volt_state` (`from`, `to`, `distance`) reports a texture swap. `volt_strike` (`distance`, `inside`)
  reports a matching sound. `volt_learned` (`texture`, `votes`) reports a new inferred texture.

### Not verified yet

Use `/sbu record` in Dreadfarm. Hit a Volt, observe charges inside and outside the radius,
then kill crux mobs in two zones with the accessory in inventory and open its menu.

- Check the accessory id, tier marks, kind names, counts, maxed wording and bonus heading.
  Confirm where the accessory sits, which bags and menus expose it, how soon lore updates
  after a kill and whether chat announces a tier.
- Check death event names for Shy, Shadow, Volt, Scribe and Frozille. A stand-based Volt
  may produce no death event.
- Confirm an unnamed body, a separate tag, tag offsets and swaps on the same stand.
  Measure all three textures, strike radius and charge duration. Listen for thunder and impact.

See [Shy look-away](#shy-look-away-worldrift_shy) for warnings and [Larva and Odonata marks](#larvas-and-odonatas-worldrift_creatures)
(Blobbercysts still open). Separate work covers an accessory tooltip, bonus stats on the card; Motes values are in
[Rift Motes](#rift-motes-474). Default textures await our own recording and a data repository update.

## Shy look-away (world.rift_shy)

On by default, rated SAFE. Face a nearby Shy’s speech in the Rift and **Look away** appears
for two seconds. Turning away stops new warnings immediately. Face it again after a second
away to get another warning. All Shy share a 1.5-second gap between warnings. A cue already
visible on arrival only warns if you face it. There is no card, chat message or result alert.

The four nearest cues get outlines that walls hide. Red means you face the cue, amber means
you face away. We use the body carrying the line or the nearest Shy within three horizontal
blocks. Without a body box we mark below the speech. We measure the angle from standing eye
height to the box centre or half a block below the tag. If view direction is unavailable,
every cue in range counts as faced.

### Settings

Under `world.rift_shy.`, `range` defaults to 8 blocks (3–16) and `facing_degrees` to 40°
from the centre of your view (10–90°). Turn off `facing_only` to count every cue in range
as faced. `title`, `outline` and `track_loss` default on. `sound` defaults off.

### Values and triggers

- `world.shy_cues` counts cues in range, `world.shy_distance` gives the nearest in blocks
  to one decimal and `world.shy_facing` reports whether you face any. Each title fires
  `world.shy_warning` with `distance` to the warning cue and `cues` in range.
- `world.shy_stolen_session` counts steals and `world.shy_lost_session` sums seconds lost.
  A negative `world.rift_change` within three seconds of facing a cue fires `world.shy_stole`
  with positive `seconds`. The most recently faced cue gets the loss, nearest wins a tie.
  Other losses can coincide. Without `world.rift_time` no losses can be attributed.
- A cue ends after 1.5 seconds absent. A faced cue with no attributed loss increments
  `world.shy_dodged_session` and fires `world.shy_dodged` without fields once a late loss
  can no longer arrive. These estimates can overcount dodges when Rift time is unavailable.
  Changing servers or leaving clears encounters. Session counts restart on profile change.

### Not verified yet

Record the four lines’ punctuation, apostrophes, colours, duration and any other lines.
Check whether speech floats separately or replaces the name, the body’s `[Lv..] Shy` tag
and health, its box and how `Mobs` groups them. Check whether Hypixel requires the crosshair
or just visibility on screen, then tune the cone. Measure seconds taken and the delay to
`world.rift_change` to check the three-second window. We read no loss chat, title or sound.

## Rift Motes (#474)

`world.rift_motes` is on by default and rated SAFE. It displays prices and local feedback only.
It never sends messages, opens menus, clicks, sells or moves items. All displays and tracking
are limited to the Rift. Leaving ends the visit.

Hover an item to see the stack total and unit price, for example **Motes: 15,408 (12 × 1,284)**.
Hold Shift for the source and bonus. The base comes from Hypixel's cached keyless item list,
with no third-party price server. An unknown item has no line until you hover a priced stack
at the Motes Grubber. Listed items marked as transferred say **Motes: not sellable here**
and contribute nothing to totals. Any menu with priced items gets a total and its most
valuable stacks, highest first. A learned hint flags totals that include local estimates.
The inventory total counts your own hotbar and storage separately from the menu.

At the Grubber, two list-backed observations must agree within half a percentage point.
The mod divides the displayed stack payout by the listed stack value and accepts bonuses
from 0% to 100%. This measures the actual percentage without assuming a burger count or
rounding to whole burgers. For a missing price it divides the payout by stack size and
removes the current bonus. Hover again after confirming the bonus to correct an earlier
estimate. Prices and bonuses are saved per profile once a second when changed.

The Motes HUD shows balance, visit earnings, rate after one minute, spending, inventory value,
sources and any nonzero bonus. The first balance sets the baseline. A gap over 30 seconds
sets a fresh baseline, and changing profile starts a fresh visit. A lifetime reading in
Good to know (also Rift Info) within ten seconds lets the mod compare gross gains with balance changes to
infer spending. Otherwise it counts rises as earnings and drops as spending, so simultaneous
gains and costs can cancel out. Orb messages count up to the amount earned. Gains at the
Grubber and for three seconds after closing count as sales. Remaining gains count as other.
A visit with earnings ends with one local chat summary. Hover it for sources and duration.

### Settings

Under `world.rift_motes.`, `tooltip`, `stack_total`, `menu_panel`, `hud`, `summary` and
`learn_bonus` default to on. Turn off `stack_total` for unit prices. `menu_rows` defaults
to 5 (0–12, zero keeps just the total and any learned hint). `bonus_percent` defaults to
0 (0–100) and applies until a bonus is confirmed or whenever learning is off.

### Values and triggers

- Whole Motes values are `world.motes_earned_visit`, `world.motes_spent_visit`,
  `world.motes_per_hour`, `world.motes_inventory_value` and `world.motes_orbs_visit`.
  `world.motes_bonus_percent` is a decimal percentage. Tracker `world_rift_motes` keeps
  fractional `earned`, `spent`, `orbs` and `sold` counters per profile.
- `world.motes_visit_end` supplies `earned`, `spent`, `per_hour`, `minutes`, `orbs` and
  `sold` even with summary chat off. `world.motes_bonus_learned` supplies `percent`.
- Fire `world.motes_reset_learned` in the Rift to forget this profile's bases and bonus.

Separate work covers McGrubber progression
(`rift-vermin`), comparing sale proceeds with exportable items' coin values, shipping
learned prices in the data repository and planning slayer costs in Motes.

### Not verified yet

Use `/sbu record` in the Rift. Open the Motes Grubber and hover several single items and
stacks to check wording, slots and whether the price is per item or stack. Compare list
prices with payouts without burgers. Pick up an orb, sell a stack, buy something to capture
a balance drop and open tab with Good to know to check the lifetime line. Check a transferred
hub item's custom-data flag against the provisional `rift_transferred` key. The sidebar
balance pattern is verified, including fractions. The [Motes patterns](game-state.md#rift-motes-474)
cover bare Grubber prices and orb pickups with or without time recovery. Only balance changes
count toward earnings, so a pickup message alone cannot inflate the total.

## Splatter hearts (`world.rift_hearts`)

On by default in Stillgore Château and the Oubliette. A red box marks each heart a Splatter leaves, within `range`
(24 blocks, 8–32), the nearest eight, only with a clear line to it. It goes as soon as the heart stops sending
particles (300 ms). `world.rift_hearts_visible` counts them. Nothing is read anywhere else.

The signal is SkyHanni's: a heart particle packet with count 3 and speed 0. Not checked live: other hearts with the same
packet, and the height of the box.

## Motes orbs (`world.rift_orbs`)

On by default in the Rift. A purple box and distance label follow a flying orb.
Every two ticks the mod checks the eight nearest candidates in range. Only a
clear line from the eyes to the centre allows a mark, value or rule trigger.
Losing sight clears the mark. Regaining sight keeps the same discovery.
There is no built-in alert, sound or card. The original particles stay visible by default.
Turn on `hide_particles` to suppress new `minecraft:entity_effect` particles within
0.85 blocks of the midpoint between each visible mark and its packet origin.
The filter moves with the box and clears on loss of sight, silence or pickup.
Packet tracking continues. Another effect of the same type inside that small
sphere can also be hidden.

Following SkyHanni's RiftMotesOrb.kt observations, we group server entity effects
within three blocks and look for 60–90 packets per second after half a second.
Only the latest second counts. Confirmed tracks tolerate rates down to 30 and
overlapping bursts. Boxes slide over 100 ms toward the 200 ms mean plus one
block in height. Silence hides a track at 300 ms and drops it at two seconds.
The pickup message removes the nearest confirmed track within six blocks and
suppresses late packets nearby for half a second. Rift Motes owns earnings.
Changing world, server or profile clears all tracks.

**Video needed.** `/sbu record` omits particles. Check the effect and rate,
box height and spread, nearby pairs, walls, other Rift swirls that might match,
and whether the pickup always belongs to the nearest orb.

## Rift vermin and McGrubber

Both features are on by default and read only. They store progress per profile. They never send
commands, click slots, move items or sell anything.

**Vermin** shows Silverfish, Spider and Fly lifetime totals with session gains. Each vacuum chat
line adds one. Inventory updates from the Turbomax Vacuum reconcile each total without opening a
menu. A reading below the last confirmed count must repeat before it replaces that count.
The Vermin Bin row reports the contents seen this session across all slots. Empty openings wait
for contents. Unknown kinds are counted for diagnostics and never added to a known kind.

The card appears in West Village or Infested House, while carrying the vacuum, or after a catch
within the recent window. The goal spans all three lifetime counts. After three catches the rate
uses the intervals since the first catch in the window, including idle time.

**Outline.** With the Turbomax Vacuum in the hand in West Village or Infested House, flies, spiders and silverfish within
32 blocks get an outline, the nearest one brighter, at most 24, never through walls. Flies and spiders are known by their head skins
(SkyHanni-REPO `Skulls.json`, MIT, notice in `area_places.LICENSE.txt`), silverfish by eight maximum health, so others in the Rift stay unmarked. Nothing is
read without the vacuum in the hand. `world.rift_vermin.outline` turns it off. SkyHanni marks the same three. Not checked live.

**McGrubber** shows burgers eaten out of five and what the remaining burgers add. Each gives
12 seconds of Rift Time and 5% more Motes when selling. Open `/sblevels` then Consumable Items
on any SkyBlock island to sync. Every full 20% counts as one burger. The hint keeps the exact
percentage if it falls between steps. The card appears only in the Rift.

The menu takes priority over the Grubber Stacks chat line. Both take priority over an estimate
from [Rift Motes](#rift-motes-474) within 0.75 percentage points of a 5% step. A default zero
bonus alone cannot confirm zero stacks. While none of them has told anything, an orb that gives Rift Time does: 25 Motes
and 40 more for each burger (Skyblocker McGrubberUpdater.java, since July 2026), exact amounts only. The orbs of Enigma's
Crib give 10 Motes and no time and say nothing. Beside a menu or chat count, `orb_seen` keeps the last eight distinct
`amount@stacks` pairs. A pair wins over the formula, and one that differs from it turns the formula off.

### Settings

* Under `world.rift_vermin`, `hud` and the local goal `alert` start on. `show_everywhere` (in the
  Rift) and `sound` start off. `goal` ranges from 0 (off) to 100,000. `recent_minutes` defaults
  to 10 and accepts 1–60.
* The card starts hidden in the HUD editor (#1118). Under `world.mcgrubber`, `hud` starts on and the local count-change `alert` starts off.
  `override` defaults to -1 for automatic readings. A value from 0 to 5 pins the count.

### Values and triggers

* `world.vermin_silverfish`, `world.vermin_spider`, `world.vermin_fly`, `world.vermin_total`,
  `world.vermin_session`, `world.vermin_bin` after opening the bin, `world.vermin_left` with a
  goal and `world.vermin_per_hour` once measurable.
* `world.vermin_near` and `world.vermin_distance` (blocks to the nearest) while the vacuum outlines.
* `world.vermin_vacuumed` supplies `kind`, `kind_total`, `total` and `session`.
  `world.vermin_goal_reached` supplies `goal`.
* `world.mcgrubber_stacks`, `world.mcgrubber_left`, `world.mcgrubber_rift_seconds` and
  `world.mcgrubber_motes_percent` describe the known count and earned bonuses.
  `world.mcgrubber_changed` supplies `stacks`, `previous` (-1 when unknown) and `source`.

### Not verified yet

Run `/sbu record` in West Village with the vacuum held. Capture each catch's wording and colours,
the sidebar area names there and in Infested House, the Vermin Bin title, slots and lore for
each kind (especially Spiders). Check custom data for `vacuumed_silverfish`, `vacuumed_spider`
and `vacuumed_mosquito` (Fly). Empty the bin and compare both sets of counters for resets.

Capture the Consumable Items title and arrow, burger lore and percentage via `/sblevels`.
Record eating a burger and check whether `You have N Grubber Stacks` still appears.
Collect several orbs each at 0, 3 and 5 stacks to check the proposed orb relationship.

## Wooden buttons (`world.rift_buttons`)

The 56 wooden buttons in the houses of the West Village open an Enigma Soul once all are hit. On by default in the Rift.

**Quiet until you hit one.** The first `You have hit N/56 of the wooden buttons!` starts it. Buttons you still need within 16 blocks get an
outline that walls hide. The next place to stand has a label with its house and how many buttons are left there, a beam, and a
line along [known ground](#walked-paths-worldwalked_paths), in a round by walking distance. The card shows the count and the next house. All
of it leaves 10 minutes after the last hit. After `You've hit all 56 wooden buttons!` it leads to the soul, until you take it.

**Which ones are hit.** The game counts them but never says which. A click takes the mark at once and its line confirms it. A click that
brings no line within three seconds was hit before. With the Berberis Blowgun in hand the button that is pressed in while the count goes up is taken. When
the game counts more than we saw, the card says how many hit ones are still marked: click one and its mark goes. When the game counts fewer, it
started over, and so do we. It also begins within 48 blocks of the buttons when the soul guide leads to their soul, rests after ten minutes
until you have been away, and shows nothing on a profile that has the soul already. Kept per profile, also across warps and restarts, since one visit is often too short for all.

**Places.** `data/world/wooden_buttons.csv`, 14 places to stand with four buttons each, from
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) `constants/rift/RiftWoodenButtons.json`, commit cf1cf3a7, MIT, Copyright (c) 2022
hannibal2 (`wooden_buttons.LICENSE.txt`), built by `tools/world/build_places.py`.

Settings under `world.rift_buttons.`: `markers` (marks and line, on), `beam` (on), `hud` (on) and `alert` (on, one small line at the end).
Values: `world.buttons_hit`, `world.buttons_left` and `world.button_distance`, all absent while it rests. Triggers: `world.button_hit` (`index`, 0 when
unknown, `house`, `hit`, `total`) and `world.buttons_all_hit` (`total`).

**Not verified yet.** No place was checked in the game by us. Record a new button, a second click on it, a shot, a new visit to the Rift
(does the count go on?) and the last button. That a second click brings no line is assumed.

## Montezuma's soul (`world.montezuma`)

Nine pieces of Montezuma's soul lie across the Rift. Each adds 15 seconds of Rift Time once you own the cat. On by default in the Rift.

**Quiet until you look for them.** Holding the Dead Cat Detector, clicking a piece or `/sbu montezuma` starts it. A box, a label, a beam and a line
along [known ground](#walked-paths-worldwalked_paths) lead to the next piece, in a round by walking distance. The card shows the count, the
zone, the distance and what the place takes ("Break the cracked wall: Horsezooka"). The piece in the Living Stillness comes last. Half an hour after the
last sign of interest all of it is gone, and with nine pieces it never comes back.

**Which ones you have.** `You found a piece of Montezuma's soul!` and `You have already found this Montezuma soul piece!` tick the place within 16
blocks of you; no two are closer than 58. The detector's `Found: 6/9 Soul Pieces` corrects the count, and a piece it counts just before the chat line is counted once. When it knows more than we saw, the card
says how many are not ticked: click them again, or `/sbu montezuma all` and `none` correct the list. Kept per profile.

**Places.** `data/world/montezuma.csv`, nine places from [VolcAddons](https://github.com/zhenga8533/VolcAddons), commit c4c0cb01, MIT, Copyright (c) 2023
Allen Zheng (`montezuma.LICENSE.txt`), built by `tools/world/build_places.py`. The [Rift guide](game/guides/rift.md#montezumas-nine-pieces-optional) has the same nine
from Fandom, and SkyHanni-REPO's Rift graph has one of them. The hints are our own words.

Settings under `world.montezuma.`: `markers` (marks and line, on), `beam` (on) and `alert` (on, one small line per piece).
Values: `world.montezuma_found`, `world.montezuma_left` and, while it leads, `world.montezuma_distance`. Triggers: `world.montezuma_piece` (`index`, 0 without
a place, `zone`, `found`, `left`) and `world.montezuma_all` (`total`).

**Not verified yet.** No place was checked in the game by us. The chat lines come from VolcAddons and the lore line from NotEnoughUpdates-REPO,
both older than patch 0.28. Record a new piece, a second click and the detector's lore after it.

## Larvas and Odonatas (world.rift_creatures)

This SAFE feature starts on in the Rift. Hold a Larva Hook to outline worn Larva heads in blue.
The nearest within 4.5 blocks of your eyes stands out. Hold an Empty Odonata Bottle to outline
recognised hand-held Odonata heads in purple. Look closely at one to see a timer above it.
It turns green at 3.0s. This estimates your hold locally and cannot confirm a catch. Looking
away, moving out of range, changing targets or putting the bottle away resets the timer.
Without a look reading there is no timer.

Marks respect walls. Putting the tool away removes them and releases the entity request.
There is no card, alert, aiming, clicking or sending. The Bacte fight has its own marks:
[Blobbercysts](#blobbercysts-worldrift_blobbercysts).

### Settings

Under `world.rift_creatures`, `larva`, `odonata`, `outline`, `hold_timer` and `learn` start on.
Turning off `outline` hides all marks including the timer and keeps the values available.
`range` defaults to 24 blocks (8–48), `max_marks` to the nearest 12 (1–32), `bottle_range`
to 4 blocks (2–8) and `facing_degrees` to 15° (5–45).

Use comma-separated hex skin hashes in `larva_textures` and `odonata_textures`. A hash in
both lists matches neither. Both defaults come from SkyHanni-REPO Skulls.json (`RIFT_LARVA`, `MOB_ODONATA`).
With the tool held, learning needs three distinct stands with the same
unknown skin on each of three reads at least five seconds apart. For Odonatas one stand must
move at least 0.3 blocks. A known Larva in range suppresses Larva learning. Paste a learned
hash into its setting to keep it beyond this session or a profile change.

### Values and triggers

* `world.larvas_near` and `world.odonatas_near` count marks after the cap for the active tool.
  `world.larva_distance` and `world.odonata_distance` give the nearest distance in blocks.
  `world.odonata_hold` gives seconds to one decimal while facing an Odonata.
* `world.larva_texture` and `world.odonata_texture` give the last learned hashes.
  `world.creature_learned` supplies `kind` (`larva` or `odonata`) and `texture`.
  `world.odonata_held` supplies `seconds` (3.0) once per timed Odonata.

### Not verified yet

Record both tools in the Wyld Woods. Check both hashes, catalogue item matches, stand size,
visibility and names, and the box lifts (`HEAD_LIFT` 1.4 and `HAND_LIFT` 0.6 blocks).
If Rift cocoons share the Larva skin, the hook will mark them too. Check Odonata speed,
distance, centring and server timer resets against the local estimate. Capture any harvest
or bottling chat lines for review. None are read.

## Blobbercysts (`world.rift_blobbercysts`)

In and around the Colosseum, every Blobbercyst in sight gets an outline. The nearest one is brighter and
its label says how many are left. Walls hide the marks. No card, no alert.

Blobbercysts are NPCs drawn as players, so they carry no name tag. The entity read now supplies
the name on an NPC's own profile (`Mobs.npcName`), never the name of a real player. The name comes from SkyHanni
BlobbercystsHighlight.kt and Skyblocker RiftGlowAdder.java, the area from SkyHanni.

`enabled` starts on, `mark` ([marks](marks.md)) as an outline, `range` is 32 blocks (8–48). Values are `world.blobbercysts` and
`world.blobbercyst_distance`. Triggers are `world.blobbercysts_appeared` (count) and
`world.blobbercysts_cleared` (most seen at once). The group counts as gone after two reads without any.
Leaving the area ends it without a trigger.

**Not verified yet:** the profile name, its trailing space and the sidebar area during the Bacte fight.

## Living Metal and defense blocks (world.rift_metal)

In the Living Cave and Living Stillness, an outline shows where Living Metal went.
The box slides there in 0.4 s and a short line joins the old and new block centres.
Up to six hops can show at once, including teammates' hits. The mark ends early
if the destination stops being lapis.

In the Living Cave, a new defense block gets a **Break** label and outline.
The nearest outline is brighter. Before it lands, the block flies as a trail of enchanted hit
sparks from a hurt Autonull, Autocap, Autochest, Autopants or Autoboots. A box slides along with
the sparks, and the line then points to exactly that mob. Up to four can fly at once.
Without a trail the line points to the nearest visibly hurt NPC within 15 blocks.
Sparks and names are an idea from SkyHanni LivingCaveDefenseBlocks.kt. We ignore the
Living Metal title because its meaning is unclear.

Particles within 3 blocks of a flying or placed block are not drawn, since the mark says the same.

All shapes are depth-tested. There are no alerts or cards. Nothing appears
until a nearby server block change, or if block changes are unavailable.

### Settings

Under `world.rift_metal`, `metal`, `defense`, `owner_line` and `hide_particles` start on.
`range` covers both helpers (16 blocks, 6–32). `max_marks` limits defense
outlines to the nearest 8 (1–16). `show_seconds` keeps hops visible for
4 seconds (1–15).

### Values and triggers

* `world.metal_moves` counts hops this area visit. `world.metal_moved` supplies
  `distance` to the new spot in blocks, rounded to one decimal.
* `world.defense_blocks` counts marked blocks. `world.defense_distance` gives
  the nearest distance to one decimal. `world.defense_block` supplies `count`
  after a new mark. Values clear when empty or on leaving the area.

### Not verified yet

Record what replaces struck lapis, packet order, timing (`PAIR_MILLIS` 1500),
hop distance (assumed at most two blocks), possible hops elsewhere such as the
Mountaintop, and what the Living Metal title means. Check defense block IDs,
glass colour, whether a block can replace anything besides air and its lifetime
(`DEFENSE_MAX_SECONDS` 60 is a safety limit). Check whether hit Auto mobs appear
as `npc` player bodies with health below maximum, their profile names, and how far apart
the sparks of one block are (`STEP` 1.5 blocks).

## Living Metal suit (`world.rift_suit`)

Worn armor turns into Living Metal piece by piece. The card shows the whole suit in percent and each
piece you wear. It wakes when a piece moves on and is gone for good once all four are full.
A piece you see reaching 100% gives one small line. Putting on a finished piece says nothing.
Other armor shows nothing.

The percentage is the item field `lm_evo`, 0 to 100 (SkyHanni LivingMetalSuitProgress.kt). An empty slot
or a piece that has not started counts as nothing in the total.

`enabled`, `hud` and `full_line` start on. Values are `world.suit_percent` and `world.suit_full` (pieces).
The trigger `world.suit_piece_full` gives `item` and `full`.

**Not verified yet:** the field on a real piece, and whether it exists before the first progress.

## Bacte

`world.rift_bacte` is on by default. In Colosseum or Around Colosseum, approach within
20 blocks or attack Bacte or a ground tentacle to join. The card shows phase, available
health, ground tentacle count and nearest distance. A growth announcement can advance
the phase immediately. After five seconds without a fresh reading the fight clears.
Only a run that starts with B appearing after the initial scan gets a clock.
A confirmed death of the final body counts once. Hold Details for profile kills and best
time, stored in `world_rift_bacte` as `kills` and `best_ms`. Stepping between the two areas keeps
the fight; leaving both or warping resets it.

The nearest six ground tentacles get outlines, brightest first, hidden by walls.
The lowest untagged slime in a stack must be 2 to 4.3 blocks wide and within three
blocks of Bacte’s foot height, or yours if his body is missing. Labels use client
health once it drops. Otherwise they count hits, against four, three in phase four and no target in phase five.
A hit is a flash of the body, whoever struck it, so a tentacle others already hit shows how much is left. A wall that
crushes one also makes it flash and does not count (`generic` damage only, as in SkyHanni TentacleWaypoint.kt).
Until the first flash your own attack attempts count, at most twice per second per body. Blobbercysts are marked by name in
[their own feature](#blobbercysts-worldrift_blobbercysts).

Anywhere in the Rift, the arena warning uses the remaining exclamation marks up to
twelve and the median message gap (initially 250 ms, limited to 150–500 ms).
Each line renews the title for 0.6 seconds. The first line and the last second can
each sound once. The Arena outline uses a sample from one second before the warning
when available. After 1.5 seconds of silence the episode ends.

### Not verified yet

Needs recording. Check both area names inside and outside, tag gaps, body changes,
stacking, slime widths and heights, client health and hits per phase. Check the line
rhythm and death at twelve marks, how Blobbercysts appear on the client and whether
the final kill produces `BodyDeath`. Use the optional **Bacte fight** Rift playtest.


## Sun Gecko

In the Time Chamber on the Rift Mountaintop, `world.rift_gecko` starts tracking on a real
Sun Gecko or a filled combo square. Attack a Gecko or fill a square to show the card.
Leaving, changing server or profile, or five seconds without boss and bar clears the fight.
The Modifiers menu counts lime glass blocks in slots 19–25. The opening chat list takes
priority. A divider, twelve lines or two seconds ends that list. Selections are remembered
per profile across warps.

**Next** counts down from ten hits, one fewer for Culmination and one fewer for Time
Sliced with over 150 seconds left. Even nine fills against an eight-hit target shows one
hit left until the multiplier changes. With unknown modifiers you see only the filled
count. **Health** uses the real tag, then the same player's body if available. Revival
adds a second 250 health until a low boss (25 or less) reaches 125 or more or is replaced.
The combo survives that transition. Hold Details for the modifier count and the last
minute of the three-minute damage countdown.

**Inferred** from SkyHanni's six examples, filled squares measure hits and the green
fraction measures remaining combo time. A falling bar at x2 or higher warns once at
one to three green squares and rearms on a rise. The first reading stays quiet. Without
colours there is no meter or cue. A carried Time Shuriken changes the prompt. All actions
are manual. The sidebar crossing 30 seconds warns once per visit.

Under `world.rift_gecko.`, `card`, `combo_cue`, `sound`, `deadline` and `mark_fakes` default
on. Set `warn_at` from 1 to 6 (default 3). Fakes have a question mark on the Gecko line
and a red outline. Enable `mark_real` for green. Walls hide both outlines.
Fight values under `world.gecko_` are `combo`, `hits_left`, `combo_left` (percent),
`health`, `health_max`, `modifiers` (count) and `deadline` (seconds).

### Not verified yet

Use the optional **Sun Gecko** Rift playtest. Check whether Oruo currently offers the
fight, the bar outside fights, green steps and expiry, the modifier chat lines, real and
fake tags and entity types, the sidebar after time runs out and the `TIME_KNIFE` item ID.
No live Sun Gecko recording yet.

## Living Metal Snake (`world.rift_snake`)

In Living Cave or Living Stillness, aim the Frozen Water Pungi at the marked head.
With a Living Metal pickaxe, wait for **Calm** and break the marked tail first.
Carry both tools anywhere in the inventory for both marks. The nearest snake gets
a label without clicking. Walls hide the marks. The card shows blocks left, target
distance and your breaks. Hold details for other snakes and the sample count.
Walking past without the tools shows nothing.

Each new lapis block remembers the block it replaced. A step within 1.75 blocks
extends the chain, preferring a moving head over a calm one. The old head teaches
the body ID. A cell disappears on return to its original block or air. A recently
clicked head gets 300 ms to reappear. The placed-block scan also finds stationary
heads on arrival (`Snake head`, unknown length until movement). Missing heads
expire silently after one second of scans in range.

A new head becomes moving on its first step. Calm starts after 250 ms without
a step, rising to 2.5 times the median movement gap if longer after four gaps.
On resuming, the time beyond that threshold counts as a sample if 0.3–30 seconds.
After three samples the card estimates time left from the median of the last
12 across snakes this visit. At 70% the solo tail turns amber with **switch soon**.

Head and tail marks slide to their next block. The blocks around the nearest snake (up to 1024) are read
to see whether each of its blocks touches air. If one does not, the label turns red with
**Not touching air**, the card shows **No air** and the tail mark goes until it does again.
A snake whose shape is not known yet, or a side outside the read, counts as open. The state is SkyHanni's
(LivingMetalSnakeHelper), the wording ours.

* `enabled`, `marks`, `card`, `solo` and `cleared_line` start on. Only your final
  break gets a cleared line. `moving_line` starts off. `range` defaults to 24
  (8–32), `max_snakes` to 3 (1–6).
* Values under `world.snake_` are `count`, nearest `state` (new, moving, calm, no_air),
  `blocks`, `distance` in metres, median `calm_ms`, learned `body` and `card`.
  Triggers under the same prefix are `calmed` (blocks, distance) while participating,
  `moving` (blocks, calm_ms) with a pickaxe and `cleared` (blocks, by_you).
* Only these areas request scans (24 horizontal, 8 vertical) and a five-tick
  update. Inventory checks run on entry, tool changes and every 40 ticks.
  Changes use a cell index within 32 blocks. Marks retain up to 48 body outlines
  per snake. Area, server and profile changes reset the visit.

### Not verified yet

Record the body ID (wiki suggests blue stained glass), stone or air restoration
on tail movement and breaks, lapis placement on every step, speed and click echoes.
Compare pungi duration across players and snakes. Check Living Stillness and
whether air ever becomes blue glass, which would also get a defense **Break**
mark from `world.rift_metal`. Capture the Living Metal Heart message for rare drops.

### Not in this run

No heart chat reader.

## Blood Effigies (#483)

`world.rift_effigies` is SAFE and on by default in the Rift. In Stillgore Château, the card
shows how many of the six effigies were last seen standing. Each row shows **Break**,
a countdown, **May be back** when the timer expires, or **Not seen**. The title says **None seen yet** until one was seen. The card also appears
when the Effigies sidebar line is present or a timer is running elsewhere in the Rift.
Leaving sight keeps the countdown running. Changing island or server clears observations
and timers but keeps positions. Everything is local. The feature never clicks or sends anything.

**From anywhere in the Château** the symbols of the Effigies sidebar line tell all six: red is broken, grey stands (SkyHanni
RiftBloodEffigies.kt and Skyblocker EffigyWaypoints.java agree). One that was broken before you came shows **within 20:00**, since
nobody saw when; one that breaks while you are there counts down from `respawn_minutes`, and its name tag, once near,
gives the exact time. While the sidebar still shows it broken it is never called back, only **soon**. Another
colour or number of symbols is no reading. A symbol that has not changed says nothing against a tag.

### Data sourcing

We read nearby name tags in Stillgore or within 64 blocks of a known effigy. We estimate the
base two blocks below the tag and round down to block coordinates. The nearest match within
six blocks horizontally and eight vertically wins.

`data/world/blood_effigies.csv` holds the six positions from SkyHanni-REPO (MIT, commit `cf1cf3a7`, notice beside the file, rebuilt with `tools/world/build_places.py`),
numbered as the sidebar's symbols are: SkyHanni and Skyblocker both read symbol n as effigy n. On a
first visit the Château shows all six as `Effigy n ?`, because a position says nothing about its
state. Skyblocker's `EffigyWaypoints.java` has the same six in the same order, six blocks higher (the
top of the column).

A place you learned before (the hidden `learned` setting, `x,y,z` triples separated by
semicolons) wins over the built-in one beside it and takes its number. `forget` goes back to the
built-in ones.

### Settings

Under `world.rift_effigies.`, `hud`, `markers` and the local back `alert` start on.
`sound` adds a ping to that alert. `soon_seconds` warns once when crossing that many
seconds (0, off, by default since #1118, maximum 600). A missing countdown uses `respawn_minutes` (20, range 1–60).
`forget` clears learned positions and switches itself off.

Markers appear only in Stillgore. Outlines and distance labels respect walls. Optional
`beam` for standing effigies and `hide_broken` both start off. The AARRGGBB defaults are
`color_standing` FFFF687A, `color_broken` 80A9B1D6, `color_due` FFFFCD65 and `color_unknown` 80FFFFFF.

### Values and triggers

`world.effigies_known` counts positions. `world.effigies_standing` and `world.effigies_broken`
count observed states. `world.effigy_next_index` and `world.effigy_next_seconds` clear when
no countdown remains. These values are integers. `world.effigies_line` reports sidebar presence.

- `world.effigy_learned` gives `index`, `x`, `y`, `z`.
- `world.effigy_broken` gives `index` and `respawn_seconds` (including the configured estimate).
- `world.effigy_back` gives `index` and `seen`. True means a standing tag confirmed the return.
  True also when the sidebar turned grey. False means the timer expired. Later confirmation does not repeat the alert or trigger.

### Not verified yet

Run `/sbu record` in the Château while breaking effigies. Check the exact standing and broken
texts, number of tags per effigy, height above the block, read range, countdown format, actual
respawn interval, sidebar wording and that its red symbols are the broken ones. The six positions were not checked by us.

The colours come from the experimental `Sidebar.symbolColors()`. This version
leaves out routes, Vampire Slayer mechanics (Twinclaws, Mania and Steak Stake),
healing melons (`rift-melon`), the +2 Rift Damage buff timer and party sharing.

## Dance Room (#548)

The Dance Room card shows the current instruction, a shrinking beat meter and upcoming
steps. It is on by default and rated SAFE. It sends nothing and never changes input.

On the Rift, the sidebar area must match Mirrorverse. The card briefly announces readiness,
then waits for a start or step title. No coordinates are required. The experimental
`TitleShown` event carries plain server text, a subtitle flag and the session time in milliseconds.

Each prompt advances one step. Combined actions stay together. The card learns up to 200
steps per profile directly from titles and subtitles, with no list to download. The total
is the length seen so far. An unexpected instruction replaces the remaining predictions.
An unexpected repeat of the first step counts as a failure and starts the next attempt
at step one. An expected repeat stays in the same attempt. The dance opens with Move four
times, so a repeat of the step it just showed is never a restart.

The meter starts at one second. After three gaps it uses the median of the last eight
gaps between prompts, excluding the pause between attempts. Bass within a beat and the
cheer title briefly highlight the chip. A burp during an attempt signals failure. Sounds
never advance the step and there are no pitch filters. After more than three silent beats
the card stops. Two consecutive attempts ending quietly at the same full length suggest
a finish. This is an estimate, since the server's finish signal is still unknown.

### Values and rules

All values clear outside the Mirrorverse. Under `world.dance_`, `state` is `waiting`,
`learning`, `dancing`, `failed` or `done`. Use `step` (one-based), `now`, `next`,
`total` (when known), `beat_ms`, `best` (profile) and `attempts` (visit).
Rules can listen for `world.dance_start(attempt)`, `world.dance_fail(step, attempt)`,
`world.dance_done(seconds, attempts)` and `world.dance_learned(steps)`.

### Settings

Under `world.rift_dance`, `enabled`, `hud`, `countdown`, `sounds`, `learn`, `hide_title` and
`hide_players` default to on. Set `ahead` to 0–8 (default 3). Turn on `alert_fail` for a brief “Back to start”
alert. Turning off the HUD keeps rule values active. Turning off learning hides predictions
and stops saving. The `learned` text holds pipe-separated labels by profile.

The card has the move in its header, so it stays readable with the card folded.

### Clean-up

`hide_title` leaves out the big title while the card is on screen, and only when every line of the
title is a move, the start or a cheer. Any other title shows, and with the card off or hidden every title does.
`hide_players` leaves other players in the room undrawn, within x −267 to −260, y 32 to 40, z −110 to −102
(SkyHanni DanceRoomHelper.kt).

The Dance Room, the parkour and the Craft Room share one rule. Party members and NPCs always stay.
On entering, the mod asks Hypixel's Mod API once for your party (no command, no chat) and hides nobody until
the answer or two seconds have passed. Leaving brings everyone back.

### Not verified yet

Use `/sbu record` in the Dance Room for one full and one failed attempt. Check the sidebar
area inside the room, title versus subtitle, wording and separators for combined prompts,
start and cheer titles, beat length and acceleration. Identify the sounds on success,
failure and finish, and any chat line or title that ends the room. Compare the sequence
across attempts and players.

### Not in this run

This feature does not check the player's movement, sneaking, jumps or punches, draw a floor marker, ship
a sequence in the data repository or solve other Mirrorverse rooms.

## Mirrorverse parkour (#561)

In the Rift's Mirrorverse, follow the blue target and its numbered label through the Lava Maze,
Upside Down Parkour and Tubulator. Lighter markers and lines show the next few platforms.
The card shows the room, stop, falls, elapsed time and your best on this way. Standing on a
platform partway picks up from there; walking past a room does not start it. The two lava messages reset the guide to stop 1, and a return to
the Tubulator start is inferred from position. A finish stays visible for five seconds.
All markers respect walls. There are no beams, block scans or automated inputs. On a platform
with a known shortcut, a lighter `Shortcut` box marks where the jump lands (`shortcuts`).

### Getting a route

All three rooms are built in: 42 stops in the Lava Maze, 66 in the Upside Down Parkour and 33 in
the Tubulator, with ten shortcuts, in `data/world/mirrorverse_routes.csv`. Source: SkyHanni-REPO
(`RiftLavaMazeParkour.json`, `RiftUpsideDownParkour.json`, `RiftTubulator.json`), commit
`cf1cf3a7`, MIT, notice beside the file. Rebuild with `tools/world/build_places.py`. No download is needed.

The file holds the lowest corner of the platform you stand on and its width: the Upside Down
platforms are two by two. A stop counts within `radius` blocks of the middle of its top, half that
in the Lava Maze, whose lanes are two blocks apart. These are the source's own distances.

**Your own way wins.** To make one, set `record` at the start of a room, finish it and switch back
to `off` (at least two landings). With `own` off the built-in way is used again and yours stays
saved. Each way has its own best time, so a time on one is never compared with another. A clean run
does not replace the built-in way by itself, because a quick touch can miss a platform; an own way
is still replaced by a shorter clean run with the same start and end. With `bundled` off, rooms are
learned as before: fall once in a lava room, then land on at least six platforms and move more than
eight blocks away from all of them after five seconds without a reset. The shared `learned` setting
holds up to 200 blocks per room across profiles.

Compared with Skyblocker's unordered list (`rift/mirrorverse_waypoints.json`): every maze stop lies
on its path; in the Upside Down Parkour it lacks stops 1, 42 (-181 40 -120) and 43 (-185 41 -124), puts stop 24
at z -109 instead of -108 and has two more platforms, (-137 41 -124) and (-133 40 -120); in the
Tubulator it lacks the first stop and the last five along the top.

**Not verified yet:** no position was checked in the game by us. The Tubulator's height is the least
certain: both sources give the same numbers but may mean the block or the space above it.

### Settings and rules

Under `world.mirror_routes.`, `enabled`, `hud`, `line`, `learn`, `bundled`, `own`, `shortcuts` and `hide_players` default on.
During a run other players around the route are not drawn, or within 20 blocks of you while no route is known.
Your party stays (see [Clean-up](#clean-up)).
`ahead` defaults to 3 (0–10), `radius` to 2 blocks (1–4), `color_target` to `FF5B8CFF` and
`color_ahead` to `FF9AB8FF`. Choose `off` (default), `lava_maze`, `upside_down` or `tubulator` for `record`.

- Live values under `world.mirror_` are `room`, `stop`, `stops`, `falls`, `seconds` and `source`
  (`learned`, `bundled`, `recording` or `none`). History supplies `best_seconds` for this way
  and `done_total` across rooms.
- Triggers are `world.mirror_start` (room, source), `world.mirror_fall` (room, stop, falls),
  `world.mirror_done` (room, seconds, falls, best) and `world.mirror_learned`
  (room, stops, how — `run` or `record`).

### Not verified yet

Use `/sbu record` through all three rooms with one fall each. Check both failure lines for
exact wording, colour and whether either room uses the other's line. Measure the teleport
distance, check stable feet height on invisible platforms, slabs and carpets, watch for
Tubulator failure or finish text and confirm the sidebar area throughout. Replay each
recorded route to check marker alignment and resets.

### Not done yet

The manager will fill the CSV after the playtest. Other work outside this run includes
levers, crafting, the Big Brain mirror
puzzle, the skip-button hint, Gunther's race, Wizardman trials and data-repository overrides.

## Kloon terminals (world.rift_kloon)

In West Village, open a terminal and watch the diagonal buttons. This guide only draws
marks. It leaves clicks and tooltips alone and sends nothing to the server.

- **Hacking.** SkyHanni `KloonHacking.kt` identifies both titles and the layout. Each
  server snapshot supplies five targets in slots 2–6. A button turns green when its
  stripped name equals its target. Blue marks follow matching items elsewhere in the
  row. Missing targets skip just their row. The overlay looks up the cached marks.
- **Colour picker.** The same file identifies the picker and checks lore. Within eight
  blocks of a known terminal we mark matching colour words in names or lore and say
  “Pick Red” once per opening. The wording still needs a recording.
- **Progress.** SkyHanni's `rift.area.westvillage.kloon.color` chat example and the
  eight names in `KloonTerminal.kt` identify completions. Each new colour gives a
  line such as “Red terminal done · 3/8” even without a visor or nearby known point.
  The eighth gives one notice. Restoring a profile stays quiet.
- **Visor.** The helmet id comes from `KloonHacking.kt`. While wearing it, the card
  shows progress, the nearest known unfinished colour and distance, and how many
  remaining positions are unknown. Known unfinished points get coloured outlines
  with depth testing. The nearest gets a distance label and beam. Finishing all
  eight or taking off the visor clears the card and markers.

Under `world.rift_kloon.`, `enabled`, `solver`, `color_guide`, `markers`, `hud` and
`done_alert` default on. Hidden `done` keeps sets by profile, including a separate
empty id. Hidden `learned` shares positions across profiles.

Under `world.kloon_`, `done` appears after the first colour, `visor` reports the
helmet, and `left` appears while wearing it. For a known next stop, `next` gives the
colour and `next_distance` updates at half-block changes or on a new target.
`rows_aligned` counts 0–5 during hacking. Triggers under the same prefix are
`aligned` (row 1–5, after the first populated snapshot), `terminal` (color, done,
left) and `all_done` (no fields).

`data/world/kloon_terminals.csv` is empty. SkyHanni-REPO (MIT) names no terminal in its Rift graph (checked
2026-12-24, commit `cf1cf3a7`), and the eight positions in SkyHanni's own code are LGPL-2.1, which we do not take. On confirmation we save the first available feet position for that colour
to 0.1 block when the area is West Village or unavailable. These are approximate
interaction points. The file takes precedence. Unknown points give no picker hint
or world marker.

### Not verified yet

Record both hacking titles, 54-slot size, target and row names, scrolling and the
appearance of finished rows (including glint). Capture picker names and lore, each
of the eight confirmation lines, and check that `SkyblockValues.AREA` reads
`West Village`. Check all eight learned positions in the world.

### Not done yet

After Marc completes all eight, the manager can transcribe the checked
`COLOR@x,y,z` entries from `world.rift_kloon.learned` into the CSV as `RECORDED`.
Only our captures or attributed wiki transcriptions (`WIKI`) belong there. Other
Kloon dialogue, Okron glyphs, Gunther's race and a position command are outside this feature.

## Agaricus Cap timer (world.rift_agaricus)

In Dreadfarm or West Village, aim the Wand of Farming at a brown mushroom. The
last 12 distinct caps keep their own marks when you look away. Walls hide the
labels. Switching tools leaves existing marks visible for three seconds. Leaving
both areas or warping clears them.

A cap shows elapsed time from the observed start of brown, or from first aim
if it was already brown. After three full cycles the timer estimates time left
using the median of the last nine recorded durations on this profile. Learning
requires the server changes into brown and from brown to red, with a wand look
in between. A late first sighting alone cannot teach a duration. If the estimate
runs out, elapsed time returns until the block actually changes.

Only red earns **Harvest** and the optional ping (off by default). The label
disappears when red goes away. SkyHanni's RiftAgaricusCap.kt and RiftApi.kt
identify the blocks, areas and wand. The [Rift guide](game/guides/rift.md)
says to harvest on red. Growth duration and whether sustained aim is necessary
remain **UNVERIFIED**. The optional Agaricus playtest compares both cases.

## Wilted Berberis (world.rift_berberis)

In Dreadfarm, hold the Wand of Farming to start. Marks survive a tool swap for
20 seconds. SkyHanni's RiftApi.kt identifies the areas and `FARMING_WAND`.
Skysoft items.json lists the wand and `WILTED_BERBERIS`. The particle, bush and
donkey signals come from SkyHanni's RiftWiltedBerberisHelper.kt.

- Follow the white moving spark box. After two still firework packets, gold
  marks the closest visible or server-reported dead bush within 1.5 blocks.
  A hollow gold box means we guessed one block below. Marks expire after 600 ms.
- A server change to dead bush records a respawn. A happy villager particle
  over it up to one second earlier never creates a second spot. Group bushes
  within 24 horizontal blocks of the first. After three quiet seconds, keep
  bursts of 3–40 distinct bushes. The latest burst sets the order and size.
  A repeat confirms it. These positions are our own capture.
- Within 30 blocks, follow green, yellow and red in sequence. A break anywhere
  in that order moves the guide to the following bush. A settled spark can
  correct the current target. Clearing the field pauses guidance until regrowth.
  Visits start at the first stored target. Lines and marks respect walls.
- The card shows the target number, distance, session count and measured rate.
  Only inventory gains within two seconds of a break within six blocks count.
  Donkey hurt and death sounds are muted in Dreadfarm, West Village and
  Infested House while outside the gathering activity. No farmland check.

Under `world.rift_berberis.`, `enabled`, `marker`, `order`, `order_alert`,
`mute_sounds`, `hide_particles`, `hud` and `tracker` default on. Particles go once a box marks
a bush: the firework sparks near you and everything within 2.8 blocks of the box. Until then they show. The hidden `learned` setting
stores up to eight fields across visits. Only the first order per field gets
a two-second line. No chat, input changes or outbound messages.

Under `world.berberis_`, values are `active`, `gathered`, `per_hour`, `target`,
`spots` and `distance`. Triggers are `order_learned` (spots, confirmed) on
learning, replacement or first confirmation, and `gathered` (count, session).

**Not verified yet**

Record the wand ID and Dreadfarm sidebar, firework count, spread, height and
cadence, and donkey sound IDs. Check air to dead bush with happy villager
particles and whether one field regrows with gaps under three seconds.
Check the server sends dead bush to air and the item reaches inventory as
`WILTED_BERBERIS` within two seconds. It may go elsewhere.

**Not done yet**

First visits rely on sparks for the order until a burst is seen. The card shows how many bushes the field has, such as
"Field ~21 bushes" (value `world.berberis_field`), from the six fields in `berberis_fields.csv`: SkyHanni-REPO's
`rift/WiltedBerberisLocations.json` (MIT), built by `tools/world/build_places.py` and not checked live. What you see grow in the field replaces it.
The file has no order, so it draws nothing.

## Timite mining (world.rift_timite)

On the Mountaintop, aim the Time Gun at Youngite or Timite. Repeated uses
within 400 ms keep the countdown running. Stop appears on the actual block
change. Auto aims for Timite unless your inventory contains a Chrono Pickaxe.
Passing Timite with that target shows the Chrono requirement.

Only an evolution the client saw starts an expiry clock, even for another
player's ore, up to 48 blocks away, so an ore you walk back to still has its time. While you hold
a mining tool, a pane within 8 blocks that you can see and that was evolved before you came gets
the most it can have left, such as `<5s`. It teaches the mod nothing, and never starts anew. Each stage
starts its own clock. The last seconds show a label and outline, both
occluded by walls. Nothing controls the gun or sends messages.

Hold estimates start at 2.0 and 1.8 seconds, expiry at 31 seconds. Each uses
the median of nine recent samples (holds 0.5–6 seconds, reversion 10–60).
The hidden `learned` setting saves medians and counts to seed the next visit.
Times appear on the card after three observations per stage.

Hold a mining tool or mine within the last two minutes to see available rows.
Only inventory gains within two seconds of your own pane break count.
The tracker keeps session and lifetime totals across area changes. Motes
use the NPC price and Rift Motes bonus at pickup. Unpriced drops still
count toward Highlite. Rates appear after 20 active seconds.

| Setting under `world.rift_timite.` | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Run in the eight Mountaintop areas |
| `hud` | on | Show the session card |
| `countdown` | on | Show the hold label |
| `target` | auto | Auto, timite or obsolite |
| `expiry` | on | Show expiring ores |
| `warn` | 6 | Last 1–30 seconds |
| `range` | 16 | Watch within 6–32 blocks |
| `own_tool` | on | Hide Obsolite marks without Chrono |
| `highlite_line` | on | Two-second line when craftable increases |
| `forget` | off | All clears learned times and returns to off |

Under `world.timite_`, values are `active`, `youngite`, `timite`, `obsolite`,
`motes`, `motes_per_hour`, `ores_per_hour`, `highlite`, `evolving`,
`evolve_left_tenths`, `at_target`, `expiring`, `next_expiry`, `timite_ms`
and `obsolite_ms`. Triggers are `evolved` (to, ms, learned), `mined`
(ore, count, session) and `highlite` (craftable).

Cost is one three-ID watch and at most 64 marks. A mining tool in hand adds one look at the panes within
8 blocks a second, for ores that were evolved before.
One task runs every two ticks during a hold or every second with marks.
With no tool in hand and no marks only a pending card timeout can wake the feature.

**Not verified yet**

Record the light-blue, blue and provisional purple panes, four-tick use
repeats, actual stage durations, expiry and whether Obsolite restarts it.
Check inventory versus sacks, the 32/32/16 Highlite recipe and any chat
for evolution, expiry, wrong tools or Rift time from Timite.

**Not done yet**

Sacks and automatic stop. Rift time is the card right above, and `/sbu tracker reset` starts a new session.
The session stands still while the trackers are paused.

## Punchcard and Craft Room (`world.rift_crafting`)

The first successful punch opens the Punchcard. It shows distinct players against
the limit (normally 20), total Rift Time gained and how many players here are left.
Hold HUD details for up to ten names, the remaining number and any repeat attempts.
An empty parsed roster hides the count. If everyone listed has been punched, details
say so. A full card disappears and gives one short line with any observed gain.

SkyHanni PunchcardHighlight.kt supplies three chat examples. PUNCHCARD gives the
name and seconds directly. AWKWARD adds a repeat without guessing the target.
UH OH supplies the cap even if tracking started late. Only observed gains count.
The book starts fresh on Rift entry, server change or profile change. Nothing persists.

After a punch, the card checks the Players column every ten ticks while space remains.
It reuses the Diana player pattern and bounded row cache on changed tab snapshots,
excluding self and punched names case-insensitively. Entity demand for self ends
with the first nonblank name. No artifact check or click tracking is needed.

While the card has room, players in sight whom you have not punched yet get an outline, the nearest one
brighter: at most 24 within 32 blocks, never through walls, and never NPCs. It starts with the first punch, ends with
the full card and rests in the Craft Room. SkyHanni tints players through a render hook; ours leaves them as they are.

In Mirrorverse, feet inside x −117 to −108, y 51 to 58, z −128 to −106 enable a
body watch for zombies, slimes and cave spiders. Bodies at or behind z −116.5
reflect to z′ = −233 − z. The outline keeps the body's dimensions. A label uses
the matching mob's name and health, falling back to species and rounded client health.
Both respect depth. Entry checks run every ten ticks. Inside, every two ticks we
take the nearest 16 qualifying bodies and redraw only for a changed ID, box rounded
to tenths or label. Leaving drops the marks and watch.

All settings default on under `world.rift_crafting.`. Use `enabled` for the feature,
`card` for the HUD, `outline` for the players, `left_here` for lobby names and count, `full_line` for the alert,
`craft_room` for marks, `craft_names` and `craft_health` for label parts and `hide_players` to leave
other players in the Craft Room undrawn, never your party (see [Clean-up](#clean-up)).

Values under `world.` are `punch_max`, `punch_count`, `punch_seconds`, `punch_left_here`
(when known), `punch_full`, `punch_card` and `craft_mobs` (in the room only).
Triggers are `world.punched` (name, count, max, cumulative seconds), `world.punch_full`
(count, seconds, even when muted) and `world.punch_repeat` (count).

### Not verified yet

Record the icon (none, ф, U+E020 or seconds suffix), whether the gain is always
25, rank brackets and possible trailing name glyphs. Confirm visit versus server
reset and the limit number. Check the room bounds, wall, mob types, hit positions
and whether mobs carry SkyBlock name tags.

### Not in this run

No player tint, mob models, Tiny Hammer steps or ingredient counts.
No reference reads the recipe text. There is no manual reset command.

## Treasure Hunter and Hungry Hiker (`world.barn_clues`)

In the Mushroom Desert, the first recognized riddle opens **Barn clues**. Both
NPCs' original lines stay in chat. Hold the details key for the full treasure
hint and counts of unmatched hints or requests. Unknown lines alone never open
the card. Both rows stay through a trip to another island and come back in the
Mushroom Desert, until they expire. They belong to the profile that heard them.

- `[NPC] Treasure Hunter: There's a treasure chest somewhere in a small cave in the gorge.`
  gives **Gorge cave** and its distance. Each new known hint replaces the
  last one. An unanswered hint expires after 30 minutes.
- `[NPC] Hungry Hiker: The food I want is from a cow.` gives **Steak** and
  **Carried** or **Not carried**. The reminder starts with `I asked for food that is`.
  We check the display name ignoring case, including Cooked Beef and Melon,
  or a matching vanilla icon ID. A new request refreshes the row for ten minutes.
  Losing the last matching item within five blocks of the conversation clears
  the row. This can mistake dropping the food for a hand-in.

The 23 riddles in `features/world/src/main/resources/data/world/treasure_hunter.csv` have the positions of Skyblocker's
`TreasureHunter.java` (commit `32ed6346`, LGPL-3.0-or-later, notice beside the file), joined by the riddle's text with
`tools/world/build_places.py`. The place names are ours. Rows of our own with source `RECORDED`, or `WIKI`
(by hand from [Treasure Hunter](https://hypixel-skyblock.fandom.com/wiki/Treasure_Hunter), CC BY-SA), win: the script keeps them.
SkyHanni-REPO's Farming Islands graph (commit `cf1cf3a7`) has no treasures, but its people and areas fit: the
animal collector's place is one block from Spaceman, the shepherd's five from Shepherd.

A temporary waypoint, beam, label and block
outline appear automatically. The card shows rounded distance. Within four
blocks sideways and six up or down, **Treasure around here · Gorge cave** appears once for that example.
The marker and row stay for another 60 seconds to allow digging, then go, found or not. A right click on a chest within three blocks of the marker ends it at once.
**Not checked live:** that the treasure is a chest block. If it is something else, only the timer ends it.
Before a riddle nothing shows.

All switches under `world.barn_clues.` default on. `enabled` controls the feature,
`card` controls the HUD, `treasure` and `hiker` control each solver, `marker`
controls world guidance and `arrive_line` controls the arrival notice.

Under `world.`, values are `treasure_place`, `treasure_target` (x y z),
`treasure_distance` (blocks), `hiker_food`, `hiker_carried` and `barn_card`.
Triggers are `treasure_hint` (place, known position flag `known`),
`treasure_arrived` (place) and `hiker_wants` (food, reminder, carried).

Two anchored chat patterns feed table lookups. Distance updates every ten ticks
only for positioned targets. The inventory check runs on request and every
20 ticks while open. Shapes stay fixed between target or setting changes.

### Not verified yet

- Record both prefixes, optional ✆, trailing spaces and any additional hints or foods.
- Capture the found-treasure and thank-you lines, plus the dug block for each hint.
- **None of the 23 positions is checked live by us.** Check them and whether each NPC repeats daily, per visit or only once.
- Check Steak versus Cooked Beef, Melon Slice versus Melon, whether a hand-in
  removes exactly one item and how reliably the five-block estimate clears the row.

### Not in this run

Learning from a dig, completion detection, chat rewriting,
clickable waypoints, a guide line and languages beyond English remain out of scope.

## Glowing Mushrooms (`world.glowing_mushrooms`)

In the Glowing Mushroom Cave on the Farming Islands, centred server entity effects
flag possible mushrooms for three seconds. Every five ticks we check the nearest
24 of up to 64 recent positions. Only red or brown mushrooms with a clear line
to an open face get blue outlines, contribute to values or fire a discovery rule.
An occluded mushroom can reappear without repeating the rule. A block change
away from a mushroom clears it immediately. A click alone changes nothing.
Leaving the area or changing server, island or profile clears all positions.

**Needs recording.** Check the sidebar spelling, packet position (especially the
unconfirmed 0.1 Y offset), count and rate, whether players or potion clouds also
produce centred effects, and the block change when picking a mushroom.

## World text checks (2026-12-17)

The [pattern tables](game-state.md) identify the reference for each plain-text match.
The Enigma page can get its zone from “To Rift Guide ➜ Wyld Woods”. Both Guide readers
recognise “✖ Not completed yet!”. Record completion lore, Guide counts, collapse warnings,
Crux display names, spade names and warp lore using the playtest checklist.

Diana counters accept chains of any length. Rare drops and coin digs stay out of
creature counts. The mob reader understands both legacy ✿ and ✯ and the pack equivalents
U+E07E and U+E01A. The fight tracker ignores named hit counters from mobs other than King Minos.

## Diana burrows (#405)

`world.diana_burrows` is SAFE and on by default. In the Hub during the Mythological
Ritual, hold an Ancestral, Archaic or Deific Spade to scan. An unknown mayor perk
allows scanning. A known inactive perk stops it. The markers show places the client
has seen, never mobs. The feature sends nothing to the server.

**Only for people who hunt (#1118).** Rare mobs of others, the mob info card, the lobby alert,
shared spots and the gear panel stay silent until this profile has held one of the spades or had
a Griffin out once. A walk through the Hub during the event shows nothing.

### How it finds burrows

We see individual particles before our render limits. Within 40 blocks we average
nearby enchant particles and look for at least eight across two puffs at least half
a second apart. A sideways spread check rejects fixed emitters and diffuse noise.
Nearby kind particles vote once per puff. Two votes and a two-thirds majority give
a kind. Changing it takes a lead of three votes. Until then a plain Burrow marks
an uncertain find. This works without assuming a packet count or spread.

Smoke at the block or a dig message within four blocks clears a marker. We ignore
that block for two seconds. Putting the spade away keeps markers and ends the watch
after three seconds. Silence counts only after three continuous seconds within 28
blocks with the spade out and four seconds without enchant particles.

**Your finds wait for you.** Burrows belong to the player, not to a lobby (SBO and
Skysoft keep them too), so markers, guesses and steps come back when you return to the
Hub, also in another lobby. What is gone clears itself after three seconds beside it.
A burrow nobody saw for 30 minutes goes. Poof, another profile, the Alpha network, the
end of the ritual and turning the feature off clear everything. A game restart does too.

Follow the line to number one. The marks say kind, step and distance, so the Burrows card rests. It comes up when a cast
failed, when no spade particles can be read, and to say where to cast next. With the details key, or without names on the marks,
it shows the next kind and direct distance and counts every confirmed burrow by kind. Sphinx, rare mobs, the Griffin check
and shared mobs take turns at its place, in that order. The marker limit only
controls how much of the route you see.

### Route

With two or more stops, the numbers include every known burrow and the current
guess. The card shows stop count and total cost in seconds or metres. If a
warp helps on leg one, the key **Use the suggested warp** (Controls, not set at first) takes it. Nothing on screen names
it (Marc, 2026-12-28). Each deliberate press goes through the shared rate gate and sends at most one
command. The value `diana.route_warp` still works in `/sbu key set 1 warp {diana.route_warp}`. There is no retry.

Under `world.diana_burrows.`, `route` defaults to `planned`. It minimises the
weighted sum of arrival costs, so a nearby group can come before a closer isolated
stop. The search is exact through nine stops before stability and chain
preferences. Larger sets use up to three passes of reversals and single-stop
moves. `nearest` restores the old greedy 3D order without warps and its
three-block and 15% switch thresholds.

- `ignore_height` defaults on. The guess costs its uncertainty radius extra.
  `chain_end_last` defaults on and can move an end behind up to five following
  stops within 100 blocks if the route grows by at most 30 blocks.
- `route_warps` defaults on. `route_warp_list` starts at
  `hub,castle,da,wizard_tower` and accepts comma-separated Hub aliases.
  Every flight longer than `route_warp_min` (60) can use a cheaper warp.
  In blocks mode cost is `route_warp_cost` (100) plus distance from landing and 10 more for
  Crypt. Both settings allow 0–300 blocks. Locked destinations are excluded.
  [Warp suggestions](#warp-suggestions-worldwarp_suggest-464) supplies manual
  and learned landings, in that order. SBO coordinates fill gaps except for
  Elizabeth and Carnival, which need a known landing.
- A new first stop must improve weighted mean arrival cost by both `route_gain`
  (10%, range 0–50) and `route_min_gain` (10 blocks, range 0–100). The same
  margins apply to a competing warp on the first leg. Missing stops and
  unusable warps release immediately. The tail can change independently.
  Movement under three blocks reuses the plan while inputs stay the same and the suggested warp remains useful.

`diana.burrow_next` and `diana.burrow_next_distance` track stop one.
`diana.route_stops` and `diana.route_length` give stop count and rounded total
leg cost. `diana.route_warp` and `diana.route_saving` give the first warp id
and blocks saved only when suggested. All four route values clear below two
stops, off the Hub or outside the ritual. `diana.route_warp_suggested` gives
`warp`, `kind`, `saving` and `distance` once per stop and warp. The first
multi-stop plan after activation, server or island change is silent. Optional
`alert` and `sound` use the existing throttle. Both default off.

### Travel times

`world.diana_burrows.route_cost` defaults to `time`. Each flight costs
1.02 s plus 0.0061 s per block times your factor (initially 1, range 0.5–3).
Warping adds the destination's delay before flying from its landing. Starting
delays from SBO TravelTime.kt are Hub 0.43 s, Castle 0.79 s, Wizard Tower
1.43 s and 1 s elsewhere. The cap is 2.5 s. Every leg uses these costs.
Block margins and guess uncertainty convert at your current per-block rate.
`blocks` restores the original distance planner without age weighting.

**Hills and trees.** Every leg in the Hub also pays for what stands in the way: 0.0075 s per block of ground
more than 8.5 blocks above the straight line, and up to 0.38 s when the end lies under tree tops. Both follow
your flight factor. The map (`data/world/hub_surface.bin.gz`) and the costs come from SBO (Apache-2.0,
licence beside the file). So a warp to the far side of the mountain wins sooner than plain distance says.

With `learn_travel` on (default), each numbered non-final dig starts a
20-second watch. Every two ticks it records feet, using the first sample
within 5.5 blocks of the next dig for arrival. A horizontal jump over 15
blocks ending within three blocks of a known Hub warp's landing, also one the
route may not suggest, teaches its delay after subtracting flight time. Other trips need 40 horizontal blocks.
Changing server or island, coming within 20 blocks of a tracked rare mob
or turning learning off cancels the watch. Each estimate moves 0.1 toward
the measurement for its first ten samples, then 0.02 for flight or 0.05 s
for a warp. The `diana_travel` tracker saves estimates per profile, with
Alpha separate. Session reset leaves those labels intact.

`route_age` defaults on. After `route_age_free` seconds (60, range 0–600),
each further `route_age_double` seconds (180, range 30–1800) adds one to
the stop's initial weight of one, up to three. Weight affects order only.
`diana.route_seconds` gives rounded time for two or more stops in time mode.
`diana.route_saving_seconds` appears with a time-mode warp. Length and saving
stay in equivalent blocks, excluding fixed flight starts. `diana.travel_trips`
appears after one learned trip and `diana.fly_speed` gives blocks per second
after five flights.

Live check pending. Record flights and each warp to check starting costs,
Castle, DA, Wizard Tower, Crypt and Museum landings, and whether `/warp hub`
inside the Hub changes server. There is no terrain penalty map.

### Settings

Under `world.diana_burrows.`, `outline`, `beams`, `numbers` and
`hud` start on, `mark` ([marks](marks.md)) with the name. `line` and `filled` start off. Beams appear beyond
`beam_distance` (8 blocks, 0–64). Only the next burrow has a beam; `beams_all` (off) gives every one its own. `max_markers` defaults to 10 (1–30).
`color_start`, `color_mob`, `color_treasure` and `color_unknown` accept RRGGBB or
AARRGGBB. Leave them empty for green, pink, gold and pale blue respectively.
`alert` enables a local notice once per find, at most every two seconds.
`sound` adds a ping to that notice. Both start off.

### Values and triggers

`diana.burrows_known` counts every kind. Subtract `diana.burrows_start`,
`diana.burrows_mob` and `diana.burrows_treasure` for the unknown count.
`diana.burrow_next` gives `start`, `mob`, `treasure`, `unknown` or `guess`.
`diana.burrow_next_distance` gives whole blocks. Both clear without a target.
`diana.burrow_found` gives `kind`, `x`, `y`, `z` and `distance`, firing again with
`from=unknown` when a plain marker gains a kind. `diana.burrow_cleared` gives
`kind`, `x`, `y`, `z` and `reason` (`smoke`, `dug`, `died` to its mob, or `gone`).

### Spade guess

Use any of the three spades in the Hub during the ritual. For three seconds the
feature watches the server's dripping lava packets before random spread. The
first point usually reveals the server's aim. The next points narrow down the
end of the curved flight path. When just one block matches, usually after two
or three points in tests, **Guess** outlines it. The marker stays there while
new points agree. After eight points without a match, a cubic fit can instead
show a flat search area. **Guess ~6** means an estimated six-block radius.
Noise can put the burrow outside that area, especially on long trails.

When several blocks still fit, those players have dug burrows on come first (`burrow_frequency.bin.gz`, SBO,
Apache-2.0: about 18,000 blocks of the Hub and how often a burrow is on each). That names one block sooner, also in
chunks you have not loaded. If none of them is on the list, all of them stay possible.

The guess joins the numbered route, line and Burrows card without increasing
the counts. A find within three blocks takes its place. For a search area a find within the area does,
and so does a burrow that first shows up after the cast within 50 blocks of it (distance: Skysoft). A dig within four
blocks or three continuous seconds within 28 blocks holding the spade with
particle detection working clears it. A successful new guess of the same chain replaces it.
A failed cast leaves it alone. **Every running chain keeps its own guess**: an arrow or
cast for one chain leaves the guesses of the others on the route. A guess ends with its
chain, one without a chain after ten minutes. A search area does not survive leaving the
Hub, and nothing survives the end of the perk. For 1.5 seconds after each
trail point, lava within half a block of it cannot vote for Treasure.

An exact guess is checked against the ground by itself, without an arrow: the same rule
as below for the one block it names. Ground that cannot hold a burrow clears the guess with
`diana.guess_cleared` reason `invalid` and the hint **Use the spade**. An unloaded column
stays possible.

With `cast_advice` (on), the card says where the next cast can still find something new:
**New burrow: cast here** or **cast from Castle**; the key for the suggested warp goes there. It appears outside a chain, after a cast
that pointed at a burrow you already had, or once nothing is left to dig. Outside a chain the
spade points at the burrow nearest to you (measured by SBO), so each cast also rules out the
ground closer to you. Places are weighed by how often burrows are on the ground that is still open around them.
Only your own casts, the burrows already marked, that list and the known warp landings count. Nothing is revealed or sent.

With `all_chains` (off, for players who want all seven chains before they dig) the card says so from the start and goes on until
seven burrows or guesses are known, or four casts in a row bring nothing new. Until then each guess stays on the route
instead of making room for the next. It begins again when a chain is finished and rests inside one. SBO's **Look For Max
Chains** also picks places between the warps to fly to; ours names only where you stand and the warps.
`diana.cast_from` holds `here` or the warp.

Under `world.diana_burrows.`, `guess` starts on and an empty `guess_color`
uses pale purple. Existing display and alert settings apply. The optional
notice shares the two-second throttle. While a guess exists, `diana.guess_distance`
gives whole blocks, `diana.guess_exact` indicates a unique match and
`diana.guess_radius` is zero for exact matches. `diana.burrow_guessed` fires
on placement and `diana.guess_cleared` on removal except silent resets. Its reason is
`chain` when the chain ended. The values follow the newest guess.

### Arrow guess

After a non-final dig (or a dig with no step count), the existing dug message
opens a four-second dust watch. The arrow starts two blocks above the dug block.
If the tracker missed it, we accept a block-aligned start within six blocks of
the player. We check 20 points spaced 0.1 block apart and two head points 0.08
from the neck, all in one band, with a 0.005 block tolerance. Redraws of the same
ray are ignored for 18 seconds. A final dig closes the watch.

| Dust offsets | Distance in whole blocks |
| --- | --- |
| (0, 128, 0) | 0–117 |
| (255, 255, 0) | 112–282 |
| (255, 0, 0) | 281–600 |

**The distance in words.** The arrow's color means distance, but players read it as the kind of burrow. So the words stand
over the arrow: **Near · up to 117 blocks** (green), **Medium · 112 to 282 blocks** (yellow), **Far · over 280 blocks** (red).
They go with the next dig, 12 blocks away, or after 18 seconds. `arrow_words` starts on and needs `arrow`. The
value `diana.arrow_range` gives `near`, `medium` or `far` for the same time.

From the dug block centre, follow the shaft direction in 3D to the measured Hub
boundary. Step by whole blocks along the shortest axis spanning at least a block.
Keep in-band block centres within 0.00001 block of the line per block travelled.
Blocks on a mapped grass block of the Hub are tried first, the others only when none of those is left.
Only the nearest remaining candidate joins the route. **Guess 62%** says how
likely it is, from how often burrows are on each block that is left; the most likely one leads, not the nearest. On
ground nobody is known to have dug on, **Guess 1/3** shows its position among the alternatives. A unique candidate sets exact. All arrow stops have
zero radius.

Every four ticks we check the current candidate and up to 31 more. Unloaded
columns stay possible. Loaded columns need a grass block with air, short or tall
grass, fern, dandelion, spruce fence or leaves above. Invalid ground or an empty
close scan advances the marker silently. Finding a burrow, digging the next step or
the end of the chain ends the prediction. For a waiting guess of another chain we check
eight columns.

A spade cast narrows the list to matching exact fits, even when several fit the
trail. An area keeps candidates within its radius plus one block. A single match
is exact. Disjoint ambiguous fits or areas leave the arrow alone. A conflicting
unique spade block takes over.

Under `world.diana_burrows`, `guess` enables guesses and `arrow` enables this source
by default. Both use `guess_color`. With `alert` enabled, **Arrow guess N m** shares
the two-second throttle and appears at most once per arrow. An empty result shows
**Use the spade** on the card for ten seconds if no guess remains.
`diana.guess_source` reports `arrow`, `spade` or `both`. Only multiple remaining
options publish `diana.guess_candidates`. A move fires `diana.guess_cleared`
(also `invalid` or `replaced`) before `diana.burrow_guessed` with `source` and
one-based `candidate`.

### Chains

The Burrows card shows **Chains 3/7** only alongside an existing display. Each counted
dig advances one of up to seven chains of any length (4 to 10 with spade and Erudite). We use the removed marker's
block or the player's feet. The nearest prediction with the right step and total wins,
even if far away. Without a prediction we use the oldest chain at the preceding step
with the same total. Otherwise we start a chain, dropping the oldest at capacity.
A counterless dig still clears its marker but doesn't advance progress.

A dig clears that chain's predictions. A non-final dig links the next arrow's candidates
within five seconds and the latest spade guess until another counted dig. A spade
within ten blocks of a prediction adds no duplicate. Non-Start markers inherit the
nearest step within ten blocks. Unrepresented steps disappear. Each chain expires
30 minutes after its own last dig.

After a creature spawns, your death within five minutes fails the linked chain
(or the oldest if unknown). A dig within four blocks resolves that fight.
Diana's Poof, profile changes and deactivation clear everything silently. A lobby
change keeps progress and predictions but drops the fight and the spade link: the next
cast points at the nearest burrow, not along the last chain. Closing the game keeps progress too: every chain is saved per
profile and comes back with its own clock running on. Its guesses do not come back.

After a chain ran out, the spade still points once at its next burrow, where nothing is left to dig (seen by SBO,
`ExpiredChains.kt`). The mod keeps the arrow targets of the last chains. A cast that lands on one gets no marker, and guesses
of chains that still run stay. With none left the card says **Use the spade**. The next cast there counts again.
The observed chat keys are `chat.diana.markers_dug`, `chat.diana.creature_dug`,
`chat.diana.own_death` and `chat.diana.burrows_cleared`.

Under `world.diana_burrows`, `chain_step` shows **Guess 1/3 · 3/4** and
`chain_end` highlights final stops. Both default on. Set `color_chain_end` to
override blue. Optional `alert` uses the shared two-second throttle for **Chain done**.
Rules get `diana.chains_active` above zero and `diana.chain_next_step`,
`diana.chain_next_length` and `diana.chain_next_end` for a known first stop.
`diana.chain_dug`, `diana.chain_finished` and `diana.chain_failed` report progress.
`diana.burrow_found` includes `step` when known.

**Other blocks.** An arrow can fit several blocks. The likely one is marked; `arrow_others` (off) outlines up to
twelve of the rest in grey.

**No trail.** At a low Hypixel particle setting the spade shows nothing and no guess is possible. After three casts without a
trail, one line per game start says **No spade particles · try /pq extreme** (`particle_hint`, on). Casts while a burrow or a
guess is known do not count: the spade stays silent next to a burrow. The mod never types that command. The setting's name and
command come from Skysoft and SkyHanni (`DianaFixChat.kt`); not checked live.

**Line.** `line` is on by default and starts at your body, clear of the crosshair, so it does not lag on a fast flight.
`rare_focus` (off) hides all burrow markers while a rare mob is near you or a shared one is marked.

### Spade reminder

After a chain finishes in the Hub during the Ritual, **Chain done · use your spade**
appears once above the action bar. You have 1.5 seconds to cast first. A known
fight delays the check until the mob is gone, up to one minute from the finish.
A cast, a new burrow dig, death, a profile change or leaving the lobby cancels it.

Under `world.diana_burrows`, `spade_reminder` starts on. Skip the line when the
route already leads to another active chain or a marked burrow, open guess or
remaining arrow target is within `spade_distance` (90 blocks, adjustable from
0 to 300). With `cast_advice` on, the same line can suggest **cast from Castle**
or another better spot. Existing cast advice takes priority. `spade_sound` adds
an optional ping and starts off. **UNVERIFIED** how soon a new cast works after
the last dig. Check this in the optional Burrow chains playtest.

### Behind a dying mob

Hold a spade near a burrow as a mob falls. The normal outline stays and the
fill switches to the parts you can still aim at. If none remain, the label
adds **step aside**. The patches respect walls even with through-walls markers.
You still aim and dig yourself. No clicks change.

`world.diana_burrows.open_faces` starts on. It checks the three nearest
finds or exact guesses within seven blocks, then applies your block reach.
What a body or a wall hides is cut from each exposed face along its exact edges, for blocks that are not full cubes and at the
round edge of your reach too. Buried sides stay unmarked and invisible bodies are ignored. While covered, the
nearest affected burrow supplies `diana.burrow_covered` (true) and
`diana.burrow_open_percent` (whole percent of the visible area still open).
Both disappear with the cover. There is no trigger.

### Not verified yet

Use **Burrow behind a dying mob** (`diana_faces`) to check whether Hypixel
keeps bodies for all 20 ticks, whether player-type mobs reach zero health
on the client and whether the server accepts a dig past the body.

Record **Burrow chains** (`diana_chains`) to check counter colours and spacing,
(n/8), lowercase “burrow” on completion, each mob's death wording, whether positions
survive lobby changes and whether a final Treasure takes one dig.

Run **Arrow guess** (`diana_arrow`) to check dust count, speed, offsets, rounding,
head points, timing relative to chat and redraw frequency. Check cover above
burrows and how often distant chunks are unloaded in the 281–600 band.

Run the **Spade guess** playtest for all three spades. Check count 2, speed
−0.5, spread, point count, ~100 ms intervals, first point one block from the eye,
block versus air rotation and failed casts (mana or cooldown). Compare Treasure
packets nearby. Verify the 19 segments through t = 0.95 and 1.8875 step length
against live packet positions within 0.0001 block. Packet details need separate
observation alongside the recording.

Use `/sbu record` while digging several chains with the spade out. The fact
recording captures chat. Particle ids and positions need separate live observation
because `ParticleSeen` events are absent from the fact log. Check each
kind's particle ids, counts per puff, scatter, height above grass (`BLOCK_BELOW`)
and repeat interval. Check whether every dig produces large smoke, the exact dig
and chain completion messages, whether combat crits or the spade trail reach
clusters, and how vanilla particle settings affect detection.

Spade trails (`diana-spade`, #952) now supplement nearby detection. Outside
#405 are triangulation and echo lines,
rare mob alerts and sharing (`diana-rare`, `diana-share`), markers after a game
restart and any key to dig. See [Spade music](#spade-music-worlddiana_spade_sound)
for sound filtering.

## Spade music (`world.diana_spade_sound`)

A spade can accidentally start a slow background track that lasts minutes.
With `world.diana_spade_sound.enabled` on (default), the client blocks new
positional plays of 32 Minecraft 26.4 music IDs in the Hub while Mythological
Ritual is active or unknown. A spade in hand, hotbar or backpack qualifies.
The filter stays on for five seconds after removal. Leaving the Hub or a
confirmed inactive ritual ends it immediately.

Minecraft plays its own soundtrack relative to the listener, so it passes
through. Turn on `world.diana_spade_sound.discs` (off by default) to also
silence the 23 known disc IDs, including other players' discs. Any positional
play of a listed ID matches, whatever its source or pitch. Nothing is sent.

`diana.spade_music_available` reports playback hook health.
`diana.spade_music_active` requires a working hook and an installed rule.
`diana.spade_music_muted` counts stopped plays since game start across warps
and disc setting changes. It is absent at zero. No card, alert or trigger.

**Not verified yet.** Which IDs Hypixel sends, whether they include discs,
whether the bug occurs outside Diana's term and whether a play can arrive
more than five seconds late. Use the optional Spade music step and compare
what you hear with the count. `/sbu record` does not capture sounds.

## Diana rare mobs (#417)

`world.diana_rare` is SAFE and on by default. It watches for Minos Inquisitor,
Sphinx, Manticore and King Minos. The mob read and dig listener run only in the Hub
when the Mythological Ritual is active or the mayor is unknown. Common creatures
are ignored. All alerts stay local. Nothing sends a message or command or writes
coordinates into chat.

### How ownership works

Your rare dig line counts immediately, even if the creature never appears. The
first mob read establishes which creatures were already there. After that, a new
matching creature within 15 blocks of your feet at the dig is a candidate for
8 seconds, or 90 seconds for a Sphinx to allow for its question. We compare
arrival distances for one second after the first candidate, up to the deadline.
The nearest is yours if it leads by at least 3 blocks or is alone. A closer tie
leaves all candidates marked **maybe yours**. An explicit owner tag takes priority.
When your own creature goes into a cocoon ("CAUGHT! You cocooned ..."), the one that hatches there within
16 seconds is yours too, and does not count as another dig. From one that was only **maybe yours** it is maybe yours again.
**Nearby** makes no claim about party membership.

The card follows the nearest open encounter. A reported death means **Killed**,
regardless of who hit it. After five seconds without a sighting, the result is
**Gone** within 24 blocks of the last position or **Left behind** farther away.
The card keeps the result for ten seconds. A server change clears encounters.
Only confirmed and possible own kills count toward the session total.

### Settings

Under `world.diana_rare.`, `alert_own`, `title` and `sound` default on. Turn off
`title` for a line instead. `alert_other` gives one line per nearby id in range.
`sound_other` and `alert_end` default off. `hud`, `outline` and `others`
default on, `mark` ([marks](marks.md)) with the name. Turning off `others` hides nearby creatures from the card and markers
while ownership matching continues. `range` defaults to 32 blocks (8–64).

Blue means yours, purple means uncertain and gold means nearby. Override
`color_own`, `color_maybe` and `color_other` with RRGGBB or AARRGGBB. Labels and
outlines respect walls. A tag without a body gets only a label. Add comma-separated
exact names in `extra_names` for future creatures, ignoring case and an optional
tier word. They share the kind `other_rare`.

### Loot share damage

On a nearby or uncertain Inquisitor, King Minos, Manticore or Sphinx, the Rare mob
card and label estimate your melee progress toward a share. At the default target,
`~64%` means damage worth 0.64% of maximum health. The target is **1% of maximum
health (SBO and Skysoft, unverified)**. Change `lootshare_percent` from 0.1 to 10.
`~Secured` and the label suffix `share ~ok` are estimates. Only a newly counted hit
can cause the quiet line. Turn off `lootshare_alert` to silence it or `lootshare` to
stop counting. Neither a party nor an outgoing message is needed.

Each local attack can claim one new damage number within five blocks of the body
or click, for 900 ms plus one 200 ms read. Existing stands are excluded. A click
can precede the first sighting by one second. An unknown id can match a single
rare within 1.5 horizontal blocks. Known neighbours cannot. The nearer pending
fight gets the number. Excess numbers make the estimate contested and only the
smallest count. This undercounts Ferocity and multi-hits. A missed swing can
still pick up another player's splash. Ability and arrow hits are not tracked.
Skip the King hit phase without current health. Without maximum health only
damage and contention are known. Damage is capped at maximum health. A new id
of the same kind within three seconds and eight blocks can inherit a missing
body's total unless killed. A confirmed own spawn loses its estimate.

**Players in the way.** `hide_players` (off) leaves other players within about 5 blocks of the nearest rare mob in
range undrawn. Party members stay; it asks for the party first and waits up to two seconds for the answer.
`players_look` set to `fade` draws them see-through instead, at `players_opacity` percent (30, from 15 to 70). It uses the
same see-through drawing as the other fading features and costs nothing while it is off. A player whose
profile is not known yet stays whole (#1504).

**The other mobs.** `common` (off) outlines every other Diana mob in `color_common`: `yours` takes the ones you dug up
or hatched, `all` every one while you take part in the ritual. Outline only, within `range` and in plain sight: no
name, since they carry their own tag, no line and nothing through walls. A mob is yours when it appears within 8
blocks of your dig line, from 1.5 seconds before to 3 seconds after it, or 16 seconds after your cocoon (#1504).

**Range on the ground.** `lootshare_ring` (off) draws the 30 block share range around the nearest rare mob.

With fishing loot share enabled, a LOOT SHARE message and a qualifying kill
pair oldest first within five seconds in either order. Unrelated shares can
coincide. The result trigger compares the estimate with that observation.
Record both strong and weak assists with a friend. Check the threshold, Hub
message, Griffin requirement, ability and arrow eligibility, King hit phase,
Sphinx body id and click delay. Capture video as well because `/sbu record`
saves tags and chat but omits attacks.

### Loot share of the party

In a party the Rare mob card counts who is ready, such as **Party loot 2/3**, and names those without a report (one on the row,
all when you hold the details open). The row
appears once a member reports, or when you dug the mob up or have the share yourself. It is green when
everybody is ready. Read from party chat only: `[SBO] Lootshared …!` and lines ending in `[SBO-LS]` (SBO), `Loot share
secured!` (Skysoft and ours) and a shared place with the name of a rare mob, whose sender dug it up (SBO's rule). A
report counts from 30 seconds before the mob comes into sight until it dies. **No report** is not "no loot share": a
member without a mod never reports. Members in another lobby are left out. A server change forgets everything. Before the
official roster has arrived the row says only how many reported.

When your own share is ~secured, the [Share key](everyday.md#share-key-everydayshare) offers `Loot share secured!` to the
party. Nothing is sent without your press, and the offer ends with the mob. Set `lootshare_report` to `sbo` for a line
that SBO counts (it ends in `[SBO-LS]`; Skysoft does not know that one) or to `off`. `lootshare_party` turns the row off.
Not checked live: both mods' lines in a real party.

### Values and triggers

The nearest displayed open encounter supplies `diana.rare_kind` (`minos_inquisitor`,
`sphinx`, `manticore`, `king_minos` or `other_rare`), `diana.rare_owner` (`own`,
`maybe` or `other`), `diana.rare_health` when known and `diana.rare_distance` in
rounded blocks.
Session totals are `diana.rare_own_session` and `diana.rare_kills_session`. They survive
warps and start over with another profile or when the feature is turned off.

Rules can use `diana.rare_dug` (kind), `diana.rare_seen` (kind, owner, distance and
optional health), `diana.rare_owner` (kind and owner on decision or change) and
`diana.rare_ended` (kind, owner, outcome and seconds since first sighting).
Outcomes are `killed`, `gone`, `left` and `reset`. No trigger includes coordinates.

### Not verified yet

Use `/sbu record` through a ritual with a Legendary Griffin and a friend digging
nearby. Capture each rare dig line and tag, including tier, type icon, level,
health and any “Spawned by” line. Confirm Manticore and King Minos. Measure time
and distance from dig to tag and check the 15-block radius, 3-block lead and
8-second window. A Sphinx question tag without level, health or skull may be
invisible to the mob read before combat. Check the 90-second allowance, whether
`MobDied` fires at death and how a despawn differs. The server does not identify the attacker on a splash.

Outside #417 are sending or receiving coordinates and party ownership
(`diana-share`), boss phases, King hit counts and low-health alerts
(`diana-mob-info`), fight timers
(`diana-kill-time`), Sphinx answers (`diana-sphinx`), creature counts and dry
streaks (`diana-mobs`), cocoon tracking and any line or beam to a mob.

## Diana creature counts (#429)

`world.diana_mobs` is SAFE and on by default. In the Hub while the Mythological Ritual is active
or its status is unknown, **Diana mobs** counts your creature dig lines by species. The card shows
the total, session creatures per active hour, and the most frequent species with their shares.
Open chat and hover for detail. Click the card to cycle through the numbered pages of species
and streaks. The shared HUD fits three rows under the header in detail view.
Choose session, term or profile. A term starts on Late Spring 27 and ends at the next election,
including digs during Jerry rotations. The profile tracker keeps each year's counters separately.
`/sbu tracker reset diana_mobs` clears the session. The visible card refreshes within 20 ticks.

The feature shares the dig pattern and rare classification with [Diana rare mobs](#diana-rare-mobs-417),
which handles titles, ownership, outlines and kills. Identical lines within 200 ms count once.
`data/world/diana_creatures.csv` maps names and alternate spellings to stable keys. Unrecognised
creatures get a key from their full name. A later alternate can bring those counts into a known row.
Names added through `world.diana_rare.extra_names` have their own streaks and share the rule kind
`other_rare`. Everything stays local. Chat stays intact and nothing goes to the server.

### From your own cocoons

A creature that hatches again from your own cocoon has no dig line. With `cocoons` (on) the
cocoon chat line adds the creature you dug last, within ten minutes, to a separate count and the
card row **From cocoons**. Dig counts, shares, averages and streaks stay untouched, so the
numbers per dig remain honest. Rules get `diana.creature_cocooned` (`species`, `name`, `rare`,
`session`, `term`, `profile`) and widgets `diana.creatures_cocooned`.

### Dry streaks

Each rare tracks how many eligible creatures you dug before finding it again and the elapsed
wall time. A known Griffin below Legendary skips Inquisitor and Sphinx. Manticore and King Minos
have no confirmed minimum yet, so every dig counts for them. Unknown pets and non-Griffins count
because autopet can swap pets. Finding a rare always resets its own streak.

The first interval says **since tracking began**. It counts toward the profile average and longest
streak. Shortest starts with the first complete interval. Zero intervening eligible creatures after
a previous find counts as back to back. The card shows eligible streaks, displays the average
after two finds and warns when a streak exceeds twice its average by default.

### Settings

Under `world.diana_mobs.`, `hud` is on while holding a spade or for ten minutes after a dig.
`hud_always` (off) keeps the card visible throughout the ritual in the Hub. `scope` defaults to
`term` and also accepts `session` or `profile`. `rows` defaults to 5 (1–12). `percent`, `since_time`
and `gate_by_griffin` are on. Turning the gate off counts all digs for every rare.
`warn_factor` defaults to 2 (0–10, zero disables warnings). `streak_line` (off, because Diana rare
mobs announces the find) shows a local
result for three seconds. `sound` (off) pings only for back-to-back finds.

### Values and triggers

- `diana.creatures_session`, `diana.creatures_term` and `diana.creatures_profile` are totals.
  `diana.creatures_per_hour` is the session rate and `diana.last_creature` is the species key.
- `diana.since_minos_inquisitor`, `diana.since_sphinx`, `diana.since_manticore` and
  `diana.since_king_minos` are current profile streaks.
- `diana.creature_dug` carries `species`, `name`, `rare` and the species counts `session`, `term`, `profile`.
- `diana.rare_streak` carries `kind` as in `diana.rare_dug`, `since`, `seconds` (−1 if unknown),
  `back_to_back`, `average` (−1 if unknown) and `partial` for the first interval.

### Not verified yet

Use `/sbu record` through a ritual with a Legendary or better Griffin. Check every dig line and
tier word, whether another player's dig reaches you, whether other sources such as cocoons print
the same line, the Manticore and King Minos requirements and the Late Spring 27 boundary.

Separate work covers cocoon re-spawns (`combat-cocoon`), drops
and profit (`diana-loot`), Magic Find (`diana-magic-find`), past-term charts and archives
([Diana history](#diana-history-worlddiana_history)) and [spawn chances](#diana-odds-worlddiana_rates). This feature excludes rewriting or hiding
chat, party commands and achievements. `world.diana_burrows` already counts burrows.

## Diana mob info (#440)

In the settings: **Diana mob health**.

`world.diana_info` is SAFE and on by default. It reads visible name tags in the Hub while
`mayor.perk.mythological_ritual.active` is true or unknown. It shares #429's creature catalogue
and #417's extra rare names. The card favours the nearest rare in range, then the nearest
common creature. It shows health, a meter and one warning or a count of other nearby fights.
Labels sit 0.75 blocks above the tag, respect walls and show at most two status details.
Leaving the Hub, switching servers or disabling the ritual or feature clears the fights.
Everything stays local. Nothing is sent to the server.

### Siamese Lynx

Only one of the two cats takes damage at a time. The server shows angry villager particles above that one and moves
them after every hit. **Mark the lynx you can hit** (`lynx`, on) outlines it in green, never through walls, and drops the mark
a second after the last particle. While a cat has the outline its own particles are hidden, because they cover it and say the same
(`lynx_particles`, on); without a mark they stay. Two cats closer than 0.2 blocks apart get no mark. Particle, ranges and margin come
from SBO (`LynxHighlight.kt`, Apache-2.0). Cats are read only after such a particle. Not checked live.

### Phases and warnings

- A bare hit counter needs the King's tag id or a King within 1.5 blocks horizontally and
  3 vertically. A counter naming King Minos can start a fight. Unrelated named counters are
  ignored. The card keeps the King's last health and switches the meter to hits completed
  since the first count in this phase. The label numbers phases from the second onward.
  A local notice announces when the King is vulnerable again.
- A Sphinx without health shows **Question**. Zero health ends a fight. Missing tags lose
  their labels immediately and the tracker forgets them after five seconds.
- A missing shuriken warning names the rare and waits two seconds for its mark to load.
  Low health trips once when health falls across either enabled threshold. Finding a mob
  already low can show the warning without firing a notice.
- Right-clicking your Fire Freeze Staff starts an estimate at your feet. After five seconds,
  eligible rares within five blocks horizontally and five vertically get a ten-second countdown.
  The local cooldown is ten seconds. **Freeze again** fires with five seconds remaining.
  A click alone cannot confirm that the server accepted the cast.

### Settings

All settings start with `world.diana_info.` and apply immediately.

| Settings | Defaults and effect |
| --- | --- |
| `hud`, `labels`, `range` | Card and labels on, 32 blocks (8–64). |
| `phases`, `alert_phase` | Track King counters and announce phase changes, both on. |
| `shuriken`, `shuriken_alert`, `shuriken_range` | Warning off (since #1118), its notice on once the warning is, 16 blocks (4–64). |
| `shuriken_kinds` | `minos_inquisitor,sphinx,manticore,king_minos`. |
| `low_percent`, `low_health` | 0–99 percent and 0–1,000,000,000 HP. Both default to 0 (off). |
| `low_alert`, `low_title`, `sound` | Low notice, title instead of line and ping for enabled notices all off. |
| `freeze`, `freeze_alert`, `freeze_skip` | Countdown and reminder on. Comma-separated immune kinds default to `manticore`. |
| `color_hits`, `color_frozen`, `color_warning` | RRGGBB or AARRGGBB. Empty or invalid uses 7DCFFF, 89DDFF and FF9E64 respectively. |

### Values and triggers

The focus publishes `diana.info_name`, `diana.info_kind` (rare kind or catalogue key),
`diana.info_health`, `diana.info_max_health`, `diana.info_percent`, `diana.info_phase`
(`fight`, `hits` or `question`), `diana.info_hits` (counter only), `diana.info_phase_number`,
`diana.info_shuriken` (rare only), `diana.info_frozen_seconds` (while frozen) and
`diana.info_nearby` (including the focus). Unknown health values are absent. All clear
when no fight is in range.

Rules can listen for `diana.phase_started` (kind, name, phase, hits, number),
`diana.phase_ended` (kind, phase, seconds), `diana.low_health` (kind, health, max, percent),
`diana.no_shuriken` (kind, distance) and `diana.freeze_ending` (kind, seconds_left).
No trigger includes coordinates. Muting notices leaves rules active.

### Not verified yet

Use `/sbu record` through King Minos and Sphinx fights during a ritual. Check the exact
tag form and type icon, status icons after the heart and whether `mob.name` still matches.
Capture each King's phase count, hit totals, counter text, entity id and whether the name
remains. Check the Sphinx question tag and the shuriken glyph with and without a resource
pack. Measure Fire Freeze timing, radius and affected kinds. Compare label height with
the vanilla tag and `world.diana_rare`.

Separate work covers fight timers
(`diana-kill-time`), Sphinx answers (`diana-sphinx`) and coordinates (`diana-share`).
Warnings include other players' mobs until `RareBook` exposes ownership. This feature
excludes other players' casts, outlines, glow, beams and lines to mobs. A domain change
to `MobReader` for trailing icons awaits the manager's review after recording.

## Diana fight timers (#653)

`world.diana_times` is on by default in the Hub while the ritual is active or unknown.
Inquisitors, Sphinxes, Manticores, King Minos and Diana Rare's extra names each get a clock
by entity id. Ready lasts until the first health loss. The local result includes time alive
when it exceeds fight time by at least three seconds. Each end of the measurement has about
0.2 s of sampling uncertainty. A death event or zero health ends the clock once.

A started fight that leaves view stays suspended for 15 seconds, or two minutes for King
Minos so hit phases count. The same id keeps its owner and start. A replacement tag without
a body must uniquely match a suspended tag within eight blocks by kind and non-increasing
health. Disappearance alone gives no kill. Fights expire after 30 minutes.

A catch marks the nearest matching own or uncertain fight. Death still counts normally.
A disappearance instead gives a cocooned time at the catch and no kill. The first new id
of that kind within ten blocks and 20 seconds inherits ownership and starts fresh. The
result lists the hatch delay separately.

Only confirmed own kills measured from an undamaged baseline enter averages and bests.
Partial (`~`), one-hit (upper bound), uncertain (`maybe yours`) and mixed extra-name kills
count only. Both profile and election histories update together. Under `world.diana_times`,
`scope` selects profile (default) or term for comparison, `hud` controls the live card,
`line` controls local results and `record_alert` (off by default) celebrates improvements from the third
timed kill onward. Optional `others` counts nearby kills separately. Hit credit is unknown.

Rules can read `diana.time_kind`, `diana.time_tenths`, `diana.time_state` (ready, fight,
suspended), optional `diana.time_best_tenths`, `diana.time_last_kind` and
`diana.time_last_tenths` (absent for one hit). `diana.time_started` carries kind and owner.
`diana.time_ended` adds tenths, alive_tenths, full, one_hit, cocoon, outcome (killed or
cocooned), record, best_tenths, average_tenths and kills. Missing numbers use -1.

**Not verified yet.** Use `/sbu record` through a ritual to check initial full health and
maximum, King Minos's tag and body id during hits, death events and delay for each kind,
and the Sphinx tag before and after its question. Capture the exact CAUGHT line with a
tier word, whether death fires on capture, hatch delay and whether the hatch gets a new id.

**Sharing.** After your own kill, measured from an undamaged start, the
[Share key](everyday.md#share-key-everydayshare) offers `Minos Inquisitor killed in 48.2s` for 20 s.
`share` (on) and `share_channel` (`party`, `guild`, `co-op`, `all`) control it. Our Diana sharing reads
that line and clears the sender's shared mob. SBO reads kill times only under its own `[SBO]` tag, which
we do not use, so its players see plain chat.

**Not in this run.** Damage or lootshare,
DPS, time left, common mobs, history screens or charts, phase splits and reading other
mods' kill messages.

## Diana Magic Find

`world.diana_magic_find` (#731) is on by default in the Hub while the ritual is active
or unknown. The card works without a spade. It listens to `drop.rare` from Rare drops
(`everyday.chat_alerts`). Turning Rare drops off pauses collection and shows a hint.
The ten rewards are Chimera, Looting 7, Daedalus Stick, Minos Relic, Shimmering Wool,
Manti-core, Fateful Stinger, Brain Food, Crown of Greed and Hilt of Revelations.

Each line counts once as a sample if it gives your own Magic Find from 1 to 100,000.
A stack adds its whole quantity to drops. Two lines in the same second both count.
Missing readings still count as drops. Loot shares have their own count and never
change your readings. Each reward saves totals and the latest ten timed samples for
both this election term and the profile. A new term clears only the term figures.
`/sbu tracker reset` clears session counters and leaves this saved history intact.
`/sbu magicfind reset chimera` forgets one reward, for this term and the profile.

The card starts hidden in the HUD editor and `record_line` off (#1118).
Use `scope` to switch from `term` to `profile`. The `hud` shows the most recent rewards
first, up to `rows` (5 by default, 1–10). Enable `show_missing` to include unseen rewards.
Hold HUD details for the average, own and shared counts and, after six readings,
the difference between the newest three readings' mean and the previous three's.
A profile improvement highlights the row for ten seconds. After three earlier readings
for that reward, `record_line` shows the old and new best locally for four seconds.
Enable `sound` to add a ping. No chat or party messages are sent.

[Custom rules](customization.md) can use the latest reading and reward, overall best
and average, and the `diana.magic_find_drop` trigger.

### Not verified yet

Record the Diana playtest step to check the exact Magic Find suffix with or without
the percent sign and icon, which rewards print it, whether shares include a reading
and whether the loot share notice arrives before or after the drop line.

## Crown of Avarice (world.diana_crown)

In the Hub with the Mythological Ritual active or unknown, wear a Crown of Avarice
or its Celebration version. You can switch away from the spade without losing gains.
The tracker compares the helmet's `collected_coins` attribute (field name from
SkyHanni `SkyBlockItemModifierUtils.kt`). If absent, it reads the full Coins Consumed
number from lore. It takes the first Magic Find bonus below that line, so a reforge
above it cannot change the reading. Both patterns use SBO `CrownOfAvarice.kt` and
`GearScan.kt` (Apache-2.0) and examples from Skysoft `item_list/items.json`.

The first update after activation, an island, server or profile change, the Ritual
starting or a helmet swap sets a baseline. A different UUID or lower count starts
a new baseline too. Missing UUIDs share one key. A missing counter on a crown
leaves the previous baseline alone. Only increases up to 1B count. The crown this profile
wore last is remembered by its UUID: its count as you land is the baseline at once, so the
first gain after a warp counts and the card is there from the start.

The card appears after the first session gain. It shows the current crown, active
hourly rate, next digit and time to 1B when known. After ten quiet minutes use
details to see it. Details also show term and profile coins and profile crowns
maxed. At Late Spring 27, `MythTerm` advances the election year and clears only
the term counters. Moving the clock back cannot reopen a term. Use
`/sbu tracker reset` to reset the session. Reaching 1B shows one local line for
four seconds suggesting a swap. Equipping a full crown stays quiet.

### Profit

A full crown turns into the Celebration version, which the item lists of NotEnoughUpdates-REPO
and Skysoft show at 1,000,000,000 coins. So each coin fed is worth its share of the
difference between a full and an empty crown: the lower of the three-day average and the lowest
BIN of each. The row shows **profit** next to the coins, before the auction fee. It stays away when either
price is missing, when the full crown costs no more than the empty one, and on profiles that value
items at NPC prices. Details show profit for session, term, the past term and the profile.

`/sbu crown reset session|term|profile` clears one scope and leaves the others alone.

### Settings

Under `world.diana_crown`, `hud` and `maxed_line` start on. The level-up
`sound` for that line starts off. `remind` (off) says once per game start, at a dig, that the
crown is not on, and only if it gained coins on this profile before. The tracker is enabled by default and display only (SAFE).

### Values and triggers

The worn crown supplies `diana.crown_coins`, `diana.crown_percent` and
`diana.crown_magic_find`. Tracking supplies `diana.crown_session`, `diana.crown_per_hour`,
`diana.crown_term`, `diana.crown_total`, `diana.crown_maxed` (this term),
`diana.crown_next_digit_seconds` and `diana.crown_maxed_seconds`. Zero and unknown
values stay absent. `diana.crown_profit` (session) and `diana.crown_profit_per_hour` need both
prices. The HUD uses `diana.crown_card` and `diana.crown_recent`.
Rules can listen for `diana.crown_gain` (`coins`, `crown`, `session`, `term`),
`diana.crown_digit` (`digits`, `crown`) and `diana.crown_maxed` (`maxed`).

### Not verified yet

- Is `collected_coins` present, what numeric type is it, and does every gain update it or do packets combine gains?
- Record both lore lines, including the glyph after the number, the Mythological suffix and trailing spaces.
- Does the id change to `CROWN_OF_AVARICE_CELEBRATION` at 1B and does the count keep growing?
- How often does the first helmet update after a warp already include a real gain that the baseline skips?

## Diana lobby

In the settings: **Diana lobby warning**.

`world.diana_lobby` is on by default in the Hub during a confirmed Mythological Ritual.
Turn on `always` to watch the Hub even when the ritual is inactive or unknown.
Four strangers arriving within 60 seconds give one local alert. The line shows the
time between the first and last arrival. Hover for the ten newest names and a count
of any others. `names` and `title` are on, `sound` is off. Nothing is sent
to chat, and the feature never changes lobbies.

The first five seconds of a populated tab list establish who was already there.
The watch checks once a second, ignores empty lists and waits a second read before
accepting a drop of more than half. It remembers up to 200 names, including people
who leave, so returning players count only once. Changing lobby or profile, leaving
the Hub or stopping the watch clears that history.

With a roster, the watch gives new names three seconds to resolve and removes anyone
later identified as a party member. Without one it requests a refresh once per lobby,
counts everyone except you as a stranger and shows `Party not known` on the optional
`hud` card below the fight timer.

Set `strangers` (2–15) and `window_seconds` (15–300) to tune the alert. Another
burst can alert once the count has fallen below half the threshold and
`cooldown_seconds` (30–900, default 180) have passed since the last alert.
Rules can read `diana.lobby_players`, `diana.lobby_strangers` and `diana.lobby_new`
while active. The `diana.lobby_filling` trigger carries only counts and elapsed seconds.
`trusted` takes names with commas. Those players never count as strangers and still count in
`diana.lobby_players`.

### Not verified yet

Record a busy Hub during Diana. Check whether every player appears in tab, how long
the list takes to fill after joining, whether four arrivals in 60 seconds stands out
from normal traffic, and whether `Party.uuid` resolves newcomers within three seconds.

## Diana sharing (#542)

### How sharing works

With the [Share key](everyday.md#share-key-everydayshare) bound, press it once: its card shows the line
and follows the mob until you do. Or fill the chat box, which also lets you edit the line:

On the Hub during the Mythological Ritual, a rare dig prompts you to type `!inq`.
Try `/pc !inq`. The hint shows the mob, ownership, range and channel. **Enter once**
to fill the line locally, check or edit it, then **Enter again** to send it yourself.
The mod sends nothing by itself. Repeating a fill within a minute
shows a warning because Hypixel may reject it. There is no automatic retry.

Use the current channel, party (`/pc`, `/p chat`, `/party chat`), all chat (`/ac`),
guild (`/gc`), officer (`/oc`), co-op (`/cc`) or private chat (`/msg Bob`, `/w Bob`, `/r`).
Only the token changes. For compatibility, put it last. A fill looks like
`x: 12, y: 70, z: -30 | Minos Inquisitor`. Skyblocker reads the axes, SkyHanni
reads the name after the bar and SBO expects the name to end the line.

The nearest matching mob within 12 blocks of the dig in the first five seconds
becomes the target. New hints use its current block, rounded down. Until matched,
the dig position is marked approximate and expires after the configured timeout.
Its death or three consecutive missing reads within 20 blocks end a tracked target. The Share key
stops offering one that nobody has seen for a minute; `!inq` still fills its last point.
Minos Inquisitor, Sphinx, Manticore and King Minos have their own names.
Names in `world.diana_rare.extra_names` share the generic “Rare creature” kind.

A shared mob gets a label and, for the nearest one farther than 8 blocks, a line from your body (`line`, on).

### Received shares

Enable `world.chat_coords` and the relevant channel (party on by default, public off).
Its marker event covers SkyHanni, SBO, Skyblocker and plain coordinates with a
recognisable rare mob in the note. A matching echo from you confirms your fill once.
Other players' shares get a title, sound, countdown label and up to three nearby
entries on the Shares card. The label shows chat information only.

A new share replaces that sender's previous one. Reports of the same kind within
10 blocks share one label. Death and kill-time reports clear the reporting sender,
as does the digger's own death. Within 20 horizontal blocks, five seconds without
a matching mob within 30 blocks of the point clears the entry. Leaving the Hub,
changing server or losing the ritual clears the session.

### Settings

Under `world.diana_share`, `share`, `receive`, `title`, `sound`, `labels` and
`hud` default on. `notify`, a chat line about your own mob, is off because the card says it. `channel` is where the Share key sends: `party` (default), `guild`, `co-op` or `all`.
`token` defaults to `!inq` (2–8 characters without spaces or
formatting codes). `share_others` defaults off. Turn it on to offer the closest
visible rare within 32 blocks from available mob reads when you have no target
of your own. `seconds` defaults to 60 (15–180) for received and approximate points.

### Values and triggers

`diana.share_target` and `diana.share_target_distance` identify the target and range
in metres. `diana.share_received` counts live groups. `diana.share_nearest`,
`diana.share_nearest_distance` and `diana.share_nearest_seconds` give the nearest
mob and sender, metres and remaining seconds.

Diana sharing supplies `diana.share_ready` (`kind`, `own`, `approximate`), `diana.share_filled` (`kind`, `channel`), `diana.share_sent` (`kind`, `channel`), `diana.share_received` (`kind`, `sender`, `channel`, `distance`) and `diana.share_cleared` (`kind`, `sender`, `reason`).
Clear reasons are `dead`, `died`, `expired`, `not_found`, `replaced` and `left_island`.
Triggers omit coordinates.

### Not verified yet

Use `/sbu record` during a ritual with a party. Capture the dig line, spawn delay
and distance from the burrow, the name tag and feet height to check Y, and whether
SkyHanni and SBO party members see a rare waypoint from the filled line. Check the
Hub death wording, actual despawn time and the duplicate-message refusal text.

### Not in this run

Automatic spawn, death, cocoon and kill-time messages are excluded permanently.
Generic chat markers keep their own style and lifetime, except that the marker of a shared mob goes
as soon as the mob is known to be dead or gone. No new `/sbu` command or
per-mob toggles are included. Fight timers
(`diana-kill-time`) are separate work.

## Diana Sphinx questions (#779, `world.diana_sphinx`)

### How it works

In the Hub, read the Sphinx's question and click your answer yourself. The mod never
answers for you. It inserts a small green ✔ at the end of Hypixel's own chat line so
the original text, click and hover stay in place. Only the current question's answer
counts. Ruby can be right for Breaking Power without getting a check beside it when
the Sphinx asks which option is not a gemstone.

Each `Question` starts fresh. The first nonblank line opens a two-line card with the
topic and expected answer. The letter appears when the option arrives. An unknown
question gets one local warning with the question on hover. If three distinct letters
arrive without the expected answer, the card says `no match` and a local warning names
the expected answer. A result or new header clears the card. After 30 seconds without
a header, question or new option, the mod clears it too. This window follows Skysoft.

SBO SphinxQuestions.kt and Skysoft DianaSphinxAnswerHighlighter.kt agree on all
15 pairs. The [keyed patterns](game-state.md#diana-sphinx-questions-779) let the data
repository correct either half for dispatch. The arrival-time mark uses built-in
expressions until these keys join the domain catalogue. The initial answer label
also comes from the built-in table. A matched option supplies its actual text.

### Settings

Under `world.diana_sphinx`, `mark`, `hud` and `unknown_line` start on. Turning off
`mark` pauses tracking and clears the session, as does disabling the feature or
leaving the Hub. `hud` controls the card and `unknown_line` controls both warnings.
The five-second answer `line` and `sound` ping are independently opt-in.
`tidy` (off) takes an answered question out of the chat: header, question, options and footer together, or nothing
when one of them is no longer among the newest 100 messages. The line that says right or wrong stays, other lines in
between stay, and `/sbu chat hidden` still lists the question (#1504).

### Values and triggers

During a question, `diana.sphinx_question` holds the slug or `unknown`,
`diana.sphinx_answer` holds the expected answer then the letter and text (absent
for unknown questions), and `diana.sphinx_state` is `waiting`, `answer`, `unknown`
or `mismatch`. Session counts `diana.sphinx_right` and `diana.sphinx_wrong` appear
after their first result. The mod cannot tell which option you clicked.

Triggers under `diana.sphinx_` are `question` (question slug, known), `answer`
(question slug, letter, text), `unknown` (question text), `mismatch` (question slug,
answer) and `result` (right, question slug). Unknown slugs use `unknown`.

### Not verified yet

Record the header, question, options and footer with spacing and blank lines. Check
for wrapping, a combined header and question, glyphs, wrong options, hover text,
new questions and whether the marked option stays clickable. Capture the full wrong
answer and any multiline result, timeout wording and server time limit. Check how
many questions one Sphinx asks (SBO saw `Sphinx Question 1/3`) and whether teammates
see them. NPC lines and reward wording also lack a recording.

### Not in this run

No clicks, commands, key binds, custom clickable lines, hiding, collapsing or
recolouring. No name tag or question count reader, rewards (Myth the Fish),
achievements, party call-outs, domain catalogue changes or API additions.

## Diana odds (`world.diana_rates`)

The Odds card appears in the Hub while holding the spade or for ten minutes after
an own creature dig. It needs a Legendary or Mythic Griffin and hides when the
ritual is known to be inactive. It shows Tracking and the chance per **creature dug**
of an Inquisitor, Sphinx and, at Mythic, Manticore and King Minos. Hold HUD details
for sources, dry streaks and drops per kill and per loot share. There are no alerts.

**Inputs and settings.** Under `world.diana_rates`, `enabled`, `hud` and `streak`
start on. The card itself starts hidden in the HUD editor (#1118). Changes apply immediately. Open Stats & Equipment once on any island.
The latest changed reading from Miscellaneous Stats or the Stats tab widget
persists per profile, independently for each stat.

- `tracking` (−1 to 500) uses the saved stat at −1, falling back to zero.
  Add only missing bonuses through `burrow_tracking` (0 to 100, default 0).
  No automatic Huntress bonus is added.
- `griffin` defaults to `auto`. It checks Griffin Check, then the active Griffin's
  pet rarity, then the profile's last Griffin across pet swaps. With no evidence
  it assumes Legendary. Set `legendary` or `mythic` to compare tiers.
- `magic_find` (−1 to 2000) defaults to −1 for the last own Diana drop's MF,
  then the saved general stat, then zero. Details mark overrides as “set”.

**Calculation.** The bundled `data/world/diana_rates.csv` uses the
[Mythological Ritual wiki](https://hypixelskyblock.minecraft.wiki/w/Mythological_Ritual)
weights and unlocks. Interpreting the 2025-11-04 Hypixel 0.23.6 changelog,
multiply each unlocked Elusive weight by `1 + Tracking/100`, then divide by
the sum of all adjusted unlocked weights. The 75% creature-burrow rate is
irrelevant because the counter already counts creatures. Magic Find counts up to 500, the cap since patch 0.27.3,
here and in the ranking of [Diana gear](#diana-gear-worlddiana_gear).

| Griffin | Tracking | Inquisitor | King Minos |
| --- | ---: | ---: | ---: |
| Legendary | 0 | 75/5750 ≈ 1.304% | locked |
| Mythic | 0 | 75/5780 ≈ 1.298% | 15/5780 ≈ 0.260% |
| Mythic | 30 | 97.5/5834 ≈ 1.671% | 19.5/5834 ≈ 0.334% |

For probability `p`, the card rounds `1/p` to the nearest creature. Only beyond
that mean (`N > 1/p`) does it show the chance `(1-p)^N` of missing the creature
for at least N digs, warning below 10%. This assumes independent draws.
Per kill, multiply the base percent by `1 + MF/100` and cap at 100%.
Wiki endpoints are supplemented by SBO's `DianaDropChances.kt` Legendary
middle values for Stick and Relic. Those values and its one-fifth share rule
are assumptions.

**Values and cost.** `diana.rate_tracking`, `diana.rate_magic_find` and
`diana.rate_griffin` follow the selected inputs everywhere. In the Hub,
`diana.chance_<kind>` and `diana.dry_<kind>` are percentages for unlocked kinds
(`minos_inquisitor`, `sphinx`, `manticore`, `king_minos`). Dry values require
a longer-than-average streak. `diana.expected_<kind>_per_hour` multiplies p by
a positive measured creature rate. `diana.drop_chance_<reward>` gives kill
percentages for available rewards (`chimera`, `stick`, `relic`, `food`, `looting`,
`stinger`, `core`, `greed`, `wool`). `diana.rates_card` exists while shown.
Only matching menu and widget changes are parsed after activation. Odds are
cached. A 20-tick timer checks expiry and reading age only while shown.

**Not verified yet.** Record Tracking with and without Golden Fleece, Sphinx
shards, Elusive Hunter, Ancient Earth and Huntress' Intuition. Capture both
Stats tab lines, check drop-line MF coverage of Mythological bonuses and
the share fraction, and compare a long session's `world.diana_mobs` shares
against the renormalised model.

**Not in this run.** Common drops need per-tier figures. Profit (`diana-loot`), archives (`diana-history`) and live
data-repo corrections are separate. The creature counter's Manticore and
King Minos minimums still need a Mythic follow-up.

## Diana gear (`world.diana_gear`)

**Needs recording.** SAFE, enabled on every SkyBlock island. Open Pets (all pages),
Stats & Equipment and Magic Find or Tracking ➜ Flat Bonuses. Turn the pages
of the Attribute Menu and hold the blade once. During the ritual, the first
three menu types show upgrades and the next missing reading. Hover a piece
for its contribution and next step. The local profile book remembers
when it saw worn, carried and stored pieces. A stored piece counts as owned.
Revisit menus after changes. Old storage sightings can suppress advice after a sale.
The age and “stale” cover worn pieces, Griffin, blade and attributes, not chests. Gear seen in the Rift is ignored.
Equipment Sets never establishes the worn slots. No server account, command,
purchase, pet action, title, sound or chat message is involved.

**Enchantments.** Hold the blade once. Its hover then lists what it still takes: enchantments below their top level and kinds with none
on it, cheapest first, with the price of a book at the top level. The panel only says how many. The list is our own choice by effect: Looting,
Chimera (copies the pet's stats), Sharpness or Smite, Critical, Giant or Titan Killer, First Strike or Triple-Strike, Execute or Prosecute.
Top levels come from SkyHanni-REPO's `Enchants.json` (MIT, `diana_blade_enchants.csv`). Only Looting VI to VII has a gain we can work out;
damage is not estimated.

**Armor and equipment.** The hover of a worn piece lists the enchantments below their top level, a missing recombobulator and a reforge
that differs from the usual one for Diana. Targets come from SBO's `diana.json` (Apache-2.0, `diana_armor.csv`). They have no gain
in the ranking, because damage and survival are not estimated.

**Magic Find on any day.** The card beside Magic Find ➜ Flat Bonuses also shows without Diana and without a Griffin, because
that page is only opened to look at Magic Find. Then it leaves out Diana's own perk and Tracking. What is free comes first (the
Community Shop upgrade), then the fewest coins for a point, then what has no price (a skill level, more pets). All other Diana advice still waits for her, or for `always`.

**Not from gear.** Magic Find ➜ Flat Bonuses and Tracking ➜ Flat Bonuses list every source you have. Beside them a card
says what is still missing of the permanent ones: Combat level, Pet Score, Divine Gifts, the free Community Shop upgrade, the Magic Find attribute,
accessories, Brain Food, Enderman Slayer 9 and the two Carnival perks. The most comes first, with its price when nothing of
it is there, or the way to get it. Things that only count for a while (Booster Cookie, God Potion, beacon, cake, mayor) are never
called missing. The page has to be complete: every page of it, without a line such as "And 6 more...", outside the Rift. The
perks come from Tasks ➜ Event. What was not read is asked for, not called missing. The other panels show one line, such as
"Not from gear: +22.5 Magic Find left". `sources` turns all of it off, `hide` takes the ids in `diana_sources.csv`. The
amounts are SBO's (`diana.json`, Apache-2.0), the attribute is ours, and they are not checked live, nor how a source is named that we do not own.

**Pet rules.** Open the Autopet menu. A card beside it shows whether two rules equip a Griffin with a Four-Eyed Fish: digging a burrow
(+2,000 coins) and a Mythological kill (+5 Magic Find on the drop, with the gain at your current value when another pet or pet item was out).
It also shows a rule that brings a second Griffin with a Hephaestus item when a fight starts, for damage. That one is optional and never called missing.
Later the upgrade panel names a rule that is off or missing. "Missing" needs a one-page menu with at least two rules. The mod
reads the menu and never changes a rule. Menu words from SBO's `PetRulesReader.kt`; that a rule swaps before the drop is rolled is not checked.

**Reading the estimate.** M and T are those of Diana odds, including
its overrides and fallback assumptions, also while that feature is off. A drop's MF might include Mythological
bonuses that the general menu omits. A live 17.5 Tracking is consistent with
general sources and Tracking X without another 6.5 for burrows. This is an
inference. We add neither bonus to the baseline. With p(T) the Inquisitor
probability from the odds table, the relative gain is
`(100 + M2)/(100 + M1) × p(T2)/p(T1) − 1`. Each elusive creature shares the
Tracking multiplier, so this ratio applies to drops from all four rare mobs
below the 100% cap. It does not predict coins or kills per hour. Moving from
300 to 305 MF gives 1.25%. Mythic Tracking 30 to 45 gives about 11%.
Replacement estimates subtract the worn contribution. Unknown contributions
stay unranked. Mythic Griffin unlocks Manticore and King Minos and changes
base rates, so its unlock has no ratio and stands last: no source says when it is the next thing to buy.

**Prices.** The value order uses coins divided by `100 × gain`, including
the shard count for the next level. Quotes compare Bazaar, BIN and craft,
including craft-only pieces. Unpriced rows follow priced ones by gain.
Ironman, Stranded and Bingo use gain alone. Only known, enabled attribute
levels are eligible. The reader ignores struck-through old numbers. Echo
multipliers are outside the base per-level estimate.

**Sources.** Item text takes precedence over menu sources and estimates
marked ~ in `data/world/diana_gear.csv`. The table cites live lore from
December 14 and 17, SBO's Diana data and Fandom revisions. Four-Eyed Fish
uses live +5 MF over Fandom's +10. King of Greed uses live +25% over SBO's
+10%. Skysoft's item data also shows SBO's +5 MF and +15 Tracking on Fleece. Crown of Avarice gives
+1 MF per digit of the coins it ate, up to +10 (its lore in NotEnoughUpdates-REPO), and a Legendary Griffin the same
+0.1 MF per level as a Mythic one. The Mythos
piece count covers four armor and four equipment slots. Replacing the cloak
loses a set step. No number is assigned to Unearthed or Familiarity. Damage,
survival, chain length and coin effects stay outside the ranking. Magical
Power is context only. Accessory choices belong to `items.accessories`.

**Settings.** `panel` and `hover` start on. `always` shows menu help outside
the ritual. `hud` starts off and shows one upgrade only while holding a spade
in the Hub during a confirmed ritual. It shares the Odds position and leaves
details to Odds. `rows` defaults to 5 (1–9), `sort` to value (also gain or
price), `max_price` to 0 (unlimited, in millions), `hide` to an empty list
of comma- or space-separated IDs and `stale_hours` to 72 (1–720).

**Record next.** Golden Fleece, Mythos equipment, the fragged blade, Avarice
at cap, both set bonuses, Legendary Griffin, Archaic and Erudite spades and
Tracking Flat Bonuses. Compare Tracking before and after Fleece, Sphinx
and Elusive Hunter and check Mythological MF on the drop line. Separate
work covers damage and hit counts, a full window, a command, Bazaar controls and technique tips.

## Diana loot (`world.diana_loot`)

In the settings: **Diana profit**.

SAFE, display only, enabled by default in the Hub unless Mythological Ritual is known
to be off. Dig once this session to see the card. It stays current for ten minutes
after the latest dig or drop. Hold details for all drops and term and profile profit.
Rare chat drops need Chat alerts (`everyday.chat_alerts`). The details hint appears
if it is disabled. Loot share and shards use `fishing.lootshare_received` and
`foraging.shard_gained`. The rare drop log and mob counts stay with their owners.

**Counting.** The burrow marker line starts a three-second pickup window. A Diana
death or loot share opens five seconds. Sack hover rows require a Diana death in
the last 30 seconds. Island, server and profile changes clear those windows.
Matching chat quantities cancel the next inventory or sack arrival within ten
seconds. Paired sack changes convert 160 tracked claws per enchanted claw. So does the line
"You Supercrafted Enchanted Ancient Claw x10!", and crafted items that show up in the next 40 seconds
are no drop (SBO Claws.kt).
SBO DianaItemsData and Skysoft MythologicalRitualDropMapping inform the item list.
What the High Class Archfiend Helmet did to a drop is known before the drop counts. If the helmet
was not read, its own line corrects the drop just counted.
Add comma-separated IDs to `extra_items` for new drops. Prices follow the profile's
valuation and refresh with the price service. Unpriced items stay visible and
contribute no estimate. **(shared)** marks loot share items.

The card starts hidden in the HUD editor (#1118); counting runs either way.

**Settings** under `world.diana_loot` include `hud` (on), `rows` (6, range 1–15),
`scope` (term by default, session or profile), and `pause_after` (2 minutes since
activity). The session resets on restart or tracker reset. Term labels change at
Late Spring 27 and retain past years. `loot_share`, `burrow_coins` and `scavenger`
start on. Purse increases up to 10k within 1.5 seconds of a dig without a coin line
or 150k within four seconds of a kill are estimates based on timing. Open menus, the three seconds after a menu closed and collected auctions are left out. Unrelated
income can overlap. SkyHanni DianaProfitTracker.kt supplies the coin example.
While the Crown tracker reports a filling Crown of Avarice, dug coins show as
“into crown”. Only `crown_coins_profit` includes them in profit (off by default),
and never on a profile priced at the NPC: a full crown only sells at the Auction House.
`drop_line` starts off and uses `line_min` (1M). Set `goal` above zero for a
once-per-session profit trigger.

Each save pairs `t<year>.loot` with `t<year>.worth` in tracker `diana_loot`.
The latter stores `v1,<profit>,<market|npc>,<unpriced count>` without crown coins.
When the haul contains items and none has a quote, the last worth stays intact.

**Rules.** Values under `world.diana_loot_` are `profit`, `per_hour`, `per_burrow`,
`burrows`, `coins`, `crown_coins`, `term_profit`, `profile_profit`, `last_item`,
`last_value`, `card` and `recent`. Zero and unknown values are absent. Triggers
with the same prefix are `drop` (item, id, count, value when priced, lootshare,
source chat/sack/pickup/shard), `coins` (coins, kind dug/burrow/scavenger/crown),
`gamble` (item, id, count, result doubled/deleted) and `goal` (goal, profit).

**Not verified yet.** Record decimal coins, Four-Eyed Fish purse timing, treasure
delivery with and without chat, paired claw compaction, shards and Hub loot share.
SBO Tracker.kt checks Myth the Fish and Mythological Dye without examples.
Both local variants are unverified. Record exact wording in the events playtest.

## Shiny Pigs (`world.shiny_pigs`)

For the Year of the Pig in the Hub. Use a Shiny Orb on a Shiny Pig and your own orb is marked with the time left. A line
leads from the pig to the orb and goes on faintly behind the pig: hit it from there and it flies towards the orb. Two
pigs keep their own colours. A charged orb says **Loot** and gets a beam. The card has one row per pig and is gone without one.

- **Yours only.** A click counts when a new orb appears within 5 blocks in 2.5 seconds, or when your stack has one orb
  fewer. Orbs that stood there before are another player's. The pig is outlined in sight only, never through walls.
- **Time.** 90 seconds from the wiki until one of your pigs runs out alone; from then on your own time, saved.
  One small line at 15 seconds (`warn_at`, 0 for none), never for a charged orb.
- **Which of two.** The charged message goes to the pig last seen nearest to its orb, the loot to the charged orb nearest to you, the
  expiry to the older pig. The messages do not say which, so with two pigs this is a best guess.
- **Pig pet** (`pet_line`): only if the mod has seen a Pig pet on this profile, and it knows that another pet or none is out. Once in ten minutes.
- **Profit** counts coins and items at your price source, less 5,000 coins for each orb, also for orbs that ran out. Shiny
  Tokens have no price and are counted. Hold HUD details for profit, pigs, tokens and the way to the sure Blood God Crest (1,000 pigs) or
  Potato Talisman (2,000); `stats` (off) keeps profit and pigs on the card for five minutes after the last loot. Add
  earlier pigs in `pigs_before`.

Other settings: `line` and `side` (on). The line joins [one line at a time](#one-line-at-a-time); marks stay while it waits.
[Values and triggers](customization.md#shiny-pigs).

**Not verified live:** no recording of a run exists. The 90 seconds, the height of the orb, the order of messages with two pigs
and the sure prizes come from guides or SkyHanni. The optional Shiny Pigs playtest step checks them in the next Year of the Pig.

## Diana history (`world.diana_history`)

Type `/sbu diana` on any SkyBlock island to see this profile's current or latest
event. Type it again or use `/sbu diana close` to hide it. The card shares the
Diana loot position. It stays closed after a warp or profile switch. Only Hub
activity feeds the two trackers. This read-only feature is SAFE and on by default.

Bars run from oldest to newest. The accent marks your selection and green marks
the best eligible finished event. Open chat and click to go back one event,
wrapping to the newest. Use `/sbu diana 421` to jump to a saved year. Hold
details or hover to see time, burrows, creatures, rares, the three most valuable
drops today and any unpriced items by name. `/sbu diana hide 421` leaves a year out of the bars and averages and
`/sbu diana show 421` brings it back, so a bad year is never lost. `/sbu diana copy` copies one local
summary of the selected event or the latest if closed. Nothing goes to chat.

**Then** is the last saved estimate during the term. It can be partial when
some quotes were missing. **Today** uses current quotes for the saved quantities.
NPC amounts carry a mark. A change of valuation hides the percentage. The loot
setting `crown_coins_profit` adds crown coins to both. A term starts on Late
Spring 27. The archive looks back 200 years. Creature-only years have a gap in
the chart and no profit estimate. The running event compares only hourly rates.
Rates need a full minute of active time.

| Setting under `world.diana_history.` | Default | Effect |
| --- | --- | --- |
| `metric` | `profit` | Use `/sbu diana profit`, `rate` (per hour), `burrow` (per burrow), `creatures` or `chimeras` (your Chimeras for every hundred of your Inquisitors) to select and open |
| `prices` | `today` | `then` uses saved worth where available and today's prices otherwise |
| `events` | 12 | Show 3–20 bars, scrolling to include the selected year |
| `seconds` | 60 | Stay open 10–600 seconds after a click, year or metric selection |
| `min_minutes` | 10 | Require 0–120 active minutes and a loot record for best and average |

**Values** under `diana.history_` are `events`, `best_profit`, `best_year`,
`average_profit`, `average_per_hour`, `last_profit` and `last_per_hour`.
All are Long, finished events only, absent when unknown. The chart limit
does not limit comparisons. No triggers.

**Not verified yet.** Check the Late Spring 27 boundary on a real profile,
Then against the player's records, bar contrast in every look and placement
beside the other Diana cards. A live comparison needs two recorded events.

## Warp suggestions (`world.warp_suggest`, #464)

An active [area guide](#areas) gives the Warp card one temporary marker that follows the selected entrance.

Enabled by default, rated SAFE. The Warp card compares your distance to the newest fresh
temporary waypoint on this island with the walk from each usable landing. That includes
party coordinates from `world.chat_coords`. Where [ways are known](#walked-paths-worldwalked_paths), both sides are
measured on foot (`on_foot`, on): a warp behind a wall no longer looks close, and one across a gap you would have to
walk around does. A new marker is weighed within half a second. SBO uses a height map of the Hub for this; ours works on every island with ways. Without one, straight lines. A marker that moves, as a shared mob's does, keeps what was measured until it is
measured again, so it gets a suggestion too. While you take part in Diana's event the Hub is compared as a flight instead: the
straight line, plus what high ground and tree tops on it cost, from the map the
[burrow route](#diana-burrows-405) uses (SBO, Apache-2.0). With no fresh marker it looks for your named
saved waypoint, ignoring case. Markers are tracked by identity from first sight until
closed. Reaching one retires it. This feature adds no world shapes.

The card shows the command, blocks saved and distance to the target. Type `/warp`,
`/travel` or a matching prefix such as `/warp ca`. Enter fills in the suggested command
locally. Once the field already reads `/warp castle`, for example, Enter sends it as
usual. The feature itself never sends chat or commands. The card is off by default (#1597). The key **Use the suggested warp** (Controls, not set at first)
sends the one suggested command per press, a warp on the Diana route first, through the same limiter as every command key.

### Landings

45 of the 51 warps in `data/world/warps.csv` come with their landing (SkyHanni-REPO `Warps.json` and NotEnoughUpdates-REPO
`islands.json`, both MIT, sources in the file), so suggestions work on the first day. Most scrolls are known to
everyone; one that few players have (`scroll` in the file: `epic` needs MVP+, `bingo` or a rare `drop`) is only used once you were seen to have it, and a locked warp never. The
[area guide](#areas) counts every scroll nobody has seen you use as a little further, except the island's own first warp. Your
own landing always wins.

**Learning your own.** The last complete warp command seen in the chat
field is a guess at what you sent. This includes aliases and the shortcuts `/hub`, `/is`,
`/warpforge` and `/savethejerrys`. For up to eight seconds, samples two ticks apart look
for a horizontal jump of at least 16 blocks or an island or server change. On the expected
island, the first of two positions less than 0.3 blocks apart gives the landing block.
Abandoned input can be mistaken for a warp if an unrelated teleport happens in that window.

The first observation counts as unlocked. Observations within four blocks confirm it.
Moving a stored landing takes two agreeing observations elsewhere. Fast Travel and island
warp menus update access from command and lock lore. Menu clicks cannot teach coordinates
because the clicked destination is invisible to the feature. A refusal within ten seconds
of a suggestion locks it unless a learned landing proves earlier use. Manual entries take precedence over learned coordinates and still respect locks.

### Settings

All settings use `world.warp_suggest.` as the prefix.

| Setting | Default | Effect |
| --- | --- | --- |
| `use_markers`, `target_minutes` | on, 5 | Prefer temporary markers for 1–60 minutes, while they exist |
| `target` | empty | Saved waypoint name for fallback |
| `reached` | 10 | Arrival radius in blocks (2–64) |
| `on_foot` | on | Compare ways on foot where they are known |
| `ignore_height` | on | Compare horizontal distances, including arrival |
| `min_saving`, `warp_cost` | 50, 15 | Require 10–500 blocks saved after adding 0–200 blocks to the landing route |
| `ignore`, `skip_islands` | empty, `the_rift` | Comma-separated warp ids or aliases, and island ids respectively |
| `landings` | empty | Separate `id x y z` entries with semicolons. Invalid entries are ignored |
| `chat_hint` | on | Offer a local chat-field edit |
| `hud`, `hud_learning` | off, off | Show the card and a learning hint when a target has no known landings on its island |
| `notify`, `sound` | off, off | Optional local line and ping once per target and warp |

The hidden `learned` setting stores the observed landings. Which warps are locked is
kept per profile, because every profile unlocks its own. The shortest walk wins,
with alphabetical ids breaking ties. A still-eligible suggestion changes only when
another saves at least ten more blocks. Routes update every ten ticks while targeting.

### Values and triggers

`world.warp_suggestion` is the suggested id and `world.warp_saving` is the net saving.
`world.warp_target_distance` is the direct distance in blocks. `world.warp_landings_known`
counts usable landings here. `world.warp_suggested` fires once per target and warp with
`warp`, `target`, `saving`, `distance`. `world.warp_learned` reports each stable observation
with `warp`, `island`, `x`, `y`, `z`, and `replaced` (true only for a confirmed move).
`world.warp_refused` (`warp`, `island`) says that the server refused a warp you sent. That warp counts as locked until the Fast Travel menu or a
landing says otherwise.

### Not verified yet

Record whether the last provider call before Enter on 26.4 contains the submitted text,
actual landing spots, whether a Hub-to-Castle jump clears 16 blocks, refusal wording,
sub-menu titles and lock lore. Try the 50-block margin flying in the Hub and walking
in the Mines.

Outside #464 are Diana guesses (`diana-spade`, `diana-arrow`), nearby burrows (within
particle range and no coordinates in their values), cross-island
targets and teleport pads (`nav-telepad`). Links support HTTPS only, so there is no
clickable command line. A key that sends a warp is excluded by design.

## Teleport pads (`world.teleport_pads`, #664)

On a Private Island (`dynamic` or `private_island`), **→ Blue** means the pad
leads to Blue. The destination keeps its colours and bold text. The feature
is SAFE and on by default. It only changes how existing tags and slots render.
Switching it off restores the original display.

Settings under `world.teleport_pads` apply immediately.

- `tags` and `arrow` default to on. Turn off the arrow for just the destination.
- `empty` defaults to `short` (Not set). Choose `hide` to hide the tag or
  `game` to leave it unchanged.
- `menu_labels` defaults to on. Set Destination shows white numbers for digits
  and number words from one to ninety-nine, including Twenty One, Twenty-One
  and TwentyOne. Other pads get cyan initials or the first three letters.
  Matching name labels disappear together. Numbers stay visible.

Rules can listen for `world.pad_warped` (`from`, `to`) and `world.pad_unset`
(no fields). Both come from chat, even when the chat filter hides the lines.

**Not verified yet**

Record named, coloured and unset pads. Check whether the tags use invisible
armour stands, the exact star and wording, and whether visiting another
island changes the tags. Check Set Destination versus Change Destination,
pagination, number names above twenty, whether renamed pads retain the
Teleport Pad suffix and how the menu marks the current destination.

**Not in this run**

Showing a pad's own name needs a landing position matched to a tag after a
warp. Highlighting the current destination needs a lore example. There is no
pad map, list, HUD card, chat hiding or warp key. Dungeon, Rift Gallery and
Community Center pads are outside scope. Larger or farther tags need an API change.

## Ordered routes (`world.ordered_route`, #513)

Follow your saved waypoints on any island, from a mining loop to a Garden path or
Rift parkour. The feature is SAFE and on by default. It only draws your own saved
places and never sends chat or commands. Use rules for any sounds, titles or alerts.
Automatic selection leaves `Race …` and `Deep Caverns Descent` groups to `world.races`. An explicit route name still works.

### Making a route

To start from a clipboard share, see [Waypoint import and export](#waypoint-import-and-export-537).

Stand at each stop and run `/sbu waypoint add gem 1`, then `/sbu waypoint add gem 2`
at the next spot. The saved block contains your feet. To move stop 3, run
`/sbu waypoint remove gem 3` and add it again at the new spot. Everything stays in
`config/skyblockultimate/waypoints.json`, separated by island. Temporary markers never count.

Use a space, `#` or `:` before the number. `gem 1`, `gem#2` and `Gem: 3` belong together.
Names ignore case and repeated spaces. Numbers alone form the unnamed **Route**.
Use at least two distinct numbers from 1 to 999. The first waypoint added wins a
duplicate number. Stops sort numerically, so gaps work. **Number in tens** to leave
room for inserts. Stop 15 fits between 10 and 20, never between 1 and 2.

### How it advances

In auto mode the nearest stop within 24 blocks selects the route.
**Mineshafts:** each kind (`TOPA_1`, `RUBY_C`) is another map, so what you save in one belongs to that kind. Your places and
routes come back when the kind turns up again and show in no other. Its route starts by itself at stop 1, however far away you
stand. Back in the same shaft it goes on where you were. With several routes the nearest wins. Any name works. A name
with the kind in front (`TOPA_1`, `TOPA_1 left`, as SkyHanni names its routes) works from anywhere, for example when you import it
in the Hub. Places saved before kinds were known show in every shaft until you set them again in one. `/sbu route` says the kind you are in,
and a route picked for another island holds nothing back here.
The code stands after the server id on the sidebar (SkyHanni MineshaftDetection.kt, DungeonApi.kt), not recorded by us.
 Once selected,
the route stays active. Each inactive route shows only its start and stop count.
The active target has a numbered label, distance and beam. Lines connect the
last reached block, the target and the numbered stops ahead. Switch the feature
off to see all the original waypoint markers again.

Every two ticks the walker checks the target and a few stops ahead. Landing on a
later one counts the intervening stops as skipped. Every ten ticks it can also
check the whole route. Stay near the same other stop for two consecutive checks
to re-sync in either direction. A quick pass won't pull you off course.
Islands without routes schedule no work.

The clock starts at the first reach. After wrapping, reaching the first stop
completes a lap. Skipping the last or the first stop there counts too, when more than two thirds of
the stops were reached. Adding or removing stops keeps the one you are heading for. Turn looping off to finish at the end. Starting over from the first stop
after that starts a new clock. A jump, restart or
re-sync can resume a finished route. Reversing targets the neighbour of the last
stop reached. The session remembers up to 16 island, lobby and route combinations
using the sidebar server id. Returning restores the target, counters and timing.

The card shows the target number, stop count, progress, distance and last lap.
Hold the HUD details key for best lap, skipped stops and stops per minute over
the latest ten reaches, available after three.

**Making a route:** `world.ordered_route.blocks` (off) marks the blocks that stand in the line from
the last stop you reached to the next, from eye height (`sneak_aim`: sneaking) to the middle of the
target block. Only blocks you have in sight are marked, so walk along the line to find the rest. A
mined block loses its mark within a few seconds on a long line. Grass, torches and water do not count.

### Commands

| Command | Does |
| --- | --- |
| `/sbu route` | The stop you are on, or the routes on this island |
| `/sbu route use <name>` | Follow that route. `/sbu route <name>` works too, `use` is for names like `next` |
| `/sbu route next [n]`, `back [n]`, `jump <stop>` | Move the target without counting stops as skipped |
| `/sbu route restart` | Forget this walk and begin again |
| `/sbu route reverse`, `loop` | Switch the settings of the same name |
| `/sbu route auto` | Back to the nearest route |
| `/sbu route optimize <name>` | Try a shorter loop from the same first numbered stop. Shows both lengths and blocks saved. No improvement leaves the list alone |
| `/sbu route structure <name> <stops>` | Average consecutive groups into a check route. Choose at least two stops and fewer than the original count |

`/sbu key set 1 sbu route next` makes a skip key. A name that is not on this island changes nothing.

Both tools leave the original and your selection alone. Tab completes names with spaces.
To follow a route whose name starts with a command word, use `/sbu route use optimize`
or `/sbu route use structure`. Copies add **short** or **check**, then a number if needed.
Names are shortened to fit 32 characters including the stop number. Even a lone numbered
waypoint reserves its group name. A copy that would exceed 2,048 saved points on this
island is refused in full.

Optimize compares straight lines including the return leg, even with walking loops off.
It tries nearest neighbours, keeps the better starting order, then reverses sections to
shorten the loop. It checks up to 160,000 pairs and reports the limit if it finds no gain.
This is an estimate without terrain or obstacles. Colours and marks move with each stop.
Structure splits the whole route into groups differing by at most one stop and rounds
their average coordinates to blocks. Each group keeps its first stop's colour and mark.

### Settings

Open `/sbu settings ordered_route`. All keys start with `world.ordered_route.`.

| Setting | Default | Effect |
| --- | --- | --- |
| `route` | empty | Auto-pick nearby, or type a name. Use `route` for numbered-only stops. A missing name shows a warning |
| `start` | `nearest` | Start at the nearest stop or `first` in the walking direction when no progress is saved |
| `radius` | 3 | Arrival distance in blocks (1–16) |
| `ignore_height` | off | Measure horizontally |
| `height_weight` | 1 | Optimize only. Multiply vertical distances by 0–10 before measuring each leg. Use 0 for horizontal distance or 2.5 to favour flatter paths |
| `catch_up` | 3 | Extra stops to check (0–10) |
| `resync` | on | Recover after moving farther along or back |
| `loop`, `reverse` | on, off | Wrap at the end or finish, and choose descending order |
| `jump` | 0 | Target a number (1–999) or the next higher available number. Resets to 0 even if no target exists |
| `ahead`, `behind` | 2, on | Show 0–5 following stops and outline the last reached block |
| `beam`, `line` | on, on | Mark the target and connect visible stops |
| `aim_line`, `sneak_aim` | off, on | Draw from eye height at the target to the following block. Use 1.27 blocks above feet when sneaking or 1.62 standing |
| `hud` | on | Show the route card |
| `color_target`, `color_ahead`, `color_behind` | `FF66FF99`, `FFFFD166`, `FF7AA2F7` | AARRGGBB or RRGGBB hex. Invalid colours use the defaults |

### Values and triggers

`ordered_route.routes` counts routes here, including zero. Under the same prefix,
`name`, `stop` (target number), `stops`, `distance` (whole blocks), `lap`,
`lap_seconds`, `best_lap_seconds`, `stops_per_minute`, `skipped` and `finished`
describe the active walk. Unknown values clear, including target and distance at finish.

- `world.ordered_route_reached` supplies `route`, `stop`, `stops`, `lap`, `skipped` on this move and `how` (`walk`, `catch_up`, `resync` or `jump`). A jump reports the selected target.
- `world.ordered_route_lap` supplies `route`, `lap`, `seconds` and `best`.
- `world.ordered_route_finished` supplies `route` and `seconds`.

### Not verified yet

Walk and etherwarp a 10+ stop Crystal Hollows route. Check radius 3, catch-up on
landing, whether the saved feet block matches the landing or sits one higher,
and whether the sneaking aim line points at the right place. Swap lobbies and
return mid-route. Check readability with 40 stops, lines and `ahead` 2. Measure
a 300-stop route with `/sbu perf`.

### Not in this run

Renumber
by hand for inserts. Route optimisation (`nav-route-tools`), sharing (`nav-share`)
and progress across restarts are separate work. Segment lines cover the path
without a crosshair-following line, which would need a camera API.

## The waypoint screen

`/sbu waypoint edit`, or the key **Waypoints** (Controls, unbound), opens your saved places. Routes stand together under
their name, the rest above them. Every change saves and draws at once.

- **Island** at the top shows the places of any island that has some, also from the lobby.
- **One place:** name, x y z, marker (full, box, edges, beam, name), opacity, colour and **Shown**. A hidden place stays in the
  list and in the file. The switch beside a route's name hides or shows all its stops, and a route that is hidden as a
  whole does not start by itself.
- **New** starts with the area's name and the block you stand on. **Delete** takes two presses.
- **Import** reads the clipboard and shows what would come: each group with its count and island, in the warning colour with the
  number of places it would replace. Untick what you do not want. **All to <island>** puts everything on the shown island.
  Nothing is saved before you press Import there.
- **Export** copies the ticked groups for SBU, Skyblocker, Skytils, Coleweight or as text, and says what each format keeps. Exports carry
  the colour with its opacity, not the marker type or whether a place is hidden. The same panel deletes whole groups, with two presses.
- **Share** opens the chat with `x: 1, y: 70, z: -3 | Bank` typed in. You choose the channel and send it.
- **Lead** closes the screen and starts the [guide line](#guide-line-worldguide_line) to that place.

The key **Save this spot as a waypoint** (unbound), or `/sbu waypoint add` without a name, saves the block you stand on under the area's name:
`Village`, then `Village (2)`. The number is in brackets so that such places never count as the stops of a route.

Not tried live: Share and Lead, and pastes from other mods' current versions.

## Waypoint import and export (#537)

The [waypoint screen](#the-waypoint-screen) does all of this with buttons. The commands: copy a share, then run `/sbu waypoint import`. The command reads the clipboard only.
It sends nothing to the server. Use `/sbu waypoint import <id>` to pick a reader yourself.

| Id | Format | Import | Export |
| --- | --- | --- | --- |
| `sbu` | SBU-WP1 compressed share | Named groups, island ids, order, names and colours | Same |
| `skyblocker` | Skyblocker waypoint share | V1 and legacy ordered maps, including disabled points | V1 groups with island modes and RGB |
| `skytils` | Skytils categories or waypoint list | V1, legacy Base64 or JSON | Compressed V1 categories with island modes and numeric labels for routes |
| `coleweight` | JSON route | One route in array order, including text labels or missing options | One flat route with numbered stops and RGB |
| `text` | Coordinate list | Lines or semicolons, including chat-style coordinates | One `x y z name` per line |

Detection strips surrounding quotes or backticks, checks share headers, then examines
JSON fields (also inside legacy Base64) before trying coordinates. Unknown pastes list
the formats tried. Force `coleweight` for a bare array starting with just x, y and z.
Text accepts `512 70 488`, `512, 70, 488`, `512 70 488 vein a` and
`x: -130, y: 64, z: -45 vein b`. Decimals round down. One invalid line rejects the list.

Check the preview for the format, groups, destination islands, counts, replacements
and notes about empty groups or disabled points. Within 60 seconds run
`/sbu waypoint import confirm` to save or `/sbu waypoint import cancel` to discard.
A new paste replaces the preview, even when it fails. Island modes such as `mining_3`
map to ids such as `dwarven_mines`. Exports use the first known mode. Groups without
a recognised destination use your current island, or are skipped if you have none.

Ordered groups become `<route> 1`, `<route> 2` and so on in list order. Skytils and
text count as ordered when every label is a distinct positive integer. Replacing a
route removes its old stops first, including higher numbers. Plain points keep their
names and replace matching saved names. A replaced place keeps its marker type and opacity, and its colour when
the paste has none. Places disabled in Skyblocker or Skytils arrive hidden, unless the whole group is off. Repeated names in the paste get suffixes
like ` 2`. All go to the ordinary island store in `waypoints.json`. Two or more
numbered stops work immediately with ordered routes, laps and the HUD.

Use `/sbu waypoint export <id>` for all saved points here, or add a route name
(`route` for the unnamed route). Even from the lobby, try
`/sbu waypoint export coleweight gem @crystal_hollows`. Text and Coleweight flatten
groups and omit islands. Text also omits colours. Use SBU to keep group information.

- Maximum 256 KiB of clipboard text, 1 MiB inflated JSON, 16 nesting levels.
- At most 64 groups, 1,000 points total and 999 stops per ordered group.
- X and Z within ±30,000,000 and Y from −2,048 to 4,096. Only finite numbers.
- Formatting and controls stripped, group names limited to 28 characters and points
  to 32. SBU shares keep opacity and marker type, other formats come in opaque. Missing colours use the normal waypoint blue.

No new values, triggers, settings, HUD or per-tick work. Existing
`world.ordered_route` values reflect saved routes. No game text is read.

### Not verified yet

Paste a real export from each current Skyblocker, Skytils and Coleweight version.
Check names, coordinates, colours, order and islands where available, then keep
each as a fixture with the coordinates changed. Check exports back in those mods too.

## Races and the Deep Caverns descent (`world.races`)

The Races card appears for a Dungeon Hub timer, Gunther's start message or a descent. It stays
for five seconds after a finish. Hold details for session attempts, best split count
and route size and source. Groups written this session show as learned, others as
imported. Changing island, server or profile discards the attempt silently.

### Dungeon Hub

Precursor Ruins, Giant Mushroom and Crystal Core have a built-in route, so the guide works on the first run. The card's
details say `built in`. Run any other race once and your own way is learned. The card shows Hypixel's time, your best and, with a route, the next
stop and your lead or deficit at the last comparable stop. Splits use the latest
timer plus time since that update. The result uses the last server time alone.
Bests persist per profile for up to 32 names. Changing routes invalidates the old
splits. Categories with the same name share one best and route, except a run back on a built-in route (below).

- **Your own route wins:** a saved `Race <Name>` group replaces the built-in one, and removing its points brings that back.
  An ordinary run never replaces a built-in route, however fast: it may use pearls, abilities or the way back.
  `record = next_run` saves yours, and from then on a faster finish improves it as before. Best times stay
  through every change of route, splits do not.
- **One category:** the built-in routes are for no abilities, no pearls and no way back. We have no shortcuts and no routes for
  the other categories, and the timer does not name the category.
- **With the way back:** when the timer runs on more than `finish_radius` from the last stop, the marks stay away and the
  stop count goes. Such a run counts as finished only if the timer ends near the start. It keeps its own best time and its
  line says "and back". Giving up on the way gives no time. Your own saved route works as before here.
- **Skips and falls:** one skipped stop counts at once. After a larger skip or a fall the guide goes on from the stop you stand
  at or run past within about a second, forward or back. Standing at the end counts as the end, whatever was skipped.
  The next stop but one is the limit because the mushroom's course ends in a spiral, with later stops overhead.

**Source:** `features/world/src/main/resources/data/world/dungeon_hub_races.csv`, from SkyHanni-REPO's
`constants/DungeonHubRaces.json` (MIT, commit `cf1cf3a7`) through `tools/world/build_places.py`: 46, 63 and 50 stops. The numbers are
the block underfoot, as in our saved groups. We compared them with `island_graphs/DUNGEON_HUB.json`, whose nodes are at
eye height, two above that block: the shared start (y 85.1, node 87), the ends (20.1, 22.1 and 10.1, nodes 22, 24 and 12) and most stops with a node
in the same column agree. The fractions mark thin plates on the block and are dropped. The lines between stops
are straight and ignore known ways: the course is jumps, not ground to walk.

Three bars without a timer end the attempt unless the cancel item remains, in which
case the guide waits up to ten seconds for the timer to return. A finish means
the guide reached the last stop or the player was within six blocks of that
stop at the last timer update. Without a route we guess from at least ten seconds
and 30 blocks of displacement. A late cancellation can look like a finish.
A first reading over three seconds counts as partial. Partial and unfinished
attempts give no result line, best or saved route. The profile id that arrives a moment after a warp ends nothing.

### Gunther's race

In West Village (including Infested House), the full Rift Racing start message
starts the clock. The card estimates elapsed time between messages. Both finishes
use Hypixel's exact time, including the personal best line. The faster time wins.
A cancellation, time limit or area exit clears the guide without saving.
Joining mid-run gives no result. Attempts, routes and bests are separate from
Dungeon Hub races, even those with the same name.

With `hide_players` on (default), an eight-block-wide box clears other players
around the next stop, or around you while learning. Known party members stay.
The guide uses the existing party snapshot and waits for it when the party
service is available. It sends no requests. Check the area boundary, split
timing and party visibility in a live run.

### Recording and sharing

The first qualifying finish with at least six points saves a route automatically.
A faster finish replaces it only if the recorded end is close to the old end.
Use `record = next_run` to save a complete race regardless of speed. It resets
after saving. Recording uses spaced feet blocks and stable landings, up to 200
points. For a race with a built-in route only `next_run` records.

Export Gunther's route with `/sbu waypoint export sbu Race Gunther @rift`.
Reserved groups are `Race Gunther <n>` on `rift`, `Race <Name> <n>` on `dungeon_hub` and
`Deep Caverns Descent <n>` on `mining_2`, numbered from one, so `/sbu waypoint add` there works too.
Groups saved under the older `the_rift` and `deep_caverns` move over at the next run. Group names
stop at 28 characters, dropping trailing words first. Share in the Dungeon Hub
with `/sbu waypoint export sbu Race Precursor Ruins`. Copy a share, run
`/sbu waypoint import`, check the preview and run `/sbu waypoint import confirm`.
The formats above work when the reserved names and order are preserved.

### Deep Caverns

The way from the `/warp deep` arrival to Rhys is built in, through the four layers since patch 0.28: Lapis Quarry,
Redstone Caverns, Slimehill and Diamond Reserve. Small areas inside a layer (Piglin's Den, Slimehold, the Enchanted
Cultgrounds, Hidden Caverns) leave the layer as it is.

- **When it shows (`descent = auto`):** the Lift Operator says his menu is locked, or the Lift menu names a layer but
  not the Diamond Reserve. Any other menu, and mining down there, shows nothing. If the layer names in the real menu
  look different, it stays silent. `always` starts it in the Lapis Quarry, `off` never.
- **Where it starts:** at the nearest stop of your layer that needs no climb. The Redstone Caverns and Slimehill lifts have
  their own way to where it meets the main one. Below the top a run keeps no best time.
- **After a fall** past the next stop it goes on from the nearest stop at your height or lower in that layer. If all are above you, it
  shows the one that leads out of the layer.
- **It ends** at Rhys with one line, quietly after five minutes without a new stop or layer, and when a lift or a
  warp takes you back to the top. One step back over a border does not end it.
- **Your own way wins:** a saved `Deep Caverns Descent` group replaces the built-in one, and removing its points brings
  that back. Ordinary runs no longer save one here; `record = next_run` does, for a run from the Lapis Quarry. A group
  saved on the map before 0.28 stays saved but is not used. Best times start afresh.

**Source:** `features/world/src/main/resources/data/world/deep_caverns_route.csv`, computed by `tools/world/build_places.py` from
SkyHanni-REPO's `island_graphs/DEEP_CAVERNS.json` (MIT, commit `cf1cf3a7`): the shortest way, one-way drops respected, thinned from 75
nodes to 52 stops at turns and height changes, no leg longer than 16.7 blocks. Its nodes lie at the mapper's eyes, so our
blocks are two lower. The same project's `DeepCavernsParkour.json` leads through the old map and is not used.
A few steps on it are drops with no way back, the longest 13 blocks into the Diamond Reserve.

### Settings and cost

Under `world.races`, `enabled`, `hud`, `guide`, `learn` and `result_line` default on.
`record` defaults off. `descent` defaults to `auto`, with `always` starting in
the Lapis Quarry and `off` disabling descents. Defaults are `ahead` 3 (0–10),
`radius` 3 (1–8), `finish_radius` 6 and `spacing` 6 (both 2–16 blocks).
Invalid `color_target` and `color_ahead` fall back to FF66FF99 and FFFFD166.

The reader checks one more pattern per segment. Idle guidance schedules nothing.
During attempts the walker samples every two ticks with a route, the recorder
every five and the inventory check every twenty only during the end wait.
Shapes follow target and setting changes. Only a learned finish writes points.

Values under `world.` are `race_name`, `race_millis`, `race_stop`, `race_stops`,
`race_delta_millis`, `race_best_millis`, `descent_layer`, `descent_area` and
`races_card`. Unknown values are absent. Triggers under the same prefix are
`race_started` (race, route, partial), `race_finished` (race, millis, best, delta),
`race_ended` (race, millis), `race_learned` (race, stops, how — run or record)
and `descent_done` (seconds, best).

### Not verified yet

Record the timer's capitals, spacing, colour, repeat rate, minute and hour formats
and any category text. Capture start, finish with and without personal best,
cancel lines and time limits to replace the position guess. Confirm
`CANCEL_RACE_ITEM` in 26.4, race and category names beyond Precursor Ruins,
and whether finishes coincide. Check the Lift Operator text, Lift title and
destination names (what does a locked layer look like since 0.28?), the four sidebar areas and
whether stored feet blocks land on the platform or one block above. The built-in way down is computed and
**not checked live by us**: every stop, the drops and both lift ways.
The built-in race routes are not checked live either: every stop, the names Giant Mushroom and Crystal Core in the timer (without a match
the race is learned as before), where a race with the way back ends, and whether the timer goes at once at the finish.

### Not in this run

Shortcut boxes, routes for the other race categories, category detection, skip or
reset keys, new commands, a line to the start and other languages are outside this run.

## Block outline (`world.block_outline`)

Off by default. On SkyBlock this replaces the outline only when Minecraft has selected a block.
It uses the same shape and reach, including steps, slabs and crops. No target means no drawing.
Pausing or leaving SkyBlock restores vanilla, including its high-contrast option.

- `color` and `fill_color` take hex RGB, for example `#62D6FF`. Invalid entries use the defaults.
  `strength` and `fill_strength` range from 0 to 100% (defaults 100 and 0). Set the first to
  zero for fill alone. Both zero keeps vanilla. `width` ranges from 0.5 to 8 pixels (default 3).
- `smooth` moves the new shape from the previous position over 80 ms for face neighbors.
  Longer jumps, a gap in targeting or Reduce motion show it immediately.
- `when` defaults to `always`. `tools` uses the held item's SkyBlock type for mining, farming,
  fishing and other tools. `ids` further limits either mode to exact SkyBlock IDs separated by
  commas or spaces, ignoring case. Leave it blank for all IDs. `not_ids` leaves items out in either mode.

The Fabric callback submits depth-tested gizmos and cancels vanilla only after successful submission.
Check Block outline in `/sbu diagnostics` or `world.block_outline_available` after targeting a block.
A missing or failed hook leaves vanilla in place.


## Waypoint look (`world.waypoint_style`)

On by default wherever waypoints draw. The defaults keep what each feature draws. This feature
only restyles or hides markers already drawn by a feature. It adds no shapes, reveals no new
locations and sends nothing. Turning off a feature's beam still removes it.

| Category | Place markers |
| --- | --- |
| `personal` | Saved waypoints |
| `route` | Ordered and mirror routes |
| `race` | Races and Deep Caverns descent |
| `diana` | Burrows and shared Diana positions |
| `shared` | Chat coordinates and guide line |
| `helpers` | Souls, clues, effigies and the fixed places of every module: chests, hotspots, crystals, gem veins, shafts, monoliths, pests, visitors, nodes and plants |

All settings use the prefix `world.waypoint_style.`. Distances are in blocks from the camera.

| Setting | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Off restores the original drawing without losing edits. |
| `opacity` | 100 | 0–100% of the original alpha of boxes, beams and lines. |
| `label_opacity` | 100 | 0–100% for names, on its own. |
| `label_shadow` | on | off or on. A dark outline around the letters, so names read over sky, snow and their own beam. |
| `line_width` | 2.5 | 0.5–8 for box edges. Routes and guide lines are 1.4 times as wide, with a dark rim. |
| `fade_near` | 0 | 0–32. Fill and beam fade smoothly to a quarter at the centre. Zero disables it. |
| `fade_far` | 0 | 0–1024. Start a smooth fade to zero here. Requires a positive start below the limit. |
| `max_distance` | 0 | 0–1024. Hide farther markers. Zero means unlimited. |
| `beam` | keep | keep or off. Beams always draw over blocks. |
| `beam_height` | 0 | 0–320 above the base. Zero reaches the sky. |
| `beam_hide_near` | 0 | 0–32. Hide closer beams. |
| `box` | keep | keep, outline, filled or off. |
| `labels` | keep | keep or off. |
| `distance_text` | keep | keep, on or off for the distance suffix. |
| `label_size` | 1 | 0.5–2 times the usual scale. Letters always cover whole screen pixels, so they grow in steps. |
| `label_far` | 32 | 8–256. Beyond it names shrink with distance, to half their size at least. Turning your head changes no size. |
| `label_hide_near` | 0 | 0–16. Hide closer labels. |
| `through_walls` | keep | keep, always or never for boxes, labels and lines. Marks on mobs (Dojo, Carnival) stay behind walls either way. |

Each category has a text setting, empty by default. Enter up to 200 characters such as
`opacity=60 beam=off max_distance=128`. Separate pairs with spaces or semicolons. Omitted keys
inherit the global setting. Numbers clamp to range (`label_shadow=off line_width=4` works too). Invalid tokens and incomplete tokens at the
limit are ignored. Lines span distances, so only opacity, width and through-walls apply to them.

`/sbu waypoint style` lists changes and ignored tokens. Add a category to see the effective look.
Try `/sbu waypoint style all opacity 70` and `/sbu waypoint style diana beam_height 20`.
A typo names the offending key or value without changing anything. Use
`/sbu waypoint style diana reset` to inherit everything again. `/sbu waypoint style all reset`
restores the global settings including the switch and leaves category overrides intact.

**One waypoint at a time:** marker type, opacity and colour are in the [waypoint screen](#the-waypoint-screen).

**Names and fog:** the game's fog colors text by its distance, letter by letter, outline included. In a dark cave the outer letters of
a far name at the edge of the screen turned black. Names that show through walls are therefore drawn within 8 blocks of the eyes, at the
same place and size on the screen and in the same order (`MarkerMath.beforeFog`). Names that walls hide still fade into the fog like the
blocks around them.

No tick work. Settings changes publish a new map only when the look changes. Each tagged group
needs one lookup per frame. Default groups use the original renderer. Other boxes, beams and
labels use one distance calculation each, with no new per-shape storage.

### Not verified yet

Check stroke and text fading with shaders off and on, compare short and sky beams, and stand on a
marker to judge readability, the 25% floor and both smoothstep curves. Compare `/sbu cost` on long
routes and Diana chains with and without overrides.

### Not done yet

Other modules' markers, the marker type in shares and imports, and label backgrounds.

## Sharing coordinates (#556)

Type `/pc !here` to share your block with your party. The hint shows the block, note and
channel. Press **Enter once** to fill the chat box locally. Check or edit the line, then press
**Enter again** to send it yourself. For example, standing at (12.8, 70.1, -29.5) in the Village
gives `/pc x: 12, y: 70, z: -30 | Village`. Each axis rounds down, including negatives.
Y is the block at your feet. Text before the token stays in place. Text after `!here` supplies
the note, otherwise the sidebar area is used if enabled and known. An empty note omits the separator.

Or bind the [Share key](everyday.md#share-key-everydayshare) and press it while no other line waits: its
card shows the same line for your block, and the next press within 10 s sends it to your party.
Set `key_what` to `waypoint` to send your nearest saved waypoint with its name instead; without one here it is your block.
Turn on `key_at_once` to send with the first press. If another line went away in the last three seconds
the press still only shows, since it may have been meant for that one.

Use `!wp gem 3` for a saved waypoint on this island. The whole tail is the name. An exact
match wins, then a unique prefix, ignoring case. With `!wp` alone you get the nearest saved
point. The hint shows its name and distance, and the full name becomes the note.

Use the current channel or prefix the line with `/pc`, `/p chat`, `/party chat`, `/gc`, `/oc`,
`/cc`, `/msg Bob`, `/w Bob`, `/r` or `/ac`. The last one warns that all chat is public.
An identical fill within 60 seconds warns of a possible refusal. For 15 seconds after filling,
a channel or public echo at the same block counts as confirmation, even if the note changed.
Another player sharing that block can also match. Outgoing private lines have no echo reader.
If Hypixel refuses a repeat during that window, a local line suggests adding a note.

SkyHanni reads the labelled coordinates and description, Skyblocker reads the note as an area
(only non-negative Y), and SBO reads the trailing note. An exact rare-mob name can become a
rare-mob share in SBO. These are format checks against the readers, pending a party test.

**Shared** shows the latest share per sender, newest first, with note, metres, compass direction
and seconds remaining. It uses ChatCoords' accepted markers, so channel switches, ignored players,
merging and saved-point proximity checks apply. Active Diana sharing handles rare-mob notes.
Open chat and click the card to keep the newest unkept entry on this island. The saved point
uses the channel colour and the sender plus note, shortened to 32 characters with a number if
needed. A saved point on that block stays unchanged. The temporary marker may overlap until
it expires or you reach it. The card clears on island change.

### Settings

Under `world.coord_share`, `enabled`, `area_note`, `card`, `keep` and `refused_line` default to on.
`key` (on) lets the Share key offer your block, `key_channel` is `party`, `guild`, `co-op` or `all`,
and `key_at_once` is off. `rows` defaults to 3 (1–5). `here_token` defaults to `!here` and `waypoint_token` to `!wp`.
If they coincide, the waypoint token becomes `!wp`, or `!wpt` if needed. For conflicts with
`world.diana_share.token` or `combat.vanquisher.token`, the first provider offering a hint wins.
Incoming lifetime follows `world.chat_coords.seconds`.

### Values and triggers

`world.coord_share_incoming` counts live entries. `world.coord_share_newest` gives a summary
like `Alice · 42 m NE`. `world.coord_share_newest_distance` gives whole metres when position
is known. Values clear off-island or when disabled.

| Trigger | Fields |
| --- | --- |
| `world.coord_share_filled` | kind (here or waypoint), channel, name (empty for here) |
| `world.coord_share_sent` | kind, channel |
| `world.coord_share_refused` | kind |
| `world.coord_share_kept` | sender, name |

### Not verified yet

Run `/sbu record` in a Hub party. Fill and send `/pc !here` and `/pc !wp <name>`. Capture
the party prefix and rank on the echo, then repeat a share and check the exact refusal and
its timing relative to any echo. Check guild and all-chat echoes with `/gc` and `/ac`.
Ask SkyHanni, Skyblocker and SBO users whether the marker appears at feet or ground level.
Click a received share and check `/sbu waypoint list`.

### Not in this run

A key to open prefilled chat is a follow-up requiring a platform
open-chat API or `{coords}` support in `/sbu key` (KeyBook). A `/sbu waypoint share` command
needs platform work. Keeping leaves the temporary marker alone. Ground snapping would need
block reads. Use [waypoint export](#waypoint-import-and-export-537) for whole routes.
There is no automatic sending, resending or retry tag.

## Guide line (`world.guide_line`)

An [area guide](#areas) adds the set source `area` and can signal arrival from any side, even with radius clearing off.

Use `/sbu line` on any SkyBlock island to check your destination. Add a target to draw a
straight line, a marker and a distance label. The near end follows you every frame. The command stays on your client. It never
moves you, sends coordinates or changes saved waypoints.

| After `/sbu line` | Destination |
| --- | --- |
| `120 -30` | A column. The line stays level as you climb. Only horizontal distance counts. |
| `120 70 -30 vein` | The centre of that block, with a filled box. Either form takes an optional name of up to 24 characters. |
| `120.9, 70, -30.2` | Spaces or commas work. Decimals round down to `120 70 -31`. |
| `~ ~ ~20`, `~5 ~-3`, `~+2 70 ~` | Your current block on each relative axis, plus the offset. |
| `x: -262, y: 58, z: 117`, `[120 70 -30]` | Paste any supported chat share, including SBO and Inquisitor lines. Its note becomes the name. |
| `clipboard` | Read up to 200 characters from the clipboard as the target. |
| `Blue vein` | A saved waypoint on this island, ignoring case. |
| `off`, `stop`, `clear` | Remove the line. |

Horizontal blocks run from −10,000 to 10,000 and y from −64 to 319. Zero is valid.
A new destination replaces the old one. If you're already there, nothing draws.
Leaving the island clears the line, including lobby changes that pass through no island.
Switching the feature off or restarting also forgets the destination.

Under `world.guide_line`, `enabled`, `clear_on_arrival`, `beam`, `through_walls` and
`notify` start on. The arrival `radius` defaults to 3 blocks (1–16). Keep the line after
arrival by turning off `clear_on_arrival`. To trigger another arrival, move more than
two blocks beyond the radius first. `notify` shows a two-second message. `sound` adds
a ping. Both `sound` and `follow_chat` start off. Following takes a newly accepted chat
marker only when there's no active line. `color` accepts RGB or ARGB hex, default `FF7AA2F7`.

For `/sbu widget`, `world.guide_line_active` is true while guiding. The other values share
the `world.guide_line_` prefix. `target` holds the coordinates, `name` the optional name,
`distance` whole blocks and `bearing` one of eight compass directions. `eta` estimates
seconds remaining from the last three seconds of progress, sampled every ten ticks.
It disappears below one block per second of progress or after a jump over 30 blocks.

| Trigger | Fields |
| --- | --- |
| `world.guide_line_set` | x, y, z, has_y, name, distance (−1 if unknown), source (command, waypoint or chat) |
| `world.guide_line_reached` | x, y, z, name, seconds since set |
| `world.guide_line_cleared` | reason (arrived, command, island, replaced or off) |

For columns, y is −1 and `has_y` is false on set.

With [walked paths](#walked-paths-worldwalked_paths) on, the line leads around walls: filled dots over ground you
have walked, hollow ones over ready-made paths, and only its last, unknown part is straight.

### Not verified yet

Run the client command test. Check steadiness while sprinting and riding, visibility against
bright sky and in caves with walls enabled, and clearing when leaving and re-entering an island.

### Not done yet

No simultaneous targets, waypoint name completion, dedicated HUD card or key bind. Use `/sbu waypoint add` to save a place.

## Walked paths (`world.walked_paths`)

In the settings: **Guide lines around walls**.

The mod remembers the ground you cover on foot and leads you along it. Where you have not walked yet it leads
along ready-made paths, so guides go around walls from the first visit. This is one switch, on by default, for every guide that uses it: `/sbu line` (also with a waypoint's name or from `/sbu area`),
the [commission route](mining.md#commission-route-362) to its first stop, the giver of a [Park quest](foraging.md#park-access-quests-foragingquests), the next [Fairy Soul](#fairy-souls-worldfairy_souls),
[relic](#spiders-den-relics-worldrelics) and [Enigma Soul](#enigma-souls-382), and the nearest
[gem vein](mining.md#glacite-gem-veins-miningtunnel_gems) a commission or your chosen gem asks for.

- The line lies on the ground as small square dots, one a block, so it never covers a mob. **Appearance > Guide line**
  (`appearance.style.guide_line`) turns it back into a drawn line, solid and dashed, or into dots to pick up.
- **Dots to pick up** (`pickup`, Marc 2026-12-29) hang above the ground, about one every two blocks. Walking over one, or
  close past it, picks it up: it flies to you with the sound of a light key press. **Pick up sound** (`appearance.sounds.trail`) is
  that (`light`), a fuller one (`clean`), a tap on wood (`wood`) or off. Each has five clips and never plays one twice in a row. Menu volume sets how loud. A dot keeps its place while the way is worked out again, and one you took does not come back while
  you stay near. Reduce motion leaves out the flight. It is a picture and a sound on your PC: nothing is sent.
- **Snow and climbs.** A dot lies on top of snow layers, petals and moss, not on the block below them. Ground above your feet
  has its dots tilted up towards you, and a ladder or a drop has one every block in the air, facing you.
- **Filled dots** (a solid line) are ground you walked, or whose blocks your game has loaded. Blocks in front hide it, unless you set the waypoint look of shared
  marks to show through walls. **Hollow dots** (dashes) are a ready-made path: you have not walked it, and the map may have
  changed since. **Faint and straight** is a stretch nobody knows: the last part to the target, or the first
  part when you stand beside a known way. A launch or teleport pad is a faint line to where it puts you. The
  next 48 places are drawn.
- Nothing useful known means the guide line is straight, as before. The commission route and the gem
  veins, relics and Enigma Souls then draw no line, as their marks already show the direction.
- An incomplete way is only used when it saves at least 16 blocks and ends closer than 60% of the straight
  distance. Otherwise it could lead you into a dead end.
- `/sbu paths` says how many blocks of path you know here. `/sbu paths clear` deletes this island's,
  on disk too. Off, nothing is learned and every line is straight, but the files stay. Ready-made paths are
  not yours: they are never counted, saved or forgotten.
- **Your own ground wins** where both are about as long: a ready-made stretch counts as 5% longer, and changing
  between the two as two blocks. A way can use both. It was 25% until #1612, which kept old detours: over 400 made-up trips an island
  ways came out 1 to 2% too long on average, and up to 38% at worst.
- **The best way over the ground itself** follows within about a second: [below](#the-ground-itself-1612).
- `world.walked_paths.mapped` ("Ready-made paths") is on by default. Off, only your own ground counts.
  A line still appears only when you asked for one or a commission needs it.
- A guide can keep its own line out of a few places (`Trail.avoid`), such as [Rescue missions](#rescue-missions-combatrescue) around guards.
  No step passes through one, nor does the straight stretch to the line or from its end; where that is not possible there is no line.
  Other guides are not affected. It avoids only the places it is given and does not make a way safe.

### Which place a guide leads to

The guides to Fairy Souls, relics and Enigma Souls share one rule (`features/world` `collect/Lead`): **a round by walking distance** over
known ground, yours and the ready-made paths. It is a good order, not a proven shortest one: nearest first, then parts are
turned round or moved while that saves something. A pad counts as ten blocks, and ways that lead one way only are used that way.

- The round is followed as it is, so the guide does not go back and forth. A find in turn just goes on to the next place. A new round is
  worked out when a place is found out of turn, comes new or was visited in vain, when what is left of the way grew by 15 blocks (you go
  somewhere else, or fell), when no way was known for about four seconds, and when the ways themselves change. The next place then stays,
  unless another beginning saves 30 blocks.
- **Places without a known way come after the round** and are never dropped. One within four blocks is taken along. From the last place of
  the round the nearest of them is next, and once you stand on ground that leads on, a new round begins.
- **A place without a way back waits** until everything that is open from here is done, so nobody has to climb out of a pit early.
- It is worked out in the background, in well under a second. Until then, with `world.walked_paths` off or where no way
  is known, the older rule below decides.

Walked in a test on the bundled paths, from the warp along the line, over the places that have a way (2026-12-24):

| Round | Nearest in a straight line | Round |
| --- | --- | --- |
| Hub, 81 Fairy Souls | 8,586 blocks | 7,806 (9% less) |
| Spider's Den, 20 of 28 relics | 2,604 | 2,397 (8% less) |
| Rift, 40 of 52 Enigma Souls | 8,130 | 6,424 (21% less) |

With the unreachable places counted straight through walls, the Den is 3,278 against 3,150, and the Rift 8,329 against 8,436: there, leaving
the twelve for last costs what the round saves. No round was walked by us on the live server.

**Without a round** the nearest place in a straight line is next. Once a way leads to it, that place is **held**: line, beam, card and warp suggestion stay on it, because a way
around a wall first goes away from it and past others. It is given up only when

- it is found, or no longer missing for another reason;
- you stood at it (5 blocks, at the end of the way and not behind its wall) and walked on (15 blocks): it then comes last;
- a known way to the nearest other place is less than half as long as what is left of this one, or that place is within 4 blocks. What is left only
  shrinks along the way, so the guide cannot go back and forth;
- no way was known for about four seconds and another place is less than half as far in a straight line. A fall or a pad does not count.

With `world.walked_paths` off nothing is held.

#### One line at a time

At most one guide draws a line along the ground, whichever module it is from. The others keep marks, cards, counts, values and alerts,
ask for no ways, and draw their line again by themselves when the first one ends.

A guide of something you are not doing rests altogether, whatever its rank, and gives the line away
([What you are doing](everyday.md#what-you-are-doing-everydayactivity)).

**Who goes first**, from the top (`GuideLines.Rank` in the api):

| Rank | Guides | Why there |
| --- | --- | --- |
| `ESCAPE` | [Matriarch](#matriarch-combatmatriarch), out of the Belly | The acid rises, and no other line knows the way out |
| `GUARDED` | [Rescue](#rescue-missions-combatrescue), from the briefing to the first stop | A line that does not know the guard places would lead through them |
| `ASKED` | `/sbu line`, `/sbu area`, a chat marker with `follow_chat` on | You named this very place |
| `SEARCH` | [Hideyho](foraging.md#critter-safari-foragingsafari), [Hotspot Radar](#fishing-hotspots-fishinghotspots), [Egglocator](#hoppity-eggs-worldhoppity_eggs) | You just began it, and it is over in minutes: a guess of the radar lasts 90 seconds |
| `SEARCH` | [Hideyho](foraging.md#critter-safari-foragingsafari), [Hotspot Radar](#fishing-hotspots-fishinghotspots), [Gwendolyn](mining.md#crystal-hollows-pass-mininghollows_pass) after a refused entry | You just began it, and it is over in minutes: a guess of the radar lasts 90 seconds |
| `TIMED` | Rescue to the agent and on the route, [a quest that is ready](#faction-reputation-and-quests-combatcrimson_quests) to the Town Board | A time limit, or a reward to fetch today |
| `SEARCH` | [Hideyho](foraging.md#critter-safari-foragingsafari), [Hotspot Radar](#fishing-hotspots-fishinghotspots) | You just began it, and it is over in minutes: a guess of the radar lasts 90 seconds |
| `TIMED` | [Shiny Pig](#shiny-pigs-worldshiny_pigs) to its orb, Rescue to the agent and on the route, [a quest that is ready](#faction-reputation-and-quests-combatcrimson_quests) to the Town Board | A time limit, or a reward to fetch today |
| `STARTED` | The next open quest after reading the board, [Honeyhives](foraging.md#honeyhives-589) after a loot, [Floor Drops](foraging.md#floor-drops-foragingfloor_drops) after a pickup, a [Fairy Soul](#fairy-souls-worldfairy_souls) hunt (guide opened or second find), [relics](#spiders-den-relics-worldrelics) after a click or `/sbu relics`, [Enigma Souls](#enigma-souls-382) after a find or a Guide page | You are doing it now, and each ends by itself when you stop: the hunts 30 minutes after the last sign |
| `STARTED` | The next open quest after reading the board, [Honeyhives](foraging.md#honeyhives-589) after a loot, [Floor Drops](foraging.md#floor-drops-foragingfloor_drops) after a pickup, a [Fairy Soul](#fairy-souls-worldfairy_souls) hunt (guide opened or second find), [relics](#spiders-den-relics-worldrelics) after a click or `/sbu relics`, [Enigma Souls](#enigma-souls-382) after a find or a Guide page, [presents](#presents-in-the-lobbies-worldlobby_hunt) in a lobby after a click | You are doing it now, and each ends by itself when you stop: the hunts 30 minutes after the last sign |
| `SEARCH` | [Hideyho](foraging.md#critter-safari-foragingsafari), [Hotspot Radar](#fishing-hotspots-fishinghotspots), [Egglocator](#hoppity-eggs-worldhoppity_eggs), [wooden buttons](#wooden-buttons-worldrift_buttons) after a hit | You just began it, and it is over in minutes: a guess of the radar lasts 90 seconds |
| `TIMED` | Rescue to the agent and on the route, [a quest that is ready](#faction-reputation-and-quests-combatcrimson_quests) to the Town Board | A time limit, or a reward to fetch today |
| `STARTED` | The next open quest after reading the board, [Honeyhives](foraging.md#honeyhives-589) after a loot, the [next tree](foraging.md#tree-timers-and-next-tree-foragingtree_regrow) after you cut one down, [Floor Drops](foraging.md#floor-drops-foragingfloor_drops) after a pickup, a step of a [guide for new players](guides-menu.md), a [Fairy Soul](#fairy-souls-worldfairy_souls) hunt (guide opened or second find), [relics](#spiders-den-relics-worldrelics) after a click or `/sbu relics`, [Enigma Souls](#enigma-souls-382) after a find or a Guide page, [Montezuma](#montezumas-soul-worldmontezuma) with the detector in hand | You are doing it now, and each ends by itself when you stop: the hunts 30 minutes after the last sign |
| `CHOSEN` | [Gem to farm](mining.md#glacite-gem-veins-miningtunnel_gems), the line to [Critter](foraging.md#critters-395) places (`spot_beam`) | You switched it on, but it is there on every visit |
| `TASK` | [Commission route](mining.md#commission-route-362), [Park quests](foraging.md#park-access-quests-foragingquests), the pad after a [refused warp](#areas) | On by default, and the task waits as long as it has to. The refused warp asked for no line |
| `SPARE` | Gem veins for a commission | Only leads where the commission route knows no way |
| `COLLECTIBLE` | Fairy Souls and Enigma Souls outside a hunt (`hunting_only` off) | There on every visit, whether you look for them now or not |

**No flicker.** A guide keeps the line until it ends, until it has had no way for two seconds (a jump or a step beside the known ground is
no end), or until a higher one has a way. A higher one without a way takes nothing. Guides of the same rank never take it from each
other: with a soul hunt and a relic hunt in the Spider's Den, the one that led first goes on. At its goal a guide keeps the line while
the next one is chosen, so a few steps back and forth change nothing.

What is special about some:

- **Your own line waits only for a way out of danger**, the first two ranks. Its marker, beam, distance and arrival stay, and so does the value
  `world.guide_line_active`. Before #1347 both lines were drawn then.
- **On the route of a rescue mission** the trail runs through the stops as recorded and looks for no shorter way. What ranks lower draws none
  until the mission ends.
- During a rescue mission and in the Belly the guide to the next quest hides its marks too, and during a Hideyho search the soul hunt does.
- **Rounds** ([above](#which-place-a-guide-leads-to) and the foraging guides) go on where they were, worked out again when you are more than 15 blocks from there. While they wait
  the nearest place is marked, and a place you stand at does not count as visited in vain. The Hideyho search keeps the place it marked first.
- **Fairy Souls** have two places in the order. When a hunt begins they take the line from a commission at once; when it rests, the commission is back at
  once. Where no way is known their line is straight and still counts as one, so a hunt keeps it until it ends.
- The next quest: its two minutes without coming nearer begin again afterwards. Being there still ends it.
- A Park quest giver you never met is marked only where a way is known, so that alone is asked until it is.
- Critters with `spot_beam` off draw no line, so their marks do not wait either.
- A feature that is switched off, paused or broken gives the line back at once, and so does a warp.

Not part of this are lines that do not follow the ground: `/sbu route`, races, Diana's burrows (the spade only points there), the piles
in the Belly. The line of a [dungeon role](dungeons.md#speedrun-roles-dungeonsroles) goes from door to door,
but waits for a line you asked for. `/sbu area` measures ways to compare entrances and draws nothing with that.

**For features:** `context.own(context.service(GuideLines.class).join(id, rank, this::update))`. Look for a way only while `waits()` is false, say
what came out with `lead(found)` before drawing, and call `rest()` when there is nothing to lead to. `OneLineTest` in `bench` has every
two guides that meet on one island: add a new one there. Nothing here was checked on the live server.

**What counts as a step.** A place is kept every three blocks and at every bend, and joined only to the
place you came from. Warps, Etherwarp and every other position set by the server, launch pads, hooks,
flying, gliding, riding, bubble columns and falls over 10 blocks end the way, so the next one starts
unconnected. Jumps count when they rise at most 2.5 blocks and cross at most 20. Coming down more than
1.3 blocks through the air is a step down only. Walking beside a known way joins it when the blocks
between are free and there is ground below, within two blocks.

#### The ground itself (#1612)

Known paths are only as good as whoever walked them. So the mod also keeps a map of the ground and works out the way over it
(`world.walked_paths.ground`, "Find the best way", on by default). The known way shows at once, and the better one replaces it
when the background worker is done.

- **What is read:** every chunk the game loads on the islands below, once per visit and nearest first, two a tick. After a block changed
  in how it can be stood on, that chunk is read again a second later. Mined ore that turns into another block changes nothing.
- **What is kept:** for each block column the heights a player can stand at, the room above and whether it is ground, stairs, water or a
  ladder. **No block names**, so ore, chests or anything hidden cannot be read out of it, and nothing in the api offers it.
  One file per island beside the paths (`<island>.ground`, about 1 KB a chunk), on this computer only. The Crystal Hollows and
  other lobbies stay in memory. `/sbu paths clear` deletes it too.
- **What a way costs:** its blocks, and more for jumps, water (double), ladders, falls over three blocks (ten at most) and walking right
  beside walls and edges. A gap of one block is jumped. Lava, fire, cactus, portals, closed doors and invisible walls are never entered,
  and pads only when the way uses them.
- **Where the ground was never loaded** it goes on over your own and ready-made paths, so the first visit is covered too. Without a way
  all the way to the target the known answer stays.
- The line stays unless another saves at least 4 blocks and 5%, or is that much longer because the old one closed. More ground is
  looked at every three seconds. A step that turns out to be shut is left out until the target changes.
- **The choice between places** uses it too. A round asks the ground how far it is from you to every place and from the six nearest
  ones to the others, so the first stop is the shortest walk and no longer the shortest known path. A place no known way leads to
  counts as soon as the ground does. A feature that picks one of a few places asks the experimental `WalkedPaths.walks()`: one
  number per place, from the known ways at once and from the ground a moment later, by one search for all of them (100 ms on the
  worker over 406 chunks; within 0.6% of the real way on average). The same list means nothing changed.
- Warp suggestions still measure over known paths alone.
- `/sbu paths` says how many chunks are mapped and how many blocks the guide lines got shorter since the game started.

Measured in the cloud on natural terrain (2026-12-29): copying a chunk takes 0.01 ms on the client thread, the rest 0.5 ms on the worker. A way
of up to 300 blocks takes 7 ms on the worker (median, 38 at most), a place nobody can reach 90 to 180 ms. 416 chunks take 1.3 MB of memory. A test
player with only the movement keys followed the line to all six places over hills, woods and water
(`tools/cloud/gametest.sh -Dsbu.gametest.ground=true`). **Not measured on Hypixel's islands**: how much shorter ways get there,
and whether barriers, pads and decoration read well.

**When a map changes.** A step that is closed by a wall within 8 blocks of you is forgotten and the way
is searched again. New ground is learned as you walk it. A ready-made step closes until the game ends, and only
when the wall also stands a block higher, as these steps are straight lines over ground that may rise between.

**Ready-made paths.** From the island graphs of [SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO)
(MIT, commit `cf1cf3a7`, notice beside the files): 32,531 places and 86,367 steps on the eighteen public islands
below, about 120 KB in the jar, in `core/src/main/resources/skyblockultimate/ways/`. `python tools/world/build_ways.py <folder> <commit>`
builds them again, byte for byte. We take positions, neighbours and lengths; a place there is the mapper's eyes, ours the
feet. Drops stay one-way. Left out by rule, counted per island in `ways.csv`: 53 steps further than 48 blocks sideways
(portals, flights), 23 up to ledges the source marks as reached with an item, 68 climbs too steep to walk and too
far sideways for a ladder, and 21 up to ledges joined to all the ground below them. The way down stays. Such
a ledge can then have no way up: the line ends below it and the rest is faint.

- **Corrections:** when Hypixel changes the map, the [data repository](data-repo.md#ways) can close and add paths without a mod
  update. There are none yet.
- The Mines and the Glacite Tunnels are one island in two parts that the source does not join. There is no way from one to
  the other (use `/warp base`), so no line that would end at a wall.
- **Crystal Hollows:** the tunnels are the same in every lobby ([mining](game/mining.md)), only the structures stand elsewhere. A step that a structure or
  a block closes is closed for that lobby only, and your own ground there is kept in memory as before.
- Not included: Mineshafts (they differ) and the Alpha network (its maps can be newer).
- Lotus Atoll and the Safari came later (#1320), on this evidence and not on a visit of ours. SkyHanni and Skyblocker both know
  the modes as `lotus_atoll` and `safari`, and NotEnoughUpdates-REPO keys their Fairy Souls the same way. All 10 souls there
  lie within three blocks of a place in SkyHanni-REPO's graphs, and the [wiki list](game/guides/fairy-souls.md) agrees. SkyHanni leads
  everyone by one fixed graph, and neither mod treats the Safari's map as different per visit. Not known: whether parts
  of the Safari open or close during a visit.
- One island is loaded per visit, on the worker. A file that does not load is one line in the log.

**Where.** Hub, Farming Islands, Park, Galatea, Torrhus Canyon, Gold Mine, Deep Caverns, Dwarven Mines,
Spider's Den, End, Crimson Isle, Backwater Bayou, Jerry's Workshop, Rift, Dungeon Hub, Safari and Lotus Atoll: one file each
in `config/skyblockultimate/paths/`, at most 6,000 places (165 KB). A full island drops the tenth walked
longest ago. Structures and Mineshafts differ per lobby, so what you walked in the last few of those and the Crystal Hollows is kept in memory only.
Private islands, the Garden, dungeons, Kuudra and islands we do not know are left out. The Alpha network has its own files.

**Why its own store.** The [Tunnels](mining.md#glacite-tunnels-map-miningtunnels_map) and Hollows maps keep
flat six-block and larger cells for drawing, without height per step or the order they were walked in. No
way can be read from them. Other features should ask the experimental `api.world.WalkedPaths` instead of adding a third.

### Not verified yet

On Hypixel: that launch pads and Etherwarp leave no step, lag corrections do not cut ways too often,
speeds of 400 and more still learn while jumping, and lines on stairs and slopes read well.
No ready-made path has been walked by us on the live server. Look for: steps through ground or air, ways up that need an
item, doors that close a step although you can open them, pads that need a quest, and whether hollow dots read well.

### Not done yet

Ways are not shared between players. Warps are not part of a way, and pads only on ready-made paths. Ordered
routes keep their own straight lines.

## Tia’s 9f relays

`world.tia_relays` waits for Tia’s assignment. The card shows the step out of nine,
destination island and a short clue even on another island. Warps and restarts restore
the open step from the profile tracker without an alert. The maintenance completion
line clears it. Opening Network Relay on the destination island saves your standing
position for this account. Future visits show a distance label there when in view.
There are no bundled relay coordinates.

Right-click the highlighted **Hear** chip. Listen to all four in any order.
Numbers appear after two chips share a sound and can change as you hear more.
Once all four are ranked, left-click from #1 up, following the highlight.
Equal pitches use slot order. Right-click again to replace a reading. Only positional
sounds within two blocks and 500 ms of a right-click qualify. Done! clears the marks.
You make every click. The optional mute suppresses wolf whines within eight blocks
of the active learned spot, including unrelated whines while you stand there.

SkyHanni evidence for the observed catalogue entries comes from `Relay.kt`
(`chat.tia.relay_1` through `relay_9`), `TiaRelayWaypoints.kt` (`chat.tia.finished`)
and `TiaRelayHelper.kt` (`menu.network_relay`, `lore.tia.hear`, `lore.tia.done`).
Check sound timing, equal pitches and the live menu in the optional Hub playtest.

## Areas

`/sbu area <name>` leads to an area, a house or cave, an NPC or a place such as a shop or a forge, on the public islands
also when you have never been there. The line follows [known ways](#walked-paths-worldwalked_paths) where there are any.

| Command | What it does |
| --- | --- |
| `/sbu area` | Opens the list below. The key "Find a place" does the same (unbound; set it under Controls). |
| `/sbu area near` | In chat: the five nearest areas and three nearest NPCs, with metres on foot and a direction. `~` is a straight line: no way is known there, so the walk is probably longer. An active line comes first. |
| `/sbu area forest` | A line to the entrance that is closest on foot, of the five nearest in a straight line. |
| `/sbu area blacksmith (npc)` | The NPC, where an area has the same name. Without it the area wins, and the answer says how to get the NPC. |
| `/sbu area bank (gold mine)` | The one on that island. Without it this island comes first. |
| `/sbu area new year`, `spooky` or `zoo` | An event of the Hub under its own name: Baker, Fear Mongerer or Oringo. Each is only there around his event. |
| `/sbu area safari bells` | [A round](#rounds) over all seven bells. Other islands have others. |
| `/sbu area skip` / `back` | In a round: leaves this one out, or returns to the last one. |
| `/sbu area off` or `stop` | Ends the line, and a round with it. |
| `/sbu area forget forest` | Drops what you learned about it: your own entrances, and the bundled ones you found wrong count again. What comes with the mod is not deleted. |

**The list.** Pages for areas, houses and caves, NPCs, shops and other places, and rounds of this island, nearest first: on foot where a way is
known, else in a straight line with `~`. Six per page, then "+N more". Type to search; a search also finds places on other islands and names
the warp. One click starts the line and closes the list. "End line" stops an active one. While a round
runs, its own page on top has "Skip this one" and "Go back".

**Which name is meant.** Exact names win, then beginnings, then parts of a name. Among equals: areas you visited, then
bundled areas, then NPCs, then other places. Case and accents do not matter. Several equal matches are listed, up to four.
Command completion offers your areas and the five nearest others; once you type, every name that begins with it.

**Another island.** You get a warp to type yourself: the one named like the place, else the closest usable landing, else the
first warp without a known lock. Where we know no warp, the answer names the island. Arrive within two minutes and the line
starts once the sidebar and position are ready. Another area command cancels this request.
Leaving the island clears an active line. The mod never sends commands or moves you.

**Without its warp, on foot.** When the Fast Travel menu or a refusal showed that you lack the island's main warp, and you have used no other warp there,
the answer leads to the launch pad, portal or person instead and names what opens the island: "Pearl Dealer is on another island · no warp yet, so on foot:
Pad to Spider's Den · needs Combat 1 · The End needs Combat 12". If you have a warp to an island further along, that comes first ("so /warp spider first, then
Pad to The End"). After each arrival the line goes on to the next step, and on the last island to the place you asked for. A skill level the [guides](guides-menu.md)
saw as reached is left out; one that is too low says what you have.
A warp you typed (or its short command) and that the server refused shows the first step, with one small line; the chat line stays the one about the
[scroll](everyday.md#bundled-names-by-destination). Nobody asked for that line, so it is less than a question: it is drawn on the island of the refusal only
and does not go on from the next one, it leaves a line of yours alone, and it ranks `TASK` in the [order of guide lines](#one-line-at-a-time), below
everything you began yourself. When a skill level we know is too low for the pad or the island, no line is drawn and the small line only says what is
missing ("The End needs Combat 12, you have 9"). A place you asked for with `/sbu area` before the refusal keeps its `ASKED` rank and its way over
several islands. Nothing begins without a question or a refusal. `/sbu area off`, any other line, another area command or ten
minutes without an arrival end a way you asked for. It is the ordinary guide line, so its way around walls is the same.

The 16 steps are `data/world/island_ways.csv`: places from the `jump_pad` nodes of SkyHanni-REPO's island graphs (MIT), conditions from
[our guide](game/guides/islands-and-travel-scrolls.md). Rebuild with `python tools/world/build_island_ways.py <SkyHanni-REPO folder> <commit>`. The pad from the Park to
Galatea is on no map we know, so that step ends at Jungle Island. No place and no condition is checked live.
The three steps through the mines (pad to the Golemforge, pad to the Deep Caverns, Rhys) were compared on 2026-12-25 with the map since
patch 0.28: the source's graphs name the Golemforge, its lifts and Smelter Sienna, Rhys stands where our [descent](#races-and-the-deep-caverns-descent-worldraces)
ends, and all three are within two blocks of the places in [our travel guide](game/guides/islands-and-travel-scrolls.md). A test holds
that. Our recordings never go to those two islands, so that is still not a live check.

**On the way.** Every 20 ticks the guide checks for an entrance at least 15 blocks closer, on foot where a way is known. It
switches quietly. Entering the named area from any side ends the line immediately. At an NPC or another place the line ends by
distance, without a message. If radius arrival clears the line of an area but the sidebar still disagrees three seconds later,
your own point is discarded and a bundled entrance is set aside for you. Houses and caves are never set aside: not every one
has a sidebar name.

**Your own ground wins.** Once you have visited an area only your own points for it count. Before a command nothing
of the bundled list is read, shown or counted.

### Rounds

Things you visit one after the other are a round: `/sbu area safari bells` leads to a bell, on arrival to the next, and ends after the
last. There are 26 on fourteen islands: Safari Bells, Hideyho Spots, Floor Drops, Fishing Hotspots, Wormholes, Hideonleafs, Hideonsuns,
Honeyhives, Protected Trees, Pangolin and Sanger Spots, Golem Spawns, Crimson Minibosses, Blood Effigies,
Rift Eyes, Emissaries and Spot's Places. Fairy Souls, relics, Enigma Souls, the [wooden buttons](#wooden-buttons-worldrift_buttons) and
[Montezuma's soul](#montezumas-soul-worldmontezuma) have guides of their own that know what you still miss; the command says so. Hoppity's eggs have [theirs](#hoppity-eggs-worldhoppity_eggs).

- The order is the [round by walking distance](#which-place-a-guide-leads-to) of the soul guides, worked out again when you go somewhere else or tick one off out of turn.
  SkyHanni's `/shnavigateall` keeps its list as it was.
- **Spot's Places** (`/sbu area spot` in the Gold Mine, for the Feline Scrap) keep the order of the data: the NPC runs on to the next place once you clicked him
  until he vanishes, so only the first open place counts and leads. Names of such rounds: `AreaRound.IN_ORDER`.
- **"Visited" means you stood there**, within the guide line's `radius` (3 blocks). No mod we know reads a message about a rung bell, so we cannot tell whether you
  rang it. One you pass counts too. One you leave after coming within 5 blocks, but not to it, comes last.
- **Skip and back.** `/sbu area skip` goes on without this one. `/sbu area back` returns to the last one you visited or skipped and stays with it until
  you stand there; again, to the one before it. The [list](#areas) has both as buttons.
- One small line per stop ("Safari Bells 3 of 7"), the last one "Safari Bells · all 7 visited", or "6 of 7" with one skipped. `world.guide_line.notify` off hides them.
  `/sbu area near` shows how many are done.
- `/sbu area off`, any other line or leaving the island ends it. The command again starts over. Asked for on another island, it begins on landing.
- With `clear_on_arrival` off the line to the last one stays, as after every arrival.

A round is a `round` row of the list below, from the source's tags (`ROUNDS` in `build_areas.py`). Magma Boss walks about, so his ten marks are one stop.

### Places that come with the mod

`area_places.csv` has 968 names on eighteen islands (139 areas, 139 houses, caves and biomes, 567 NPCs, 97 chosen places and 26 rounds), from the island graphs of
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, commit `cf1cf3a7`, notice beside the file).
`python tools/world/build_areas.py <folder> <commit>` builds it again. Signs of one border within 48 blocks (24 for houses) are
one entrance; mapper notes, landmarks, souls, eggs, most mobs and ores are left out.

**The Safari and Lotus Atoll (#1328)** have 11 and 15 names.

- Lotus Atoll: Tewtil Tunnel, Lotus Eater's Cave and Lotus Highlands (the source has a small l), as in Skysoft's list of areas, which it
  compares with the sidebar. The eleven NPCs and Ship Navigation.
- The Safari's Forest, Haunted, Cavern and Icy Biome are kept like houses. No mod we know reads them from the sidebar: SkyHanni takes them from the graph.
  If the sidebar names one, entering it ends the line; if not, the line ends at the entrance, and no entrance is set aside as wrong.
- Also there: Safari Manager, Archie, Hunter Tobias, Birdwatcher Tim, Birdfeeder, Safari Essence Shop, and [rounds](#rounds) over the bells, Hideyho spots and floor drops.
- Left out: Hunter Dennis (the wiki lists three other places for him than the source), "Luigis Mansion 64", "Ritual" and "Gem Podiums" (the mapper's words),
  Spawn, Your Ship and Island Guide, as on other islands.
- Known ways lead to each of these places but Researcher Tay. He stands on a floating island that Researcher Kay throws you up to, so ask for Kay first.

- **No position was checked live by us**, and there are more places than these. A point is where the mapper stood: beside an NPC, just inside an area.
  Seasonal NPCs are in the list all year.
- **Crystal Hollows:** the five zones and the Nucleus, the crystals' places in it, its NPCs and shops, and the Worm Fishing Water. Structures move, so they are not
  in the list ([Hollows locations](mining.md) learns them).
- Not included: private islands, the Garden, and the Alpha network, whose map can be newer.

### Signs to new areas

`signs` (off by default) writes the names of areas you have not been to where they begin: at most three, the nearest ones in plain sight
within 40 blocks, fainter with distance. A name is gone for good once you were there, also with `learn` off until the game closes.

- A place is the mapper's sign just inside an area where another one begins. Signs within 48 blocks are one, so on a wide border the name can
  stand to the side of your way. An area without such a sign has its name in the middle.
- `signs_small` adds houses and caves. Not every one has a sidebar name, and those keep their sign. The Safari's biomes count as such.
- The area your line leads to has the mark of the line instead. Nothing on the Alpha network, in the Crystal Hollows or before the sidebar names an area.

### What gets saved

`world.areas` and `learn` default on. Learning is silent. Optional `enter_line` shows
“Entered Forest” for two seconds on a qualifying change. The first reading is a baseline.
An area change records the block at your feet and where you came from. A three-second stay
can supply an inside point for a place with no entrance. A missing position, a server or
island change, or a step over 40 blocks pauses learning for three seconds while the sidebar catches up.
None and island names are ignored. Private Island, Garden, Crystal Hollows, Glacite Mineshafts,
dungeons, Kuudra and Alpha are excluded.

The local atlas is shared across profiles. It holds 400 places, up to 60 per island. Entrances
within 12 blocks merge. Above six, the older of the closest pair retires. Changed data saves
at most once every 30 seconds and on shutdown or feature restart. Bundled places are never saved as yours; only
the entrances you found wrong are remembered. Nothing is downloaded.

### Needs recording

Check sidebar lag at high Speed, launch pads crossing the jump threshold, unexpected sidebar
names and vertically stacked areas in the Dwarven Mines. Try the Hub “Find an area” step. Bundled places: whether NPCs still stand
there, whether area names match the sidebar (on the Safari whether it names the biomes at all), and whether three seconds are enough before an entrance is set aside.
Not done: an inventory
list or HUD card and sharing.

Signs to new areas: whether they stand well on Galatea (28 areas close together) and in the Rift.

## Not done yet

- #373 (unverified) · Use `/sbu record` for a full Kuudra run on any tier from arrival
  to the boss. Walk past every pile and drop-off. Confirm the island id, every Elle line
  and phase keyword, recovery wording, whether a personal pickup line exists, and drop
  and build tags before and after filling. Check Giant invisibility, the held block id
  (`minecraft:chest` assumed), whether fuel uses Giants too and the chest-to-feet offset.
  If over about three blocks, add holder yaw to `BlockSeen` in a later change to move
  the marker. Check the sidebar objective for a cheaper phase signal.

- **Fire (#363)** needs `/sbu record` through T2 and T3/T4 with another nearby Demonlord.
  Check the plain pillar text, singular `hit`, duplicate 7s updates, landing distance
  (`link_range`), boss tag loss during demons, DDR thresholds by tier, the block or particle
  for each pit (`DEFAULT_PIT_BLOCKS`) and any chat for either attack. Take a screenshot to
  measure `PILLAR_HEIGHT` and `TAG_GAP`.
- No signal yet for the 3.5-second fireball wind-up. Per-pit outlines need known block IDs.
  Vanilla tag changes, Immolate warnings, sound or particle suppression and a Slayer card
  row are outside #363. Fire has its own card.

- **Damage numbers (#355)** need `/sbu record` for normal and crit hits on Hub mobs, multi-hit
  or ferocity attacks, a multi-target ability, a dungeon run and a public lobby with others
  fighting beside you. Check frames and suffixes, lifespan and missed four-tick reads, other
  players' hits, burst timing and spread, and numeric holograms needing a higher minimum.
  Capture screenshots of a compact crit and merged burst to check colour parts and clean
  hiding with a null name. Recordings contain plain text only.

- **Mob health (#347)** needs `/sbu record` in the Hub and Crimson Isle with a current/max
  mob, current-only mobs first seen full and damaged, a kill, a dungeon run with starred
  mobs and a public fight with several players hitting one mob. Check missed `mob.name`
  formats, family maxima and how often someone else's hit draws Target away. Screenshot
  ■ and □ and the gap between name and head to tune `BELOW_TAG` and `ABOVE_BODY`.

- **#306, unverified** — Record post-kill spacing, `Next LVL in`, number formatting, maxed
  text, whether tiers I and II print XP, and whether `LVL UP! ➜` comes before or after XP.
  Capture “Talk to Maddox to claim your … Slayer XP” for the separate rewards feature.
  Check the boss title, Boss Leveling Rewards lore (cumulative or within-level, maxed wording),
  main menu levels, tier locks and whether `Reward:` includes Aatrox. Verify Spider level 1
  (5 or 10), Vampire V (160 or 150), SLASHED Pricing and how Aatrox and Aura stack.

- #319 (unverified) · Record a Kuudra join to confirm the island reads `kuudras_hollow`
  instead of `crimson_isle` and time the first inventory snapshot relative to arrival.
  Confirm `TOXIC_ARROW_POISON` and especially `TWILIGHT_ARROW_POISON` in the snapshot.
  Check whether sacks or the quiver supply poison (currently inventory only), and measure
  consumption per shot in Kuudra before estimating runs left.

- #287 (unverified) · Record Broodmother's tab line, every stage and actual durations, plus
  the Protector widget through a stage reset. Capture Eyes placed and Dragon widgets and
  Dragon eye, egg, spawn and down chat.
- #287 (unverified) · Record both Arachne summon messages, first boss line and down line.
  Time Calling and Crystal separately. Magma Boss is excluded because the old Blazing
  Fortress signal is gone.
- #294 needs live recordings of every rare name tag, especially The Loch Emperor, Wiki Tiki
  and Water Hydra's second phase. Measure catch-to-spawn delay and player distance, check
  entity ID changes, time each species' actual despawn and compare a kill with a despawn.

- **#293, unverified** — Record each slayer's tags as `Mob.name` reads them, the first tier of
  each miniboss and which rider or mount box belongs to Primordial Jockey. Check the exact
  `SLAYER MINI-BOSS <name> has spawned!` wording, whether only the spawner gets it and the
  delay between chat and the name tag.
- **Unverified (#329)**. Record higher-tier fights with `/sbu record`. Check the carried block,
  flying helmet and real placed `minecraft:beacon` versus a display entity, explosion timing,
  `BlockMined` on a clear, landings beyond 12 blocks from the boss, decorative beacons,
  skull skin (built in, not seen live), height and count by tier, and which tiers use each mechanic. Watch tick time
  in `/sbu status` during the 25³ scan.
- Hiding Voidgloom particles and a damage indicator remain separate work. Hit shields already use `slayer.boss_phase`; the laser countdown is `combat.void_laser` (#393).
- Record the shield and hit glyph, immunity, demon ownership tags (`Spawned by`), both chat
  warnings and `Attuned:` lore before and after a flip. Check when `HELD_ITEM` refreshes.
  Verify the Firedust line (`FIREDUST_DAGGER`, `BURSTFIRE_DAGGER`, `HEARTFIRE_DAGGER`)
  and Twilight line (`MAWDUST_DAGGER`, `BURSTMAW_DAGGER`, `HEARTMAW_DAGGER`) IDs.
- **RNG recording.** The menus with a selected drop are recorded (2026-12-17). Still open is the RNG Meter
  button with nothing selected: without words that say so we treat it as unknown and stay silent. The meter's own page
  is enough: drops to pick and none `SELECTED` means empty. Record that, a kill
  and a reset. Check `menu.combat.slayer_rng` (boss title), its `_selected`, `_progress` and
  `_none` lore keys (`SELECTED`, `Slayer XP: 0/7,977`, explicit no-selection message) and
  `chat.combat.slayer_rng` (`RNG Meter - 500 Stored XP`). Chat uses the sidebar boss, including
  the 15 seconds after the quest disappears. Refresh the menu after a selection change.
- Record drop lines, quest costs, miniboss names and boss phases together to check their timing.
- Record both possessive owner tags and the older "Spawned by" fallback during a slayer fight.

## Totem of Corruption (`fishing.totem`, #424)

Enabled by default across SkyBlock, rated SAFE. A placed totem may corrupt sea creatures
caught in its area, making them tougher and adding drops such as Corrupted Fragments.
The card counts **your sea creature catches inside your own totem**. It cannot confirm corruption.
The item's own text (live, 2026-12-14): 5 minutes, 30 blocks, "buffing only yourself", one deployable at a time. Other players' totems do
nothing for your catches.
All alerts and drawing are local. Nothing is sent to the server.

We look for visible name tags and pair the closest timer and owner within 0.6 blocks
horizontally and 3 vertically. Idle scans are periodic. While tracking, we keep reading
entities and update the countdown every second. An incomplete stack keeps its last known
details. The meter uses the largest time seen for that placement, so arriving late can
make it look full. Without an owner line we tentatively claim a new totem first seen
within four blocks near full time. An explicit name takes precedence.

Your totem comes first, then the nearest in range, then the nearest outside. Other
live placements contribute to the nearby count. Beyond 24 blocks a known timer keeps
running until expiry and its record is dropped five seconds later if still missing.
Closer in, two missing reads end it, or one if at most three seconds remain. Changing
island, server or profile clears the state.

### Settings

All keys start with `fishing.totem.`.

| Setting | Default | Effect |
| --- | --- | --- |
| `hud` | on | Show the Totem card when the time runs out or you are out of reach. The label at the totem has the time; the details key shows the card. |
| `own_only` | on | Only select your own totem. |
| `range` | 30 | Effect radius in blocks, adjustable from 4 to 32. The item says 30 (live, 2026-12-14). |
| `ring` | on | Draw a 48-segment ground circle. |
| `hide_particles` | off | Hide witch effects within two blocks of the selected totem's name tag while its ring is drawn. Other placements and offscreen timers keep their particles. |
| `label` | on | Show time above the stack and the owner for other players. Both shapes require a visible stack, end 8 blocks beyond the ring and never show through walls. |
| `ring_color` | empty | RRGGBB or AARRGGBB for both shapes. Empty or invalid uses `A0BB9AF7`. |
| `warn_seconds` | 10 | One expiry title for your totem, 0–60 seconds. Zero disables it. |
| `warn_sound` | on | Play a warning sound with the expiry title. |
| `range_warning` | on | Show “Outside your totem” after two seconds outside. It is a small line above the action bar. Re-entry rearms it with a 30-second cooldown. |

### Values and triggers

The selected placement publishes `fishing.totem_seconds` when known, `fishing.totem_owner`,
`fishing.totem_own`, `fishing.totem_in_range`, `fishing.totem_distance` (rounded blocks),
`fishing.totem_catches` and `fishing.totem_count` (all live placements). All clear when
nothing is selected. Catches use increases in `fishing.caught_session`. Resets rebase the
counter and the row hides when the tracker is unavailable or the totem belongs to someone else.

| Trigger | Fields |
| --- | --- |
| `fishing.totem_placed` | `own`, `owner`, `seconds` on the first timed read |
| `fishing.totem_expiring` | `seconds`, `own` |
| `fishing.totem_left_range` | `distance` |
| `fishing.totem_expired` | `own`, `owner`, `catches` |

### Not verified yet

Use `/sbu record` while placing your own totem and standing near another player's.
Check all three lines’ exact wording, order and spacing, seconds-only text near expiry,
the feet offset (1.5 below the lowest line), the icon id (`TOTEM_OF_CORRUPTION` is in
the local item cache), tag read distance and how the lines disappear at expiry.

SkyHanni checks witch speed zero within four blocks. The creation hook has type and
position only, so we use half that radius. A different witch effect at the same point
can still disappear. Body detection via `Mobs.heads()`,
confirmed corrupted-only counts (need a recorded tag), replacement reminders and
integration with `combat.deployables` are outside this feature.

## Fishing clutter (`fishing.clutter`, #312)

Off by default on every island. Enable `fishing.clutter.enabled` to focus on your cast. Since 2026-12-28 (#1577) this is
the only feature for it: "Hide bobbers in crowds" (`performance.fishing`) became a part of it.
With `when=fishing`, the filter starts when your bobber settles or `fishing.active` turns true.
With `when=crowd` it also starts while you do not fish, as soon as `crowd` bobbers of others (4, from 1 to 40) are within
24 blocks for a second. `crowd_fishing` (0 to 40) asks for that many before your own cast starts it; 0 starts at once.
The tracker can stay active for three minutes after a catch or cast. Once both signals clear,
`linger_seconds` keeps the filter on between casts (20 by default, 0 to 120).
Choose `when=always` to keep it on throughout SkyBlock. `fishing.clutter_active` reports
whether the feature holds a render limit.

- `other_bobbers` hides other hooks and the lines drawn with them. A hook with unknown
  ownership is hidden unless it is your player's current hook. `keep_players` names those whose bobbers stay,
  commas between them, case ignored.
- `hook_particle_radius` (2, from 0 to 6) drops the listed particles close to a hidden hook, also inside the radius around
  yours: each particle is compared with the nearest hidden hook among the 64 closest to you and with your own hook, or you
  between casts, and goes only when it is strictly closer to the hidden one.
- `chum` hides another player's Chum or Chumcap title and nearby counter and bucket.
  Each plan checks all titles before pairing parts within half a block on each horizontal
  axis. Your title and ambiguous parts near it stay visible regardless of render order.
- `own_chum` (off) hides your own bucket the same way, with or without `chum`.
- `tadgang_tags` (on) hides the name tags of Tadgangs on Galatea. The creatures stay.
- `particles` drops listed effects beyond `particle_radius` (6 blocks, adjustable from 1 to 32)
  from your hook, or from you between casts. Edit `particle_ids` to change the default
  fishing, splash, bubble and bubble_pop effects.
- `sounds` limits each listed sound to one play per `sound_gap_ms` (750 by default,
  0 to 5000, with zero muting distant sounds). The same radius protects sounds near your
  hook and near you, including casts and retrieves. Relative sounds always play.
  `sound_ids` defaults to bobber splash, throw, retrieve and generic splash.

- `players` (off by default) leaves other players undrawn within `player_radius` blocks of your bobber (5, from 1 to 10), so that
  nobody stands in front of it. It starts with the cast, not with the catch, and stays three seconds between casts, so people do
  not flicker. Your party stays visible: until the party is known nobody is hidden, for at most two seconds.

The other switches start on. Both lists accept comma-separated namespaced ids. Distance is
a proxy for ownership, so another player's effects inside the radius can still come through.
The filter leaves your bite marker alone. Separate bite and performance settings still apply
through the shared strictest-wins limits. Only local drawing and playback change. No entity
is removed and no packet is sent. Check the optional hooks in `/sbu status`.

### What it saves

The **Crowded fishing spot** card is hidden until you show it in `/sbu hud`: the reason, bobbers near and hidden, fishing
particles dropped a second, sounds thinned and the last FPS comparison. It and its values keep the ids of the feature they
came from, so places, widgets and rules of a player go on working: `performance.fishing_active`, `_reason` (`off`, `fishing`,
`crowded`, `always`, `measuring`), `_available`, `_hooks_near`, `_hooks_hidden`, `_particles_per_second`, `_sounds_thinned`,
`_fps_on`, `_fps_off`, `_fps_gain`, and the events `performance.fishing_on` (`reason`, `hooks`), `_off` (`seconds`,
`hidden_peak`) and `_measured` (`fps_on`, `fps_off`, `gain`, `hooks`). Bobbers of others are counted only while something is
hidden, in the mode `crowd`, with `crowd_fishing` above 0 or during the comparison; otherwise the card says 0.

Turn on `measure` (default off) in a steady crowd. At or above `crowd` it alternates 30 seconds
on with 30 seconds off. It skips the first three seconds of each phase and rejects samples whose hook count
differs by more than 30% from the median accepted count. Falling below the threshold restarts the trial.
The median uses a frequency per accepted hook count so repeated samples take constant
space even when one phase stalls. After at least 60 sampled seconds each way, it reports the percentage change from off to on
and turns measurement off. Keep your view steady. Other features’ limits remain in force,
so this field measurement can include their effects and differs from the replay benchmark.

**What was saved before.** Who had only the crowd filter on gets the same effect: its settings move, and what it could not do
(far splashes, sounds, Tadgang tags) stays off. Who had both gets the sum: the wider moment, the longer linger, both particle
lists. A crowd filter that was off changes nothing (`SettingMoves.fishingCrowd`).

**Unverified in game.** Record a crowded water and lava session. Check hook owners, both
bucket titles, the `/10 Chums` line, Empty Chum and Empty Chumcap Bucket item names and
which head or hand slot is used. Check particle ids including lava and flame and any overlap
with bite or sea-creature cues. Check repeated sound ids and volumes, including the catch
pling. Measure FPS with and without the filter at Backwater Bayou and Crimson Isle lava
using the [performance procedure](performance.md).


## Golden Fish timer (`fishing.golden_fish`, #517)

### How the clock works

Enabled by default and rated SAFE. Your first bobber landing in lava starts the clock on
the Crimson Isle or, optionally, your Stranded private island. Each lava landing refreshes
the recast deadline. Water leaves it unchanged. The card flags a water landing, and leaving
an allowed island during a run resets the clock and briefly explains why if the HUD is on.

By default the window opens at 8:00 and ends at 12:00. At 10:00 the meter shows 50% of
the time window elapsed. **The spawn probability is unknown.** We do not know whether the
reported increase from 0% to 100% refers to each second's roll or the overall chance.
After 12:00 the card warns that the wait has passed the usual window. Enter Gold Bait
manually to subtract the same time from both ends. Neither can fall below zero, and the
end cannot precede the start.

Spawn chat starts a despawn estimate. Each hook message adds a hook and refreshes the
countdown. Only the weak message gives the reel-in cue. The countdown reaching zero does
not prove an escape. The departure message or a Golden Fish trophy catch restarts the
clock and recast deadline. Trophy Collection handles catch alerts. The details show
session catches, the latest measured wait, the mean of up to five recent waits and any
bait reduction. A spawn with no known start still gets alerts and a countdown but adds
no sample. The history survives island changes. Changing profile clears it.

The card shows while the fish is up, for a moment when the window opens, and when a cast is due.

**The mark.** A label above the fish shows **Golden Fish 1/3 · 0:42**, and a green
**Reel in!** once it is weak or after the third hook. Blocks in front hide it. SkyHanni
`GoldenFishTimer.kt` proves that the fish is a stand wearing a player head that appears
within ten seconds of the spawn message, and the published skin (SkyHanni-REPO, MIT) picks it at once, even
in a crowd. Should the game change the skin, the mark takes the one new, unknown head within 32 blocks, starting one second after
the message. With several new heads there is no mark. If that head leaves within three
seconds of the fish, its skin gets a confirmation. After two, the skin alone picks the
fish at once, even in a crowd. Heads are read only from the start of the spawn window
until the fish has left. A mark without the published skin is an inference: another
player's pet that arrives alone in the same seconds could be taken for the fish until the skin shows up.

Nothing is sent to the server. Automatic Gold Bait attribute
reading, saving the clock across sessions and cross-session wait history are out of scope.

### Settings

All keys start with `fishing.golden_fish.` and apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `hud` | auto | On allowed islands, auto shows a running clock or fish, always includes idle and off hides the card |
| `earliest_minutes`, `latest_minutes` | 8, 12 | Each accepts 1 to 30 minutes before bait adjustment |
| `gold_bait_level`, `bait_step_seconds` | 0, 30 | Level 0 to 10, saving 0 to 120 seconds per level |
| `recast_limit_seconds`, `recast_warn_seconds` | 180, 0 | Limit 30 to 600, warning 0 to 120. Zero silences recast and loss notices; the card still turns yellow for the last 20 seconds |
| `despawn_seconds`, `despawn_warn_seconds` | 60, 10 | Estimate 10 to 300, warning 0 to 60. Zero disables the warning |
| `spawn_alert`, `weak_alert`, `window_alert` | on, on, off | Arrival, reel-in and window opening |
| `title`, `sound` | on, on | Turn titles off for short lines. Sound controls the bell, ping and recast warning |
| `mark` | on | Label on the surfaced fish |
| `skin` | empty | Hidden: the learned skin and its confirmations |
| `stranded` | on | Include lava on a Stranded private island |
| `keep_on_server` | off | Keep the current clock on server changes while still on an allowed island |

### Values and triggers

Use the prefix `fishing.golden_` for every name below. Durations are seconds. Unknown
measurements and inactive countdowns are absent.

- `state` is `idle`, `waiting`, `window`, `overdue`, `spawned` or `weak`. `seconds` measures time since start.
- `earliest_in`, `latest_in`, `window_share` (0 to 100) and `cast_left` track the wait.
  `hooks` and `despawn_in` describe the surfaced fish.
- `eligible` means a running clock or surfaced fish on an allowed island. `problem` is
  `off_island`, `water`, `no_cast`, `recast` or the empty string.
- `caught`, `last_wait` and `average_wait` summarize this session.
- Triggers are `window` (earliest), `spawned` (wait), `weak` (hooks), `ended` (reason
  caught or escaped, hooks, wait) and `lost` (elapsed). Unknown trigger waits use -1.

### Not verified yet

Use `/sbu record` on the Crimson Isle for a lava session from first cast through spawn,
hooks, weak and catch. Record another fish left to escape and a pause of over three
minutes between casts. Confirm all four chat lines, compare measured waits against
8 and 12 minutes, and check the recast limit, the one-minute despawn and whether each
hook resets it. Check the 30 seconds per Gold Bait level and repeat on a Stranded island.
Whether the server keeps the clock across a server change is unknown, so we reset by default.

## Treasure fishing (#557, `fishing.treasure`)

The Treasure card appears while fishing in water or lava on any island. It shows Good,
Great and Outstanding counts, the share of reels that yielded treasure (after 20 reels),
value and session coins per active hour, current and best streak, three dry counts and
Treasure Dye count with reels since the last dye. The dry counts run left to right
(**Reels since last**) from any treasure to Great or better to Outstanding. All four dry counts and the best
record persist per profile. Switch the card between session and profile totals.
`/sbu tracker reset fishing_treasure` clears the session, including the current streak.

A bobber disappearing after it was out counts as one reel. The next three seconds,
up to the next reel, belong to that reel even if you recast. The first graded line
extends the streak and resets the relevant dry counts. A miss ends the streak once
that window closes. Unmatched lines still count toward grades and value, without
changing streaks or the share of reels.

A Treasure Dye announcement or a positive `DYE_TREASURE` inventory gain within
ten seconds of a treasure line counts once, whichever arrives first. The API has no
own-player name, so this is a timing estimate. Another player's announcement inside
that window could count. Outside it, only a session diagnostic (`others`) counts
ignored Treasure Dye announcements. It has no HUD or rule value.

**Do not add treasure value to fishing profit.** This is a grade view of the same
catch lines. Only `fishing.profit` gives the overall profit. The separate
`fishing_treasure` tracker never writes to `fishing_profit`. Coins use face value,
and items use the fishing profit price for their name times quantity. Dye uses the
lowest BIN, falling back to the one-day average. Missing prices add zero and increment
`unpriced`. Prices stay fixed at catch time. Where only NPC prices count both use those, and `~` marks
a value that misses something without one.

**Dye chance** adds up a small chance for every treasure since your last dye: 1 in 1,000,000 for Good, 1 in 100,000
for Great and 1 in 10,000 for Outstanding. `about 1.2% by now` is how many players in a hundred would have a dye after the
same catches, and `1 in 91.7k` is one treasure at your own mix of grades. It never counts down: a long dry spell
does not bring the dye closer. The three odds are Feesh's (`TreasureFishingTracker.kt`) and not checked against the game,
so read them as a rough size. Older profiles kept one number for all grades: without a dye their totals are used, after
one that number is shared out by the profile's own mix.

### Settings

Under `fishing.treasure.`, `hud` and the `value` row default on. `show` defaults to
`session` and also accepts `profile`. `alert_outstanding` and `alert_dye` default on
for a title and sound. `streak_alert` (0–50, default 0) alerts at the chosen length.
`dry_alert` (0–100000, default 0) fires a rule once per spell and highlights Dry
at the threshold. Zero disables either threshold. For example, set `dry_alert` to
300 and use the dry trigger for a reminder after 300 reels without treasure.

### Values and triggers

All keys below start with `fishing.treasure_`. Session values are `session`, `good`,
`great`, `outstanding`, `per_hour`, `value`, `share` (percent after 20 reels),
`streak` and `last` (for example `GREAT · 133,431 Coins`). Profile values are
`total`, `best_streak`, `dry`, `dry_great`, `dry_outstanding`, `dyes`, `dry_dye` and
`dye_percent` (chance of a dye by now).

| Trigger | Fields |
| --- | --- |
| `catch` | grade, item, count, value, streak, dry_before |
| `dye` | treasures, reels, value, source (chat or item) |
| `streak` | streak, best |
| `dry` | reels, grade (any) |

### Not verified yet

Use `/sbu record` for several catches, ideally including Great, Outstanding and a
Treasure Dye. Capture colours and icons for each grade and reward (coins, item, pet,
shard), exact OUTSTANDING wording, delay after the reel and whether two lines can
come from one reel. Check whether your dye line uses your name or “You”, includes
a serial, reaches other players, and coincides with `ItemGained DYE_TREASURE`.
Check whether other players' dye announcements reach you too.

### Not in this run

Double hook streaks, sharks per festival and Moby-Ducks belong to fish-records.
The Treasure Dye odds are unproven, so there is no expected reel count. This feature
doesn't read Treasure Chance from stats, share streaks with a party or post to chat.

## Ready to fish (#568, `fishing.ready_check`)

The first time your hook settles in water or lava, one **Not ready** toast lists setup
problems. Hover over the local chat line for a short fix for each one. Later casts update
the result silently unless a new problem appears. Each issue warns once per session.
A different armor combination or switching sack use back off can rearm that warning.
Changing island, server, profile or fishing area starts over, as does a gap of more than
10 minutes between casts. Area boundaries depend on `fishing.areas`.

The bait counter and readiness check skip empty menu snapshots. Each reuses its own title
matcher until the storage pattern changes and reads the current slots on every update.

- **Bait Sack off** means Use Baits From Sacks is disabled. Check `/baitsack`.
  The newest toggle chat line, open sack menu (toggle found by name in any slot) or
  bait withdrawal in a sack summary within 40 seconds of casting supplies the reading.
  It persists per profile. Unknown stays silent. There is no separate bag toggle.
- **No bait** uses the type and remaining count from `fishing.bait`. Disabling that
  feature skips this check. Only the bait feature shows a bait title.
- **Armor** counts fishing stats in lore, including Trophy Fish Chance and Double Hook
  Chance. Known fishing and Hunter ids work even while lore loads. Other pieces with
  missing lore get the benefit of the doubt. With all four slots absent the check waits
  for data. Frozen Blaze and Ember count by default.
- **Water rod in lava** suggests a lava rod. Fishing weapons get the other checks.
  Dirt, Carnival and broken rods and an unknown hand skip setup entirely.
- **Gear that stops trophies:** a Treasure Hook or a Tera Shell Necklace, in the Crimson Isle's lava
  (trophy fish) and on Lotus Atoll (trophy frogs). It speaks only to someone who hunts trophies: a
  trophy fish or frog in the last three hours, or two pieces of Hunter Armor. It says it once and
  comes back after another trophy (so the gear had been changed) or after 12 hours, also across
  warps. The necklace is known from `items.equipment`. A trophy caught while we think it is worn
  proves the reading old.
- **Hunter Armor outside trophy fishing:** two pieces of one set give Peace Treaty, and no sea creature bites any more.
  Everywhere but in the Crimson Isle's lava and on Lotus Atoll the check says so, once, then again after another trophy
  or 12 hours. It reads the bonus from the pieces themselves (recorded), so a set without that line stays silent.
- **Fishing Speed over the cap** is a tip, not an issue: `fishing.ready` stays true. When 70 or more
  goes to waste (extreme weather and a hotspot give 65 and pass), one line per island names your speed
  and the cap. It returns only when 70 more is wasted. A trophy hunter is sent to Trophy Chance. Caps: Hub 100, Backwater Bayou 200, Lotus Atoll 250, Crimson Isle 350, elsewhere 300.
  Looking at `Your Stats Breakdown` replaces them with what Hypixel lists there. Your speed comes from
  the tab list's Stats widget (if you put Fishing Speed there; gear must be unchanged for 5 s) or from
  a stats menu in the last ten minutes with the same rod, armor and pet. Without a reading it is silent.
- A non-rod hook left in liquid for two seconds with the same item in hand gets a
  separate **Not a rod** warning, once per tool id. This catches a Grappling Hook or
  whip without starting a fishing session.

The check runs on known islands including Private Island, except `dungeon`, `dungeon_hub`,
`kuudra`, `kuudras_hollow`, `rift`, `garden`, `mineshaft`, `combat_3`, `safari` and `dark_auction`.

### Settings and rules

Under `fishing.ready_check.`, `enabled`, `bait_sack`, `rod_liquid`, `trophy`, `hunter_armor`, `wasted_speed`,
`wrong_tool` default on, `bait`, `armor` and `chat` (the notice again as a chat message) off. Set `armor_pieces` to 1–4 (default 3).
`armor_extra` accepts comma-separated id prefixes (default `FROZEN_BLAZE_,EMBER_`,
blank for none). `tool_tenths` defaults to 20 (5–100), `idle_minutes` to 10 (1–120).
`sound` accepts warning, ping, bell or none (default).

- `fishing.ready` and `fishing.ready_issues` hold the last setup result and comma-separated
  issue ids (empty when ready). Both are absent until a check this session.
- `fishing.bait_sack_on` is absent until known. `fishing.armor_pieces` counts 0–4 and
  `fishing.rod_kind` reports rod, lava_rod, weapon, dirt or tool.
- Triggers are `fishing.not_ready` (issues, island, area, liquid), `fishing.wrong_tool`
  (item id as item, liquid) and `fishing.bait_sack_changed` (on, source chat/menu/sack).

### Not verified yet

The Stats widget's Fishing Speed line follows SkyHanni, whether it or the menu stops at the cap in the
Hub is open: then the tip needs the menu's `Flat` line. No recording shows the Tera Shell Necklace or
Treasure Hook in use; their effect comes from their item texts and the wiki.
Use `/sbu record` at water and lava spots. Capture both Use Baits From Sacks chat lines,
the toggle name and lore in both states (does off say `Click to enable!`?), a sack summary
hover during bait use, exact armor stats and any empty-lore delay. Check whether
`fishing.bobber_tenths` appears for Grappling Hook, Soul Whip and Flaming Flay, and record
their type lines. Confirm lava rod ids, whether a water rod in lava reports
`fishing.bobber_liquid` as lava, and the Carnival rod name.

### Not done yet

Of the equipment slots only the necklace is checked, and pets are not.
There is no other hook, line or sinker advice or built-in ready chip on the Fishing card.
The values support a custom widget. Bait suitability stays in `fishing.bait`.
The chat API has no clickable sack shortcut. The hint names the command and sends
nothing to chat or party.

## Moby-Duck and Salts (#573, `fishing.moby_duck`)

A Moby-Duck evolves after 300 hours held. The inventory and hotbar show the percentage
from the item's `seconds_held` field. It changes when the server updates the stack.
Below 10% you get one decimal place. Larger numbers round down to whole percentages
until the label turns green and reads `MAX`. Slot locks take priority. The percentage
takes precedence over the evolving bonus in player slots. Menu slots keep the bonus
when available and otherwise show the percentage. A bar shows progress wherever the
item is drawn. Hover for the time still needed or “Ready to evolve”.

The best carried duck supplies `fishing.moby_duck_percent` and
`fishing.moby_duck_seconds_left`. Both clear when none remain. `fishing.moby_ducks`
counts carried stacks. If the best duck was within ten minutes of evolution and the next
inventory snapshot has fewer ducks and more Collector's Editions, the mod fires
`fishing.moby_duck_evolved` with the previous `held` seconds and gives one title and sound.
A profile change clears the comparison. Under `fishing.moby_duck`, `enabled`, `slot`,
`bar`, `tooltip` and `evolved_alert` all default on. Muting the alert leaves the rule active.

Enable the hidden [Active effects card](everyday.md#active-effects-283) in the HUD editor
for the Collector's Edition buff and every timed salt in the Salts widget. Both use
`everyday.effects` settings `show_other`, `warn_other`, `warn_seconds`, `title`, `sound`,
`chat` and `max_rows`. Rules can read `effects.next_name` and `effects.next_seconds_left`
and listen for `effects.expiring` and `effects.ended` in group `other`.

### Not verified yet

Use `/sbu record` for the optional **Moby-Duck and Salts** fishing step.

- Record the Salts header, each salt and timer, and whether the empty widget remains.
  Capture eating a salt and its expiry. Compare chat and widget names, particularly
  Lushlilac and Lushlilac Bonbon. Check time remaining after logging out and back in.
- Timestamp Collector's Edition consumption, every “Moby-Duck expires in” line and
  “Moby-Duck has expired!” to measure the overrun past 60 minutes. Check the buff's
  name in Active Effects and `/effects` and whether it affects the footer count.
- Capture `seconds_held` before and after an hour held, both item IDs at evolution
  and any accompanying chat.

### Not done yet

Salt timers use saved deadlines and may read low or disappear after time offline
until the widget corrects them. Salt consumption text lacks a reference reader and
does not identify the salt. Thunder, Storm and Hurricane Bottle charge belongs to
`fish-thunder-bottle`. Bottle of Jyrre, Dark Cacao Truffle, Discrite, Rosewater Flask,
Not Very Moldy Bread and Training Weights need separate field and duration checks.
Moby-Duck personal bests belong to `fish-records`. Early consumption protection stays
with `items.protect_use`. This feature leaves `items.slot_text` unchanged.

## Charge bottles (#600, fishing.charge_bottle)

Thunder, Storm and Hurricane Bottles show charge in inventories and the hotbar on any
SkyBlock island. The slot shows tenths below 10%, whole percentages above and MAX on
a charged bottle. A thin bar tracks the same percentage. Hover for the exact counts,
for example `Charge 18,500 / 50,000 · 37%`. An explicit percentage wins over the ratio.
With only a count the slot shows e.g. `18.5k` and the bar stays hidden.

Under `fishing.charge_bottle`, `enabled`, `slot`, `bar`, `tooltip` and `full_alert`
default on, `reminder` off. A drop in empty bottles and a rise in full bottles of the same
kind fires `fishing.bottle_charged` with `kind` and gives a title and level-up sound.
The trigger works with the alert muted. UUIDs must match when available on both sides.
The first inventory, a pickup alone and a profile switch never trigger a charge.

With `reminder` on, every ten seconds, if `fishing.active` is true and only full bottles are carried, a
chat reminder can fire with `fishing.bottle_full_reminder` and comma-separated `kinds`.
`reminder_minutes` sets the minimum interval (10 by default, 1 to 60).
`fishing.bottle_percent` and `fishing.bottle_kind` describe the highest known charge
among empty bottles (`thunder`, `storm` or `hurricane`). They clear when none have a
known percentage. `fishing.bottles_full` and `fishing.bottles_charging` count carried
bottles and clear when none remain. Switching profiles resets all four and the cooldown.

**Recording needed.** SkyHanni's ChargeBottleNotification.kt confirms the six item IDs.
`lore.fishing.bottle_charge` follows the item lore in NotEnoughUpdates-REPO (`Charge: 0/50,000`). No reference reads the fallback key `thunder_charge`.
Both are UNVERIFIED. Use the optional Thunder Bottle charge playtest for each kind.
Capture exact lore with and without a maximum, custom data before and after kills and
whether Storm and Hurricane share that key. Separately record a natural fill to confirm
the `*_EMPTY` to full ID change, UUID continuity and a single alert.

## Rod parts (#612, `fishing.rod_parts`)

On by default everywhere in SkyBlock. Inventory, hotbar and menu slots show Hook,
Line and Sinker in order. `TSpJ` means Treasure Hook, Speedy Line and Junk Sinker.
Speedy and Shredded, Sponge and Stingy show two letters because they share the first. A dash marks an empty slot. Three empty slots give no label.
Labels are aqua, or gold when the hook ID is `TREASURE_HOOK` (no sea creatures).
Item data wins per slot, with lore as fallback. The first slot provider wins, so
`items.slot_text` can take the space on a starred lava rod.

Under `fishing.rod_parts`, `enabled` controls the feature. Set `slot` to `all`
(default), `hook`, `line`, `sinker` or `off`. A single part shows up to four
letters of its first word, such as `Spee` or `Shre`. With `compact` on, hover
keeps the server's styled part names and hides descriptions. Hold Shift for full
lore. With `expertise` on, hover shows exact kills toward 15,000 and the next
level before IX, then marks maxed rods in green. Both settings default on.
`items.enchant_lore` also shows the next step inside the enchantment block.

`fishing.rod_hook`, `fishing.rod_line` and `fishing.rod_sinker` give held part
names or `none`. `fishing.rod_expertise_kills` requires Expertise. All clear
without a supported held rod. `fishing.expertise_maxed` supplies `rod` (item ID)
and `kills` when consecutive readings of the same UUID cross 15,000. Changing
profiles resets the comparison.

**Recording needed.** Use the optional Rod parts step to capture the three icons
and their slot mapping, `Hook NONE`, description lengths and the trailing blank.
Check `hook`, `line` and `sinker` compounds, the case of each `part` ID and whether
`expertise_kills` updates on the held item. Repeat for lava rods and fishing weapons.

## Junk books (#616, `fishing.junk_books`)

On by default everywhere in SkyBlock. Red marks books on your list or worth less than
1,000 coins each. A combined book qualifies if every enchant is listed or the sum of
all enchant prices is below the limit. One unknown price rules out the price check.
Prices use Bazaar instant sell, then lowest BIN, then NPC. A locked book or any
enchant on your keep list always protects the whole book. Nothing is sold or dropped.

Under `fishing.junk_books`, `enabled` controls the feature. Set `names` (default
`Corruption I`) and `keep` (empty) with comma-separated names. `Corruption 1`,
`Corruption I` and `ENCHANTMENT_CORRUPTION_1` match the same level. Use `Corruption`
for all levels. Single books also match their shown enchant name. Set `max_value`
from 0 to 100,000,000 coins. Zero disables the price rule.

`menus` and `inventory` start on, `hotbar` off. `level` keeps the aqua Roman numeral
on marked single-enchant books. `while_fishing` (off) shows marks and hints only with the line out and for five
minutes after it. `tooltip` explains the mark and shows the price when
known. Both start on. Locked items keep their lock indicator.

`fishing.junk_books` counts marked books in player slots 0–35, including stacks.
`fishing.junk_books_value` sums priced copies and is absent when none are priced.
`fishing.junk_book_added` reports the first new name, net count increase and coins
when priced. Initial and profile snapshots establish a baseline. Changing rules
or prices alone cannot trigger an arrival.

**Recording needed.** Capture a fished book with Roman and numeric levels, including
the anvil line, application hint and rarity. Check dropped and combined enchant data,
especially ultimate IDs whose names differ. Compare common drops against Bazaar
and BIN-only prices. Check tint and level over `items.rarity_background` beside locks.

## Thunder Sparks (#633, `fishing.thunder_sparks`)

On the Crimson Isle, and on your own island on a Stranded profile, each visible spark gets a translucent box. Nearby labels show age in
seconds and distance. Both use depth testing, even near lava. Age uses the stand's
client ticks or, for recordings without age, time since first sighting.

SkyHanni's ThunderSparksHighlight.kt checks the main-hand skull on an armour stand.
Its Skulls.json key THUNDER_SPARK supplies the observed skin hash
`7b3328d3e9d710420322555b17239307f12270adf81bf63afc50faa04b5c06e1`.
We check both main hand and helmet on unnamed stands and count each entity ID once.

A disappearance counts as collected if you were within pickup range on the previous
read. Otherwise it counts as missed. A nearby despawn or another player's pickup
can inflate the estimate. Server changes clear live markers without counting losses.
Totals survive swaps within Crimson Isle and reset when you leave or disable the feature.

### Settings

Under `fishing.thunder_sparks`, `enabled` and the two-second arrival line
(`alert`) default on, `mark` ([marks](marks.md)) can add the names. The optional ping (`sound`) defaults off. Set `label_range`
to 4–48 blocks (default 16) and `pickup_range` to 1–6 (default 3).
`color` defaults to ARGB `FFFFE36E`. Boxes use alpha 55 hex and labels are opaque.
`textures` accepts additional comma-separated skin hashes and starts empty.

### Values and triggers

- `fishing.thunder_sparks_nearby`, `fishing.thunder_spark_nearest` (blocks to one
  decimal) and `fishing.thunder_spark_oldest` (seconds) clear with the last spark.
- `fishing.thunder_sparks_collected` and `fishing.thunder_sparks_missed` are session totals.
- For five seconds after Thunder dies, `fishing.thunder_spark_candidate` shows the latest
  unfamiliar skull hash within six blocks of its last position. It remains available
  until the next Thunder death or reset. No hash is automatically learned or saved.
- `fishing.thunder_sparks_appeared` fires once when the count rises from zero with
  `count` and the nearest spark's floored `x`, `y`, `z`. Each inferred pickup fires
  `fishing.thunder_spark_collected` with the new `total`.

### Not verified yet

Record the live hash and slot, stand size and invisibility, box height, spark lifetime
and visibility below lava. Check for a pickup chat line that could confirm collection.
No reference mod reads one.

### Not done yet

Stranded profiles and excluding sparks from any future Fire Freeze circles.

## Short catch lines (#578, `fishing.compact_catch`)

On by default everywhere in SkyBlock. A catch reads `Caught Sea Leech` or `Caught 2× Water Hydra`.
The name uses its rarity colour, rare catches are bold and the count is bold yellow. Hover for
the original sentence and the exact announcement above it when sent separately. Names, colours
and matching come from the same creature CSV as the trackers, with keyed pattern overrides.

A standalone Double Hook waits up to one second for the next creature, even across unrelated
chat. An inline hook counts too and the two signals never stack. Trophy fish and ordinary loot
end the wait immediately. On cancellation or timeout the hidden line returns once in local chat.
Changing profile, island or server, or switching off merging or the feature, clears the wait.

GameCapture queues raw chat before display filtering. Trackers, alerts and rules still receive
the original facts. Replay tests compare species and Double Hook totals with compacting on and
off. Everyday rules, categories and repeats run first. If they hide or replace a line, their
decision wins. A catch hidden that way also consumes its hidden announcement.

Under `fishing.compact_catch`, `enabled`, `double_hook` (merge announcements), `shorten`
(short sentences) and `hover` default on. Turn on `keep_rare` to keep rare sentences.
When preserving sentences, a merged announcement still adds the count. This SAFE feature
only changes local display and adds no values or triggers.

### Not verified yet

Use `/sbu record` for the Short catch lines step. Check the exact announcement, same-tick
ordering, intervening lines and delay. Look for alternatives to `It's a Double Hook! Woot woot!`
including the unverified `Woah! A Double Hook!` or `Whoa!` spelling. Check whether inline
`Double Hook! …` still occurs, whether icons or extra text precede or follow catches, the
game colours and whether a rare catch sends multiple lines. Unknown lines pass through.

### Not in this run

Chat rules handle hiding and `fishing.trophy_collection.catch_line` handles trophy lines.
Treasure and GOOD CATCH lines, other players’ catches, party messages and count positioning
are outside this feature. Totals and time since a catch stay on the species card.

## Fishing records (#581, `fishing.records`)

While fishing, **Records** shows current · best under the Treasure card. A positive tie
or new best lights up in green. The card appears once any run or best is positive.
The six records, their dates and active runs are saved per profile. Changing islands,
swapping lobbies or restarting does not end a run. All messages stay on your client.

| Record | What counts | Current and best values |
| --- | --- | --- |
| Double Hook | Consecutive Double Hooks among your sea creature catches. A single ends it. Puddle Jumper is ignored because it cannot double. | `fishing.double_hook_streak`, `fishing.double_hook_best` |
| Treasure | Consecutive treasure, junk or MUSICAL catches. Plain fish, sea creatures and trophy fish break the run. | `fishing.treasure_catch_streak`, `fishing.treasure_catch_best` |
| Great or better | GREAT or OUTSTANDING, including junk. GOOD or MUSICAL ends it. | `fishing.great_streak`, `fishing.great_best` |
| Outstanding | OUTSTANDING, including junk. GREAT, GOOD or MUSICAL ends it. | `fishing.outstanding_streak`, `fishing.outstanding_best` |
| Sharks | All sharks in one festival. A Double Hook adds two regardless of the species card setting. | `fishing.festival_sharks`, `fishing.festival_sharks_best` |
| Great White | Great White Sharks in one festival, also counting doubles as two. | `fishing.festival_great_whites`, `fishing.festival_great_whites_best` |

Great or better and Outstanding compare only treasures, junk and MUSICAL catches. Other catches
leave both alone. The Treasure card's `fishing.treasure_streak` and
`fishing.treasure_best_streak` still count reels, so an empty reel breaks that streak.
Records counts catches. It combines lines and reels within one second of the first signal,
giving treasure priority if a creature appears too. With a countdown marker, a reel
without a bite in the last second is ignored. Without a marker, a reel counts as a
plain catch unless chat identifies it. This can end a run early when the marker is off.

The first shark opens a festival. The card adds a Sharks row and a Nurse, Blue, Tiger
and Great White breakdown. `fishing.festival_active` is a boolean. The two live shark
counts and `fishing.festival_sharks_detail` (text) disappear when it closes. All other
numbers are integers and unset bests read zero. The end line closes the run, with a
65-minute fallback from the first shark (one hour plus a margin). No calendar is needed
for Foxy or Perkpocalypse. A timeout shows only local chat during play and is silent
when restored after a restart.

Under `fishing.records.`, `enabled`, `hud`, `sound` and `festival_summary` default on,
`alert` and `chat` (record streak endings) off. The first improvement per run can show
a title and sound if the previous best reaches `min_alert` (default 3, range 0–50).
Every improvement saves its date immediately. Hover over the streak message for the
previous best and date, or over the festival summary for both bests and dates.

Rules fire independently of alert settings.

- `fishing.record` fires once per improved run with `record`, `value`, `previous`.
- `fishing.streak_ended` carries `record`, `length`, `best`, `new_best` for every nonempty streak.
- `fishing.festival_ended` carries `sharks`, `nurse`, `blue`, `tiger`, `great_white`, `best`,
  `great_white_best`, `new_best`, `great_white_new_best`, `source` (`chat` or `timeout`).

### Not verified yet

Use `/sbu record` for the Fishing records step.

- Capture Backwater Bayou junk and MUSICAL lines with their leading glyphs.
- Time the Precursor Drone treasure and creature lines from one catch.
- Compare empty reels, bite markers, chat and hook despawn to check the one-second window.
- Catch a plain fish with the game's bite marker disabled.
- Record a full Fishing Festival from the first shark through Double Hooks and the end
  line. Check its timing from festival start and delivery on another island or in a lobby.
- Capture a Foxy or Perkpocalypse festival if available.

### Not in this run

Feesh's lifetime Moby-Duck consumption count needs a decision on exposing the
package-private `effects.moby_duck_consumed` signal from everyday through the API.
There is no feature command API for a records list. The card and values cover lookup.
Other follow-ups include a list menu, festival start or countdown and calendar timing
(`hud-event-timers`, no reference reads a start line), area bests (`fish-area-trackers`)
and sharing a best only on a key press. TreasureTracker's reel streak stays unchanged.

## Sharing catches and spots (#630, `fishing.share_key`)

A new rare catch waits 60 seconds on the [Share key](everyday.md#share-key-everydayshare): one press
sends the line on its card, with the place where you caught it. `current` as the channel leaves this
out, since nobody can see where that goes. To read or edit a line in the chat box first, bind
**Share last catch** and **Share fishing spot** in Controls under Skyblock Ultimate. Both start unbound. On SkyBlock with no screen open, a press opens chat with the token.
Press Enter to fill the draft, read or edit it, then press Enter again to send. Escape
cancels. These two keys never send anything. If there's no replacement, the key leaves the token
in place. When typing a token yourself, cancel with Escape if there's no fill offer.

**A hotspot.** With a rod in hand or a line out within 32 blocks of a hotspot, press the Share key while
no catch can go out: the card shows `x: 18, y: 64, z: -4 | Double Hook +4 Hotspot at Fisher's Hut`, the next
press sends it. Nothing is offered before you press. `hotspots` turns it off, `hotspot_template` holds the
text.

Type `!catch` or `!spot` by itself, in either case. An explicit `/pc`, `/gc`, `/ac`
or `/cc` overrides the destination for that draft. Try `/gc !catch` for guild chat.
The default spot format works with coordinate waypoints in SBU and Skyblocker.

### Settings

Safe and on by default. Under `fishing.share_key.`:

- `catch_token` and `spot_token` default to `!catch` and `!spot`. Leave `!here` for
  coordinate sharing. If both tokens match, spot uses `!spot` or, if taken, `!fishspot`.
- `channel` defaults to `party`. Other choices are `guild`, `all` and `current`.
- `min_catch` defaults to `rare`. Rare species, GREAT or OUTSTANDING treasure and
  GOLD or DIAMOND Trophy Fish replace the last catch. Choose `any` for all grades.
- `catch_minutes` defaults to 5 (1–60). Older catches expire. `gap_seconds` sets
  the wait between fills across both keys, default 3 (0–30). A repeat or a known
  missing party shows a warning but still offers the draft. A missing spot position
  or a message outside 1–252 characters prevents a fill.
- `catch_template` defaults to `{double}{creature} ({rarity}) at {area} | x: {x}, y: {y}, z: {z}`.
- `spot_template` defaults to `x: {x}, y: {y}, z: {z} | {area}`.

The templates take `{hotspot}` (the bonus of the hotspot near you). Catch and spot use current floored feet coordinates, `{island}`, `{server}` and
`{area}` (fishing area name, then sidebar area, then island). Append ` {server}` to
include the server. Catch drafts add `{kind}`, `{creature}` (also fish or item, with
quantity for stacks), lowercase `{rarity}`, `{category}`, `{double}` (Double Hook
prefix), `{grade}`, `{tier}`, `{count}` and `{ago}` (12s or 3m). Missing slots disappear.

### Values and triggers

`fishing.share_last` shows a summary such as `Thunder · legendary · 12s ago` until expiry.
`fishing.share_fills` counts local fills this session. `fishing.share_filled` fires
once when the offered draft appears, with `kind` (catch or spot), `channel` and
`name` (empty for a spot). It does not confirm delivery.

### Not verified yet

Record Sea Guardian, Night Squid, Sea Emperor and `Woah! A Double Hook!` (UNVERIFIED).
Check whether Double Hook always immediately precedes the creature, whether a new
party reports its state before the first share, and both key presses on Hypixel.

### Not done yet

Lootshare call key.

## Creature routes (`fishing.creature_routes`)

On Galatea (`foraging_2`), keep watching for Nessie for five minutes after your
bobber disappears. A named Nessie at 49–51% health must shrink below 95% of her
widest observed size when both sizes are known. Within five blocks of either
entrance, a bell and notice name Driptoad Delve or Dragon's Lair. The distance
label marks only the fixed entrance for up to 90 seconds. The Share key offers
the party a line for one minute. Only a press sends it. Arriving mid-flight at
the entrance gives the label silently. A quiet line replaces the label when
her size recovers or health drops below 49%. Without a large size for comparison,
wait for health. Death, a minute unseen or six minutes since first sight ends tracking.

On Lotus Atoll, switch to loot gear on the Puddle Jumper notice. Your catch starts
a one-minute watch. Five distinct hops followed by a landing, or the final hook
line, predict loot within 13 seconds. Overlapping rides or widely separated tags
make hop counts unreliable. A fallback warns at 40 seconds even without tags.
Only the first warning sounds. A perfect finish ends the oldest ride.
Both trackers keep up to four encounters and start fresh after every warp.

Under `fishing.creature_routes.`, `enabled`, `nessie`, `nessie_marker`, `nessie_ready`
(line), `share`, `puddle` and `sound` default on. Set `puddle_seconds` to 30–50.
Rules can read `fishing.nessie_destination` during a known flight,
`fishing.puddle_seconds` since the oldest catch and `fishing.puddle_hops` when
counted (1–5). Triggers are `fishing.nessie_destination` and `fishing.nessie_ready`
with `destination`, and `fishing.puddle_soon` with elapsed `seconds` and
`source` (`landing` or `timer`).

**Needs recording.** Check the fleeing tag, half health, both widths, the 26.4
entrances and whether players call Dragon's Lair “Jade Dragon”. Capture all four
frog texts with prefixes, the initial five-second wait tag, hop count and time
from last landing to loot. The 13-second prediction is provisional.

## Volcano (`fishing.volcano`)

On the Crimson Isle, enable Volcano in `/tab` if it is missing. The card shows the whole
status and its age. ≥ means the status was already present when first seen. Hold details
for the previous status and duration and up to three extra Tab lines. A disappearance
shorter than 30 seconds preserves the clock. Longer gaps clear the reading but keep
known eruption times. Changing island or sidebar server clears both.

The Gusher estimate replaces age with time until opening or closing. A word beginning
with “erupt” provisionally marks an eruption. The window starts seven minutes after
the observed start and closes 16 minutes after the observed end. With only one
boundary observed, both offsets use that boundary. This covers both interpretations
of the trophy hint when both boundaries are known.

Under `fishing.volcano.`, `hud` defaults on. Set `show` to `always` for every reading.
The default `auto` shows it while fishing in lava, for one minute after a change,
during an eruption and while the window is waiting or open. `gusher` defaults on,
`change_alert` and `gusher_alert` off. Both local alerts last three seconds. `sound` adds a
ping and defaults off.

Rules can read `fishing.volcano_status`, `fishing.volcano_seconds`, `fishing.volcano_since_known`,
`fishing.volcano_previous`, `fishing.volcano_erupting`, `fishing.gusher_window` (waiting or open)
and `fishing.gusher_seconds` (time to the next boundary). All clear without a reading.
Triggers are `fishing.volcano_changed` (from, to, seconds, known), `fishing.volcano_eruption`
(status) and `fishing.gusher_window_open` (seconds).

### Not verified yet

Record a full cycle to check all status words, their order and colours, any extra
widget lines, whether the widget defaults on, and any eruption chat, sound or title.
Compare Gusher catches with both boundaries to check which starts the 7–16 minute
interval. Check whether servers share a volcano. We assume each has its own.

### Not in this run

Eruption forecasts, levels or danger colours,
particles, sharing and Trophy Fish Chance.

## Trophy Fish spots (`fishing.trophy_spots`)

On the Crimson Isle, hold a lava rod or land your bobber in lava. The markers
stay for ten seconds after both signals stop so you can switch weapons.
Blue shows where to move or cast. Green confirms the relevant range.

- **Sulphur Skitter** uses your feet. Any sponge you have had in view
  within 32 blocks counts, never one behind a wall. The larger outline extends four blocks beyond every
  face. Step inside and only the green ore outline remains. To avoid flicker,
  step more than a quarter block out to turn it blue again. Another ore must
  improve the gap by a full block to take over. Mining removes the marker.
- **Steaming-Hot Flounder** uses your own bobber. In Blazing Volcano, cast
  into a blue disc under the smoke. It turns green in lava within two blocks
  sideways and three vertically of Y 118. Up to four discs appear within 64
  blocks. Two matching cloud packets confirm a geyser. Ten seconds of silence
  removes it. While your line is out its smoke is hidden (`hide_smoke`), since
  the disc marks the spot. Without packet or body capture only the ore helper works.

All six switches start on. Under `fishing.trophy_spots.`, use `enabled`,
`sulphur`, `sulphur_box` (large outline only), `geyser`, `hide_smoke` and `mark` ([marks](marks.md)).
Blocks hide all markers. No positions are saved. There is no card or alert.

The ore comes from the shared far search (`VisibleBlocks.survey`), which looks
through loaded chunks a little every tick and reports a block only after a clear
line of sight. The helper reads its list every ten ticks, and only when it changed.

## Lava view (`fishing.lava_view`)

See the bobber, creatures and floor through warm-tinted lava on every island with lava fishing:
the Crimson Isle, the Crystal Hollows, Galatea and your private island. The Mod API supplies the island. This is a local visual change.
It starts **off** because clear lava can be mistaken for safe water. Lava still burns.

| Setting | Default | Effect |
| --- | --- | --- |
| `when` | `rod` | Hold a lava rod or land a bobber in lava. The view lasts 30 seconds after both signals stop, enough to switch weapons. Island changes reset it. Choose `island` for the whole island. |
| `see` | on | Use translucent water sprites for still and flowing lava. |
| `opacity` | 45 | Colour opacity from 10 to 100 percent. |
| `tint` | `ember` | Warm orange, `red`, `blue` or `water` for the biome water colour. |
| `color` | empty | Your own colour as hex, such as `FF8028`. Wins over `tint` once complete. |
| `fog` | on | Push lava fog to render distance while retaining the lava colour. Works independently of the surface. |

`fishing.lava_view_active` reports whether an available effect is selected.
`fishing.lava_view_available` and `fishing.lava_view_fog_available` report the liquid
and fog hooks separately. Missing hooks silently leave their part vanilla. Check
`/sbu status` for hook health. There is no card, sound or chat output.

Each surface change requests one chunk rebuild. Changes within two seconds share
a deferred rebuild using the latest look. Fog alone costs no rebuild. Rendering
checks cached values each frame.

### Not verified yet

- Transparency sorting against water, stained glass and particles, and floor depth at each opacity.
- Golden Fish, Trophy Fish and lava sea creature visibility under `ember`.
- Rebuild hitch at full Crimson Isle render distance and interaction with the island's fog.
- Magma Fields and Precursor lava in the Crystal Hollows, and the Stride-Ember Fissure on Galatea.
- Shader packs and resource packs with custom water sprites.

### Not in this run

Nether-style Crimson Isle fog darkening, a custom colour picker, places
without lava fishing (Kuudra, the Catacombs), changes to lava physics or bobbers,
and hiding fire particles in lava.

## Fishing hotspots (`fishing.hotspots`)

Hold a rod or cast your own bobber to see nearby bonuses and distances. Guidance stays
on for 60 seconds after the last bobber sighting. The card disappears when there is
neither a hotspot nor a radar estimate. Hold the details key for other spots and the
number of locations learned here.

- A visible `HOTSPOT` stand gives the centre. The bonus can arrive on a second stand
  one read later. Until then the label simply says Hotspot.
- Water dust and Crimson Isle smoke give the median surface height. Eight votes for
  the most common half-block radius bring up a pink ring. Before measurement the
  inside check uses 5 blocks on Crimson Isle and Torrhus Canyon, 4 in the Hub,
  Jerry's Workshop and Lotus Atoll, and 3 elsewhere.
- Your bobber turns the ring green within a quarter block of the edge or anywhere
  inside it, up to 3 blocks above or below the surface. The card warns when you miss
  by up to 3 blocks. With a Hotspot Sinker it estimates double the displayed amount
  on the card only.

Optional `hide_particles` (off by default) hides water dust or Crimson Isle
smoke within 0.35 blocks of the measured rim. Both markers and ring must be on.
Radar guesses, labels alone and fallback radii hide nothing. Radar flames stay visible.

Using a Hotspot Radar starts a one-second flame sample. Flames the game sends again are left out. A cubic fit estimates the
destination. Within 15 blocks a live tag wins, then a location you have seen on this
island. Otherwise the beam stays at the estimate and says it is a guess.
Approach within 10 blocks, find the live spot, use the radar again or wait 90 seconds
to clear it. No click changes or chat output.
The local tracker stores up to 64 positions per island, merging sightings within
6 blocks. It uses only your own sightings.

**Places from the first visit.** `data/fishing/fishing_places.csv` holds 107 hotspot
places on eight islands and 39 wormhole places on two, from SkyHanni-REPO (MIT), built
by `tools/fishing/build_places.py`. There may be more. They are never saved, never
counted as seen and take none of the 64 places. A place marks where somebody stood, not
the middle of the spot: the four live hotspots in our Hub recordings of 2026-12-17 were
each 6 to 8 blocks from one place and 14 or more from the next. So a hotspot place never
moves the beam, its label or the distance; it only tells the line where to go. `learn`
off leaves out your own spots, not these places: they were never learned.

**The way there.** With `world.walked_paths` on, a line in the hotspot colour follows
known ground, hollow dots where you have not walked yet. For a guess it leads to the nearest
bundled place within 15 blocks of it, where one can stand, else towards the guess itself.
Its faint, straight last stretch always points at the beam. It has the same `radar`
switch, ends with the beam or once you reach the end of known ground, and blocks hide it.
While [another guide](#one-line-at-a-time) leads, there is only the beam.
Where the mapped way ends in a steep fall of more than 4 blocks (some places in the
Crimson lava), the solid part stops at the ledge above it. Lotus Atoll has no mapped
ways, so there is only the beam. A line does not mean that the way is free of danger.

Under `fishing.hotspots.`, `enabled`, `markers`, `ring`, `card`, `radar`, `learn`
and `gone_line` start on. A spot fished within 30 seconds gets one quiet line after
a second missing within 40 blocks. Server and island changes reset the watch.
`spawn_line` starts off and covers only new tags within 32 blocks after the initial
read. Set `wanted` to comma-separated parts of bonus names such as `sea creature,
double hook` to dim others and filter spawn lines. Blank accepts all.

Values under `fishing.hotspot_` include `count`, `in`, `bonus`, `stat`, `nearest_bonus`,
`nearest_distance`, `guess_distance` (metres), `guess_source` (live, seen or guess)
and `card`. The `entered` trigger carries stat and bonus. The `gone` and `seen` triggers
accompany their lines and add x, y and z. Only `seen` adds distance.

The feature requests mob scans while fishing or tracking radar and can use shared
snapshots for values. Only nearby candidate lines need bonus matching. Dust and smoke
watches run while tags are known, flames for 1.5 seconds per use. Client particles
are a fallback without packet counts or spread. Unchanged markers reuse their shapes.

### Not verified yet

- Record both plain tags, raw glyphs or symbols, spaces, shard wording, stand offsets
  and whether the server already doubles the bonus with a Hotspot Sinker.
- Check dust count 0 and x spread 1, smoke counts 2 and 5, island radii and pet dust.
- Measure flame count, spacing, duration and landing error against real hotspots.
- Check lifetime and simultaneous hotspot counts per island. Wiki estimates disagree.
- The bundled places outside the Hub, and whether the line ends where you can fish.

### Not in this run

Using `fishing.hotspot_in` in FishingAreas remains a follow-up.

Only dust in the ring's own pink (`FF69B4`, from SkyOcean, MIT) counts for a ring and is hidden along it. Dust of a pet or armor
stays and cannot bend the ring.

## Fishing wormholes (`fishing.wormholes`)

Hold a rod on Lotus Atoll or the Crimson Isle. A purple ring follows the measured
water or lava surface. The label shows distance. Both respect walls. The ring turns
green and the Wormhole card says **Inside** when your own bobber is within the ring
or up to 0.25 blocks beyond it, within 3 blocks vertically. A miss of up to 3 blocks
shows the distance outside. The card shares the Hotspot position within 24 blocks.
Hold details for other wormholes and the number of places learned on this island.

SkyOcean's WormholeAPI identifies server enchant packets (4 at -1.2) and portal
packets (5 at 0.25). Without server packet capture the feature stays silent.
Up to four candidates each keep 96 samples for at most 10 seconds. Eight samples
spanning a second confirm a ring. Twice a second at most, discard samples over
5 blocks from the horizontal median, centre the remaining extent and take half the
wider span rounded to half a block (1 to 5). Median height gives the surface.
One isolated sample beyond the confirmed rim and quarter-block tolerance
cannot expand it until another sample supports expansion.
Four seconds of silence clears the ring quietly, even for the last wormhole.

`fill` draws a lightly filled disc with the same edge. `hide_particles` hides enchant
and portal effects within 0.35 blocks of that edge. Both start off and require a
confirmed ring on screen. A remembered label alone never hides the first clue.
For all three fishing marks, local render limits leave packet detection running.
They combine with fishing clutter and performance filters. The hook cannot tell
who created an effect, so matching effects directly on the rim can disappear too.
Bite trails and splashes are outside these local rules.

Feesh WormholeGoneAlert.kt supplies the exact chat line `Your Wormhole closed up...`.
It produces one small line and ping even if the particles stopped first. The last
ring fished within 30 seconds disappears immediately. Server or island changes
clear live state. Fishing watches end 60 seconds after the last sighting of your
bobber unless you still hold a rod.

Under `fishing.wormholes.`, `enabled`, `ring`, `label`, `card` and
`learn` start on, `closed_line` off. Learning saves each confirmed centre once on this PC per profile,
network and island, merging nearby sightings and keeping up to 64 places.
`seen_spots` starts off. Enable it for grey history labels within 64 blocks,
omitted within 15 blocks of a live wormhole. The places that come with the mod (see
Fishing hotspots) then show as **Wormhole may open**, without the one nearest to each of
your own places within 10 blocks. They are not learned, whatever `learn` says.
`froggles` (on): the arrows that worn Froggles float around you only give a direction. A beam and a
line mark the wormhole that lies within about 11 degrees of one: an open ring first, then your own
places, then the bundled ones. An arrow's direction counts how its text is turned and how the entity itself is turned. It ends 8 blocks away, or 5 seconds after the last arrow.

Values under `fishing.wormhole_` are `count`, `distance` (nearest whole metres),
`in` (absent without body capture), `froggles_distance` and `card`. Triggers use the same prefix.
`seen` carries x, y, z and distance once per confirmation after the first five
seconds. `entered` carries player distance to the centre. `closed` has no fields
and still fires with `closed_line` off.

### Not verified yet

Wear Froggles on Lotus Atoll: the beam must stand where the arrow points. Check both islands for disc versus edge particles, range, packet cadence, actual
radius, confirmation and expiry timing. Check for other Crimson Isle portal packets
with the same signature, whether bystanders receive the closing line and whether
spots recur. The bundled places are unchecked too: on the Crimson Isle they mark where
somebody stood, on Lotus Atoll the water's surface. `/sbu record` can establish chat wording, location, warp timing and
captured bobber positions. FactRecorder uses FactCodec, which has no particle
packet fact. Compare the overlay with live footage for alignment and use live
packet observations to validate signatures and timing.

### Not in this run

Sharing and columns remain follow-ups.

## Dojo (combat.dojo)

On by default, SAFE and display only. In the Crimson Isle Dojo, Master Tao's start line arms
the helper. Each objectives line starts a fresh test. The sidebar can start one on its own and
wins a disagreement. The first score is silent, including after a warp. Leaving, a protection
departure message or five seconds with neither challenge nor points abandons the test.

The HUD shows the test, current rank and gap to the next rank, personal best and any unfinished
Faction goal for this test. Points, time and difficulty stay on the scoreboard. The quest turns green when met. A higher
rank gives one short line per rank, replaced by the quest line when applicable. Hold details
for the seven bests (once one is known) and the latest menu total and belt. Completion and failure
use the last score, update that profile's best and show the result for eight seconds. Abandonment
saves nothing. Opening a menu hides the HUD card.

In **Challenges**, the menu panel shows each test, a dash for untried tests, total points, belt
and the gap to the next belt. Best gain picks the cheapest next rank, breaking ties in test order.
Thresholds are bundled. The panel uses the shared menu layout so item tooltips keep priority.

An open Dojo quest in the **Faction Quests** tab widget outlines its test there, with the rank it needs in the corner
(`quest_mark`, on). Quests already done, and a player without the widget, get no mark.

| Test | Display | Limits |
| --- | --- | --- |
| Force | Life above tagged zombies, red outline on negatives | Visible tags only. Movement over 1.5 blocks approximates a knock. No hit order. |
| Stamina | Fill walkable gaps, brightest at the closest opening in the nearest wall | Two layers of visible blocks, no movement or path. |
| Mastery | Time left minus connection ping and arrow travel. Oldest label has arrows and gold emphasis, expired labels turn red. | No cursor line or release. Labels use the shared fixed size. |
| Discipline | Sword colour outlines and held material with matching target count | Visible Undead tags and held sword only, no swap. |
| Swiftness | Fill the newest green block and outline its predecessor | No route. |
| Control | Current head box turns green under the crosshair. Accuracy counts four-tick samples. | No lead, aim adjustment or camera movement. |
| Tenacity | Red squares for two seconds where descending flame trails meet the starting floor | Visible particles only, at least two in 250 ms, 1.5 blocks apart or closer, projection up to 20 blocks. No stand reads. |

All shapes respect depth. Under `combat.dojo.`, `card`, `menu_panel`, `rank_line` and each
lowercase test switch default on. Sound defaults off. Arrow speed defaults to 60 (30–90),
Force lifetime to 101 tenths (50–200), Mastery to 66 tenths (30–120, default uses the reference
6.55 seconds), and result duration to 8 seconds (0–30). [Customization](customization.md)
lists the live score, quest, best, belt, card and recent values plus start, end, rank and belt triggers.

### Not verified yet

Use the optional Dojo tests recording step. Check the end grade, whether failed runs really count,
negative Force tags and scores, minutes, difficulty names, Dojo Arena and protection messages.
Check estimated knock resets, wall geometry, wool timing, standing eye height, fireball paths and
belt boundaries. Mastery and Swiftness use observed changes, so targets already present on a warp
need a fresh change before they can be timed or ordered.

## Fishing notices (`fishing.notices`)

While your bobber is in liquid and for five minutes afterwards on the same server,
automatic pickup gives one small reminder, for example **Chum Bucket is back · place it again**.
The original chat line stays. Turn off `bucket` to skip the reminder. Warping or
switching profiles clears recent fishing, even when returning to the same island.

Day runs from 6am until 7pm. With `light` set to `always` one line says that
day or night started (default `off`). Since patch 0.28 no bait works by day or night only (Dark and
Light Bait are Epic and Legendary Bait), so nothing suggests another one. Only changes between readings at most a minute apart
count. Joining at dawn stays silent and skipping from 5:50am to 6:10am still works.
Both reminders share an optional `sound` ping (off). No card or title.

**Use `always` for today's baits.** [The fishing guide](game/guides/fishing.md)
records the 0.28 change. The bait reader now publishes Epic and Legendary Bait for
the former Dark and Light IDs. Their effects changed too, so only the literal old
names can prompt a swap. The default stays silent for the current names.

**What killed you** (`killed`, on): "☠ You were killed by Thunder." gives the small line **Thunder killed you**.
Every sea creature counts, and so do a Jawbus Follower and a Wiki Tiki Laser Totem. The ones that are not rare share
their names with mobs on land, so those need a cast in the last five minutes. `fishing.killed` tells rules the `name`,
the `creature` it belongs to, its `species` key and `rarity`, also with the line switched off.

**Worm the Fish** (`worm`, on): with a Dirt Rod in hand, a Worm the Fish within 16 blocks gives one line,
**Worm the Fish · pick it up**, and `fishing.worm_the_fish` for rules. Dropped items are read only while you hold that
rod. The game does not say whose fish it is. Both lines use the optional `sound`.

## Fade common creatures (`fishing.quiet_common`)

Off by default. While you hold a rod, a crowd of common sea creatures is drawn see-through, with
armor, held items and mounts, so the rare one among them stands out. Names, hitboxes and clicks stay.

| Setting | Default | Effect |
| --- | --- | --- |
| `opacity` | 30 | Percent, 15 to 90. The game drops fainter pixels, so 15 is the lowest that still shows. |
| `up_to` | `epic` | Highest rarity that fades. A species marked rare in the catalogue never does. |
| `crowd` | 3 | How many it takes to start. It stops below half of that, so a kill does not make it flicker. |
| `with_weapon` | off | Keeps them faded for 30 seconds after the rod is put away. |

These stay solid: the creature you left-click and whatever stands within 1.5 blocks of that spot, and
everything within 5 blocks when you lose health (within 20 blocks when no common creature is that
close, for archers, witches and guardians). Both last five seconds. The game does not say who hit you, so an
archer that shoots while another creature stands next to you can stay faded. Bosses, summoned mobs,
unknown names and real players never fade. Nothing fades in dungeons or Kuudra, and a warp starts over.

Built on the experimental `BodyFades` service. `BodyFadeHook` marks the body as the world is prepared
and changes material and alpha of each part as it is handed to the renderer. A part without a plain
texture stays solid, enchantment shine is left out. `/sbu status` diagnostics list it as "See-through mobs".

### Not verified yet

- How each species looks at 30 percent, overlapping see-through bodies and water behind them.
- Shader packs, and creatures built from block displays (they stay solid).

## Show what you caught (`fishing.catch_name`)

Off by default. The item you reel in carries its name and amount in its rarity colour, such as
`3x Raw Salmon`, and its worth from `value_from` coins up (10,000), such as
`2x Enchanted Cod · 16k`. Worth follows `prices.valuation`. `show_from` hides cheaper catches (0 shows all);
an item without a known price always shows. A single bait is the one you used, so it gets no name.

The game does not say whose an item is. The experimental `ReeledItems` service takes an item that appeared
within three blocks of your own hook, from 5 ticks before to 20 ticks after it was reeled in, unless it
flies away from you. The name ends with the item or after five seconds. `Shape.Tag` draws it where the
item is in each frame, never through blocks.

Coins come up as a head without SkyBlock data. The mod knows five skins (SkyHanni-REPO, MIT) and writes `Coins`,
or `Coins · 36.1k` once the `GOOD CATCH!` line says how many. `show_from` hides smaller amounts. Other items without
SkyBlock data get no name.

### Not verified yet

- The order and distance in which Hypixel sends the item and removes the hook.
- Two players reeling in at the same spot in the same second.

## Quiet fishing sounds (`fishing.mute`)

Turn on `fishing.mute.enabled` to filter local playback. It starts off. Each group
offers `keep` for normal sound, `thin` for one play per sound ID every `gap_seconds`
(3 by default, 1–60), or `mute` for silence. Leaving the context restores playback.

| Group | Default | When it applies |
| --- | --- | --- |
| `jade` | mute | Galatea (`foraging_2`) in Dragon's Lair or Murkwater Depths. Edit the comma-separated `zones` if a sidebar name changes. Covers dragon ambient, growl, flap, hurt, death and shoot. |
| `gifts` | mute | Totem sounds at volume 0.5 across Jerry's Workshop (`winter`): gift pickups, including those from other players' Reindrakes. A real totem stays audible. |
| `banshee` | mute | Backwater Bayou (`fishing_1`, `backwater_bayou`) during the same fishing window as notices. Keep or mute only. Positional ghast ambient plays at pitches 12/63 through 31/63 (within 0.0005), except volume 0.15 for Atomsplit. |
| `dolphin` | thin | Parrot ambient at pitch 1.5 to 2.0, for five minutes after your bobber leaves the liquid or while PetPanel's `pet.name` contains Dolphin. So other anglers' Dolphins are quiet too. |

Dolphin excludes the Rift, Garden, Kuudra, dungeons, Dungeon Hub, the End, Glacite
Mineshafts, Safari and Golemforge. The island dataset maps the last to `mining_1`
(`gold_mine`). The literal `golemforge` is excluded too.

If nothing changes, check `fishing.mute_available`. False means the playback hook
is unavailable. `fishing.mute_active` requires a working hook and a matching rule.
The volume and pitch come from Feesh MuteReindrakeGifts.kt and MuteDolphinStunnedSound.kt.
Other totem and parrot sounds pass through.

Use the optional **Quiet fishing sounds** playtest to record both sidebar zones,
other players' gift volume and Dolphin stuns, and confirm the Golemforge mode.
Record a nearby Banshee too. We need its full pitch range and volumes. A scream at
volume 0.15 will pass through with the Katana cue.

## Enderman sounds (combat.enderman_sounds)

Off by default. In the End, keep, thin or mute idle calls, screams and stares together, and hurt and death separately. Thin allows each sound once per gap (3 seconds by default, 1–60). Teleports stay audible. Keep in Voidgloom fights pauses this filter during your boss. Slayer cleanup remains independent. Mute wins across features, then the longest gap.
