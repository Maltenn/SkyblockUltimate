# What the build checks after every feature test

Three kinds of bug came back again and again in the bug hunt of December 2026
([docs/audits/2026-12-22/](audits/2026-12-22/README.md)): features that forget or repeat themselves
after a warp, features that drop what came before the profile id, and features that stop because of a
damaged save. Nobody has to remember to test for
them. `AfterEveryTest` (in `testkit`) runs by itself after every passing test that used a
`ReplayHarness` on SkyBlock, in every module.

| Step | What happens | Fails with |
| --- | --- | --- |
| 1 | The test's last scene is played for 5 more seconds, and every card that has something to draw is drawn once, also those a player has to add | `Cards with a title and nothing under it (return Element.EMPTY): [...]`, `Cards wider than 400 (split a long list with Ui.rowLines): [...]` |
| 2 | A warp to the same place: new connection, every feature restarts, same server, profile, sidebar and tab list | `Announced again after a warp: [...]`, `Session counts lost by a warp: ...` or `Failed after a warp: ...` |
| 3 | The warp three more times: twice with the profile lines first, once with them 48 ticks after the tab list, sidebar and items, as the live server sends them | `Another result when the profile id comes after the tab list, sidebar and items: [...]` |
| 4 | Every label in the save file is damaged, then the same warp | `Failed with damaged saved labels: ...` |
| 5 | The save is sound again. Every feature stops, as at the start of a warp, and everything the mod keeps in static fields is followed | `Held after a warp: [Spooky.KEPT > kept > book > ...]` |
| 6 | `/sbu tracker reset` for every tracker that counted something | `Still shown after resetting [...]: [value = amount]` |
| 7 | A warp to a profile never seen before, whose id comes a second after the tab list | `Still shown from the profile before: [value = amount]` |
| 8 | Every running feature is switched off and on again | `Failed after switching off and on: ...` |
| 9 | Every setting of the running features goes to its ends while they run: lowest and highest number, no text and odd text, each choice in turn | `Failed with every setting at an end, round <n>: ...` |

Steps 6 and 7 are left out when the test plays on the real clock, as in `bench`. Sounds alone are not compared, and an alert for another profile does not count as a repeat.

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

- **Another result when the profile id comes later.** The feature read the tab list, sidebar or items before
  the id came and then dropped them, repeated itself or saved them elsewhere. They do not repeat themselves.
  Forget only on a real switch (`api.skyblock.ProfileSwitch`), or read `SkyblockState` again after loading
  the save. The list names every value and saved text that differs from the warp with the id first.
  Menus are left out, and so is what already differs between two equal warps, a scene on the alpha network
  (its name comes after the id there, which no server does), a test on `InstantSource.system()` and a test
  that publishes the id by hand.
- **State lost.** This one the check cannot see, so think of it: what has to survive a warp goes in the
  profile's `Tracker` (for good), in `Kept` (until the game closes, per profile) or in `AcrossWarps`.
  Test it with `ReplayHarness.warp(...)`; a bare `Facts.Location` restarts nothing.
- **Kept too much.** `AcrossWarps`, `Kept` and static fields outlive the feature, so they hold plain data only: numbers,
  texts, records, collections of them. No `FeatureContext`, no service (`Settings`, `Values`, `Tracker`, a publisher or
  handle), and no lambda or inner class that uses one or a field of the feature: it takes the whole feature along, which
  then stays in memory and acts on old state. Copy the number instead of the setting, hand a service in with each call
  (`records.save(tracker, marks)`), or let go of it in `context.own(...)`. The message names the way from the static field
  to what it holds. Allowed: `InstantSource`, and a bare `Subscription` made while the feature closes, whose callback
  uses plain data only (one made while it runs holds its context).
  The check sees what the feature's own tests made it keep, and not `platform`, native memory, or what a lambda made
  inside the JDK holds (`Comparator.comparing(...)`, `Predicate.and(...)`): think of those yourself.
- **Still shown after a reset.** The feature shows session amounts and never heard that they are gone. Show them
  again from `tracker.onReset(...)`, and drop your own copy of them there: `context.own(tracker.onReset(this::publish))`.
- **Still shown from the profile before.** Every feature starts before the profile's id is known, so what it reads
  first is the save of the profile before. Read it again when `SkyblockValues.PROFILE_ID` comes.
- **A setting at its end.** The settings screen allows it, so the feature has to live with it: a 0 it divides by, an
  empty list, a text that is no pattern or colour. Narrow the setting or handle the value.
- **Damaged labels.** Read numbers with `SavedNumbers`, names with a lookup that may find nothing, and
  start fresh when a saved text makes no sense.

## The profile id last

The live server says the profile id 3.4 seconds after a warp, its name after 0.7. The game takes the id a name had last at once
(`ProfileState.memory`), and `ReplayHarness` does the same. A test about the time in between calls `game.forgetProfiles(true)` first, as
the check above does. `ProfileOrderTest` in `bench` plays recorded menus, lists and warps through all features with the id first and last,
and compares what they publish, show, say and save: [before-the-profile.md](audits/2026-12-31/before-the-profile.md).

## Leaving a test out

`@NoWarpAfter("why")` on a test method, only when its last scene cannot exist on a real server, such as
the tab list of a run that is over. "It fails otherwise" is not a reason.

The check has tests of its own (`AfterEveryTestTest`): a feature that repeats itself, trusts its
save or forgets the tab list when the id comes must fail.

A tracker in a static `AcrossWarps` can keep its own weak `Values` key alive through the replay harness.
`AfterEveryTest` calls `AcrossWarps.accountChanged` for every game built during the test, even on failure
or with `@NoWarpAfter`. Games created before the test, such as in `@BeforeAll`, keep their state.

