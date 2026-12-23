# Pet XP after patch 0.28

2026-12-23, asked for after the new [pets guide](../../game/guides/pets.md). Checked against the
[patch notes of 0.28](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_8) (2026-12-08): Pet Luck became
Pet Growth, +1% pet XP per point from all sources. Reindeer gives +1 to +100, Diana's Frenzied Growth +25. The notes do
not say how the sources add up.

## Fixed

- **Pet leveling, Picks (`items.pet_leveling`):** `pet-leveling.txt` still doubled Reindeer's pet XP, so its coins per XP
  were shown twice as high as they are and it could lead the list and `items.pet_leveling_best`. The factor and the code
  for such factors are gone; every pet shows coins per pet XP.
- **Names:** the renamed Pet Growth potion counts to the God Potion's effects like Pet Luck did, a borrowed Diana is also
  known by Frenzied Growth, and the stat keeps its colour on our tooltip card. The old names still work.

## Checked and right

- No other pet XP factor in the mod: nothing for Diana, Taming or pet items. Pet XP per hour, time to the next level and
  time to max use the XP the player really gained, so Pet Growth is already in them.
- Fann's sessions use the XP his menu names. Exp Sharing only repeats what the game shows.

Not checked on live Hypixel. How Pet Growth adds up needs one recording (open question 1 of the guide).
