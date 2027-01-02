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

`BudgetTest` (in `:bench`, part of `./gradlew build`, about a minute) fails when one feature costs
more than its share per tick, frame, chat line, mob update, sidebar, tab list, menu, slot marks or
tooltip. The limits are in `Budget`. Allocated bytes are the real check, since they hardly depend on
the machine; the time limits are about ten times what is normal and only catch disasters. Each time is
the fastest of three rounds, so one pause of a busy build machine does not fail the build, and a failure
prints what was measured next to its limit. Two more things keep a slow machine from failing it (since 2026-12-25):
`Pace` times a fixed piece of work in between, and time limits grow by how much slower than normal that ran, at most
six times; and whoever is over is measured a second time, where the faster time counts. `Pace` never changes a limit
in bytes. Over budget? Make the feature cheaper with the rules below. Raise a limit only when the work is really
needed, and say why in the pull request.

### Made-up scenes (#1237)

The recordings hold no inventory, draw no player slots and have no Diana event, so `Scenes` (in `:bench`) plays them:
a full inventory of 36 stacks with 17 lore lines where one stack changes at a time, those slots drawn with and without
a menu, Diana's event in the Hub (spade and blade, Griffin, burrows, a creature, price updates) and the West Village
in the Rift. Every card is shown and every text is made up or a catalogue example. `:bench:run` lists them like the
rest, and `BudgetTest` checks them against `Budget.SCENES`.

- The first 36 steps of a scene are not counted. They hold what happens once, such as learning an item.
- The clock moves 50 ms a tick and nothing is random. Two runs give the same bytes within a few percent.
- The limits stand a little above the costliest feature with `-XX:TieredStopAtLevel=1`. Without escape analysis every
  short-lived object is counted, which is the most a slow build machine can show. The Diana spade goes from 7 to 31 KB.
- `Budget.OWN` is for a feature that costs far more than the rest. It is empty since 2026-12-23: keep it so.
- "diana held item" has one owner, `skyblock.held_item`: the value registry does not tell whose observer runs.
- Not covered: a warp. The meter does not name the feature that is being activated.

Measured on 2026-12-23 (Windows, JDK 25), bytes per event of the costliest features. The profile viewer and the
pickup log were made cheaper after it (Everyday results, second review):

| Work | Bytes |
| --- | --- |
| Inventory change in the Hub | Profile viewer 112,800, visitor stock 7,300, Diana gear 1,500 |
| 36 player slots, first frame / unchanged | Rod parts 24 / 0 |
| The same below a menu | Slot text 240 / 0, junk books 190 / 0, menu focus 180 / 0 |
| Diana: switch between spade and blade, all features | 39,900 |
| Diana: creature or burrow dug, chat | Creatures 16,900, burrows 4,800 |
| Diana: prices | Diana history 9,900, profile viewer 9,200, Diana gear 5,300 |
| Diana: frame after an inventory change | Pickup log 14,200, rare creatures 3,800 |
| Rift: inventory change | Profile viewer 8,900, Crux 7,800 |

`Rarity.parse` and the catalogue's `compiled` were left as they are. In these scenes and the recordings `parse` never
met unknown text, and `compiled` threw only while features start, 106 times per island change (`CompactCatch` and
`ChatCompact` ask for patterns that are not in the catalogue).

### Menus, Kuudra, crowds, dungeon, harvest (#1258)

`AreaScenes` plays what the second reviews could only measure in local scenes, right after the scenes above and with the
same rules: 36 uncounted steps, no randomness, no text from a recording. Its limits are in `Budget.AREAS`.

- **Menus:** Hunting Box, Attribute Menu, Confirm Fusion, Fusion Box, Heart of the Forest, a Bestiary page, Heart of the
  Mountain, Croesus and the Party Finder. Each repaint changes one icon, and the others come as new objects that say the
  same. Work: the repaint, then the `slots` marks, then every `panel` beside the menu.
- **Kuudra:** 30 mobs with tags (four losing health), three crates, six supply tags, a walking player, a changing
  inventory and purse. Then the Isle, where the purse changes and an Infernal key is out of reach.
- **Crowds:** 40 Sludges with labels in the Crystal Hollows, and 60 mobs of which two or three are starred in the Hub.
- **Dungeon:** an F7 run from Mort to Maxor with split timers, a sidebar every second and ten starred mobs.
- **Garden and mining:** a harvest is the block, the hoe's counter and the XP line. A mined block is a gemstone and its XP.
- **Fairy Souls:** a hunt through the Hub with the bundled list, one second a step and a find every third.
- Each scene names a value (for the Fusion Box a slot mark) that has to change while it plays. If it does not, the bench
  stops: a scene the feature ignores measures nothing. `BudgetTest` also asks for the feature by name.
- In these scenes the observers of a value are charged to their feature, not to the value.
- `core.menu_panels` is every panel beside the menu together, with their layout. Since #1265 the registry also names
  each feature, here and in `/sbu cost`, and the limit holds for each of them too. The `registry and layout only`
  line in `:bench:run` subtracts all providers from the total before rounding, including those outside the printed
  list. Only bytes can be separated this way because the fastest times can come from different rounds.
- Not covered: opening another page, hover cards, terminals, the boss phases after Maxor's first line.

Two runs on 2026-12-23 (Windows, JDK 25) gave the same bytes within 6 %. The costliest, bytes per event:

| Work | Bytes |
| --- | --- |
| Heart of the Mountain, repaint / panel / slots | HotM costs 204,800, HotM 23,900 / 585,200 / 4,700 |
| Hunting Box, repaint / panel | 83,100 / 20,600 |
| Attribute Menu, repaint / panel | Attributes 69,900, Diana gear 6,300 / 13,600 |
| Heart of the Forest, repaint / panel / slots | 36,700 / 52,300 / 1,900 |
| Bestiary, repaint / panel / slots | 22,100 / 19,500 / slot text 21,000 |
| Fusion Box / Confirm Fusion, repaint | 15,400 / 10,000 |
| Party Finder / Croesus, repaint | 15,700 / 14,900 |
| Kuudra, mobs | Health 2,100, supplies 1,800 |
| Purse, in Kuudra / on the Isle | Profile viewer 11,800 / 11,800, Kuudra keys 6,000 / 8,300 |
| 40 Sludges, player walking / 60 mobs | Sludge crowds 7,000 / Diana info 2,100 |
| Dungeon, sidebar / mobs / frame | Teammates 4,700 / starred 7,700 / splits 4,600 |
| Harvest / mined block | Farming weight 14,200, profile viewer 8,700 / mining weight 3,700 |

The trees, the shard menus and the Bestiary marks were made cheaper after it (Menu results below). Still large, for a
later review: the profile viewer follows every purse change. Menu focus takes about
0.1 ms for a repaint of the shard menus, with hardly any memory.

The settings screen needs every feature to have run once (`FeatureManager.introduce`). In a fresh game that is
mostly loading classes, a few milliseconds per feature, so it is done behind the loading bar (up to 15 ms per tick)
and the rest on the title screen (4 ms per tick). Never start features in a batch at another time.

A frame at 144 FPS has 7 ms. Work that comes with a packet or a tick lands in one frame, so its
worst case matters more than its average.

## Results (cloud machine, 4 cores, every feature on)

| Work | 2026-12-21 before | after | Why |
| --- | --- | --- | --- |
| 60 mobs with name tags, 5 times a second | 499 µs, 215 KB | 131 µs, 106 KB | each tag text is matched once while it shows (`TextMemo`) |
| Island change | 21.8 ms, 9.5 MB | 11.5 ms, 2.3 MB | the chat pattern list was rebuilt per pattern (hundreds of times); the collection log's data was parsed again |
| Joining or leaving | 8.1 ms, 3.0 MB | 3.5 ms, 0.5 MB | same |
| Storage, every page at once (900 icons, 330 numbers in view) | 4.8 ms a frame | 0.9 ms, 750 KB | the game compares every icon and number with all of its layer; a new layer every three pages. The memory is the game's own state for each icon and text. 0.3 ms and 270 KB with the nine pages in view at 480 x 270. `StorageGameTest` prints it |
| Walked paths | New | No allocation per step | Primitive arrays with a ceiling of 6,000 places. One search over a full island takes about 0.3 ms, runs at most twice a second, and only when the target changes or the player leaves the way. Following a way looks at the next six steps. Files are written off the client thread, at most once a minute. With the ready-made paths, one search over the Crimson Isle (6,481 mapped and 6,000 walked places) takes about 1.1 ms once warmed up (2026-12-24, JDK 25), at the same rate. They load off the client thread once per island visit, and only the current island's are held. |
| Rounds over collectibles | New | Off the client thread | The walking distances between all places are measured once on the worker (81 Hub souls: about 15 ms) and serve every later order (up to about 40 ms for the first, a few for the next). The client thread does one search per order, as for a way, and copies the known ground when distances are measured. The next order comes only when the player finds out of turn, skips, strays or loses the way, so a find in turn costs nothing. The scenes run that work inline, and `souls tick` and `soul found` still hold (2026-12-24). |
| Search for a known way | Visited the whole island | Ends once its answer is settled | It stops when it stands at the known ground nearest to the target and nothing still open can be shorter, with the same way as before (2,000 random trips on four islands in `MappedWaysTest`). A soul found in the Hub costs about 118 instead of 284 us. A target no way leads to still takes the whole island (2026-12-24). |
| A way around places to avoid | New | Only for the trail that asks | It has its own loop, which tries every step against the places and visits the whole island: about 0.5 ms on the Crimson Isle, at most twice a second and only when a way is searched. An ordinary search has no check or allocation for it and took the same time as before, measured side by side (2026-12-24). |
| Ways through a dungeon room | New | Spread over ticks | One room at a time, and only while a secret is open there. Reading takes at most four sections of 16 x 16 x 16 blocks per tick, then the search looks at 2,000 places per tick, on the client thread. Counted instead of timed: no tick reads more than 40,000 blocks (`RoomWaysFuzzTest.READS`; 27,000 in the worst room). The highest 2x2 room there can be, crowded and with ten secrets: 14 ms in all, 0.45 ms in the longest tick, the first way after 98 ticks (`RoomWaysTest`, a Linux build machine, 2026-12-25); a 1x1 room takes about a second. Afterwards nothing runs and nothing is allocated until a block changes, at most one new search per second. |
| The player's dot at the edge of a map | About 1,100 B per tick | 0 B | `Pointers` keeps the last cut picture of each direction. The dungeon map allocates about 2,650 B per tick instead of 3,700 while everybody walks (2026-12-30). |
| Carries | New | Off by default, nothing without orders | Mobs are read only while a Slayer order is open, outside dungeons and Kuudra. One look per second for customers in a run while such an order is open. The card is rebuilt on a change. |
| Inferno minion | New | No polling | Read storage and fuel on Inferno menu changes. Reprice on relevant updates while open. One delayed task hides the collection card after 200 ticks. Non-menu guard checks return immediately. |
| Wardrobe overview | — | 1 parse for 100 identical snapshots (replay) | At most 36 pieces on a changed page. Cache panel, buttons and piece stats. Pair full items on contents or price changes. Worn changes scan stored armor only. |
| HUD frame with nothing changed | 1.2 µs, 0 bytes | same | already cached |
| Slot marks in an open menu, nothing changed | 6.7 µs, 6.7 KB | 1.6 µs, 0.9 KB | answers are kept per item stack |
| Slot marks after a tick | 18.4 µs, 16.8 KB | 12.2 µs, 10.8 KB | same |
| Pet leveling per menu open / update / close | 3,923 / 3,985 / 3,911 B | no menu listener | Rank candidates on activation, price updates and Pets panel reads. Inventory updates only record pets. |
| Minion helper per tab list | 11,341 B | 3,923 B | Reuse parsed rows with the current pattern and keep tier strings in a table. |
| Shopping list | New | Bounded | Check changes every 20 ticks. At most 24 targets × 1,024 expansion budget per RecipePlan. Reuse the card and sign state. Cache the recipe preview by result and multiplier within a stock, recipe and price snapshot. Empty lists skip planning. |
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

