# Feature round 3

- **Feature round 3 (2026-12-31, #1712 to #1714):** your drop chances: the recipe book and the collection log show each chance with the player's Magic Find, in kills and time (`everyday.drop_odds`, [how](../drop-chances.md)).
  A page that shows a chance asks the experimental `DropOdds`, never multiplies by Magic Find itself, and claims no progress where an RNG meter decides. Magic Find comes from `MagicFind.READING`, own kills by mob from the tracker `mob_kills`.
  Buying skill levels: `/sbu skill alchemy 50`, `/sbu skill carpentry 30` ([how](../prices.md#buying-skill-levels-sbu-skill-alchemy-50)). What a whole day's amount costs or brings comes from `SkillMarket`: never multiply the first Bazaar price by thousands. `skill_levels.tsv` comes from `tools/recipes/build_skill_levels.py`; a way whose price or XP is not proven gets its own group and never leads.
  Crafts that pay: `/sbu recipe @profit` ([how](../prices.md#crafts-that-pay)). Never rank by an Auction House price as a sale: our data has listings there, no sales. What opens a recipe comes from `CraftNeeds` (`tools/recipes/build_craft_needs.py`).
