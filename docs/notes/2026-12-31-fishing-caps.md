# Stat caps in Missing upgrades, and the possessed wolf (2026-12-31, #1728)

- **What goes past a cap is no gain:** Missing upgrades and Gear upgrades ask `StatReading.caps(item)` and hand the `StatCaps` to `UpgradeWorth.of`. A new capped stat is a
  line in `StatCaps.FIXED` and its name in `StatReading.TOTAL`. An unknown number is never guessed: the stat then counts in full ([how](../research/upgrade-value.md#how-it-is-worked-out)).
- The caps of Fishing Speed per island stand once, in the experimental `api.skyblock.FishingCaps`. Never write 300 anywhere else.
- **Clues follow the same rule as marks** ([rules](../research/hypixel-rules.md#the-possessed-wolf-of-sven-tier-v)): a feature that works out which mob is special may only use what happens at a mob in the player's sight.
  `combat.packmaster` stays on by default; `CrosshairLine.inSight` is the test for a mob in combat.
- Not tried live: whether the stats menu counts weather, hotspot and bait, and whether the boss's tag is drawn in phase 2 of Sven Tier V.