### Item results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event, #1231. The replay rows divide each feature's bytes by all events of that kind. Rows
marked \* come from a local probe, because the replay sends no inventory and draws no player slots: 36 stacks
with 16 lore lines, one of them changing per event, 2,000 warmups and 2,000 measured calls. Other builds ran on
the machine, so no time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Every tooltip, all features | 5,113 B | 1,719 B | A provider without lines cost 56 B for an empty sublist (`TooltipRegistry`), plus the rows below. The game asks again every frame of a hover. |
| Reforge advice, tooltip | 1,051 B | 85 B | Keep the last stack's lines until a price, setting, Mining level or the item list changes |
| Bazaar orders, tooltip | 256 B | 24 B | Check for `BUY ` or `SELL ` before matching |
| Slot marks after a tick, all features | 2,572 B | 542 B | The rows below |
| Slot text, slots after tick | 1,989 B | 185 B | Match the menu title once, not once per slot (`TitleMatch`) |
| Bazaar orders / Dungeon salvage, slots after tick | 147 / 100 B | 18 / 22 B | Literal check; title matched once |
| Menu focus, menu contents | 8,056 B | 228 B | Match the title once, one matcher for all lore of a possible NPC shop |
| Menu focus, 36 tints after a repaint\* | 82,944 B | 0 B | Keep each stack's verdict while the kind of menu and the item list stay the same |
| Auction search, menu contents | 1,435 B | 210 B | Title once, skip names already learned |
| Pets page, menu contents | 1,087 B | 340 B | One matcher per page |
| Bazaar quantity / reorder / flips, menu contents | 933 / 912 / 378 B | 40 / 46 / 32 B | Match the title once |
| Experiment profit, menu contents | 719 B | 16 B | Match the title once |
| Chronomatron, Ultrasequencer, Superpairs, menu contents | 296 / 296 / 152 B | 0 B | Match the title once, return early without a board |
| Compactors, inventory change\* | 3,498 B | 1,256 B | Only devices are looked up; hashing a stack hashes its lore |
| Evolving items, inventory change\* | 3,801 B | 1,800 B | Read the counter without optionals |
| Auction search, inventory change\* | 3,488 B | 944 B | Skip names already learned |
| Evolving items, 36 player slots a frame\* | 576 B | 0 B | No method reference per slot |

A menu that opens with a new title still matches it, and storing the answer adds about 20 B per pattern, so
Experiment profit went from 678 to 780 B per opened menu. All features together went from 13,500 to 12,867 B.

### Fishing results (Windows, JDK 25, 2026-12-21)

Mean microseconds / allocated bytes per work item from the expanded owner report. Both
runs used the same recordings. Several times rose under load, including unrelated work.
The allocation reductions repeated across runs. The mob replay has 60 zombies and measures
misses. It does not exercise a crowded sea creature fight.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Lootshare, mob update | 2.19 / 3088 | 2.33 / 136 | Remember species and misses by name, skip empty event copies |
| Trophy fish, slots after tick | 1.17 / 4560 | 0.10 / 0 | Share one menu classification across slots and the panel |
| Trophy fish, menu contents | 6.91 / 14116 | 7.23 / 894 | Reuse rank and fillet matchers across items and skip incomplete rows |
| Trophy fish, menu open | 3.75 / 832 | 3.35 / 562 | Skip empty reward scans and unnecessary tier counts |
| Trophy frogs, menu contents | 5.16 / 3319 | 6.13 / 2487 | Skip short lore and reuse frog name lookups |
| Trophy frogs, menu open | 0.40 / 134 | 0.17 / 0 | Return before allocating rows for an empty menu |
| Bait, menu contents | 0.94 / 436 | 1.77 / 41 | Reuse the current storage matcher |
| Bait, menu open | 1.17 / 388 | 0.97 / 0 | Skip menus without items |
| Ready to fish, menu contents | 0.71 / 716 | 1.56 / 25 | Reuse the storage matcher and one toggle matcher per sack |
| Ready to fish, menu open | 0.70 / 393 | 0.18 / 0 | Skip menus without items |
| Wormholes, server packets | Unmeasured | Unmeasured | Check type, count and speed first. Four buffers of 96 samples, geometry at most twice per second, unchanged shapes reused. Packet watch, timer and scan demand only while fishing. |

### Fishing results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event from `:bench:run` with every owner listed. The inventory and slot rows are the made-up
scenes: 36 stacks, two of them enchanted books, one stack changing at a time. Other builds ran on the machine, so
no time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Every pattern without a literal, chat line | 144 B | 1 B | `ChatDispatcher` keeps one matcher per pattern instead of one per line. This helps every module; the 13 fishing patterns alone took 1.9 KB a line. A busy lobby's line went from 10,590 to 2,966 B in all |
| Junk books, 36 player slots a frame | 6,480 B | 0 B | Only the last stack was remembered, so two books read each other out. `StackMemo` keeps the reading per stack instance (at most 128); lists, locks and settings clear it, a new price only prices again |
| Junk books, inventory change | 12,016 B | 254 B | Same, and the kinds of junk are only compared when there is more of it |
| Junk books, player slots below a menu that repaints | 7,056 B | 193 B | Same |
| Trophy fish, inventory change | 8,968 B | 311 B | Identify only the slots whose stack changed |
| Trophy fish, tooltip | 185 B | 16 B | Keep what the hovered stack is |
| Moby-Duck / Charge bottle / Trophy frogs, inventory change | 2,072 / 1,088 / 1,480 B | 0 / 112 / 0 B | Walk the 36 slots by number, without streams, iterators or a lambda per stack |
| Rod parts, player slots below a menu that repaints | 5,721 B | 24 B | Id and the `FISHING ` literal before the type expression |
| Rod parts, tooltip | 341 B | 58 B | Same |
| Trophy frogs, menu contents | 2,503 B | 998 B | Item names stay known between repaints (at most 512), no title match without a frog |

**Everyday results (Windows, JDK 25, 2026-12-21).** Mean client time and allocated bytes per
work item in the same replay, all features enabled. The owner report was expanded locally for
the second run. Busy chat includes synthetic lines and charges synchronous collection-log work
to the drop listener. The party cooldown cleanup has no comparable active-party sample.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Great Spook, chat and cooldown | New | See BudgetTest | Literal checks before chat regexes, Stats changes and island snapshots only, one tick callback per second during cooldown, one expiry task. Rebuild only on visible changes |
| Quick navigation, menu open | 21.19 µs, 15422 B | 4.03 µs, 1184 B | Reuse validated buttons for the same settings and island |
| Quick navigation, contents | 16.22 µs, 15458 B | 1.89 µs, 829 B | Check title and menu type without rebuilding the button set |
| Weather, tab list | 19.19 µs, 15214 B | 15.08 µs, 3034 B | Scan each tab snapshot once and memoize inline matches |
| Weather, sidebar | 4.06 µs, 2958 B | 2.93 µs, 565 B | Memoize candidate lines before combining their readings |
| Spooky Festival, sidebar | 0.68 µs, 476 B | 0.61 µs, 28 B | Reuse the matcher until the live pattern changes |
| Profile icons, tab list | 11.03 µs, 1590 B | 7.88 µs, 373 B | Memoize parsed names and badges, refresh recall timestamps |
| Extra stats, tick | 0.50 µs, 165 B | 0.04 µs, 3 B | Skip identical speed and vitals polls |
| Active effects, tick | 0.53 µs, 122 B | 0.35 µs, 88 B | Select rows and next timer together, skip empty timer streams |
| Rare drops and collection log, busy chat | 16.63 µs, 7453 B | 12.98 µs, 2144 B | Size the history buffer once per save, reuse slot keys, empty rows and name lookups |

### Everyday results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event in `:bench:run`, made-up scenes included, from the expanded owner report. Other builds ran
on the machine, so no time gain is claimed. The profile viewer and the pickup log now fit the common limits, also
with `-XX:TieredStopAtLevel=1`, so their lines in `Budget.OWN` are gone.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Profile viewer, inventory change in the Hub | 112,678 B | 7,470 B | Every lore line of all 36 stacks ran the Soulbound expression. Keep the reading of a slot while its item is equal, and check for the literal first |
| Profile viewer, inventory change in the Rift | 8,978 B | 4,484 B | Make a row only for a changed stack. New prices or a new item list make them all again |
| Pickup log, frame after a pickup | 14,464 B | 3,423 B | Use the lines that did not change again, write the amount without `String.format` |
| Tab sections, tab list | 7,858 B | 6,302 B | A widget's key and group follow from its name (`TextMemo`). Join the known titles only when one came or went |
| Ability cooldowns, use of an item | 7,592 B | 296 B | Keep the abilities of the item last used |
| Griffin check, inventory change in the Hub | 2,576 B | 226 B | Look only at a hotbar slot that changed |
| Inventory card, tick after changes | 737 B | 108 B | Keep the cells of unchanged stacks |
| Full inventory / Archfiend Dice, inventory change | 1,000 / 904 B | 80 / under 20 B | Ask for each slot instead of iterating the map |
| Archfiend Dice, tick | 149 B | 26 B | Put the counter names together once |

### Mining results (Windows, JDK 25, 2026-12-21)

The full replay prints only eight owners per workload. A separate local probe isolated
one feature at a time in ReplayHarness, or called the named helper for the last three rows.
Each cell gives **mean µs / worst µs / bytes per operation**. Three paired runs used 10,000
warmups and 10,000 measured calls each. Means and allocations are medians across runs.
Worst is the single slowest call across all runs, including pauses on a busy machine.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Mining weight | — | No tick listener | Filter Mining XP before calculation. Read only new contents of four menu types, gate collection lore by id and page slot, reuse published values, cache the card and save dirty closes at most once per minute plus deactivation. |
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

