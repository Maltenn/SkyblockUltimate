# Dungeons: facts, texts, defaults

Compared on 2026-12-24 with the community wiki (hypixelskyblock.minecraft.wiki), Hypixel's patch notes from 0.26.1 to 15 December, and
SkyHanni 38124de, Skyblocker and Odin at that day's commits. Nothing was played live. The patch notes of 18 November and 7 December
could not be opened.

## Wrong, by weight

| Fault | Where | State |
| --- | --- | --- |
| The live score began with 100 skill points whatever was cleared and took 14 for a puzzle, so S and S+ were called too early. The wiki, Skyblocker and Odin: 20 + 80 × rooms − 10 per puzzle − 2 per death. Paul's EZPZ (+10) was missing | `DungeonScore.java:20` | Lane loot |
| 0.27.2 (6 October) cut Simon Says from 5 stages to 4. Our card said `/5` and never saw your last press as the finish | `SimonSequence.java` | Fixed here |
| 0.27.2 cut the number terminal from 14 to 10 and Melody from 4 rows to 3. The live readers count what they see, the practice boards did not | `PracticeBoards.java`, `PracticeMelody.java` | Lane terminals |
| The Mimic was only recognised by the name tag `Mimic`, which no reference reads. Its test posted a death with that name by hand | `DungeonSpecial.java` | Lane loot |
| Kuudra's stun split waited for a line of Elle's that no reference reads. Odin takes `<player> destroyed one of Kuudra's pods!` | `KuudraCues.java:34` | Fixed here, both lines count |
| Our game notes had the old score formula, terminals and devices | `docs/game/dungeons.md`, `docs/game/guides/dungeons.md` | Fixed here |

## Said twice by default

Found by playing one F7 run of real facts through every feature at its default (`WholeRunTest`).

| What | State |
| --- | --- |
| "Wither Key picked up" beside the chat line and the copilot's "Open the Wither door" | Off by default |
| "Blood spawned" at the same moment as the banner "Kill blood", "Blood done" beside the same words on the dungeon card | Off by default |
| "Mimic ?" when the secrets reach 100 %: nobody can act on it (`DungeonSpecial.java:205`) | Loot: drop the line, keep the card |
| "Score 270" seconds before "300 score" when one update passes near both | Loot: fine if the new formula spreads them |
| Class milestone has its own card and a place on the dungeon card (`ClassMilestone.java:81`, `DungeonCard.java:73`) | Endgame or loot: hide the own card while the dungeon card shows |
| Death savers stay on screen for the whole cooldown, up to six minutes, because the countdown keeps the card awake (`Invincibility.java:122`) | Bosses: show it while invincible, in the last seconds and with the details key |

Read and left alone: the Puzzles, Splits, Blessings, Starred, Terminal times and Kuudra cards wait to be added in the HUD editor. Puzzle solvers, devices, Livid and
Blood share one place on the dungeon card. The copilot shows one step, and a role replaces it, never adds a second.

## Not sure

- **After 0.27.2** Hypixel says dialogue, the Watcher and the F7 phases run faster. Odin's timers in December are still ours, but nobody states the
  410 ticks of the Watcher (`BloodTimes.java:9`, lane blood) or Livid's 340 and 260 (`LividGuard.java:9`, lane bosses). Time them once in a live run.
- **Speed points after the limit:** we use the wiki's steps, which the wiki marks for confirmation. Skyblocker counts by percent over the limit and
  gets other numbers on F4, F6 and F7.
- **First death** costs 1 point instead of 2 if that player has a legendary Spirit pet. We cannot see that and count 2; Odin always counts 1.
- **Order of the pods line and Elle's line** on Kuudra: whichever comes first ends the split.
- **Mage milestones:** the wiki's F2 table has 1M at step 3, out of line with every other class. Its Master tables have plain mistakes, so those were
  not compared.

## Checked and right

Bonzo's Mask 360 s and 3 s, Spirit Mask 30 s and 3 s, Phoenix 60 s; Storm, Goldor, Terracotta, Spirit Bear, relic and dragon timers against Odin;
floor levels 1 to 24 and 24 to 36; speed limits and secret shares for each floor; milestones F1 to F7 for damage classes, Tank and Healer; 30 s to
the next run; Croesus' 60 runs and 72 hours; one Kismet a run; 20 Dungeonbreaker charges.

0.28 changed nothing we read in a run (the Coal Mine entrance to the Dungeon Hub closed). 0.26.1 changed stat boosts and class numbers we do not show.

## Patterns

Every dungeon pattern covers the lines the three mods read today. Two notes:

- SkyHanni's `ScoreboardPattern.kt` is no longer in its source. `DungeonText.java:27`, `GuardianPatterns.java:15` and `:23`, `MeterPatterns.java:32` and
  `TeamPatterns.java:7` name it. Odin or Skyblocker still read the same text for the first two files and the meter; `TeamPatterns` and
  `GuardianPatterns.java:23` now rest on that older version alone.
- Lines they read and we do not: "Your ... stats are doubled because you are the only player using this class!" (SkyHanni, hides it).

## Tests

Blocks, clicks, sounds, particles and items have no recorded fact, so posting `BlockChanged`, `BlockUsed`, `SoundHeard`, `ParticleSent`, `ItemUsed`,
`ItemGained` or an inventory by hand is the only way, and the platform posts the same shapes (`WorldSignals.java`, `SlotNetting.java`). `MobDied` does have facts
(`Facts.Entities` with a `dead` row): feed those. New: `WholeRunTest` plays a run from Mort to the team score. A dungeon test needs a server
called `mini...`, or the features cannot tell a rejoin from a new run; most older tests use `m77CK` and so never check that part.
