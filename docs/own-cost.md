# What the mod itself costs

[performance.md](performance.md) is about drawing less of the game. This page is about our own
work on the client thread, and how to keep it small. Issue #795.

## Measure

`./gradlew :bench:run` (about a minute, no Minecraft; add `-PskipPlatform` without Fabric access)
replays the live recordings through every feature, wired as in the game, and prints the mean and
worst time and the allocated bytes per kind of work. `-PsbuJfr` also writes `bench/build/bench.jfr`,
a Java Flight Recorder file that shows which feature the time went to. It then replays once more with
`CostMeter` on and lists the costliest features, HUD cards and chat patterns per kind of work, and
prints how much memory is kept after each of eight more rounds with new players and mobs. The numbers depend on the
machine: compare two runs on the same one, and never copy them as FPS claims.

`./gradlew :platform:runClientGameTest -PsbuCost` (a few minutes, needs a display) puts the HUD,
pause menu, chat, a tooltip and a SkyBlock menu on screen in every look and writes `COST` lines to
`sbu-gametest.txt`: the time to sort the frame's elements into layers and to build their vertices,
with the element, text and vertex counts. The counts do not depend on the machine, so compare those
first. `-PsbuJfr` records the client game test with Java Flight Recorder.

In the game, `/sbu cost` measures ten seconds of play and lists what our features and drawing took of
every second.

## The budget

`BudgetTest` (in `:bench`, part of `./gradlew build`, about 25 seconds) fails when one feature costs
more than its share per tick, frame, chat line, mob update, sidebar, tab list, menu, slot marks or
tooltip. The limits are in `Budget`. Allocated bytes are the real check, since they hardly depend on
the machine; the time limits are about ten times what is normal and only catch disasters. Over
budget? Make the feature cheaper with the rules below. Raise a limit only when the work is really
needed, and say why in the pull request.

A frame at 144 FPS has 7 ms. Work that comes with a packet or a tick lands in one frame, so its
worst case matters more than its average.

## Results (cloud machine, 4 cores, every feature on)

| Work | 2026-12-21 before | after | Why |
| --- | --- | --- | --- |
| 60 mobs with name tags, 5 times a second | 499 µs, 215 KB | 131 µs, 106 KB | each tag text is matched once while it shows (`TextMemo`) |
| Island change | 21.8 ms, 9.5 MB | 11.5 ms, 2.3 MB | the chat pattern list was rebuilt per pattern (hundreds of times); the collection log's data was parsed again |
| Joining or leaving | 8.1 ms, 3.0 MB | 3.5 ms, 0.5 MB | same |
| HUD frame with nothing changed | 1.2 µs, 0 bytes | same | already cached |
| Slot marks in an open menu, nothing changed | 6.7 µs, 6.7 KB | 1.6 µs, 0.9 KB | answers are kept per item stack |
| Slot marks after a tick | 18.4 µs, 16.8 KB | 12.2 µs, 10.8 KB | same |
| Pet leveling per menu open / update / close | 3,923 / 3,985 / 3,911 B | no menu listener | Rank candidates on activation, price updates and Pets panel reads. Inventory updates only record pets. |
| Minion helper per tab list | 11,341 B | 3,923 B | Reuse parsed rows with the current pattern and keep tier strings in a table. |
| Supercraft presets per menu update | 4,491 B | 1,369 B | Reuse collection matchers within a read and skip target tooltips for an empty plan. |
| Supercraft max per menu update (expanded report) | 152 B | 6 B | Check the recipe title anchor before allocating a matcher. |
| Minion helper per menu update (expanded report) | 1,979 B | 1,374 B | Reuse tier strings and look up the learned requirements map once per page. |
| Slot text after a tick | 981 B | 772 B | Check the sack title and minion ID literals before matching. |
| Hoppity after a tick | 733 B | 3 B | Skip milestone matching in unrelated menus. |
| NPC resale per tooltip | 5,452 B | 203 B | Check cost and click literals first and only inspect chocolate payments on candidate trades. |
| Cookie and Bits per tooltip | 1,662 B | 69 B | Skip the cost expression on unrelated lore. |
| Reforge advice per tooltip | 1,834 B | 1,362 B | Check for the reforge wording before matching and skip the detail stream on empty results. |

The item rows use bytes per event from a Windows replay on 2026-12-21. The meter divides
each feature's allocations by all events of that kind. Total tooltip allocations fell from
13,127 to 5,747 B. Concurrent builds made timings noisy. The literal checks apply only to
built-in expressions, so remote corrections can still change the wording.

