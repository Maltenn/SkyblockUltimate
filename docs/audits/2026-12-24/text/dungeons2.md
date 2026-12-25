# Game text audit: dungeons, second half (2026-12-24)

Every row of the area's list (89 rows, 119 files) was compared with our recordings, then with the reference mods. No
recording holds a full Catacombs run, a Croesus page or a dungeon Party Finder, so most proof here is a reference mod.

| Result | Count |
| --- | --- |
| List rows checked | 89 of 89 |
| Patterns corrected or widened | 3, plus 3 new ones and one reading rule (Kuudra) |
| Labels corrected | 4 (two down to UNVERIFIED, two up to VERIFIED); source line added to 10 meter patterns and the Weirdos clauses |
| Hidden read found | 1 (`No Treasures!`), now a pattern |
| Still without proof | 27 patterns (12 of them Weirdos clauses), listed below |

## Fixed

| Key / file | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.dungeon.meter_score` (`MeterReading`) | The selected drop has no `... Score: a/b` line, only `Progress: 10.0%` and a padded `a/b`. Percent and "RNG meter full" could never appear for the drop you chose | Our recording of a slayer RNG meter (same menu, not the Catacombs one) | New `menu.dungeon.meter_progress` |
| RNG meter icons (`MeterReading`) | An icon names the drop below `Selected Drop`; we stored "unknown" | Same recording | New `menu.dungeon.meter_header` |
| Kuudra runs (`CroesusLore`) | Unopened Kuudra runs print no line, so none was marked or counted | SkyHanni CroesusChestTracker.kt | A tier without a status line is unopened |
| Empty Croesus (`CroesusPages`) | Compared with `No Treasures!`; live it is `No treasures!`, so old runs never cleared | SkyHanni CroesusChestTracker.kt | New `menu.croesus.empty` |
| `lore.dungeons.breaker_recharge` | Invented sentence | Our recording (Auctions Browser): `10s. 2⸕ charges are regenerated each` | Live wording. The estimate does not use it |
| `mob.dungeon.livid` | Heart only as `❤`; some bosses use the health glyph | [Glyph audit](../../2026-12-21/glyphs.md) | Accepts both; not seen on Livid itself |
| `menu.chest_profit.shard` | Shard names with `'` or `-` did not match | Odin Croesus.kt handles `'s` | Wider name |

`sidebar.dungeon.meter_queue` and `meter_tier` named a SkyHanni file that does not exist: now UNVERIFIED.
`lore.dungeons.breaker_charges` is now VERIFIED.

## Confirmed without a change

Boss and phase lines of the splits, chest profit, Party Finder lore, Livid body and boss lines, secret items, chimes, Goldor, Storm
charge, saver messages, Water Board and tab roster; constants of Shadow Assassin, Spring Boots, terminal sounds,
Terracotta timers, wool and lever positions, and the room core algorithm (Odin WorldScan.kt).

## No proof yet

- RNG meter: floor menu title, `Stored Score:`, queue and tier in the sidebar, and the two new ones for the Catacombs.
- Croesus: `Chests expire in 1d 4h` and its units. Without it a run counts down from when it was first seen.
- Three Weirdos: the 12 clause patterns. They only decide when none of the 18 known sentences matches.
- Livid: `Wrong one!` / `Keep looking!`, `Oh my shadows!`. Storm: `At least my son died by your hands`. Necron: `Finally, I heard so much about you`.
- `This chest is locked!` (the references read `That chest`), the name tags `Bat` and `Mimic`, `Mimic Killed!`, the Wizard's blessing, the prefix before
  terminal item names, the Gold Mine quiz answer, the full Party Finder requirement sentence.
- Item ids DYE_SECRET and REVIVE_STONE were seen in a reference's item list only, not in a recording.

## Not text, for others

- Odin reads ` Unclaimed chests: N` in the tab list. Our Croesus count does not use it, though it would correct pages nobody opened.
- Blue terracotta in the room corner search (`RoomScan`) was not compared with Odin's block.
