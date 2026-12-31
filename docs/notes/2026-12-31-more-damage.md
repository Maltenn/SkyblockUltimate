- **More damage (Marc, 2026-12-30, #1658):** `/sbu damage` puts gear, attributes, Accessory Power, pets, essence perks and skills on one scale: percent more damage for the coins
  ([method and limits](../research/damage-page.md)). A new source of damage is a method of `DamagePlan.Builder` that says which stats it adds; `DamageModel` alone turns
  stats into percent. The pets table is built by `tools/pets`. The playtest route now has 503 steps (CLAUDE.md says 501).
