# Round 4, a: the new features of PR 1428 in everyday, fishing and world

Read as they are after the merge of 2026-12-24, with the lenses of the earlier rounds.

## Fixed

| Fault | Fix | Test (seen failing on the old code) |
| --- | --- | --- |
| Egglocator: used in the first seconds after a warp, its mark, way and trail vanished when the profile id arrived. An egg shared in party chat in those seconds went the same way | Only another profile or island forgets them (`ProfileSwitch`) | `EggGuideTest.aCastBeforeTheProfileIdKeepsItsMark` |
| Slugfish timer: the Slugfish quest is in the tab list before the profile id and was read into a state thrown away when the id came. No card until the tab widget changed again | The widget is read again with the id | `SlugfishTimerTest.aQuestReadBeforeTheProfileIdCounts` |
| Hidden players at the bobber (off by default): the party was only asked for on a cast after a three second break. With the party card switched off, a friend who joined while you cast without a break stayed hidden | Asked at most once a minute while the bobber is out | `FishingClutterTest.strangersAtTheBobberAreHiddenAndFriendsStay` |

## Read without a fault

- everyday: BeachBall, BeachBallFlight, BeachBallPatterns, GiftMarks and its use in Gifts, CarnivalPerks, PerkShops, PerkCard,
  TokenRate, CalendarNotes, MinisterNote, ZooPet, and the changes in Carnival, ActiveEffects, EffectBook, EffectPatterns, EventTimers and MayorPanel.
- fishing: PartyCatches, PartyCatchPatterns, SameCatch, SlugClock, and the changes in TrophyFrogs, FrogCatalog, TreasureLog, TreasureTracker,
  RareCreatures, RareHighlight, SeaCreatureCatalog and SeaCreatureFights.
- world: EggGuide, EggTrail and the change in RiftEffigies.
- api, core, platform: the changed main code of the batch (menu tooltips from several writers, bobber position, editor, collection log, item looks, names, waypoints).

## Found, not fixed

- Carnival perks: tokens read from the sidebar in the seconds before the profile id give way to the last saved count until they change
  or a shop or the perk overview is opened. The menus where the count shows carry it themselves, so no wrong number was found on screen.
- Minister note: a calendar page opened before the election data arrived gets its lines on the next opening.

## Only live Hypixel can settle

- Party catches: a friend in the same lobby fishes up a rare creature and their mod writes it to the party. A banner must show, not only a
  small line. The lookup uses the listed players of the tab list, and Hypixel's own tab list may leave real players out.
- Gifts: hold a White Gift in a crowd. The tick must stand on players with the red sign only.
- Refined Bottle of Jyrre: drink a second one while the first runs. We start at the new time; the game may add the two.
