# Round 13, part D: PR 1487 in combat, dungeons, fishing, foraging, mining and world

Two faults fixed, each with a test that failed before.

| Where | What was wrong | Now |
| --- | --- | --- |
| `GuardianBoard` | the full health of a guardian can become known after its first reading (sidebar first, name tag later). 100% then turned into 60% without a hit, and the card named it as losing 41% a second | a new maximum starts the pace anew |
| `ChestClaims` | after one reroll every chest of the run says "You already rerolled a chest!", so two opened chests each paid for the same Kismet Feather | one feather per run |

## Checked, nothing to fix

| Where | Why it holds |
| --- | --- |
| `ChestClaims`, `ChestProfit` | the chat line and the list count a chest once together; a reroll replaces what was seen before; opening Croesus, another run, a new server or profile starts over, and a chest already opened then never counts; looking without opening counts nothing |
| `SpiritLeap` | the two-line rows are only drawn. The panel has no clicks, and the marks go by the slot of the menu |
| `KuudraRecap` | the quiver tells the kind before the number, so changing arrows is no shot; a refill is none either; your perk line and your own party call count once |
| `SlayerBest`, `FightRecords` | forgetting takes the best time and the fights of that tier only; the next fight is a first one |
| `Bloodfiend` | the second message comes once per Twinclaws and is off by default |
| `SafariVisit`, `SafariLog`, `SafariRuns`, `ShardTracker`, `HuntLoot` | saves with and without players load; names cannot break the format; a pause counts nothing |
| `RiftHearts` | drawn only with a clear line, never through walls; stops outside the château and on a new server |
| `TimiteOres`, `RiftTimite` | ores without a known start never teach the clock; blocks come from what is in sight; an overdue mark does not start again |
| `ChestLoot` | Hard Stone counts only within three minutes of a chest or of the last stone, and stays out of coins per chest |
| `JunkBooks`, `CatchName` | marks return with the next cast after a warp; the coin line may come before or after the head |
| `DianaLoot` | a doubled or deleted drop corrects the coins once; compacted claws are not counted twice |

## Open

- `/sbu bosses forget` leaves the small line with the number of fights and the average on the open card until the next kill.
- `RiftHearts` takes the eight nearest hearts before it looks which are in sight, so eight hidden ones could hide a visible one.
- Chests that need a Kismet Feather in the dungeon and are opened later at Croesus pay for it in both places: the run is not
  known to be the same.

## Not covered

The game itself; `PartyFinder`, `OwnClasses` and `MapCard` beyond their changes; the changes in `api` and `core` behind these
features beyond `ShardLines` and `ReeledItem`; the settings words and the playtest steps.