### Mining results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event. The first row is `:bench:run`. The others come from a local made-up scene that is not in
the repository: 200 counted steps in the Crystal Hollows, the Dwarven Mines, the Glacite Tunnels and a Mineshaft with
a full inventory, 30 mobs and all mining tab widgets, then Your Skills, Mining Collections, the Heart of the Mountain
and the Fossil Excavator. Other builds ran on the machine, so no time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Mining weight, menu contents in the recordings | 7,496 B | 812 B | One matcher per expression for a page, and none for a line without its literal (`LineMatcher`) |
| Mining weight, XP from a mined block | 9,848 B | 2,768 B | The forty lines of details are written when the details key asks for them. Only the XP reading is saved, not all of them |
| Mining weight, Mining Collections / Your Skills | 175,628 / 13,020 B | 19,740 / 8,428 B | `LineMatcher`; plain numbers such as `3,820,341` and `3.8M` are read without an expression |
| Heart of the Mountain, contents / repaint / opened | 201,648 / 198,256 / 29,192 B | 2,824 / 2,584 / 224 B | A perk is read again when its lore changed (`HotmPerk.Reader`), and the tree is written out when a perk changed |
| Excavator profit, excavator contents | 72,832 B | 1,972 B | All 54 tiles repeat the same two lines: read them once |
| Fossil solver, new board / repaint | 22,022 / 7,409 B | 6,406 / 2,761 B | One list per search depth instead of one per small board; one matcher per expression |
| Hollows map, frame while exploring | 16,956 B | 3,030 B | Thousands of squares share about a hundred colours: each is made once |
| Gemstone profit, inventory change | 8,072 B | 1,151 B | Name expression only on names with ` Gemstone`; ask for each slot, since iterating the map makes an entry per stack |
| Gemstone profit, mined block / Pristine line | 3,948 / 6,338 B | 2,676 / 4,298 B | Quotes stay until a price event, a setting or the next second; item names and advice are put together once |
| Gemstone card, frame | 2,543 B | 907 B | Value keys are made once |
| Commissions in the tab list: gem veins / zone border / natural veins | 9,016 / 8,335 / 2,962 B | 1,632 / 4,282 / 176 B | Five features share one reading of the same lines. Progress alone does not work out veins and borders again |
| Commission route / target, tab list | 11,488 / 7,702 B | 5,757 / 4,686 B | Same reading |
| Powder and what follows from it, tab list | 32,387 B | 23,395 B | Gemstone profit and mining weight above |
| Goblin Raid / Cold / Quieter sounds, sidebar | 4,972 / 1,149 / 1,024 B | 1,483 / 854 / 720 B | Literal before the expression on new lines |
| Dailies, inventory change in the Dwarven Mines | 952 B | 48 B | Ask for each slot |
| Mineshaft, Excavator profit and Fossil solver, any other menu | 424 B | 46 B | One matcher for the title |

Powder in the tab list stays the costliest: every changed balance publishes up to three values, and Gemstone profit,
the weight and the perk goals each follow. It happens every few seconds.

### Terminal panels (Windows, JDK 25, 2026-12-26)

Bytes per repaint, #1533. Two full benchmark runs each way with one icon changing at a time.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Colour / panes / order / same colour / starts with, all providers and registry | 6,816 / 6,752 / 6,480 / 6,368 / 6,344 B | 5,528 / 5,464 / 5,192 / 5,080 / 5,056 B | Storage kept the page behind the open title, which two features asked the title patterns for on every repaint (1,664 B, now 376 B). The registry walks its providers by index and creates its lists only when a card appears (40 B). |

The after column is one run. These scenes produce no cards, so registry and layout alone measure 0 B and the
6,500 B budget is all providers that returned empty. The next to save is `items.npc_shop` with 1,520 B.

### Menu results (Windows, JDK 25, 2026-12-23)

Allocated bytes per repaint with one changed icon, `:bench:run`, #1265. Other builds may have run on the machine, so no
time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Heart of the Mountain, panels | 585,189 B | 36,392 B | A perk's rows stay while its plan does. `LayoutMemo` keeps the layout of a row that is handed over again, for every panel beside a menu. Amounts without `String.format` |
| Heart of the Mountain, HotM costs | 204,847 B | 11,816 B | A plan stays while its perk is equal, and is a view of the documented prices, which are made once. No text per price while adding up |
| Heart of the Mountain, HotM perks | 23,867 B | 7,300 B | Each perk's line in the two texts stays while the perk is equal |
| Heart of the Forest, panels | 52,300 B | 19,261 B | Same as the mountain |
| Heart of the Forest, repaint | 36,486 B | 17,983 B | Same: plan and lines per perk |
| Hunting Box, repaint | 83,901 B | 60,900 B | Two features read the saved box again after each page: ids come from the box before, and amounts without a price list. No lower case per name without names to keep |
| Attribute Menu, Attributes | 40,507 B | 35,221 B | There are 22 different marks, made once |
| Bestiary, slot text | 19,872 B | 1,728 B | A tier is read again when its icon changed (`IconLabels`) |

- **`LayoutMemo` knows a row by instance.** A provider gains by keeping its row elements, not by making equal ones. It
  forgets everything at the refresh once a second, and when the theme, the width or a provider changes. So a new font
  shows as soon as before, and the one full layout a second costs what it did.
- What is kept, and what makes it anew: plans follow the perk (and in the forest the learned price). Rows follow the
  plan, the balances, the tokens and the settings. Perks and tiers follow the lore and the patterns. `HotmKeptTest`,
  `KeptMenusTest`, `IconLabelsTest` and `MenuPanelRowsTest` compare each with a fresh reckoning.
- The Hunting Box stays the largest: about a third is Attributes and Fusion, which each keep a copy of the box.

### Dungeon results

Dungeon cleanup adds no frame work when off. With `boss_splashes`, one cached byte per id covers a single name read and match per cache entry. Three death cues share keyed chat dispatch anchored on `[BOSS] `, alongside the boss entry cue.

Windows, JDK 25, 2026-12-21. No dungeon owner appeared in the standard replay's top eight
before or after. Whole-replay bytes stayed at 1,495 per tick, 12,290 per sidebar and 106,408
per crowd. Mean tick time went from 24.61 to 33.62 µs and worst from 47,794 to 114,722 µs
on a busy machine. Use the paired dungeon workloads below to assess this change.

Cells are **mean µs / worst µs / allocated bytes** per operation. Three pairs of local probes
used the original and changed dungeon classes, JDK 25 with four active processors, and the
same inputs. Means and bytes are medians across runs. Worst is the largest single sample
including pauses. Some worst times increased even where allocations fell.

- ReplayHarness ran all dungeon features on F7 with a seven-line sidebar advancing by a second,
  60 zombies with equal tags, ten ticks and a fresh equal 17-line tab with two party members
  and one solved puzzle, in that order. CostMeter measured each owner per sidebar, crowd or
  group of ten ticks, including the first poll of the preceding tab. Each run warmed up for
  2,000 cycles and measured 2,000. A puzzle read appears under the event that first checked
  the new tab. These rows measure repeated text, not solving an active board.
- The slot probe compared six tied rewards with identical lore in a fresh menu each time
  (2,000 warmup and 2,000 measured menus). Card probes built content directly with the
  milestone preview under the combined card and the five-row Kuudra preview in both split
  renderers (5,000 warmups and 5,000 measured calls). No game rendering was timed.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Blaze order, mob update | 6.04 / 534.7 / 2746 | 1.28 / 364.9 / 96 | Reuse matching puzzle states on equal tabs |
| Ice Fill, mob update | 4.36 / 515.8 / 2705 | 0.48 / 44.1 / 50 | Reuse matching puzzle states on equal tabs |
| Starred mobs, mob update | 9.72 / 694.6 / 11320 | 5.36 / 596.3 / 516 | Memoize names and tags, skip ordinary mobs in the marker list |
| Tic Tac Toe, mob update | 5.44 / 1328.8 / 2736 | 1.23 / 732.5 / 96 | Reuse matching puzzle states on equal tabs |
| Arrow Align, sidebar | 2.90 / 492.9 / 1920 | 2.12 / 599.2 / 200 | Reuse run clock matchers |
| Blaze order, sidebar | 1.61 / 88.0 / 1920 | 1.19 / 411.1 / 200 | Reuse run clock matchers |
| Blessings, sidebar | 1.48 / 333.9 / 1920 | 1.09 / 307.0 / 200 | Reuse run clock matchers |
| Blood camp, sidebar | 2.24 / 534.7 / 1976 | 2.83 / 480.9 / 896 | Reuse a matcher across lines |
| Boulder, sidebar | 1.49 / 199.4 / 1920 | 1.25 / 498.3 / 200 | Reuse run clock matchers |
| Class milestone, sidebar | 2.22 / 461.8 / 800 | 1.89 / 309.6 / 398 | Reuse a matcher across lines |
| Creeper Beams, sidebar | 1.57 / 282.5 / 1920 | 1.01 / 311.0 / 200 | Reuse run clock matchers |
| Doors and keys, sidebar | 1.42 / 195.7 / 1920 | 1.27 / 375.1 / 200 | Reuse run clock matchers |
| Guardians, sidebar | 2.13 / 344.6 / 2016 | 1.73 / 397.4 / 296 | Reuse run clock matchers |
| Ice Fill, sidebar | 1.43 / 85.2 / 1920 | 0.92 / 25.9 / 200 | Reuse run clock matchers |
| Spirit Leap, sidebar | 1.58 / 1618.7 / 1920 | 0.92 / 61.6 / 200 | Reuse run clock matchers |
| Livid, sidebar | 1.41 / 254.6 / 1920 | 0.97 / 212.8 / 200 | Reuse run clock matchers |
| Puzzle status, sidebar | 1.38 / 40.8 / 1920 | 1.00 / 462.0 / 200 | Reuse run clock matchers |
| Quiz, sidebar | 1.45 / 4820.5 / 1920 | 1.14 / 420.6 / 200 | Reuse run clock matchers |
| Relics, sidebar | 1.62 / 75.1 / 1920 | 1.17 / 131.4 / 200 | Reuse run clock matchers |
| Score, sidebar | 1.30 / 353.1 / 1920 | 0.84 / 269.4 / 200 | Reuse run clock matchers |
| Secret chime, sidebar | 1.39 / 96.8 / 1920 | 0.94 / 63.3 / 200 | Reuse run clock matchers |
| Personal secrets, sidebar | 1.36 / 84.9 / 1920 | 0.91 / 94.7 / 200 | Reuse run clock matchers |
| Ice Path, sidebar | 1.43 / 141.0 / 1920 | 0.97 / 300.8 / 200 | Reuse run clock matchers |
| Simon Says, sidebar | 1.43 / 381.2 / 1920 | 1.15 / 455.4 / 200 | Reuse run clock matchers |
| Mimic, Prince and Bat, sidebar | 3.68 / 510.4 / 3120 | 3.43 / 1323.7 / 744 | Reuse the clock and percentage matchers |
| Starred mobs, sidebar | 1.69 / 588.3 / 1920 | 1.08 / 103.2 / 200 | Reuse run clock matchers |
| Teammates, sidebar | 51.42 / 4820.6 / 17866 | 44.69 / 1080.8 / 7509 | Reuse roster matchers and count health states in one pass |
| Teleport Maze, sidebar | 2.42 / 378.9 / 1920 | 1.76 / 220.1 / 200 | Reuse run clock matchers |
| Terminal times, sidebar | 1.71 / 221.1 / 1920 | 1.36 / 319.3 / 200 | Reuse run clock matchers |
| Goldor tasks, sidebar | 1.76 / 420.3 / 1920 | 1.24 / 665.9 / 200 | Reuse run clock matchers |
| Tic Tac Toe, sidebar | 1.62 / 438.1 / 1920 | 0.99 / 48.6 / 200 | Reuse run clock matchers |
| Three Weirdos, sidebar | 1.51 / 277.2 / 1920 | 0.91 / 35.5 / 200 | Reuse run clock matchers |
| Boulder, 10 ticks | 4.22 / 630.1 / 2708 | 0.51 / 25.9 / 64 | Reuse matching puzzle states on equal tabs |
| Class milestone, 10 ticks | 4.12 / 457.8 / 6576 | 4.20 / 1031.6 / 925 | Reuse each matcher across the tab |
| Creeper Beams, 10 ticks | 4.25 / 562.4 / 2710 | 0.42 / 314.3 / 64 | Reuse matching puzzle states on equal tabs |
| Puzzle status, 10 ticks | 0.85 / 83.0 / 192 | 0.64 / 95.2 / 32 | Skip flattening equal tab snapshots |
| Quiz, 10 ticks | 4.90 / 526.9 / 2919 | 1.54 / 530.0 / 272 | Reuse matching puzzle states on equal tabs |
| Score, 10 ticks | 19.19 / 718.7 / 15752 | 6.98 / 590.9 / 1320 | Keep tab inputs separate from the live score |
| Personal secrets, 10 ticks | 3.74 / 790.7 / 1813 | 4.13 / 431.5 / 949 | Reuse the count matcher across lines |
| Shadow Assassin, 10 ticks | 5.78 / 677.7 / 9120 | 2.33 / 875.6 / 97 | Match repeated mob names once |
| Ice Path, 10 ticks | 4.22 / 247.3 / 2711 | 0.52 / 66.2 / 64 | Reuse matching puzzle states on equal tabs |
| Mimic, Prince and Bat, 10 ticks | 2.26 / 240.0 / 2264 | 2.77 / 411.7 / 621 | Reuse the percentage matcher across lines |
| Teleport Maze, 10 ticks | 4.27 / 466.2 / 2710 | 0.45 / 685.8 / 64 | Reuse matching puzzle states on equal tabs |
| Three Weirdos, 10 ticks | 4.52 / 328.7 / 2747 | 0.94 / 238.7 / 96 | Reuse matching puzzle states on equal tabs |
| Croesus, six Kuudra slots | 71.41 / 7661.0 / 85877 | 11.13 / 558.0 / 4344 | Compare net profits once per menu and reuse identical lore |
| Hidden milestone card | 2.16 / 542.9 / 1920 | 0.08 / 19.1 / 16 | Read the host flag before building a standalone card |
| Expanded Kuudra splits | 9.67 / 744.9 / 13920 | 6.93 / 909.7 / 8208 | Format clocks and millisecond deltas directly |
| Five-row dungeon splits | 7.51 / 1305.8 / 20992 | 5.48 / 503.4 / 9977 | Format millisecond times and differences directly |

