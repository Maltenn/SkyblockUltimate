# Mining (milestone 7)

Written 2026-12-14. Code: `features/mining` (module `mining`). Game knowledge: [game/mining.md](game/mining.md).
Issue #151 (part 1), roadmap area 7 (#32).

Nothing here has been seen on the live server yet. The tab widget formats (`Commissions`, `Powders`,
`Forges`, `Pickaxe Ability`) and the ability chat lines come from other mods' tests and the wiki;
the event and rare-moment lines are the wiki's own transcripts. A recording in the Dwarven Mines and
Crystal Hollows (with those tab widgets switched on in `/tab`) will confirm or correct them.

## Features

| Feature | Where | What |
| --- | --- | --- |
| `mining.hud` | Dwarven Mines, Crystal Hollows, mineshafts | One card under the sidebar, cold meter when cold is above zero, then an event about to start (`Goblin Raid Soon`, amber), then each commission (`Goblin Slayer 64%`, `Done` in green); on the HUD the first two lines. With the details key (Left Alt) and in the editor: the pickaxe ability (`Ready` in green or seconds left), commissions done this session and per hour, each powder with `+46k/h`, the running event (on the sidebar too). Fades 10 s after the last commission, event or cold activity |
| `mining.commissions` | same | Reads the `Commissions` tab widget. Pace per commission from its first reading (shown after 20 s of progress); alert `Goblin Slayer done` the moment one turns DONE. Tracker `commissions` (per profile) |
| `mining.powder` | same | Reads `Powders`. Counts only gains, so spending powder in the Heart of the Mountain does not drop the rate. Tracker `powder` |
| `mining.forge` | every island | Reads `Forges`, counts each slot down between readings, alerts once per process (`Refined Diamond ready`, bell). Slots are saved (`mining.forge.saved`), so timers keep going on other islands and after a restart. Its own card under the Cookie/Bits card, no title, ready slots first; off by default (the alerts cover it), add it in the editor |
| `mining.cold` | Dwarven Mines and mineshafts | Cold meter, measured time to freeze and escalating alerts |
| `mining.ability` | mining islands | `You used your … Pickaxe Ability!` starts the countdown, `… is now available!` ends it and teaches the real cooldown (Sky Mall, fuel tanks and pets included); the `Pickaxe Ability` widget is read too. Short alert when ready |
| `mining.events` | mining islands | `⚑ The … event starts in 20 seconds!` (alert), `… STARTED!` / `… ENDED!`, elapsed time. Rare alerts: Golden/Diamond Goblin, Fallen Star with the place, Powder Ghast with the place, mineshaft portal, Worm/Scatha |

Values (all in `/sbu values`, usable in rules and custom widgets): `mining.commissions`,
`mining.commissions_done`, `mining.commissions_session`, `mining.commissions_per_hour`,
`mining.powder_<mithril|gemstone|glacite>[_session|_per_hour]`, `mining.forge`, `mining.forge_ready`,
`mining.forge_next`, `mining.ability`, `mining.ability_left`, `mining.event`, `mining.event_elapsed`,
`mining.event_soon`. Triggers: `mining.commission_done` (`name`), `mining.forge_ready` (`item`),
`mining.event` (`name`, `state`), `mining.rare` (`what`).

## Glacite cold (#214)

The panel shows `mining.cold` (0–100) above zero. After two increasing readings,
`mining.cold_seconds_left` counts down from the measured rate over the last 30 seconds
(for example, `~1m 40s to freeze`). Cooling clears the estimate, as does a 15-second
stall or passing the projected freeze time without another rise.

Set `mining.cold.thresholds` to comma-separated levels from 1 to 100 (default `50, 75, 90`).
Invalid entries are skipped and an empty result restores the defaults. Each upward crossing
fires `mining.cold_warning` with `level` and `threshold`. Falling below a threshold arms it
again. A jump plays one title and sound for the highest crossing. The final warning uses
a stronger tone and suggests leaving if you're in a mineshaft.

A missing cold line, zero, campfire or freezing chat, entering Dwarven Base Camp or switching
between the two islands clears cold. Returning from positive cold to zero fires
`mining.cold_reset`. For one second after a reset the tracker ignores old sidebar readings.
The [three patterns](game-state.md) need a live Tunnels and mineshaft recording.

## Against the other mods

- **Ahead:** time left per commission from your pace (nobody shows it); Forge timers that survive
  islands and restarts with one alert per process; ability cooldown learned from your own cycle
  instead of a fixed table; powder rate that ignores spending; one card instead of four text
  blocks. Cold warnings escalate and re-arm after cooling. SkyHanni warns once per world,
  Skyblocker shows an overlay and SBO has no equivalent.
- **Behind** (next parts): commission mob highlight and per-area commission waypoints (SkyHanni,
  Skyblocker), HotM perk display and Sky Mall, Crystal Hollows waypoints and crystal status,
  Glacite corpse finder, fossil excavator solver, powder chest tracker, event times
  from a shared source (SkyHanni's mining event API).
