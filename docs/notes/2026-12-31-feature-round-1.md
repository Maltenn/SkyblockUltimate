# Feature round 1

- **Feature round 1 (2026-12-30, #1696 to #1699), Marc's picks from the player wishes:**
  Kits: `/sbu kit save <name>` keeps what the player carries, `/sbu kit <name>` says what is missing and where it lies ([how](../prices.md#kits-itemskits)). To ask "where is this item" use `StoragePlaces` or `KitFinder`, never a
  search of your own; the experimental `SavedKits.SAVED` lists the names. A test that publishes `SackStock` itself switches off `sack_contents`, `sack_pins`, `sack_watch` and `kits`.
  Dyes: `/sbu dyes` ranks all 70 by what is closest ([how](../dyes.md)). New dyes and odds go into `tools/dyes/build_dyes.py`, never into the tsv. A chance without a meter is never shown as progress.
  Item comparison: hold V over gear (`items.compare`), Shift+V pins one ([how](../prices.md#item-comparison-itemscompare)). `UpgradeWorth.changes` sums up gains and losses and stays silent when unsure: never add up percentages yourself. Give no other key the default V.
  Rivals read up to 2026-12-30: start the next round from the table in [rivals.md](../audits/2026-12-30/rivals.md). `mayor.perk.mythological_ritual.active` has no value while nobody knows the mayor: read it with
  `orElse(true)`, so Diana features also run then. How likely a burrow is on a block comes from `HubTerrain.frequency`.
