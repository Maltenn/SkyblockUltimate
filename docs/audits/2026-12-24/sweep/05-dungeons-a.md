# Sweep 05-dungeons-a: features/dungeons, classes A to K

Every fix has a test that failed on the old code. `:features:dungeons:test`: 1227 tests, all pass.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. With the score card switched off, a finished run had no floor and no time: no best time, no runs per floor, and an empty `floor` in `dungeon.run_finished` and `dungeon.boss_defeated`, which the collection log and to-do goals read. | `DungeonStats` reads floor and time from the sidebar. | `ScoreCardOffTest.aRunStillCountsForItsFloorAndItsBestTime` |
| Low. Same cause: the clean end waited for the "Defeated" line instead of the boss's last line. | `DungeonCleanup` falls back to the floor on the sidebar. | `ScoreCardOffTest.theCleanEndStillStartsAtTheLastBossLine` |
| Medium. While Paul's EZPZ perk is active the live score was 10 too low, so rank, S and S+ alerts and the copilot's target came late. Skyblocker and Odin both add 10. | `DungeonRun` adds 10 with the perk from the mayor, the minister or the mayor Jerry borrows. | `DungeonBonusTest.paulsPerkCountsTenPoints` |
| Low. Party calls "mimic slain", "prince slain" and "bat slain" were ignored. Odin reads them. | `DungeonSpecial.PARTY` accepts "slain". | `DungeonBonusTest.partyCallsThatSaySlainCount` |

## Found, not fixed

- The copilot (`CopilotState`) also takes the floor from the score card. With the card off its floor steps, such as the boss and the Mimic, stay away. So do other readers of `dungeon.floor`: Discord status, key contexts, to-do templates. The clean fix is to publish floor and time from a part that is always on, which is a larger change.
- Paul's perk borrowed by Jerry is known only while the Mayor panel is on and the calendar was read.
- Chest profit keeps its own sell or buy price on Ironman and does not follow Item values. Its page documents that price setting and prices.md does not list it, so this is a decision, not a proven fault.

## Read without a fault

All other classes from A to K: Arrow Align, Blaze, Blessings, Blood room, Boulder, Breaker, Chest profit and reveal, class milestones, Color terminals, Copilot rules, Creeper Beams, Croesus, Devices, Doors and keys, Dragons, Map, RNG meter, Rooms, Splits, Goldor, Guardians, Ice Fill, Invincibility and Kuudra records.

## Only live Hypixel can settle

- The skill part. Ours starts at 100; Skyblocker and Odin let it grow with cleared rooms, so ours may say S too early on low floors. Check: at about half cleared, compare our score with the number in brackets behind `Cleared: 50%`.
- Paul's 10 points. Check: with EZPZ active, compare our score at the end with `Team Score`.
- Key lines. Check: pick up one Wither Key and see whether chat prints both "has obtained" and "was picked up". Both would give two callouts.
