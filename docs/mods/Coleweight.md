# Coleweight: source analysis

Studied from shallow clones in `sources/` (git-ignored): `sources/coleweight/` (Ninjune/coleweight,
the original), `sources/coleweight-vinxey/` (the Vinxey/coleweight `Beta` fork that the original's
README now points to) and `sources/coleweight-recreation/` (the Discord bot and web API behind the
mod). Read-only: nothing was built or run. Only ideas are taken from it; every feature we build from
this list is our own implementation in our own code (rule 4 in CLAUDE.md), even though MIT would
allow adapting files. Studied 2026-12-17.

## Identity

| | |
|---|---|
| Name | **Coleweight**, "Mining utilities." (`/cw`, alias `/coleweight`) |
| Version | 1.13.3 in the original; 1.13.6 in the Vinxey fork |
| Loader / MC | ChatTriggers module (Forge 1.8.9); needs Vigilance, Elementa, PogData, axios, requestV2 |
| Language | JavaScript (Rhino), about 90 files |
| License | MIT |
| Authors | Ninjune; feature credits in the code to \_ryt (alloy tracker), Fabi019 (powder tracker), Nwjn (corpse ESP), Soopy (metal detector, coin tracker) |
| Home | github.com/Ninjune/coleweight, chattriggers.com/modules/v/Coleweight, the Mining Cult Discord |
| Last activity | Original archived 2025-04-01 (last commit that day). Fork last commit 2025-05-18. The Discord bot (coleweight-recreation) had a commit on 2026-12-14 |
| Backend | Its own API at ninjune.dev: Coleweight score and leaderboard, rank colours, griefer list, alloy drop feed, shared routes |

## What it is

A mining specialist for the old 1.8.9 game, built around **Coleweight**, a mining "weight" score
(powder and mining collections turned into one number) with a leaderboard and chat ranks served by
the author's bot. Around it sit mining helpers: route waypoints for gemstone and mithril routes,
static location packs, a metal detector solver, powder, coin and scrap trackers, a mining ability
timer and a few off-topic extras (Rift dance, Kuudra alignment, M3 Fire Freeze, treecapitator).
It is dead as a mod: ChatTriggers on 1.8.9 does not run on 26.x, the original is archived, and the
fork stopped in May 2025. Several features already rely on removed things (the Hypixel API key,
deprecated trackers). What still matters is the ideas: mining-specific maths (tick breakpoints,
Efficient Miner heatmap) and how mining players actually use routes.

## Feature list

"In our backlog" is the parity.md row id, or **new**. "Fork" marks features only in the Vinxey fork.

### Mining: HUD and trackers

| Feature | What it does | In our backlog |
|---|---|---|
| Powder tracker | Gemstone and Mithril powder gained, chests per hour, totals and rates | mine-powder |
| Coin tracker | Gemstone money per hour from Pristine procs, Bazaar or forced NPC price, chosen gem tier | mine-gem-profit |
| Mining abilities | Ability cooldown HUD and a title when ready; counts Perfect Fuel Tank and the Sky Mall cooldown buff | mine-ability |
| Sky Mall (fork) | Reads the daily Sky Mall buff from chat and the Sky Mall toggle | mine-sky-mall |
| Commission panel (fork) | Commission progress with per-commission maximums, per-area visibility | mine-commissions |
| Consumables (fork) | Timers for Powder Pumpkin, Fillet O' Fortune, Pristine Potato, Cacao Truffle; title on expiry | hud-effects |
| Scrap tracker | Suspicious Scrap per hour in Glacite Mineshafts; chat line with seconds from entering the shaft to the scrap | new (mine-scrap) |
| Alloy tracker | Time since anyone last found a Divan's Alloy, from drop messages reported to their backend | mine-event-network (idea only) |
| Gemstone mining stats | Profile tooltip shows effective gemstone mining speed and fortune, and the tick you break a chosen block in | new (mine-breakpoints) |
| Powder sum | Total powder spent shown in the HotM menu | mine-hotm-cost |
| Pristine sound | Sound on chosen Pristine proc sizes | chat-rules (a custom rule covers it) |
| Coleweight tracker | Coleweight per hour and time to pass a chosen player (deprecated, used the API) | new (mine-weight), see exclusions |
| Collection tracker | Collection per hour from the Hypixel API (deprecated) | excluded (API key) |
| Mining test, stopwatch, timer | Manual stopwatch and countdown widgets; fork adds a mining-test countdown and personal best | new (hud-timer) |

### Mining: world helpers

| Feature | What it does | In our backlog |
|---|---|---|
| Metal Detector solver | Mines of Divan chest prediction from the action bar distance, title when all four tools are held, mute the detector sound | mine-metal |
| Efficient Miner heatmap | Colours Umber and Tungsten blocks by how many neighbours one break clears (V2 in the fork) | new (mine-efficient-miner) |
| Precision Miner overlay | Highlight for the Precision Mining target | mine-precision |
| Glacite Tunnels gem markers | Fixed gemstone vein locations coloured by gem type | new (mine-tunnel-gems) |
| Naturals | Natural gemstone veins in the Crystal Hollows within a set range | new (mine-hollows-spots) |
| Coords menu | Picture menu of known spots: Spiral, Throne, Yog, Divan, Automatons | new (mine-hollows-spots) |
| Sneaky Creeper markers | Spawn points in the Gunpowder Mines (Deep Caverns) | new (mine-creepers) |
| Lobby marking | Chat line "you've been in this lobby" when sent to a server seen before | qol-server-history |
| Corpse finder | Through-wall boxes on Mineshaft corpses by helmet type | excluded; mine-mineshaft covers discovered corpses |

