# Staying alive (2026-12-31, #1731)

- **`/sbu damage` has a tab Stay alive** (`/sbu damage alive`): the same steps by effective health ([how](../research/damage-page.md#staying-alive)). `DamagePlan` now ranks for a
  `PlayerGoal`: `DamageModel` or `LifeModel`. A new kind of step needs both answers; what costs over 0.5% damage is `Kind.TRADE` and never comes out of the purse.
- What Defense is worth is worked out from the player's own numbers, never one to one: `LifeModel` in the plan, `ReforgeAdvice.Body` in the reforge advice.
- Pets: `damage_pets.tsv` has a column for what is not counted for staying alive. Health pets a player owns are only known after the Pets menu was opened again.
- A `RankedPage` can say something else on top of each tab: `summary(int tab)`.
- Not tried live. Pictures: `-PsbuCritique=<GUI scale> -PsbuPages=damage`.