### Dungeon results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event with every feature on, from a local probe: an F7 run with a sidebar and a tab list every
second, 30 tagged mobs (a third starred) and four teammates that walk, a full inventory where one stack changes, the
boss and Goldor phases, and menus of 34 to 45 buttons repainted four times each. Every card is shown. Observers of a
value were charged to their class. Other builds ran on the machine, so no time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| All dungeon features, sidebar | 27,960 B | 14,440 B | Some forty features read the same sidebar: its lines, floor and time are worked out once (`DungeonText`) |
| Teammates, sidebar with a new tab list | 18,232 B | 12,464 B | One matcher for all ultimate and revive lines, the tab's lines are shared too |
| Teammates, own health changed | 3,264 B | 2,344 B | No streams for classes and ages |
| Party Finder, page repaint | 230,480 B | 24,882 B | Keep a slot's listing while its icon is the same, one matcher per expression and page, make a hover card when it is hovered |
| Croesus, page repaint / open | 184,468 / 22,160 B | 17,220 / 2,120 B | Same, and a saved page is only parsed again when it changed |
| Letter terminal, contents | 16,924 B | 3,508 B | One matcher for all names |
| Goldor tasks, mob update | 15,625 B | 6,463 B | Remember what a tag says (`TextMemo`), one matcher per kind |
| Starred mobs, mob update | 13,278 B | 10,748 B | One matcher for new tags, health written without a double. The rest is outlines of mobs that move |
| Blaze order, mob update while it is listed | 4,502 B | 641 B | One matcher for all names |
| Splits, frame after a change (F7) | 4,808 B | 2,176 B | Finished and coming rows are kept, only the live one is written |
| Puzzle status, tick | 965 B | 281 B | One matcher per expression, draw the card only when a puzzle changed |
| Invincibility / Breaker / Puzzle status, inventory change | 2,024 / 1,864 / 904 B | 256 / 616 / 0 B | Ask for each slot instead of iterating the map |
| All dungeon features, any other menu repainted | 1,432 B | 112 B | Match the title once (`TitleMatch`) |

The first feature that asks for a sidebar pays for all, so Arrow Align went from 208 to 904 B there. The server lag row
of the tick timers no longer uses `String.format`; the probe has no server clock, so that is not measured.

### World results

Windows, JDK 25, 2026-12-21. The full replay's owner report only lists the top eight
per workload. A local probe measured individual features in ReplayHarness, including
event dispatch, and called the clock, CSV, sharing search and fight selection helpers
directly. Each cell gives **mean µs / worst µs / bytes per operation**. The mean and
allocation are medians of three runs of 15,000 calls after 15,000 warmups. Worst is
the slowest single call across runs, including pauses on a busy machine.

Mob updates repeated 60 Zombies with ten different health tags. Sidebar events repeated
15 unrelated lines. The changing-ID case cycled 50 groups of 60 mobs with ten different
names, switching every five events, with 50,000 warmup and 50,000 measured calls.
The Diana rare and timer scans traded about 0.2–0.3 µs per update for lower allocation
and stopped keeping a name for every ordinary mob ID seen since joining the server.
At five updates a second the two stable scans together saved about 8.7 KB per second.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Volt, no target | 5.581 / 21313.3 / 8480 | 0.945 / 1173.2 / 83 | Reuse name matches and skip the empty result list |
| Volt, one stationary charge | 4.045 / 2664.6 / 6090 | 1.943 / 846.8 / 2448 | Reuse the last ring until its center, radius or tint changes and collect countdown values in one pass |
| Blood Effigies, Château tags | 5.917 / 14450.5 / 19824 | 1.374 / 1028.5 / 584 | Remember parsed tag text and misses while still locating each tag |
| Blood Effigies, sidebar | 1.005 / 4525.3 / 2440 | 0.807 / 550.3 / 570 | Remember which lines contain glyphs |
| Blood Effigies, bundled positions | 38.46 / 23646 / 21240 | 0.034 / 166.8 / 0 | Read the immutable CSV once, restore learned positions separately |
| Motes, sidebar | 0.789 / 8218.7 / 2200 | 0.55 / 279.3 / 560 | Reuse balance-line matches while still processing flicker |
| Shy, no cue | 4.021 / 11607.9 / 536 | 1.499 / 3902.8 / 456 | Skip empty streams and sublists, index visible episodes for expiry |
| Rift Time, 1:02:03 | 1.379 / 12955.8 / 824 | 0.189 / 259 / 144 | Pad clock fields directly |
| Diana boss info, tags | 1.226 / 1226.8 / 2424 | 0.466 / 597 / 0 | Avoid capturing callbacks for cached tags |
| Diana rare mobs | 0.36 / 867.6 / 992 | 0.571 / 1731.9 / 121 | Classify by name, keep ID-to-name lookups only for custom encounters |
| Diana kill timers, mob scan | 0.279 / 1265 / 960 | 0.461 / 570.9 / 88 | Use the same bounded name reader with separate fight state |
| Diana kill timers, one fight | 0.607 / 622.3 / 691 | 0.108 / 61.7 / 59 | Select the preferred fight and count visible fights without streams |
| Diana kill timers, 2:05 | 0.27 / 1051.6 / 608 | 0.126 / 1940.9 / 96 | Share clock formatting with Rift Time |
| Diana sharing, nearby search | 3.161 / 5930.8 / 2064 | 0.411 / 658 / 128 | Reuse names and compare candidate distances in one pass |
| Chat coordinates, plain party line | 4.666 / 24696.2 / 1322 | 1.372 / 1740.6 / 688 | Skip parsing without three digits and split ignored names on edits |
| Chat coordinates, repeated share | 5.316 / 7221.3 / 5071 | 4.087 / 4571.8 / 4776 | Index temporary waypoints by identity instead of nesting streams |
| Diana rare mobs, changing IDs | 0.616 / 3719.6 / 984 | 0.883 / 4925.6 / 344 | Reuse common names when the crowd changes |
| Diana kill timers, changing IDs | 0.79 / 6871.4 / 960 | 1.018 / 4267.7 / 376 | Reuse common names when the crowd changes |

In the standalone all-feature replay, the only world owner listed in both runs was
`world.chat_coords` on busy chat. Its mean went from 2.03 µs to 0.96 µs and allocation
from 188 to 36 bytes per busy line. The replay reports worst times for the whole
workload only. The party-line probe above includes dispatch and uses a different mix.

### World results, second review (Windows, JDK 25, 2026-12-23)

The recordings hold no Diana event, so a local probe added one: every world feature on, in the Hub with a
spade in hand and a Griffin out, items with 17 lore lines, 300 warm-up rounds and 100 measured. The warp rows
switch on one feature at a time and take the same warp with none on away from it. The last three rows are the
expanded owner report of `:bench:run`. Allocated bytes repeated between runs. Times moved with other builds on
the machine by up to three times, so none are given.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Creatures card, each second | 16,366 B | 6,120 B | Manticore and King Minos have no Griffin rank, and reading none threw two exceptions a second. Keep the count rows until the next dig |
| Diana gear, inventory update | 50,208 B | 544 B | Keep the reading of a slot while its item is equal |
| Diana gear, switch between spade and blade | 61,992 B | 16,318 B | Build the panel and the item cards when a menu asks for them, skip expressions on lore without their literal |
| Diana gear, crown gains coins (crown included) | 66,733 B | 21,219 B | same |
| Diana gear, price update | 37,058 B | 5,416 B | same |
| Diana history, price update | 46,447 B | 9,244 B | Keep the names of 200 years of entries and the value keys |
| Hoppity eggs, warp | 133,664 B | 27,960 B | Read the bundled spots once, and yours once per warp instead of per profile and island fact |
| Diana history, warp | 131,704 B | 20,160 B | as for a price update |
| Diana burrows, warp to the Hub | 126,792 B | 37,128 B | Make the route planner's tables at the first route of two stops |
| Sphinx, warp to the Hub | 91,912 B | 15,248 B | Take each expression from its pattern. Asking the catalogue threw an exception per answer |
| Diana gear, warp | 69,296 B | 39,960 B | One save and one plan per load |
| Diana creatures, warp to the Hub | 56,987 B | 38,256 B | Prepare the bundled names once |
| Diana loot, warp to the Hub | 51,940 B | 29,783 B | same |
| Ordered route, warp | 36,445 B | 16,192 B | Compile the colour expression once (`HexColor`) |
| Refused warp, each chat line | 183 B | 22 B | A literal in front of the expression |
| Diana gear, menu contents | 3,249 B | 1,636 B | Look at a menu's perks only on ticked lines with a level |
| Hoppity eggs, tab list | 1,069 B | 103 B | as for a warp |

