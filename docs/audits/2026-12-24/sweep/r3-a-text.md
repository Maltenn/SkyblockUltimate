# Sweep round 3, a-text: review of PR 1430 and PR 1434

Read: the Java difference of `984ba251d..9eb0af672` without the room and route files of PR 1370, and its data files where an id changed.
Every old and new pattern (2122 and 2143) was run over the recordings in `testkit`, the examples and the reference mods' test lines.

| Fault | Severity | Fix | Test |
| --- | --- | --- | --- |
| Seven shards got their real product id (Bogged, Beetle, Earthworm, Field Mouse, Inferno Demonlord, Inkling, Packrat). A saved Hunting Box or Attribute entry under the old id was dropped as damaged and the box forgot which pages were read. The shard tracker began their totals again at 0 and called the next one the first ever. | medium | Saves under the former id are read and move to the new one | `BoxBookTest`, `AttributeBookTest`: `aShardSavedUnderItsFormerIdStays`; `ShardTrackerTest.aTotalFromBeforeTheIdWasKnownGoesOn` |
| The tab footer says "4 days" for anything up to 5 days. A minute after drinking, that replaced the exact God Potion time: up to 24 hours too little, standing still, and a second potion was added to the low number. | medium | A counted time that still fits the rounded one stays | `EffectBookTest.wholeDaysInTheFooterKeepTheExactTime` |
| Chat format styled "WARNING: Your inventory is full!" and "SALT: Your Lushlilac has expired!" as player chat. | low, the feature is off by default | Both words are never a sender | `ChatFormatPatternsTest` |

All tests failed on the old code first.

## Found, not fixed

- Low: a shopping list entry made from the recipe book for one of 22 shop shards (saved as `ATTRIBUTE_SHARD_FIG_SHARPENING~1`, now
  `SHARD_CROW`) reads "Unknown item". The player has to add it again. A fix needs a table of the 22 old ids for a rarely used entry.
- What older versions counted under the bare id `ATTRIBUTE_SHARD` stays one row: the save does not say which shard it was.

## Read without a fault

- Lost matches: only invented examples (`chat.fishing.creature_cap`, `lore.dungeons.breaker_recharge`) and the tab names "Dungeon Deaths"
  and "Dungeon Player 1" to "5", which Skyblocker uses inside its own code; no recording has them as a tab line. No pattern key was removed.
- Warps: `galatea` and `gold` in saved landings and locks resolve through the aliases.
- Collection log: names changed, ids did not. Book ids only gained a second key.
- Mobs: a slayer boss of another player now counts as a boss; the users of `boss()` that mean the own one also ask for the owner.
- Bits per cookie, Bazaar book levels, menu types, fusion slots, Croesus, City Project, gifts, enchantment top levels, minion counts.
- Cost: no new work per line that is not behind an anchor or a small cache.

## Against the sweep

No merged fix contradicts one of the sweep. Both wrote `ProductNames` and the player emblem in chat; the merged versions hold both sides.

## Only live Hypixel can settle

- Fire Freeze on F3: the Professor's delay went from 6 to 3 seconds after Odin; Skyblocker still has 5.7. Playtest: record one F3 boss
  fight, use the staff on the call, and compare with the moment he can be hit.
- God Potion footer: is it rounded down at every length? Playtest: note `/effects` and the footer together, with more and with less than a day left.