**Everyday results (Windows, JDK 25, 2026-12-21).** Mean client time and allocated bytes per
work item in the same replay, all features enabled. The owner report was expanded locally for
the second run. Busy chat includes synthetic lines and charges synchronous collection-log work
to the drop listener. The party cooldown cleanup has no comparable active-party sample.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Quick navigation, menu open | 21.19 µs, 15422 B | 4.03 µs, 1184 B | Reuse validated buttons for the same settings and island |
| Quick navigation, contents | 16.22 µs, 15458 B | 1.89 µs, 829 B | Check title and menu type without rebuilding the button set |
| Weather, tab list | 19.19 µs, 15214 B | 15.08 µs, 3034 B | Scan each tab snapshot once and memoize inline matches |
| Weather, sidebar | 4.06 µs, 2958 B | 2.93 µs, 565 B | Memoize candidate lines before combining their readings |
| Spooky Festival, sidebar | 0.68 µs, 476 B | 0.61 µs, 28 B | Reuse the matcher until the live pattern changes |
| Profile icons, tab list | 11.03 µs, 1590 B | 7.88 µs, 373 B | Memoize parsed names and badges, refresh recall timestamps |
| Extra stats, tick | 0.50 µs, 165 B | 0.04 µs, 3 B | Skip identical speed and vitals polls |
| Active effects, tick | 0.53 µs, 122 B | 0.35 µs, 88 B | Select rows and next timer together, skip empty timer streams |
| Rare drops and collection log, busy chat | 16.63 µs, 7453 B | 12.98 µs, 2144 B | Size the history buffer once per save, reuse slot keys, empty rows and name lookups |

### Mining results (Windows, JDK 25, 2026-12-21)

The full replay prints only eight owners per workload. A separate local probe isolated
one feature at a time in ReplayHarness, or called the named helper for the last three rows.
Each cell gives **mean µs / worst µs / bytes per operation**. Three paired runs used 10,000
warmups and 10,000 measured calls each. Means and allocations are medians across runs.
Worst is the single slowest call across all runs, including pauses on a busy machine.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Goblins idle | 1.606 / 3017.7 / 2880 | 0.421 / 969.8 / 2 | Reuse primitive IDs, defer membership checks until a spawn |
| Goblin Raid sidebar | 4.905 / 10838.4 / 11464 | 0.772 / 2232.3 / 624 | Reuse the five pattern results per line |
| Raid highlights | 8.286 / 10063.5 / 11281 | 3.589 / 11576.7 / 688 | Reuse name matches while reading current boxes |
| Raid plus personal goblin search | 6.868 / 6751.7 / 20360 | 3.225 / 23475.4 / 1064 | Reuse goblin kinds and index only the previous IDs |
| Two open kill commissions | 3.346 / 3717.6 / 1448 | 2.739 / 3295.5 / 477 | Reuse name matches until the jobs or progress change |
| Mithril Gourmand sidebar | 2.303 / 5600.2 / 4832 | 1.306 / 4349.4 / 583 | Remember remaining and personal counts per line |
| Cold sidebar | 0.913 / 1567.5 / 2305 | 0.552 / 5069.6 / 560 | Remember levels and misses per line |
| Empty Forge over 20 ticks | 1.039 / 999.6 / 1008 | 0.737 / 3296.4 / 320 | Skip updates until the widget changes |
| Ruby price advice | 5.852 / 35950.4 / 2816 | 3.475 / 24295.9 / 1038 | Reuse labels and the formatter, refresh quotes |
| Unchanged pity snapshot | 0.293 / 54.1 / 640 | 0.122 / 26.2 / 112 | Reuse ordered block estimates until weights or remaining pity change |
| One chest, scan and queries | 1.711 / 7605.1 / 1533 | 0.336 / 1428 / 282 | Share the active list and scan it directly for nearest and soonest |

The mob update repeated 60 bodies with 11 distinct names including one Superprotectron.
Sidebar events repeated 15 unrelated lines. The chest had no known block. These cases
measure steady reuse. Unique text and changing targets still cost a fresh read.
In the all-feature replay, bytes per tick went from 1,722 to 1,680 and bytes per scoreboard
from 14,989 to 15,128. Those totals include other modules.

### Screen results

### Combat results (Windows, JDK 25, 2026-12-21)

Mean per owner in the first and last replay, with the owner print limit temporarily expanded.
The 60-mob replay has no configured highlight names, owned boss or summons. Allocations were
consistent across repeats. Times varied under load, with some means higher in the last run.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Mob health, 60 mobs | 28.00 µs, 13,925 B | 22.40 µs, 7,420 B | Reuse health readings and bar strings. Index tags once per update. |
| Mob highlights, 60 mobs | 6.42 µs, 11,000 B | 0.46 µs, 0 B | Parse filters on edit and skip empty filters. |
| Special mobs, 60 mobs | 7.10 µs, 7,641 B | 9.21 µs, 3,381 B | Reuse the last family minimum and skip unrelated tags. |
| Boss highlight, 60 mobs | 2.54 µs, 192 B | 0.51 µs, 0 B | Find the first owned boss in one loop. |
| Summons, 60 mobs | 2.87 µs, 576 B | 0.82 µs, 0 B | Skip sorting when there are no live or pending summons. |
| Bestiary, menu contents | 47.88 µs, 112,248 B | 58.53 µs, 6,154 B | Reset matchers per line and read following counts only where needed. |
| Slayer rewards, slots after tick | 1.53 µs, 1,427 B | 1.48 µs, 0 B | Classify the title once and skip unrelated slots. |
| Wrong slayer, slots after tick | 1.12 µs, 676 B | 1.65 µs, 6 B | Reuse the title match while the title and pattern agree. |
| Kuudra supplies scan* | 26,045 B | 3,950 B | Remember drop and ballista tag matches. |
| Kuudra spots scan* | 17,280 B | 1,976 B | Remember open and filled tags. |
| Kuudra crate priority scan* | 8,736 B | 2,091 B | Remember receipt tags after the fall. |
| Kuudra build scan* | 36,984 B | 2,069 B | Remember progress and pile text, then merge current positions. |

