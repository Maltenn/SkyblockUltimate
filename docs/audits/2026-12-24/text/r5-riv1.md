# Round 5, riv1: Garden, foraging and mining of rounds 12 and 13

Scope: `origin/main..project-thread-i6xpl2` (74e41725c), files under `features/garden`, `features/foraging` and
`features/mining`.

New or changed text and tables checked: 11 patterns, 6 data files, the 34 mineshaft kinds, the block table per island,
Helix sweep steps, critter bodies and biome ids, the feast ingredients, shard names in the Bazaar and the commands behind
buttons. 3 faults fixed, 1 example and 1 doc line corrected, no label changed.

## Fixed

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `mining.nucleus_profit`, Bal Shard | Asked for the price of `ATTRIBUTE_SHARD_DEEP_TECHNIQUE;1`, a key only NotEnoughUpdates uses. The Bazaar sells `SHARD_BAL`, so every Bal Shard counted as unpriced; the test had the wrong key too | NotEnoughUpdates-REPO `constants/attribute_shards.json` (`bazaarName`) | `ProductNames.shard` |
| `garden.pest_profit`, Slug shards | A Slug gives a **Keeled Slug** Shard, which is no pest's name: the line was dropped | SkyHanni `AttributeShardsData.kt`: `CHARM! You charmed the Slug and received 1 Keeled Slug Shard!` | Counts for the Slug |
| `garden.pest_profit`, fallback ids | Beetle, Field Mouse, Earthworm and Slug shards got ids nobody sells (`SHARD_BEETLE`) when the price list had no name for them, also in `skip` | `attribute_shards.json`: `SHARD_CROPEETLE`, `SHARD_PEST`, `SHARD_TERMITE`, `SHARD_KEELED_SLUG` | `ProductNames.shard` |
| `chat.garden.pest_shard_caught` | Its first example began with `LASSO!`, which no reference reads. The pattern still allows it | SkyHanni `AttributeShardsData.kt` | Example without it |

## Confirmed

- `armor_drops.csv` and `visitor_needs.csv` equal SkyHanni-REPO row by row (`Tasty Chesse` corrected). `composter_costs.csv`,
  `fortune_gems.csv`, `fortune_reforges.csv` and the Crop Upgrade prices equal NotEnoughUpdates-REPO.
- Fortune split: our recorded Mossy Fermento set prints `+77 (+25) (+10)`, and the Thorny and Squeaky gloves `(+12)`,
  as the tables say. The set's bonus lines are in the same recording, unworn (`0/4`).
- Attributes: 325 of the 326 shard names in the recorded Attribute Menu are in the recorded Bazaar pages under the same name;
  the last one (Rainbug) is on no recorded page.
- Block table: every sourced row equals NotEnoughUpdates-REPO `mining/blocks`. Pickobulus powder and Helix steps: Skyblocker.
- Mineshaft kinds: all 34 codes and names as in SkyHanni `MineshaftDetection.kt`. Corpse line for the party: `CorpseSharing.kt`.
- Safari: biome ids, Rockmite skin, green shulkers and bats as in Skyblocker; bee nests as in Skysoft `HoneybugHelper.kt`.
- Feast: crops change at the start of a SkyBlock month (SkyHanni `HarvestFeastManager.kt` rounds to it too).

Not in this branch any more: medal fortune and the barn line (left to the parity thread's version).

What nobody reads live is in the joined list of unproven text.
