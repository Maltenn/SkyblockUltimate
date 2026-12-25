# Round 2, 14: every alert

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. Your own rules went silent when you turned the built-in alert off, which is exactly what someone with a rule does: slayer spawn soon, lootshare calls, leaving your totem, late Hoppity eggs, Workshop closing, Carnival tickets, wrong Quiz picks, missing orbs and flares, stone reforge overwrites. | The trigger fires either way, the setting only decides about the alert. | One `...ForOwnRulesWithThe...Off` test in each feature |
| Medium. Event timers: a reminder or a start that fell due during a warp was lost, with its trigger. | What was announced is kept over a warp. After more than a minute away it is no news. | `EverydayTest.aWarpOverTheReminderOrTheStartLosesNeither`, `anEventThatStartedWhileOfflineIsNoNews` |
| Medium. Forge: joining after hours gave one card and one bell for each finished item. | One notice that names them. Each item still fires its trigger. | `MiningWarpTest.aForgeThatFinishedWhileAwayIsOneNotice` |
| Low. There is one line above the action bar. Two sacks filled, two pinned items crossed or two Bazaar orders beaten at the same moment showed only the last. | They share the line. | `SackContentsTest.twoSacksFilledTogetherShareTheLine`, `SackPinsTest.twoPinsCrossedTogetherShareTheLine`, `BazaarWatchTest.twoOrdersBeatenAtOnceShareTheLine` |
| Low. New Year Cake: joining in the last minutes said "10 min left" and hid the first line at once. | One line with the real time left. | `CakesTest.aLateLastCallSaysTheRealTime` |
| Low. An ended God Potion was titled "God Potion 0s". | "God Potion ended" | `ActiveEffectsTest.explicitExpiryAndClear` |
| Low. "1 sharks", "1 charges left", "1 kills to bonus", "1 Critter Capsules left", "1 tuning points unassigned". | Singular. | `oneSharkIsNotSharks`, `oneChargeIsNotCharges`, `oneKillIsNotKills`, `oneCapsuleIsNotCapsules`, `MagicalPowerTest` |

Two old tests had the wrong words as their expected text ("God Potion 0s", "1 tuning points unassigned"). Only those words changed.

New in `AfterEveryTest`: every running feature is switched off and on after each feature test, and none may fail.

## Two features, one event

| Event | Features | Verdict |
| --- | --- | --- |
| Broodmother | Area bosses, Broodmother | One warning: Area bosses is quiet while the measured window is known |
| Superior Dragon | Area bosses, Superior Dragon | One text, handled |
| Low air | Extra Stats, Air warning | Extra Stats is quiet while Air warning runs |
| New sea creature | Rare creatures, Species | "New:" is left to common creatures |
| Worm or Scatha | Mining events, Scatha | Two notices: something came, then which one it is |
| Jacob's contest | Event timers (1 min), Garden contest (2 min, with crops) | **Two reminders in the Garden. Not changed** |
| Arrows low in Kuudra | Arrow poison, Quiver | Two alerts are possible. Not changed |
| Composter | Low on matter, Composter stopped | Two different moments |
| Rare Diana mob | Creature count line, rare mob notice | Different content |
| Goblin Raid | "in 20s", then the start with its zone | Two different moments |
| Star Cult and Sky Mall ending | Mining dailies, Sky Mall | Both one minute before the same SkyBlock day: the second line hides the first. **Not changed** |

## Read without a fault

Alerts already told are not repeated after a warp: the check behind every feature test covers this for each feature with a test. Notices wait in a row of three, so several at once are all shown.
Switching a feature off and on may say again what still holds (Mimic not found, pest trap full, Composter low). That is how `Told` is meant to work.
Read closely: Active effects, Auctions, Beacon, Capsules, Chocolate Factory, City Project, Composter, Fire Sale, Goblins, Great Spook, Greenhouse, Hidden Jerry, Honeyhives, Magma Boss, Matriarch, Mineshafts, Mining dailies, Next dungeon, Sky Mall, Sprays, Time Tower, Trevor, Weather.

## Found, not fixed

- Two features that write a line in the same tick: only the last is seen. A queue in `AlertCenter` would solve it for all, but `AlertCenterTest.lineRefreshesReplacesAndClamps` fixes that a new line replaces the old one.
- Rules for `world.shy_warning` and `dungeons.draft_available` stay silent with their setting off. Existing tests ask for that.
- `BazaarFill` (alert off by default) and `VisitorStock` also say one line for each of several orders or visitors.

## Only live Hypixel can settle

- Warp to another island 60 seconds before a Dark Auction. The reminder comes once, on arrival.
- Leave the Forge with two items, come back after both are done. One notice names both.