### Routes and waypoints

| Feature | What it does | In our backlog |
|---|---|---|
| Normal waypoints | Route creation waypoints with box, distance, horizontal distance, etherwarp line | nav-waypoints, nav-style |
| Ordered waypoints | Load a route, advance at a set distance, skip N, previous/current/next colours, trace line, setup mode that shows where you will look after an etherwarp | nav-ordered |
| Route import | Copy routes from their online library into Skytils format | nav-import |
| Route optimiser | Nearest-neighbour reorder of a vein route, weighting height | new (nav-route-tools) |
| Structure check route | Builds a structure-check route from the route on the clipboard | new (nav-route-tools) |
| Draw line | A guide line to typed coordinates | new (nav-line) |
| Calculators | `/cw calc`: HotM perk cost between levels, powder into speed levels, tick for a mining speed and block | mine-hotm-cost; tick part in mine-breakpoints |

### Other areas

| Feature | What it does | In our backlog |
|---|---|---|
| Rift dance helper | Next move with timing, block marker and streak; replaces the normal title | rift-dance |
| Cells Alignment tracker | Remaining Gyrokinetic alignment time for you and each player who aligned you | new (kuudra-alignment) |
| M3 Fire Freeze timer | Countdown after the Professor's line, so the freeze lands on time | combat-fire-freeze |
| Treecapitator timer | Cooldown next to the crosshair, with Monkey pet reduction | item-cooldown, hud-cooldowns |
| Supercraft amount | Maximum craftable count added to the Supercraft button | new (item-supercraft-max) |
| Hide Sludges | Hides slimes and Sludge stands once 50 or more crowd the Crystal Hollows | new (perf-sludge) |
| Streamer mode | Hide tab list, F3 and boss bar, scramble the lobby id on the sidebar, unload routes on death | new (qol-streamer) |
| Hide items | Hides held and menu items (for recordings) | not taken: niche |
| Rank chat, rank colours, leaderboard, `/cw find` | Coleweight rank after names in chat, from their backend | mine-weight (later, with our backend) |

## Excluded (Hypixel rules)

| Feature | Why |
|---|---|
| Auto-renew Crystal Hollows Pass | Sends a purchase command when a chat line appears: a command caused by a game event, not a key press (hypixel-rules.md §2). A reminder with a one-key command would be fine |
| HotM ability quickswitch | Redirects clicks in the HotM menu to rotate abilities: automatic menu interaction (2021 admin post) |
| Party transfer on `!ptme` | Runs `/p transfer` when a party member types a word: a command sent on someone else's chat |
| Corpse finder (ESP) | Draws hidden entities through walls; the author marks it "use at your own risk". Our mine-mineshaft marks only corpses the player has seen |
| Pest finder (ESP) | Through-wall boxes on pests; farm-pest-waypoints already gives plot-level guidance |
| Griefer tracker | Checks every lobby against a list of named players from their backend: tracking specific players (API policy) and a harassment risk |
| Collection tracker, Coleweight tracker, `/cw setkey`, `/cw fetchdiscord` | Need the player's Hypixel API key (or keyed lookups of other players), which our policy forbids |
| Jungle Temple "armadillo clip" waypoints | Positions for clipping through walls: bug abuse |

Dead or outdated, not taken: the deprecated gemstone `$/hr` command (replaced by the coin tracker),
the API-key auto-capture from chat (Hypixel no longer issues keys that way) and limiting imports to
Skytils alone. We import and export Skytils because Skyblocker and SkyHanni still read that format.

## What the Discord bot implies

coleweight-recreation is a Discord bot plus a small web API: Coleweight lookups and leaderboards
(computed server-side from keyed Hypixel API calls), guild Coleweight, a shared route library
(`addroute`/`removeroute`), alloy drop reports, rank colours and the griefer list. For a client mod
this means three ideas: a mining weight score with a leaderboard (needs our backend and must be
computed from what the client itself sees, not from keyed API calls), a curated route library that
`nav-import` could read, and a shared rare-drop feed (fits `mine-event-network`). The griefer list
stays out.

## What we take from it

- **Tick breakpoints (mine-breakpoints).** Coleweight hides this in a profile tooltip and a chat
  calculator. Ours: a small line on the mining panel for the block under the crosshair, "4 ticks,
  +120 speed for 3", from the speed the client already reads, with gem type and Professional handled.
- **Efficient Miner heatmap (mine-efficient-miner).** Ours colours only blocks in view, uses the
  design-system tones instead of eight raw colours, and caches per chunk so it costs nothing when
  standing still.
- **Ordered routes (nav-ordered).** Take the good parts: advance distance, skip, three-colour
  previous/current/next, and the etherwarp setup view. Better: one route manager for every area,
  import from Coleweight and Skytils formats, per-lobby progress, and no lag warning in setup mode.
- **Scrap and Mineshaft timing (mine-scrap).** Fold into the existing Mineshaft and corpse panels:
  scrap per hour, time to scrap per shaft, best and average.
- **Lobby memory (qol-server-history).** The "you've been here" line is the useful part: warn on
  joining a lobby you mined in today, with how long ago.
- **Streamer mode (qol-streamer).** One switch, every leak covered (sidebar lobby id, tab, F3, boss
  bar, route markers, chat coordinates), shown as a small chip so the player knows it is on.
- **Static mining spots.** Spots, tunnels gem veins and creeper points come from our own data repo,
  with through-wall drawing off by default and one panel to toggle packs.

Only ideas are taken. No code, data files or route files from Coleweight go into this repository.