## What a feature may cost

`BudgetTest` (in `bench`) plays the live recordings and made-up scenes through every feature and fails when one takes
more than its share. A new menu, mob or sidebar feature that no scene reaches is not measured: add it to `Scenes` or
`AreaScenes`, name a value of the feature that must change, and give the work a limit in `Budget`.
[own-cost.md](own-cost.md) has the rules and the numbers.

## The game test

The client game test starts Minecraft, makes a world and checks the mod there. The full run is a list of about 100
**sections** (`SbuClientGameTest.sections`), each with a name and its time. Every section starts from the same scene
(the Garden, no screen open, three usual cards), so it runs alone, in any part and in any order (#1383).

| Where | How |
| --- | --- |
| On GitHub | The workflow **game test** runs on every pull request that touches code: five parts at once, and the short tests beside it (notes, HUD editor, setup tour, far terrain), about 8 minutes. The result, failed checks and times are in each job's summary, pictures and logs in its artifacts for 7 days. Start it by hand (Actions, Run workflow) for other tests, such as `-Dsbu.gametest.critique=2` |
| In a cloud container | `tools/cloud/setup.sh` once, then `tools/cloud/gametest.sh` (two parts at once), `-j 3` for three, `gametest.sh chat,menus` for single sections, `gametest.sh more` for the short tests, `gametest.sh -Dsbu.gametest.ground=true` to follow guide lines over natural terrain, `gametest.sh -Dsbu.gametest.slots=true` for another test. Results: `platform/build/run/gametest/<part>` |
| On a PC | `./gradlew :platform:runClientGameTest`, with `-PsbuPart=1/2`, `-PsbuOnly=chat,menus` or `-PsbuShuffle=7` |

Run the sections you touched here, and leave the full run to the pull request. Never merge while a part is red.

**A new check** goes into the section it belongs to, or into a new `Section` with a rough time in seconds (it only
balances the parts; the log prints `TIME <name>`). Rules that keep it steady:

- An item a check needs in the inventory goes in on the server too (`FarmKeysGameTest.give`). One that only the client knows is gone
  as soon as the server sends the inventory again.
- **Wait for a state, not for a time.** `waitTicks(5)` is five drawn frames: 80 ms on a PC, over a second on a busy
  runner. Loop until the screen, card or value is there, with an upper limit. For "drawn just now" use `Pace.recent(ms)`,
  which allows for the frame time of this machine.
- **One step per tick where a player could not be faster:** change the island, let the features settle, then send the command.
- **Put back what you changed** in `finally`: settings (overrides, not `set`), game mode, items, key bindings.
- **Try it in another order:** `-Dsbu.gametest.shuffle=<any number>`. A section that fails only there leans on an earlier one.

**No live downloads** (since 2026-12-30): a changed Bazaar price once turned every open pull request red. In a game test the mod
gets a kept copy of Hypixel's item list and nothing else (`FixedDownloads`), as if the player were offline. Every section
starts with the fixed prices of `TooltipGameTest.prices`; a check that needs others sets them with it. New items for a check: download the list again and run
`python3 tools/gametest/items_fixture.py items.json`.

**Without Minecraft's skin servers** (a cloud container) a drawn skin stands in (`StandInSkins`); the report says how many.
No failure is expected there any more: a red check is a real one.

**What it reaches** (measured with JaCoCo on 2026-12-25, before the last four sections): 81 % of the lines in `platform`,
18,688 of 22,945. Mixin classes, other mods' plugins and the self-test are left out, because a mixin is merged into the
game's class and cannot be counted. The microphone, pictures on the Windows clipboard and opening a folder are not tested.
Unit tests reach 92 % of `core` and 96 % of `domain`.

## Long sessions, old saves and unusual setups

Results of the first round (issue #1249): [stress-test.md](audits/2026-12-23/stress-test.md).

- **What grows:** `LongSessionTest` plays half an hour with every feature on in each build: no feature may fail, and the
  second half may not keep more memory than the first. The whole mod may not keep more than 32 MB
  there either (23 MB on 2026-12-25, 30 MB on 2027-01-02); the test runs first, or it would measure next to nothing. `./gradlew :bench:longSession -Phours=8` plays longer and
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
- **Only some of our pages:** add `-PsbuPages=dyes,storage` to `-PsbuCritique` (3 minutes instead of half an hour), in the cloud
  `tools/cloud/gametest.sh -Dsbu.gametest.critique=0 -Dsbu.gametest.pages=dyes`. The names stand in `CritiquePages.groups`; a wrong one lists them.
  `panel-<name>` takes one sample menu of `critique/menus.txt` the same way (`panel-autopet`).
- **Other mods:** `-PsbuMods=<folder>` with `-PsbuSlots`. The clicks on our cards show at once when another mod lies over
  them. Cards beside a menu are handed to JEI, REI and Reliable Recipe Viewer (`MenuExtras.around`), so their item lists keep off; a new kind of
  card beside menus belongs in that list.
- **Far terrain:** `-PsbuTerrain` (3 min) compares remembered ground with the real one, pixel for pixel; repeat with `-PsbuMods` and
  Sodium, Iris or Bobby after touching anything in `platform/terrain`. With Bobby it checks that ours steps aside.
  `-PsbuTerrain=cost` (10 min) prints what it costs at 8, 16 and 32 chunks instead: memory, bytes and time of each hook on the
  client thread, sections and vertices drawn, and frames a second with and without remembered ground (those need a real graphics card).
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
