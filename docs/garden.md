# Milestone 4: the Garden

Built 2026-12-14 from the Garden's tab-list widgets. Their wording was checked against the live recording of
2026-12-14 (`testkit/src/test/resources/recordings/live/`), and `GardenTest` replays it. Display and
alerts only, as Hypixel allows.

## Client cost (2026-12-21)

Visitor markers and the pest finder cache text readings from the current and previous scans.
They still use current positions, entity IDs, the visitor queue and plot counts on each scan.
A change to the active catalogue pattern invalidates the corresponding readings. Pest routing
shares plot distances with the HUD and keeps the tab order separate from route order.

The logbook records totals and history when the page arrives. It builds the panel and each
hover card on demand, preserving the original observation time even if the player turns the
card on later. See [the Garden measurements](own-cost.md#garden-results).

## For players (`features/garden`, Garden HUD and SkyBlock alerts)

One HUD card, **Garden** (`garden.hud`, move it with `/sbu hud`), with no title and a line per part. **It is a card for things to do**
(Marc, 2026-12-29): `Pests 6 · −30% Fortune`, a wrong tool, `Visitors 7 · full`, a stopped or nearly empty composter, a spray that ended, and
while a contest runs and you farm in it what the medal still takes (`To Gold  ~120k crops`, unless the contest card is on). Quiet farming
shows no card. The crop rate (`Wheat/h 77k`), `Profit/h` and the rest (milestones, visitors, next pest, composter, next contest)
show while the HUD details key (Left Alt) is held, with the pointer on the card, and in the editor. Joining with pests already alive shows the count and any loss silently.
A plain count stays amber. An active loss turns the row red and also appears in the threshold notice
(`4 pests · −5% Fortune`). Both use the Fortune card's percentage, including the profile's last known
Bonus Pest Chance. With `garden.fortune` off, both show just the count. Round 5:
symbols instead of words (a pest symbol before the count, the crop's own item before its rate, a coin before `Profit/h`).
With the chat open, the pointer on the card shows every line, an accent outline, a chevron tab and the price source strip
(`Insta · Order · NPC`); a click cycles the price `Profit/h` counts at (`garden.farming.price_source`: `auto` by
default, `insta_sell`, `sell_order` or `npc`). A crop counts as the enchanted item it is compacted to, 1/160 of its price,
and never less than an NPC pays: buy orders for raw crops pay next to nothing (Nether Wart 0.1 coins on 2026-12-27, an NPC
1.5). `auto` is Bazaar insta-sell, and
NPC where the shared [item values](prices.md#item-values-pricesvaluation) are (Ironman, Stranded, Bingo); a chosen source
counts on every profile. A click that comes back to what `auto` gives sets `auto` again. `garden.price_source` holds the
source in use, never `auto`. Without an NPC price a crop or drop shows **No price**, not 0. Client-side only. The lines:

| Feature | Line | Alerts (settings) |
| --- | --- | --- |
| `garden.farming` | `Wheat 77k/h  Profit/h 462k` while you farm (from the held tool's crop counter over the last 30 s; profit at the chosen price source; gone 20 s after you stop) | none |
| `garden.tool` | Crop icon and suggested tool after pests, or `Tool  Wrong crop` for a stalled counter | Title and ping, optional chat and generic tool hints |
| `garden.greenhouse` | `Greenhouse Ready` / `Greenhouse 1h 40m` | Title and ping when a stage is ready (`garden.greenhouse.ready_alert`) |
| `garden.sprays` | Current plot, repellent, spray recommendation, active plots in expiry order | Expiry notice and ping, one return summary, lead warnings if switched on |
| `garden.pests` | `Pests 8 · −75% Fortune` and affected plots (or the cooldown when none are alive) | Notice when the count reaches `garden.pests.alert_at` (default 4, 0 = off); chat when another pest trap is full or out of bait (`garden.pests.trap_alerts`) |
| `garden.visitors` | `Visitors 3`, `Next visitor in 4m 12s`, or `Visitors 7 · full` | Notice when the tab list says **Queue Full!** (`garden.visitors.full_alert`), so it also fits a queue raised with Max Occupancy; chat per new visitor (`garden.visitors.arrival_alert`, off by default) |
| `garden.composter` | `Next compost in 2h 5m`, then matter and fuel | Title when it stops (`garden.composter.stop_alert`) |
| `garden.composter_cost` | `Compost/h +212k` (profit), `Empty in 3h 10m` | Low supply by default, loss and cheapest change optional |
| `garden.contest` | `Contest Mushroom, Carrot, Pumpkin  in 9m` | With `garden.contest.remind` (off): a notice with the crops `garden.contest.warn_minutes` (default 2) before a contest with one of your crops (`garden.contest.crops`, such as `Wheat, Carrot`; empty for any). `garden.contest.medal` (off) adds the crops whose best medal is below the one you pick, see [Medals](#medals-and-turbo-crop). **Flash the taskbar too** in Alert sounds (`everyday.sounds.flash`, off) also flashes the taskbar icon while the game is in the background, until you come back |

Switching off `garden.pests`, `garden.visitors` or `garden.contest` ends its alerts and its rows on the
panel. The values stay, as the pest finder, plot map, visitor marks and spray advice read them.

Values for your own widgets and rules (`/sbu values`): `garden.pests`, `garden.pest_plots`,
`garden.pest_cooldown`, `garden.spray`, `garden.repellent`, `garden.pest_traps`, `garden.visitors`,
`garden.visitor_names`, `garden.visitor_queue_full`, `garden.next_visitor`, `garden.organic_matter`, `garden.composter_fuel`,
`garden.composter_time_left`, `garden.stored_compost`, `garden.contest_crops`,
`garden.contest_starts_in` (seconds), `garden.crop`, `garden.crops_per_second` (tenths),
`garden.crops_per_hour`, `garden.coins_per_hour`, `garden.crop_icon`, `garden.price_source`
and the milestone values below. See also [Farming Fortune](#farming-fortune-gardenfortune) for
per-crop totals, sources and upgrade values. The platform also publishes
`skyblock.held_item`, the SkyBlock item in your main hand. Triggers: `garden.pests` (`alive`, `plots`),
`garden.visitor_arrived` (`name`), `garden.contest_soon` (`crops`, `minutes`).

## Pest finder (#333, `garden.pest_finder`)

With the Pests tab widget visible, follow **Next** to the nearest infested plot outside
your own. The card says it in the pest row, `4 · plot 5, 48 m`. It measures distance to the edge, with the larger count breaking ties.
World labels measure to the marker at the centre. The current plot loses its marker
by default so you can see individual pest outlines. Without a route the card keeps
the original Plots list. No warp or other command is sent.

The tab list decides which plots are infested. A plain count is exact and `2+` means
at least two. The sidebar takes priority, then a complete view of the cell, then
Configure Plots lore less than a minute old. A 40-block view cannot actually cover
all four corners of a 96-block plot, so sightings normally give a lower bound.
The last unknown plot gets the remaining total. Conflicting readings reserve one
per listed plot before allocating extras, capped at the alive total. Clearing a
plot drops its cached reading. The grid checks names against the menu and positions
at least three blocks inside a cell. Learned cells last for this profile and session.

Hold a Vacuum to trace nearby particles. After 400 ms of silence, a trail reaching
eight blocks gives a spot. A shorter one points to the first infested cell along
the fitted direction within 300 blocks. A pest within six blocks of the estimate
refines it. The Pest row and marker expire after 20 seconds, on approach within
four blocks, on a new trail or when the plot clears.

Under `garden.pest_finder`, use `markers`, `outline`, `beam`, `hide_current` and
`max_markers` (8 by default). Set `show_when` to `vacuum` for held time plus
`vacuum_seconds` (10 by default), or keep `always`. Only fixed plot markers can
show `through_walls` (off by default). Pest outlines, guesses and the optional
guide line always respect walls. Other controls are `pest_outlines`, `guess`,
`guess_seconds`, `line`, `clear_title` (title and ping), `plot_color`, `pest_color` and
`wanted_color` (RRGGBB or AARRGGBB). The last, green, is for the pest that drops the crop of
your running contest, or else the one your playing vinyl attracts.

Rule values under `garden.` are `plot`, `plot_pests`, `infested_plots`,
`pest_next_plot`, `pest_next_distance`, `pest_next_count`, `pest_next_exact`,
`pests_visible`, `pest_nearest_distance`, `pest_guess_plot`, `pest_guess_distance`,
`pest_guess_kind` (spot or plot) and `plot_layout` (table, confirmed or corrected).
Triggers under the same prefix are `pest_plot_infested` (plot, pests),
`pest_plot_cleared` (plot), `pests_clear` (plots_cleared since the previous zero)
and `pest_guess` (plot, distance, kind).

## Pest warp key (garden.pest_warp)

Bind Command key 1 in Controls. On a free key, use these two lines: a press takes you to the plot
with pests, a later one back to where you farm.

```
/sbu key set 1 warp {garden.pest_warp_back}
/sbu key when 1 garden.pest_warp_pests > 0 do plottp {garden.pest_warp}
```

The way back (`garden.pest_warp_back`, #1504) is there only after a trip: you broke crops on a plot, left it while there were
pests, and the tab list says none is left (with `skip_single`, none but single ones elsewhere). It ends when you are back on the farm's
plot, after the warp (also one to the barn before the tab list says so), after ten crops on another plot or when you leave the Garden. Until then a press at the farm sends nothing.
`/warp garden` goes to your spawn point, so stand at the start of the farm once and use `/setspawn` (or **Set spawn** on the
[plot map](#garden-plot-map)). The mod never sends that by itself: it would be a second command. Without the Pests
widget nothing says that the pests are gone, and the key does not lead back.

With `/sbu key set 1 warp garden` as the first line, as before, every press without pests elsewhere warps, also at the farm.

Each press sends at most one command. The Garden card previews the destination, the way back only while a command key uses it.
Under `garden.pest_warp` (on by default), turn off `hint` to hide that row.
Turn on `skip_single` to spare plots known to have exactly one pest.

Set `target` to `latest` (default) for the newest still-infested plot. Offline
groups share a time, so the nearest wins. Without a recent match, the key uses
`nearest` by plot edge, breaking ties by pest count. Choose `most` for the
fullest plot with distance as the tiebreaker. Your current plot is excluded.
Chat gets five seconds for the tab list to catch up. With Pest finder off or
the Pests widget hidden, only `latest` works, using chat for up to 60 seconds.

Rules can read `garden.pest_warp_back` (`garden` while the way back is open), `garden.pest_warp` (plot name or number, or `barn`),
`garden.pest_warp_pests` (count or minimum) and `garden.pest_warp_why`
(selection mode). The last three disappear without a target. The first target
after a gap fires `garden.pest_warp_ready` with `plot`, `pests` and `why`.

### Not verified yet

Record whether `/plottp` accepts both a renamed plot's name and its number,
which one the tab list displays, how spawn messages appear in chat facts,
and the offline wording for a single plot.

## Plot borders and labels (#376, `garden.plots`)

Borders start off. The key below shows your plot any time, or set `borders` to `edge`: then walk within six
blocks of a border to see a thin wall fade in over four steps. The nearest
wall names the next plot or the Barn. At an outer edge there's no neighbour label. At a
corner both walls appear. The middle of the plot stays clear.

Open **Configure Plots** to learn names, presets, locked plots and the Greenhouse marker.
The 2026-12-14 menus recording shows 19 unlocked plots, including the Greenhouse, and
plot 5 named CLEARED. A cost line marks a locked plot. A named plot without a cost or
Greenhouse line counts as open, even without a preset. The sidebar can also teach the
grid a name when you're at least three blocks inside a plot (not on a Garden you visit). Tracker labels keep the
results per profile across restarts. This uses the pest finder's self-correcting grid logic.
Each feature still learns its own map.

### Values and rules

| Value | Meaning |
| --- | --- |
| `garden.plot_name`, `garden.plot_number` | Display name (falls back to the number) and numeric plot number, even without pests |
| `garden.plot_preset` | Preset from the menu, absent when unknown |
| `garden.plot_edge`, `garden.plot_edge_side` | Whole blocks to the nearest border, rounded down, and `north`, `south`, `west` or `east` |
| `garden.plot_across` | Neighbour name or `Barn`, absent beyond the outer border |
| `garden.plots_unlocked` | Known open plots including the Greenhouse, absent until a state is known |

Only the unlocked count remains in the Barn or beyond the grid. All values clear on
deactivation. Position is sampled every four ticks. Rules work with borders off.

- `garden.plot_entered` fires one block inside a new plot with `plot`, `number` and `from`
  (empty when arriving from the Barn or a path). Stepping along the seam won't repeat it.
- `garden.plot_edge` fires with `plot`, `side` and `blocks` when the whole-block distance
  reaches `edge_blocks` or less. It resets above `edge_blocks + 2` or on changing plots.

### Settings

All keys start with `garden.plots.`. Colours accept `RRGGBB` or `AARRGGBB` and fall back to the defaults.

| Setting | Default | Effect |
| --- | --- | --- |
| `borders` | `off` | `edge` draws nearby walls only. `current` or `all` adds persistent plot outlines. `off` hides both. |
| `sprayonator` | on | Outline your own plot while you hold a Sprayonator, whatever `borders` says |
| `edge_blocks`, `height` | 6, 12 | Approach range (1–48 blocks) and wall height (2–40 blocks) |
| `neighbour_label` | on | Name the plot across the nearest wall, snapping the label every four blocks |
| `labels` | `off` | Centre labels for `current`, `nearby` (including diagonal neighbours) or `all`. Other plots show distance. |
| `label_details` | on | Add custom name, preset and locked or greenhouse state to the number |
| `build_limit` | on | Red line 11 blocks above the Garden floor on a `current` or `all` outline of your plot |
| `through_walls` | off | See other plots' fixed outlines and labels through blocks. Current plot and approach walls stay depth-tested. |
| `color`, `edge_color`, `locked_color` | `FF5599FF`, `FFFFAA00`, `FF777777` | Plot, approach and locked colours |

### Key

Bind **Show or hide plot borders** in Controls (unbound by default). With `edge` or `off` a press
outlines the whole plot you stand in, with `current` or `all` it hides everything. Press again to go
back. The setting itself stays as it is, and the press lasts through warps until the game closes or
you choose another `borders` value.

### Not verified yet

Use `/sbu record` with F3 visible while walking slowly across several borders, including
one next to the Barn and one at the outer edge. Check the ±240 extent, 96-block cells and
floor at Y 66. Stand in a renamed plot to check whether the sidebar shows its name or number.
Capture Configure Plots with an unmet requirement and again immediately after buying a plot.
Check the Greenhouse height and whether builds commonly exceed the default 12-block walls.

For prices and Compost costs see [Plot costs](#plot-costs-437-gardenplot_cost) below.
The build limit at Y 77 comes from SkyHanni (`GardenPlotApi.renderPlot`), so place a block at the
line once. Out of scope for borders are Greenhouse tools, lane reminders (see
[Lane-end reminders](#lane-end-reminders-gardenlane_alerts)) and sharing one book with PestFinder.

## Plot map (#376, `garden.plot_map`)

Open your inventory in the Garden to see all 24 plots and the Barn beside it, in the order of
**Configure Plots**. Open that menu once per profile to learn names, icons and locks. Until then the
map shows numbers and still works.

- Each tile shows the icon you gave the plot, or its number. A blue edge marks your plot, red
  marks pests and a thin green bar shows how much of the spray is left (30, 45 or 60 minutes by Sprayonator). Locked plots are bare.
- Hover for the name, pests (**+** when the count is a minimum), spray and time left, preset
  and Greenhouse. The title counts all pests while there are any.
- Click a plot to send one `/tptoplot <name>` (`barn` for the middle) through the same gate as
  command keys and menu buttons. A locked plot, or a name the command cannot carry, has no click.
  Turn off `garden.plot_map.click` for a map that only shows.
- Buttons below (`buttons`, on): **Desk** (`/desk`), **Spawn** (`/warp garden`) and **Set spawn** (`/setspawn`, only after a
  second click within three seconds). **Call Phillip** (`/call phillip`) joins them while the vacuum is ready.

The map reads names and icons from the shared plot book, pest counts from
`garden.pest_finder` (without it, the plots from the tab list) and sprays from `garden.sprays`.
Switching off plot borders leaves names and icons in place.

Skysoft (`PestHelper.kt`) sends `/tptoplot` and `barn`, SkyHanni and Skyblocker send `/plottp` with
the same names. The recorded menu offers the teleport on open plots only.

**Not verified yet:** a click on a renamed plot, on a plot named like another plot's number, and
whether the teleport closes the inventory.

## Plot costs (#437, `garden.plot_cost`)

Open **Configure Plots** from the Desk to see the next price on each locked plot.
Amber means a missing Garden level, blue means short of Compost and green means ready
according to the last menu reading. Hover for the level, rewards, price comparison and
the price after this purchase. Hold Shift for the Compost equivalent and own cost on
the tooltip line. The Plots panel shows progress, Farming Fortune earned and left,
the cheapest next group by Compost and the cost to finish all 24. This Garden-only
helper is SAFE and on by default. It never clicks, buys or sends anything.

The [buying order](game/farming-garden.md#the-desk-and-plots) depends on how many
plots you own in each group. Four buttons offering eight bundles each represent
one next purchase. In the recorded menu, group D needs 8 + 10 + 12 + 15 bundles and
group C needs 7 more, or 8,320 Compost in all. A changed price replaces just the next
purchase for its group and flags the totals as estimated. Unknown items keep their
names and suppress totals that cannot be calculated. Bundle pricing tries the selected
Bazaar side for `ENCHANTED_COMPOST` (the id of a Compost Bundle), then lowest BIN, then 160 times the Compost price.
The Composter comparison uses `garden.composter_cost_per_compost` when available.

### Values and rules

The last complete menu is saved per profile and repriced even after closing it.
`garden.plots_locked` counts locked plots. `garden.plots_unlocked` comes from
the shared plot book. `garden.plot_next_group` (`a` through `d`), `garden.plot_next_compost`
and `garden.plot_next_cost` describe the cheapest next unlock. `garden.plots_left_compost`
and `garden.plots_left_cost` cover all remaining purchases. Coin values are absent when
unpriced. `garden.plot_ready` means at least one plot looked ready at the last read.
`garden.plots_estimated` flags a table discrepancy.

`garden.plot_unlocked` fires once per observed locked-to-open or greenhouse change
with `plot` (number), `name`, `group`, table cost in `compost` and `estimated` for
a discrepancy in the previous reading. Multiple purchases between reads use grid order.

### Settings

Under `garden.plot_cost.`, `price_source` defaults to `buy` (instant buy).
`order` estimates a buy order from instant sell. `compare_composter`, `hover`,
`panel`, `tooltip` and `tint` default on. `slot_text` defaults to `coins` and also
accepts `compost` or `off`. Set `color_level`, `color_compost` and `color_ready`
to RRGGBB or AARRGGBB, or leave empty for defaults. There is no HUD widget.

### Not verified yet

Record Configure Plots below a required level, with an early plain Compost cost,
when a plot is affordable and immediately after buying one. Check the bundle ID and
whether bundles trade on the Bazaar or auction house. The bundle size of 160 is
inferred from the 12,103 Compost total and still needs confirmation.

This feature does not track Garden Sack or Composter output for off-menu affordability,
tint sprays, current plots or pasting in this menu, or price Greenhouse slots
in Ethereal Vines. Inventory maps, teleport or purchase clicks and plot prices in the
data repository are outside this work. See [Pests in Configure Plots](#pests-in-configure-plots-606-gardendesk_pests)
for pest counts alongside costs.

## Sprays and repellent (305)

Hold the details key on the Garden card to check the current plot and Pest Repellent.
The card shows the next plot to expire. Hover it with chat open for all plots in expiry order.
A spray that just ended moves up for ten seconds. The tab timer corrects the estimate from
chat for the plot you stand in, never on a Garden you visit. Five seconds after you enter a plot it is read once more, as the
tab does not change when the next plot has the same spray and time. A Portable Washer clears sprays across the Garden.
The estimate uses the Sprayonator in hand or one put away in the last five seconds
(basic 30 minutes, Juicy 45, Salty 60, fallback 30). Timers save per known profile.
Repellent normally lasts an hour. Regular halves spawns and MAX quarters them. MAX takes precedence.

Under `garden.sprays`, set `aim` to `farming` (default, current crop then first contest crop),
`contest` (first crop in the current or next contest), or a pest such as `Mite`.
The suggestion includes every pest the material draws and the Bazaar buy price per item when known.
Green means the current spray matches, amber means another material is active.
Spraying raises spawn chance by 50% and weights the associated pests 12 times as heavily.
Field Mouse has no known material. Moondew for Lunar Moth is tentative and may be trap bait only.

- `hud` shows spray details and the ended row. `show_unsprayed` adds an empty plot row (off by default).
- `warn_minutes` sets the lead for both timers (default 0, off, up to 30).
  `ended_alert` gives one notice and ping naming the plots. `repellent_alert` controls repellent alerts.
  `away_summary` lists plots that expired while away in one chat line. All three switches default on.
- Values under `garden.` include `spray_material`, `spray_left`, `spray_pests`, `sprayed_plots` (count),
  `spray_next_end`, `repellent_tier` (`regular` or `max`), `repellent_left`, `spray_target` (pest),
  `spray_advice` (material) and `spray_advice_state` (`ok`, `wrong`, `none`). Times are seconds.
  The raw `garden.spray` and `garden.repellent` values still come from `garden.pests`.
- Rules can listen for `garden.spray_applied` (plot, material, minutes), `garden.spray_ending`
  (plot, material, seconds), `garden.spray_ended` (plot, material) and `garden.repellent_ended` (tier).

## Trap bait (#602, `garden.pest_bait`)

Open a Pest, Mouse or Vermin Trap on your Garden to see each bait, the pests it attracts
and its Bazaar buy price when known. **In trap** marks the loaded bait in green, or amber
if it misses your target. The recommended row stands out, matching stacks glow green in
the trap and your inventory, and each bait's tooltip lists its pests. Field Mouse can
appear with any bait. Moondew for Lunar Moth is unconfirmed.

The guide follows `garden.sprays.aim` even with Sprays off. Choose `farming` (current crop,
then first contest crop), `contest`, or a pest name. Under `garden.pest_bait`, `enabled`,
`panel`, `slot_tint`, `tooltip`, `prices` and `fetch` all default on.

When the trap lacks the right bait and your sacks hold it (Sack contents must know them), a button such as
**Get 64 Tasty Cheese** stands on the trap menu. One click sends one `/gfs`. It is gone once the bait is in the trap.

While open, `garden.trap_menu` gives the title, `garden.trap_bait` and `garden.trap_bait_pests`
list detected bait and pests, and `garden.trap_bait_advice` gives the recommended material
when known. `garden.trap_bait_match` is `ok`, `wrong`, `none` (no bait detected) or `unknown`
(bait present without a target). Only rules listening for `garden.trap_bait_wrong`
(`bait`, `target_pest`, `advice`) get the mismatch event, once per open.

**Not verified yet**

- Record all three menu titles and sizes on 26.x.
- The guide checks SkyBlock IDs in the trap's own slots. Record the bait slot, its empty
  appearance and whether loaded items retain IDs such as `DUNG` and `CHEESE_FUEL`.
- Check that `/gfs` with a bait id works while a trap is open.
- Check the provisional `SprayTable` pairs against actual trap bait, including whether
  `MOONDEW` is the ID for Lunar Moth bait.

## Pests in Configure Plots (#606, `garden.desk_pests`)

On the Garden, open **Configure Plots** to see pest counts on plot icons. Red grows stronger
at two and three pests. The card beside plot costs lists the total, plots from most pests to
fewest, the finder's **Next** plot and the spawn cooldown when available. Teleport clicks
still go to Hypixel.

The same slot also shows the spray time left in green in a corner (`sprays`), a blue outline on the plot you
stand on (`here`) and a blue tint while a preset is being pasted. They refresh every ten seconds.

Menu counts are a snapshot from the last contents update. The live tab list identifies plots
by number, so the grid position links a renamed icon like **CLEARED** to plot 5. An amber
**?** marks a plot only the tab lists. Reopen if the lists differ. An empty tab list means
unknown. Only menu counts contribute to the total.

Under `garden.desk_pests`, `enabled`, `tint`, `count` (slot text), `panel` and `tab_check`
(amber marks and the disagreement hint) all default on. Once icons load and until close,
`garden.desk_pest_total`, `garden.desk_infested`, `garden.desk_top_plot` (absent at zero)
and `garden.desk_pest_mismatch` remain available even with displays off. The first positive
total or mismatch per opening fires `garden.desk_pests_seen` with `pests`, `plots`, `top`
(empty if none) and `mismatch`.

**Not verified yet**

- Record three or more infested plots on 26.x, including counts of 3–8 and singular and plural lore.
- Check whether a kill refreshes an open menu or requires reopening.
- Check whether Configure Plots opens off the Garden with the same lore.
- Rename an infested plot and check its grid number against the tab again.

## Wrong tool (#273)

Break melons with a Wheat hoe and the Garden card shows the melon icon and **Melon Dicer**.
Switch to the Dicer and the warning clears immediately. The check only observes play.

- `block` uses local client-predicted breaks from an optional Fabric callback. A click alone
  does not count. Without the hook, `drop` uses inventory gains within 1.5 seconds after
  Farming XP, including compacted crops. Sacks may leave this signal silent.
- `garden.tool.breaks` requires 3 observations of one crop within 3 seconds (1–10).
  Block and drop counts stay separate. One stray mushroom in a cane row won't change the
  confirmed crop. Sunflower and Moonflower share a hoe.
- With no crop evidence for 3 seconds, four Farming XP gains in that window and `mined_crops` (or `farmed_cultivating`
  if absent) unchanged through 30 seconds of farming give the `counter` hint **Crops not counting**. How often Hypixel sends the
  counter is not known: none of our recordings holds one, so it may only be late (#1454).
  The crop and icon stay unknown. Turn off `counter_check` to disable this estimate.

Under `garden.tool`, `title` and `sound` default on. `chat`, `no_tool_warn` (farming without a tool)
and `generic_warn` default off. An empty hand counts as the right tool while Sun's Grasp is worn, known once
Stats & Equipment was open. `generic_warn` adds a suggestion for general-purpose Garden tools. Warnings repeat
after `repeat_seconds` (30 by default, 5–600).

**Farming Toolkit.** Each tool in that menu carries a small picture of its crop, since all hoes look alike
(`toolkit_icons`, on). The title is from SkyHanni GardenApi.kt, the look in the menu is not checked live.

Rules can read `garden.tool_state` (`ok`, `wrong`, `generic`, `no_tool`), `garden.tool_crop`,
`garden.tool_crop_icon`, `garden.tool_held_crop`, `garden.tool_needed`, `garden.tool_source`
and `garden.tool_wrong_session` (warning count, kept until the game closes). The others clear after 20 seconds without
Farming XP or crop observations. Island, server and profile changes reset them.
`garden.tool_wrong` carries `crop`, `held`, `needed` and `source`. Going from a wrong or missing
tool to the matching one fires `garden.tool_fixed` with `crop` and `seconds` spent wrong.

## Blocks per second (#352, `garden.bps`)

The separate **Blocks per second** card measures your local crop breaks. A cane or cactus column
and a two-tall flower should each count once per hit. Grass, leaves and stems never count.
Breaking the same position again within a second counts only as a ghost, even with other
hits in between (last 64 positions). A local break is a prediction. The server can reject it.
Baby crops count because the event carries no growth stage.

The Cactus Knife breaks nothing on your side: the server swaps the cactus for air (Skyblocker
`FarmingHud.java`). While you hold it, cactus that turns to air within eight blocks counts, and the
pieces that fall from the same column within a second belong to that one hit. Lag can deliver such
updates in bunches, so possible double counting is judged over three seconds (64 hits) here. If the
block hook is missing the card says **Cactus breaks not seen yet**. Another player farming cactus
within eight blocks would count too.

Current speed uses the last five seconds, shortening the window at the start and showing
the first reading after one second. It falls while you stand still. **Run** divides the
intervals between hits by the time from first to last hit, starting at two seconds.
**Peak** is the fastest full ten seconds this session. A five-second pause ends a run.
The meter compares the run with 20 blocks/s (one instant break per client tick). Lag or
a slow tool can cost hits. **Missed** estimates the shortfall over the run, rounded to
the nearest block. More than 21 hits in a second flags possible double counting. Readings
on the card stop at 20 and suspect runs cannot set records.

**Drops per block** divides the gain in `farmed_cultivating` (otherwise `mined_crops`) by
the matching block count between readings. It needs 50 blocks of the tool's crop.
Changing tools, a falling counter or another crop restarts the comparison. This measures
actual yield including any fortune and drop bonuses the counter records.

### Values and rules

Hide the card in the HUD editor to keep tracking. `garden.bps.enabled` switches the
feature. Under `garden.bps`, set `window` (5 s, 2–15), `run_gap` (5 s, 2–30),
`best_seconds` (60 s, 10–600), `low_alert` (0 off, up to 20 blocks/s) and
`low_title` (off by default).

- `garden.bps`, `garden.bps_run`, `garden.bps_peak`, `garden.bps_cap_percent`,
  `garden.bps_missed`, `garden.bps_run_seconds`, `garden.blocks_run` and
  `garden.drops_per_block` describe the lane. Speed clears when the run and window
  have both expired. Island, server and profile changes discard the live run.
- `garden.bps_crop` and `garden.bps_crop_icon` follow the most common crop.
  Mixed runs count every crop hit. `garden.bps_best` shows that crop's profile record,
  `garden.bps_bests` lists all records alphabetically and `garden.bps_new_best`
  names a new winner for ten seconds. `garden.blocks_session` and `garden.bps_ghosts`
  survive the end of a run.
- `garden.bps_state` is `idle`, `ok`, `suspect` or `no_signal`. Ten seconds of positive
  `garden.crops_per_second` without a break hides speed and fires `garden.bps_no_signal`
  (`crop`) once per visit. Cactus shows the warning immediately when the block hook is missing. The tool rate can
  linger after stopping, so this warning alone cannot prove a missing callback.
- `garden.bps_run_end` reports `crop`, `blocks`, `seconds`, `bps` and that run's `peak`
  after at least ten seconds. `garden.bps_best` reports `crop`, `bps` and `previous`
  when a qualifying run beats its record with at least 90% of hits on one crop.
- `garden.bps_low` reports `crop`, `bps` and `threshold` after three seconds below the
  threshold during active farming, from ten seconds into a run, at most every 30 seconds.

### Not verified yet

Use `/sbu record` for a full lane each of wheat, sugar cane, melon, pumpkin, cocoa,
mushroom and cactus with the right tool. Then use a wrong tool for 20 s and stand still
for 10 s. Check the [wrong tool](#wrong-tool-273) callback question against every hit,
especially carved pumpkin, Wild Rose, Moonflower and mushroom IDs. Check the Cactus
Knife, one hit per cane or cactus column, normal ghost counts, the five-second gap
across a warp pad and counter update frequency and fortune gains. Compare blocks in
a measured lane divided by stopwatch time with the displayed speed.

This feature adds no growth stage check, milestone or best-crop estimate, speed or angle advice,
or shared Garden row.

## Farming speed and angles (#360, `garden.farm_guide`)

Hold a Garden tool to see live Speed → recommended cap and how far your look is from
the lane. The guide reads rotation every two ticks and walking speed every ten.
Hide the card in the HUD editor to keep the values and warnings. Turn off
`garden.farm_guide.enabled` to stop the feature. It never aims, locks input or farms.

Set `layout_<crop_key>` under `garden.farm_guide` to the number of new crop blocks
within reach per block walked (0 for defaults, positive values limited to 0.5–10).
For example, `layout_melon` defaults to three rows. Assuming 4.317 blocks/s at Speed
100 and instant breaks at 20 ticks/s, the guide rounds `2000 / (4.317 × rows)` up
and limits Speed to 1–500. Walk without sprint for this estimate.

| Crops | Blocks per step | Speed | Starting pitch (degrees) |
| --- | --- | --- | --- |
| Wheat, Carrot, Potato, Nether Wart | 5 | 93 | 0 to 6 |
| Melon, Pumpkin | 3 | 155 | −60 to −50 |
| Cocoa Beans | 3 | 155 | −50 to −40 |
| Sugar Cane, Sunflower, Moonflower, Wild Rose | √2 | 328 | −5 to 5 |
| Mushroom | 2 | 232 | −5 to 5 |
| Cactus | 1 | 464 | −5 to 5 |

Straight lanes use the nearest multiple of 90°. Cane and flowers use the nearest
axis plus or minus `atan(1 / rows)`. Moonflower shares the Sunflower tool at night.
Face the way you farm and switch on `save_look` once to store the signed angle
from the nearest axis and exact pitch for this crop and profile. It works after a
quarter turn. Use `reset_look` to restore defaults. Both switches reset themselves.
The feature command API currently offers completions only.

After a matching run of at least 20 seconds at 10 to under 19.5 blocks/s, **Best speed measured**
suggests the measured walk Speed multiplied by 20 and divided by run BPS, rounded
to 1–500. Suspect runs are ignored. Gaps or missed hits can inflate this estimate.
With `sign_suggest` on (default), the Squeaky Mousemat sign fills both of its lines, yaw and pitch, with
Tab: first the look for the held tool on this farm, then where you look now, then the other crops. Press Tab on the Rancher's Boots sign to cycle
through the tuned value, the last tool's recommendation and other speeds grouped
by crop. Up to six choices fit. Only you confirm the sign.

### Values and rules

All names below use the `garden.` prefix. Values clear on island, server or profile
change and after ten seconds without a farming tool.

- `guide_crop`, `guide_crop_icon`, `speed`, `speed_target`, `speed_tuned`,
  `speed_delta` (live minus target) and `speed_state` (ok, slow, fast or unknown).
  `speed_tolerance` defaults to 3 (0–20).
- `yaw`, `pitch`, `yaw_target`, `pitch_target` (band midpoint or saved pitch),
  `yaw_error`, `pitch_error`, `look_source` (default or saved) and `look_state`
  (on, close, off or unknown). Errors give the shortest correction, zero inside
  the pitch band. The card shows signed displacement in the opposite direction.
  `yaw_tolerance` and `pitch_tolerance` default to 1° each (0.1–10°).
  Close allows three times each tolerance.
- `speed_wrong` (crop, speed, target, state) warns while breaking at most once
  per crop per 30 s. `look_off` (crop, yaw_error, pitch_error) needs one second
  off during a run and has a 20 s cooldown. `speed_title` and `look_title` default off.
- `speed_tuned` (crop, speed, previous) fires for a new estimate at least three
  away from the layout target. `look_saved` reports crop, yaw_offset and pitch.

### Not verified yet

Use `/sbu record` on the Garden. Hold every farming tool, compare `garden.speed`
to menu Speed walking and sprinting, and check Rancher's Boots at 155 and 400.
Capture the sign lines for `garden.rancher_sign` and check whether Hypixel changes
the attribute scaling or the assumed 500 cap. Farm a lane each of melon and wheat,
check `garden.bps_run_end` against the tuned advice and compare yaw and pitch with
F3. Negative pitch means up in the client, so confirm the melon and cocoa bands
in particular before relying on them.

## Lane-end reminders (garden.lane_alerts)

Farm a lane each way with the matching tool. After at least five crop breaks and
10 blocks of travel, turning back 1.5 blocks teaches the farthest point you reached.
A jump of more than 12 blocks in four ticks teaches the last position before the
rewarp. The Barn centre is ignored. Positions stay on this computer per profile.
Nothing is aimed or moved.

Each crop remembers up to four farm areas, even across plot borders. The direction
of travel, lane span, height and sideways position distinguish farms. The least
recently used area makes room for a fifth. Each end follows the median of its last
five observations so a rebuilt farm can settle on a new end.

On a later pass, expect one small line like **Lane end in 3s · then west** and
an outline at the end of your row. The suggested direction assumes a return lane.
Timing uses your recent travel along the lane. Starting inside the warning window
or moving below one block per second gives no reminder. Add **Lane** in the HUD
editor for blocks remaining, heading, time while moving and lanes completed this
run. The card stays hidden until the end ahead is known.

### Values and rules

- `garden.lane_state` is `learning`, `farming` or `ending`. `garden.lane_heading`,
  `garden.lane_blocks_left`, `garden.lane_seconds_left` (tenths of a second),
  `garden.lane_length` (blocks) and `garden.lane_passes` appear as known.
  The run clears after `garden.bps.run_gap` seconds without a matching break.
- `garden.lane_switched` reports `crop`, `passes` and `reason` (`turn` or `teleport`).
  `garden.lane_learned` reports `crop` and `length` when both ends first become known.
  `garden.lane_end_soon` supplies `crop`, `heading`, `next`, `blocks` and `seconds`.
  Fire `garden.lane_reset` with a `crop` to forget that crop or omit it to clear all.

### Settings

Under `garden.lane_alerts`, `enabled`, `marker`, `through_walls` and `hud`
start on. The card starts hidden. `line`, `title` and `sound` start off. Choose `ping` or
`bell` for one cue. Set `seconds_before` (3, range 1–10) and `min_pass` (10 blocks,
range 4–60). `forget` clears the held tool's crop, or every crop without a farming
tool, then switches itself off.

### Not verified yet

Record full-speed breaks for each crop, cane and cactus strafing, and melon and
pumpkin drops. Check the turn and jump thresholds with Rancher's Boots, rewarps,
pads and the desk, and the three-second lead at 400+ Speed. Enable a sound for the
optional playtest's audio check. Greenhouse crops inside plot cells may teach
lanes too. Follow up with a recording to see where an exclusion is needed.

### Not in this run

No commands, key binds, chat prompts, wrong-way alerts, path lines, waypoints,
game text parsing or movement and look controls.

## Yaw and pitch (#624, `garden.look`)

Add **Look** in `/sbu hud`. The card is hidden by default. It shows live yaw and pitch,
with a compass letter in the header. Hold the details key to see **Axis**, the signed
angle from the nearest cardinal direction. Zero means you're lined up with that axis.
Yaw follows F3's [-180, 180) range. Rounding to 180 displays -180, and zero loses
the minus sign. Numbers always use a decimal point.

Under `garden.look`, `decimals` sets precision for both angles (0–4, default 2).
`idle_seconds` hides the card after 5 seconds without turning (0–60, 0 keeps it visible).
Turning or picking up a farming tool brings it back. Turn off `tool_only` (default on)
to see it empty-handed. Turn on `outside_garden` (default off) for other SkyBlock islands.

With `garden.look.enabled` on (the default), widgets and rules anywhere in SkyBlock can read
`look.yaw`, `look.pitch` (full precision), `look.yaw_text`, `look.pitch_text` (formatted),
`look.facing`, `look.axis_offset`, `look.still_seconds` and `look.shown` (card conditions).
Changing islands or picking up a farming tool resets the idle counter. `garden.farm_guide`
keeps its own tenths, targets, tolerance alerts and saved looks per crop and profile.

### Not verified yet

Compare with F3 through north, at ±90 pitch and on a diagonal lane. Check Squeaky Mousemat
decimal precision and whether five seconds works while farming a lane.

## Mouse lock (`garden.mouse_lock`)

Enable this **GREY** feature (off by default) on the Garden. Bind **Lock mouse rotation**
in Controls (unbound initially) or use `/sbu mouselock`. Repeat to unlock. The client
drops your mouse turn on the locked axes. It cannot set a direction, move, click or
send commands for you. Walking, jumping and breaking blocks keep their vanilla inputs.

- `axes` defaults to `both`. Choose `yaw` to keep looking up and down or `pitch` to turn sideways.
- `auto` (off) requests a lock with a recognised farming tool, or an empty hand with Sun's Grasp on, inside a PlotGrid cell.
  The Barn and unknown positions do not qualify. Leaving the cell grid ends auto mode.
- `tool_release` (on) also ends a manual lock when you put away a farming tool.
- `menu_release` (on) releases on menus including pause. Chat only suspends the lock.
- `teleport_blocks` (8, range 3–64) releases on a larger jump between consecutive feet
  readings, including vertical travel. Leaving the Garden always clears the request.
  After toggling off, a menu release or a teleport, re-equip the tool to resume auto.
- `movement_left` (0, up to 90 percent) slows the mouse to that share instead of stopping it. The line then
  says **Mouse at 20%**. `ground_only` (off) lets go in the air.
- `pest_tools` (off) lets auto also lock with a vacuum or Sprayonator. `mousemat` (off) locks when chat confirms that
  the Squeaky Mousemat has turned you (`chat.garden.mousemat_snapped`).
- `indicator` (on) shows one line while locked. Toggles are quiet. If the hook is
  unavailable, a manual request points to `/sbu diagnostics` and turning stays vanilla.

Rules can read `garden.mouse_locked`, `garden.mouse_lock_axes` (only while applied) and
`garden.mouse_lock_available`, and `garden.mouse_lock_left` for the share of mouse speed left. `garden.mouse_lock_on` supplies `axes` and `source`
(key, command or auto). `garden.mouse_lock_off` supplies `reason` (key, command,
teleport, tool, menu or island). Arrival and chat resume do not announce a new lock.

Cost is at most one feet read per active tick, with plot checks on horizontal changes.
Owners update only on changes. The mouse hook checks cached axes.

### Client regression test

`MouseLockGameTest` sends a zero-distance cursor event after each grab. Minecraft 26.4
uses that first event to anchor the cursor and discards its deltas. The test then sends
movement through Fabric and waits for a rendered frame before comparing player angles.
It requires both axes to turn while unlocked, checks both and each axis separately,
and confirms free movement after inventory, manual unlock, tool change, teleport and
leaving the Garden. Opening chat must preserve the request.

### Not verified yet

Check for Hypixel rotation corrections, camera jumps on release and lane drift.
Try Rancher's Boots, Squeaky Mousemat snaps and lag against the eight-block threshold.
Check short `/plottp` jumps, Barn, path and Greenhouse boundaries, and compatibility
with SkyHanni, Skyblocker and Skysoft wrapping the same turn.

## Farming keys (`garden.farm_keys`)

A second set of keys for walking, jumping, sneaking and breaking that counts only while you hold a farming tool in your own Garden
(Marc, 2026-12-28). Set them in Controls under Skyblock Ultimate: seven keys named **Farming: ...**, all empty at first. Setting
the first one turns the feature on; `garden.farm_keys.enabled` is off by default and turns all of them off again. Your usual keys
keep working beside them, and an empty farming key changes nothing.

A farming tool is any tool made for crops, also a plain hoe, and the empty hand with Sun's Grasp. Vacuums, rods and weapons are not.
One key stands for one of the game's own actions and only as long as you hold it. Nothing is toggled, repeated or combined.

### When a key stops

At once when the tool leaves your hand, another slot is selected, a menu or the chat opens, you leave the Garden, die or change
worlds, or the window loses focus. A key that was down then stays without a job until you let go of it: it starts nothing by itself
when the menu closes, and does not fall back to its usual job halfway through a press.
Each tick also asks the keyboard and the mouse whether the key is really down, in case a release got lost.

### Shared keys

A farming key may be a key that already does something, such as the left mouse button or E. While you farm it does only the farming
action, and chat says once after you leave Controls what it replaces. Two farming actions on one key: neither works, and chat says so.

### Not verified yet

The client game test plays keyboard keys. Mouse buttons as farming keys, other mods that read the keyboard on their own and the feel
on the live server need the playtest step `farm_keys`. Diagnostics shows **Farming keys** when a hook is missing; then all are off.

## Straight crops (`garden.steady_crops`)

Off by default, SAFE, in the Garden, or on every island with `everywhere` (off). Turning it on changes drawing locally. There is no
card, alert or trigger. Leaving the Garden or switching it off restores normal drawing.

| Setting | Default | Effect |
| --- | --- | --- |
| `center` | on | Centre sunflowers (including Moonflowers) and rose bushes (Wild Roses) in their blocks. |
| `variants` | on | Use a fixed model seed for all 14 crop block IDs, including wheat and carrots, when a resource pack supplies random variants. Vanilla 26.4 has no random crop rotation. |

Vanilla draws these tall flowers up to a quarter block sideways while their full-block
outline stays centred. Moving the drawing back lines it up with the target. Poppies,
bamboo, grass, mangrove propagules and dripstone keep their offsets. The world,
selection, collision, breaking and packets stay unchanged.

`garden.steady_crops_active` is true when either switch applies here. Both off leaves
an empty rule. `garden.steady_crops_available` reports hook health every 20 ticks,
publishing only changes. Diagnostics lists **Steady blocks**. The platform checks the
mixin marker and probes a flower offset when installing a centering rule.

Drawing reads one cached snapshot. Rule changes request a section rebuild, including
on arrival and departure, sharing Lava view's two-second throttle. Rows may take a
moment to update.

### Not verified yet

Measure rebuild stalls in a full Garden at high render distance. Check Sodium for
26.4 alone and with this feature, packs with random crop variants, and whether
Greenhouse plants use the same blocks.

## Farm start and last stop (garden.farm_start)

Hold your crop's tool after a break or teleport. A beam and filled block mark your last
stop. An outline marks the usual start on that plot. Markers hide when you reach them.
Add **Farm start** in `/sbu hud` for the plot, distances, time since stopping, starting
yaw and pitch when available, and last run's block count. The card can say **At start**.
Both the card and markers hide while you farm.

Positions stay on this computer, separately for each profile, crop and plot. Nothing
is aimed or moved. A local break counts when the tool matches the crop and the broken
block is on a plot outside the Barn. These are client predictions. We save the block
at your feet at the first and last breaks, falling back to the crop if feet are unknown.

A pause of `garden.bps.run_gap` seconds (shared with Blocks/s, default 5), changing
crop or plot, a teleport, leaving the world or disabling the feature ends a run.
A jump over 12 blocks between four-tick samples counts as a teleport. Switching
profiles discards the open run because storage already belongs to the new profile.
Only runs reaching `min_blocks` update history. Of the last five starts, the one with
the most neighbours within three horizontal blocks wins. The newest wins ties.
Resuming within four blocks of the stop replaces it when the next run qualifies.

### Values and rules

Under `garden.`, use `farm_start_crop`, `farm_start_plot`, `farm_start_distance`,
`farm_start_pinned`, `farm_stop_plot`, `farm_stop_distance`, `farm_stop_age` (seconds),
`farm_stop_blocks`, `farm_runs_session` and `farm_start_state`. Distances are in blocks.
The newest visible stop selects the plot, otherwise the most recent farm does.

`garden.farm_run_start` reports crop, plot, `resumed` and `at_start` on the first counted
break. `garden.farm_run_end` reports stored runs with blocks, seconds and reason.
`garden.farm_start_moved` and `garden.farm_start_pinned` identify the crop and plot.
Fire `garden.farm_start_reset` with a crop name in `crop` to clear its stops or omit
the field for all crops. No coordinates are shared.

### Settings

- `garden.farm_start` is enabled by default. Choose `both` (default), `start` or
  `last_stop` under `show`. `beam` and `hud` default on, `mark` ([marks](marks.md)) through walls.
  The card starts hidden in the HUD editor. Enable `all_plots` for up to six nearest starts.
- `min_blocks` defaults to 20 (5–200), `near_blocks` to 4 (2–16) and `keep_hours`
  to 12 (0–72, zero keeps stops indefinitely). Starts never expire.
- Hold the tool and use `pin_start` on the plot to save your feet and look. Use
  `unpin` to return to the learned start or `forget` to remove that crop's history
  across plots. Each switch resets and reports its result in `garden.farm_start_state`.

### Not verified yet

Record full-speed break rates and block IDs for melon, pumpkin, cocoa, cactus,
mushrooms and flowers. Check feet and marker placement, crop visibility and the
12-block threshold with Rancher's Boots, `/plottp`, `/warp garden`, desk and pest
teleports. Follow up on Greenhouse coordinates. If they overlap a Garden plot,
breaks there may count. SkyHanni excludes the Greenhouse.

### Not in this run

Lane and direction reminders (`farm-lane`), walking paths, waypoint entries,
coordinate sharing, commands, keys, chat lines and new game text readers.

## Composter cost (#249)

Open **Composter** or **Composter Upgrades** for a read-only ranking by coins per 1,000
matter or fuel. The highlighted item in each list drives profit. Each count rounds down to
avoid waste. The total buys that many items, and the gap shows how much one more would waste.
Without tab readings the panel still ranks items. Missing prices drop out. Biofuel uses the
cheaper of the Bazaar quote and the bundled shop price (5,000 coins since 0.27.2), including the shop alone when available.

Until **Composter Upgrades** was opened, unseen upgrades count as level zero. Open **Composter Upgrades** to save
levels per profile. Cost divides the two inputs consumed in a cycle by expected Compost
including Multi Drop. Hourly profit assumes continuous production and is after the Bazaar tax.
Where only NPC prices count (Ironman) there is no profit, and inputs rank by what an NPC would pay for them.
The Garden HUD keeps the estimate after closing the menu. A low supply moves up as a warning, with a bell; chat says it only while the Garden card is off or hidden.
The timer counts whole cycles from the tab balances, including the current cycle. Its first
cycle uses Time Left up to one cycle, or a full cycle if unknown. INACTIVE shows zero and
leaves the stopped alert to `garden.composter`. Matter wins ties.

While the tank has room, a click on an input gets it: out of the sacks with `/gfs` when they are known to
hold any (at most what still fits), else its Bazaar page. One click sends one command. Without a Bazaar
on the profile, or with a full tank, the rows do nothing.

**Anywhere else** (`garden.composter_away`): the last known end of the supply is saved per profile. One quiet
line says so when it passes while you are on another island, never for a Composter that was already empty
when you joined (`alert`, on). A small **Composter** card with the time left is off until you add it in
`/sbu hud`. `garden.composter_left` holds the seconds everywhere, and the trigger `garden.composter_empty`
carries `minutes` since the end. Somebody else in a co-op filling it is not seen until your next visit.
It works with `garden.composter_cost` or `garden.composter` off too: it then reads the tab list itself and keeps the upgrade levels.

Settings under `garden.composter_cost` include `enabled`, `top` (5 per list, 1–10),
`input_price` (default `buy` for instant buy, `order` uses instant sell as a bid proxy)
and `output_price` (default `insta` for instant sell, `order` uses instant buy as an offer proxy).

Widgets read `garden.composter_` followed by `cheapest_matter`, `cheapest_fuel`,
`cost_per_compost`, `profit_per_compost`, `profit_per_hour`, `composts_per_hour`, `fill_cost`,
`empty_in` (seconds), `limit` (matter or fuel), `low` or `levels_known`. Rules use
the same prefix with these triggers.

- `cheapest_changed` (kind, item, per_thousand) compares successive picks. `cheapest_alert` defaults off.
- `unprofitable` (profit_per_hour, matter, fuel) fires once below zero and rearms above 5% of cost.
  `unprofitable_alert` defaults off.
- `running_low` (minutes, limit) warns below `warn_minutes` (30, zero disables).
  A refill above twice the threshold rearms it, or above half way from the threshold to a full tank
  when that is less (a base tank lasts 100 minutes). A lead longer than a full tank warns once.

**Needs recording.** The 2026-12-14 captures verify both titles only. Record menu contents,
high-tier names, cycle timing and every factor and shop price in `composter_inputs.json`.
All table entries are unverified. Upgrade payback and plot costs are separate work.

## Farming income

The Garden card's **Profit/h** adds the priced parts below. Hover or hold details to see
positive amounts and the names of unpriced items. **~** marks a fallback. The total can
be partial while prices are missing. The price strip applies to items, with NPC fallback
for missing Bazaar quotes. Switching it leaves direct coin gains alone.

| Part | What counts |
| --- | --- |
| Crop | The held tool's counter over 30 seconds at the chosen price. Fortune is already in the counter. |
| Bountiful | Only on a Bountiful tool. Use purse gains above 1 and below 100,000 within two seconds of harvesting, spanning at least a second. Ignore open menus and the two seconds after pest loot. Until then estimate 0.2 coins per counter step. |
| Mooshroom Cow | Only with the known active Cow, outside Mushroom farming. Price red and brown gains separately. Until measured, split blocks/s × level % equally between colours. No extra fortune or double drops for Cane or Cactus. |
| Seeds | Only with Wheat. Use measured gains or estimate 1.5 seeds per Wheat before planting. Use the better plain or enchanted price per seed once. |
| Rare crops | Kept `RARE CROP!` and `VERY RARE CROP!` items divided by active time on that crop this session, starting with the first drop. Includes pest-linked crops, Tasty Cheese and Dung. No automatic donations, pest `RARE DROP!` or Crop Fever drops. Early rates can swing sharply. |

**Replanting** appears only in expanded details when the tool has the `replenish`
enchantment and the matching blocks/s reading gives a priced cost. The affected row
shows the amount before planting with **~**. Subtract the displayed cost once to
get the net amount already used in Profit/h, widget values and saved splits.
The deduction stops at the value of that part. In a pause it fades with the crop rate. Measured seed pickups and sack gains
are already net. Switching tools starts a fresh counter window. Older saved splits
keep their original amounts with zero recorded cost. Best Crop uses XP and milestone
time, so its harvest rate stays unchanged.

| Crop | Planting item |
| --- | --- |
| Wheat | `SEEDS` (estimated seeds only) |
| Carrot | `CARROT_ITEM` |
| Potato | `POTATO_ITEM` |
| Nether Wart | `NETHER_STALK` |
| Cocoa Beans | `INK_SACK:3` |
| Wild Rose | `WILD_ROSE` |
| Sunflower (day) | `DOUBLE_PLANT` |
| Moonflower (night) | `MOONFLOWER` |
| Sugar Cane | None |
| Cactus | None |
| Melon | None |
| Pumpkin | None |
| Mushroom | None |

**UNVERIFIED** — We assume both tool counters count before planting and Replenish
uses one item per block. The repository docs, data and recordings do not establish
either point. Use the optional **Replanting cost** playtest to compare counter and
kept gains with and without the enchantment.

The purse estimate switches to a measurement after two or more gains spanning at least
one second, with the largest at most three times the smallest. This heuristic needs a
recording. Older inventory deposited through a menu is matched against the next summary.

The first purse and inventory snapshots and first sack summary after a warp establish baselines.
Mushrooms and seeds use net sack changes and inventory gains, converting enchanted items to
160 plain units. Sack gains are rated over the 30 seconds before the last summary, whatever its length.
Overlapping quantities in the same sack interval count once. Mixed intervals
across tool or Cow changes are skipped. Loot lines identify excluded pest and Fever items.
The last split is kept per profile and crop with its price source for future comparisons.
See [customization](customization.md#garden-income) for switches and values.

**UNVERIFIED until recorded** — Bountiful payment per block versus counter step, purse timing
and unrelated gains, mushrooms per proc and fortune effects, seeds per Wheat and whether
the Wheat counter already includes seeds, and which rare crops come from pests. Transfers
and independent gains of the same item can look alike. Farm Wheat for five minutes with a
Bountiful hoe and the Cow, then compare purse and sack changes with the expanded card.

## Crop milestones (#205, part of garden.farming)

Open **Crop Milestones** once for the full comparison. Each crop icon shows its tier.
While farming, look for a meter and a line like **Tier 10 · 3,250 left · 2m 32s**.
Hold Left Alt for folded lines and **Fastest tier**, the shortest time to another tier among
known, unfinished crops, including the current one. A **~** before the time means the
suggested crop has no measured rate yet. No ETA appears at MAX or without a positive rate.

Widgets can use `garden.milestone.tier` (completed tiers), `garden.milestone.percent`
(0–100), `garden.milestone.remaining` (crops), `garden.milestone.eta` (seconds, rounded up)
and `garden.milestone.best` (the Fastest text). The trigger `garden.milestone.tier_up`
provides `crop` and `tier` on an increase from known progress. Learning the first count is silent.

- With a Mooshroom Cow out, **Mushroom to tier N** stands on the Garden card beside the crop you farm. It
  counts on from the last Mushroom total the menu showed, at the pet's measured or estimated rate, so it
  is absent until Crop Milestones was opened once. `garden.milestone.mushroom_tier` and `.mushroom_eta`.

- The Crop Milestones tab widget supplies approximate totals from tier and percentage.
  A repeated or lagging percentage cannot rewind live counts. The menu's **Total** line
  corrects in either direction, including gains from sources the held tool misses.
- The rate and progress share positive deltas from `farmed_cultivating`, falling back to
  `mined_crops`. Changing tool UUID, counter source or crop starts a fresh baseline.
  The shared flower hoe uses SkyBlock time to select Moonflower from 18:00 to 06:00.
- The tracker saves known totals and the last measured 30-second-window rate by profile ID.
  Before identification they stay in memory. A pace replaces a measured one only after 10 seconds of
  farming, and a pause of 20 seconds or more starts a new window. Fastest compares remaining crops divided by
  each crop's own rate. The default is 72,000/h for Wheat scaled by the crop's tier-one
  requirement divided by 30. It is a rough estimate and does not model fortune.
- [Cumulative thresholds](../features/garden/src/main/resources/data/garden/milestones.csv)
  come from the [community wiki](https://hypixelskyblock.minecraft.wiki/w/The_Garden/Crop_Milestones).
  Each row is a crop followed by tiers 1–46. Keep this module resource separate from the
  signed release snapshot. MilestoneTableTest checks boundaries and selected final totals.

## Farming alerts (`garden.pest_cooldown`, `garden.milestone_alert`, `garden.sowdust`, `garden.season_perk`)

Nothing here speaks up until you ask for it, except one notice when your Atmospheric Filter changes
with the season. The lines are in the Garden card's details (Left Alt).
The milestone goal and Sowdust also work with Farming rate off.

- **Pest cooldown.** The card counts down between tab list updates and says **Can spawn** at the end.
  Turn on `alert` for one notice and a soft sound per spawn, `lead_seconds` (10) before pests can come,
  in time for pest gear. It waits until you break crops, stays quiet at MAX PESTS (also when only the count of 8 is shown) and does not repeat
  after a warp or when you change gear. The tab list rounds down to whole minutes at times: then the card
  shows its text and no early warning comes until seconds are known. `repeat_seconds` (0, off) says it again as
  a small line while you farm, until you open the Wardrobe or a pest comes.
  `pace` (off) adds two rows under it. **Pests every** is your average time between spawns this session: a gap
  counts only without a break of two minutes and without a warp, and more pests within 15 seconds are the same
  spawn. **Your cooldown** is measured from the last spawn to the end the tab list then showed, so it has your gear in it.
  Both need seconds in the tab list and stop while the trackers are paused.
- **Crop milestone goal.** Set `goal` to a tier: the card shows the crops and time left for the crop you
  farm. `warn` announces your goal (default), every tier or nothing, `lead_seconds` (10) before, once per
  crop and tier. It needs five seconds of steady farming. Counts from the tab list are approximate: open
  **Crop Milestones** once for exact ones. A crop can have a goal of its own, which goes before `goal`:
  `/sbu cropgoal wheat 30`, `/sbu cropgoal 30` for the crop you farm, `/sbu cropgoal wheat off`, and
  `/sbu cropgoal` to see them (`goals`).
- **Sowdust.** The rate per hour counts farming time only. While Sowdust rises the sidebar shortens it
  (`30.1M (+798)`), so a short number counts at the moment it steps, and a large balance needs two steps
  or a pause. Spending, Greenhouse gains and breaks do not bend the rate, and the last one measured stays
  until there is a new one. Farmed time comes from `garden.farming`: without that feature there is no rate.
  Set `goal` (a chip upgrade, say) for what is left, the time it takes and one notice when you have it
  (`goal_alert`), never for a balance you already had. The balance itself is `skyblock.sowdust` everywhere.
- **Atmospheric Filter.** Shows the perk of the season and the time left, for owners only: open your
  Accessory Bag once with the filter in it. The text comes from your item's lore, so an upgraded filter
  shows its own numbers. Reading every bag page without finding it removes the line.

| Value or trigger | Meaning |
| --- | --- |
| `garden.pest_ready_in` | Seconds until pests can spawn, 0 when they can, absent at MAX PESTS or while only minutes are known |
| `garden.pest_average`, `garden.pest_cooldown_measured` | Seconds between spawns this session, and the last cooldown measured |
| `garden.pest_ready_soon` (`seconds`) | Once per spawn while farming, also with the notice off |
| `garden.milestone.goal`, `garden.milestone.goal_remaining`, `garden.milestone.goal_eta` | Tier, crops and seconds, while farming below the goal |
| `garden.milestone.soon` (`crop`, `tier`, `seconds`) | With each warning |
| `garden.sowdust`, `garden.sowdust_per_hour`, `garden.sowdust_goal_eta` | The whole balance (absent while shortened), rate and seconds |
| `garden.sowdust_session`, `garden.sowdust_goal_left` | All Sowdust that came in this session, also from the Greenhouse; Sowdust left to the goal |
| `garden.sowdust_goal` (`goal`, `balance`) | The goal is reached |
| `garden.season`, `garden.season_perk`, `garden.season_left` | Season, perk text and seconds left |
| `garden.season_changed` (`season`, `perk`) | The season changes while you play |
| `garden.visitor_queue_full` | The tab list says that no more visitors fit |

**Not verified yet:** how the pest cooldown counts and rounds live, whether swapping gear moves it, the
Sowdust line while farming (from SkyHanni's examples), and whether Filter Upgrade changes the numbers in the lore.
The price of the next level in Manage Chips is not known yet (its title and `Level 7/10` line come from Skyblocker),
so the Sowdust goal is yours to type.

## Best crop to farm (#313)

Open **Crop Milestones** in the Garden to compare every known unfinished crop beside the menu.
The separate **Best crop** card appears there and while farming. It shows the top three plus
your current crop if ranked lower. **Contest** marks crops in the next Jacob's contest.
**All crops maxed** refers only to known crops. With no known totals the card stays hidden.

`garden.best_crop` uses the identified profile's totals and last saved 30-second rates from
`garden.farming`. **~** means you never farmed that crop and the rate is a guess (`CropPace`, #1732): 20 blocks a second at your Farming
Fortune for it, times the share of that pace you reach with the crops you do farm (the middle one, at most all of it). Without a read fortune it
is the pace at none, 2,400 times the crop's tier-one requirement per hour, so it stays low for good gear. A tool you do not hold yet is not
in the fortune. Turn off `include_estimated` to compare measured crops only.

- Set `mode` to `garden_xp` (default) for the most Garden XP per hour, `next_tier` for the
  shortest ETA or `coins` for the most coins per hour. A click on the panel's title goes through
  all three. XP/h projects the reward over the time left to the target. A nearly finished tier can make
  that figure unusually high.
- Raise `lookahead` from 1 to as many as 5 to compare the combined rewards and time across
  several tiers, stopping at tier 46. For example, **T12→14** includes tiers 13 and 14.
- Set `top` (1–13, default 3) and `show_current` for the HUD. The `hud`, `panel`,
  `show_current` and `include_estimated` switches default to on.

Coins per hour uses your last measured pace and the split saved with it (seeds, Bountiful, mushrooms,
rare crops, less the replanting), with the crop itself at today's price from the chosen source. A crop you
never farmed counts its plain crops alone at the guessed pace and says **~**. Without any price the order
is the one by next tier. Maxed crops stay in this list. `garden.best_crop_coins_per_hour` is the leader's.

Each crop in the **Crop Milestones** menu says how many crops, and how much farming at your own pace, are
left to tier 46. The panel ends with the average tier once all thirteen crops are known.

Rules can read `garden.best_crop` (name), `garden.best_crop_eta` (seconds rounded up),
`garden.best_crop_xp_per_hour` (in either mode), `garden.best_crop_estimated` (true for a
default rate) and `garden.best_crop_rank` (your current crop's position starting at 1, absent
when idle or unranked). With no picks these values clear. `garden.best_crop.changed` supplies
`crop` and `previous` when the leader changes. First fills and profile switches are silent.

## Visitor offers (#220, part of #107)

`garden.visitor_value` adds a panel beside the offer. Read the requested quantities, their
cost, reward values and signed profit before deciding. The optional Accept tint is green
at break-even or better and red for a loss. Clicks are always yours.

- `garden.visitor_value.price_source` defaults to `insta` (instant buy). `order` estimates
  a patient purchase at the highest bid. Rewards use instant sell, then lowest BIN or NPC
  value where available, after the Bazaar tax or the Auction House fees. On Ironman a request costs what an NPC would
  pay for the items. XP, Bits, powder and Pelts don't earn coins here.
- Brass (also Copper) uses the best available sale value per unit among the
  [SkyMart purchases](../features/garden/src/main/resources/data/garden/skymart.csv)
  from [Copper and SkyMart](game/farming-garden.md#copper-and-skymart). The panel names
  the winner. Pest Repellent MAX counts as 40 Brass: 25 and the Pest Repellent for 15 it is made from. This estimate assumes fractional purchases and ignores unlocks.
- Accept never turns red for a visitor you have not served before (**Offers Accepted: 0**): the first visit counts for
  the milestones and Green Thumb for good, which no price shows.
- A missing item price or no quote for awarded Brass shows **No price**, leaves the affected
  totals unknown and suppresses the tint. Only explicit missing markers count as missing
  materials. Inventory and sacks aren't checked.
- `garden.visitor_value.highlight_accept` defaults on. Each reward line worth at least
  `garden.visitor_value.rare_min` (default 1,000,000 coins) gets a Rare label.

**Farm it yourself** gives the time to farm the whole request at your own last pace, down through the crafting
recipes to plain crops. It is absent when anything but crops goes in or a crop was never measured. **You pay**
is the cost per Brass, to compare with what Brass is worth.

**The queue.** The Garden card adds **Queue full in** and, behind a full queue, **Next one due in**. The time
between visitors and the number of places are learned from the tab list and saved per profile. Every broken
crop takes a tenth of a second off the wait and every pest half a minute (idea and number from SkyHanni GardenVisitorTimer.kt), so both are
estimates. One quiet line says when somebody waits for room, under the full-queue alert.
`garden.visitors_full_in`, `garden.visitor_behind_in`, trigger `garden.visitor_behind` (`waiting`).
**Not verified live:** that the wait runs on behind a full queue and while you are on another island.

While open, the offer publishes `garden.visitor_cost`, `garden.visitor_reward_value`,
`garden.visitor_profit`, `garden.visitor_brass` and `garden.coins_per_brass`.
`garden.visitors_total_profit` reprices the latest offer per visitor seen during this Garden
session, including closed menus. It measures offers seen, not coins earned. A single
incomplete offer leaves the sum unknown. Leaving the Garden or disabling clears the cache.
The first complete quote fires `garden.visitor_offer` (`name`, `cost`, `profit`, `brass`).
Known rare lines fire `garden.visitor_rare_reward` (`name`, `item`, `value`) even if another
price is missing.

Record ordinary and charmed offers with and without enough materials. Check the visitor
head and title against the tab names, Accept label, section headings, quantities, bonus
and rare reward lines, Brass suffix, missing markers and footer. Tests use synthetic lore.

## Visitor markers (#635, `garden.visitor_world`)

Near the barn, look above a visitor for a status label. A thin outline uses the same
colour. Both disappear behind walls. A loose name tag gets just the label.

| State | Meaning |
| --- | --- |
| Yellow New | Arrival chat or the Visitors widget added this name. Open the offer to see its rewards. |
| Grey Waiting | The last offer did not say you could give the items. |
| Green Ready | The Accept lore said `Click to give!` at the last opening. Reopen after changing inventory or sacks. |
| Amber Partial | Chat confirmed a partial delivery to the last visitor whose offer you opened. |

The feature uses `garden.visitors` for the queue. Within 64 blocks of the barn centre
it checks nearby tags against waiting names. Once the widget has been read, a name
seen in the barn while absent from the queue teaches the feature a possible desk
position. It remembers up to eight and ignores same-name candidates within 1.5 blocks.
Two remaining Jacobs mean neither gets marked. Changing barn skin or leaving clears
the positions. No desk menu or saved profile is needed.

Open an offer to see rare items in red above the status for this Garden session.
A cyan **New to you** means the head reports zero accepted offers. The card beside
the menu says **Do not refuse** and names the rare items. Red highlights Refuse.
Only the offer valuation feature colours Accept. The warning never blocks either
button or the NPC. The notice (item and visitor) and ping play once per visitor and item.

### Settings

All switches under `garden.visitor_world` except `outline` start on. Use `labels`, `outline` and
`hide_click` for world display, `panel` and `refuse_tint` for menus, `first_offer`
for the cyan notice and `alert` for all three local alerts.

Edit `rewards` as comma-separated names. Changes apply to offers already read.
The ten defaults are Overgrown Grass, Green Bandana, Dedication IV, Music Rune,
Space Helmet, Cultivating I, Replenish I, Brass Dye, Epic Farming Growth Boost and Wild
Strawberry Dye (a list saved with the names before patch 0.28 still works). Names ignore case. Music Rune includes Music Rune I, while
Dedication IV excludes III. With `use_value` on, any item line worth at least
`garden.visitor_value.rare_min` also qualifies. Brass never counts.

### Values and triggers

`garden.visitors_new` and `garden.visitors_ready` count those states.
`garden.visitor_unmarked` counts waiting names without a unique nearby match.
`garden.visitor_rare` lists pairs such as `Spaceman: Space Helmet` and clears
when empty. `garden.visitor_rare_found` fires once per visitor and item per
Garden session with `name`, `item`, `reason` (`list` or `value`) and `value`
in coins (−1 if unknown). The offer valuation trigger stays independent.

### Not verified yet

Record visitor tag text, the offset of `CLICK` and whether both appear on the same
mob. Check the barn bounds and Jacob and Anita at their desks before and after
a skin change. Capture rune and enchanted book lore, `Offers Accepted`, arrival,
partial delivery and barn skin chat. The `◆ Music Rune I` spelling is unverified.

## Visitor guard (`garden.visitor_guard`)

Off until you turn it on (Marc, 2026-12-28). It stops your **first** click on **Refuse Offer** or **Accept Offer** when you
may regret it, and chat says why. Click again within 3 seconds and it goes through. Nothing is clicked or sent for you.

- **Refuse** (`refuse`): the offer has a rare reward, by the same list and value as the visitor markers, or the visitor is new
  to you (`new_visitors`).
- **Accept** (`loss`): the items cost more than the rewards bring after tax and fees, at the price source of the visitor offers.
  `loss_from` sets the smallest loss that counts (10,000 coins). An offer with any unknown price is never a loss, nor is a first
  visit or one with a rare reward.

It works with the offer panel and the markers switched off. Trigger: `garden.visitor_stopped` (`name`, `button`). Packs never change it.
**Not verified live:** both button names come from SkyHanni.

## Greenhouse (#596, `garden.greenhouse`)

Use the Plant Diagnostics Tool on a crop. The Garden card shows the latest Next Stage
countdown in details, then **Greenhouse Ready** near the top. This is a stage change.
Check the Crop Diagnostics beacon for harvest readiness. Green means Harvestable,
amber means drops or rewards only, and red means neither. The water bucket turns
green for enough water or no water required. Amber means neither line was found,
so low water is an unverified inference. Nothing is clicked or sent.

The feature defaults on. Under `garden.greenhouse`, `highlight_harvest` and
`highlight_water` control the marks. `ready_alert` gives a title and ping anywhere
on SkyBlock. All three default on. Each profile keeps
one deadline from its latest reading, including across restarts. An offline stage
alerts once after joining. Whether crops share a timer still needs a recording.
`ready_hours` keeps Ready and the values for 4 hours by default (1 to 24).
`hide_jellybeans` (off) stops drawing Magic Jellybeans on the Garden: they grow for days and stand in front of the crops
you work on. The plants are still there, and so is the sugar cane they stand on. Not checked live (playtest `greenhouse`).

Rules and widgets can read `garden.greenhouse_next_stage` (seconds, zero when due),
`garden.greenhouse_ready`, `garden.greenhouse_status` (lower snake case),
`garden.greenhouse_harvestable` and `garden.greenhouse_water` (`ok` or `low`).
Triggers are `garden.greenhouse_stage_read` (seconds, first reading or deadline shift
over five seconds), `garden.greenhouse_stage_ready` (overdue_seconds, even if muted)
and `garden.greenhouse_diagnosed` (status, harvestable, water, once per open).

## Greenhouse armor (`garden.greenhouse_armor`)

In your own Garden, break two crop blocks in the same Greenhouse beds within ten seconds
and you may see “Farming armor is off”. One piece of Tater, Cropie, Squash, Fermento or
Helianthus keeps it quiet. The reminder waits for a full armor reading and evidence that
you carry a piece, have one in storage or have worn one on this profile.

On by default. One quiet line and one `garden.greenhouse_armor_off` trigger per visit at most,
with a 30-minute pause across warps. Configure Plots or a valid saved layout identifies the
plot. Borders, the map, Fortune and the reminder share the plot book even with borders off.
Only crop block breaks in the 10 × 10 beds at Y 74 count. Mutation stands and heads have
no confirmed break signal. A live recording is still needed to check the beds and harvest events.

## Greenhouse layouts (`garden.greenhouse_layout`)

Stand by the beds and type `/sbu greenhouse show gloomgourd`, or any other mutation. Or copy a layout's link from
[SkyShards](https://greenhouse.skyshards.com) or Sky Mutations and type `/sbu greenhouse paste`. Every crop that is still
to plant stands there see-through, in its own look. Nothing shows until you ask for a layout.

- **Crop in hand.** While some of it is to plant, it stands out and the others fade (`focus`). The nearest place is
  outlined and named.
- **Mutations.** Where one should grow is a green patch with its name (`spots`). It goes once that mutation stands there.
- **Wrong** crops get a red box that says what belongs there. Red and Brown Mushrooms count as the same, except in a
  Veilshroom layout, which needs both.
- **Card** (`card`): how much is planted, which crops are missing, and how many you carry or have in sacks. It is there
  only by the beds of an unfinished layout, and gives way to a Phantomleaf hunt.
- **One layout for each plot.** Three Greenhouses can have three layouts, and each profile has its own. They stay after
  warps and restarts.

| `/sbu greenhouse` | |
| --- | --- |
| `show <mutation>` | Our own layout for it. A layout you saved under that name comes first |
| `paste [name]` | Reads the clipboard, and saves the layout when you give a name |
| `save <name>`, `show <name>`, `edit` | Your own layouts, at most 50, for every profile. `edit` renames, sorts and deletes |
| `here` | Puts the last layout in the beds you stand by |
| `left`, `right`, `mirror` | Turns it |
| `need` | What to bring, less what you carry or have in sacks. Works away from the Garden too |
| `hide` | Takes the layout off these beds |

**Ready layouts** (`greenhouse_layouts.txt`, built by `tools/garden/build_layouts.py`). One for each of the mutations that
grow from plants. A solver looks for the most growing spots, then the fewest plants, within a time limit: many are proven
to be the most possible, the Common ones come within a few spots of it. Each also holds ten different base crops, which is the full unique
bonus. Every Gloomgourd spot has a pumpkin at its side and every Soggybud spot a Gloomgourd, for the bonus roll, and no two
Soggybuds touch. `GreenhouseReadyTest` checks each spot against the recipe table, and that no other mutation could take it
(only Zombud cannot avoid one: its four Dead Plants also grow a Witherbloom).
They are full plots: with few slots open, plant the part that fits. Ground other than farmland is said in chat.

**A paste is a stranger's text.** `GreenhouseCode` shows none of it, caps the length before and after unpacking, checks
every index, place and size, and refuses the whole layout when one part is wrong. The formats:

- SkyShards: raw deflate in URL-safe Base64 of `plants|mutations|grid`. Both lists are places in its crop list, in base
  36. The grid has 100 cells of one or two letters, rows to the south: lower case plants, upper case is where a mutation
  grows. A letter marks the north-west block of a bigger crop.
- Sky Mutations: the URL-safe form of LZ-string (our own reader) of `[[x, z, "crop", 1 or 0], ...]`, one entry a block,
  x counted from the east, 0 where a mutation grows.

Crop names, sizes, skins, the names of the heads and the SkyShards order come from Skyblocker
(`greenhouse_crops.csv`, licence beside it). A planted crop is known by the name of its stand's head first
(experimental `Mobs.watchHeadNames`), because a growing crop may wear another skin, then by item and skin. The beds are
the 10 by 10 blocks in the middle of the plot at y = 74.

`garden.greenhouse_layout_left` counts crops to plant or to replace. `garden.greenhouse_layout_done` fires when the last
one is planted while you are there, never on arrival.

**Not verified yet.** No recording of ours shows a Greenhouse with crops. Check that both sites come out the right way
round, where the stands of 2 x 2 and 3 x 3 crops are, and the head names while growing.

## DNA Analyzer (garden.dna_analyzer)

Open Jake's Crop Analyzer on the Farming Islands or call Jake through the Abiphone from
any island. The helper waits for a title ending in ` DNA` and 36 strands in slots 9 through
44. Each column must contain one red (c), yellow (e), blue (9) and green (a) DNA name.
A partial column clears guidance until the next complete update.

Swap the two highlighted cells in one column. Numbers show later swaps through step eight.
A shared cell shows its earliest step. The side panel counts down to **Solved**. The helper
reads the board again after each change, including an unexpected move. Only the player
makes moves. Close on slot 49 asks for a second click within three seconds while unsolved.
When the platform omits the slot, the guard requires a unique Close icon at 49.

The model follows SkyHanni DnaAnalyzerSolver.kt. Each colour can move at most one row
between neighbours. A permutation cycle of length n takes n minus one exchanges. We keep
the cheapest connected path through the 24 possible orders in each column.
`ends` defaults to `auto` (try fixed first and remember a successful free fallback for
this menu). `fixed` locks the outside columns and `free` allows moving them. With nine
columns, even reversing four rows takes at most six adjacent exchanges across eight gaps,
so fixed ends always admit a path under this model. Auto cannot infer server rules from a
rejected move. `marks`, `numbers`, `panel` and `guard_close` default on, and so does
`hide_tooltips`: the strands' own tooltips only say DNA and cover the next column.

`garden.dna_swaps_left` exists only on a valid board. `garden.dna_solved` fires once
with the opening count in `swaps` when an initially unsolved board connects.

**Not verified yet.** Record the exact title, strand name and item id, how two cells are
exchanged, whether ends move and whether the server accepts the proposed solution.

## Phantomleaf (garden.phantomleaf)

In the Garden Greenhouse, Poof starts a hunt. Walk a little and stand still
for a moment to narrow the highlighted blocks. The card shows the count, a walking hint for several spots and distance for one.
Found, failure, island change or inactivity clears the card, markers and sound watch.
There are no chat announcements.

From SkyHanni PhantomleafSolver.kt, unverified with us, the sound is
`minecraft:block.note_block.basedrum` at pitch 0.61 through 0.62, horizontal distance
is 30 times (1 minus volume) from player feet and the hiding block is at y = 74.
The volume belongs to where the server last saw the player, so only a drum heard on the
same spot as the previous one is used. We intersect rings of block centres across those readings. Repeated drums in the same player
block within 80 ms are ignored. Contradictions restart from the latest ring with a
five-second hint. The last reading retains both player and sound positions for debugging.

`marks`, `beam` and `card` default on. The helper waypoint style applies. `max_marks`
defaults to 12 (1 to 50), `tolerance` to 0.01 blocks (0.001 to 0.2), and
`timeout_seconds` to 120 (30 to 600). Only a single spot gets a beam.
`garden.phantomleaf_spots` counts candidates after a reading and `garden.phantomleaf_spot`
gives the unique block as x,y,z. `garden.phantomleaf_located` fires once per hunt with
x, y and z. `garden.phantomleaf_found` fires on the success line during a hunt.

**Not verified yet.** The December 14 and 17 recordings only show mutation listings
or a locked crop. Record all three chat lines, drum id, pitch and volume at measured
distances. Compare sound origin with player and plant positions and check height on each plot.

## Pest profit (#618, `garden.pest_profit`)

Enabled by default on the Garden. The card below the Garden panel shows the session's net total beside
its title, then the active hourly rate, profit per kill, the most profitable pests with their kills and
spray spending.
Farming between spawns and time with pests alive keep the active clock running.

- Each `chat.garden.pest_loot` line starts a kill unless the previous line named the same pest
  within one second and the item is new to this group. Six distinct Field Mouse items count once.
  Two consecutive potato drops count twice. An unfamiliar species goes to **Unknown**.
- A `chat.garden.pest_rare_drop` goes to the latest kill within three seconds, otherwise to
  the next kill within three seconds, otherwise to **Unknown**. Rapid kills can misassign loot.
  An enchantment inventory gain within three seconds counts even after a weapon kill.
  Unrelated books can count too. Sack summaries never add loot.
- Prices are captured on arrival using `garden.farming.price_source`, with lowest BIN then
  NPC fallback for non-Bazaar items. Missing prices keep counts and mark totals **~**.
  Where item values are NPC (Ironman, Stranded, Bingo) and no market source is chosen, only NPC prices
  count: pets, vinyls and most books have none, so they show their name without coins and the totals get
  **~**. While nothing has a price the card shows kills only. Booked drops keep their value after a switch;
  a rare drop still waiting for its kill follows it. A pest or drop trigger has `value` 0 when unknown.
  Sprays are then counted without a cost, as nobody buys them at the Bazaar there.
  A pet starts at the cheapest known tier (**~**). A matching inventory key within ten seconds
  corrects the value once.
- Profit counts loot and the value of sidebar Bits gained within three seconds of a kill.
  `bits_value` defaults to zero coins per Bit. By default, `sprays` subtracts the instant-buy
  cost of sprays from the combined total. Purse changes never count. Since patch 0.27.2,
  every kill pays just one coin, including a Field Mouse.
- For all pests together, `garden.pest_profit_total` subtracts purse gains counted by older versions
  when reading the save. The save has no breakdown of those gains by species, so old totals for
  individual pests may still include them. Earnings reads the original profit counters by period
  and keeps its daily history.
- `chat` defaults to `value` (priced loot). Choose `keep` or `hide` without changing accounting.
  Rare lines remain visible. Hold details on the card for the eight most valuable drops of the session. `pest`
  shows one pest only, without the sprays, which draw all of them. `skip` leaves out drops by name, in any case,
  and lets them count again when removed. An item whose id was still unknown when it dropped is left out by its
  name too, also from the all-time total.
- Shards from charming or lassoing a pest (`chat.garden.pest_shard_charmed`, `chat.garden.pest_shard_caught`) and the
  Harvest Feast ingredient in a `RARE CROP!` line count for their pest. The latter needs a vacuum or lasso in hand,
  as the same names drop from farming.
- `alert_value` sets the title and bell threshold (zero, off by default).

**Widget values** under `garden.pest_` include `profit_session`, `profit_per_hour`, `profit_total`, `profit_per_kill`, `kills_session`, `loot_value`, `bits_session`, `spray_cost`, `last_drop`, `last_kill`, `top_drop`, `profit_by_pest`, `profit_unpriced`.
Only `profit_total` spans sessions on the same profile. Spray cost is positive.

`garden.pest_kill` supplies `pest` and loot `value` so far. `garden.pest_drop` supplies `pest`, `item`, `count`, `value` and `rare`. `garden.pest_valuable_drop` supplies the same fields except `rare`. Fire `garden.pest_profit_reset` to clear the session and retain the profile total.

**Not verified yet** on 26.x. Record the article, large amounts, vacuum wording, line timing
and order for Field Mouse, Lunar Moth and Overclocker 3000. Check rare and pet order, icon
cleaning and suffixes beyond Cocoaleech. Measure purse and Bits timing and amounts. Check
sacks versus inventory, pet price keys and silent book keys `ENCHANTMENT_PESTERMINATOR_1`
and `ENCHANTMENT_ULTIMATE_SUNSET_1`.

## Farming Fortune (`garden.fortune`)

Open **Stats & Equipment** anywhere to save all 13 crops for this profile. The side panel ranks
the menu totals and accents the current or last farmed crop. Hover **Farming Stats** for the full
breakdown. The crop detail item's **Total Fortune** line can refine a rounded value.

On the Garden the card appears while farming and for ten seconds after a change once you've farmed.
It adds the Stats widget's universal and matching crop lines while the tab list shows both.
Otherwise it adds both numbers from the saved menu. The card labels the source and shows menu age
after ten minutes. A missing crop line clears the live pair. Without a total, farming shows one
setup hint. There are no chat reminders.

Hold Left Alt for the three largest contributions and up to two upgrades. The tool and armor rows split off what
**Reforges** and **Gems** give, from the amounts each item prints in brackets; an item that prints none stays whole. Tool and worn armor
come from live lore, with menu armor as a fallback. Equipment comes from the same menu as the
totals. The Pets menu supplies the named active pet. Crop Upgrades, Anita, Configure Plots,
Garden bestiary and the Garden-only Pesthunter bonus supply the remaining known rows. **Other**
balances the total before rounding. Remainders below half a point are hidden. A negative row
warns that gear may have changed.

Garden Infestation lore takes priority. The fallback is safe through three pests, then 5%, 15%,
30%, 50% and 75% at four, five, six, seven and eight or more. Each full 100% Bonus Pest Chance shifts the
thresholds by one. The chance comes from **Stats & Equipment** or the tab list's Stats widget, whichever was read last. A shift already printed in the menu counts once. Only a positive penalty
shows a warning. Menu totals also show estimated effective fortune. Tab totals stay untouched.

Advice ranks plots (Compost cost from `garden.plot_cost`) and Anita by coins per point. Her tickets count at
the instant-buy price and each Gold medal at what it brings at once through her best trade (a Mechamind Chip,
half an Overdrive Chip or 16 Jacob's Tickets, after tax; the chips need Jeff's quest Gearing Up). Unpriced steps follow
priced steps. Plot and tier lore override the recorded defaults of +3 and +4.

Two more kinds join the ranking. For the tool in hand and the worn armor: a reforge with more Farming Fortune and the
next Peridot (or an empty slot), at Bazaar or auction prices and with the cost of taking a gem out. The numbers per
rarity are in `data/garden/fortune_reforges.csv` and `fortune_gems.csv` (NotEnoughUpdates-REPO, MIT). For the crop:
its next Crop Upgrade with the Brass it costs and the Garden level it needs, known after one look at Crop Upgrades.
Brass is priced at what the best SkyMart trade for it pays now, otherwise the step has no price. The four best steps are kept.

| Setting under `garden.fortune.` | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Feature switch |
| `hud` | on | Garden card |
| `menu_panel` | on | Crop list and hover breakdown |
| `advice` | on | Upgrade rows and values |
| `turbo` | on | Warning on a tool whose Turbo-Crop needs a better medal |
| `prefer` | `auto` | `auto` and `tab` prefer a fresh pair. `menu` prefers saved totals. |
| `change_step` | 1 | Minimum change for the trigger, 1–100 |

| Value | Type | Meaning |
| --- | --- | --- |
| `garden.fortune` | Long | Rounded total for the farmed crop, falling back to the held tool's crop |
| `garden.fortune_crop` | String | Crop name |
| `garden.fortune_source` | String | `tab` or `menu` |
| `garden.fortune_age` | Long | Source age in seconds at the last update |
| `garden.fortune_universal` | Double | Universal stat from the fresh widget or saved menu |
| `garden.fortune_pest_penalty` | Long | Current Garden cut in percent, only above zero |
| `garden.fortune_other` | Double | Signed remainder before rounding |
| `garden.fortune_next` | String | First available upgrade with gain |
| `garden.fortune_next_coins_per` | Double | Coins per point when priced |
| `garden.fortune.<crop>` | Double | Universal plus crop. Suffixes are `wheat`, `carrot`, `potato`, `pumpkin`, `sugar_cane`, `melon_slice`, `cactus`, `cocoa_beans`, `mushroom`, `nether_wart`, `sunflower`, `moonflower`, `wild_rose`. |

| Trigger | Fields | When |
| --- | --- | --- |
| `garden.fortune_changed` | `crop`, `fortune`, `delta`, `source` | Same crop changes by the threshold, at most once per two seconds |
| `garden.fortune_penalty` | `percent`, `pests` | Garden penalty rises from zero |

First readings after activation, a world change or a profile switch are quiet.

### Medals and Turbo-Crop

Turbo-Crop works up to III without a contest medal in its crop, up to IV with Bronze and fully from Silver
([guide](game/guides/jacobs-contests.md)). A tool with a higher book says so in its tooltip, on the card and in the
**Farming Stats** hover: `Turbo-Wheat VII works as III · needs a Silver medal`. The best medals come from **Unique
Brackets Reached** in Anita's shop, so nothing is said before that menu was open once. Contests read later in **Your
Contests** can only raise a medal.

The same list feeds `garden.contest.medal`: contests with a crop below the chosen medal count as yours, in the reminder
and in the calendar, together with `garden.contest.crops`.

### Before a contest

With a chosen crop (by name or by missing medal), the reminder and the Garden card name what can still be done until the
contest starts, and nothing when all is set (`garden.contest_missing`): a Vacuum Bag at your goal while Phillip's bonus is
not running, and the matching spray when you stand on a plot without it and carry a Sprayonator. Unknown readings stay
silent. The tool has its own warning, pests alive may be wanted, and Zorro's Cape only matters when claiming.

### Not verified yet

- Whether the game counts a medal for Turbo-Crop at the end of a contest or when it is claimed.
- The two lines before a contest, with the spray line of the tab list and the Vacuum Bag.
- Compare menu 506.6 and tab 297 on the Garden with identical gear. Which reflects true fortune? Does the tab include the held tool, Pesthunter bonus or pest penalty?
- Capture the exact tab crop line (` Wheat Fortune: \uE051123`). Only SkyHanni supplied this format.
- Record the source page behind **Click to view!** on a crop.
- Check Farming Stats on the Garden for different lore, disabled lines and crop ordering.
- Check for additional infestation rows past eight pests.
- Record the Crop Upgrades page: its tier lines and whether costs still follow the wiki (5 to 4,000 Brass).
- Compare a reforge and a gem change with the menu total before and after.

### Not in this run

- Reading the unrecorded per-source page.
- Farming for Dummies as its own row: the item prints no bracket for it. Rewriting tool tooltips.
- Separate Dedication, Turbo, Collection Analysis and Green Thumb rows. Anything outside the printed stats stays in Other. Use the community wiki and patch notes over mod constants for future work.

## For developers

- Tab-based features read a widget through `GardenTab.watch` (the widget now, then
  `TabWidgetChanged`) and its `Key: value` lines. Widget names are in the `tab.known_widget` pattern.
- Hypixel puts private-use glyphs in front of some lines (`\ue051 Pumpkin` in the contest widget);
  `GardenTab.name` drops leading symbols.

## Not done yet

- #360 needs the [Garden recording](#not-verified-yet-1) for tool speeds, sprint,
  cap changes, sign prompts, F3 angles and melon/wheat tuning. Future work includes
  two signed decimal lines for Squeaky Mousemat, start waypoints and tuned estimates
  for best crop and milestones.
  Mouse lock and sensitivity changes are outside this display-only guide.

- **Blocks/s (#352)** needs the [lane recording](#blocks-per-second-352-gardenbps)
  with seven crops, a wrong tool and an idle period. Verify predicted hits and IDs,
  Cactus Knife and columns, ghosts, warp gaps, counter yield and timing against a stopwatch.
- **Best crop (#313) needs a live recording.** Verify the assumed Garden XP reward of 10 ×
  the new tier through tier 30 and 300 thereafter. Check that all 13 crops, including
  Moonflower and Wild Rose, award XP. Confirm the #205 tab percentages and menu names and
  `Total:` lore, and compare a saved 30-second rate with sustained farming for each crop.

- **Sprays and repellent (305), observed text.** Record the stripped spray chat with and without an
  amount, active `Spray:` and `Repellent:` tab values, repellent chat and glyph, and Washer line.
  Compare sidebar and chat names for a renamed plot. Check tool variant IDs and durations, material
  item IDs and pest associations, whether Moondew can be sprayed and whether one use covers one plot.

- **Wrong tool (#273), unverified.** Record live farming to check whether
  `ClientPlayerBlockBreakEvents.AFTER` fires for predicted crop breaks, the block IDs
  (especially pumpkin vs carved pumpkin, Wild Rose and Moonflower), generic tool and compacted
  drop IDs, whether `ItemGained` sees drops with sacks enabled, the Farming XP action bar line,
  whether `mined_crops` counts only the tool's own crop and how often the held counter updates.

- Pest finder needs a position recording in several numbered plots to check the grid,
  floor height (currently 66), pest species tags, health text and hit boxes. Recheck
  sidebar xN inside and outside plots and Configure Plots lore after renaming a plot.
  The December 14 menu already shows CLEARED in plot 5's slot. Check how custom names
  appear in the tab list and sidebar. Record Vacuum item IDs and tracker particle type
  (currently a guess of `minecraft:angry_villager`), length and endpoint relative to a pest.
- The contest widget during a contest, Greenhouse solvers and the fortune calculator.
- Record the milestone tab, menu names and lore, tool IDs, counter units and the day/night
  flower switch on Hypixel. Milestone tests use synthetic inputs.

## Text audit (2026-12-17)

The [pattern table](game-state.md#garden-pattern-sources-2026-12-17) lists sources and
capture gaps. Garden reads both capitalizations of Starts in, removes contest rankings
from crop names, handles days in countdowns and treats None as an empty trap list.
Sidebar pest counts are separate from plot names. Configure Plots keeps the full name.

Visitor quotes stop at Missing items! even when partial-delivery instructions follow.
Compact item and currency amounts must resolve to exact positive whole numbers. XP,
powder, Bits and Pelts stay out of the item quote. Check individual missing-item
markers and the ready-to-unlock plot prompt during the Garden playtest.

## Crop Fever and Harvest Feast (farm-events)

Both features default on and only display information. They leave chat, inventories and
clicks alone. Neither sends data or requests a schedule.

**Crop Fever** counts starts, local crop breaks during and outside fever, elapsed fever
time, outside breaks per start, tier counts and drops per fever. Profit uses the Garden
price source when the line arrives, so NPC prices on Ironman by default. Profit per hour uses time since Garden activation.
Unpriced items stay visible without adding coins. A drop without a start still counts
under Unknown. The first break can identify a missing crop.
Three breaks in a row of another crop move the rest of the fever to that crop, so a stray block splits nothing.
With two or more crops, Left Alt lists fevers, breaks and coins **By crop** (`garden.fever_crops`), and
`garden.fever_end` names them in `crops`.

The countdown uses the announced seconds. A cure ends it early. Three seconds of grace
allow a late cure without extending credited time. A missing cure, another start, observed
zero health, leaving or disabling closes the run as a timeout. The card stays for 20 seconds.
Under `garden.crop_fever`, `alert` shows a title at the start, `end_alert` plays a local
sound and `always` keeps the card visible. All three default off.

Widgets can read `garden.fever_active`, `garden.fever_seconds_left`, `garden.fever_count`,
`garden.fever_breaks_avg`, `garden.fever_profit`, `garden.fever_drops` and
`garden.fever_unpriced`. Rules receive `garden.fever_start` (crop), `garden.fever_end`
(crop, seconds, breaks, value, timeout) and `garden.fever_drop` (tier, item, amount, value).

**Harvest Feast** reads Ted's Harvest or Grand Feast menu for four known crop names
without future or out-of-season lore. Open All Crops for per-crop times. The first
upcoming change supplies the current countdown. No timed lore means no countdown.
The card starts hidden: add it in the HUD editor.
Times are saved per profile to the nearest minute. Crops change with the SkyBlock month: if Ted's list names
the next four, the card moves on by itself, else it asks you to look at Ted again.

Before you have seen Ted, the calendar and the mayor say enough: the feast runs in Autumn, or as Grand Feast while
a mayor or minister has that perk (`garden.feast_on`, `garden.feast_grand`). While you farm in it, the card shows the
time to the next change, the crops your own `RARE CROP!` ingredients prove, and **Ask Ted for the crops**. Seasoning
is counted per feast with the next reward step (`garden.feast_seasoning`, trigger `garden.feast_step`).
The steps 5, 25, 75, 150 and 250 come from the community wiki. Nothing is downloaded. The card shows
only while there is something to show.
Under `garden.harvest_feast`, `anywhere` shows the card outside the Garden (default off)
and `rows` shows 1 to 8 upcoming crops (default 4).
Use `garden.feast_crops`, `garden.feast_next` and `garden.feast_outdated` in widgets.
The `garden.feast_read` trigger carries crops.

### Not verified yet

Record fever start (including contests and varying durations), cure and drops for every
tier. CRAZY RARE and PRAY TO RNGESUS have reference names only. Check zero health on
death and the tool's `ultimate_crop_fever` enchantment id. The tracker needs no tool check.
Record both Feast titles including Grand Feast, the four current icons and their lore,
All Crops names, both lore lines and durations over a day. Verify saved labels and
counters after a game restart. The Autumn window, the monthly change, the Grand Feast perk and the Seasoning
steps come from the wiki and are not checked live.

## Crop Fever effects (`garden.fever_fx`)

Off by default. **Needs Crop Fever** (`garden.crop_fever`). Only a new
`garden.fever_start` starts the effects. Turning them on mid-fever or returning
from a warp stays quiet until the next start. The tracker owns the card and alerts.

The accent glow fades over the last ten seconds of the announced time. A six-second
fever starts at 60% of the chosen strength. At zero the glow switches off without
waiting for the late cure. An early cure, zero health, leaving or switching off
either feature also cancels falling crops and withdraws the glow. The renderer
smooths changes over half a second.

| Setting under `garden.fever_fx` | Default | Effect |
| --- | --- | --- |
| `glow` | On | Soft edges beneath the HUD |
| `strength` | 25 | Edge opacity from 5 to 60 percent |
| `crops` | On | For three seconds the current crop falls in the outer fifth on each side. A missing icon uses a glistering melon slice. |
| `amount` | 12 | 4 to 24 items |
| `sound` | `game:minecraft:block.amethyst_block.chime 50%` | One local start sound. A sound library file works too. Use `none` for silence. |

Glow changes apply immediately. Crop and sound settings apply at the next start.
`garden.fever_fx_active` reports a running glow or drift and
`garden.fever_fx_available` reports renderer availability. Both are booleans.
The middle stays clear. Compared with SkyOcean, music, a jackpot sound and
a colour-cycling shader are absent.

### Not verified yet

Check comfort over a full minute, contrast against bright crops, timing against
the real end (only 60 seconds seen), and Hypixel's own particles, titles or sounds.
Check frame cost at large resolutions and whether the default strength, item count
and chime still feel right after several fevers.

## Rare crop drops (garden.rare_crops)

Enabled by default in the Garden. Each RARE CROP line counts once, including donated
items and new names. The old Dicer drop lines no longer exist. We count each tiered
“You dropped” line and its item quantity even outside Crop Fever. The rare crop line can be
hidden with `hide_chat` (off); it still counts.

The card shows session and profile counts for 60 seconds after a drop. Crops rank by
session count, then total, then name. The latest crop shows elapsed minutes and crop
breaks when listed. **Armor drops/h** (`garden.rare_crop_expected`) is what the worn Cropie, Squash, Fermento or
Helianthus pieces should give at your measured run speed; chances in `data/garden/armor_drops.csv` from
SkyHanni-REPO (MIT). Pieces that print their own chance and count (`3/4 pieces`) are believed first, so Fermento
and Helianthus sets count for the crops they really drop. **Avg per** crop divides all tracked crop breaks by the top crop's drop count.
Each profile keeps the last time, break count and longest completed gap for each crop
and tier. Until a profile is known only session counts appear.

The card starts hidden: add it in the HUD editor. Under `garden.rare_crops`, `alert` chooses a small notice and ping for `very` (default),
`all` rare crops or `off`. Turn on `always` to keep the card visible. Set `rows` to
1–8 crops (default 4) and toggle `tiers` for bonus rows (on by default).

- Values under `garden.` include `rare_crop_last`, `rare_crop_session`, `rare_crop_total`,
  `rare_crop_breaks_since`, `rare_crop_minutes_since`, `bonus_drop_session` and
  `bonus_drop_total`. The two since values follow the latest rare crop of any kind.
- `garden.rare_crop` gives item, very, donated, bonus (zero if absent), session, total,
  breaks_since and seconds_since. `garden.bonus_drop` gives tier, item, amount, session,
  total and breaks_since. Counts and gaps refer to that crop or tier. Gaps start at −1.
  With no profile the trigger uses the session count for total.
- Fire `garden.rare_crops_reset` to clear session counts and keep profile history.

### Not verified yet

Record raw colors and spacing with and without the glyph, the donated suffix and
VERY RARE CROP for items besides Burrowing Spores. Confirm whether the bracket number
means Overbloom or Farming Fortune. Check which tools still give tier lines outside
fever, CRAZY RARE and PRAY TO RNGESUS, and saved labels after restarting the game.
There is no current reference for “Dicer dropped” and no pattern for it.

## Voter's Badge progress (garden.mayor_badge)

Serve 1, 3, 5 and 8 different mayor visitors for badges worth +3, +6, +9 and +12 votes.
The offer panel shows whether the mayor is new, how many you have served and the next
target. The Visitor's Logbook lists **Not served** (zero accepted) separately from
**Not seen** (no count yet). At eight, the next target disappears.

The eight are Aatrox, Cole, Diana, Diaz, Finnegan, Foxy, Marina and Paul. If the current
mayor has a confirmed zero, hover their icon in Calendar and Events. Give them a
Bachelor's Rose at the Community Center to invite them. Only the mayor in office can
take the invitation. [Your vote](game/guides/mayors.md) covers the badges and rose.

Progress stays with the profile across warps. A positive offer count or a legendary
acceptance in your Garden confirms service permanently. The Logbook reader also
uses positive counts across pages, pending a recording of a mayor entry. Neither
an unread page nor refusing an offer proves a zero. The feature starts on and works
independently of Visitor log and offer prices.

## Visitor log (garden.visitor_log)

Enabled by default in the Garden. Each server confirmation counts one acceptance, even
without seeing the offer. We save each visitor’s outcomes and last date per profile,
plus the 20 most recent visits. The log records rarity, Brass (Copper), both XP amounts,
Bits, powders, Pelts and known special rewards from the offer. An unread offer still
counts as accepted and unpriced. The feature sends no alerts and takes no actions.

When a name disappears from a present Visitors widget, we wait three seconds for chat
or a return. Without either, an offer open in the preceding 15 seconds suggests a refusal.
Otherwise we record “left”. A missing widget alone does nothing. Leaving the Garden or
switching profiles discards pending visits.

Profit here estimates the value earned on confirmed offers. We use the largest quantity
seen per requested item, the visitor value price setting and prices at acceptance.
Rewards and Brass count at their price, before tax and fees, like the loot of every tracker; only the offer panel judges after them.
An incomplete quote contributes no cost, income or profit. A ~ marks the affected scope.
`garden.visitors_total_profit` remains the visitor value estimate for offers seen this
session, including offers the player never accepted.

The logbook sums entries with both counters across pages opened this visit to the Garden.
Reopening a page updates it. The panel hides the rate until all pages are read.
The panel names up to three visitors with no accepts.
**Reset session** clears what this session counted and keeps the totals and history.

An offer that says **This Visitor has been Charmed!** is remembered per profile. The panel then
counts **Charmed**, and the hover card says so. Turn on `mark_uncharmed` (off by default) to colour
the visitors whose offer has not shown it yet: one you charmed counts from the next offer you open.

### Settings

Under `garden.visitor_log.`, `panel`, `hover` (local history) and `mark_never` (tint)
start on. Enable **Visitor log** in the HUD editor to see session and lifetime accepts,
profit and details. `scope` selects `session` (default) or `total` for profit and Brass.

### Values and triggers

- `garden.visitors_accepted`, `garden.visitors_refused`, `garden.visitors_left` and
  `garden.visitors_profit` are session values. Append `_total` for profile totals.
- `garden.visitors_unpriced` and `garden.visitors_brass` cover the session.
  `garden.visitor_last` is the last settled name.
- `garden.logbook_visited`, `garden.logbook_accepted` and `garden.logbook_never`
  appear only with complete page coverage.
- `garden.visitor_accepted` carries name, rarity, profit, brass and priced. Missing
  prices give zero profit and priced false. `garden.visitor_gone` carries name and
  outcome (`refused` or `left`).

### Not verified yet

Use `/sbu record` for an accepted, a refused, a partly paid and a charmed offer.
Capture confirmation and rewards, any refusal chat, seconds until the name leaves tab,
head lore before and after, and remaining request lore after partial payment. Check
both timing assumptions. Record every logbook page, including never-met visitors and
page buttons. Guest visits are excluded: features about the state of the Garden rest while the sidebar title
says GUEST (`ownOnly`, [game-state.md](game-state.md#private-island-chest-observations)).

### Not in this run

Shopping lists, sack counts and crafting hints belong to other rows. No refusal warning
or block, ItemGuard listener, chat changes, forecasts or SkyHanni statistics import.

## Visitor stock (garden.visitor_stock)

Open your sacks and then each offer. **Stock** shows available/requested after earlier
visitors reserve their share in tab order. If two visitors want four and three of an
item and you have five, the second has one left and **Shopping** lists two. It prices
only missing units using the instant buy or order setting from Visitor value. The list
follows you to the Hub. Click a missing item in **Stock** to send one `/bz <item>`. In the Bazaar's category and
search pages the same list stands beside the menu, with the raw items for crafting, and every row searches
(`bazaar`, on). Profiles that cannot use the Bazaar get no clicks.

Visitors whose offer you have not opened yet are listed with what they may ask for (`guess`, on): **Wheat or
Carrot +1**. The table is `data/garden/visitor_needs.csv`, from SkyHanni-REPO (MIT); a visitor asks for one of these
each time, so amounts stay unknown until you open the offer.

A missing sack entry means unknown. The estimate then uses inventory alone. A tilde
marks uncertain counts. Old or estimated sacks cannot trigger a covered alert unless
inventory alone suffices. Reopen a partly delivered offer to replace the old request.
Unread visitors and missing prices make the total incomplete (`~`). A visitor disappears
when their name leaves the queue. Losing the widget on island change preserves the
last queue. A profile change clears the list.

**Craft** means you can make the missing item from inventory and fresh, exact sack
counts. Finished requests get first claim on stock. Then each visitor in queue order
reserves ingredients, using intermediate crops before raw crops. With 159 Enchanted
Wheat you need another 160 Wheat for one Enchanted Hay Bale. The blue chip gives
the output needed and total ingredient units to buy. **Missing for crafting** combines those
purchases with items cheaper to buy directly. Use it as an alternative to the finished
shopping list. Savings compare known out-of-pocket costs only. The bundled NEU
catalogue works without REI or JEI.

Visitor stock and **Farm it yourself** check this profile's collection and Slayer
requirements at every crafting step, even with the recipe book off. A collection
tier or its co-op amount is enough. A complete category page counts a missing
collection as unstarted. Unread requirements leave plans unchanged.

If a recipe is locked, the offer shows a hint such as **Needs Wheat XI**.
Buy the finished item or just the locked part of an open recipe. Parts you
already own still count. On Ironman, Stranded and Bingo, a blocked craft
has no ingredient list or cost and leaves its crops for the next visitor.
Farming time requires an open route all the way down to crops.

### Settings

Under `garden.visitor_stock.`, `panel`, `hud`, `cost`, `count_inventory` and
`covered_alert` start on. `sound` starts off. Set `where` to `garden`, `garden_hub`
(default) or `everywhere`. `rows` defaults to 6 (1–12), `stale_hours` to 24 (1–720).
Use `skip` for comma-separated visitor names to exclude from stock and cost.
`craft` starts on. `craft_depth` limits nested recipes to 6 levels by default (1–10).

### Values and triggers

`garden.visitor_stock_missing` counts kinds, `garden.visitor_stock_items` counts units
and `garden.visitor_stock_cost` appears only for complete totals. `garden.visitors_covered`
and `garden.visitor_stock_unread` count visitors. `garden.visitor_stock_text` lists
purchases and `garden.visitor_stock_next` names the first item.

`garden.visitor_stock_craftable` counts visitors whose remaining requests can all
be crafted now. `garden.visitor_stock_craft_cost` gives the known combined purchase
cost when crafting, including zero for full stock. `garden.visitor_stock_raw_text`
lists the combined purchases when needed. `garden.visitor_craftable` carries `name`
when stock makes a visitor craftable in the Garden. The first inventory and sack
readings after an island change set baselines silently.

Triggers include `garden.visitor_covered` (`name`), `garden.visitors_all_covered` (no fields)
and `garden.visitor_stock_changed` (`missing`, `items`, `cost` or -1).

### Not verified yet

Record a single unit without an amount, remaining lore after partial delivery, any
refusal chat and the delay before accepted visitors leave tab. Compare offer and sack
ids against Bazaar names for Enchanted Hay Bale, Mutant Nether Wart and compacted crops.

## Mantid and quiet tools

Both features start off. Turn on `garden.mantid` and wear any one piece with the Mantid reforge.
Each pest kill adds one estimated stack. The same ledger as Pest Profit groups distinct rewards from
one pest even if Pest Profit is off. Removing the piece keeps existing stacks. A warp or profile
change clears them. We assume the newest 20 kills each last ten minutes, pending live confirmation.

Open the Garden card details for **Mantid 14/20 · 5 end in 0:42**. The timer points to the first
expiry. Its group includes stacks ending up to `group_seconds` later (10 by default, 1–60).
The row disappears at zero. With `alert` on, a small line warns once in five minutes if at least
`alert_stacks` (default 5) expire within the next 30 seconds, regardless of display grouping.
You must still wear Mantid and have broken a crop in the last minute. The optional ping starts off.
This estimate is separate from Phillip’s vacuum hand-in bonus.

Turn on `garden.quiet` to mute both tool sounds locally in the Garden. Set either to Keep to
hear it normally. Vacuum shots are filtered only while holding a vacuum and for one second after
putting it away. Thin allows the first shot and one every three seconds. Hoe level up targets
only the matching portal pitch. Both sound signatures still need a live check. Use the optional
**Mantid and tool sounds** Garden playtest step.

## Farming tool level (`garden.tool_level`)

Add **Tool level** in `/sbu hud` (it starts hidden). While you hold a levelled farming tool it shows the level, the time to the
next one, the XP into this level and a bar. The time comes from this tool's own gains over the last minute: it needs
20 seconds of farming, and goes away after a 10 second pause, a tool swap or a level-up.

A tool that has the XP for its next level but did not level is **stuck**. The card then says what it needs: a better version
of the tool below level 40, an Overclocker 3000 from 40 on, with its price (not on profiles that cannot trade). One small
line says so when it happens while you farm, two seconds after the level is full. A tool that was already stuck when you took it
in hand, landed or changed profile is no news. Under `garden.tool_level`, `alert` starts on and `sound` off.

At level 50 the XP leads to a Tool Exp Capsule, 200,000 each. **Capsules seen** counts drops per tool and profile from when
the mod first saw one; earlier ones are unknown until you type
`/sbu capsules 40` with the tool in hand. The capsule line in chat names the tool's level (`chat`, on). A line that comes just after a swap still counts for the tool before.

- **Item data:** `levelable_lvl` and `levelable_exp` (XP within the level) of the held item, the fields SkyHanni reads. No tooltip text.
- **XP table:** `data/garden/tool_levels.csv`, from SkyHanni-REPO `constants/Garden.json` (MIT, commit in the file).
- **Chat:** `chat.garden.tool_capsule`. [Values and triggers](customization.md#garden-tool-values).

**Not verified yet:** that `levelable_exp` restarts at each level, what it does at level 50 and while stuck (above 200,000 at level
50 we show no time), that every overclock is asked for from exactly level 40, the capsule line live, and where the Overclocker
is sold (we ask the Bazaar, then the lowest BIN).

## Vacuum bag (garden.vacuum)

The Vacuum card pairs your vacuum's lore with the Pests widget's Bonus line.
Bag shows progress toward 40 pests by default. At the goal it shows the count.
Phillip's bonus counts up to 40 pests at 5 Farming Fortune each (+200).
That limit applies only to the bonus. Storage has no known limit, and lore
examples reach 2,161 pests. `items.slot_text` already supplies the slot number.

Before the first inventory update only the held item is known. A readable held
vacuum wins, then the previous vacuum by UUID or item ID, then the largest
reading. Counts are never added. Missing lore gives no reading. We cannot
inspect backpacks or the Ender Chest, and inventory updates pause while a
screen is open. The last count stays visible with “Vacuum not in inventory”
when a snapshot has no vacuum. Changing profile or leaving the Garden resets it.

The card shows the tab's own time, with a warning in the last two minutes.
Only an explicit inactive bonus shows the potential hand-in and allows Ready.
A falling count alone could mean a shop purchase.

### Settings

Under `garden.vacuum`, `enabled`, `hud` and `alert` default on. The meter and
notice share `goal` (1–40, default 40). The notice uses a quiet line.
Turn on `sound` to add a ping. Settings take effect immediately.

When Phillip's bonus ends and pests wait in the vacuum, one line says how many. With enough for the goal
the ready notice says it instead. Both belong to `alert`.

### Values and triggers

- `garden.vacuum_pests` and `garden.vacuum_hand_in` give count and potential
  fortune. `garden.vacuum_ready` needs both a known bag and a known bonus.
- `garden.pest_bonus` gives current fortune (0 when inactive).
  `garden.pest_bonus_seconds` exists only during a bonus. Unknown values are absent.
- `garden.vacuum_ready` fires with `pests` and `fortune` once at or above goal
  while inactive, even with alerts off. It waits five seconds on arrival.
  A running bonus or a count below goal arms it again.
- Direct changes between known states fire `garden.pest_bonus_started`
  (`fortune`, `seconds`) and `garden.pest_bonus_ended` (`pests`, −1 if unknown).

### Not verified yet

Use `/sbu record` to capture lore at 0, 1 and over 40 pests, the glyph, and
whether a kill updates held lore immediately. Check whether zero has a line
and whether two vacuums in one inventory share a bag. Record a hand-in above
40, the number taken, chat, the new Bonus line and icon, then expiry.
The fortune calculation comes from [game notes](game/farming-garden.md) pending confirmation.

### Not in this run

No extra slot overlay, warps, pest-count fortune penalty or kill counting. The button to call Phillip is
below the [plot map](#plot-map-376-gardenplot_map), coins per pest are in [Garden shops](#garden-shops-gardenshops).

## Mutation recipes (`garden.mutations`)

Point at a Greenhouse mutation in your sack, the Bazaar or your inventory and the tooltip says what it grows next to: `Grows next to 6 Coalroot,
2 Thornshade`. The line is green when you own enough of every mutation it needs, in sacks and inventory together. Shift adds your
stock, the ground, the chance a cycle, the stages and what the plant is used for. Icons in the Greenhouse's own guide get the recipe too,
unless they already say how the plant grows (`Growth Surface:`). On by default in the Garden; `garden.mutations.tooltip` turns the lines off.

`/sbu mutation <name>` prints the same in one chat line (`chlor` is enough), and `/sbu mutation` lists what your own mutations are enough for.

**Slots, not plants.** `6 Snoozling slots` are two plants, since a 3x3 plant can fill three of the slots around it. Plants are not used up, so
nothing is multiplied down to base crops, and base crops are never counted. Four mutations have a way of their own instead of plants
(Lonelily, Shellfruit, Godseed, Jerryflower).

**Data.** `data/garden/mutations.csv`, 40 mutations from [SkyShards-Greenhouse](https://github.com/Campionnn/SkyShards-Greenhouse), commit 8b0535c1, MIT,
Copyright (c) 2026 Campion (`mutations.LICENSE.txt`), built by `tools/garden/build_mutations.py`. It agrees with the [Greenhouse guide](game/guides/greenhouse.md),
except the chance of Ashwreath and Lonelily, where the guide's 15% and 6% stand.

**Not verified yet.** No recipe was grown by us, and whether the guide's icons show their own recipe is not known.

## Garden Chip prices (`garden.chips`)

Beside **Manage Chips** (`/chips`) a card lists what each chip needs next, cheapest level first and green when your Sowdust is enough. A chip at its
cap (level 10 or 15) needs copies of itself: the card says how many and what they cost on the Bazaar. Point at a chip for what is missing, how
long that takes at your [Sowdust pace](#farming-alerts-gardenpest_cooldown-gardenmilestone_alert-gardensowdust-gardenseason_perk), what SkyMart (Brass) or Anita (Gold medals) ask instead, and the Sowdust from this cap to the next.
On Ironman the Bazaar price is left out. Nothing shows outside this menu.

**Where the numbers come from.** The price of a level is read from the chip's own lore, never guessed: without a price there the chip has no level
row. We have no table of all levels, since every list we found is under a licence we may not use. Copies come from `Redeem 3 more Cropshot Chips to
upgrade this chip to EPIC!`; without that line the whole step (4, then 16) is shown as "up to". Shop prices and the 8M and 11.75M between caps are
from the [Greenhouse guide](game/guides/greenhouse.md#garden-chips-and-sowdust).

Settings: `garden.chips.panel` and `garden.chips.hover`, both on. Values while the menu is open: `garden.chip_next` (name) and `garden.chip_next_cost`.

**Not verified yet.** No recording shows the inside of Manage Chips. The title and the level line are from Skyblocker, the Redeem line and the shape
`100,000 Sowdust` from game text captured by SkyBlockZH. That a chip shows its next price in this shape is assumed. Record the menu with a chip below, at and
above a cap.

## Garden level and Stereo Harmony

**Garden level** (`garden.level`) adds one line to Garden details. The Desk, Farming Skill,
Garden Levels and SkyBlock Menu can supply the baseline. The level icon starts with
“Earn Garden experience by” and can move slots. Its tooltip shows exact XP left and
positive session gains. Until we have a total, Tab can supply a temporary level.
The first icon and later corrections never count as gains. Each whole Garden Experience
reward line counts once, independently of the visitor offer log.

The [Garden levels table](game/guides/garden.md) ends at XV (60,120 XP). The tracker
stores a versioned total per profile. We treat the max bar as total XP, so 62,438
shows 2,318 past max. A smaller number than 60,120 at max or a conflicting progress
target leaves only the menu reading on screen and goes into the debug report.
There are no extra levels, level messages or alerts.

**Stereo Harmony** (`garden.stereo`) adds the same disc and pest to Garden details
and the Vacuum card. It checks the held vacuum, then other vacuums with a Now Playing
line, then Stereo Harmony slot 4. Changing the disc in the open menu supersedes old
vacuum readings. None means playback stopped. A new name stays visible without a
guessed pest. The spray goal selects the suggested disc. Farming uses the current
crop or the first upcoming contest crop, contest uses that first crop, and a specific
crop or pest works too. A mismatch names the suggested disc in the warning colour.

In Stereo Harmony, amber marks playback and green marks the goal. A small crop picture
leaves the original disc visible. Nothing clicks or sends a command. The 13 IDs are
checked against pest drops in the item source table.

**Live check pending.** Open the Desk, serve a visitor, compare chat and the new
total, then change discs. Check both visitor and crop milestone wording, the meaning
of max XP, whose level Tab shows on a visit, menu slots and lore, and how soon the
held vacuum updates. The optional Garden playtest step covers this route.

## Contest rewards (garden.contest_rewards)

After one complete visit, `garden.contest_won_diamond`, `garden.contest_won_platinum`
and `garden.contest_won_gold` count claimed brackets across crops. Zero is a known count.
Claimable contests stay excluded until claimed.

Open **Your Contests** at Jacob to see waiting rewards and your best score, best bracket
and contest count for each crop. The newest crop comes first. Green slots are claimable.
Letters show brackets, a plus behind it a contest under Finnegan (`G+`), and a dash a score without a bracket. Hover for the local
start time, score, best and gap to the next bracket when the lore gives both numbers.

The count is as of your last look at the list, adjusted for claims seen in chat.
Read every page in one opening for a complete count. Until then, other pages may still
reflect an earlier visit. The Garden and Hub HUD shows only waiting or likely rewards.
Details show the age after six hours. Waiting medals are an estimate from the
[wiki bracket table](game/farming-garden.md). Bronze, Silver and Gold each pay one
of their tier. Platinum adds Bronze to Gold and Diamond adds Silver to Gold.

**Probably** means the active crop matched a listed contest crop for at least 60
one-second samples during a contest. This cannot tell whether you harvested the
100 crops required. The guess stays separate and clears on the next list reading.
History and guesses persist per profile. The newest 600 contests keep their details,
including thresholds. Older results contribute to crop totals and bests. Claims
add to session and saved counters even if the contest was never opened.

### Settings

A new personal best says in one line how much Fortune it added (`best_gain`): the perk grows with the score, so
that is worked out from Jacob's own three lines. At the cap of 100 it says nothing.

All switches under `garden.contest_rewards` default on. `enabled` controls the feature,
`panel` and `hover` control the two menu cards, `tint` and `slot_text` control slot marks
and `guess` controls likely participation. `rows` shows 5 crops by default (1 to 13).

### Values and triggers

Under `garden.contest_`, `unclaimed`, `unclaimed_brackets`, `waiting_gold`, `waiting_silver`
and `waiting_bronze` describe the list. `likely_new` counts guesses. `history_count` includes
older results and `last` describes the latest one. `claimed_tickets` counts Jacob's Tickets,
`claimed_medals` sums the three tiers and `claimed_bits` counts Bits on this profile.
`rewards_card` feeds the HUD. Zero and unknown values are absent.

- `garden.contest_rewards_waiting` fires on an increase (`count`, `brackets`, `gold`, `silver`, `bronze`).
- `garden.contest_claimed` fires once per block (`contests`, `tickets`, `carnival`, `gold`, `silver`, `bronze`, `bits`, `books`).
- `garden.contest_personal_best` joins Jacob's three lines within three seconds (`crop`, `score`, `previous`, `fortune`).
- `garden.contest_likely` fires when a guess is added (`crop`).

### Not verified yet

Use the optional **Contest rewards** playtest to record both title forms, icon dates,
crop, placement, score, Top % thresholds, stripped icon spacing, claim line position
and a score without a bracket. The score and threshold examples are constructed.
Check list retention, expiry, the main button's participation and medal counts, bulk
button lore, Finnegan wording, contest sidebar and start and end chat. Record single
and bulk claims, including any different single message, spacing, order, whether Bits
always end the block and whether payouts match estimates. Check Jacob's three lines
and fortune glyph, `garden.crop` against the tab crops, and both cards beside the tooltip.

### Not in this run

`garden.shops` owns balances and Anita. See [Contest medal pace](#contest-medal-pace-gardencontest_medals)
for thresholds and time needed. No chat changes, Finnegan mark, speed summary, calendar
or sidebar changes, website, click, claim, warp, key, command, input field, sign, title,
sound or API addition.

## Contest medal pace (`garden.contest_medals`)

Open **Your Contests** at Jacob to learn thresholds for this profile. In a live Garden
contest, the card appears once you participate and have history for that crop. It shows
time left, placement and the crops per minute still needed. Hold details for the count,
projected finish, higher brackets, sample size and newest date. The sidebar bracket
takes priority, then the tab's Top %, then an estimate from your count. A ≈ marks
estimates. Each live crossing can give one small line. Arrival and server changes
silently establish the starting point. The card clears when the contest ends.

Each crop keeps the newest 20 dated contests across restarts. Each bracket uses the
median of up to `history` recent results. **Safe** is the highest of the latest five.
The mayor or minister's GOATed perk selects Gold Top 20% history, otherwise Top 10%.
While election data is missing the newest result decides. Fewer than three matching
contests uses both groups and shows **other crops too**. See the [bracket table](game/guides/jacobs-contests.md).

Pace uses up to 60 seconds of counts, starting after 10 seconds. After 20 seconds
without a rise the projection stops adding crops until farming resumes. Without a
count, a matching tool's hourly rate supplies pace. **Medal targets** in Your Contests
shows up to five crops, newest first. A saved pace adds time to the target or the
speed multiplier needed for a 20-minute contest. When [Farming Fortune](#farming-fortune-gardenfortune) knows
the crop, the **fortune missing** stands there instead (`+538 fortune`), and in the live card's details. It is your own
pace scaled by 100 + fortune, so it needs no assumed speed or base drops. A crop without pace shows only the score.

**At the end** one chat line sums up a contest you farmed for at least 30 seconds: crops, the last bracket
the sidebar showed and blocks per second over the seconds you broke crops (`result`, on). It survives a warp
and stays silent when you come back later than a minute after the end. The final bracket can still slip
after that. Trigger `garden.contest_over` (`crop`, `collected`, `bracket`, `blocks_per_second`).

Settings under `garden.contest_medals` are `enabled`, `card`, `panel`, `reached_line`
(all on), `history` (10, range 3–20) and `target` (any bracket or the default `next`).
Next means one above the projection on the HUD and one above your best saved placement
in the menu. A Diamond projection shows **Top bracket**.
While Contest rewards is enabled, its panel switch also hides Medal targets. With
Contest rewards disabled, the medal panel has its own independent switch.

Values under `garden.contest_now_` are `crop`, `seconds_left`, `collected`, `placement`,
`top_percent`, `pace`, `projected`, `projected_bracket`, `target`, `target_score`,
`to_target`, `need_per_min`, `fortune_missing` and `card`. The `garden.contest_bracket_reached` trigger
carries `crop`, `bracket`, `collected`, `threshold` and `estimated`.

The calendar gates sidebar and tab parsing. Only the Jacob widget and up to three
lines under the exact sidebar heading are read. Menu contents are parsed on change.
Estimates are cached per crop. Saved rates update at most once a minute per crop.
The card reads changed values and works with everyday timers and Contest rewards off.

### Not verified yet

Record the sidebar crop glyph, cleaned spacing, timer, optional colon in Collected
and whether GOLD with a count appears and whose score it gives. Record the tab Top %
and its crop, and the threshold lore including `GOLD (Top 10%): …` and GOATed percents.
Confirm GOATed Platinum and Diamond cutoffs, tooltip clearance and whether Hub or
Farming Islands participation should count.

### Not in this run

Garden only. Community records need consent and a cached, opt-in core service.
No chat changes, commands, network or input handling.

### Fortune each medal needs

While you farm, the crop's Farming Fortune is saved with each measured pace. A target out of
reach then reads `needs ~515 Fortune (+115)` instead of `needs 1.3x pace`, and hovering a contest
in **Your Contests** lists every medal for its crop. Drops grow with 100 plus the fortune, so
`needed = (100 + fortune) x target / (pace x 20 minutes) - 100`. Missed blocks are in the pace
already, so no table of drops per block is used. The gap is measured from the fortune you farmed
with, never from another reading. It stays an estimate: brackets move, and a different farm or
more breaks changes the pace. Without a saved fortune the old wording stays. The hover belongs to
Contest rewards and follows its hover switch. `garden.contest_medals.fortune` (on) turns this off.

Not verified: whether the tab's fortune, which the pace usually goes with, includes the held tool.

## Contest calendar (`garden.contest_calendar`)

Open a month in the calendar on any island. Its contests are read and kept until they are over,
across warps and restarts. The panel lists the next three with your crops, says when Anita's boost
falls on one, and counts how many of the contests left this year have been read. Days with your
crops are marked. Your crops are the ones in Jacob's contest (`garden.contest.crops`); without a
choice nothing is marked. Nothing is downloaded or shared: a month you did not open is not known.

The clock's own reminder follows these choices. A contest known to be without your crops, from the tab list or the calendar, stays
silent there too, and so does every contest while you are in the Garden with the reminder at 0 minutes. Otherwise the clock still speaks.
A time you added to the clock yourself is always said.

Settings under `garden.contest_calendar` are `panel` and `marks` (on) and `remind` (off). With
`remind` and chosen crops, the reminder of Jacob's contest also comes outside the Garden, with the
same `garden.contest.warn_minutes`. The two never announce one contest twice. The **Contest
calendar** HUD card starts hidden and shows your next contest.

On any island, the reminder can end with `Wheat on Plot 7`. It checks your crops in contest order and
uses the first with a saved farm on the current profile. Pinned starts come first, then the most recent
farm. It skips directions when you're already on that plot, when no crop is selected or when the
reminder has preparation advice. A profile still loading at reminder time gets no directions, and
neither does a player who switched `garden.farm_start` off.

Values: `garden.contest_planned_crops`, `garden.contest_planned_in` (seconds, whole minutes),
`garden.contest_planned_boosted` and `garden.contest_known`. The reminder fires `garden.contest_soon`.

The lore is from the recording of 2026-12-14 (Winter, Year 531). Menu lore arrives without
resource pack icons, so the crop without a circle is the boosted one. Not verified: other months.

## Zorro's Cape (`garden.contest_cape`)

Zorro's Cape can add a medal, decided when you claim. While a contest with a medal waits in
**Your Contests** and the cape is not on, a small panel says so and the claim buttons get a `!`.
It is quiet for players who were never seen with the cape, when nothing waiting has a medal, and
when the cloak slot is not known. The cape counts as yours for 90 days after it was last worn,
carried or seen in storage. `garden.contest_cape.stop` (on) also asks at the first click on a
claim. Clicking again within three seconds claims without the cape, and it does not ask again until you reopen the menu.

Not verified: the `Bulk Claim` button beside a waiting contest, and the cloak read after a swap.

## Farming Fortune at Anita (`garden.anita_plan`)

Hover **Extra Farming Fortune** at Anita for what all remaining tiers take: Gold medals (and how
many you have), Jacob's Tickets, their price, and about how many contests that is at the medals of
your last 20 contests (at least five read). Tier prices are from the wiki
([guide](game/guides/jacobs-contests.md)). When the shown medal price differs from that table, or
all tiers are bought, there is no card. A lower ticket price than the table's is applied to the
later tiers too. Ironman, Stranded and Bingo show no coins. The rate is
`garden.contest_gold_per_contest`, with 2 Bronze as a Silver and 4 Silver as a Gold.

Not verified: tiers other than the fourth, and the wording before the first one.

## Composter upgrades (garden.composter_upgrade)

Open **Composter Upgrades** to compare all five next tiers. Payback is the time it takes
the extra hourly profit to cover the tier's cost. The fastest gets a green mark. Amber
marks other buttons that say they are ready. Hover for ingredient prices, Brass balance,
profit and full-tank time. Hold Shift for the hourly change in the tooltip.

Ingredients count what your inventory and sacks hold (**40/100**), then what is still to buy, or **You have it
all**. **To level 25** and **All to 25** add up every tier that is left, from `data/garden/composter_costs.csv`
(NotEnoughUpdates-REPO, MIT). When the menu's next price differs from that table the way to the end is left out.

The calculation uses the cheapest matter and fuel, the price choices from Composter cost
(even when that feature is off) and lowest BIN for ingredients without a Bazaar price.
The Compost is worth its price after the Bazaar tax, as in Composter cost. A missing ingredient price blocks the total.
All five levels must be known before ranking. A gain below 0.5 coins/h or a composter
that still loses money earns no payback estimate. The plan follows prices after closing
the menu and saves tiers and costs per identified profile. The optional **Composter
upgrade** HUD card shows the winner and payback, with cost and Brass in details.

### Settings

Under `garden.composter_upgrade` the feature and all display switches start on.
The HUD card starts hidden.

- `refill_hours` ranges from 0 to 168 whole hours. Zero assumes the composter always
  has supplies. With a daily refill (24), only whole cycles that fit in a full tank
  count each day. Speed can mean running dry sooner while a larger tank can earn more.
- `count_brass` includes what the Brass could earn through the best SkyMart exchange.
  With no rate the estimate says “without Brass”. Turn it off to count only item costs.
- `panel`, `hover`, `tooltip`, `slot_text` and `tint` control the two menu cards,
  tooltip line, short payback labels and slot colours independently.

### Values and triggers

The six `garden.composter_upgrade_` values exist only for a winner. They give its
`next` name, target `level`, total `cost` in coins, `brass` needed, `gain` in coins/h
and `payback` in seconds. `garden.composter_upgraded` fires for a one-tier rise within
the same open menu and profile when the previous cost was visible. It carries `name`,
`level`, `cost`, `brass` and `priced`. Missing item prices give zero cost and false.

### Not verified yet

The December 14 recording confirms only the title. Use `/sbu record` with all five
buttons visible. Check Copper or Brass, amount formats, affordable and unaffordable
buttons, missing requirements, tier 25 and a Garden-level lock. Capture the menu
immediately after a purchase. If it reopens, the trigger needs revision. Compare each
tier's effects with tab balances and check both cards fit beside the menu and tooltip.

### Not in this run

No cost ladder or total to the final tier, sack or inventory counts, purchases, Bazaar
searches, alerts, ingredient edits to vanilla lore, taxes, changes to Composter cost or
its panel, changes to `garden.hud`, or Crop and Greenhouse upgrade menus.

## Garden shops (garden.shops)

Open Anita anywhere, or SkyMart and Pesthunter's Wares in the Garden. The Resale
card covers individual profits, slots and tooltips. Garden shops compares what
each Brass, Gold medal, Silver medal, Bronze medal or pest buys across remembered
pages. A visitor offer or category picker leaves the saved trades alone.

Each rate takes what selling the stack pays after Bazaar tax
(`items.sell_method.tax_percent`) or auction fees, like Resale, subtracts coins and materials and divides
by the currency cost. Only positive rates can win. Missing material prices name the
item. Unpriced rewards count as not sellable, malformed costs as not readable. A missing
click line does not exclude a trade. The quantity or shortage checks only the
named currency. It cannot check stock, unlocks or whether you have the extras.

Wallet worth multiplies each known balance by its best rate, assuming the trade
can be repeated and sold at today's price. This includes fractional spending power.
The total excludes currencies missing a balance or a winning rate. Brass follows
the sidebar, pests follow the vacuum or Phillip's bag line, and medal totals from
the sidebar or menu lore persist per profile. Open each page to refresh it.
The book holds 12 pages of up to 60 trades each. Old pages still count.

During a Grand Feast the baker's shop in the Hub gets the same card for **Kernels**. No reference has
its title, so it is recognised by prices in Kernels. The balance comes from `Your Kernels` in a
menu and goes up with Ted's thanks in chat (`garden.kernels`). The Garden's shops do not list it.

### Settings

The feature starts on. Under `garden.shops`, `panel` and `others` (what other currencies buy best, once their shop was read) start on,
`rows` defaults to 5 (1–12) and `stale_days` to 14 (1–90). `price` defaults to
`auto` for Bazaar instant sell, the lower of lowest BIN and its one-day median, or
NPC. `offer` prefers Bazaar buy prices and the median for rewards. Materials count
at their full price. `npc` counts what an NPC pays for the reward. Ironman, Stranded and Bingo use NPC prices either way.
Hover a trade for its breakdown: sale value, each material, what is left and, for Gold and Silver, coins per
Bronze (a Silver is 2, a Gold 8).
The optional Garden shops HUD starts hidden and activates with a wallet value.

### Values and triggers

Under `garden.shop_`, each of `brass`, `gold`, `silver`, `bronze` and `pest`
has a `_rate` and `_best` name. Totals are `brass_value`, `medal_value`,
`pest_value` and `wallet_value`. Medal counts are `garden.medals_gold`,
`garden.medals_silver` and `garden.medals_bronze`. Only `garden.shop_open`
and `garden.shop_affordable` (profitable trades within budget) clear on close.
`garden.shop_read` fires once per priced opening with `shop`, `currency`, `best`,
`rate`, `affordable` and `trades`. A different winner fires
`garden.shop_best_changed` with `currency`, `item`, `rate` and `previous`.

### Not verified yet

Record the Grand Bakery: its title and a cost line in Kernels (ours is built from SkyHanni's currency form).
Record all three titles, SkyMart page names, Brass or Copper, each Cost header
and blank line, medal plurals and spacing before xN. Capture click lines and
replacements for unaffordable, locked, owned or stock-limited entries, amounts
in display names, coin-only entries and Phillip's pet. Check contest sidebar
totals against Jacob's menu, Anita's possible medal exchanges and whether both
cards fit beside the menu with a tooltip open.

### Not in this run

No changes to `skymart.csv`, `garden.coins_per_brass`, VisitorQuote or
ComposterPayback. Resale owns slot text and hover details.
No medal conversion, unclaimed contest rewards
(`farm-contest-rewards`), other Hub shops, clicks, purchases, warps or API changes.

## Farming weight (garden.weight)

Open Collections › Farming Collections to start. Inputs are read on any island. The card
starts hidden. Added in the HUD editor, it appears in the Garden once a crop is available. Hold the details key for crops ranked by
weight, bonus parts, excluded pest drops, input amounts, states and ages, missing steps
and the seven latest daily closes. An ≈ marks a partial or approximate result. There are
no alerts, API keys, requests or simulated clicks.

### Where the numbers come from

- Farming Collections and slot 4 of a crop collection page supply totals by SkyBlock id.
  Seeds, animal products and other ids are ignored. In own mode the category progress
  counter takes priority for unfinished crops. For a shared total, the local party name
  selects the contribution. Abbreviations are approximate. If all other contributions
  are zero, the exact total wins. An unidentified share is missing.
- Your Skills supplies Farming level. The action bar's next XP requirement identifies
  the current level from the standard curve (4.3M means 50, 7M means 59). Percentages
  are ignored. A zero requirement needs at least 111,672,425 accumulated XP for level 60.
- Anita's shop supplies Extra Farming Fortune divided by the per-tier gain.
  A remainder marks an estimate. A missing current amount leaves the old reading intact.
- Jacob › Your Contests supplies claimed medals via Contest rewards once every page has
  been seen. Crafted Minions pages merge by name. Seen tier XII crafts count immediately,
  with missing minions known as zero after one full visit.
- Bestiary › The Garden supplies kills for each of nine pests with nonzero deductions.
  Missing kills can make weight slightly high.
- A held farming tool's Cultivating counter, or its mined crops fallback, adds pending
  collection gains. Sunflower switches to Moonflower from 18:00 to 06:00 SkyBlock time.
  A restart, warp, tool or counter switch establishes a fresh baseline. The next menu
  reading replaces pending gains. Mooshroom Cow mushrooms wait for a collection refresh.

### Calculation

Game constants from [EliteFarmers/FarmingWeight](https://github.com/EliteFarmers/FarmingWeight)
(MIT), `src/constants/weight.ts` and `pests.ts`, with arithmetic from `src/weight/weightcalc.ts`
and `src/util/pests.ts` (2026-12-22). The bundled table is `data/garden/farming_weight.csv`.
No Elite API data is used.

| Crop | Collection id | Crops per weight | Pest |
| --- | --- | ---: | --- |
| Cactus | `CACTUS` | 178730.65 | Mite |
| Carrot | `CARROT_ITEM` | 300000 | Cricket |
| Cocoa Beans | `INK_SACK:3` | 276733.75 | Moth |
| Melon | `MELON` | 488435.88 | Earthworm |
| Mushroom | `MUSHROOM_COLLECTION` | 90944.27 | Slug |
| Nether Wart | `NETHER_STALK` | 248606.81 | Beetle |
| Potato | `POTATO_ITEM` | 298328.17 | Locust |
| Pumpkin | `PUMPKIN` | 99236.12 | Rat |
| Sugar Cane | `SUGAR_CANE` | 198885.45 | Mosquito |
| Wheat | `WHEAT` | 100000 | Fly |
| Sunflower | `DOUBLE_PLANT` | 200000 | Dragonfly |
| Moonflower | `MOONFLOWER` | 200000 | Firefly |
| Wild Rose | `WILD_ROSE` | 200000 | Praying Mantis |

| Pest | r50 | r100 | r250 | r500 | r750 | r1000 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Mite | 392.81451 | 669.92375 | 947.033 | 1224.14223 | 1390.40778 | 1556.67335 |
| Cricket | 489.75238 | 902.70476 | 1315.65714 | 1728.60951 | 1976.38094 | 2224.15239 |
| Moth | 298.18964 | 495.41087 | 692.63211 | 889.85334 | 1008.18609 | 1126.51884 |
| Earthworm | 213.57277 | 364.23674 | 514.9007 | 665.56466 | 755.96304 | 846.36143 |
| Slug | 167.24639 | 285.22962 | 403.21285 | 521.19607 | 591.986 | 662.77594 |
| Beetle | 853.9207 | 1428.26244 | 2002.60421 | 2576.94593 | 2921.55098 | 3266.15608 |
| Locust | 593.16202 | 1049.22929 | 1505.29657 | 1961.36382 | 2235.00418 | 2508.64457 |
| Rat | 14.10777 | 24.06004 | 34.0123 | 43.96457 | 49.93593 | 55.90729 |
| Mosquito | 20.58415 | 35.10514 | 49.62613 | 64.14713 | 72.85973 | 81.57232 |
| Fly, Dragonfly, Firefly, Praying Mantis | 0 | 0 | 0 | 0 | 0 | 0 |

Ignore Field Mouse and Lunar Moth. Skip the first 50 kills. Apply the six columns to
the next 50, 200, 300, 450, 550 and all remaining kills past 1,600 respectively.
These widths reproduce the library's subtraction of the previous band size. Using gaps
between column labels would change the result. The 5000 rate never applies. Round each
band's crops up independently, then add them (86 Beetles exclude 30,742 Nether Wart).

Divide each nonnegative remaining collection by its factor. Let T be the sum including
Mushroom and D the Cactus and Sugar Cane subtotal. Replace Mushroom with
`raw mushroom / 90944.27 × (1 − D / (2 × T))`, or zero when T is zero. Slug drops
therefore affect only T. Recompute all crops on each change. Decimal divisions use
DECIMAL64. Round displayed values half up to two places.

| Bonus | Weight |
| --- | ---: |
| Farming 50–59 / 60 | 100 / 250 |
| Anita tier | 2 |
| Each crafted XII | 5 |
| Claimed diamond / platinum / gold | 0.75 / 0.5 / 0.25 |

Count the best 1,000 medals in that order. The twelve minions are Wheat, Carrot, Potato,
Pumpkin, Melon, Mushroom, Cocoa Beans, Cactus, Sugar Cane, Nether Wart, Flower and Sunflower.
Add the bonus to the corrected crop sum.

### Settings and history

Under `garden.weight.`, `card` and `pests` default on. Turning pests off uses plain
collections and removes the bestiary requirement. `collections` defaults to `own` and
can use `profile`. `islands` accepts comma-separated ids and defaults to `garden`.
Leave `costs` empty for bundled constants or enter one CSV id per line, such as
`WHEAT=100000`, `Beetle@50=853.9207` or `diamond=0.75`. An invalid line restores the
bundled table and appears in details. `milestone_step` defaults to 100 (0–1000, zero off).
`history_days` defaults to 30 (7–90).

Each profile keeps inputs and daily closing hundredths. The first score with crops
starts the session and local day. Warps preserve the session. A profile switch starts
a new session. A menu that corrects the score moves both baselines along, so it is neither
a gain nor a milestone. Only live tool gains feed the hourly rate. [Values and triggers](customization.md#farming-weight) expose
the score, subtotals, gains, top crop and missing steps. Milestones and first completion
fire once per profile, with no trigger on baseline.

### Not verified yet

Record the Garden bestiary title, names and kills, solo collection lore, Anita at tier
zero and maximum, numeric Farming levels, level 60 and capped 50, and the max XP bar.
Check whether Jacob lists lifetime contests. The current calculation treats a complete
visit as lifetime coverage. If the menu is recent-only, mark medals approximate.
Compare the same profile with a player-provided Elite reading, allowing for refresh lag.
