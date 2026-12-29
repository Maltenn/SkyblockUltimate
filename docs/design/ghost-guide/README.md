# Ghost guide: design

**Status:** being built since 2026-12-28 (issue #69). Marc chose it as the first client feature, with the settings
recommended below. The free mod has the soul markers and the route line. Public parts built: figures in the world
([section 8](#8-what-has-to-be-built)) and the [route recorder](../../guides/record-a-route.md).
**Changed by Marc on 2026-12-29: no recorded Fairy Soul routes.** A recording cannot start from wherever the player is. The guide
finds its own way with the open mod's ways over the ground (`WalkedPaths`, #1612). Where this page speaks of recorded routes, that
is the older plan; sections 4 (joining from anywhere), 6 and 7 are marked.
The guide itself is closed code and does not go into this repository.
**Try it:** [interactive mockup](https://claude.ai/artifact/3eaGJWmniqXxYE7UnKDnBY) (Marc shares the
link with Lucas), or open [mock/index.html](mock/index.html) from a local web server.

Already decided: the ghost guide is a closed add-on module of the client ([client.md](../../client.md)),
the guide is our own small, slightly see-through floating spirit (mascot brief: Lucas, #79), and the
Hub's fairy souls come first ([decisions.md](../../decisions.md), 2026-12-19). Quests are left out
here: they are Lucas's.

## 1. In short

A small spirit that only you can see floats ahead of you to the next fairy soul. It stays close,
shows each jump before you make it, and points at the soul. You walk, jump and click yourself.

Waypoints say **where** a soul is. The guide shows **how to get there**, which is the hard part of
the Hub: attics, hidden rooms, parkour and a mountain.

## 2. What the others do, and what we must beat

Read in the local reference sources on 2026-12-21 (ideas only, nothing copied).

| | Skyblocker | SkyHanni 9.8.0 | Ghost guide |
| --- | --- | --- | --- |
| Shows | A marker on every soul | A line along its walking graph to the next soul ("Fast Fairy Souls", off by default) | A figure on the best way over the ground from where you are |
| Order | None | A short route, worked out in the game | A round by walking distance, from where you are |
| Jumps and climbs | No | The line passes through them | Shown at the edge, repeated until you are across |
| Found souls | Chat line, per profile | Chat line, plus the island totals in the Fairy Souls Guide menu | Both, plus import from those two mods |

**SkyHanni's version is good and free.** Our parity row `nav-fairy` only mentioned locations and
tracking, so it understated the gap. Two things follow:

- A better order alone does not win. Showing the way does.
- "Everything the popular free mods offer stays free" (decided 2026-12-14) means the **free mod
  needs soul markers and a route line** (#103). The spirit, recorded routes and shown jumps are the
  client's part. This is question 1 in section 9.

## 3. What the player sees

| Moment | The spirit | On screen |
| --- | --- | --- |
| Start | Appears a few blocks ahead, facing the way | Card: `Hub 12/81`, `Next 24m` |
| Walking | Stays about 8 blocks ahead at your speed, short trail of dots | Marker on the soul with its distance |
| You stop | Stops, turns to you, waves after 2.5 s | Nothing new |
| A jump or drop | Waits at the edge. When you are within 5 blocks it makes the jump, fades and repeats until you are across | Nothing new |
| At the soul | Floats beside it and points | Marker goes away |
| Soul found | Sparkle, then on to the next | Count goes up |
| Off the route for over a second | Comes back to you and leads to a part of the route you can see | `Back this way`; the marker moves to the spirit |
| Very close to you | Fades out, so it never blocks your view | |
| All done | Circles you once and leaves | One notice, top right |

**Words on screen:** the card, the distance and `Back this way`. The spirit never talks in chat.
Everything uses the Overhaul's square cards and Badge style, and follows the player's look.

**Controls:** one key starts and pauses; holding it skips the soul. The same three are buttons in
the guides menu (#54). Nothing starts by itself.

**Settings, five in all** (each can be tried in the mockup; the first value is recommended):

| Setting | Values |
| --- | --- |
| Trail | Dots, Line, Off |
| Marker | Marker, Beam, Off |
| Distance ahead | Normal (8 blocks), Close (4.5), Next corner |
| See-through | Half, A little, A lot |
| HUD card | Badge, One line, Off (from the shared card setting) |

With Reduce motion on, the spirit does not bob or repeat jumps; the jump is drawn as a dotted arc.

## 4. How it decides where to be

One rule carries the whole feature: **the player's place on the route decides everything.**

1. A route is one long line with stops (souls) on it. Each tick we find the point of the line
   nearest the player, looking only a few blocks back and forward, so stairs and floors above each
   other do not mix it up.
2. The spirit's target is that point plus the lead, never past the next soul. So it cannot run off,
   and no "wait for the player" logic is needed.
3. On a jump stretch it repeats the jump instead until the player is past the landing.
4. More than 7 blocks from the line for 1.2 s means lost. Then the whole line is searched, but only
   points the player can see count.
5. Finding a soul moves the player's place to at least that soul's stop.

Building the mockup showed that rules 4 and 5 are needed. Without line of sight, a player who fell
off the plank was "nearest" to stairs inside the bank, behind a wall. Without rule 5, dead ends that
are walked in and out again (Shen's cellar) trapped the guide. Both belong in the module's first tests.

At SkyBlock speeds (up to 400 and more) 8 blocks is too short. In the module the lead grows with
speed: about 1.2 seconds of walking, at least 4.5 and at most 20 blocks. The mockup does not show this.

**Joining from anywhere (replaced 2026-12-29):** a new way is worked out from where the player stands. Before, the plan was: the
guide does not search for paths through blocks. It leads straight to
the nearest visible part of the route, and if none is visible it shows only the marker. A walking
graph can come later if recordings show it is needed.

## 5. Which souls you already have

| Source | Tells us | Confidence |
| --- | --- | --- |
| Chat `SOUL! You found a Fairy Soul!` | The nearest soul on our list is found now | Read by SkyHanni and Skyblocker |
| Chat `You have already found that Fairy Soul!` | The same, for one found before | Read by SkyHanni and Skyblocker |
| `Fairy Souls Guide` menu, `Fairy Souls: 11/11` per island | An island is finished, or how many are missing | Title verified live; the line is read by SkyHanni |
| Tab list `Fairy Souls: 11/267` | The total | Verified live |
| Skyblocker's `config/skyblocker/found_fairy_souls.json` | Exact souls, per profile | Format read in its source |
| SkyHanni's profile storage (found souls per island) | Exact souls, per profile | Read in its source; file layout still to check |

**What we cannot know:** which souls someone found before installing any mod. Hypixel gives only
counts. So on first start the guide offers to import (one button, reads the player's own files) and
otherwise shows every soul on an unfinished island. A soul that turns out to be found already marks
itself when clicked, and the guide moves on. If the Hub shows 81/81, it says so and does not start.

The two chat lines go into the pattern catalogue as `OBSERVED` with those sources (rule 14). To
record live: both lines, the menu, and whether a found soul still shows its orb.

## 6. Route order

**Since 2026-12-28 the order comes from our own round by walking distance** (`WalkedPaths.round`, 7,782 blocks on foot from the
Hub's spawn; all 81 souls have a known way). It replaces the straight-line plan below, which stays as the mockup's order. The free line
and the guide then agree. The list is `core/src/main/resources/skyblockultimate/walk/hub.tsv`.

[order.py](order.py) plans an order from the 81 positions in
[fairy-souls.md](../../game/guides/fairy-souls.md).

| Order | Straight-line blocks | Blocks climbed |
| --- | --- | --- |
| Ours | 3,419 | 457 |
| Always the nearest | 4,067 | 548 |
| Wiki list order | 5,496 | 789 |

Ours is 16 % shorter than always taking the nearest, and 38 % shorter than the list. **These are
straight lines, not walking distances**, and the start point is an estimate. They pick a sensible
order to record in; the recording then gives real times, and stretches can be swapped. Going up
counts 2.5 times and going down half, a guess to tune with the first recording.

**Skipping found souls (replaced: found souls are not in the round at all):** a side trip (in and out by the same way) to a found soul is left out. Where a
found soul lies on the way to the next one, the player simply walks past it.

## 7. Recording and keeping routes

**Replaced on 2026-12-29.** Nothing is recorded for Fairy Souls. Downloaded island maps are Hypixel's work: they may help us to
check ways on our own disks, but they never go into a repository. The rest of this section is the older plan.

1. **Record.** A developer command stores position and look every tick between two souls, in 81
   short stretches. Any stretch can be redone alone. Today's `/sbu record` captures game text, not
   movement, so this is new. **Built** as `/sbu walk`.
2. **Trim.** A tool drops pauses, straightens and thins the line, marks jumps and drops from the
   vertical speed, and checks that each stretch ends within reach of its soul.
3. **Check.** Someone else follows it once in the game. Only then is it marked as checked.
4. **After a Hypixel update** that touches the island, its stretches turn "unchecked": still usable,
   with `May be outdated` once at the start. The other islands stay as they are.

One stretch is a list of points with a kind (`walk`, `jump`, `drop`, `climb`), the soul it leads to,
the game version it was checked on and who recorded it. It holds no player name or time of day.

**Where the data lives.** Issue #69 says the public data repository; [client.md](../../client.md) §4.5
later put the value of the closed parts on our servers. This design follows the later one:

- **Soul positions** are public knowledge and go to SkyblockUltimate-Data. The free mod needs them.
- **Recorded routes** come from our backend to signed-in client users and are kept on disk, so the
  guide works when the backend is down.

## 8. What has to be built

| Part | Where | Size | Notes |
| --- | --- | --- | --- |
| Soul positions data set, markers, found tracking, route line | Public mod (#103) | L | **Built**: [Fairy Souls](../../combat-fishing.md#fairy-souls-worldfairy_souls) |
| Draw a figure in the world: model, texture, pose, see-through, outline | Public `api.world` and `platform` | M | **Built**: `Figures`, `FigureModel`, `FigurePose` |
| Movement recorder and trim tool | Public dev command, private tool | M | Recorder **built**: `/sbu walk`. The trim tool is part of the closed guide |
| Guide logic (section 4), settings, card, key | Private `SkyblockUltimate-Plus` | M | **Built**, finds its own way. Pure Java, tested without the game. Not tried on Hypixel yet |
| Route download for signed-in users | `tools/backend` | S | Not needed while nothing is recorded |
| Mascot model and animations | #79, Lucas's brief | ? | Placeholder until then |

**Order:** soul data and markers in the free mod, drawing a figure, recorder plus the eight Village
souls, the guide logic with those eight, a try-out by Marc and Lucas, then the other 73. The try-out
is the point to stop or change course before most of the recording work.

**What the guide needs from the mascot** (for #79; everything else about it is Lucas's):
which way it faces must be clear from behind and at 20 blocks; it needs poses for lead, wait, point,
jump and done; it must read against snow, grass and a dark cave (the dark outline in the mockup does
this); it stays under about 1.5 blocks tall so it does not hide the soul.

**Performance budget:** one figure, at most 20 trail dots, one line search per tick over about 15
blocks of route, and no allocation per frame. Off means no cost: the feature is active only in the Hub
while a guide runs.

**Hypixel's rules:** rated `SAFE`. It only draws. It never moves, aims, clicks or sends a command, and
the figure exists only on your own screen. The marker shows through walls, but it stands on a position
from our own list and never on something read from the world. That is the same as the waypoints we have.

**Tests:** replay a clean walk, a walk with stops, a fall from the crane, a dead end, skipping, and
starting halfway. For each: the spirit is never more than the lead ahead, never leads through a wall
after getting lost, and every soul is reached.

## 9. Answers (Marc, 2026-12-28)

1. **The free mod gets** markers and a route line.
2. **Lucas records** the Hub, on video. Changed on 2026-12-29: nobody records it, the guide finds its own way.
3. **Start with the recommended settings:** trail of dots, marker on the soul, 8 blocks ahead, half see-through, Badge card.
4. **A stand-in figure** is used until the mascot (#79) is there.

Later, not now: Dungeon Hub (7) and the Farming Islands (20) as the next routes, parkours, NPCs that are
hard to find, routes shared by players, mascot cosmetics (#53).

## 10. About the mockup

The souls are at their real coordinates. The buildings are ours and only stand in for the Hub, and
the textures are drawn by code. The spirit is a placeholder. The walk visits the first eight souls of
our order from the other end, because the stand-in buildings have drops that only work one way.

It is throwaway JavaScript and shares no code with the module. `mock/sim.js` holds the behaviour of
section 4, `mock/world.js` the village, `mock/view.js` the drawing and `mock/page.js` the picks and map.
Checked in a headless browser: the stand-in player finds all eight souls at each distance setting.
