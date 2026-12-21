# What the mod itself costs

[performance.md](performance.md) is about drawing less of the game. This page is about our own
work on the client thread, and how to keep it small. Issue #795.

## Measure

`./gradlew :bench:run` (about a minute, no Minecraft; add `-PskipPlatform` without Fabric access)
replays the live recordings through every feature, wired as in the game, and prints the mean and
worst time and the allocated bytes per kind of work. `-PsbuJfr` also writes `bench/build/bench.jfr`,
a Java Flight Recorder file that shows which feature the time went to. The numbers depend on the
machine: compare two runs on the same one, and never copy them as FPS claims.

A frame at 144 FPS has 7 ms. Work that comes with a packet or a tick lands in one frame, so its
worst case matters more than its average.

## Results (cloud machine, 4 cores, every feature on)

| Work | 2026-12-21 before | after | Why |
| --- | --- | --- | --- |
| 60 mobs with name tags, 5 times a second | 499 µs, 215 KB | 131 µs, 106 KB | each tag text is matched once while it shows (`TextMemo`) |
| Island change | 21.8 ms, 9.5 MB | 11.5 ms, 2.3 MB | the chat pattern list was rebuilt per pattern (hundreds of times); the collection log's data was parsed again |
| Joining or leaving | 8.1 ms, 3.0 MB | 3.5 ms, 0.5 MB | same |
| HUD frame with nothing changed | 1.2 µs, 0 bytes | same | already cached |

## Rules that keep it fast

- **Text that repeats is read once.** Name tags, lore and tab lines come back several times a second
  unchanged. Put the matching behind `api.text.TextMemo`.
- **`MobsUpdated` arrives five times a second** with every mob nearby. Check the cheap things first
  (island, distance, setting), then the text.
- **Bundled data is parsed once** and kept in a static holder: a feature is activated again on every
  island change.
- Never compile a `Pattern` or call `String.matches`, `replaceAll` or `String.format` in code that
  runs per tick, per frame or per item.
