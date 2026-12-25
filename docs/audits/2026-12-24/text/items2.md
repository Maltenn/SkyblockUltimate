# Game text audit 2026-12-24: items, second half

Scope: 83 listed patterns and the text read in the listed `features/items` files.
Proof: our own recordings first, then the reference mods read from source.

| | |
| --- | --- |
| Listed patterns checked | 83 (all) |
| Confirmed by a recording or a reference mod | 78 |
| Pattern faults fixed | 1 (`menu.exp_share.pet`, beside the list) |
| Relabelled or given a label | 30 (3 of them beside the list) |
| Still unverified in the list | 5 (3 of them only in part) |
| Hidden reads with a fault | 0 |

## Fixes

| Key or file | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.exp_share.pet` | A favourite pet is named `⭐ [Lvl 100] Mosquito`. The pattern had no star, so one favourite in an Exp Share slot made the whole panel say "Unreadable slot", a favourite Kuudra was never noticed, and Active pet (`items.pet_active`) could not find a favourite by name when the server sends neither the despawn line nor the pet's id. | Pets menu in 2026-12-14_09-51-05.jsonl, 2026-12-17_15-08-49.jsonl and 2026-12-17_15-46-38.jsonl; Skyblocker ChoosePetLevelAdder.java | The star is optional. Tests in `ExpShareTest` and `SlotFactsTest`. That the star also shows inside the Exp Sharing menu is not recorded. |

## Labels

- To VERIFIED: `menu.items.sack_of_sacks`, `menu.items.focus_potion_bag`, `items.focus_soulbound`, `items.focus_rift_item`
  (Transferable), `items.focus_candy_name` (Green), `menu.slot_label.dungeon_menu` (Dungeoneering), `items.bazaar_tax`,
  `menu.items.bits_shop_title` (Community Shop only). Beside the list: `menu.slot_label.catacombs` (`The Catacombs 24`),
  `items.bazaar_lore_amount` and `items.bazaar_lore_price` (were "no reference"; the Instant Buy page is recorded).
- Given a label: the 11 listed `menu.exp_share.*` and the 8 listed `menu.fann.*`.
- `menu.minion.action_time` and `menu.minion.max_storage`: the text is the lore of the minion item (Skysoft items.json).
  In an opened minion's menu nobody proves it, so they stay UNVERIFIED.

The rows of these keys in `docs/game-state.md` still show the old confidence.

## Still unverified

`menu.slot_label.brew_time`, `menu.minion.action_time`, and in part `menu.items.fame_progress` (below a million),
`menu.items.bits_shop_title` (`Bits Shop`) and `menu.wardrobe.selector` (`Empty`, `Locked`). Outside the list: `menu.minion.max_storage`, `lore.items.supercraft_short`,
`items.bazaar_sign_price`, and Museum titles after `Museum`.

## Hidden reads checked without a fault

Menu slots (pets, chips, brewing, Exp Sharing, wardrobe selectors, storage overview), `Agatha's Shop` and `Miria's Shop`
(SkyHanni StarlynSisterType.kt), `Stock Exchange` (recorded), `BUY ` and `SELL ` order names (recorded), boss head ids
(Skysoft item list), seed and bird food ids, the commands behind the storage buttons. The storage buttons send `/accessories`
as Skyblocker does; the game's own lore names `/accessorybag`.

## For others

- `item.pet_level` (domain `ItemReader`) and `PetPatterns.LEVEL` (api) do not accept the star either: a favourite pet has no
  level read from its name there. Users of the pet's XP are not affected.
