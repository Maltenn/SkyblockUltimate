# Round 11, part C: PRs 1479 and 1478 in items, everyday, social and performance

Every changed line of the main code of both pull requests read, and the code around it where a line looked wrong. One fault
fixed, with a test that failed before.

| Where | What was wrong | Now |
| --- | --- | --- |
| `MenuPicture` (price card, price lines and value breakdown in tooltips) | the new rule "a stack without a rarity line under another name is only a button's picture" also fitted Bazaar goods: books ("Ultimate Wise V" has the id of "Enchanted Book"), your own orders ("BUY Wheat") and gemstones whose icon differs from the item list's lost every price | books, runes, potions and shards go by their own price, BUY and SELL and the icon are left out of the comparison; "Loadout 1" and "Wheat XXIII" still have no price |

## Checked, nothing to fix

| Where | Why it holds |
| --- | --- |
| `ReforgeCard`, `BazaarPins`, `CraftingHelper`, `WardrobePanel` | clicks belong to the drawn row itself (identity), so two lines that look the same cannot aim at each other's reforge |
| `MenuValue` and the reward chests | same titles, button and switch as `ChestProfit` and `KuudraProfit`; with that panel off the plain total is back |
| `ExperimentCard`, `CityProjectPanel`, `TradeValue`, `EssenceShop`, `NpcShopCard` | what has no price is still named or counted, and a total that is only a minimum keeps its "+" |
| `Format`, `Format.signed` | the real minus sign is only shown: nothing reads these texts back, and signs are filled by their own number code |
| `InventoryHud` | only default places changed; a saved layout wins |
| `PetPanel` | every rarity a pet can have is a colour in the themes |
| `OrderCheck`, `BazaarMenus.openProduct`, `Todos`, `SmoothTeleport` (1478) | whole-line patterns; books and shards fall back to the name; the header of a tab section counts as a baseline after a warp like its lines |

## Open

- `BazaarGraph`, `BazaarFill` and the shopping list still find the product by the menu's title. A group page titled like one of
  its products ("Mining ➜ Coal") therefore counts as Coal's page there. 1478 fixed this for pins and alerts. Older than both
  pull requests; found by reading, not tried.
- `ReforgeCard` shows the best five. With the item already at its picked reforge and nothing else useful, "Click one to aim for
  it" can stand without a line to click. Cosmetic.
- Live check: hover a book in the Bazaar and an order in Your Bazaar Orders; both show their prices.
- Live check: trophy fish in the Bait Sack ("Obfuscated-1 SILVER") may be named otherwise in Hypixel's item list, and would then
  have no price line.

## Not covered

Unchanged parts of the changed classes, most of 1479's test changes, the look itself, the game, and the layout code in `core`
that decides how these cards wrap.
