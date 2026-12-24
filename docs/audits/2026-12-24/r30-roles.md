# Round 20: dungeon speedrun roles, own kills, sale fees

Read: PR 1366 (speedrun roles), PR 1355 (sleeping Fels), PRs 1359 and 1361 (own kills), PR 1364 (sale fees), PR 1357 (Enigma Soul
guide rests).

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| `/sbu role` was unknown outside a dungeon, though a party settles roles before the run | The feature runs on every island for its command and does nothing else there | `SpeedrunRolesTest.aRoleCanBePickedOutsideADungeon` |
| With "What is missing for the score" off, a role kept asking for rooms after Blood, and "Enter the boss" never came | Blood done is enough then, as it is without a role | `withoutTheScoreCheckBloodDoneMeansTheBoss` |
| After changing the role while the map puts you in no known room, the old role's step stayed | The step goes with the role | `aNewRoleDropsTheOldStep` |
| The role's line was drawn together with a line you asked for by name | It waits. The words and the mark on the map stay, and the door guide does not step in | `theLineWaitsForOneThePlayerAskedFor` |
| Bow and ability kills were not counted when a Goblin, Outlaw or other mob with a player's shape stood nearer to the dead mob than you | Bodies with a health tag are no players | `KillCreditsTest.aMobWithAPlayersShapeTakesNoCredit` |

## Read without a fault

- Roles use only the held map: rooms, doors, checks and markers. A room nobody opened is never named, a locked door is never walked through.
- Rejoining mid-run: Blood opened or done comes back from the sidebar and the map, the class from the tab list. Another server or a new run starts empty.
- Beside the other dungeon features: one Next card, one ◆ on the map card, and the door guide's line rests while the role's is there. Without the map the
  card keeps its old order.
- Ghosts and the time after the run show nothing. Boss jobs end when the relic is placed or the first dragon is there.
- Sleeping Fels: a head becomes a mob without two marks. Own kills: one credit for each mob, forgotten on a warp.
- Sale fees agree between listing, Garden shops and coupons, by the price of the whole stack.
- Enigma Souls: the end of a hunt gives the line back first, and the half hour survives a warp.

## Needs the live server

- A run with a role: is the class's role the expected one, is the marked room one worth going to, does the line stay out of walls.
- Leaving and rejoining in the middle of a run: the Next card goes on where the run is.
- F7 and M7: your line in each boss phase, your terminals.
- A Fel head: the mark is there while it sleeps and moves to the Fel when it stands up.
- Bow and ability kills count for you, kills of players beside you do not.