Two lessons: `Rarity.parse` and `SkyblockState.compiled` throw inside when they know nothing, which costs far
more than the answer, so ask only with something to read. And a warp builds every feature again: large arrays and
bundled data do not belong in a field that is filled at construction.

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

### Combat results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event. The recordings barely touch combat, so all rows but the first come from a local made-up scene
that is not in the repository: every feature and card on, a visit of 240 ticks to the Hub, the Crimson Isle, Kuudra,
the Spider's Den, the End, the Mist and the Rift, each with a slayer quest, 36 mobs with tags, a full inventory where
one stack changes at a time and menus of 36 buttons. Observers of a value were charged to their class. Other builds ran
on the machine, so no time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Bestiary, menu contents in the recordings | 6,161 B | 2,293 B | The rows below. A menu that opens keeps its title's answer, so an opened menu went from 379 to 455 B |
| Bestiary, a page of 36 mobs / the areas / any other menu | 316,576 / 81,560 / 312 B | 93,976 / 44,616 / 0 B | One matcher per expression and page (`LineMatcher`), title once (`TitleMatch`), plain counts without `BigDecimal`, a mob's key without two expressions compiled in place |
| Bestiary, tab list | 9,582 B | 3,534 B | Same |
| Kuudra profit, chest menu in which no button is recognised | 181,208 B | 6,392 B | Up to eight expressions per lore line: the literal first |
| Kuudra keys, any menu but the shop | 7,672 B | 0 B | No plan depends on it. It worked all five out for every menu event |
| Kuudra keys, inventory change | 6,265 B | 1,585 B | Count only the items a key costs |
| Slayer level / Slayer rewards, slayer menus | 34,576 / 5,064 B | 0 / 168 B | One matcher, literal first |
| Wrong slayer, 36 marks of the Slayer menu after a repaint | 38,592 B | 0 B | One matcher instead of a stream per slot |
| Blaze daggers / Blaze fire, mob update on the Isle | 11,407 / 7,384 B | 1,583 / 1,336 B | A tag line is read once (`TextMemo`); ` hit` before the pillar expression |
| Crimson errands, inventory change / prices with errands open | 4,072 / 4,136 B | 0 / 1,608 B | Work the rows out only when the amount held changed |
| Arrow poison / Shurikens, inventory change | 1,440 / 904 B | 244 / 0 B | Ask for each slot, stop at equal counts |
| Slayer profit, frame after a change / sidebar with new coins / tick | 11,864 / 13,840 / 668 B | 5,620 / 8,496 / 249 B | Texts by tier only when a tier changed, short numbers without `String.format`, expressions compiled once |
| Ghosts, frame after a change | 9,216 B | 5,049 B | Grouped numbers without `String.format` |
| Slayer tracker / Fight time / Slayer level, sidebar | 4,942 / 3,208 / 3,072 B | 3,854 / 2,120 / 1,984 B | `Slayer Quest` before the expression |

### Kuudra, Crimson Isle and Bestiary (Windows, JDK 25, 2026-12-23)

Allocated bytes per event, from a local made-up scene that is not in the repository: every combat feature and card on,
200 counted events after 100 of warmup. Kuudra has 30 mobs with tags (four of them losing health), three crates, six supply
tags and a full inventory while the player walks. The Isle has 16 tab lines with five quests. A purse was charged to its
observers. With `-XX:TieredStopAtLevel=1` the gains are as large or larger.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Kuudra supplies, mob update while hauling / building / boss | 4,828 / 3,066 / 1,080 B | 1,769 / 48 / 48 B | The snapshot is made again only after a change, a tag that stays costs nothing (`TagMemo`), colours without an expression. New shapes are handed over only when they differ, so the world's list is not made again either |
| Kuudra pearl, mob update while hauling / with a pearl in hand | 4,860 / 8,716 B | 624 / 2,022 B | `TagMemo`; the learned spots are written out only after a change; the throw is worked out in plain numbers |
| Runic and Corrupted mobs, 30 plain mobs / six special ones | 4,108 / 13,249 B | 1,447 / 6,217 B | One look settles a plain mob. Only the others are read, once, after the whole snapshot is learned |
| Faction quests, reputation / quest change in the tab list | 21,293 / 26,789 B | 7,113 / 11,203 B | The card keeps its lists until a quest, a run or a kill changes them, and numbers go without `String.format` |
| Kuudra keys, purse change on the Isle / in Kuudra, short of coins | 6,989 / 7,624 B | 3,484 / 5,048 B | The five tiers share stock and prices. The card is still made again, since it shows the missing coins |
| The same with coins for every key | 6,416 / 6,073 B | 120 / 120 B | Compare first: most purse changes leave every key as affordable as it was |
| Kuudra keys, prices / reputation | 6,864 / 8,681 B | 2,208 / 4,324 B | Equal plans end the update |
| Bestiary, page of 36 mobs opened again / repainted with one new count | 120,546 / 114,685 B | 27,647 / 27,774 B | An item that says the same is not read again, the ranking keeps only the rows it shows, and a mob is saved when more than the time of the look changed (the time alone once an hour) |
| Bestiary, the same page with 36 new counts | 103,021 B | 86,463 B | Every item has to be read. About 2 KB per mob, most of it the texts of its numbers |

### Shared costs in core, combat and foraging (Windows, JDK 25, 2026-12-23)

Allocated bytes per event, #1259, from local scenes that are not in the repository, run with `-XX:TieredStopAtLevel=1` so
that nothing short-lived is optimised away: 36 mobs with tags (four losing health, six hurt) around a walking player, the
same with a Kuudra build of six piles, an inventory of 36 stacks, menus of 36 icons with 17 lore lines, two Attribute
pages of 28 shards opened in turn. The `:bench:run` rows are the usual run, without that flag. No time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Island change, the performance pack alone | 225,800 B | 108,568 B | `RenderLimitRegistry` merges when somebody reads, not for every feature that starts. The one merge of the next read (6,920 B) is counted |
| Joining or leaving, all features (`:bench:run`) | 755 KB | 717 KB | The same, without that one merge: the replay draws nothing |
| Icon marks, first frame of a menu of 54 icons, 8 features | 11,760 B | 3,552 B | `SlotOverlayRegistry` copied its list of features for every slot. The lists are now replaced when a feature comes or goes |
| Menu slot marks, the same menu after a repaint | 8,240 B | 32 B | The same |
| Slot marks after a tick, all features (`:bench:run`) | 2,604 B | 1,405 B | The same |
| Hunting Box / Fusion / Attributes, repaint of any other menu | 594 / 594 / 762 B | 0 / 0 / 0 B | The title first: comparing two menus compares every lore line |
| Attributes, page opened | 105,951 B | 73,469 B | A shard that says the same is saved again once an hour (`SAVED_WITHIN`), and the table of levels stays. Half of the rest is reading the 28 new icons |
| Mob health, 36 mobs / in Kuudra | 8,976 / 8,150 B | 3,933 / 3,639 B | A mob keeps its family and its estimate, the lists of an update are used again, percent texts are made once |
| Deployables, 36 mobs / in Kuudra | 2,312 / 2,540 B | 490 / 492 B | `TagMemo`, one matcher per expression, no lists without a deployable |
| Kuudra build, building with six piles | 5,779 B | 1,602 B | `TagMemo`, one matcher per expression, a pile that looks the same keeps its marks |
| Faction quests, inventory change without / with an open Fetch quest | 2,888 / 3,616 B | 32 / 1,784 B | Stacks are counted when a quest asks, and only its items |

### Garden results

Crop Fever effects draw and allocate nothing per frame while idle. Each drift resolves one stack and prepares up to 24 positions and speeds once.

Windows, JDK 25, 2026-12-21. Allocated bytes per operation. The Garden-only probe used
`ReplayHarness` and `CostMeter` with 800 warmups and 2,000 measured calls. It repeated a barn
with 60 tagged mobs, two waiting visitors and three reported pests on two plots. The sidebar
alternated 15-line snapshots. The unrelated menu had 36 items with five lore lines each.
The hidden logbook test used 36 entries with two lines each and isolated the logbook change.
The two helper tests used 20,000 warmups and 100,000 calls with thread allocation counters.
Concurrent builds affected timings, so these figures describe allocation savings.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Visitor markers, barn mob update | 115,502 B | 13,923 B | Remember label readings and group bodies and stands by waiting name. |
| Visitor markers, unrelated menu | 102,073 B | 4,984 B | Reuse the offer matcher and the barn label readings. |
| Visitor stock, unrelated menu | 24,636 B | 200 B | Reuse the offer matcher and avoid clearing an already empty list. |
| Visitor value, unrelated menu | 24,512 B | 168 B | Reset one matcher across the whole page of lore. |
| Visitor log, unrelated menu | 5,568 B | 369 B | Scan button names with one matcher. |
| Visitor log, hidden logbook page | 105,563 B | 68,381 B | Reuse count matchers and build cards only on request. |
| Pest finder, tick with active route | 2,704 B | 1,003 B | Remember species and plot text, find the nearest pest during counting and share distances. |
| Pest finder, sidebar | 2,700 B | 331 B | Reset one plot matcher across the lines. |
| Garden shops, sidebar | 2,575 B | 39 B | Check the medal literal before matching the built-in wording. |
| Farming tool lookup | 346 B | 10 B | Walk a fixed prefix list for a hoe, a dicer and an unrelated item in rotation. |
| Garden HUD, compact number | 613 B | 48 B | Round ordinary values in integer tenths and append the suffix directly. |
| Greenhouse, slots after tick (full replay) | 655 B | 0 B | Only beacons and water buckets need a diagnostics title check. |
| Garden shops, sidebar (full replay) | 490 B | 20 B | Skip unrelated lines before creating a matcher. |
| Visitor stock, menu close (full replay) | 64 B | 16 B | Skip repeated clears while the shopping list is empty. |
| Pest finder, tick (full replay) | 110 B | 42 B | Share readings and route work during the recorded Garden visit. |

Full replay rows use all events of that kind, including time outside the Garden. The second
measurement used the same recordings with all owners listed via `Bench.shares` after two warmups.

