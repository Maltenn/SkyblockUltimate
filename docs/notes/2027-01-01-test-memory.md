**Replay cleanup (#1785).** A stored tracker can lead back to the weak key of its own game.
`AfterEveryTest` now releases every game built during a test in `finally`, after checking the last one.
Create shared games in `@BeforeAll` so they keep their state. See [testing](../testing.md).
The last `jcmd GC.class_histogram` sample in items fell from 822 live harnesses to 1.
Dungeons also ended at 1. Both suites reached zero between tests.
