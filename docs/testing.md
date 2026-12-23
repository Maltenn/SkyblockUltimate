# What the build checks after every feature test

Two kinds of bug came back again and again in the bug hunt of December 2026
([docs/audits/2026-12-22/](audits/2026-12-22/README.md)): features that forget or repeat themselves
after a warp, and features that stop because of a damaged save. Nobody has to remember to test for
them. `AfterEveryTest` (in `testkit`) runs by itself after every passing test that used a
`ReplayHarness` on SkyBlock, in every module.

| Step | What happens | Fails with |
| --- | --- | --- |
| 1 | The test's last scene is played for 5 more seconds | |
| 2 | A warp to the same place: new connection, every feature restarts, same server, profile, sidebar and tab list | `Announced again after a warp: [...]` or `Failed after a warp: ...` |
| 3 | Every label in the save file is damaged, then the same warp | `Failed with damaged saved labels: ...` |

Sounds alone are not compared, and an alert for another profile does not count as a repeat.

## A failure is nearly always a bug in the feature

- **Announced again.** The feature found the state it had already announced, because a warp emptied its
  fields. Ask `api.feature.Told` before announcing. Put what the news belongs to in its words (server,
  boss, stage), choose a time shorter than until it can truly happen again, and call `over` when it ends:

  ```java
  private static final Told TOLD = new Told(Duration.ofMinutes(5));
  // activate:
  news = TOLD.open(context);
  // announcing:
  if (!news.again(server + " " + boss)) alerts.title(boss + "!", 2);
  ```

- **State lost.** This one the check cannot see, so think of it: what has to survive a warp goes in the
  profile's `Tracker` (for good), in `Kept` (until the game closes, per profile) or in `AcrossWarps`.
  Test it with `ReplayHarness.warp(...)`; a bare `Facts.Location` restarts nothing.
- **Damaged labels.** Read numbers with `SavedNumbers`, names with a lookup that may find nothing, and
  start fresh when a saved text makes no sense.

## Leaving a test out

`@NoWarpAfter("why")` on a test method, only when its last scene cannot exist on a real server, such as
the tab list of a run that is over. "It fails otherwise" is not a reason.

The check has tests of its own (`AfterEveryTestTest`): a feature that repeats itself or trusts its save
must fail.

## What a feature may cost

`BudgetTest` (in `bench`) plays the live recordings and made-up scenes through every feature and fails when one takes
more than its share. A new menu, mob or sidebar feature that no scene reaches is not measured: add it to `Scenes` or
`AreaScenes`, name a value of the feature that must change, and give the work a limit in `Budget`.
[own-cost.md](own-cost.md) has the rules and the numbers.
