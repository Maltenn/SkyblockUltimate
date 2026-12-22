# Items audit, 2026-12-22

Scope: `features/items`, plus the price and craft types it uses in `api` and `core`. Every fix has a
test that failed before it. Nothing here was checked on the live server.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `MenuFocusRules`, `MenuFocus` | In a Bazaar menu every enchanted book was dimmed as "not a product": the rule looked up `ENCHANTED_BOOK`, but books trade as `ENCHANTMENT_<NAME>_<LEVEL>`. Attribute shards had the same problem. | Books use their real product. Shards stay bright, because their item id does not say which product they are. |
| `SellQuote` (Sell method) | When a sell offer was the best on paper but gained less than the player's minimum, the advice was "Instant" even if the NPC paid more. | NPC is recommended when it beats instant and the offer is not worth listing. |
| `OrderBook` (order watch, fills, Bazaar flips) | On a partly filled sell offer, if the menu shows the payout after tax, claiming all of it was read as extra fills. | A claim of exactly the payout shown adds no fills. |
| `PetLeveling` (api; pet XP tooltips, pet profit) | Dragon levels 100 to 102 each cost 1.89M XP, so level 200 was 214.0M. | 100 to 101 is free (the egg hatches), 101 to 102 costs 5,555, level 200 is 210,255,385. Same as Skyblocker `LevelFinder.java` and SkyHanni `PetExpTooltip.kt`. |
| `EnchantLayout` (enchantment lore) | The pattern accepts counts ending in `K`, `m` or `b`, but the reader threw an exception on them. | All six suffixes are read. |

## Checked, nothing to fix

- Prices: tax, order and instant sides, pet, book, rune and potion keys, Ironman valuation, and
  missing prices (they stay "no price", never 0).
- Crafting: output counts, cycles in recipes, craft plan, craft cost, Supercraft, recipe viewer.
- Bazaar and auctions: graph, limits, fill estimates, reorder, cancel, flips, undercut, comparison,
  price history, search.
- Accessories, fame, wardrobe, loadouts, Chocolate Factory, Hoppity, sacks, minions, experiments,
  power stones, tuning, reforges, salvage, trades, NPC shops, item value, tooltips, slot labels,
  protection and slot locks.

## Needs a live check or a decision

- **Pet card in `features/everyday`**: `PetLevels` still has the old dragon curve. It needs the same
  fix; it was outside this audit.
- **Shopping list**: goals edited while no profile is active (in a lobby) were replaced by the
  profile's saved list at the next join. Fixed in the second pass, except before the first join of a game start.
- **Bazaar claims**: are the coins shown in the order menu before or after tax? The code now handles
  both, but a recording would settle it.
- **Sacks**: a "[Sacks]" chat summary that arrives just after a sack menu was opened counted the
  same change twice. Fixed: the summary's own "Last 30s." tells whether the menu can already hold it.
- **Accessory helper**: the gain from an upgrade ignores that a recombobulated accessory keeps its
  recombobulator, so some upgrades show no gain. Resale of the old accessory ignores tax.
- **Craft plan**: leftovers from recipes that make several items were not reused. Fixed in the second pass.
- **Shopping list and craft plan**: the "≥" sign on missing amounts could mislead. Already gone from the
  code (the marks are `~` and `?`, which claim no direction). Only the docs still named it. Corrected.

## Second pass: warps

Every island change opens a new connection. All values go empty and every feature starts again with
fresh fields. This pass checked what each feature must keep. State now kept is per profile, and ends
on a profile switch, when the feature is turned off, or when the game closes.

| Where | What went wrong at a warp | Now |
| --- | --- | --- |
| Bazaar flips | Open buys of the session were forgotten, so later sales had no cost. | The ledger continues. |
| Bazaar order watch, reorder | The reminder of orders to claim came at every warp. Cancelled orders were no longer offered again. | Reminded once per game start. Cancelled orders kept. |
| Sack watch, sack contents, sack changes, pinned items | Low stock warned again, counts vanished until the sacks were opened, session changes restarted. | All kept. |
| Fuel, evolving items, minion storage | The first reading looked like news and the alert repeated. | One alert per event. |
| Item, use and Quick Craft protection, slot locks | "Blocked" counts restarted at 0. | Session counts continue. |
| Trade value, chocolate shop, salvage, Supercraft presets, auction search | Session counts restarted, and a craft plan could say "ready" twice. | Counts continue, one "ready". |
| Shopping list | Goals typed in a lobby were overwritten by the next join. | They are saved to the profile that joins. |
| Craft plan (left from pass one) | Leftovers of recipes that make several items were ignored. | Used elsewhere in the plan. |

`AcrossWarps` (api) got two methods: `of(values, profile)`, which starts fresh for another profile,
and `forget(values)`.

### Needs a live check or a decision

- **"[Sacks]" summary counted twice** after opening a sack menu: fixed (third pass). The line with its
  seconds was captured live on 2026-12-17. A sack opened for the first time while items stream in now
  shows "at least" until its next opening. One live look would confirm that summaries follow each other without a gap.
- **Accessory helper**: recombobulator carry-over and tax on resale are described in `docs/prices.md`
  as they are now, so they need a decision.
- **Shopping list** goals typed before the first join after a game start can still be replaced.
- **Sack changes**: a merged chat line that is still waiting when you warp is not shown.
- **Essence**: balances read from a shop are forgotten at a warp until the tab list shows them.
- Plain display features (slot text, tooltips, item value, slot labels, and similar) were only
  searched for kept state, not read again.
