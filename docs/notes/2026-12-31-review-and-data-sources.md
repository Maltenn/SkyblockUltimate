# Review of feature rounds 1 to 4, and where shipped data comes from

- [Findings](../audits/2026-12-31/feature-rounds-1-4.md). Advice that cannot be undone (donate, salvage) needs a known price: no price, or a lowest BIN
  1.5 times off the usual one, is "Your call", also on Ironman, where `Prices.value` still says what others pay.
- A page that counts with prices says when they are missing or old (`FairPrice.bazaarNote`, `ageNote`), never "nothing found" while none are loaded.
  On NPC valuation nothing is sorted by a price that is not shown.
- No table in the jar comes from hypixelskyblock.minecraft.wiki (CC BY-NC-SA), also not through Skysoft's `bestiary`, `obtain_sources`, `max_enchantments` or George data.
  Source and licence per file: [data-sources.md](../research/data-sources.md); `DataSourcesTest` stops a table that names it. A single fact read there says so in its row and is listed there.
- How far books combine is a column of `enchants.tsv`, compacted minion XP is computed from our recipes, names NEU lacks go into `LOOKS` in `tools/npc-skins/build.py`.
