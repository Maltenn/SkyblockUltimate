# Text audit, round 5: batch 3 (bat3)

Corpse keys and rope (#1381), treasure chest loot, the Crystal Hollows pass, the scrap button (#1382), shard goals, hunting tools
in the storage search (#1399), skill goals and trackers by period (#1404), and the new shared patterns behind them. Bingo, Advent,
Community upgrades, Cake Counter, bulk sell, slayer and Rift patterns of the same commits belong to other reports.

**Result:** 11 groups of text and tables checked, no fault that would be dead live. One outdated claim corrected, no label changed,
4 things still unproven, no new hidden read of game text.

## Corrected

| Where | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| [everyday.md](../../../everyday.md), `SkillBook` | Said no recording holds the bar of a maxed skill, `(XP/0)` | Recordings of 2026-12-14 (Your Skills) and 2026-12-17 (bar, tab list `Foraging 57: MAX`): menu total less the XP up to level 57, plus the gain, is the bar to the point | Sentence, comment, and a test for a maximum below 60. The code was right |

## Confirmed

| Text or table | Proof |
| --- | --- |
| Hollows pass: no pass, bought, Gwendolyn's place | SkyHanni `JoinCrystalHollows.kt` |
| Hollows pass: free pass lore | recording 2026-12-14, over two lines |
| Corpse keys, Ascension Rope, `Frozen Corpses:` | SkyHanni `CorpseType`, `MiningNotifications`, `TabWidget.kt`; Skyblocker; sacks in recordings. A Skeleton Key is in no sack |
| Chest rewards, essence, robot parts, goblin eggs | SkyHanni `PowderChestReward`, `PowderMiningChatFilter`; Skyblocker `PowderMiningTracker`; item names in recorded sacks and Bazaar |
| Scrap button: menu, start item, id, `/bz` | SkyHanni `FossilExcavatorApi`, `ScrapGFS` |
| Shards: 326 rows, names, places | recorded Attribute Menu (12 pages) and Bazaar; each place is a known island. Slayer rows: SkyHanni-REPO |
| Hunting Toolkit title and command, `/huntingbox` | SkyHanni `HuntrapMisclickPrevention.kt`, SkyOcean, Skyblocker, SBO |
| Skill XP table, menu and tab list | 6 recorded level costs, Your Skills and the tab list; past 60 as SkyHanni `SkillUtil` |
| Skill, SkyBlock and collection level-up lines | starts in SkyHanni `CompactBingoChat.kt`, the skill line in `SkillProgress.kt`; none is in a recording |
| Room code in the sidebar | form from SkyHanni `DungeonApi.kt` and `MiningApi.kt`; our example code is made up |

## Still unverified

The pass's last-minute line (Coleweight, Minecraft 1.8.9) and its 6 hours (wiki), the whole title of the Huntaxe menu (SkyOcean
looks for the word only), and which mobs drop a shard (NotEnoughUpdates-REPO, not compared in play).

## Logic faults noted

None.