\* The replay misses these Kuudra phases. A separate local allocation probe used 60 distinct
unchanged zombie tags (100–159 HP out of 200), 3,000 warmups and 10,000 scans per reader.
It measured the client thread with `ThreadMXBean`, with no blocks present and the crate
watch inside its spawn window. These are repeated negative matches, not a live boss fight.

### Rendering results

What one frame asks of the game, 1920 x 1080 with software rendering (`-PsbuCost`, 2026-12-21).
Times are layout plus vertices and noisy, because other work ran on the machine:

| Screen | Elements before | after | Vertices before | after | Time before | after |
| --- | --- | --- | --- | --- | --- | --- |
| Overhaul SkyBlock menu | 1,531 | 270 | 1,236,296 | 6,332 | 19.2 ms | 1.1 ms |
| Overhaul tooltip | 974 | 119 | 1,043,196 | 4,224 | 14.4 ms | 1.3 ms |
| Overhaul pause menu | 715 | 176 | 804,512 | 3,652 | 10.7 ms | 0.9 ms |
| Overhaul HUD | 262 | 22 | 1,068 | 1,068 | 0.8 ms | 0.8 ms |
| Lite SkyBlock menu | 4,319 | 72 | 17,276 | 17,276 | 45.6 ms | 1.2 ms |
| Lite pause menu | 2,269 | 80 | 9,076 | 9,132 | 14.7 ms | 0.6 ms |
| Classic SkyBlock menu | 1,315 | 91 | 5,260 | 5,260 | 4.1 ms | 0.4 ms |

- **Shadows:** the soft card shadow repeated its 2 x 2 pixel middle over the whole card, tens of
  thousands of quads. It is stretched now (`stretch_inner`), one quad, the same pixels.
- **Layers:** the game compares each element with those before it. `QuadBatch` hands consecutive
  rectangles over as one element, whoever draws them, and keeps the drawing order.
- **Fonts:** each of our fonts pulled in the game's whole character set as a fallback, and the game
  walks every character of every font while loading (about 6 s of one core here, in the profile before). Our fonts now hold
  only their own characters; `FontCoverage` reads which those are, and `StyledText` leaves the rest
  in the game's font.
- **Scoreboard and tab list:** read at most 20 times a second; the scoreboard is laid out again
  only when it changed.
- **Settings:** `SettingsStore.get` keeps the decoded value until any setting changes. It used to
  look up and decode the saved JSON on every read, about 2 % of drawing the interface.

**Memory and startup (2026-12-22):** the features keep 71.7 MB on the test heap, the recordings
included, and it stays there over eight rounds. Our own start is about half a second. All features
together take about 1.5 ms of every second of recorded play, drawing not included.

## Rules that keep it fast

- **Text that repeats is read once.** Name tags, lore and tab lines come back several times a second
  unchanged. Put the matching behind `api.text.TextMemo`.
- **`MobsUpdated` arrives five times a second** with every mob nearby. Check the cheap things first
  (island, distance, setting), then the text.
- **Bundled data is parsed once** and kept in a static holder: a feature is activated again on every
  island change.
- Never compile a `Pattern` or call `String.matches`, `replaceAll` or `String.format` in code that
  runs per tick, per frame or per item.
- **Draw through `MinecraftPainter`.** Its rectangles are batched; `graphics.fill` is not. Drawing
  all rectangles of a panel before its texts and items keeps the batches long.
- **A nine-slice texture needs `"stretch_inner": true`** in its `.mcmeta`, unless its middle is a
  pattern that must repeat.
- Never add `minecraft:default` as a reference in a font of ours.

## Left alone on purpose

- **Text edges.** In the Overhaul look a text is drawn up to nine times (shadow and outline), which makes
  the scoreboard the costliest part in `/sbu cost`: 0.8 ms per frame in a cloud test with a cold JVM and
  software rendering. A real PC was not measured. Merging the copies means replacing the game's own glyph
  preparation and layer order, which can break with every Minecraft update. Do it only if `/sbu cost`
  on a real PC shows the scoreboard above about 0.3 ms per frame.
- **Features.** No single one stands out; all together are about 0.15 % of the time.
