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

## The game test

The client game test starts Minecraft, makes a world and checks the mod there. The full run is a list of about 86
**sections** (`SbuClientGameTest.sections`), each with a name and its time. Every section starts from the same scene
(the Garden, no screen open, three usual cards), so it runs alone, in any part and in any order (#1383).

| Where | How |
| --- | --- |
| On GitHub | The workflow **game test** runs on every pull request that touches code: five parts at once, about 8 minutes. The result, failed checks and times are in each job's summary, pictures and logs in its artifacts for 7 days. Start it by hand (Actions, Run workflow) for other tests, such as `-Dsbu.gametest.critique=2` |
| In a cloud container | `tools/cloud/setup.sh` once, then `tools/cloud/gametest.sh` (two parts at once), `-j 3` for three, `gametest.sh chat,menus` for single sections, `gametest.sh -Dsbu.gametest.slots=true` for another test. Results: `platform/build/run/gametest/<part>` |
| On a PC | `./gradlew :platform:runClientGameTest`, with `-PsbuPart=1/2`, `-PsbuOnly=chat,menus` or `-PsbuShuffle=7` |

Run the sections you touched here, and leave the full run to the pull request. Never merge while a part is red.

**A new check** goes into the section it belongs to, or into a new `Section` with a rough time in seconds (it only
balances the parts; the log prints `TIME <name>`). Rules that keep it steady:

- **Wait for a state, not for a time.** `waitTicks(5)` is five drawn frames: 80 ms on a PC, over a second on a busy
  runner. Loop until the screen, card or value is there, with an upper limit. For "drawn just now" use `Pace.recent(ms)`,
  which allows for the frame time of this machine.
- **One step per tick where a player could not be faster:** change the island, let the features settle, then send the command.
- **Put back what you changed** in `finally`: settings (overrides, not `set`), game mode, items, key bindings.
- **Try it in another order:** `-Dsbu.gametest.shuffle=<any number>`. A section that fails only there leans on an earlier one.

**Without Minecraft's skin servers** (a cloud container) a drawn skin stands in (`StandInSkins`); the report says how many.
No failure is expected there any more: a red check is a real one.

## Long sessions, old saves and unusual setups

Results of the first round (issue #1249): [stress-test.md](audits/2026-12-23/stress-test.md).

- **What grows:** `LongSessionTest` plays half an hour with every feature on in each build: no feature may fail, and the
  second half may not keep more memory than the first. `./gradlew :bench:longSession -Phours=8` plays longer and
  prints memory, tick time and file sizes per hour, and the classes that grew most.
- **Digits:** `String.formatted(...)` and `String.format` without a `Locale` write other digits on some computers
  (Arabic, for one), and a decimal comma on others. The build stops on both (`checkFormats`); use `Locale.ROOT`.
  `./gradlew test -PtestLocale=ar-EG` runs the tests as on such a computer; also worth it with `tr-TR`.
- **Every screen, elsewhere:** `:platform:runClientGameTest -PsbuCritique=<GUI scale>` (`CritiqueSheets`, our pages in `CritiquePages`) takes these too:
  `-PsbuWindow=3440x1440` (any size), `-PsbuEverything` (every feature on, every card on the HUD) and
  `-PsbuLanguage=de_de`. It fails when a feature failed; look at the pictures for the rest.
  What our features draw beside and on SkyBlock's menus is in it too (`panel-*` and twelve `tip-*` pictures): the sample menus
  stand in `platform/src/gametest/resources/critique/menus.txt`, so a new panel gets its menu there. The log has one
  `CRITIQUE` line for each picture with what was drawn; `NOTHING` means that no feature recognised the sample.
- **Other mods:** `-PsbuMods=<folder>` with `-PsbuSlots`. The clicks on our cards show at once when another mod lies over
  them. Cards beside a menu are handed to JEI, REI and Reliable Recipe Viewer (`MenuExtras.around`), so their item lists keep off; a new kind of
  card beside menus belongs in that list.
- **Far terrain:** `-PsbuTerrain` (3 min) compares remembered ground with the real one, pixel for pixel; repeat with `-PsbuMods` and
  Sodium, Iris or Bobby after touching anything in `platform/terrain`. With Bobby it checks that ours steps aside.
- **Shader packs:** `-PsbuShaders` with `-PsbuMods=<folder with Sodium and Iris>` and `-PsbuShaderPack=<zip>`; see below.

## With a shader pack

    ./gradlew :platform:runClientGameTest -PsbuShaders "-PsbuMods=<folder>" "-PsbuShaderPack=<zip>"

`-PsbuShaders=shadows` runs only Smart skip's shadows, `=marks` only our marks and render settings. The run's folder is
emptied before each run, so the build copies the pack in afterwards and chooses it in Iris's settings there. The pack stays
in `build/`: never commit it or pictures made with it. `-PsbuShaderPack` and `-PsbuMods` also work with every other option, such as
`-PsbuCritique=2 -PsbuEverything`; each such run fails when the pack drew no shadows and lists Iris's warnings.

- **Setup first.** The run stops unless Iris says the pack is in use and calls us from its shadow pass.
- **Everything twice**, with the pack and then without, switched through Iris's API in one run.
- **Noise.** Each comparison takes its two settings in the order a, b, b, a. A pixel counts when both pictures of one
  setting differ from both of the other by more than 8 of 255. The same count between mixed pairs shows what chance and drift do. Is that
  too much, the line says NOT POSSIBLE and the check fails; it never passes. Single dots of up to 12 pixels, 20 at most, are allowed.
- **Controls that must show a difference:** a mannequin taken away; one outside the picture, of which only the shadow
  is in it; the block in that one's hand; and Smart skip made to skip heads and signs in the shadow pass on purpose.
- **Pictures** are in `build/run/clientGameTest/screenshots/shaders/pack-on` and `pack-off`: `<name>-a1`, `-b1`, `-b2`, `-a2` (a: Smart skip
  or the mark on) and `-difference`, with what changed in red. The numbers are the `SHADERS` lines in `sbu-gametest.txt`.

For Complementary the build also sets options that let heads and signs cast shadows (off in the pack by default) and stop
waving, clouds and smoothing over several frames. `-PsbuShaderOptions=default` keeps the pack as it comes: closer to what players see, but noisier.
