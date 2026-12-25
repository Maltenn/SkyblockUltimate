# Round 2, replay1: real menus through every module

Marc's six raw recordings (2026-12-14 and 2026-12-17) replayed through the testkit `ReplayHarness` with every feature
module, all switches on and sample prices. After each recorded menu page every provider was asked what it shows
(panels, slot marks, slot text, tooltip lines, values, cards, chat) and the result was compared with the page's own text.
The replay tool is not in the repository (it reads private recordings).

## Counts

| | |
| --- | --- |
| Menu pages replayed | 1807, about 400 distinct titles (122 of them an unknown menu type) |
| Harness errors | 0 |
| Features of the six modules that read menus | 148 |
| Gave output on a real page | 88 |
| Content compared with the raw page by hand | 45 (list below) |
| Claim a recorded page only through a loose title pattern, rightly silent | 11 |
| No recorded page at all | 50 |
| Faults fixed | 6 |

## Fixes

All were on by default. Proof is the named page of the live recording 2026-12-14; each has a unit test with the real lines.

| Feature | What a player saw | Reason | Fix |
| --- | --- | --- | --- |
| `items.slot_text` | No tier on the icons in the Farming, Mining, Combat, Foraging, Fishing and Rift Collections | Those icons carry an item id (`COAL`), so the reader for icons without an id never ran | The item reader answers in `collection_category` (`Coal IX` gives 9) |
| `everyday.bits`, `items.cookie_bits` | Bits per cookie from a rank table, 20 % under the menu's own number | The Bits icon's line `Per Cookie: +12,442 bits available` was not read | New `bits.per_cookie_line`; the menu wins over the table |
| `items.minion_helper` | `Unique crafts 282+`, then `max` at 668 crafts | Counted only the minions on the open page; the table ended at 650 | Reads `Crafted minions: 668/798` and `Craft 32 more unique minions to unlock`; 700 added |
| `everyday.effects` | `God Potion Off` with a God Potion running; footer effects never read | The footer line `You have a God Potion active! 4 days` had no pattern, and the hint line `Use "/effects" to see them!` ended the block | `effects.footer_god`, `effects.footer_hint` |
| `everyday.skyblock_level_bar` | Nothing from the SkyBlock Leveling menu | Level (`Your level: 399`) and XP (`20/100 XP`) are on two different icons there | Level and XP are paired across the page |
| `items.bazaar_reorder` | `6134.400000000001` on the card | Raw double | One decimal (logic, small) |

The SkyBlock Leveling fix is proven by its unit test only: in the replay the SkyBlock Menu had given the same numbers a moment earlier.

## Noted, not changed

- `everyday.mayor` knows the mayor only from the election API; the Calendar's and the Election menu's mayor icons could fill it.
- The slayer RNG meter drop reads as `Matcha Dye 2,264` in the combat module: a number is joined to the drop's name.
- The footer gives the God Potion time as `4 days`: the card's time is a lower bound until `/effects` is opened.
- Recordings hold id, name, count and lore per item, no item data. Everything that reads item data (pet XP, the current
  reforge, stars, compactor contents) cannot be proven from them.

## Content checked on real pages

foraging: `hunting_box`, `attributes`. everyday: `quiver`, `time_tower`, `magical_power`, `auctions`, `effects`, `bits`,
`quicknav`, `skyblock_level_bar` (SkyBlock Menu), `hoppity_collection`. items: `fame`, `chocolate_factory`, `hoppity_rabbits`,
`sack_contents`, `menu_value`, `slot_text`, `equipment`, `loadouts`, `wardrobe`, `accessories`, `power_stones`, `minion_helper`,
`ah_browser`, `ah_compare`, `ah_undercut`, `bazaar_graph`, `sell_method`, `bazaar_quantity`, `bazaar_reorder`, `bazaar_orders`,
`bazaar_limit`, `calendar_time`, `pet_active`, `npc_shop`, `storage`, `storage_preview`, `cookie_bits`. garden: `fortune`,
`desk_pests`, `plot_cost`, `pest_finder`, `shops`, `best_crop`, `farming`, `weight`. mining: `weight`. dungeons: `rng_meter`.

Gave output on a real page, content not compared line by line: items `bazaar_fill`, `bazaar_flip`, `bazaar_watch`,
`chocolate_shop`, `city_project`, `dungeon_salvage`, `exp_share`, `experiment_profit`, `guardian_check`, `island_chests`,
`minion_storage`, `museum`, `pet_leveling`, `protect_use`, `reforge`, `sack_pins`, `sack_watch`, `stonks`, `supercraft_max`,
`supercraft_presets`, `tuning`; everyday `beacon`, `cakes`, `collection_log`, `gifts`, `griffin_check`, `mayor`, `profile`,
`weather`; garden `composter_upgrade`, `contest_medals`, `contest_rewards`, `harvest_feast`, `level`, `plots`, `visitor_log`;
foraging `fusion`, `hotf`, `lottery`, `quests`, `sweep`; mining `dailies`.

## Not covered by any recording

No page of their menu was recorded (rows in the unproven list):

- items: `anvil`, `armor_color`, `chronomatron`, `coral_fish`, `crafting_helper`, `george`, `harp`, `inferno_minion`,
  `island_npcs`, `quick_craft`, `recipe_book`, `superpairs`, `trade_value`, `ultrasequencer`, `essence` (shop), `ah_search`,
  `menu_focus`, `npc_limit`, `shopping_list` (need a player's action)
- everyday: `carnival`, `raffle`, `witch_stew`, `enchanted_clock`
- garden: `composter_cost`, `dna_analyzer`, `greenhouse`, `pest_bait`, `plot_map`, `stereo`, `visitor_stock`, `visitor_value`, `visitor_world`
- foraging: `beacon`, `coupons`, `huntrap_guard`
- mining: `fossil_profit`, `fossil_solver`, `hotm`, `hotm_cost`, `mineshaft`, `pickobulus`, `sky_mall`
- dungeons: everything but `rng_meter`: `chest_profit`, `chest_reveal`, `croesus`, `kuudra_records`, `party_finder`,
  `rare_rewards`, `leap`, `teammates`, the five terminals, `term_times`, `term_sounds`, `term_practice`
