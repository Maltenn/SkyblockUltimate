# Game text audit, round 5: riv2 (items)

Scope: the new work in `features/items`: menu focus, pet skills, craft goals and Forge recipes, buy list, flips, Stonks,
Personal Vault, Inferno fuel, minion storage, wardrobe, accessories, Bazaar limit, tuning, Hunting Box.
1,807 recorded menu pages were replayed through the module without an error; panels were compared with the page.

- **Match the page:** Magical Power (1,290), tuning slots and values, open Bazaar order amounts and tax, best order price
  lines, sack names, Hunting Box (68 kinds), wardrobe sets, storage pages, own Personal Vault (27 slots).
- **Match a reference mod only:** Stonks times, Superpairs labels, the Composter list (SkyHanni-REPO), Inferno fuel lore.

## Fixes

| Key or file | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `StorageStore` | Another player's Personal Vault, opened from their profile, has the same title and was kept as yours (search, net worth, buy list) | recording 2026-12-14: 45 slots, `To Player1's Profile` | New `menu.storage.vault_visited`; such a page is not kept |
| `StorageStore` | An emptied vault kept its old items: it has no buttons, so an empty page was taken for one still loading | same recording | Kept as empty after a second, or when its last item was just taken out |
| `ShoppingList`, `CoralFishPlan`, `ChestSearch` | Vault and Rift Storage pages were called "Ender Chest 1" | page ids | One name for each page: `StorageLayout.place` |
| `AccessoryBag` | An enrichment was known only by an old attribute | recording: 28 accessories say `This has been Enriched and will` | New `menu.accessory_bag.enriched`, either one counts |
| `pet_skills.tsv` | Nine pets were missing | recording for Hedgehog, Mole, Spinosaurus; Skysoft for six | Added in `build_pet_skills.py` |
| `SearchRefine` | Searched "Golem" and "Tyrannosaurus" pets | recording (Iron Golem), Skysoft (T-Rex) | The names the game shows |

## Labels

To VERIFIED: `menu.storage.vault`, `lore.items.minion_fuel`.

## Not in any recording

Recipe pages with Supercraft, Forge menus, Exp Sharing, the Stonks Auction, Museum pages, Hoppity's shop, opened minions
(Inferno fuel, second drops), the Composter with items in it, shard chat lines, and which accessories take no enrichment.
The shard prices of the Hunting Box were not compared: the replay had none.

## For others

- `features/world` `DianaGear`: it reads any `Personal Vault` page, so another player's vault counts as your Diana gear.
  The line under the Go Back arrow (`menu.storage.vault_visited`) tells the two apart.
