# Milestone 4: the Garden

Built 2026-12-14 from the Garden's tab-list widgets. Their wording was checked against the live recording of
2026-12-14 (`testkit/src/test/resources/recordings/live/`), and `GardenTest` replays it. Display and
alerts only, as Hypixel allows.

## For players (`features/garden`, only in the Garden)

One HUD card, **Garden** (`garden.hud`, move it with `/sbu hud`), with no title and a line per part. On the HUD it shows two
lines: `Pests 4` (amber, only while any are alive) and the crop rate (`Wheat 77k/h`), then `Contest Now` while a Jacob's
contest runs and you farm; a full visitor queue or a stopped composter is a warning and moves up. The rest (visitors, plots or
next pest, coins/h, composter, next contest) shows while the HUD details key (Left Alt) is held and in the editor. Round 4: it is
on screen only while something happens (crops broken in the last 20 s, pests alive) and for 10 s after a new pest or visitor,
and stays while it shows a warning; joining the Garden does not show it (design-language.md 9.11, "Show"). Round 5:
symbols instead of words (a pest symbol before the count, the crop's own item before its rate, a coin before `Profit/h`).
With the chat open, the pointer on the card shows every line, an accent outline, a chevron tab and the price source strip
(`Insta · Order · NPC`); a click cycles the price `Profit/h` counts at (`garden.farming.price_source`: Bazaar insta-sell by
default, Bazaar sell order, NPC; a crop not on the Bazaar falls back to NPC). Client-side only. The lines:

| Feature | Line | Alerts (settings) |
| --- | --- | --- |
| `garden.farming` | `Wheat 77k/h  21.4/s  462k coins/h` while you farm (from the held tool's crop counter over the last 30 s; profit at the chosen price source; gone 20 s after you stop) | none |
| `garden.pests` | `Pests 8  plots 3, 5, 13` (or the cooldown when none are alive) | Title when the count reaches `garden.pests.alert_at` (default 4, 0 = off); chat when a pest trap is full or has no bait (`garden.pests.trap_alerts`) |
| `garden.visitors` | `Visitors 3/5  next 4m 12s` | Title when the queue is full (`garden.visitors.full_alert`); chat per new visitor (`garden.visitors.arrival_alert`, off by default) |
| `garden.composter` | `Composter 2h 5m  matter 12k, fuel 220k` | Title when it stops (`garden.composter.stop_alert`) |
| `garden.contest` | `Contest Mushroom, Carrot, Pumpkin  in 9m` | Title and chat `garden.contest.warn_minutes` (default 2) before a contest with one of your crops (`garden.contest.crops`, such as `Wheat, Carrot`; empty for any) |

Values for your own widgets and rules (`/sbu values`): `garden.pests`, `garden.pest_plots`,
`garden.pest_cooldown`, `garden.spray`, `garden.repellent`, `garden.pest_traps`, `garden.visitors`,
`garden.visitor_names`, `garden.next_visitor`, `garden.organic_matter`, `garden.composter_fuel`,
`garden.composter_time_left`, `garden.stored_compost`, `garden.contest_crops`,
`garden.contest_starts_in` (seconds), `garden.crop`, `garden.crops_per_second` (tenths),
`garden.crops_per_hour`, `garden.coins_per_hour`, `garden.crop_icon`, `garden.price_source`. The platform also publishes
`skyblock.held_item`, the SkyBlock item in your main hand. Triggers: `garden.pests` (`alive`, `plots`),
`garden.visitor_arrived` (`name`), `garden.contest_soon` (`crops`, `minutes`).

## For developers

- Each feature reads one tab widget through `GardenTab.watch` (the widget now, then
  `TabWidgetChanged`) and its `Key: value` lines. Widget names are in the `tab.known_widget` pattern.
- Hypixel puts private-use glyphs in front of some lines (`\ue051 Pumpkin` in the contest widget);
  `GardenTab.name` drops leading symbols.

## Not done yet

- Visitor offers: requirement cost against copper. This needs the visitor menu recorded.
- Pest plot highlight: plot borders need the plot grid (24 plots of 96x96 around the barn) and the
  plot numbering.
- The contest widget during a contest, crop milestones (and a milestone ETA from the rate), the
  Greenhouse, and the fortune calculator. Tool ids and the `mined_crops` counter are unverified.