### Garden results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event. The first five rows come from `:bench:run` with every owner listed. The others come from a
local probe with every feature on: a player farming wheat (hoe with 17 lore lines, its counter moving every second
tick, a full inventory, five visitors waiting, one offer read, all collections known), a menu of 45 buttons that are
not ours, and the Garden menus of the recordings. Observers of a value were charged to their class. Other builds ran on
the machine, so no time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Visitor stock, inventory change without an offer | 7,320 B | 0 B | Count the stacks when somebody asks |
| Farming Fortune, menu contents | 7,151 B | 872 B | One matcher for every item name (`LineMatcher`) |
| Harvest Feast / Contest rewards, menu contents | 280 / 168 B | 0 B | Match the title once (`TitleMatch`) |
| Plot costs / Plot borders, menu contents | 292 / 232 B | 63 / 62 B | Same, and the rows below |
| Desk pests, menu contents | 93 B | 29 B | Title before the tab list's plots |
| Farming weight, each harvest | 28,625 B | 8,332 B | Only the farmed crop is weighed again, the card's details are written when it is opened |
| Farming Fortune, each harvest | 4,816 B | 339 B | Read the tool again only when a Fortune line changed, refresh once a second for the age |
| Farming rate, each harvest | 3,160 B | 2,553 B | Keep the milestone progress of the other 12 crops |
| Visitor stock, inventory change with an offer, counter moved | 21,176 B | 0 B | Same items and counts: nothing to work out |
| Stereo disc / Vacuum, inventory change | 6,072 / 1,000 B | 3 / 32 B | Ask for each slot, literal before the expression |
| Visitor stock, any other menu | 13,656 B | 200 B | Work the list out again only when a sack reading got an hour older or recipes loaded |
| Visitor markers / Desk pests, any other menu | 1,214 / 1,344 B | 408 / 0 B | Return early |
| Plot costs, Configure Plots | 190,465 B | 43,197 B | One matcher per expression and page, make a plot's hover card when it is hovered |
| Plot borders, Configure Plots | 128,395 B | 23,171 B | Same, and `String.matches` compiled an expression per plot |
| Desk pests / Pest finder / Fortune, Configure Plots | 43,484 / 35,840 / 22,789 B | 18,720 / 6,216 / 3,533 B | One matcher per expression and page |
| Farming, Crop Milestones | 97,864 B | 32,752 B | Same |
| Farming, milestone marks, slots after tick | 5,652 B | 0 B | A button keeps its mark while its name is the same |

A pickup that changes a count still works the whole shopping list out, about 14 KB with an offer open.

### Foraging results (Windows, JDK 25, 2026-12-22)

Cells give **mean µs / worst µs / bytes** per owner per operation. A local foraging-only
ReplayHarness probe used CostMeter with four active processors, 3,000 warmups and 3,000
measured calls per island. Each update repeated 60 Zombies with ten distinct health tags,
no plants and no active hunt. Sweep used idle Galatea ticks before profile detection.
These are repeated misses. The worst single call includes pauses and rose for Queen Ant.

| Work | Before | After | Why |
| --- | --- | --- | --- |
| Critters, Galatea mob update | 13.094 / 2384.8 / 13885 | 2.910 / 195.6 / 490 | Reuse name readings and skip sorting empty sightings and spots |
| Tree progress, Galatea mob update | 3.161 / 154.7 / 9640 | 1.742 / 98.9 / 365 | Remember progress text and misses while checking cutters and distance live |
| Plants, Galatea mob update | 3.642 / 187.6 / 1664 | 1.414 / 140.4 / 232 | Skip empty scans, sorting, drawing and totals maps |
| Queen Ant, Torrhus mob update | 1.939 / 27.9 / 8160 | 1.000 / 84.7 / 105 | Classify each distinct name once while refreshing spawn IDs |
| Safari, mob update | 2.007 / 1852.0 / 10632 | 1.219 / 29.1 / 445 | Reuse label readings independently of entity IDs and expiry |
| Sweep, idle tick | 0.317 / 10.2 / 56 | 0.142 / 5.1 / 0 | Compare the last published count directly and avoid boxing missing counters |

### Foraging results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per event, local scenes that are not in the repository: Galatea, Torrhus Canyon, the Park, the
Critter Safari and the menus, 36 stacks with 17 lore lines, 40 mobs, one icon or stack changing per event. Each feature
ran alone and the bytes of a game without features are taken off. Run with `-XX:TieredStopAtLevel=1`, so nothing
short-lived is optimised away and two runs give the same numbers. No time gain is claimed.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Hunting Box repaint, every foraging feature | 1,444,815 B | 100,484 B | The rows below; Fusion and Attributes read the saved box again with every repaint, now only the shards whose label changed |
| Hunting Box repaint | 1,110,155 B | 46,954 B | One changed icon is one icon to read (`IconMemo`), a shard's saved text is made once, hover cards when hovered. Without news the views stay |
| Hunting Box open, prices | 275,084 B | 22,668 B | Hover cards made 45 at a time |
| Attribute Menu, page opened | 980,240 B | 194,526 B | One matcher per expression and page, saved texts of the other pages kept |
| Attributes, prices | 119,840 B | 38,336 B | The table of levels is made again only when a level changed |
| Fusion results / box, repaint | 345,401 / 268,633 B | 21,401 / 16,113 B | Same as the Hunting Box, and the stored shards are kept with the box |
| Fusion results / box, prices | 270,472 / 193,608 B | 14,752 / 9,464 B | Same |
| Confirm Fusion, repaint | 29,472 B | 8,984 B | One matcher per expression, stored shards kept |
| Heart of the Forest, repaint | 260,024 B | 9,696 B | Read a perk again when its lore changed (`HotfIcons`), publish only news |
| Heart of the Forest, slot marks after a repaint | 192,464 B | 8,896 B | The marks use the same readings |
| Heart of the Forest, panel after a repaint | 116,008 B | 44,560 B | Kept while the perks, balance and settings are the same |
| Lottery, Heart of the Forest repaint | 5,448 B | 3,280 B | One matcher per expression |
| Wood rate, inventory change without logs | 4,160 B | 24 B | A stack is looked up once, equal counts end there |
| Wood rate, logs gained | 9,230 B | 4,714 B | Same, and counter names are made once |
| Throwing Axe, tick while aiming on the move | 11,088 B | 1,868 B | The flight makes no points, only its blocks |
| Capsule aim, tick on the move | 7,498 B | 3,478 B | Test the boxes without making a point per step |
| Capsule helper / aim, mob update | 3,964 / 3,951 B | 988 / 975 B | A tag's text is matched once while it shows (`TextMemo`) |
| Honeyhives, mob update with 8 hives | 9,577 B | 3,657 B | The nearest hive is found without streams and positions |
| Sweep, Stats list changed (Hub) | 4,121 B | 1,014 B | Estimates are worked out again only for another Sweep or a new measurement |
| Tree progress, mob update without a tree | 1,512 B | 72 B | Check for `TREE` before remembering a tag |
| Critters / Plants, mob update in view | 8,102 / 7,014 B | 6,064 / 5,742 B | Loops and plain distances instead of streams |
| Invisibugs, mob update without particles | 1,327 B | 0 B | Mobs are looked at when a particle needs them |
| Park quests / Starlyn contest, inventory change | 1,528 / 1,088 B | 0 / 0 B | Ask for the 36 slots, stop when the logs are the same |

A hover card costs its 5 KB when the pointer first rests on the icon.

### Performance pack results (Windows, JDK 25, 2026-12-22)

Full replay with two warmups and temporary per-owner reporting in `Bench.shares`. Bytes are
averages over all 35,460 ticks, 8,451 entity updates or 22 connection events, including time outside active islands.
The last row is a separate one-hour simulation at two samples per second, alternating 10 and
20 hooks every 30 seconds so that one phase never qualifies.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Render presets per tick | 946.9 B | 0.8 B | Skip the registry merge when the preset is unchanged, including off. |
| Distance limits per entity update | 127.3 B | 0 B | Reuse the plan while protected IDs and inputs match. |
| Distance limits per tick | 6.6 B | 0.8 B | The island check reuses the same plan. |
| Dying mobs per entity update | 96.1 B | 0 B | Allocate a set only for exceptions and reuse unchanged rules. |
| Dying mobs per tick | 7.0 B | 2.4 B | Skip unchanged rules and value updates during island checks. |
| Distance limits per connection event | 379.6 B | 0 B | Skip rebuilding when the reset leaves the same protected IDs. |
| Dying mobs per connection event | 45.8 B | 0 B | The same empty reset can reuse the existing rule. |
| World clutter per tick | 4.6 B | 2.3 B | Poll status only. Island and setting changes already refresh the rule. |
| Particles per tick | 14.8 B | 10.2 B | Publish the profile label when rebuilding rules. |
| Diana burrow faces | Synthetic coverage tests | No live timing | One tick timer only with a held spade and nearby candidates. At most three local entity queries per tick. No block rays until a dying body crosses a cell, then at most 192 per block. Publish only changes. |
| Diana travel | Synthetic time mode, 10 and 30 stops | 10.5–17.4 µs and 307–365 µs per plan, 2–7 ns per stationary sample | Three warm batches of 2,000 plans (seed 405, default warps, 240 s old, alternating origins three blocks apart) and two million samples per batch, excluding position lookup and scheduling. Cache weights and landing delays per plan. Every two ticks during a trip, write into 100 preallocated slots for up to 20 s. Only jumps scan landings. Check arrival each tick while a warp is suggested. No live timings yet. |
| Diana route | Synthetic, 10 and 30 stops | 8–12 µs and 161–212 µs per plan | Three warm batches of 2,000 plans, seed 405, default warps, moving three blocks each time. At most 378 and 3,828 candidate scores per fresh plan. Three passes of relocations and reversals. At most one extra search with the held first stop fixed. Reuse 9 of 10 calls (90%) in the 0.3-block movement test, then replan at three blocks. No live route recording. |
| Diana chains | No chain recording | Synthetic tests only | Seven timers, one arrow list and one spade prediction per chain. Every four ticks during scanning, prune against shown stops and cache a step per route marker (up to 30). Indexed scans add no allocation on unchanged refreshes. One expiry wake-up while idle. |
| Diana arrow guess | No arrow in recordings | Synthetic tests only | Watch dust for four seconds after a non-final dig. Cap at 64 nearby packets, one linear scan per plausible tip and one ray walk up to 600 steps per arrow. Check up to 32 two-block columns every four ticks while showing a chain. No allocation for unchanged chain pruning. |
| Diana spade guess | No trail in recordings | 30 fits under 20 ms in a unit micro-check | Three-second packet watch per cast. Filter before fitting, then validate a settled block without scanning again unless contradicted. No per-frame work. |
| Fishing FPS trial, retained hook counts | 3,240 entries | 1 frequency | Store the number of occurrences of each accepted count for the median. |

### Performance pack results, second review (Windows, JDK 25, 2026-12-23)

Allocated bytes per entity update, from a local scene, because the recordings hold no Sludge crowd and no protected
mobs: 40 Sludges with labels in the Crystal Hollows, or 60 mobs of which 3 are starred, 2,000 warmups and 2,000
measured updates, every performance feature on. The ids of the 60 mobs change every 50 updates.

