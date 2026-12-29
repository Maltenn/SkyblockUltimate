# Performance pack (milestone 6)

SkyBlock-aware limits on what the game draws (roadmap area 14, architecture §18.2). General mods
(Sodium, Entity Culling, ImmediatelyFast) cannot tell a decorative armor stand from a boss name tag;
we can. **Rendering only:** an entity we limit stays in the world and is only not drawn; a
particle we filter is not created. Nothing reaches the server.

[Clean dungeon view](dungeons.md#clean-dungeon-view-dungeonscleanup) controls boss-room damage numbers, post-kill flashes, particles and sound separately from presets.

**Off by default until measured** (§18.2 rule 5), except [Smart skip](#smart-skip-performancesmart_skip), which hides nothing. Marc's rule (2026-12-15): once measured, `light`
becomes the default if it gains at least 10 % FPS and keeps every name tag visible. To measure on Marc's PC: stand in the hub
square, note the FPS with `performance.preset off`, then `light` and `strong`
(`/sbu perf strong`), same spot and view; repeat in the Dungeon Hub and on the
Garden. Record the numbers here. Issue: see the milestone 6 follow-up.

## Smart skip (`performance.smart_skip`)

On by default (#987, items and blocks #1002, model parts #1022). SkyBlock builds floating names, holograms and effects from invisible armor
stands, and the game treats each as a whole mob, even when nothing of it can be seen. Smart skip
leaves out only that work, so **the picture stays the same** (but for [stray dots](#stray-dots)). It hides no player, name or item,
sends nothing and only runs on SkyBlock. No settings beyond the switch.

| Skipped | When | Otherwise |
| --- | --- | --- |
| Preparing and submitting a stand | invisible to you, nothing worn or held, not glowing or burning, and no name or its name is farther away than the game draws it (64 blocks, or the distance the server set for that stand) | drawn as usual |
| Posing a stand for its armor layers | invisible and nothing worn, so only its name shows | all layers run; a layer added by another mod always does |
| Measuring a name tag's width | the tag looks the same as last frame (kept for at most a second) | measured again |
| Looking up and placing the letters of a name tag or sign line | the very same line, drawn the same way, as last frame (kept for at most a second, and never past a font change) | placed again; scrambled text and player heads in text always are |
| Building the faces of an item that point away from the camera | items in the world, drawn from one side only (the graphics card throws these faces away) | your own hand, menus, mirrored items and faces seen nearly edge-on are built whole |
| Parts of a model whose texture is fully see-through: unused hat, jacket, sleeve and trouser layers of skins, empty parts of armor and mob textures, the hat of a plain head | entity textures and skins whose picture the game loaded normally, drawn by a shader that drops see-through pixels | textures changed after loading or larger than 512 pixels a side, glints, sliding textures and block-breaking overlays are built whole |
| The sides of a model's box that face away from the camera; the near sides cover them | boxes with six sides and not one see-through pixel, on players, mobs, armor and heads in the world | built whole when the camera is inside or closer than 0.3 blocks (farther with a very wide field of view, where the game cuts off more of what is near), for half-visible players, in menus, for translucent models with improved transparency, and when another mod changed the box |
| Heads, signs, banners and chests outside the view | placed blocks; the game draws a whole 16-block section as soon as a corner of it is in view | shadows of shader packs are left alone |
| Empty lines of signs | always | drawn as usual |
| Each stand's search for minecarts to push, every tick | no minecart in the world | every stand searches |

The search is the big one: every stand looks through all entities around it, so a crowd costs its
size squared.

### Results

`./gradlew :platform:runClientGameTest -PsbuCrowd` (needs a display) builds made-up
crowds, measures them with and without, and compares screenshots from seven places.
`-PsbuCrowd=stands`, `=kinds`, `=pictures` or `=fps` runs one part, `-PsbuMods=<folder>` loads other mods too. Next to that,
`=fps-80`, `=fps-mobs` or `=fps-busy` draws whole frames of the matching scenes only, `=profile` draws the busy hub for a minute
with Smart skip on (for a profile with `-PsbuJfr`), and `=edges` (not in the full run) looks for
lines on the edges of models in 80 views.
Cloud machine, 2026-12-22, median of 200 rounds. **The times are noisy (the same work has taken twice as
long from one run to the next); the counts are not.** No picture differed by a pixel, alone or with the
other mods, except for the stray dots below.

A frame has three steps on the client thread: prepare (extract), submit and build, which turns
models into vertices. **Build costs the most**, and the first version of this page left it out.

560 armor stands (250 bare, 150 named, 100 named beyond 64 blocks, 60 wearing heads):

| | Off | On | Off, with other mods | On, with other mods |
| --- | --- | --- | --- | --- |
| Stands prepared per frame | 560 | 210 | 560 | 210 |
| Prepare | 772 µs, 924 KB | 485 µs, 531 KB | 1235 µs, 1001 KB | 795 µs, 577 KB |
| Submit | 278 µs, 202 KB | 76 µs, 62 KB | 473 µs, 205 KB | 123 µs, 66 KB |
| Build: vertices (the same work) | 35,016 | 35,016 | 35,016 | 35,016 |
| Build: time | 1.0 to 1.7 ms | 1.0 to 1.7 ms | 1.5 to 1.8 ms | 1.5 to 1.8 ms |
| Entity tick | 1259 µs | 192 µs | 258 µs | 222 µs |

So over all three steps a frame of this crowd costs about a fifth to a quarter less.

Since 2026-12-23 the letters of unchanged names are kept too. In the same crowd that takes the memory the build step asks for
per frame from 786 to 109 KB alone, and from 990 to 307 KB next to the other mods (815 KB before this). The vertices stay the same.

In the "busy hub" of all crowds at once (`-PsbuCrowd=fps-busy`), next to the other mods on the cloud machine, Smart skip draws 14 %
more frames (14 of 15 pairs); before the letters it was 13 %, so there the letters alone are lost in the noise of drawing in
software. On a real PC they are [most of the gain](#the-busy-hub-on-the-pc).

Vertices built per frame for the other kinds:

| | Off | On | Off, with other mods | On, with other mods |
| --- | --- | --- | --- | --- |
| 80 players in armor, holding swords | 63,696 | 41,540 (-35 %) | 63,696 | 41,532 (-35 %) |
| 120 mobs | 36,720 | 16,376 (-55 %) | 36,720 | 16,632 (-55 %) |
| 100 item frames | 31,500 | 21,300 (-32 %) | 14,176 | 10,304 (-27 %) |
| 300 head blocks around you | 9,504 | 1,208 (-87 %) | 2,736 | 696 (-75 %) |
| The same and 100 signs | 13,704 | 2,944 (-79 %) | 3,848 | 1,772 (-54 %) |

Other mods: Sodium 0.9.4, Lithium 0.27.1, Entity Culling 1.12.3, ImmediatelyFast 1.18.0, More Culling
1.10.0-beta.1. Lithium already makes the tick cheap, and Entity Culling already leaves out blocks outside
the view, so next to them the gain is in stands, items and models. **These are not FPS numbers**; those are below.
A real Hub has a different mix.

The players wore the game's default skins; the cloud cannot download real ones. A player whose skin uses every
layer gains nothing from the empty parts, only from the far sides.

### On a real PC

The same crowds on Marc's PC (Ryzen 7 9800X3D, RTX 5080, 1920 x 1080 window, 2026-12-22, only our mod and
Fabric API; coding assistants were working in the background). Whole frames, seven rounds of three seconds each way in changing order, median, lowest and highest in brackets.
"Work" is the time the game spends on a frame without the wait for Windows to take the finished picture:

| | Work off, µs | Work on, µs | Work | FPS off | FPS on | FPS |
| --- | --- | --- | --- | --- | --- | --- |
| 560 armor stands | 1333 (1115 to 1906) | 1029 (870 to 1248) | -23 % | 733 (512 to 875) | 656 (518 to 806) | unclear |
| 80 players in armor, holding swords | 1597 (1517 to 1673) | 1371 (1093 to 1440) | -14 % | 610 (582 to 642) | 707 (675 to 766) | +16 % |
| 120 mobs | 1246 (1188 to 1833) | 1022 (996 to 1053) | -18 % | 776 (532 to 812) | 922 (886 to 927) | +19 % |
| 100 item frames | 1193 (1180 to 1204) | 1085 (1058 to 1110) | -9 % | 809 (802 to 818) | 887 (867 to 908) | +10 % |
| 300 head blocks | 419 (408 to 436) | 332 (306 to 367) | -21 % | 506 (502 to 509) | 507 (505 to 511) | same |
| 300 head blocks and 100 signs | 614 (595 to 619) | 386 (381 to 396) | -37 % | 468 (464 to 470) | 507 (506 to 522) | +8 % |
| Empty world | 190 (176 to 260) | 188 (182 to 249) | same | 507 (498 to 512) | 504 (502 to 514) | same |

**Trust the work, not the FPS, for the armor stands and head blocks.** Even the empty world stays near 500 FPS here with
a fifth of a millisecond of work: the rest is waiting for the picture to be taken, and that wait jumps between two
speeds. For the stands it swings more than the crowd costs; two short runs before this one gave -42 % and +50 % FPS for the
same scene. On a slower PC the work decides more of the frame rate, but that has not been measured.
The entity tick of the 560 stands fell from 541 to 89 µs.

Next to Sodium 0.9.4, Lithium 0.27.0, Entity Culling 1.12.3, ImmediatelyFast 1.18.0 and More Culling 1.10.0-beta.1
(same PC and evening):

| | Work off, µs | Work on, µs | Work | FPS off | FPS on |
| --- | --- | --- | --- | --- | --- |
| 560 armor stands | 1657 (1164 to 2338) | 1490 (940 to 1766) | -10 % | 590 (419 to 841) | 604 (551 to 727) |
| 80 players in armor, holding swords | 977 (911 to 1055) | 870 (846 to 949) | -11 % | 608 (526 to 694) | 531 (501 to 590) |
| 120 mobs | 737 (704 to 1166) | 687 (664 to 770) | -7 % | 498 (483 to 809) | 487 (480 to 527) |
| 100 item frames | 654 (634 to 668) | 635 (614 to 644) | -3 % | 481 (479 to 487) | 481 (480 to 483) |
| 300 head blocks | 217 (210 to 223) | 218 (213 to 222) | same | 499 (498 to 500) | 500 (497 to 501) |
| 300 head blocks and 100 signs | 254 (245 to 255) | 254 (246 to 258) | same | 498 (497 to 501) | 499 (497 to 502) |

So with those mods the gain is small, and this run shows **no FPS gain**: every scene already sits near the
500 frames of the empty world. The players even drew fewer frames with Smart skip on. [That is the window](#what-the-window-does);
below it Smart skip is ahead.

### Frames without the window

To settle such cases the benchmark now draws every scene twice (`-PsbuCrowd=fps`, 2026-12-23):

- **"only drawn"**: the game draws whole frames but does not hand them to the window. No wait for Windows is left; only the
  processor and the graphics card set the pace, and the game never lets the card fall more than two frames behind.
  It also reports the client thread's processor time and the graphics card's own time per frame. **Judge Smart skip by this.**
- **"shown in the window"**: as before, what a player gets, with the wait in it.

Fifteen pairs of one second each, off and on in changing order; each "on" is compared with the "off" next to it. A line
says "clear" when at least 13 of the 15 pairs agree, which chance does less than once in a hundred times.

80 players next to the same five mods, on the cloud machine, which has no graphics card and draws in software:

| | Off | On | Change |
| --- | --- | --- | --- |
| Frames per second, only drawn | 27 | 29 | +11 % (14 of 15 pairs) |
| Processor per frame | 13.1 ms | 11.3 ms | -14 % (14 of 15) |
| Drawing per frame (in software here) | 36.6 ms | 33.3 ms | -11 % (14 of 15) |
| Frames per second, shown | 19 | 20 | +13 % (13 of 15) |

The same on Marc's PC (2026-12-23, commit 4ef06567, [all numbers](https://github.com/Maltenn/SkyblockUltimate/issues/123#issuecomment-7975287319)):
the players are **drawn 8 % faster** (1219 to 1327 frames per second; processor -8 %, graphics card -22 %, 15 of 15 pairs), yet the
**window shows fewer**, 646 to 532 (-13 % in the middle pair, lower in 15 of 15). So the loss repeats and is not chance, but it is
not in the drawing. The empty world draws 9500 frames and shows 505: on this PC the lightest scenes show about 500 and some
heavier ones more.

### What the window does

`-PsbuCrowd=window` (about 20 minutes; `=window-stands`, `=window-80` or `=window-busy` for one scene) checks whether that matters to a player.
It shows the 560 stands, the 80 players, and a "busy hub" of all crowds at once, off and on in pairs again:

- **with work added to every frame**, 0.1 to 8 ms, as a fuller world costs. If a scene shows *more* frames when each takes a
  little longer, the window sets the pace and not Smart skip;
- **with the frame limit** at 240 and 120.

It also gives the time spent in the window's calls and the slowest hundredth of the frames.

Marc's PC next to the five mods (2026-12-23, commit 14b1b00c, 120 Hz screen,
[all numbers](https://github.com/Maltenn/SkyblockUltimate/issues/123#issuecomment-7980356143)), middle values of 15 pairs; a second run of the
players gave the same pattern:

| Work added | 80 players, off | On | Change | In the window's calls, off and on | Busy hub, off | On | Change |
| --- | --- | --- | --- | --- | --- | --- | --- |
| none | 574 | 537 | -5 % | 820, 1016 µs | 512 | 543 | +5.7 % |
| 0.1 ms | 660 | 559 | -16 % | 553, 846 µs | | | |
| 0.2 ms | 920 | 771 | -15 % | 91, 301 µs | | | |
| 0.4 ms | 819 | 872 | +6 % | 28, 27 µs | | | |
| 1 ms | 550 | 568 | +3 % | 29, 30 µs | | | |
| 2 ms | 353 | 362 | +2.4 % | 31, 31 µs | 254 | 263 | +3.7 % |
| 4 ms | 206 | 209 | +1.4 % | 35, 34 µs | 167 | 172 | +2.5 % |
| 8 ms | 113 | 114 | +0.9 % | 38, 37 µs | | | |
| limit 240, limit 120 | 235, 119 | 235, 119 | same | 43 to 44 µs | 235, 119 | 235, 119 | same |

**The loss is not Smart skip's.** With it switched off, making every frame 0.2 ms *slower* raised the same scene from 574 to
920 frames. Once frames are ready faster than about 900 to 1000 a second, handing them over starts to wait, and the lighter the
frame the longer the wait. Why (Windows, driver or window library) is not known; the run used the plain Vulkan way, not DXGI.

**Smart skip stays on as it is.** From about 900 frames a second down it won at every step in both scenes, and it is never behind at a
frame limit. The loss only shows where the screen gets four to eight times the frames it can display. Stepping
aside there would mean doing needless work on purpose to please the wait.

**One curve for all scenes.** A later run (commit b722c511,
[all numbers](https://github.com/Maltenn/SkyblockUltimate/issues/123#issuecomment-7985447967)) shows the same without any added work.
What the window shows depends on how fast the frames are ready, whichever scene it is and whether Smart skip is on or off:

| Scene | Only drawn | Shown |
| --- | --- | --- |
| busy hub, off | 524 | 514 |
| busy hub, on | 654 | 632 |
| 560 stands, off | 945 | 895 |
| 80 players, off | 1230 | 599 |
| 80 players, on | 1331 | 547 |
| **560 stands, on** | 1671 | 494 |
| 120 mobs, off | 1723 | 488 |
| 120 mobs, on | 1863 | 489 |
| empty world | 8981 | 502 |

So the 560 stands alone fall from 895 to 494 in the window because their frames are ready 77 % sooner, and land where the mobs
are *without* Smart skip. Up to about 950 drawn frames the window shows nearly all of them, and there less work means more frames: the busy
hub holds the same 560 stands and gains 23 % in the window.

The stands alone confirm it (`=window-stands`, commit e295cb99,
[all numbers](https://github.com/Maltenn/SkyblockUltimate/issues/123#issuecomment-7988958989)), every step in 15 of 15 pairs:

| Work added | Off | On | Change | In the window's calls, off and on |
| --- | --- | --- | --- | --- |
| none | 868 | 503 | -42 % | 40, 1227 µs |
| 0.1 ms | 833 | 539 | -36 % | 31, 1020 µs |
| 0.2 ms | 756 | 574 | -24 % | 33, 826 µs |
| 0.4 ms | 662 | 933 | +41 % | 31, 43 µs |
| 1 ms | 474 | 604 | +28 % | 34, 30 µs |
| 2 ms | 318 | 375 | +19 % | 37, 33 µs |
| 4 ms | 195 | 214 | +9 % | 39, 36 µs |
| 8 ms | 109 | 115 | +5 % | 41, 40 µs |

The slowest hundredth of the frames gets shorter too from 1 ms on, by 5 to 33 %. With a limit of 240 both are level.

**At a limit of 120** the stands showed 0.3 % fewer frames with Smart skip (14 of 15 pairs) and a slowest hundredth 0.13 ms longer (13 of 15).
It is left alone: that is less than half a frame a second, and the players (two runs) and the busy hub showed no such loss at 120.
Among this many comparisons one like it can be chance. If it is real, the likely reason is that a lighter frame leaves
the game's limiter more time to wait, and waits end a little late; that is a guess, not measured.

### The busy hub on the PC

Same PC and five mods, two commits on the same day:

| Commit | Off | On | Change |
| --- | --- | --- | --- |
| 14b1b00c, shown | 512 | 543 | +5.7 % |
| b722c511, shown | 514 | 632 | +23.5 % (15 of 15 pairs) |
| b722c511, only drawn | 524 | 654 | +23.7 % (15 of 15 pairs) |

The scene and the frames without Smart skip are the same; only the frames with it became faster, so the gain is from the code in between.
The one change to Smart skip in between is keeping the letters of names, and giving names behind walls the same treatment (#1156). The
memory asked for per frame fits: Smart skip saves 9 % of it with that change switched off, 26 % with it (4.2 MB down to 3.1 MB). Neither half
does it alone.

Switching only that change on and off, on the PC (`-PsbuCrowd=names`, commit e295cb99, Smart skip on throughout), **confirms it**: 483 to 563 frames only
drawn (+17 %) and 490 to 581 shown (+19 %), both in 15 of 15 pairs. That is 0.3 ms per frame, most of what Smart skip saves in this scene.

**What a player gets next to those mods** depends on the names around. In the busy hub it is 0.38 ms per frame: 24 % at 520 frames a
second, about 10 % at 250 and 4 % at 100 (the last two are calculated). With players alone it is 0.06 to 0.1 ms, so 6 % at 500 and 1 % at 110.
The test crowd is kind to it: its names never change, while in the game a mob's name changes with every hit. A real Hub is still to be measured.

### Stray dots

A model built from fewer sides differs from the whole one by single dots on its edges: at most 9 of the
2 million pixels in a picture of the test crowd. Two causes, both slips of the usual drawing:

- where a see-through part's edge lies exactly on a pixel's centre, the game reads the neighbouring area of the
  skin and draws one wrong dot, for example a skin-coloured dot floating above the hat; now it is gone;
- on the outline of a box its near and far side are equally far away, and the far one sometimes wins a pixel.

**Not only dots (#1100, fixed 2026-12-23):** on the PC above, next to the five mods, one picture of the stands failed this test: a
column one pixel wide and 86 high on the outline of a worn head close to the camera had the brown of the near side
instead of the far side (31, 23, 11 instead of 26, 19, 10). It is the second cause along a whole edge: it takes an edge
that is exactly straight on the screen, as when looking exactly level, and that runs through the pixels' centres. It has
nothing to do with the other mods. Such a box is now built whole (`ScreenGrid`); in 80 views (`=edges`) five lines became none, and
the vertices saved stay the same within two percent.

The picture test fails on more than twenty dots or on two that touch; with models built whole, the pictures must
be the same to the pixel.

### Names behind walls

Entity Culling, which our launcher installs, draws nothing but the name of a mob behind a wall, and takes that name from the mob
itself. Until 2026-12-23 such names missed everything we do to them: compact damage numbers, player tags, text replacements
and hidden names came and went as a mob stepped behind a wall, and Smart skip's savings were lost. They now go the
same way as all others (`CulledNameMixin`).

### What is left

A profile of the busy hub next to the other mods (2026-12-23, share of the frame on the client thread): placing and writing letters 10 %,
models 9 %, preparing item frames 6 % (but almost a third of all memory asked for), our and the game's HUD 5 %. No single large piece is left.

Players in armor are now the largest part: armor textures have holes, so their boxes keep all sides. Item frames
cost about 9 KB each per frame to prepare, but keeping that between frames would show old states of clocks,
compasses and glints for a moment. Both are left alone: the gain is small next to the risk of showing something wrong.

### Values

- `performance.smart_skip_available` (Boolean): all hooks applied. `/sbu status` and `/sbu diagnostics` have a line too.
- `performance.smart_skip_entities` (Long): stands in view skipped per frame, averaged over the last second. `/sbu status` also shows the blocks, the faces of items and models and the empty model parts left out.

Any failure switches it off for the session and the game does its usual work.

### Not verified yet

On a real PC in the Hub: `performance.smart_skip_entities` (how many stands qualify) and FPS with
the switch on and off, same spot and view. Check that nothing visible changes in the Hub, a slayer fight
and a dungeon. A mod that draws name tags beyond 64 blocks, or draws something of its own on bare
invisible stands, would lose that; switch this off then.

## Shader packs (Iris, #1272)

Tested on Marc's PC (RTX 5080, Vulkan) on 2026-12-23 with Sodium 0.9.4, Iris 1.12.4 and Complementary Reimagined r5.9,
the pack on and then off in the same run. How to repeat it: [testing.md](testing.md#with-a-shader-pack). For the shadow
and mark pictures the pack's waving, clouds, light shafts and TAA were off and its entity shadows on.

| Checked | Result |
| --- | --- |
| Smart skip's shadows, four views, low sun | **Nothing changes.** At most 6 single dots differ with the pack, 0 without; two pictures of the same setting differ by up to 7 such dots. Iris draws shadows after our skipping has ended. |
| Would the test see a hole? | Yes. A figure taken away, the shadow of one outside the picture, the block in its hand, and skipping made to run in the shadow pass on purpose were all noticed. |
| Marks in the open, ghost block, name tag | All show. Fill colours look paler, because the pack lights them. |
| **Marks through walls** | **Were missing with a pack on; fixed.** Iris keeps the game from emptying the world's depth first, so walls hid them. `ThroughWalls` now asks for a depth of their own while a pack is in use. Marks that walls must hide stay hidden. |
| **Slot lock key** | **K also switches Iris's shaders; fixed.** The default is now H. A key that is already saved stays, so players who have K keep it until they change it. |
| Drop outline, block outline, lava view, Night Vision strength | Work. |
| Hidden clouds (`performance.sky`) | Not judged: this pack draws its own clouds, and they were off in the test. |
| HUD, menus, tooltips, blurred backgrounds, every feature on | Look right, nothing fails. Video settings are Sodium's own screen. |

Repeated on 2026-12-24 with Iris 1.12.5, OpenGL (software) and Complementary Reimagined r5.10.1: same results
([review](audits/2026-12-24/r23-1273-shaders.md)).

Not tested: other packs, TAA and the pack's own defaults for thin lines, the frame rate, and the live server. If Iris cannot be asked, `/sbu status` says so on the line "Marks through walls".

## Sludge crowds (performance.sludge)

Off by default. Crystal Hollows only. **Needs recording. FPS not measured.**
Distance limits can hide any mob beyond a range, even alone. Sludge crowds waits for
a sustained crowd and only skips drawing distant, healthy Sludges and their linked tags.
It removes nothing, changes no clicks and sends nothing. Hidden mobs can still hit you
and can still be hit. There is no server whitelist for this feature.

| Under `performance.sludge.` | Default | Effect |
| --- | --- | --- |
| `enabled` | off | Request the shared nearby mob read in the Hollows. |
| `crowd` | 25 | Require 10–100 confirmed bodies for one continuous second. Coleweight counts 50 stands across all loaded entities. |
| `keep_radius` | 12 | Keep bodies within 8–32 blocks. Once inside, they must move two blocks past the radius before hiding again. |
| `keep_nearest` | 6 | Always draw the nearest 3–20 Sludges. |
| `linger` | 5 | Stop after 1–30 seconds continuously below 70% of the crowd threshold. |
| `commission_pause` | on | Draw everything while `mining.commissions` lists unfinished Sludge Slayer. No pause if the value is absent. |

Each read keeps every Sludge within 10° of your view from eye height, even if several
line up. Without a look reading the other protections still apply. Damaged bodies,
unknown health or maximum, bosses, owned, player-spawned and starred mobs stay drawn.
Closing by more than one block within a second keeps a body visible for three seconds.
That estimates approach, not aggression. Island and server changes, missing position,
hook failure or a failed read clear the plan. Other features keep their own limits.

The shared `mob.name` reader supplies the name. Only an exact Sludge match ignoring
case counts. Coleweight checks for Sludge in stand names and our CommissionTargets
uses Sludge for Sludge Slayer. SkyHanni's HighlightMiningCommissionMobs supplies
the 5,000, 10,000 and 25,000 health examples. Bayou Sludge, Corrupted Sludge and
unlabelled slimes stay drawn. Beyond 48 blocks Sludges stay drawn and uncounted.
In tight piles a body whose tag went to a neighbour stays drawn. A tag must match
a hidden body's line within 1.5 blocks sideways and 0–4 above its feet. A drawn
mob's claim always wins, even if this leaves extra tags.

Record the Jungle with `/sbu record` using the optional Sludge crowds step. Verify
the level, icon and health format, visible slime bodies and tag pairing, whether
crowds still form, typical counts against 25, approach speed and FPS in the same view
with the switch off and on. Existing recordings show Sludge Juice and Bayou Sludge only.

## How it works

Presets check the island every 20 ticks and respond to settings immediately. Only a changed
preset result asks the registry to merge all limits again. Distance and dying mob filters
still check each new mob read, but reuse their rules when the protected IDs and island rules
match. Settings edits invalidate those results. World clutter polls counters every second
and updates its selection on island and setting changes. See [client costs](own-cost.md#performance-pack-results-windows-jdk-25-2026-12-22).

- `api.render.RenderLimits`: features hand in `Limits`; when several do, the strictest of each wins.
- `OtherHooks` adds crowd watching, owner exceptions and positional particle filtering. `Stats` reports hook and entity counts, fishing drops, thinned sounds, FPS and hook health.
- `core.render.RenderPlan`: sorts loaded entities into roles (decorative stand, name tag, damage
  number, ground item, other player) and picks the ids not to draw; nearest ones are kept under a cap.
- `platform.render.RenderLimitHook` re-plans four times a second; the mixin on
  `EntityRenderDispatcher.shouldRender` then costs one set lookup per entity. The mixin on
  `ParticleEngine.createParticle` drops filtered particles: they are still built and returned, but
  never added to the engine (`add` is cancelled). Never return `null` from `createParticle`: the
  firework starter uses the returned spark without a check, and a firework in the hub crashed the
  game that way (2026-12-17). Both are optional injections: if one fails to apply or throws, everything is drawn
  again and `/sbu status` says so.
- Optional `BlockEffectsMixin` intercepts `ClientLevel.addDestroyBlockEffect` and the private `addBreakingParticles` helper. These client effects bypass `createParticle`. The caller still handles sound. Failure leaves block effects visible independently of entity and fishing limits.
- [Fishing clutter](combat-fishing.md) adds bobber and chum limits, positional particles and an optional `SoundManager.play` hook for distant repeats. Missing sound hooks leave playback alone. Errors disable filtering and appear in `/sbu status`.
- Only on SkyBlock. NPCs (version-2 UUIDs) are never treated as other players.

| Role | How it is recognised |
| --- | --- |
| Decorative stand | invisible armor stand, no visible name, wears nothing |
| Name tag | invisible armor stand with a visible name |
| Damage number | a name tag that is only digits and symbols (`✧12,345✧`) |
| Ground item | an item entity |
| Other player | a player with a version-4 UUID who is not you |

The cap still decides which numbers are drawn, and `combat.damage` changes only the text of those drawn because a capped stand never reaches the rewriter.

## Settings (`performance.*`)

Pick a preset in game with `/sbu perf off|light|strong|custom`.

| Setting | Default | Meaning |
| --- | --- | --- |
| `preset` | `off` | `off`, `light`, `strong`, or `custom` (the settings below, `hide_players` aside) |
| `preset_busy` | `same` | the preset on busy islands (hub, Dungeon Hub, Crimson Isle, Dwarven Mines): `same` as above, or one of its own. `preset off` with `preset_busy strong` limits only there |
| `decorative_stands` | true | hide decorative stands |
| `max_name_tags` | 0 | at most this many name tags, nearest first. By distance: `performance.distance.name_tags` |
| `keep_names` | | comma list; a name tag containing one is always drawn |
| `max_damage_numbers` | 30 | cap on floating damage numbers |
| `max_items` | 0 | cap on ground items |
| `hide_players` | `off` | works under every preset: `off`, `busy` (hub, Dungeon Hub, Crimson Isle, Dwarven Mines), `everywhere`. [Their pets](#pets-of-hidden-players) go with them |
| `hidden_particles` | | comma list of particle ids (`crit`, `minecraft:flame`), capitals do not matter |
| `particle_percent` | 100 | share of the other particles drawn |

`light`: decorative stands, 30 damage numbers, 150 items. `strong`: plus name tags within 48
blocks and at most 80, 15 damage numbers, 60 items, and 50 % particles on busy islands (75 %
elsewhere, all of them in Dungeons and Kuudra, where a boss warning can be a particle). No preset hides other players (2026-12-17: `strong` used to on busy islands, and in
the playtest the hub looked empty); that is only the `hide_players` switch, which works under every preset, `off` too. Every preset keeps name tags containing `✯`, `[Lv`, `Slayer` or
`Spawned by`, so mobs and slayer bosses stay visible. Names of pets carry a level too, but count as ordinary tags
(until 2026-12-24 `[Lv` kept every pet name in a crowded Hub). Add a pet's name to `keep_names` to keep it under `custom`.

### Pets of hidden players

A pet is a floating name (`[Lv100] Endermite ✦`, text from SkyHanni's PetNametag.kt) and a stand that carries its head. The game
does not say whose it is. So a pet goes with the player nearest to it, within 5 blocks, whenever that player is not drawn: through
`hide_players`, a distance limit or a room of ours. **In doubt it stays:** every pet within 4 blocks of you, and every pet nearer to
you than to that player. No setting of its own.

Not verified live: how far a pet floats from its owner, and that its head sits within 1 block sideways and 2.5 up or down of its name.
Check in the Hub with `hide_players everywhere`: no lone names or heads float about, and your own pet never blinks. A pet whose
name Hypixel does not show is not recognised.

## Our own marks in the world

Marks, labels, beams, routes and bars of all features are built only when they can be in the picture
(`ShapeBounds`, `ShapeSight`). Until 2026-12-24 every one was built every frame, also behind you: a list of
Fairy Souls, a route or an area's walls paid in full whichever way you looked. This is always on and changes nothing you see: the
room for a mark is taken too large on purpose (its letters, line width, the sway of walking), and while the whole picture is tilted
or warped (a hit, dying, portals, nausea) every mark is drawn. Lines that start at you are always drawn. A shorter
version of far marks was not built: the player already chooses that with [the waypoint look](combat-fishing.md#waypoint-look-worldwaypoint_style) (`max distance`, fading).

Guide lines as dots are one piece for the whole way, laid once a second. `-PsbuMarks=shapes` with 200 steps on GitHub's runner (a way
shows 48 at most), our part of a frame, then with the game's: the line 26 µs and 33 kB, 52 µs and 52 kB; filled dots 35 µs and 0.4 kB,
84 µs and 49 kB; hollow dots 12 µs and 0.4 kB, 76 µs and 142 kB (a frame around each, more corners).

Textured block previews (Builder's Wand) still go through a pass of their own each frame. The gain in FPS is not measured.

## Next

Measure (above). After that, and only if the numbers ask for it:

- particle rules per island from the data repository: the shares per island are in the mod (`ParticleProfiles`), but still
  guesses, because no live effect ids are recorded. Signed remote numbers would only spread the guess faster;
- shareable presets as packs: worth it once a preset is proven to gain something.

## Fishing crowds (#354, `performance.fishing`)

Off by default. Enable it anywhere on SkyBlock. The **Crowded fishing spot** card is also hidden by
default and can be pinned in `/sbu hud`. It shows the reason, hidden and nearby hooks, fishing
particles dropped per second, sounds thinned and the last FPS comparison.

Every ten ticks, `when=auto` checks for at least `crowd_fishing` other hooks while your hook
is out (default 1), or `crowd` otherwise (default 4). Both settings accept 1–40. Kept and
unknown owners count within 24 blocks. `fishing` requires your hook and uses the fishing
threshold. `always` ignores counts. A condition must hold for one second to start. The filter
stays on for `linger_seconds` after it stops holding (20 by default, 0–120).

- `bobbers` hides other hooks and their lines together. Put friends in `keep_players` as
  comma-separated names (empty by default, case ignored). Unknown owners cannot match.
  `chum` hides other players’ bucket stands and labels. Both switches start on. Your own hook,
  line, bite marker and chum are left alone by this feature.
- `hook_particle_radius` defaults to 2 blocks (0–6, zero disables). For each listed particle,
  compare the nearest hidden hook among the 64 closest to you with your hook, or your position
  between casts. Drop it only within the radius and strictly closer to the hidden hook.
  This catches a neighbour’s splash even inside your usual protected radius. A kept hook
  cannot cause drops, though overlapping effects can still be misattributed.
- `particle_ids` defaults to `minecraft:fishing,minecraft:splash,minecraft:bubble,minecraft:bubble_pop`.
  Bare ids use the Minecraft namespace. Lava effects need confirmation.
- Shared limits use the strictest settings, with owner exceptions combined. Counts include
  [Fishing clutter](combat-fishing.md) and the presets. Sounds use Fishing clutter’s distance
  rule alone. Nothing leaves the world or goes to the server. Check `/sbu status` for missing
  hooks, hidden hooks and cumulative drops. Errors disable filtering and restore drawing.

### Values and rules

All names below start with `performance.fishing_`.

- `active` is the current filtering switch. `reason` is `off`, `fishing`, `crowded`, `always`
  or `measuring`. `available` reports whether all three platform hooks are healthy.
- `hooks_near` counts nearby other hooks and `hooks_hidden` counts all hidden hooks.
  `particles_per_second` uses five seconds of counter changes. `sounds_thinned` counts
  suppressed plays since activation. `fps_on`, `fps_off` and signed percent `fps_gain`
  appear only after a completed trial.
- `on` supplies `reason` and `hooks`. `off` supplies active `seconds` and `hidden_peak`.
  Only the normal decision fires these. Trial switches are silent. `measured` fires once
  with `fps_on`, `fps_off`, `gain` and `hooks`.

Turn on `measure` (default off) in a steady crowd. At or above `crowd` it alternates 30 seconds
on with 30 seconds off. It skips the first three seconds of each phase and rejects samples whose hook count
differs by more than 30% from the median accepted count. Falling below the threshold restarts the trial.
The median uses a frequency per accepted hook count so repeated samples take constant
space even when one phase stalls. After at least 60 sampled seconds each way, it reports the percentage change from off to on
and turns measurement off. Keep your view steady. Other features’ limits remain in force,
so this field measurement can include their effects and differs from the replay benchmark.

Outside #354 are held rod items and other equipment (`perf-armor`), automatic party detection
(which needs a party-members value), per-hook sounds, sea creature transparency, flay and
totem effects, and particle rules from the data repository.

### Not verified yet

Use `/sbu record` at a crowded Hub or Backwater Bayou pond and Crimson Isle lava with 10+
players. Enable `performance.fishing` and `measure`, fish for three minutes at each spot,
then repeat standing in the crowd without casting. Re-enable measurement for each run.
Take screenshots with filtering on and off. Check how often `getPlayerOwner()` is unknown,
which wake, splash and bubble ids appear in water and lava, whether effects land within
two blocks of their hook, and whether a named party member beside you keeps their hook.
Record FPS on, off and gain beside the preset results here. No live numbers yet.

## Distance limits (`performance.distance`)

Off by default (#441, SAFE). FPS **not measured**. This changes drawing only. Nothing leaves
the world, nothing goes to the server and nothing hidden is revealed. Boss bars are separate.
Each category has its own range. Adding decorations cannot push a player or mob out of a
shared nearest-N list or cause flicker as that list reshuffles.

### Island rules and exceptions

By default only the Hub, Dungeon Hub, Crimson Isle and Dwarven Mines use these limits.
With `where=everywhere`, other known islands also use them, with these protections.

- In Dungeons and Kuudra, all players and mobs stay in range for party members, bosses
  and starred enemies. Dungeon puzzle frames also stay in range. Stands and drops use
  their normal limits, as do frames in Kuudra.
- On the Garden, all mobs stay in range so distant pests remain visible.
- Off SkyBlock or on an unknown island, no distance rules apply.

The feature skips you, NPCs, fishing hooks, withers and ender dragons. It keeps everything
within eight blocks, including pets and summons following close by. Summons have no known
tag format. Within the **48-block mob read**, recognized bosses, your own spawns, any mob
with a recorded owner, starred mobs and matching mob names keep their entity IDs. Beyond
that read these exceptions cannot protect a body. Floating names have a separate range.

Presets and fishing filters still apply. The strictest limit wins and keep lists combine.
For example, a named friend can still be hidden by the `hide_players` switch.
Check `/sbu status` for hook health. A render failure restores drawing.

### Settings

All keys start with `performance.distance.`. Changes apply immediately to the plan.

| Setting | Default | Meaning |
| --- | --- | --- |
| `where` | `busy` | `busy` or `everywhere` |
| `players` | 32 | Other real players |
| `mobs` | 40 | Mob bodies |
| `stands` | 32 | Visible armour stands and stands wearing equipment, including heads |
| `frames` | 24 | Regular and glowing item frames |
| `items` | 16 | Dropped items |
| `name_tags` | 0 | Floating tags. When enabled, always keep tags containing ✯, ☠, “slayer boss”, “slayer miniboss” or “spawned by” |
| `keep_players` | empty | Exact player names, useful for party members |
| `keep_mobs` | empty | Parts of mob names |
| `keep_names` | empty | Extra parts of floating tags to keep when `name_tags` is enabled |

Distances are in blocks from you. Zero disables a limit, 1–7 count as 8, and the maximum
is 256 (128 for mobs). Lists use commas and ignore case, surrounding spaces and blank entries.

### Values

- `performance.distance_active` (Boolean) reports whether this island has any distance limit from this feature.
- `performance.distance_kept` (Long) counts exception IDs in its last plan.
- `performance.distance_available` (Boolean) reports render hook availability.

The hidden count combines every filter, so there is no distance-only count or FPS value.
The feature checks the island every 20 ticks, requests mob reads only when needed and updates
its handle only when limits or exceptions change. With category limits active, the platform
includes eligible living bodies and frames in its five-tick plan. Drawing still checks the
cached ID set. Turning the feature off removes its workload.

### Not verified yet

Use `/sbu record` in the Hub square, Dungeon Hub and a Crimson Isle town. At each spot keep
the same view, take a screenshot each way and compare FPS with the feature on and off.
Check that distant players, equipped stands, frames and drops disappear while nearby ones
stay. Count frames and equipped stands. Check for NPCs with version-4 UUIDs. Confirm a
slayer boss and its tag stay visible. Look for floating names left behind when bodies
disappear and try matching `name_tags` to `mobs`. Add FPS results here only after measuring.

Outside this run are an FPS measurement or built-in A/B trial, automatic party detection
outside Dungeons and Kuudra (needs a party-members value), pairing tags with hidden bodies
in the render plan, mob exceptions beyond 48 blocks, island profiles from the data repository,
armour layers (`perf-armor`), stale entities (`perf-ghost`),
distance changes to the existing presets and a HUD card.

## Dying mobs (performance.dead)

Off by default. Skip the death animation as soon as a living body reports zero health or
less. This only affects drawing. Entities stay in the world and nothing goes to the server.
Your own player, Withers and Ender Dragons always keep their animation. Armor stands never
count as bodies.

### Settings

| Under `performance.dead.` | Default | Effect |
| --- | --- | --- |
| `where` | everywhere | Follow the distance rules for mobs. Even everywhere leaves Dungeons, Kuudra, the Garden and unknown areas alone. Busy limits this to the Hub, Dungeon Hub, Crimson Isle and Dwarven Mines. |
| `tags` | on | Hide a linked floating name with its body. |
| `players` | off | Also skip other players’ death animations. |
| `keep_bosses` | on | Keep nearby bosses identified by the mob reader so you can see the kill. |
| `keep_mobs` | empty | Keep names containing any comma-separated fragment, ignoring case, as for distance limits. |

The nearby reader runs for this feature only where active and while either exception is
wanted. Its shared exceptions also spare owned, player-spawned and starred mobs.
The renderer checks health each frame, independently of the five-tick plan. With no
recorded deaths it skips tag matching. Otherwise an invisible stand showing a custom name
must be 1–4 IDs above a hidden body, within 1.5 blocks horizontally and 4 vertically.
This leaves unrelated holograms and damage numbers alone unless they meet both tests.
Links expire after 40 ticks without a sighting and clear on world change or disable.
Render failures restore normal drawing.

### Values

- `performance.dead_active` (Boolean) shows whether the area rule applies.
- `performance.dead_hidden` (Long) counts hidden deaths since startup, once per death.
- `performance.dead_kept` (Long) counts currently protected nearby IDs.
- `performance.dead_available` (Boolean) reports render hook availability.

### Not verified yet

Use the slayer fight playtest and turn the feature back on for the boss. Check slayer,
area boss and dragon deaths, damage numbers and the ID gap on each island. Some mobs
may disappear before reaching zero. Look for living mobs reporting zero in the Rift
and check the Dungeons and Kuudra exclusions. Measure FPS on and off in the same dense
fight before claiming a gain.

## Stale entities (`performance.stale`)

Off by default. On SkyBlock, this stops drawing leftovers without removing anything
from the world or sending anything to the server. Dying mobs covers the body and its
tags during the 40 ticks around death. Stale entities waits for a partner to disappear.

| Under `performance.stale.` | Default | Effect |
| --- | --- | --- |
| `enabled` | off | Enable these checks across SkyBlock |
| `tags` | on | Hide a frozen name or health tag after its body disappears |
| `models` | on | Hide a frozen player-model mob without a tag |
| `flash_stands` | on | Hide a visible, unnamed, unequipped non-marker armor stand under 10 ticks old |
| `grace` | 2 | Seconds a tag or model must stay unpaired and still (1 to 10) |

A tag is an invisible armor stand with a visible custom name. We first need to see
it 1 to 4 IDs above a living entity, within 1.5 blocks horizontally and 0 to 4 blocks
above it. The smallest ID gap wins. When that body disappears, its last sighting must
have been within 40 blocks or at zero health or less. This protects tags when distant
mobs leave tracking range. Never-paired holograms, NPC labels and damage numbers stay.

Models qualify after losing a paired tag. Even without a previous pair, a model can
qualify with maximum health above 0 and at most 40, and health of at least 1,000 and
over ten times its maximum. Riders, the local player and real players (version 4 UUID)
are excluded. Movement over 0.05 blocks from the starting point restarts the wait.
A new pair restores drawing at the next scan. Flash stands have no grace period.

One scan every five ticks reuses an ID map capped at 4,096 entries when tags or models
are enabled. Overflow discards the scan. Drawing checks the prepared ID set and checks
equipment only for young flash candidates. Hook failure restores normal drawing.

### Values

Once a second, changed values report the selected rule (`performance.stale_active`),
hook availability (`performance.stale_available`), total entities hidden since startup
including flashes (`performance.stale_hidden`) and tags and models hidden at the last
scan (`performance.stale_now`, absent at zero). There is no automatic HUD or alert.

### Not verified yet

Use the optional Stale entities playtest on Diana, dungeon and Crimson Isle mobs.
Check the ID gaps, frozen stands and whether two seconds covers respawns. Check for
bodies leaving tracking range before their tags inside 40 blocks. Compare stale
model health with live NPCs to catch false positives. Check whether 26.4 still flashes
bare stands and watch Garden scarecrows, minion displays and museum exhibits on arrival.
Compare FPS in the same crowd with the feature on and off and check `/sbu cost`.

### Not in this run

No packet-order guesses, Bleeds or Diana name matching, world removal or hiding
outside SkyBlock. Already orphaned tags and ordinary-health models need a witnessed pair.

## World clutter (performance.clutter)

Off by default. Choose which effects to hide on SkyBlock. Switches affect entities
already in view. Falling blocks still land, orbs can still be collected and sounds
still play. The client keeps all entities and sends nothing to the server.

### Settings

| Under `performance.clutter.` | Default | Effect |
| --- | --- | --- |
| `falling_blocks` | off | Hide falling blocks. Hypixel also uses them for visible effects. |
| `lightning` | on | Hide the bolt independently of the sky flash. |
| `sky_flash` | on | Prevent new white sky flashes. A flash already underway finishes normally. |
| `xp_orbs` | on | Hide vanilla experience orbs. |
| `where` | everywhere | All known islands. Choose `busy` for the Hub, Dungeon Hub, Crimson Isle and Dwarven Mines only. |
| `dungeons` | off | Allow the falling block and bolt settings in Dungeons and Kuudra. By default both stay visible as boss cues. Flash and orb settings still apply. |

### Values

- `performance.clutter_active` (Boolean) means at least one switch applies here.
- `performance.clutter_hidden` (Long) counts skipped entities and flashes since startup.
- `performance.clutter_available` (Boolean) reports the shared render hooks.
- `performance.clutter_flash_available` (Boolean) reports the optional flash hook separately.

### Cost

The existing entity hook checks one flag when off and tests entity classes when on.
No extra world scan or per-frame allocation. A set counts each entity ID once until
the world changes, the limits turn off or the set exceeds 4,096 entries. Each skipped
flash adds one. Settings and island changes apply immediately. Values refresh every
20 ticks and publish only changes. A missing flash hook leaves the other switches
working. Render failures restore normal drawing.

### Not verified yet

Try the slayer fight playtest in a thunderstorm with the release jar. Check the flash
hook, bolt and sounds separately. Record where vanilla XP orbs appear and whether
falling blocks or bolts signal attacks in Dungeons, Kuudra, Thunder, Lord Jawbus,
slayer fights, Spooky events or Diana hunts. Review exceptions after recording.
Compare FPS in the same scene with the feature on and off.

## Fire overlay (performance.fire)

Off by default because the flames warn you when you burn. Lower, fade or hide both
first-person flames on SkyBlock. Burning mobs, other players, fire blocks and
particles stay visible. Nothing changes on the server.

### Settings

| Under `performance.fire.` | Default | Effect |
| --- | --- | --- |
| `hide` | off | Skip both flames regardless of the sliders. |
| `lower` | 60 | Move down by 0 to 100% of the available travel (half a quad at 100). |
| `opacity` | 50 | Keep 0 to 100% of vanilla opacity. Zero makes both flames invisible. |
| `where` | everywhere | Choose `fiery` for the Crimson Isle and Kuudra only, keeping the warning elsewhere. |

### Values

- `performance.fire_active` (Boolean) means the current settings request a change here.
- `performance.fire_available` (Boolean) reports the optional overlay hook independently.
- `performance.fire_burning` (Boolean) tracks the player's fire state even with hidden flames.

### Cost

Settings and island changes update the selection immediately. Each tick caches
three numbers or flags. Drawing uses only primitive arithmetic. Status is checked
every 20 ticks and only changes are published. A missing hook or render failure
leaves vanilla flames in place.

### Not verified yet

Check the release jar in first person with default and custom fire textures. Watch
both flames for flicker, try hiding them and check for a strip at maximum lowering.
Tune the defaults and compare the burning value with visible flames during Blaze
slayer, lava exposure and Kuudra.

## Fire on mobs (`performance.entity_fire`) and your own name (`performance.own_name`)

Two switches without settings, both off by default and only on SkyBlock.

- **Fire on mobs** leaves out the flames on burning mobs, players and other entities, so a burning boss stays
  readable. Fire blocks, particles and the flames on your own screen ([above](#fire-overlay-performancefire))
  are not touched.
- **Your own name tag** shows your name in third person as the game draws other players' names. It stays away
  from the character in the inventory, in first person, with the HUD hidden (F1), while you are invisible and
  while something rides you.

They use the experimental `RenderLimits.hideEntityFire()` and `showOwnName()`. The first clears one flag of an
entity that is already prepared for drawing. The second lifts only vanilla's rule "not whoever the camera
follows". A missing hook leaves vanilla drawing. **Fire on mobs** and **Own name tag** in `/sbu diagnostics` show
their state.

**Not verified live:** what Hypixel puts in your own tag (rank, level), and whether a pet or cosmetic counts as
riding you and hides it. Optional playtest step `entity_looks`.
## Frost overlay (`performance.frost`)

Off by default. The game draws ice around the screen of a freezing player, on the Critter Safari in the Icy Biome, where it
covers the edges you search for small critters. Turned on, the frost is gone.

| Under `performance.frost.` | Default | Effect |
| --- | --- | --- |
| `opacity` | 0 | Keep 0 to 100% of the game's own strength. |
| `where` | everywhere | `safari` keeps the frost as a warning on other islands. |

Only the picture changes: you freeze as before, and our Cold readings stay. The strength is read once a tick; without the
hook the game draws its frost (**Frost overlay** in `/sbu diagnostics`).

Not verified yet: which other islands freeze the player this way. Glacite's cold may use it, so compare there.

## Player armor (performance.armor)

Off by default. On busy islands, skip other players' chestplates, leggings and boots,
including their trims and glint. Both kinds of helmet stay visible so you can still
recognise sets. Skins, bodies, name tags, held items, wings and first-person arms
stay as they were. Nothing changes on the entity or goes to the server.

The filter never runs outside SkyBlock. It leaves NPCs (including Garden visitors,
Rift and quest NPCs), mobs and armor stands alone because gear helps identify them.
Invisible players keep their equipment because it may be their only visible sign.

### Settings

| Under `performance.armor.` | Default | Effect |
| --- | --- | --- |
| `who` | others | Choose `others`, `everyone` or `self`. |
| `head` | off | Hide standard helmet models. |
| `chest` | on | Hide chestplates and bring capes back to the shoulders. |
| `legs` | on | Hide leggings. |
| `feet` | on | Hide boots. |
| `heads` | off | Hide skulls, blocks and other custom items worn on the head. |
| `opacity` | 0 | Percent of the armour that stays visible (0 to 90). Above 0 the piece and its trim are drawn see-through without glint. This saves no FPS. |
| `previews` | on | Keep your own gear in the inventory preview. |
| `where` | busy | Hub, Dungeon Hub, Crimson Isle and Dwarven Mines. Choose `everywhere` for all SkyBlock islands. |

### Values

- `performance.armor_active` (Boolean) means the selection applies here.
- `performance.armor_available` (Boolean) reports the armor layer hook.
- `performance.armor_players` (Long) counts loaded players covered last tick, including yourself if selected. A player can be off screen or have an empty slot.

### Cost

Settings and island changes update the rule immediately. Status is checked every
20 ticks and published only on change. While filtering others, each tick rebuilds
a reused set of player IDs. Drawing checks one flag when off. When on, a cached
mask, at most one set lookup and a bit test take constant time without allocating.

Missing armor or head hooks leave those pieces visible. A render failure restores
vanilla drawing. Without the cape adjustment the cape may float slightly. Without
the preview hook your inventory follows the world rule.

### Not verified yet

Record the Hub party step in the release jar. Check “Armor hide” in `/sbu diagnostics`
and visually verify all four hooks, including cape position and inventory previews.
Check whether any NPCs or fake players in Dungeons or the Rift have version-4 UUIDs,
which would classify them as real. Try skull, block and standard helmets before
tuning defaults. Compare FPS on and off in the same full Hub.

## Status icons (performance.status_icons)

Off by default. Turn on **Tooltip, tab, scoreboard → Potion effects** first. With that switch
off, both surfaces stay empty and both counts read zero. Enable this filter
on SkyBlock to hide long buffs until their final 30 seconds, including vanilla's
expiry blink. Short buffs and debuffs stay visible by default except Mining
Fatigue, which can persist throughout custom mining. Only drawing changes.
Player effects and the `everyday.effects` potion card are untouched.

### Settings

| Under `performance.status_icons.` | Default | Effect |
| --- | --- | --- |
| `lasting` | 30 | Hide infinite effects and timers above this many seconds (0–3600). Zero disables the timer rule. |
| `keep_harmful` | on | Exempt all non-beneficial effects from the timer rule. |
| `hide` | `mining_fatigue` | Always hide these IDs, even for debuffs or during the final seconds. |
| `keep` | empty | Keep these IDs even if also listed in `hide`. |
| `inventory` | on | Filter the inventory boxes too. Turn off for the complete list. |

Separate IDs with commas. Spaces and hyphens become underscores. The default
namespace is `minecraft:`. The filter never restores icons vanilla hides.

### Values

- `performance.status_icons_active` (Boolean) means a timer or hide list is configured.
- `performance.status_icons_available` (Boolean) reports the HUD hook. Diagnostics lists the inventory hook separately.
- `performance.status_icons_shown` and `performance.status_icons_hidden` (Long) count HUD-eligible icons kept and filtered while active.

### Cost

Settings update immediately. The tick hook resolves IDs only when the rule
changes. HUD drawing uses cached effect identities. The inventory gets a new
list only when something is hidden. Counts refresh every 20 ticks. A missing
hook leaves its surface alone and failures restore unfiltered drawing.

### Not verified yet

Record the release jar with both hooks, packed HUD rows and inventory spacing
above five effects. Check Mining Fatigue across mining islands, God Potion,
single potions, Haste and mob or boss debuffs. Record infinite and refreshed
timers, verify blindness or poison stays visible and watch a buff return at the
threshold before tuning defaults. HUD layout may reserve more space than the
filtered icons need.

Should the UI overhaul offer **Off / Important / All**, or ever show warnings
while off? That decision stays with Marc. Custom icons, duration bars, effect
names as values or triggers, island rules and night vision brightness are
outside this feature.

## Vanilla HUD fixes (`performance.hud_fixes`)

Off by default. Applies in any world. Each switch works independently.

- **Centre crosshair and attack indicator** (on). Snap the crosshair, full indicator and
  cooldown background to whole framebuffer pixels. The fill uses the background's origin.
  If the sprite and window have opposite parity, either edge is half a physical pixel from
  perfect symmetry. Ties go right and down to keep the sprite sharp.
- **Show crosshair in back view** (off). Front view stays hidden. The debug crosshair,
  spectator rules and hidden HUD stay vanilla.
- **Steady vanilla hearts** (on). Stop regeneration lift and low-health shake. Keep damage
  blinking, half hearts and the game's status colours.
- **Extra hearts as a gold count** (on). A gold `+2.5` beside the row means two and a half
  absorption hearts. All real hearts stay visible and armour stays in place. Zero adds
  nothing. If the count cannot fit, the normal extra hearts return.

Both heart switches apply only to vanilla hearts. The SkyBlock health bar keeps its own
absorption and animation. No health, targeting, attack timing or network changes.
The experimental `HudFixes` service holds the latest open request. The Boolean
`performance.hud_fixes_available` reports both mixin markers and known failures while enabled.
The short `-PsbuSlots` client test reads sprite positions, heart rows and the extra count.

## Held item (`performance.held_item`)

Off by default, SAFE. On SkyBlock, turn it on to shrink first-person items to
80% in both hands. Empty hands, maps and other camera views stay vanilla.
Use the normal settings screen. Positive sideways moves each hand outward,
including when the main arm is left.

| Setting | Range | Default |
| --- | --- | --- |
| Size | 60–120% | 80% |
| Sideways | −20 to +8 | 0 |
| Height | −5 to +20 | 0 |
| Depth | −20 to +5 | 0 |
| Swing speed | 50–200% | 100% |
| Tip forward, turn outward, roll outward | −90 to 90 degrees | 0 |
| Own size for items | 20–150% per name | empty |

**Own size for items** takes `hyperion 60, terminator 110`. A part of the name is enough and the first match counts.
It is read once per stack, not per frame. The turns go around the middle of the item.


Offsets are hundredths of a first-person view unit. Positive height lifts
the item and positive depth brings it closer. **Swing on right-click abilities**
adds local motion on a use attempt for items with a right-click or sneak
right-click ability in their lore. It reuses the observed `item.lore.ability`
pattern. The animation does not confirm that the ability succeeded.
**Ignore Haste and Mining Fatigue** uses the animation's base length for
drawing. Both switches start off.

The renderer works inside vanilla's per-hand pose. A separate visual clock
can finish after the real swing ends or finish early. Nothing changes the
player's swing state, attack cooldown, reach, block damage or packets.
Switching worlds clears playback. Hold a tool in first person before checking
**First-person held item** in `/sbu diagnostics`. Both optional hooks must
have fired. A missing or failed hook leaves vanilla drawing in place.
The Boolean `performance.held_item_available` reports the same health while enabled.

## Still hand on updates (`performance.held_still`)

On by default, no settings. Hypixel sends a tool again whenever its lore or a counter changes, and the
game answers each time by lowering the hand and raising it again, as if you had changed items. On
SkyBlock the new version now takes the old one's place without that dip, in both hands.

| Update | Hand |
| --- | --- |
| Same SkyBlock ID and unique ID, whatever else changed (lore, name, counters, enchantments, glint) | stays still |
| Item without a unique ID: only the lore changed | stays still |
| Another ID, unique ID, item type, item model or stack size, or not a SkyBlock item | animates as usual |

Drawing only. An update can still interrupt block breaking as in vanilla; this feature does not touch
that. The swing from [Held item](#held-item-performanceheld_item) also goes on through such updates.
Off SkyBlock and right after a warp the vanilla animation plays. If the hook is missing or fails it
stays vanilla too: **Still held item** in `/sbu diagnostics`.

## Smooth teleport (`performance.smooth_teleport`)

Off by default. On SkyBlock, enable it for an ease-out after an Aspect of
the End, Void or Leech jump, Sinseeker Scythe, Wither Impact or Etherwarp. Set
`duration` to 40–200 ms (80 by default). `etherwarp` starts on and covers both
the Conduit and a sneaking End or Void use with `ethermerge` set to 1. `aspect`, `wither` and
`other` (Leech and Sinseeker) switch the rest one by one. In third person the camera
glides behind you, if nothing stands between. Reduce motion and spectator view keep the instant cut.

**Aim moves immediately.** You can turn and click from the landing spot while
the picture catches up. The outline marks the block targeted from there, so it
can briefly sit off the crosshair. A second confirmed jump carries the remaining
camera offset forward. No player movement, rotation, hitbox or packet changes.

The local use signal arms one position packet for 350 ms. We check the held
catalogue ID, player, world, settings revision, look direction and ability range
(including `tuned_transmission`, with 1.5 blocks for rounding and a hard 65-block
limit). A warp discards the request. The packet has no ability name. A correction
or pad jump that coincides with a matching use and displacement could still qualify.
Late replies, jumps shorter than one block and jumps well off the use direction cut.

The 26.4 client picks before `GameRenderer.extract`. During scene extraction only,
move the camera and its culling frustum together. Chunk and entity extraction,
Smart skip and the copied render state see the same origin. Restore the live camera
before the GUI. The offset uses one monotonic time sample per active frame.
Skip blocked routes, including thin walls, using half-block occlusion samples and
a collision ray. Unloaded samples also cut. This can skip a glide near a slab or fence.

Check **Smooth teleport** in `/sbu diagnostics`. Missing hooks leave vanilla drawing
in place and a hook error disables smoothing for the session. Live checks remain
for chained jumps, thin walls, chunk edges and crowds with Smart skip enabled.

## Far terrain (`performance.far_terrain`)

Off by default. Hypixel sends only the chunks near you and the game forgets the rest. With this on, ground you have seen
stays in view: 16 chunks far by default, 8 to 32 with **Distance, chunks**. `/sbu terrain` says how much is remembered,
`/sbu terrain clear` deletes all of it.

The idea is [Bobby's](https://github.com/Johni0702/bobby) (by johni0702, LGPL-3.0-or-later). The code is our own (#1278).

**Remembered ground is only drawn.** It never enters the game's chunk store. Collision, block reads, line of sight, our
features and other mods still see it as not loaded. So an old map can never rule out a Diana guess or show a route that is
gone. Features ask `RealChunks`, which also refuses the far chunks of Bobby and similar mods.

**Each island keeps its own.**

| Where | Remembered |
| --- | --- |
| Hub, Barn, Park, Galatea, Torrhus Canyon, Gold Mine, Deep Caverns, Dwarven Mines, Spider's Den, The End, Crimson Isle, Backwater Bayou, Dungeon Hub, Jerry's Workshop, The Rift | on disk, for the next visit (switch **Keep between visits**) |
| Private islands, the Garden, Crystal Hollows, any island we do not know | until you leave |
| Dungeons, Kuudra, Glacite Mineshafts, Limbo | never |

- The Alpha network has its own files. Nothing is shown before Hypixel says which island a new world is.
- Each arriving chunk is compared with the remembered one. When most of at least twelve differ, the map was replaced:
  everything from earlier visits goes at once. A chunk that comes back shows as the server sends it.
- Files are `skyblockultimate/terrain/<island>.bin`: blocks, biomes and light only. No signs, heads, chests, mobs or names.
  At most 4096 chunks for an island, none older than 45 days. A damaged file, or one from another Minecraft version,
  starts anew. A file from before 2026-12-25 (the packing changed, #1374) is packed anew once, when the island is next visited.

**Beside other mods.** With Bobby installed ours stays off and says so in `/sbu terrain`. It also steps aside for any other mod
that hands out its own far chunks. Sodium has its own hooks; a Sodium version they do not fit switches the feature
off as a whole, and so does any missing hook in the game.

### How it draws

The renderer asks for a chunk in few places, and only those get the remembered one: `RenderRegionCache`,
`SectionUpdateTracker`, `LevelExtractor`, the light engine's reads, grass and water tint, and in Sodium
`ClonedChunkSectionCache`, `LevelSlice` and `RenderSectionManager`. `FarTerrainHook` holds what the mixins call,
`TerrainVisit` one stay in one world, `TerrainBook` (core, tested without the game) the file. Lessons:

- A chunk leaving the window is still in the game's store without light when it comes back into the window. It needs its stand-in too.
- Sodium clears a chunk's marks when the server's "forget" arrives, which can be some frames after we took over.
- The game keeps drawing what it built for a chunk that is gone, so forgetting in plain sight needs a full redraw.
- Remembered ground stays packed (#1374). A column in view holds the same bytes as the book, each section packed alone.
  A section is unpacked when the renderer reads it, on whatever thread that is, and let go after five seconds without a
  read (`FarColumn`). What a column says never changes, so two threads that unpack the same section get the same ground.
- The client thread should not unpack. The game builds a new section only when `SectionUpdateTracker.hasAllNeighbors`
  says yes, so that also waits until the writer thread has unpacked the ground around it. Sodium has no such gate: for
  it the writer thread unpacks every section daylight reaches, and the ones above and below, before the column shows.
  A section built a second time (a block changed beside remembered ground) unpacks where it is read.
- Light that the server sent in the same frame is still written to by the light engine, so a leaving chunk copies the
  layers that are not the same all over (a few at the surface) and shares one layer for each of the others.

### Checked

`-PsbuTerrain` ([testing.md](testing.md)) builds a landscape, walks off and compares pictures. Remembered ground is
the same picture as real ground, pixel for pixel, and so is its light, also when it is built a second time from the packed
bytes. Checked alone, with Sodium 0.9.4 and with Iris 1.12.4, Smart skip on (since the packing changed on 2026-12-25: alone and
with Sodium; not again with Iris, a shader pack or Bobby). With Complementary Reimagined r5.10.1 a few pixels differ (under 0.001 %). It also covers ground that changed while away, quick teleports in all directions, another world, the next visit
from disk, a dungeon and forgetting. With Bobby 5.2.18 ours steps aside and our features do not take its ground for loaded.

### Cost

Measured with `-PsbuTerrain=cost` ([testing.md](testing.md)) on ordinary Minecraft terrain: 17 x 17 chunks, laid out again
and again around a server that sends 5 chunks. A cloud machine without a graphics card, shared with other tests
(2026-12-25, #1374). Bytes and counts repeat from run to run. Times are from two or three runs each and differ up to
threefold between runs: read them as "about". "Before" is the first version (#1278), which kept every chunk in view unpacked.

| What | Before | Now |
| --- | --- | --- |
| Memory for remembered ground at 8 chunks (204 in view) | 24 to 25 MB | about 7 MB |
| ... at 16 chunks (1068 in view) | 80 to 87 MB | 21 to 24 MB |
| ... at 32 chunks (3776 in view) | 256 to 267 MB | 44 to 46 MB |
| Client thread while standing, 16 chunks | 1.8 KB a tick, about 0.07 ms | 0.2 KB a tick, about 0.05 ms |
| Switch on, nothing remembered | 1.2 KB a tick, about 0.04 ms | 0.1 KB a tick, about 0.015 ms |
| Switch off | nothing | nothing (under what the measuring costs) |
| Walking, a new chunk row every 10 ticks, 16 chunks | 36 KB and 0.3 ms a tick | 21 KB and 0.27 ms a tick |
| ... of that, one chunk leaving | 29 KB, 0.03 ms | 15 KB, 0.02 ms |
| 1068 chunks coming into view, all our hooks together | 24 to 37 ms, 0.6 MB | 16 to 26 ms, 0.9 MB |
| Sections built for them (worker threads) | 1777 | 1778 |
| The island's file read until all ground is in view | 1.9 to 4.6 s | 0.8 to 2.2 s |
| Packing a chunk (writer thread) | 0.34 ms | 0.55 ms |
| On disk and in the book, per chunk | 6.7 KB | 6.2 KB |

- **Memory** is now mostly the island's book: every remembered chunk packed, 6 KB each on this terrain (9 KB on the first
  test landscape), 25 MB at the limit of 4096 chunks, whatever the distance. A chunk in view adds about 3 KB of the game's
  own bookkeeping. About 5 MB of each number above is not ours (the test's own lines). Ground just unpacked is held for five
  seconds: right after 3776 chunks came into view the heap was 64 MB, with Sodium 104 MB.
- **What the graphics card gets** is the same as for real chunks, since the pictures are the same. Vertices in view, looking
  one way: 0.15 million with the server's 5 chunks alone, 0.4 million at 8, 1.2 million at 16, 1.9 million at 32. Sections
  drawn: 100, 250, 760, 1250. This is the cost that is left, and the test machine cannot say what it does to FPS.
- **Sections to build** are the same number as before, once for each arrival: the worker threads mesh them and each
  costs the client thread the game's own copy (about 0.02 ms and 23 KB, 3 KB of it for our stand-in chunk).
- **Changing the render distance or a far teleport** takes every chunk outside the new window at once: 18 to 37 ms and
  9 MB for about 270 chunks, once (before: 12 MB). Their blocks are copied, since such a chunk can still change.
- **With Sodium 0.9.4:** memory 9, 26 and 60 MB (before 16, 89 and 280), walking 17 KB a tick (before 33). Sodium has
  no gate like the game's, so what the writer thread did not unpack beforehand is unpacked inside Sodium's own copy of a
  section, on the client thread. That copy now takes about 0.05 ms and 42 KB a section, before 0.025 ms and 37 KB: about
  70 ms more client thread time while 1068 chunks arrive, spread over the seconds that takes. Unpacking more beforehand
  (from two sections below the lowest lit one upwards) should take most of it back and is the next step; it costs
  memory for those five seconds.
- Worst single ticks were 2 to 14 ms in every run, before and now, also while nothing happened: the machine, not the code.

**The distance setting overrules the game's render distance.** With 16 chosen, a player whose own render distance is 8
gets 16 chunks drawn wherever ground is remembered. For a feature the player switches on that is the point. For a default
it would undo a choice made for a weak PC.

**On a real graphics card** (RTX 5080, Ryzen 7 9800X3D, 1920 x 1080, with Sodium, 2026-12-25, #1458) remembered ground adds
this to each frame:

| Distance | Whole frame | Client thread | Graphics card | Sections drawn |
| --- | --- | --- | --- | --- |
| 8 chunks | 0.018 ms (noise 0.032) | 0.011 ms | 0.011 ms | 84 to 220 |
| 16 chunks | 0.029 ms (noise 0.005) | 0.017 ms | 0.044 ms | 84 to 768 |
| 32 chunks | 0.062 ms (noise 0.041) | 0.049 ms (noise 0.049) | 0.053 ms | 84 to 1,175 |

A frame of the bare test scene takes 0.16 ms, so compare the milliseconds with a real frame (6.9 ms at 144 FPS), not with
that. Two earlier runs counted frames a second and showed about 500 every time, on and off: the window held them there. So
the test no longer hands its frames to the window.

### Not verified yet

- **A slower PC**, and Sodium against the plain game on a real graphics card. Measure with `-PsbuTerrain=cost`, also with
  `-PsbuMods=<folder with Sodium>`: 8 minutes, and nothing else may use the PC.
- **Real islands on Hypixel:** how many chunks the server sends there (if it sends 8 or more, a distance of 8 adds nothing),
  how large the files get (the Hub and the Crimson Isle are built denser than this test's terrain), whether the "map has
  changed" check holds on a real rebuild, and that nothing shows in a dungeon or on a private island.
- **Video memory.** Not measured; it follows the vertices above.
- **Time until the ground stands** on arrival came out between 3.7 and 13 s here, before and now, because meshing shares
  four busy cores. On a player's PC it should be far shorter; not measured.
- **A second build of a section beside remembered ground** (a block changes at the edge of what the server sends) unpacks
  up to 27 sections on the client thread, about 0.02 ms each. Seen only as part of the walking numbers above.
- Iris, a shader pack and Bobby were not run again after the packing changed.

## Dropped item outlines (`performance.drop_outline`)

Off by default. On SkyBlock, the closest visible ground items get their exact
SkyBlock rarity colour. Existing glow wins. Unknown rarities, invisible drops
and item displays stay unchanged. The reader shares the tooltip style and
lore cache described under dropped item size.

| Setting | Default | Choices |
| --- | --- | --- |
| `min_rarity` | Rare | Common through Admin, inclusive |
| `range` | 24 blocks | 8 to 48 from the camera |
| `max_items` | 40 | 1 to 64, nearest first |

Only items in the vanilla render pass qualify. The client checks a corridor
of loaded air from the camera to the drop. Moving outside that corridor or
changing a block along it withdraws the outline immediately. After movement
the line is checked again on the next tick. Grass, water,
tight corners and fast movement can hide a valid outline. A blocked sight
line can take up to 24 ticks to retry, longer in a crowd. The server's own
glow can still show through walls. No entity flags or packets change.

The experimental `DropOutlines` service merges colours by rarity in opening
order. The newest handle sets the shared limits. Closing it restores earlier
rules. Diagnostics report availability after both extraction hooks fire.
Check real drops, rapid movement, wall placement and shader compatibility live.

## Dropped item size (`performance.drop_size`)

Off by default. On any SkyBlock island, resize the item model on the ground
around its lowest point. The usual bob, shadow, name tag, hitbox, pickup and
drawing distance stay the same. Hidden items stay hidden. No glow, label,
card, alert, sound or trigger.

### Settings

Use whole percentages from 25 to 1600. Set a rarity to 100 for vanilla size.
Above 150 the box that decides whether an item is in view grows along, so a large item does not vanish
at the edge of the screen.

| Under `performance.drop_size.` | Default | Rarity |
| --- | ---: | --- |
| `common` | 100 | Common |
| `uncommon` | 100 | Uncommon |
| `rare` | 100 | Rare |
| `epic` | 125 | Epic |
| `legendary` | 150 | Legendary |
| `mythic` | 175 | Mythic |
| `divine` | 200 | Divine |
| `special` | 150 | Special and Very Special |
| `ultimate` | 150 | Ultimate and Admin |

### Values

- `performance.drop_size_active` (Boolean) means at least one setting differs from 100.
- `performance.drop_size_available` (Boolean) reports the renderer and state hooks,
  checked every 20 ticks. A hook failure restores vanilla drawing.

### Cost

A changed plan builds one scale table. With no rules, extraction just resets
the scale. Otherwise each entity caches its stack reference and rarity, including
unknowns. A replacement stack gets a fresh read. A recognised
`hypixel_skyblock` tooltip style wins, then ItemBridge checks lore for stacks
with a SkyBlock ID. Unreadable items keep vanilla size. The cache clears on a
world change, when rules end or above 2,048 entries.

### Not verified yet

Check boss drops, dungeon secrets, fishing and other players' drops live.
Count how many lack usable rarity data. Check shop and island displays,
screen-edge popping at 300% and whether the defaults feel right.
`/sbu record` does not capture dropped items.

## Full bright (`performance.full_bright`)

Off by default (asked for by Marc, 2026-12-29). Every place gets at least the chosen light, without a Night Vision effect.
The key **Full bright on or off** (Options, Controls; no key set at first) flips the feature's own switch, so key and
settings screen always agree and the choice is kept. There is no card, alert or chat line.

| Under `performance.full_bright.` | Default | Effect |
| --- | --- | --- |
| `strength` | 100 | The least light anywhere, 10 to 100%. Brighter places stay as they are. |

One optional hook (`FullBrightMixin`) raises the ambient light the game works out for its light texture once a tick, and
takes back the darkening of a boss bar. The player's own brightness option is never read or written. Switching fades over
five ticks. Darkness and blindness effects stay, and so do fog and the color of the sky. It works on SkyBlock only.
Other features ask for light with the experimental `RenderLimits.fullBright`; the strongest request wins. It adds to
[Night Vision](#night-vision-performancenight_vision): the brighter of the two shows. Without the hook the game lights the
world as always (**Full bright** in `/sbu diagnostics`).

Hypixel's Allowed Modifications page lists brightness and gamma changes that let you see in darker areas (checked 2026-12-29).

The game test (`render_limits`) presses the key at night and measures the picture; it also passes beside Sodium 0.9.4.

**Not verified:** shader packs. Most of them work out light on their own and may ignore this.

## Night Vision (`performance.night_vision`)

Off by default. Open `/sbu settings night` to change how much brightness an existing
Night Vision effect adds on SkyBlock. One optional hook adjusts the intensity used by
both the lightmap and fog for the local player. A missing or failed hook leaves vanilla drawing in place.

| Under `performance.night_vision.` | Default | Effect |
| --- | --- | --- |
| `strength` | 60 | Normal brightness percentage. Zero removes the contribution of Night Vision. |
| `dark_strength` | 100 | Brightness percentage on the listed islands. Both strengths accept 0 to 100. |
| `dark_islands` | `crystal_hollows, glacite_mineshafts, deep_caverns, dungeon` | Comma-separated IDs or modes such as `mineshaft`. Clear for one strength everywhere. |
| `fade` | `smooth` | Replace the final ten seconds of flicker with a steady level followed by a linear fade. Use `hold` for steady brightness until expiry or `vanilla` for scaled flicker. |
| `fade_seconds` | 3 | Length of the smooth fade, 0 to 10 seconds. Zero holds until expiry. |

Infinite effects stay steady. At 100% with `vanilla`, the rule switches off.
There are no alerts or built-in widgets. The feature publishes three values for custom use.

- `performance.night_vision_active` (Boolean) indicates a change is requested here.
- `performance.night_vision_available` (Boolean) reports hook health.
- `performance.night_vision_strength` (Long) is the last drawn percentage, absent without a sample.

**Cost.** Settings and island changes select the rule. Status publishes changes every
20 ticks. The platform caches one rule per tick. Each active local render call uses
one effect lookup and allocation-free arithmetic.

**Not verified yet**

- Check the Night Vision Charm, potions, God Potion and whether Mining Speed Boost grants
  the effect. Record infinite versus refreshed durations. If refreshes land in the final
  fade and cause repeated dips, consider `hold` as the default.
- Compare 0% with no effect in both lightmap and fog colour.
- Check all four dark islands and whether Dwarven Mines tunnels belong on the list.
- Test with Skyblocker installed. Both mods wrap the same return value.

**Not in this run**

Light without an effect is [Full bright](#full-bright-performancefull_bright). Light-level detection, a dedicated command, [Crimson Isle sky changes](#sky), Conduit Power and water vision are outside this feature.

## Sky

Enable `performance.sky` to hide clouds or reduce the sky brightening from an existing
Night Vision effect. Both controls start off with the feature disabled.

| Under `performance.sky.` | Default | Effect |
| --- | --- | --- |
| `enabled` | false | Apply the two lists on SkyBlock. |
| `cloud_islands` | `dwarven_mines, crystal_hollows, glacite_mineshafts, dungeon, dungeon_hub, kuudras_hollow` | Skip vanilla clouds here. Elsewhere your video setting stands. |
| `night_islands` | `crimson_isle` | Reduce Night Vision in sky and fog here. |
| `night_brightness` | 25 | Percentage of sky brightening kept, from 0 to 100. At 100 Sky leaves it unchanged. |
| `color` | empty | A hex colour for the sky above the horizon, such as `203060`. Fog keeps its own colour. Only skies that the game colours change, not the End. |
| `color_islands` | `all` | Where that colour applies. |

Use comma-separated island IDs or live modes such as `mining_3`. Case and surrounding
spaces do not matter. Use `all` for every known SkyBlock island or clear either list
to disable that part. Unknown islands keep vanilla drawing.

Sky multiplies the current Night Vision intensity in air fog only. It follows the
effect through expiry and composes with [Night Vision](#night-vision-performancenight_vision).
For example, 60% strength and 25% sky brightness give 15% in fog and leave blocks at
60%. Water, lava and the lightmap are untouched. SkyOcean's sky adjustment also
multiplies with ours when both apply. Shader packs can draw their own clouds or sky
outside these hooks.

The Boolean values `performance.sky_clouds_hidden` and `performance.sky_darkened`
show which rules apply here, even without an effect. `performance.sky_available`
requires both hooks. Diagnostics lists Clouds (seen in a frame) and Sky fog (mixin
applied, since the call needs Night Vision) separately. A missed hook leaves that
part vanilla. There is no polling substitute for a draw call.

**Cost.** Lists are read on activation, island changes and edits. Only a changed
rule updates the handle. Health is checked every 20 ticks. Rendering reads cached
primitives without allocations. No FPS gain has been measured.

**Not verified yet.** Check which default islands actually show clouds, whether 25
looks right and whether Kuudra's Hollow needs darker fog too. A Nether-style Crimson
Isle would change across the whole sky. An overworld sky disc has its own colour,
so only the horizon may change. Check Sodium and Iris on 26.4 with shaders. Only
26.2 compatibility was inspected. Use the optional Crimson playtest step.

## Less fog (`performance.air_fog`)

Off by default. Moves the haze in the air farther away on the islands you list.

| Under `performance.air_fog.` | Default | Effect |
| --- | --- | --- |
| `islands` | `crimson_isle` | Island ids or live modes separated by commas, or `all` |
| `distance` | 256 | Blocks the air stays clear for, 96 to 512 |

Only the haze moves, and only outwards. The fog at the edge of the render distance stays, so ground that is not
loaded stays hidden. Blindness, darkness, water, lava and powder snow have fog of their own that this never touches,
and a boss bar that asks for world fog keeps it. Dungeons, Kuudra's Hollow and unknown islands are never changed,
also with `all`. Rain haze on a listed island moves too.

The rule is `RenderLimits.clearAir(blocks)`, drawn by the optional `AirFogMixin`. Without it the game's fog stays.
`/sbu diagnostics` shows **Air fog**. **Not verified yet:** the look on the Crimson Isle, Sodium and shader packs,
which draw their own fog. Playtest step `slayer_view`.

## One room only (`RenderLimits.Local`)

Not a setting of this pack: features ask for it where a puzzle needs it (Dance Room, Mirrorverse parkour,
Craft Room, Wilted Berberis, Living Metal). `Limits.of(Local...)` takes boxes whose other players are not drawn
with names that always stay, points whose particles are not created, and whole titles a card already shows.
Rules of several features add up; a kept name wins over every box. Players are planned every five ticks with the
other entity rules. A title is judged once, not each frame. A particle costs one distance check per point, and only
while there are points. Particle readers (`ParticleSent`) still see everything.

Fishing totems use one typed point. Hotspots and wormholes use one `Spot` per
drawn ring with a positive `ringRadius`. Here `radius` is the distance from the
rim in three dimensions. A height and type check precedes the square root.
This keeps the centre clear without checking every line segment.

The title hook (`TitleMixin`) is optional: without it titles are drawn as usual. `/sbu status` and
`/sbu diagnostics` show **Room cleanup**. Check: `:platform:runClientGameTest -PsbuSlots`.

## Particle filter (#457, `performance.particles`)

**SAFE, off by default** on all SkyBlock islands until measured in game. Filtering skips
client particle creation. Nothing changes on the server and no command is sent. Packets
identify a type and position but no owner. Distance to you or your own bobber is a proxy
for your effects. It cannot identify a distant ability as yours.

### Categories and profiles

These are **unverified starting percentages kept**, balanced / strong. The nine groups
describe appearance. The ids come from the vanilla 26.4 registry, checked with `javap`.
The named examples do not establish which effects Hypixel uses.

| Custom setting | Examples | Busy | Combat | Garden | Other |
| --- | --- | ---: | ---: | ---: | ---: |
| `explosions` | Explosion, emitter, flash | 60/30 | 90/75 | 80/50 | 85/55 |
| `smoke_fire` | Smoke, flames, lava pops, ash | 50/20 | 80/50 | 65/30 | 75/40 |
| `hits` | Crit, damage indicator, sweep | 50/20 | 85/60 | 75/40 | 80/50 |
| `spells` | Witch, enchant, portal, end rod, dragon breath | 70/40 | 100/100 | 90/70 | 95/75 |
| `dust` | Coloured dust, transitions, dust plume | 60/30 | 100/100 | 85/60 | 90/70 |
| `puffs` | Poof, cloud | 60/25 | 80/50 | 60/25 | 75/40 |
| `hearts_notes` | Heart, note, villager reactions | 75/40 | 90/60 | 80/45 | 85/50 |
| `ambient` | Drips, spores, leaves, fireflies, rain | 20/5 | 30/10 | 20/5 | 40/15 |
| `blocks` | Server block, block crumble, dust pillar, falling dust, item | 75/40 | 100/85 | 30/5 | 90/60 |

Busy covers `hub`, `dungeon_hub`, `crimson_isle`, `dwarven_mines` and `mining_3`.
Combat covers `dungeon`, `kuudra` and `kuudras_hollow`. Its presets keep spells and dust
at full strength for possible boss warnings. Garden covers `garden`. Other includes
unknown islands. Custom shares apply on every island.

### Settings

Prefix each name with `performance.particles.`. All numeric defaults need field testing.

| Name | Default | Behaviour |
| --- | --- | --- |
| `enabled` | false | Enable the filter on SkyBlock |
| `preset` | balanced | balanced, strong or custom |
| Nine category settings above | 100 each | Custom only, 0–100% kept |
| `keep_near` | 4 | 0–16 blocks from the closer of you and your hook. Zero disables near protection for ordinary particles |
| `far_distance` | 0 | Off at zero, otherwise 16–128 blocks. Values 1–15 count as 16. Beyond this, even uncategorised types can be hidden |
| `far_where` | busy | Busy only, or everywhere including combat |
| `block_bursts` | profile | keep, others (outside the near radius), all (even nearby), or profile. Profile keeps bursts outside the Garden. On the Garden it hides others in balanced and custom, all in strong or a storm |
| `cracks` | false | Hide client mining cracks at any distance |
| `never_hide` | empty | Comma-separated ids. Bare names use `minecraft:`. Case and blank entries are ignored |
| `protect_watched` | true | Add types watched by active helpers such as Diana, Wishing Compass, pests and Invisibugs |
| `storm` | true | Take the lower of the selected and strong share per category during a storm |
| `storm_rate` | 1500 | 200–20000 particles/s. Stay at or above this rate for one second to enter |
| `storm_linger` | 10 | 0–60 seconds continuously below the threshold to leave |

Watchers see particles before filtering. Fishing rules run first and retain their own
counters. Within general limits, the combined safety list wins even over another feature's
hidden ids. Nearby particles skip this filter's distance and share checks. Existing
`performance.limits` hidden ids and global percentages still apply there and in combat.
Both percentages use the same random draw, so the stricter share wins. Unknown distances
skip both distance tests. Client block effects have separate controls.

Every ten ticks the feature checks the profile, watched types and storm state. It rebuilds
only on changes or settings edits. The render path uses cached type ids, hash lookups,
distance when needed and one draw, with no new per-particle entity scan. The optional
block hook fails open independently. Check `/sbu status` for hook markers and cumulative
drops. The marker reports the mixin class, so verify both injections in game.

### Values and triggers

The hidden **Particles** card shows the profile (with "many particles" in a storm), hidden particles a second and
share, block effects/s, protected type count and relevant missing hooks. It sits below
Crowded fishing spot. Values use the prefix `performance.particles_`.

- `active` means this feature has rules applied. `profile` is busy, combat, garden or other.
  `storm` indicates the stronger table and `protected` counts distinct watched and manual exemptions.
- `seen_per_second`, `dropped_per_second` and `share_dropped` use cumulative counters
  over up to five seconds. Seen counts all creation attempts while general limits are
  active, including those later filtered by fishing. Drops count the combined general
  rules only. The percentage clears with no attempts. Counter decreases reset the window.
- `block_effects_per_second` counts skipped bursts and crack calls, each as one effect.
  `available` covers the existing entity, particle and sound hooks. `block_hook` reports
  the independent block hook. `needs_block` updates the card when a setting requires it.

`performance.particles_storm` fires once with `rate` and `island`.
`performance.particles_calm` reports `seconds` and `peak_rate`. Neither emits chat, alerts or sounds.

### Replay benchmark

**Decision cost and share dropped only. FPS remains unmeasured.** On 2026-12-17, Windows 11,
Ryzen 7 9800X3D, Microsoft OpenJDK 25.0.1, `ParticleStormBenchmarkTest` replayed 1,000,000
synthetic attempts (seed 457) under each rule set. Each cell gives ns/decision and % dropped.

| Scene | None | Balanced-like | Strong-like |
| --- | ---: | ---: | ---: |
| Hub, 400k abilities and cues at 2–40 blocks | 3.17 / 0.00% | 14.24 / 34.05% | 13.51 / 59.61% |
| Garden, 300k attempts, 80% server blocks at 2–12 | 3.52 / 0.00% | 13.74 / 48.06% | 9.72 / 66.92% |
| Dungeon boss, 300k attempts including explosions and dust at 2–30 | 3.32 / 0.00% | 13.44 / 3.72% | 12.91 / 9.29% |

The test supplies literal maps, precomputed distances and draws. It protects hearts and
the nearest four blocks, checks weighted drop predictions within 0.5 percentage points
and requires zero drops with no rules. After three warm-ups it times the decision loop
with `System.nanoTime` and checks a loose 2 µs mean ceiling. Timing varies. This excludes
the Minecraft hooks, distance calculation, actual particle creation and rendering.

### Not verified yet

- Identify live ids for Hyperion-style explosions, armour trails, mage beams, farming,
  Dwarven Mines and Dungeon boss effects. Separate server block particles from client bursts.
  Check for spell and dust telegraphs and confirm the four-block radius preserves local effects.
- Log live rates in a busy hub, while farming and during a boss fight to tune the storm threshold.
  Check that both `BlockEffectsMixin` injections apply in the shipped jar and cracks can be
  hidden while the breaking sound still plays.
- `/sbu record` cannot capture particles today. Manually compare off, balanced and strong
  with fixed position and view in the hub square, Garden while farming, Dungeon Hub and
  a boss fight. Keep other limits constant. Write FPS here before changing the default or verdict.

Outside #457 are kill, named boss or item timing rules, proximity to a known head or mob,
fireworks (`createFireworks` bypasses the hook), data-repository profiles, a built-in FPS
A/B trial, changes to the existing light or strong limits and other area hiders.
Combat handles [Slayer fight cleanup](combat-fishing.md#slayer-fight-cleanup-combatslayer_cleanup).
See [Clean dungeon view](dungeons.md#clean-dungeon-view-dungeonscleanup) for Catacombs props, explosions and the optional ending scene.

## Thin whip trails (`performance.whip_trails`)

Off by default on every SkyBlock island. Choose Flaming Flay, Soul Whip or both and a
radius from 1 to 64 blocks (16 by default, inclusive, measured from your feet).
This includes your own swings. The packet has no owner and another player can
swing beside your eyes during the same second as your own weapon use.

The filter keeps the first two points. From the third point on, three successive
distinct positions for that weapon must fall within 100 ms, with steps of at most
two blocks in nearly the same direction (about 18 degrees). A bend or a pause can
leave extra dust visible. An unrelated line with the same signature can still match.
Sounds, damage and other particle types are untouched.

The signature comes from SkyHanni's `FlamingFlayHider.kt`. Server dust must have zero
count and speed one on all axes. Spread channels allow 0.00001 rounding error around
red or yellow for Flay and RGB (59,13,8) or (1,1,1) divided by 255 for Whip.
The optional packet and particle engine hooks keep both packet and creation observers
working. Only the matching options instance at that packet's position is filtered
before engine insertion. Without the hooks dust stays visible. Check **Whip trails**
in `/sbu diagnostics` for state and cumulative filtered particles.

**UNVERIFIED** on today's server. Use the optional Hub playtest to check both weapons,
colours, number and spacing of points per swing, and overlapping swings. Ownership
remains unverified.

## Hide close particles (`performance.close_particles`)

Off by default on every SkyBlock island. In first person, hide effects created within 1.5 blocks of the
camera, including the boundary. Set the radius from 0.5 to 4 blocks. Third person, effects without a
position and client block bursts are untouched. Particle readers still receive both packets and creations.

This rule keeps types watched by active helpers (checked every ten ticks), plus dust and spell groups
in dungeons and Kuudra. Add your own exceptions under **Keep near my eyes**, for example
`crit, minecraft:flame`. Case and surrounding spaces do not matter. Other rules still apply independently.
The particle filter's near protection applies only to that filter, and worn dye uses its own radius.
`/sbu status` counts first-person particles hidden by both rules together. Live check pending.

## Keep dye out of my eyes (`performance.dye_particles`)

Off by default. While you wear armor with a Sludge, Spirit or Spooky dye, its flames, bubbles or souls are not drawn within
`distance` blocks of your eyes (2 by default, 1 to 5), in first person only. In third person, further away and for everybody else they
stay. Only the kind that belongs to a dye you wear is touched, so other bubbles and flames near your eyes go too while you wear that dye.
Features that read particles still see all of them. Switched on while the armor card runs, it begins with your next armor or island change.

**UNVERIFIED**: which particle each dye gives off comes from SkyHanni's open pull request 6697 (`copper_fire_flame`, `bubble`, `sculk_soul`).
A wrong one only means that nothing is hidden. The dye is the item's own `dye_item` field.

## Clear view of NPCs (`performance.quiet_npcs`)

Off by default. Players whose feet are within `distance` blocks (2 by default, 1 to 4) of an NPC are not drawn, and their pets go with
them, so the Banker is not buried under a crowd. It works on every island except your own, the Garden, dungeons and Kuudra.

- An NPC is a place with the line `CLICK` under a name (**VERIFIED**, live recordings of 2026-12-17). Signs such as `CLICK TO JOIN` do not count.
- **Drawing only.** The game still has the hidden players where they stand, so nothing about a click changes: a player between
  you and the NPC still takes it. Step aside as before.
- Your party always stays. It asks Hypixel's own party packet once per lobby and hides nobody before the answer, or for two seconds.
- We know no friends list, so friends outside your party are hidden like others.
- A nicked player stays drawn, so somebody of your party who is nicked is never hidden by mistake.

## Horsezooka (`performance.horsezooka`)

Off by default, Rift only. While the Horsezooka is in your main hand, horses within
`performance.horsezooka.distance` blocks (default 16, 4 to 48) that nobody rides are not
drawn, so you see what you aim at. Rendering only: the horses are still there, can still be hit
and still stop a shot. It adds no card, alert or value.

- A horse carrying a player or mob stays. An armor stand sitting on it, as labels do, does not count.
- Only `minecraft:horse` is hidden, not donkeys, mules or undead horses. A label that is its own
  armor stand stays.
- Everything is back in the next frame after a swap, a drop, a death or a warp.

The feature opens the experimental `RenderLimits.hideUnridden` rule only while the item is held.
The client then picks the horses once a tick and each frame looks up ids. If the entity hook
is missing or fails, horses are drawn as usual. **Unridden animals** in `/sbu diagnostics`
shows the state and how many are hidden now.

The item id and the horse type come from SkyHanni's `RiftHorsezookaHider.kt`. **Not verified
live:** whether the fired horses should be hidden too, and whether names stay floating. Use the
optional Rift playtest step `horsezooka`.

## Stereo Pants (`performance.stereo`)

Off by default across SkyBlock. Turn it on to silence other players' Stereo Pants locally.
It sends nothing and adds no card or alert. Features listening for notes still receive them.

| Setting under `performance.stereo.` | Default | Effect |
| --- | --- | --- |
| `who` | `others` | Keep your own tune, use `everyone` to mute both, or `self` for yours alone. |
| `range` | 5 | Distance in blocks from the sound to the wearer's feet, adjustable from 2 to 8. |
| `glass` | false | Include glass placement, as SkyOcean does. This can silence real glass placement too. |

Each harp, bass, snare, hat or bass drum note must start at a block centre.
The nearest wearer of `MUSIC_PANTS` within range decides whose tune it is. Ties play.
A player seen wearing the pants still counts at their current position for one second
after the last sighting, to catch trailing notes. **A real note block within range of
a selected wearer can also go silent.** The sound carries no way to distinguish it.

Only matching centred plays need a player scan. The client checks cached leggings data
within 16 blocks, skips spectators and drops recent sightings on level changes or when
the last rule closes. No per-tick equipment scan. Every 20 ticks the feature updates
`performance.stereo_available` (hook health), `performance.stereo_muted` (session plays
stopped) and `performance.stereo_muted_total` (profile). Counts include optional glass.
Warps keep the session count and start a new reading from the playback counter.

### Not verified yet

Use the optional Hub step `stereo_mute` to check block centres, the five instruments,
whether fast runners need more than five blocks and whether glass belongs to the tune.
Check Melody's Harp, Simon Says and the Moonglade beacon beside a wearer on the live server.
