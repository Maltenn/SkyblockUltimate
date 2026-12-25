# Sweep: dungeons, classes S to Z

All classes from Saver to Weirdo were read, with the helpers they use. Each fix has a test that failed on the old code.
Nothing here was checked on the live server.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Hypixel reopens a terminal after each click. Order, Lights On and both colour terminals called every reopen a new terminal: a player's own rule for "You open a terminal" ran on each click, the solve time covered the last click only, and a reset was never seen. | `TerminalVisit`: the same unsolved board back within half a second is one visit. | `reopeningAfterEachClickIsOneVisit` in `TerminalOrderTest`, `TerminalLightsTest`, `TerminalColorTest` |
| Starts With had the same fault. An item that always glints (nether star, golden apple) also stayed green after its click, so the count never reached zero. | Same visit rule. The item is done once the screen reopens after the click and no other item began to glint. | `TerminalTextTest`, two new tests |
| Any other alert with a ping counted as a Spring Boots charge step, and could call "Boots ready" too early. | Relative sounds are ignored: only the interface plays them. | `SpringBootsTest.anotherFeaturesPingIsNoCharge` |
| Taking Spirit Leaps or other secret items from the sacks (`/gfs`) played the secret chime, and Room marks learned a secret where the player stood. | The item named in the sacks line is ignored for half a second. Line: SkyHanni `GetFromSackApi.kt`, Feesh `InventoryItemPickupPublisher.kt`. | `SecretChimeTest.refillFromSacksIsNoSecret`, `RoomMarksTest.refillFromSacksIsNotLearned` |
| In the Spirit Leap card a Wither key stayed with its holder all run when a teammate opened the door. | Without a key of their own, the opener uses the only holder's key. | `LeapRosterTest.theTeamsKeyLeavesItsHolderWhenSomebodyElseOpensTheDoor` |

One old test changed: `TerminalLightsTest.learnsOnceAndMarksLitTargetsAcrossReopens` closed and reopened in the same
millisecond and expected a new visit. A second now passes in between. Its checks are the same.

## Read without a fault

Saver and save animation, Secret ledger, history and clicks (the tracker is left to PR #1370), Shadow Assassin, Silverfish,
Simon Says, Sleeping Fels, Speedrun roles, Spirit Bear, Splits, Spring heights and card, Starred mobs, Storm timers, Targets,
Teammates, Teleport maze and pads, terminal practice, sounds, times and sections, Terracotta, Three Weirdos, Tick timers,
Tic Tac Toe, Water Board.

## Not fixed

- With two or more key holders and an opener without a key, nobody can tell whose key went: both keep theirs.
- An always glinting item stays green if another click on the same screen was sent first. Clicking it again clears it.

## Only live Hypixel can settle

| Question | Check |
| --- | --- |
| Does the terminal come back within half a second on a slow connection? | Solve Order with a rule on "You solve a terminal" that shows `seconds`, and compare with Terminal times. |
| Is the sacks line sent before the item arrives? | In a running dungeon use `/gfs spirit_leap 1`: no chime may play. If it does, the item came first. |
| Does a wrong Starts With click clear the items already clicked? | Click a nether star, then a wrong item: is the star asked for again? |
| Ice Path picks the exit farthest from where you first stood. Does that hold in every room? | Enter with the tab line already open and compare the line with the real exit. |
| Does the Simon Says card mislead somebody who only watches? | Stand beside the player who does the device and read the card. |