| Work | Before | After | Why |
| --- | ---: | ---: | --- |
| Sludge crowds, player standing | 11,496 B | 224 B | One pass over labels and bodies without id sets, primitive arrays for the last second of distances, and unchanged ids return the same set (`IdSet`) |
| Sludge crowds, player walking | 13,184 B | 924 B | The same, plus the merge below |
| Dying mobs, 3 kept mobs | 1,246 B | 170 B | `IdSet`, plus the merge below |
| Distance limits, 3 kept mobs | 1,259 B | 180 B | The same |
| Dying mobs / distance limits per tick, 3 kept mobs | 38.0 / 34.5 B | 4.4 / 0.8 B | The island check once a second reads the same ids |
| Joining or leaving, all features (`:bench:run`) | 926 KB | 755 KB | `RenderLimitRegistry` merged all rules again for each feature that changed one. It skips empty rules and copies only lists that gain something |
| Island change, all features (`:bench:run`) | 3,502 KB | 3,200 KB | The same |

One changed rule with the whole pack on went from about 29 to 8 KB, worked out from the 60-mob scene.

Dropped item size reuses the model bounds and one scratch pose. A known drop
needs a primitive entity-ID lookup and a stack identity check. Unknown rarities
are cached too. The cache clears above 2,048 entries. Frame cost is unmeasured.

Dropped item outlines use only the items Minecraft extracts. No world scan,
sort or sight checks while off or without candidates. Eligible drops share
the size cache and sort by distance each frame. Sight records cap at 2,048.
At most 24 new corridor checks per client tick across all frames, each up to
48 one-block segments plus rounding at the endpoint. Clear results last three
ticks within the checked corridor, blocked ones 24 ticks. Block changes
invalidate affected corridors. In the synthetic 500-blocked-drop test, three
frames per tick share the budget and the first pass takes 21 ticks. At most
40 extra outlined items by default, 64 at the highest setting. Live frame
time and GPU cost remain unmeasured.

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

| Feature | Work limit |
| --- | --- |
| Carnival | Hub and perk gate. Anchored chat and prefix checks, area-only sidebar, matching game watches only. Guides at most every two ticks. Changed shapes only, max 60. Changed fruit board only, 4,000 attempts or 3 ms of sampling, off render. |
| Hoppity eggs | Literal chat anchors before matching. One clock refresh per second plus relevant changes. Publish changed cards only. Capture heads for up to two seconds per collection. Cache shapes until island, spot, readiness, share, setting or eight-block movement changes. Maximum 15 shapes. |
| Rabbit collection | Literal chat anchors. Check title or type before first contents, then only the named button or collection heads. Check calendar once a second and timeouts only for open finds. Rebuild on changes. Flush dirty profile labels once per minute and on profile exit or deactivation. |


## Item details

`items.details` checks item type, ID or attributes before matching lore. The two tooltip
callbacks share one result by item identity and Shift, invalidated by setting changes
and local day boundaries for dated items. Empty answers are shared. Held values update
on item and setting changes and one scheduled refresh at local midnight.
No scans of other slots, requests or saved state.

## Rules that keep it fast

**Sludge crowds** requests no mob reads while off or outside the Crystal Hollows.
Until the crowd gate opens, each shared four-tick read only counts confirmed Sludges.
While active it keeps a rolling second of distances per present Sludge and drops missing
IDs each read. Only a hidden body warrants checking tags. Render IDs and values update
only on change. No per-frame feature scan. FPS not measured.

| Feature | Chat filters | Scheduled work |
| --- | --- | --- |
| Fire Sale | None | Parse only on activation and Fire Sales changes. One 20-tick task while a reading is retained. No disk access or island scan. |
| Kuudra Fresh Tools | `Your Fresh` and `Party > ` | Every 20 ticks while timers run. No idle ticker or entity scan. |

| Feature | Idle work | Active limit |
| --- | --- | --- |
| Fairy Souls | Load the bundled data once off-thread. Literal chat anchors on supported islands. No periodic work without locations. | Check movement every 20 ticks. Compare squared distances and retain unchanged marks, at most 40. Outside a hunt nothing is drawn and the position is not read. `FairySoulsTest` holds a walk past 120 places under 30 KB a second (7 KB measured). `AreaScenes` plays a Hub hunt with the bundled list: 700 bytes a tick, 33 KB for a find (new route, card and save). Reorder up to 120 points on progress changes or 24 blocks of movement, with one 2-opt pass and at most 10 visible legs. |
| Dojo | Check island, area and literal chat anchors before matching. No world watches outside the selected test. | Guides every two ticks, Control and Stamina every four. Centre search stops before two 30 × 1 × 30 slices (1,800 cells). Tenacity retains 64 samples for 250 ms. At most 24 depth-tested marks, published only on change. |

- **Text that repeats is read once.** Name tags, lore and tab lines come back several times a second
  unchanged. Put the matching behind `api.text.TextMemo`.
- **A menu title is matched once.** It comes back with every repaint and for every slot. In `features/items`,
  `features/garden`, `features/dungeons` and `features/foraging` use `TitleMatch`, which also follows remote pattern corrections.
- **A repaint is one changed icon.** Hypixel sends the whole menu again. Keep what each icon meant while it is equal (`IconMemo` in
  `features/foraging`), leave the views alone when nothing changed, and make a hover card when it is hovered (`HoverCards`).
- **A value observer runs on every change of the value.** The held farming tool changes with every harvest, because its
  counter does. Compare what you read from it before working anything out.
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

## The whole mod, second round (#1374, 2026-12-25)

Six lanes at once, measured against commit 2c857530a on the same cloud machine. Bytes repeat within a few percent; times
there are noisy and only given where the bytes do not tell the story. Nothing looks or behaves differently on purpose; the
three small exceptions are at the end.

| Work, every feature on | Before | After |
| --- | ---: | ---: |
| Action bar / sidebar / tab list | 4,337 / 12,132 / 52,679 B | 1,628 / 4,676 / 21,190 B |
| Chat line / busy lobby | 42,093 / 3,059 B | 35,427 / 2,177 B |
| 60 mobs with name tags | 70,625 B | 30,053 B |
| Menu opened / contents / tooltip | 18,289 / 53,302 / 2,381 B | 12,927 / 31,536 / 1,374 B |
| HUD frame after a tick, Diana / Kuudra / Rift scene | 196,838 / 185,475 / 171,365 B | 81,232 / 62,417 / 60,911 B |
| Island change / joining | 3,684 / 759 KB | 1,946 / 90 KB |
| Island change after half an hour of play | 5.1 MB | 2.2 MB |
| Client initializer | 292 MB allocated | 110 MB |
| Module list, cold | 35.3 MB, 1,320 classes | 2.2 MB, 215 classes |
| Kept by the mod in the running client | 27.1 MB | 19.9 MB |
| Class memory in the bench | 67.6 MB | 63.4 MB |
| In the Hub, defaults: our HUD per frame / our four busiest ticks | 95,864 / 135,528 B | 29,424 / 37,216 B |
| 200 marks in the world, per frame | 389,960 B, 8,996 vertices | 112,680 B, 4,548 vertices |
| 14 new chat lines / tab list of 80 | 406,216 / 116,304 B | 64,768 / 6,120 B |
| Menu with 54 items, per tick | 790,280 B | 42,944 B |
| Remembered ground at 8 / 16 / 32 chunks (far terrain) | 24 / 84 / 262 MB | 7 / 23 / 45 MB |
| The mod jar (the second with what else landed that night) | 17.3 MB | 13.5 MB |

The rows are from the lanes, each measured alone; the features that landed on main the same night cost a little on top.

- **Steady work.** The HUD works out places with one reusable seat per card, not with maps per question. A stack that is
  split is drawn once. A tooltip walks one copy of its providers, replaced when one comes or goes. A slot mark reads only
  what it draws: it is asked for every slot of a page. Value observers are charged to the feature that observes. Spikes in
  the bench's "tick" are file writes that run inline there; in the game they are off the client thread (`core.background`).
- **Expressions.** `String.replaceAll` and `matches` make their expression again on every call (about 1.5 KB). The new
  limits found one behind every item without a price: `ProductNames`. Make it a constant.
- **Start and island changes.** A warp stops every feature and starts those of the new island in one frame. `Warps` in
  `bench` plays 24 islands after half an hour of play, and `BudgetTest` holds each feature to 140,000 bytes and 12 ms a
  warp and all of them to 7,500 bytes on average. Read bundled data once into a static, compile expressions once, make
  labels and keys once, look things up when a line needs them, and do not save at a start what the next save writes anyway.
  Nothing may ask all features for their settings while the game starts: `/sbu diagnostics` did, and now reads them at its
  first use, which can take about 0.15 s. One HTTP client is made by the first download, for all.
- **Memory.** Bundled and downloaded tables are read row by row into packed arrays, never through a whole JSON tree: the
  Bazaar needs a heap of 9 MB to read instead of 69. `LongSessionTest` holds what the mod keeps to 32 MB (26 at first; 30 on 2027-01-02) and its growth to 2 MB.
- **Drawing.** `:bench` does not see `platform/`; measure it with `-PsbuMarks=world` (frames and ticks), `-PsbuMarks=`
  (marks, reads) and `-PsbuCost` (bytes, elements and vertices per screen). Compare runs with the same flags only. Marks
  out of view are not handed to the game (`ShapeSight`). `-PsbuMarks=pictures` compares
  pictures with and without that; pictures with marks need `DrawnFrame`, since `takeScreenshot` never shows them. A name tag, tab line or
  slot is read again only when its component or stack is another object, and all of them every 100 ticks. An outline's
  copies share one placing of letters (`TextCopies`). `QuadBatch` stores two corners per rectangle until a turned one joins;
  never split a batch for it. In a mixin on a hot path use `@ModifyVariable` or `@Inject`, not `@WrapOperation`: it boxes
  its arguments on every call.
- **Jar.** The mod jar holds one jar per module. Those are stored, not packed, so the outer jar packs thousands of small
  classes together (3.3 MB less). Classes carry no names of local variables; `-PlocalNames` keeps them for a debugger.
- **Scenes.** `GuideScenes`, `PlayScenes`, `TourScenes` and `MomentScenes` play guides, what a player adds, every island and
  chat line, and what happens in one room, fight or season. To add a moment: warm up for 36 uncounted steps, use nothing
  random and only made-up text, name a value that must change, add a limit a little above the costliest feature in
  `Budget.MOMENTS`, and its owner in `BudgetTest`; the wasteful feature must trip it. `-PsbuPlain` runs the bench without
  the optimising compiler: set limits from those bytes. "Features that did next to nothing" at the end of `:bench:run`
  lists what no scene exercises (46 of 560 then): give one a scene before trusting its number. Do not walk `Map.of` on a
  path that may stop early: its order is random per start.
- **Behaves differently:** a sidebar line that changes without a packet shows within 250 ms instead of 50. A hidden card
  is not built, so its errors are reported only once it shows, and a "when active" card the player just made visible waits
  for its next change. Placements that form a circle (only in a file edited by hand) may break at another card.
- **Left:** lambdas are about 16 MB of class memory, Bazaar history up to 4 MB. Every kill writes the whole collection log
  as one text, about 80 KB for a full one.

## Left alone on purpose

