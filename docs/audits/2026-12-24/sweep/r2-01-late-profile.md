# Round two, 01: what arrives before the profile id

After every warp the tab list, sidebar and items come first and the profile id about 48 ticks later in chat. The first
three do not repeat themselves. Every reader of `PROFILE_ID`, `ProfileChanged` and the profile's saves was gone through
in all eleven feature modules (list below).

## Faults fixed

"Check" is the new step of `AfterEveryTest` (`LateProfile` in `testkit`): the same warp with the profile lines first and
last must give the same published values, saves and messages. Each named test was seen failing on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| Joining another profile: what was counted in the seconds before its id went into the last profile's save | Saves wait under "unknown" once the tab list of a new connection names another profile | `ProfileSwitchTest` |
| Bestiary: progress from the tab widget gone, card asked for a widget that was there | Reads tab list again with the first id | `BestiaryTest.aWidgetBeforeTheProfileIdNeedsNoHintToAddIt` |
| Ghosts: kills fell back from the Bestiary widget to the Combat XP estimate | Reads the widget again | `GhostsTest.aWidgetBeforeTheProfileIdStaysTheSource` |
| Crimson NPCs: Pablo or Sirih of the other faction called | Reads the faction again | `CrimsonNpcsTest.factionBeforeTheProfileIdStillTurnsTheOtherSideAway` |
| Slayer best times: the fight clock of a boss already up did not run | Reads the quest again | Check in `CombatTest.spawnAlertCanBeSwitchedOff` and `WarpTest` |
| Broodmother: "at the nest" lost | Reads the sidebar again | Check in `BroodmotherTest.sidebarAndQuietNest` |
| Matriarch: belly timer and piles lost | Only another profile ends the visit | Check in `MatriarchTest`, `MatriarchWaysTest` |
| Healing Melon: line and "no melon" banner said twice | The first id clears nothing | Check in `HealingMelonTest` |
| Dungeon keys and doors, blessings, Guardians, M7 dragons, puzzle count and rare room lost after joining or rejoining a run | `ProfileSwitch`: forget only when a known profile changes | `BlessingsTest.aRejoinKeepsWhatTheTabShowedBeforeTheProfileLine`; check in `DoorKeysTest`, `GuardiansTest`, `M7DragonsTest`, `RareRoomTest` |
| Dungeon RNG meter: floor, drop and percent blank | Reads the sidebar and menu again | Check in `DungeonMeterTest` |
| Farming Fortune: tab stats blank | Reads the Stats widget again | `FortuneTest.aTabListBeforeTheProfileIdStaysLive` |
| Pest finder: current plot and its pests blank until the next sidebar change | Reads the sidebar again | Check in `PlotMapTest.namesIconsLocksPestsAndSprays` |
| Mineshaft pity marked old although the widget was live | Reads the Pity widget again | `MineshaftsTest.aTabListBeforeTheProfileIdStaysLive` |
| Bait: low bait said again after a warp, and the stored bait not counted until the id came | Name, id and "not known yet" lead to the same readings | Check in `FishingWarpTest.lowBaitWarnsOnce` |
| SkyBlock Level bar: progress lost when the tab list shows the bare level | The saved progress completes the same level | Check in `SkyblockLevelBarTest` (two tests) |

`GiftsTest` gave one profile id two names, which no server does. Its helper now sends the right name; no assertion changed.

## What the check leaves out, and why

- Menus: nobody has one open across a warp, and one opened within two seconds of it is read again when reopened.
- Values that already differ between two equal warps (visit counts), and the time something was last read.
- The alpha network: "id first" gives the plain id until the sidebar names the network. Live, the id is last.
- Tests on the computer's own clock, tests that publish the id by hand, tests whose chat and tab list name different profiles.
- Mobs, blocks, particles and titles in the gap: the harness does not keep them.

Cost: 101 s to 147 s of test time over 9,446 feature tests, about half a minute of the build.

## Read without a fault

Every other reader found by searching for the three names. They keep the first id apart from a switch, wait for the id
before saving, or hold only what a mob or block scan brings back by itself: combat, dungeons, garden, mining, fishing,
foraging, everyday, items and world. Social and performance have none.

## Found, not fixed

- Goldor tasks, relics, device phase, Blood room, copilot, Arrow Align, Simon Says, terminal sounds and times, Livid, tick
  timers, Terracotta, Spirit Bear, Shadow Assassin, Kuudra splits and chest profit forget at the first id too. The check
  found nothing lost: only somebody who rejoins in the middle of that fight could lose two seconds of it.
- Essence, Supercraft, Inferno Minion, Rift Kloon, Greenhouse, plot costs, Harvest Feast, trophy collection and Party
  Finder forget a menu opened within two seconds after a warp until it is opened again.

## Only live Hypixel can settle

- Warp to the Garden with the Stats widget on: the Fortune card must be there at once and stay when "Profile ID" appears in chat.
- Rejoin a dungeon run with a Wither Key held: the key must stay on the card.
- Switch profile with coins changing at once: the old profile's coin total must not move.
