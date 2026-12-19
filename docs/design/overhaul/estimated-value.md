# Estimated value in item tooltips

**Status: built in round 8 (#160)**, `features/items` `ItemEstimate`, with the weights in
`data/items/value_weights.tsv`. Still open: the craft fallback, comparable copies, and the clean BIN
file, which waits in [SkyblockUltimate-Data PR 3](https://github.com/Maltenn/SkyblockUltimate-Data/pull/3).
Until it is merged the base reads "Lowest BIN of any copy" and the estimate is marked `rough`.

[Round 7](feedback-round7.md) asks what a buyer would likely pay for this particular item.
Show **Est. value** before auction fees. Two Hyperions can share an item id and differ by
hundreds of millions because of the upgrades on one of them.

Use this row for unique, auctionable items with upgrades. A clean item keeps its lowest BIN.
Bazaar products keep their Bazaar prices. Skip soulbound items. Price pets and skins separately.
On gear with a skin, label the estimate `excludes skin` on Shift.

Several community tools and mods add up parts for a networth or craft cost figure. Some apply
multipliers by category. Raw craft cost can overstate resale because a buyer may replace an
expensive reforge immediately. We publish tunable resale weights, show each contribution and
flag weak evidence, missing prices and every fallback.

## Read the item

Use only the server's `minecraft:custom_data` (formerly `ExtraAttributes`). Read the original
values before formatting the tooltip. Keep field aliases, eligible item ids, built-in upgrades,
limits and component mappings in SkyblockUltimate-Data. Extend the list there without a mod
release. Check field names against captured items before enabling a mapping.

| Field or group | Where it applies and what to read |
| --- | --- |
| `id`, `uuid` | Item type for pricing and individual copy for caching. |
| `rarity_upgrades` | Count a Recombobulator 3000 on eligible gear and accessories. Rarity alone proves nothing. |
| `upgrade_level`, older `dungeon_item_level` | On dungeon gear, levels 1–5 use essence and 6–10 add master stars. Read one field. Other starred gear uses its own schedule. |
| `enchantments` | Map of enchant id to level on weapons, armour and tools. Separate ultimate and stacking enchants. |
| `hot_potato_count` | On weapons and armour, the first ten are Hot Potato Books and the next five are Fuming Potato Books. |
| `gems` | Read unlocked slots, gem type and quality on slotted gear. Resolve the actual stone in universal slots. An empty slot has no gem. |
| `modifier` | Map the reforge and gear type to the required stone, if any. |
| `ability_scroll`, power ability scrolls | Read each distinct Necron scroll on blade variants. Track power scrolls on eligible ability items separately. |
| `art_of_war_count`, `art_of_peace` | Weapon books and armour books respectively. |
| `stats_book`, Champion, Expertise, Compact counters | Track a stats book on eligible gear and progress on weapons, rods and mining tools. Never multiply a book by its XP or kills. |
| `ethermerge`, transmission tuners, `mana_disintegrator` | Etherwarp and range upgrades on teleport items, mana reductions on eligible ability items. |
| Drill parts, `polarvoid`, Divan powder coating | Read installed engine, tank and module ids on drills. Check the item mapping for mining upgrades and coating. |
| `wood_singularity`, `farming_for_dummies`, `jalapeno_book` | Eligible wooden weapons, farming tools and deployables respectively. |
| Boosters | Count permanent applications on supported items. Ignore temporary player buffs. |
| `dye_item`, `skin`, pet skin in `petInfo` | Identify dyed armour, applied gear skins and pet cosmetics. Keep them out of the gear subtotal. |

## Price the clean item first

The [price service](../../prices.md) has lowest BIN by price key. That feed alone cannot tell
us whether the cheapest copy already has five stars. Extend the existing auction job in
SkyblockUltimate-Data to group listings before it discards their attributes.

1. For each id, publish the lowest clean BIN and listing count. Allow factory defaults and
   minimal upgrades with zero resale weight. Reject unknown variants and paid upgrades.
2. Keep hourly lows for that same clean group. If there is no current clean BIN, use its
   1-day average BIN, then 3-day. These are medians of hourly lows. Label the period on Shift.
3. Otherwise use the full clean recipe cost if every ingredient has a quote. Label it
   `crafted base`. If that fails, show `no clean price` on Shift and omit the estimate.
   Never add upgrades to an unfiltered BIN or present the parts alone as the whole item.

Also publish the lowest BIN and count for comparable copies. Match id, scroll set, star tiers,
recomb, major enchants and gem grades. Exclude cosmetics. Send summaries to the client once
per price refresh. Hovering an item makes no request.

## Price the parts

Look up each component's own id in the same snapshot. Use Bazaar instant buy for replacement
cost, then instant sell if buy is missing. For auction parts use lowest BIN, then 1-day and
3-day average BIN. Use NPC sell only as a floor for parts explicitly marked for it in data.
Show the source of any substitute quote on Shift. Ignore absent or non-positive prices.

- Resolve Recombobulator 3000, Hot Potato Book and Fuming Potato Book separately.
- Look up the exact book, e.g. `ENCHANTMENT_ULTIMATE_WISE_5`. For a level n available only
  by combining, use `2^(n-k)` copies of the highest buyable level k below it. Two levels up
  costs four books. Require a valid combine path. A missing quote alone proves no such path.
- For stacking enchants price the starting book once. Exclude free enchants at their built-in
  levels. For a paid upgrade above a free level, count only the extra books required.
- Sum the item's essence quantities for each completed normal star at the Bazaar price of
  its essence, e.g. `ESSENCE_WITHER`. Add one of each earned master star from
  `FIRST_MASTER_STAR` through `FIFTH_MASTER_STAR`.
- Use quality-specific ids such as `PERFECT_SAPPHIRE_GEM`. Price paid slot unlocks once
  from their recipes. Look up Wither Blood for Withered and each installed scroll by id.

## Resale weights

**Est. value = clean base + sum(quantity × unit price × resale weight).**
Keep the full precision through the sum. Round the result to whole coins for display.
Store these starting weights and any item-specific exceptions in SkyblockUltimate-Data.
Tune them against comparable listings without a release.

| Component | Weight | Why |
| --- | ---: | --- |
| Recombobulator | 0.80 | A permanent rarity increase suits most buyers. |
| Built-in enchants | 0 | Included in the clean base. |
| Added enchants | 0.80 | Buyers may replace some books. |
| Ultimate enchants | 0.85 | A useful ultimate saves a large purchase. |
| Hot and Fuming Potato Books | 0.60 | Buyers often expect these stats already. |
| Essence for normal stars | 0.70 | Common upgrades recover part of their cost. |
| Master stars | 0.90 | Each saves a separate expensive item. |
| Perfect and Flawless gems | 0.90 | Valuable stones can be removed for a fee. |
| Lower gems | 0.50 | Replacement is cheap. |
| Reforge stone / no stone | 0.60 / 0 | Count only the stone a buyer might keep. |
| Necron scrolls | 1.00 | The abilities drive demand for the blade. |
| Art of War and Art of Peace | 0.60 | A small permanent stat gain has limited appeal. |
| Removable drill parts | 0.90 | Buyers can reuse the parts. |
| Other mapped permanent upgrades and power scrolls | 0.60 | Start conservatively until comparable listings support more. |
| Skins, pet skins and dyes | Separate | Applied cosmetics have their own market. |

Skip unpriced parts in both sums. Mark them by name under their category and show a count
such as `no price: 2 parts`. Mark both totals partial. A deliberate zero weight is distinct
from a missing quote.

## Confidence and Shift

Add a quiet `rough` beside the estimate if fewer than three clean listings support the base,
weighted upgrades exceed half the total, a fallback was used or any price is missing.
Compare with the lowest comparable BIN when available. If the gap exceeds 20% of that BIN,
mark it rough too. Show the reason and comparable ask on Shift. An asking price cannot
confirm a sale. Keep the calculated total and avoid a confidence percentage.

Reuse the [section 9.6 price rows](design-language.md#96-tooltips) in the footer tray.
Keep the three-row limit when closed. Show one right-aligned number for **Est. value**,
with the usual Shift keycap and hidden row count. Leave average prices out of that row.

Hold Shift to show the base and weighted contributions in this order. Omit absent categories.

1. Clean base, recomb, normal stars, master stars.
2. Enchants in one row with a count, then the ultimate on its own row. Count it only once.
3. Potato books, gems, reforge, scrolls, Art of War, other upgrades.
4. **Total**, then a quiet **Raw cost** line for the base plus unweighted parts at today's
   quotes. This approximates what it would cost to build now. Actual spending is unknown.
5. Missing parts, fallback sources and reasons for `rough`, when applicable.

## Worked example

Illustrative December 2026 prices in coins. The clean Hyperion has only the base row.
The hyper-maxed mock ([r7-tooltips](mocks/r7-tooltips.html) `?page=6`) groups all 12 enchants at 0.80, including Ultimate Wise V, Champion X,
Sharpness VII and Critical VII. Use that override for this fixture. The live breakdown splits
out the ultimate at its own weight. A Hyperion is the blade with all three Necron scrolls, so the clean base already carries them; the scroll row only appears on a Necron's Blade or Astraea-style variant with a partial set.

| Hyperion | Raw cost | Weight | Clean value | Hyper-maxed value |
| --- | ---: | ---: | ---: | ---: |
| Clean base | 1,020,000,000 | 1.00 | 1,020,000,000 | 1,020,000,000 |
| Recombobulator | 7,600,000 | 0.80 | — | 6,080,000 |
| 5 dungeon stars (essence) | 9,400,000 | 0.70 | — | 6,580,000 |
| 5 master stars | 160,000,000 | 0.90 | — | 144,000,000 |
| 12 enchants | 96,000,000 | 0.80 | — | 76,800,000 |
| 10 Hot + 5 Fuming Potato Books | 9,200,000 | 0.60 | — | 5,520,000 |
| 2 Perfect Sapphires at 16,500,000 each | 33,000,000 | 0.90 | — | 29,700,000 |
| Withered (Wither Blood) | 2,400,000 | 0.60 | — | 1,440,000 |
| Art of War | 18,000,000 | 0.60 | — | 10,800,000 |
| **Total** | **1,355,600,000** | | **1,020,000,000** | **1,300,920,000** |

The upgrades cost 335,600,000 at these prices. They add 280,920,000 to the estimate.

## Build and test

1. In `domain/items`, extend the existing item reader to produce a typed `ItemUpgrades`
   record from plain values supplied by `platform`. Only the platform touches Minecraft.
2. Have the core price service supply an immutable snapshot. A pure `EstimatedValue`
   calculator in `domain` returns rows, totals, sources, omissions and confidence reasons.
3. Expose the result through the API to the existing `items.value` feature in `features/items`.
   Replace its tooltip rows so the player sees one estimate. Keep this client-side and
   read-only under Hypixel rules. No clicks, commands, listing changes or trading automation.
4. Calculate once per tooltip open on a cache miss. Key by item UUID and price snapshot.
   Invalidate on changed attributes or weight data. Without a UUID, reuse only within that
   hover. Shift and frame redraws reuse the same result.

Use fixed prices and scrubbed custom data in domain unit tests.

| Fixture | Check |
| --- | --- |
| Clean Hyperion | Base only. Free enchants add nothing. No duplicate estimate row. |
| Maxed Hyperion | Match both mock totals. Separately test the default ultimate weight and three distinct scrolls. |
| Necron chestplate with gems | Resolve quality and universal slots. Charge each paid unlock once and skip empty sockets. |
| Drill with parts | Count installed parts once. Swapping the engine on the same UUID invalidates the cache. |
| Recombed accessory | Add exactly one recomb regardless of displayed rarity. |

Exercise missing base, both median periods, craft fallback, two missing parts, combined books,
stacking counters and both sides of each confidence threshold. Check Bazaar, pet and skin
exclusions. In the client, verify Shift order, tall lore, snapshot refresh and one calculation
across repeated frames.

## Questions for Marc

- Start with three clean listings and a 20% comparable price gap for `rough`?
- Keep the mock's grouped enchant rate for the walkthrough and use 0.85 for live ultimates?
- Should a partial-scroll blade show its scrolls one per row, or as one `scrolls (2 of 3)` row?