- **Text edges.** In the Overhaul look a text is drawn up to nine times (shadow and outline), which makes
  the scoreboard the costliest part in `/sbu cost`: 0.8 ms per frame in a cloud test with a cold JVM and
  software rendering. A real PC was not measured. Merging the copies means replacing the game's own glyph
  preparation and layer order, which can break with every Minecraft update. Do it only if `/sbu cost`
  on a real PC shows the scoreboard above about 0.3 ms per frame.
- **Features.** No single one stands out; all together are about 0.15 % of the time.

## Dungeon copilot

| Work | Limit | Invalidation |
| --- | --- | --- |
| Next action | One snapshot and up to 27 ordered rules per tick, no scan or frame work | Value, chat or setting change, or pending hold. Rebuild the card only for a changed line or restored HUD. |

## Speedrun roles

| Work | Limit | Invalidation |
| --- | --- | --- |
| Next room | Every four ticks one search over at most 36 map squares, no world or map read of its own | A new result only. Shapes and the map card change only with it, the line's start with the player. |

## Dark Monoliths

Outside Glacite in the Dwarven Mines, every ten ticks one sight-tested egg search
within eight blocks and at most one 5×5×5 visible cube. Rotate among learned or
bundled spots (14 since the open data) within 24 blocks, nearest first. No cube without a nearby spot.
Unavailable reads skip both searches. Only changed shapes reach the renderer.

## Dungeon map (#954)

| Work | Limit | Invalidation |
| --- | --- | --- |
| Dungeon rooms | One 129-block column per segment plus adjacent candidates, one hash after two equal reads. Four one-block probes per complete round (up to eight rounds). At most three columns and four probes held, ≤391 blocks. | Check cell every five ticks. One new request per ten ticks, retry missing reads after twenty. Settled rooms use cached cells. Release on exit or boss. |
| Watched inventory | Slot 8 and one 16 KiB CRC32 every five ticks | No watch outside dungeons or while hidden in boss |
| Picture | 36 tiles and up to 60 connections | Decode when the pixels change, retry a missing layout when the floor arrives |
| HUD rooms | At most 11×11 grid with equal fills joined into bars, kept until rooms, labels, counts or settings change | Layout, labels, counts, target or settings changes |
| HUD people | One arrow and up to four faces over the kept rooms | A step of half a map pixel or a new heading |

The budget has a scene with a full map, three people walking all the time and a new room every five seconds: 5.0 µs and
2.4 KB a tick (2026-12-25). Drawing the rooms again with every step took 16.9 µs and 10.3 KB. Recordings lack pixels, so DungeonMapTest
also checks one decode over 100 ticks with a fixed picture.

### Mantid and Garden tool sounds

Both features are opt-in and Garden-only. Mantid shares the anchored loot pattern, checks up to
four slots per kill and scans at most 20 deadlines per kill or once a second while occupied.
A crop break updates one timestamp. The Garden details use published values. Quiet watches two
sound ids, checks each matching play in constant time and refreshes hook and counter values once
a second, on changes and after suppression. No world scans or network requests.

### Quiet fishing sounds

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `items.ah_browser` | Read controls on menu changes, reuse unchanged slot readings and cache verdicts. Rank up to 30 pages of 24 listings. Hover and slot providers read cached results. | Open menu refresh checks deadlines and stale prices. One expiry after close. No polling or network calls outside the browser. |
| `fishing.notices` | Two literal chat anchors, phase comparison on clock changes and a local bobber deadline. | No scheduled work or saved state. |
| Banshee in `fishing.mute` | Watch only ghast ambient while fishing in the Bayou. Check one rounded pitch step per candidate and count individual stops separately. | Reuse the 20-tick check to release an expired watch. Each play checks expiry immediately. |
| `fishing.mute` | Rebuild on island, zone, pet or setting changes. Replace only changed maps, taking a final count and a new baseline for the affected IDs. | No per-tick work. One check every 20 ticks polls stopped plays only with rules installed. |

### Profile viewer

| Feature | Work on change | Idle work |
| --- | --- | --- |
| Profile viewer · Net worth | 400 stacks, 100 distinct keys, 100 warmups then 500 computations averaged 0.05–0.18 ms across two local runs. 75% cold hits, 100% warm hits. Prices and mode changes invalidate the cache. | No tick work or requests |
| `everyday.profile` | Reads published changes and relevant snapshots. Prices changed holdings locally. Builds chest pages only while open. Saves dirty sheets after 600 ticks and on profile or lifecycle transitions. | No tick listener or network |

### Farming weight

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `garden.dna_analyzer` | Validate 36 cells. Cache by colours and ends rule. At most 9 x 24 x 24 transitions per pass. Constant-time slot lookup, guard checks slot first. | One title suffix check per menu update |
| `garden.greenhouse_layout` | Only by the beds of a plot with a layout: one 10 x 1 x 10 block read and the heads in it, twice a second. Marks are rebuilt when a crop or the hand changes. | In your own Garden, a position check and one saved text twice a second |
| `garden.phantomleaf` | Hunt-only watch and one timeout check per second. Scan ring intervals within 63 x 63, then filter survivors. Rebuild marks on changes only. | Garden chat substring check, no idle watch or timer |
| `garden.weight` | First menu contents only, gated by type or Anita title, then crop id or item name before lore. Farming XP checks skill first. Held items check tool mapping before counters. Recompute on changes, update the HUD through values, save closes at most once a minute and on deactivate. | No tick listener or network |

### Dungeonbreaker

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `dungeons.breaker` | Held item and inventory changes check the id before scanning short lore lines. Chat anchored on `You don't have enough charges`. Median over at most eight samples. | No tick listener. Slot numbers cached by item identity for inventory and hotbar. |

### Museum donations

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `items.museum` | Read first contents by menu type or title, check profile slot 34 only for paired counters. Index the daily catalogue once. Rank on Museum reads using inventory and saved storage. Cache the panel. Tooltip checks the id map and donation flag. | Dirty tracker save every 1,200 ticks and on deactivate. No requests. |

### Storage search

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `items.storage` | Idle outside storage menus. Item texts are prepared once a page and reused for every key press; 27 full pages take about 2 ms a key. Results are kept until the words, the pages or the prices change. | One label a changed page, `visits` at most once a minute. The pages stay in memory across warps. |

### Diana loot share

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `world.diana_rare` | Snapshot visible ids on the first pending attack. Parse only new nearby tags while matching hits. Reuse the mob read and encounter timer for results. | Empty check without hits or damage. No parsing without a rare. One look per party chat line, only in the Hub during the ritual. No attack subscription when disabled. |
| `world.diana_spade_sound` | Check cached inventory on changes. Reuse exact ID maps and schedule a five-second delay on removal. No per-sound listener. | Hub only. Check hook health every 20 ticks. Count on install, every 20 ticks while installed and on close. |
| `world.diana_gear` | Changed menu snapshots queue one scan on the next tick. Readings, settings, quotes and published inputs rebuild advice and cached elements. The profile book holds at most 192 entries. | No idle timer or price lookup during drawing. |
| `world.diana_history` | Probe the current year and up to 200 prior years on load, profile, settings, price changes and opening. Reuse finished events while open and check the current term every 20 ticks. | No timer while closed. No quotes during drawing. |

### Starlyn coupon shops

`foraging.coupons` retains the latest inventory snapshot. It checks the title before reading
lore and caches the page and panel by menu contents. Only an open coupon shop needs repricing
on price, inventory, sack or setting changes. No ticking, polling or network requests.

### Dungeon people

| Feature | Work on change | Idle work |
| --- | --- | --- |
| `dungeons.teammates` | One map lookup per player body in the shared mob read, one sight line per visible teammate on every second read. Shapes and distances go out only when they changed. | Bodies are asked for only with a living teammate |
| `dungeons.livid` | Names of player bodies once per id during the fight. Hidden ids go out only when they changed. | Heartbeats and bodies only during the fight on F5 and M5 |

### Fossil solver

`mining.fossil_solver` checks the title once per menu update. In the excavator it reads 54 panes and one set of lore
lines, and plans only when the board changed. A plan works out at most about 4,000 small boards (bounded by
`FossilPlanTest`), 0.3 ms on average on a cloud machine, and remembers them up to 60,000. The slot marks are an array
lookup. No tick or frame work.

### Gummy reminder

Reuse the effects pass for the countdown. Check weapon lore only on an eligible attack and query inventory once per reminder.

### Enderman sounds

Only enabled in the End. Replace the playback subscription only on a changed rule map. Sample hook availability once a second.

### Party outlines

Tags and party members share one body watch. Release it when both sets are empty. Only saved tags need a nameplate editor or lobby alert polling. Roster requests share the Mod API gate and have no timer.

### Whip trails

`performance.whip_trails` owns no watch, timer or line history while off.
The optional particle hooks check for an active rule and use packet identity.
No new event, string or collection per packet. Only dust goes through the colour
and line tests. Two fixed histories hold the last position and direction for
each weapon. Settings changes and warps discard them. Both observation streams
run normally. Savings start at engine insertion, after construction. Check
`/sbu diagnostics` for filtered dust. Live FPS impact unmeasured.

### Low enough to catch, fire on mobs, own name

`combat.catch_ready` asks for the mob read only while a huntaxe or Black Hole is in hand. Each read then does one
pass over the mobs. The world marks change only when an outline does. `performance.entity_fire` costs one flag per
drawn entity, `performance.own_name` one comparison per name that vanilla considers.

### Horsezooka

No tick or frame work without the item in hand: the held item value opens and closes the rule. While
open, one box query around the player per tick, then an id lookup per drawn entity.

### Hide duplicate enchants

`items.enchant_duplicates` runs only during item tooltips. Skip absent lore and hidden or empty
enchantments. A weak stack cache stores hits and misses until the parsed item, enchantments,
language, accepted lore edits or rules change. Repeat hovers compare component identities and
the vanilla prefix without parsing lore text again. No tick work.

### Quieter mining sounds

Off by default. Read changed Hollows sidebars and reuse held item, area and corpse values. Check height each tick only at high heat with filtering enabled. Expire a detector swap within one tick and check the deadline again at playback. Watch only the relevant positional sound ids, dropping each subscription as its condition ends. Refresh hook health and tracker values once a second.

### Still hand on updates

`performance.held_still` has no timer or event. The game asks once per hand and tick; unless it wants to animate a change, the answer is returned at once. Only then are both stacks' custom data compared, for the few ticks a real swap takes.

### Smooth tab out

`performance.tab_out` has no timer or event. Per frame the game asks for its frame limit, which costs two comparisons. Per tick one option is read.

### Clear shortbows

`items.shortbow_overlay` has no timer, event or tick. The hook does nothing for a stack without a running cooldown. During one, it is a lookup per drawn stack without allocation. Lore is read once per item snapshot, and again only when the stack or the rules change.

### Harp lane numbers

`items.harp` compares the menu's known type and returns one of seven prebuilt marks: constant time
per slot, no stack reading and no new objects per frame. `Tooltips.hideMenu` runs only for the slot
under the pointer, through the optional slot tooltip hook that already existed, and reads the
item's registry path before any tooltip is built. Without the hook tooltips stay visible;
`/sbu diagnostics` shows it as Menu tooltip filters.
