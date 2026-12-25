# Round 5, par2: fishing loot, setups and view, Kuudra mana, small options

Scope: #1386, #1388, #1401, #1402, #1413, #1418. Read: 13 new patterns, 343 loot ids, the menus, tools and item
texts behind them. Game text and item data only; drawing (#1388, #1402, own name, fire) has none.

| Fixed | What was wrong live | Proof |
| --- | --- | --- |
| `FishingProfit`, `chat.fishing.loot` | A Pocket Black Hole's `You caught a Sea Archer Shard!` counted as a rod catch anywhere and opened the pickup window; `You caught x4 Carrot King Shards!` had no amount and no price. Now both count, only within 30 s of fishing | Feesh ShardsCaughtPublisher.kt |
| `FishingLoot.id` | `Clay` and `Enchanted Clay` in the sack message were looked up as the block or not at all; also Enchanted Jungle Wood and Wilted Rose | Feesh FishingProfitDrops.kt |
| `fishing_loot.csv` | Three ids found in no mod and no item list (`EMPEROR_SKULL`, `HYDRA_HEAD`, `SHREDDER`) removed, 33 that Feesh counts live added (dyes, Winter Water Orb, Gunpowder, Pumpkin, gems) | Feesh FishingProfitDrops.kt |
| `menu.combat.boss_collection_unclaimed` | Right, but its source said the singular was never seen: 3, 2, 1 left and the claimed page are all recorded | live recording 2026-12-14 |

Confirmed without change: Fishing Speed total, flat sum and caps (recording); speed in the Stats widget (SkyHanni SkyblockStat.kt);
Boss Collection pages (recording); Moby-Duck line, Shuriken and Moby-Duck ids, bait preview, trophy ids (Feesh); sack lines
(recording); Treasure Hook and Tera Shell texts (Skysoft items.json); `Used Extreme Focus!`, reach of 7 blocks (Odin Misc.kt);
huntaxe and Black Hole ids, 10% line, "cannot cause a fatal blow" (recording); bait beside a catch (SkyHanni ShowFishingItemName.kt).

Noted for others: the coins a death takes (`DeathCoins`) came with #1409, not #1401, and were not checked here.
`FishingRecords` still takes a Black Hole shard line for a catch while the rod is out. Unproven: 4 rows.
