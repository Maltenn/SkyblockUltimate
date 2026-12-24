# Review round 13 (2026-12-24): shader packs, and Reliable Recipe Viewer

Read after it merged: PR #1273 (Iris shader packs, #1272). Also one more try at the open item of the
[stress test](../2026-12-23/stress-test.md). Issue #1275. Not checked on live Hypixel.

## Shader packs

| Question | Answer |
| --- | --- |
| No Iris | Its API class is looked up once and not found; marks keep the depth the game chooses. One test on a field per frame. |
| Iris without a pack | Iris answers "not in use" while it draws in the vanilla way, so nothing of ours changes. |
| Pack switched while playing | Asked every frame, so the next frame follows. While Iris reloads it has no pipeline and answers "not in use". At worst marks behind walls are missing for that one frame. |
| Iris changes its API | Any failure counts as "no pack", is remembered, and `/sbu status` says so. |
| What our depth flag touches | Only the depth used by things drawn through walls. Nothing else in the game's drawing reads it. |
| Smart skip in the shadows | Iris draws shadows after our skipping has ended, so nothing is left out of them. |
| Slot lock key H | No other default of ours, the game, Iris, JEI or REI. |

Fixed: the settings text still said "Press K on a slot". It names the slot lock key and its default H now.

Run again here with what PR #1273 had not tested: **Iris 1.12.5, OpenGL (software) and Complementary Reimagined r5.10.1**.
94 checks passed and 1 failed (below): shadows are the same with Smart skip on and off, every mark shows in the open and
through walls, and marks that walls must hide stay hidden, with the pack on, off, and on again in one run.

One picture without the pack differs, in a line of 25 x 1 pixels at a player head. The game itself draws that stray
skin-coloured line on the software renderer; with Smart skip it is gone. Marc's graphics card showed no difference in the same view.

## Reliable Recipe Viewer

Its item list now flows around our search box, buttons and cards, like those of JEI and REI (`SbuRrvPlugin`, through its
own API). The first try had no effect because `RecipeAccess` was only connected when JEI or REI was installed, so we always
answered "no cards". The one-minute slot test (`-PsbuSlots`) now checks that answer without any viewer. With version 9.0.4
installed all 506 of its checks passed, and pictures show the list beside, above and below a card, never under it.
