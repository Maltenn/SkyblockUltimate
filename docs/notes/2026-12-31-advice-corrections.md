- **Five corrections to advice (#1732, 2026-12-31):** `/sbu minions` counts storage chests: one that pays is part of the plan on `auto`, one that stands there is free
  (`MinionLabels.chests`). `Plan.setup().chest()` is the whole size, `MinionPlans.bought` says what the player has to buy.
  The Forge advice divides by job **and wait**: `ForgeAdvice.idle`, learned from the last 20 finished jobs, 6 hours until three are known. A Forge slot now saves when it was
  done as a fifth field. A crop never farmed is guessed in one place, `CropPace`, from fortune and the pace with other crops.
  `DropOdds.from`, `needs` and `heldBack` say what a slayer drop asks for. Only the lowest tier and "Tier V needs Slayer 7" are proven by our data. The level of each single
  drop is not: the Minecraft Wiki may not be used, the Fandom wiki has a column for it (CC BY-SA), and nobody has decided to take it.
