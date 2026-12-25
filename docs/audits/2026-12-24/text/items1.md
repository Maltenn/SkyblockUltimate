# Game text audit 2026-12-24: items, first half

Scope: every listed pattern and the text read in the listed `features/items` files.
Proof: our own recordings first, then reference mods read from source.

| | |
| --- | --- |
| Listed patterns checked | 83 (all) |
| Confirmed by a recording or a reference mod | 75 |
| Unproven, whole or in part | 8 |
| Pattern faults fixed | 1, in `ExpSharePatterns` (fixed by the items2 audit, see below) |
| Relabelled | 25 |
| Hidden reads moved to a pattern | 4, none with a fault |

The Chocolate Factory, stray, Hitman, drill, accessory, Bazaar chat, Fann, Fame and craft plan texts match the live text word for word.

## Fault

| Key or file | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.exp_share.pet` | A favourite pet is named `⭐ [Lvl 95] Black Cat`; the pattern had no star, so Exp Share and Active pet missed favourites. | 26 names in our Pets menu recordings; Skyblocker handles the same star | Shared file: the change and its tests are on `audit/items2`, not repeated here. |

The same star was missing in `pet.label` (`PetPatterns`, read by `PetReader` for every summoned pet) and in `item.pet_level`
(`ItemReader`). Both are changed on `audit/api1`. The three branches belong together.

## Labels

- UNVERIFIED to VERIFIED: the nine `menu.accessory_bag.*` keys. All are in the 2026-12-14 recording.
- OBSERVED to VERIFIED: the nine `item.details.*` keys for drills, pet candy and `MAX LEVEL`; `chat.bazaar.claimed_buy`,
  `chat.bazaar.cancelled_buy`; the Buy Order half of `chat.bazaar.setup`; the Bought half of `chat.bazaar.instant`.
- OBSERVED to UNVERIFIED: `sidebar.items.dark_auction_item` (`Current Item:`). It named two SkyHanni files that are not in
  our copy, and nothing else reads the line. The chat names each item too, so little depends on it.
- Narrowed: `menu.ah_browser.buy_in` is observed in the view of one auction, not on a browser page;
  `item.details.midas_paid` is observed for the label only.
- `items.focus_click_to_sell` is in our recordings too (still labelled OBSERVED, its file is changed on `audit/items2`).

Real player names in the auction examples and tests are now `Player1` to `Player4`.
The rows of the accessory keys in `docs/game-state.md` still say unverified.

## Hidden reads

`Fame Rank`, `Bits` and `Rabbit Hitman` (menu buttons, all recorded) and `Inferno Minion Fuel` (Skysoft items.json) were
compared as plain text in code. They are patterns now, so the data repository can correct them:
`menu.items.fame_button`, `menu.items.bits_button`, `menu.rabbit_hitman.title`, `menu.minion.inferno_fuel`.

Checked without a fault: Brewing Stand slots 13, 21 and 42, minion slots 19 and 53, the craft grid's result slot 23,
Fann's slots, Museum icons, calendar titles, days and countdowns, dye codes and item ids.

## Still unverified

- `lore.chocolate_factory.next_rate`, and the `(Time Tower)` line in Chocolate Production while the tower runs.
- `menu.ah_browser.bids`, `menu.ah_browser.buy_in` on a page, and `Filtered:` with a search term.
- `menu.items.museum_page_title` and `menu.items.museum_set_name`: only the start `Museum` is observed.
- `menu.minion_storage.chest`: the title of a storage chest beside a minion.
- `sidebar.items.dark_auction_item`, and the coins behind `Price paid:` on Midas items.

## For others (not changed)

- `SkyblockEvent` spells `Election over` and `Election booth opens`; the calendar says `445th Election Over!` and
  `446th Election Booth Opens`. `CalendarTime` then uses the countdown instead of the known start. The countdown has
  seconds, so the shown minute stays right.
