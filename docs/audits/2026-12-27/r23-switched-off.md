# Round 23: what else breaks when a player switches one feature off

Asked for by the bug sweep (#1419), after batch 9 had five faults of this kind. A script listed every value and trigger that
only one feature gives and another one reads: about 630 links. Each was read on both sides. A link counted as a fault only
when a **different** feature stopped or said something false. A missing extra row, or a feature that says in its text what it needs, did not.

30 faults of this kind, plus two older ones. Every row was seen to fail in a test before its fix, except where it says so. Nothing here was checked on the live server.

| Switched off | What the player lost | Fixed by |
| --- | --- | --- |
| Kuudra supplies | Ballista card late, "Kuudra close" silent, phase rows gone | `KuudraPhase` |
| Kuudra supplies | A run did not count for the faction quest | Crimson quests hears the last line itself |
| Kuudra splits | Kuudra history without times | Kuudra history times the run itself |
| Boss highlight | Fire pit warning | Blaze fire asks the boss itself |
| Zealots | End Stone Protector stayed at 0/100 | `Zealots.onKill` |
| Zealots | Zealot pearls counted as dragon loot | `Zealots.onKill` |
| Teammates | Role, boss jobs, names on the map (map: no test of its own), leaps to you (same) | `TeamReading` |
| Dungeon room name | Room marks, secrets, rare rooms | `RoomReading` |
| Dungeon score | "Enter the boss" too early, roles never saw the target score | `ScoreReading` |
| Dungeon splits | Floor 7 jobs of a role | Roles ask `BossRoom` |
| Doors and keys | "Wait at the Wither door" with the key in hand | Roles count the keys themselves |
| Spirit Bear | Boss guide stayed at "Kill animals" | `BearReading` |
| Chat alerts | Collection log, Diana loot and Diana Magic Find counted no rare drops | `RareDrops` |
| Skill tracker | Skill levels for Attributes, Fusion, Hunting Box, reforges | `SkillReading` |
| Sack contents | About 30 features knew no sacks | `SackCounts` |
| Equipment | Inventory cards, tool check, mouse lock, ready check | `EquipmentReading` |
| Storage preview | Net worth, shopping list, Coral, `/sbu find` and more knew no storage | `StorageReading` |
| Magical Power | Power Stones could not compare with yours | `AccessoryReading` |
| Cookie and Bits | Bits and death warnings | `CookieBuff` |
| Ability cooldowns | Marks on slots, the Gyro ring | `AbilityTimers` |
| Quiver | Kuudra arrow warning | `QuiverReading` |
| Composter or its costs | "Your Composter is empty" after a refill | Composter anywhere reads the tab list itself |
| Mining events | Raffle and Don Expresso | `EventClock` |
| Lootshare range | Shared loot counted as none | `FishingActivity` says it |
| Diana odds | Gear ranking | `DianaRateBook` |
| Griffin check | Creature card did not come with the spade | Falls back to the held item |
| Shard tracker | Critters, Safari checklist and visits | `ShardCatches` |
| Hunting Box | Attribute levels never read | `BoxKeeper` |
| Hunting Box | Shard goals stayed at 0 | `BoxKeeper` |
| Sweep card | Throwing Axe marked one log | Reads Sweep from the tab list itself |

The same check on batch 10 (#1559), which came in beside these fixes:

| Switched off | What the player lost | Fixed by |
| --- | --- | --- |
| Equipment | Gear upgrades listed no equipment | It joins `EquipmentReading` |
| Kuudra supplies | "Load the Ballista" on the Kuudra overview with a Fuel Cell in hand | `KuudraPhase` |
| Hoppity eggs | "6 free" Hitman slots all Hunt long, though missed eggs may have filled them | The count says `at least` and no free slots once an egg was replaced |

And from the review of Clean out (PR #1708):

| Switched off | What the player lost | Fixed by |
| --- | --- | --- |
| Museum donations | Clean out no longer named what the Museum misses, dungeon salvage no longer kept it | `MuseumReading` |

Two older faults, found in earlier reports and fixed here:

- After an update over a skipped version, chat named that version's change as this one's and never told the real one. It now waits until its own notes are listed.
- Eight Rift hearts behind a wall could take the place of one in plain sight.

What changes for players who had a feature off: **its data goes on being kept when another feature needs it.** Sacks, for example,
are counted with Sack contents off as long as Pinned sacks or Sack watch is on. The feature that is off shows and says nothing.

## Left as it is

- A reading ends when everyone who joined it is off: no sacks with Sack contents, Pinned sacks and Sack watch all off.
- The Collection log hears kills and some drops from the tracker of that activity (Slayer, corpses, pests, treasure). With that tracker off, they are not logged.
- With both Kuudra splits and Kuudra history off, nobody says that a run is done: the Collection log does not note it, and Quiver does not check after it.
- `BossRoom` forgets the phase when the feature that runs it is switched off in the middle of a fight, until the next line.
- With Hoppity eggs off, nobody says that the Hitman is full.
- With the Dungeon map off, the Next card does not know an open Fairy room. A dead player still reads the other ways back.
- With Mayor and election or Auction alerts off, the login card has no rows about them.
- Where a reforge stone lies needs sacks and storage that somebody reads. Without them the card names the mob that drops it.
- "Flash the taskbar too" stands under Alert sounds but works without it, for a full party and a contest. Its row is grey then, so it can only be changed with Alert sounds on.

## For new features

A value that a second feature reads comes from a `SharedReading`, which every reader joins. What the owner says about it goes through
the experimental `SharedListener`, so that it is silent while the owner is off. Test it with the owner off: feed real facts, since publishing the value by hand throws.
