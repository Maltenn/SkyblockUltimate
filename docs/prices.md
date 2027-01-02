# Items and prices

How the mod reads SkyBlock items and prices them (milestone 2). Code: `api.item`, `api.price`,
`domain.item.ItemReader`, `core.price`, `core.item.{TooltipRegistry,SlotOverlayRegistry}`,
`platform.item`; features in `features/items`.

## Client cost (2026-12-21)

Pet picks refresh on activation, price updates and the Pets panel. Inventory snapshots still
record pets for the current profile. Active pet values also follow the pet stats directly.
Minion tab rows reuse parsed entries across consecutive snapshots. A changed pattern invalidates
the entries, and the current list of acceptable statuses applies even to reused rows.

Item readers skip unrelated lore, menu titles and IDs using literals from the built-in expressions.
Remote replacements and disabled patterns bypass those checks. Collection matchers are reused
only within one read. See [replay measurements](own-cost.md#results-cloud-machine-4-cores-every-feature-on).

## Item text audit (2026-12-17)

[Game-state tables](game-state.md#additional-item-patterns-2026-12-17) list the sources and
confidence for item readers. Matching runs on plain text after formatting removal.
`ItemPatternAuditTest` runs each key's examples separately. Live recordings are still needed
for the rows marked **no reference**. The Hub playtest includes the menu, tooltip and chat
checks, with an optional Private Island step for minion slots and upgrades.

- Bazaar claims accept compact totals and unit prices such as `4.8M coins bought for 202k each`.
  Refunded items exclude the cancellation text. The Auction House keeps inner search quotes.
- Sack value, fill and contents use the same count. In `60.5k/60.5k` both numbers represent
  the known 60,480 capacity. An explicit count takes precedence. A filtered gemstone icon
  supplies the grade for an `Amount` line.
- Slot labels use the second speed cap when present. Vacuum counts accept one pest or many
  and hide in trade and listing previews. Guide and Bestiary titles take priority over the
  generic arrow-shaped Bazaar title for slot labels.
- Cookie durations accept short and written units. A displayed month counts as 30 days
  for the estimate. Trade coin icons can use the exact lump-sum lore without a coin name.

## Reading items

Hypixel keeps an item's identity in its custom data (`minecraft:custom_data`, the old
`ExtraAttributes`). The platform converts that NBT to plain values and `ItemReader` builds a
`SkyblockItem`: id, uuid, rarity and type (from the last nonblank lore line after skipping
any trailing quick-craft prompt, also when recombobulated),
reforge (`modifier`), stars (`upgrade_level`, older `dungeon_item_level`), Hot Potato Books,
Art of War, enchantments, gems and unlocked gem slots, pet data (`petInfo`, a JSON string) and
every other field as `attributes`. Results are cached per stack, so a slot drawn every frame is
read once.

## Prices (`Prices` service)

Use `worth` or `worthOf` for player-facing values. Use `value` or `valueOf` for market comparisons and loss protection.

| Price | Source | Refresh |
| --- | --- | --- |
| Bazaar instant buy and sell | Hypixel's keyless `api.hypixel.net/v2/skyblock/bazaar` (best summary prices with `quick_status` fallback) | every 5 min, only while on SkyBlock |
| NPC sell price | Hypixel's keyless item list (`npc_sell_price`), already loaded for item icons | daily |
| Lowest BIN | `SkyblockUltimate-Data`, release `prices`, file `lowest_bin.json` | every 10 min, only while on SkyBlock |
| 1-day and 3-day BIN | same release, `averages.json`: median of hourly lowest BINs (`tools/bin-history.mjs`, history kept in `history.json`) | every 30 min |

`Prices.bazaarBook(productId)` returns an optional immutable snapshot with up to 30 buy orders
(highest first) and 30 sell offers (lowest first), weekly volumes and fetch time. The feed calls
these sides `sell_summary` and `buy_summary` respectively. The parser packs the levels alongside
prices and builds records only on lookup. `Prices.bazaarHistory(productId, span)` returns local
instant buy and sell samples oldest first, with NaN for a missing side and no entry for a gap.

`Prices.motesSell` reads `motes_sell_price` from the same cached keyless Hypixel item list.
It returns the Grubber’s base price for one item before personal bonuses, or empty when unknown.

**Lowest BIN (decided by Marc 2026-12-14):** the data repository computes it, so players download
one small file instead of the whole auction list and we depend on no third party. Its workflow
`prices.yml` reads every page of Hypixel's public auction list whenever GitHub starts it (asked for four times an hour), keeps the
lowest BIN per item (per single item for stacks) and replaces the release asset. The file is
display data only and is not signed; a broken file leaves the last good prices in place, with their age.

**Prices of their own** (Marc, 2026-12-28, #1578): a New Year Cake is priced by its year (`NEW_YEAR_CAKE;441`) and a pet with a
skin by that skin (`LION;4@LION_WHITE`). **A pet from level 100 or 200 on is priced by those that reached it**
(`LION;4+100`, `LION;4@LION_WHITE+100`; since 2026-12-30 in every value, before only in the listing price): the plain key is
the price of a level 1 pet, and of 149 pets with both prices on 2026-12-30 133 cost over 10% more trained, half of them 2.75 times as
much. `Prices.copyKey(item)` says what the copy is, always the same for the same item: remember items by it.
`Prices.exactKey` finds the nearest key that has a price, of all lists the pet belongs to the dearest, and falls back to
the ordinary `priceKey`; the tooltip then says "Price for any year", "Price for any level" or shows the skin as
not counted. `value`, tooltips, the auction checks, listing prices, trades, the net worth and the estimate use it. Between level 2 and 99
the price is still one of any level. Things counted by kind (drops, trackers, stored stacks) keep `priceKey`. Both price lists count stacks per piece. Party
hats, potions, tool levels and shiny items could follow.

**One seller's dream is no value** (2026-12-30). When the last ordinary copy sells, the lowest BIN is what somebody dreams of: a Bait
Ring at 300M (usually 460k), Hardened Diamond Boots at 36.7M (200k). `Prices.usualBin` is the lowest BIN, or the usual price of the last day and
three days (the higher median) when the lowest BIN is over twice that; `usualClean` treats the price of a copy without
upgrades the same way against `usualBin`. `value`, `valueOf`, `worth`, the estimate, craft profits and the net worth use them. The row
"Lowest BIN" and the listing price still show the real one, with the averages beside it. Without averages nobody can tell.

**Buying to use.** `Prices.purchaseBin` takes the lower positive, finite offer for the requested key from
`lowestBin` (any copy) and `cleanBin` (bare). Either feed can be newer or the only one available.
It never substitutes another year, rarity or level. A plain pet key allows any level of that rarity.
Kat upgrades stay outside the craft graph.

**Prices of upgraded copies** (Marc, 2026-12-30). The cheapest copy of an item is mostly a bare one. The job also publishes the
cheapest copy with a Recombobulator (`REAPER_ORB+RECOMB`), with five or ten stars (`HYPERION+5STAR`, `+10STAR`) and with both
(`HYPERION+5STAR+RECOMB`), each with at least that much on it. On 2026-12-30, 474 of the 551 items on sale recombobulated cost over
10% more that way: a Reaper Orb 65.7M against 50.8M. `Prices.upgradedKey(item)` picks the key, `ListingPrice` in `features/items` decides
whether to believe it: above 1.25 times the estimate it is one seller's hope and the plain price stays. The listing price, its
question, the auction checks and tooltips use it. The estimate still starts from a clean copy, so nothing counts twice.

**When prices stop:** `.github/workflows/prices-watch.yml` looks twice a day and opens an issue when the published
prices are more than a day old. It closes the issue once they are fresh again.

**When a source fails** (`PriceFeed`, `PriceFaultsTest`). A file that is broken, has no usable price, is older than
ours or has lost more than half of its entries is not taken; after 24 hours of that an older or smaller one is, since
ours is no better by then. Single prices that are zero, negative, no number or above 10 trillion coins are left out.
Averages may be empty: after a long break of the job there is nothing to average. Retries come after 5 minutes,
doubling up to 30, or when a `Retry-After` says (an hour at most). An unchanged file answers with 304 (ETag). A Bazaar that
Hypixel has not rebuilt for 15 minutes (`lastUpdated`) shows that age instead of the download's.
Ages are measured by the server's clock (its `Date` header), so they are right on a PC whose clock is hours off.
The item list (`ItemCatalogService`) follows the same rules with its own numbers: one that lost more than half of its items is
not taken until ours is three days old, and an NPC or Motes price above 10 trillion is left out.
What the files must look like: `updated` in epoch milliseconds and never going back, `prices` (and `listings`) as objects,
`day` and `three_days` as objects even when empty, below 8 MB each.

Everything is cached on disk (`.minecraft/skyblockultimate/prices/`), so prices show right after
joining. `/sbu status` shows when each source last updated and, from one hour on, how old the lowest BINs are.
`Prices.lowestBinUpdated()` is when the price job read the Auction House (`updated` in the file), not when
the game downloaded it. A Cloudflare timer starts the job every 15 minutes (#1277); without it GitHub does so only a few times a day. From one hour on, tooltips
(Shift) and the auction price check say `Auction prices 5h old`.

**Averages are medians.** For each hour it ran in, the job keeps one lowest BIN per item; the 1-day and 3-day
figures are the median of those. Runs can come hours apart (they did until 2027-01-01), so each value counts for the hours until the next run,
6 at most; an average needs 3 values over 12 hours, or 6 over 36 (#1277, live since 2026-12-24). A mean, as other mods show,
moves a lot with one snipe or one manipulated listing; a median barely does. The tooltip shows them
on the lowest BIN line: `Lowest BIN: 950M · usual 1d 940M · 3d 925M` (`Prices.averageBin(key, days)`).

**Price keys** (`Prices.priceKey`, shared with the data repository's script): the SkyBlock id;
enchanted books with one enchantment `ENCHANTMENT_<NAME>_<LEVEL>` (also the Bazaar product id);
pets `<TYPE>;<tier index>` (COMMON 0 to MYTHIC 5); runes `<NAME>_RUNE;<level>`; potions
`POTION_<NAME>;<level>`; attribute shards `SHARD_<NAME>`, read from the item's name because its data does not say
which shard it is. `Prices.idForName` also finds shards and single books, which Hypixel's item list does not hold, as
long as the Bazaar trades them (`ProductNames`). About a hundred names belong to several items (Cactus is the crop and a
builder's block): the one the Bazaar trades wins, then an id without `BUILDER_`, then one an NPC buys (#1454). A list of sack items
would change none of them (checked against all 111 on 2026-12-24). `catalogVersion()` moves on when the Bazaar has loaded. Looting books are the products
`ENCHANTMENT_LOOTING_NEW_<LEVEL>`: Hypixel can still list the old ones, without orders. `Prices.value(item)` is the Bazaar sell price, else lowest BIN, else NPC.
Pet leveling asks for `<TYPE>;<tier>+100` and `<TYPE>;<tier>+200` (NEU convention) and shows no profit until the data repository publishes those keys in its prices release ([data PR 4](https://github.com/Maltenn/SkyblockUltimate-Data/pull/4), waiting for Marc). They hold the cheapest pet that is at least that level; pets with a Tier Boost are left out.

## Item values (prices.valuation)

Search settings for **Ironman** or open Items > Item values. **Automatic** (`auto`) uses NPC
sell prices on Ironman, Stranded and Bingo, and market prices elsewhere. It remembers the last
mode across a transfer until the sidebar returns or the profile ID changes, and while you visit
someone, whose sidebar says nothing about your own profile. **Market** (`market`)
and **NPC only** (`npc`) override profile detection. Explicit feature choices such as instant sell,
sell order, NPC and experiment buy prices still win.

The preference covers pickups, rare drops, Ghosts, Slayer drops and RNG, sack messages, contents
and pins, storage previews, item and menu values, experiment rewards, Croesus lore estimates and
visitor rewards including Brass exchange proceeds. Farming income, Crop Fever, pest profit and
minion coins per hour follow it while their own price setting is `auto` (the default). So do Gemstone
profit, the Wood tracker with Tree gifts, the Hunting Box and the Shard tracker. Fishing and treasure catches
and corpse, Nucleus and excavation loot have no price setting and always follow it. Neither has the trophy fish
advice: with NPC prices it never says to sell a fish on the Auction House. NPC values use the sell price times quantity
without upgrade parts. Missing prices show as unknown or are omitted from totals. Recorded drops
retain their value at the time of pickup. Changing the setting does not rewrite tracker history.

Loss protection, use, quick craft and salvage checks keep market prices so a valuable item without
an NPC quote stays protected. Auctions, Bazaar, trades, resale comparisons, named price lines,
visitor requests and upgrade or purchase costs keep their own prices.

### Before or after fees

Whatever decides (best, skip, worth it, buy or craft, payback) counts after tax and fees; a running tracker counts loot at its price.

**Totals.** `~` before a total means loot without an NPC price is missing from it (excavation writes `+?`
after it, shards `+`). `?` means nothing in it has a price. Amounts booked before a profile switch stay in
the total as they were. Gems, wood and shards are stored as counts, so their session follows the new prices.

**Costs** nobody can pay at the market are left out where only NPC prices count: corpse keys, Nucleus keys
and robot parts, and Suspicious Scrap, with Fossil Essence that is worth a share of it. Fishing never counts bait.

## Tooltips and slot overlays

`Tooltips.rewriteLore(owner, rewriter)` runs on the client thread during drawing. Return an
optional `LoreEdit` over the half-open range `[from, to)` of `item.lore()`. Use `LoreLine.of`
for coloured spans and `LoreLine.original(i)` to keep server styling. Keep callbacks fast.
The first registration wins overlaps. Invalid edits and edits over 80 lines are skipped.
The platform requires a consecutive plain-text match for the full lore after the title before
applying edits in reverse order. Replacement lines stay in the body above the footer tray.

`Tooltips.addPrice(owner, item -> Optional<PriceCard>)` supplies the one price in the card's foot and its
Shift rows; a feature with a price of its own uses this, not a line. `TooltipLine.asDetail()` marks a
line that the card shows only with Shift. On an item with an estimated value Shift lists names and
amounts only, and Ctrl with it adds the other lines. The card's look is design-language.md 9.6; the lore roles come
from `LoreLayout` and the `items.*` patterns in the catalogue.

`Tooltips.add(owner, item -> lines)` appends lines under SkyBlock item tooltips.
`SlotOverlays.add(owner, (item, menu) -> decoration)` (and `addIcons(owner, (name, lore, menu) -> ...)`
for menu icons that are not SkyBlock items, such as skills and collections) puts a short text (bottom right, or top left
on stacks) or a colour tint on slots of container screens; answers are cached per item and menu
and refreshed once a second. A provider that throws is reported against its feature and skipped.

`SlotOverlays.addMovingBar(owner, item -> bar)` is for a bar that moves with time: asked every frame,
uncached, and it wins over `addBar`. Keep it registered only while something moves.
`SlotOverlays.refreshMarks()` asks the `add` providers again in the next frame; call it when a shown
text changes, not every tick.

Experimental `SlotOverlays.addMenuPictures` draws an earlier content of a menu slot in place of its
picture. The real stack, its tooltip and clicks never change. If the slot hook is missing, the
feature's tints and letters still show.

`SlotOverlays.addPlayerSlotTints` draws over player slots after their mark, so the mark stays visible.

`SlotOverlays.addBackground(owner, (item, surface) -> background)` draws under the item independently
of text and bars, caching the first answer per stack snapshot and surface for up to 20 ticks.

### Harp lane numbers

`items.harp` uses seven fixed slot guides in a 54-slot Harp song. Numbers stay on
buttons 37 through 43 even when stacks change or disappear. The Melody chooser,
falling notes and player inventory get no numbers. No input, restart or timing aid.
Optional `items.harp.quiet` hides tips on wool and quartz blocks in the seven
play columns and coloured terracotta on the button row. Other items keep their tips.
**UNVERIFIED** live layout and materials. The Hymn to the Joy recording confirms
the title and size only. Check the optional Harp step in The Park.

## Features (`features/items`)

| Feature | Shows | Settings (`items.*`) |
| --- | --- | --- |
| [Item details](#item-details-itemsdetails) | Age, compact drill parts, Midas bonus, pet candy and egg progress | `details.*` |
| [Hide duplicate enchants](#hide-duplicate-enchants) | Keep the lore copy when both name and level match | `enchant_duplicates.enabled` |
| [Enchantment lore](#enchantment-lore-345) | Level colours, compact lines, stacking progress and Shift upgrade cost | `enchant_lore.*` |
| [Changed-line marks](#changed-line-marks) | On Shift: a small star after rewritten lines, and the features that did it | `modified_mark.*` |
| `items.wiki` | F4 on a hovered item, `/sbu wiki` for the held item or `/sbu wiki <name>` | `wiki.destination`, `.custom_page`, `.custom_search`, `.open`, `.menus` |
| [Bazaar market panel](#bazaar-market-panel-itemsbazaar_graph) | Product prices, download age and refresh, history, depth, weekly volume and a Shift summary | `bazaar_graph.*` |
| [`items.bazaar_key`](#bazaar-key-itemsbazaar_key) | F8 over an item opens its Bazaar page, or searches the auctions | `bazaar_key.auction` |
| [`items.sack_guard`](#sack-of-sacks-guard-itemssack_guard) | Asks for a second left click before a sack leaves the Sack of Sacks (off by default) | (one switch) |
| [`items.sack_key`](#sack-key-itemssack_key) | F7 over an item, or with it in hand, takes it from your sacks | `sack_key.amount`, `.hint` |
| [`items.supercraft_loss`](#supercraft-loss-guard-itemssupercraft_loss) | Asks for a second click when the materials sell for far more than the result | `supercraft_loss.min_loss`, `.min_percent`, `.allow` |
| [`items.compact_recipe`](#compact-recipe-key-itemscompact_recipe) | A key over a material opens the recipe of its enchanted or compact form | (key in Controls) |
| `items.price_history` | Hover shortcut (bind in Controls), `/sbu history` or `/sbu history <name>` | `price_history.open` |
| `items.price_tooltips` | Bazaar buy/sell, lowest BIN, NPC, per item and per stack; also on the drops of the Experimentation Table's RNG meter, which have no id and are priced by their name (a pet only when its rarity shows) | `price_tooltips.bazaar`, `.lowest_bin`, `.npc`, `.stack` |
| `items.ah_undercut` | Stack price, typical BIN, estimated proceeds, Tab in the sign, what you keep of a typed price and `/sbu fee` | `ah_undercut.panel`, `.sign`, `.undercut`, `.outlier_percent`, `.fees` |
| `items.sell_method` | Best net sale for the hovered stack or carried Bazaar product | `sell_method.tooltip`, `.panel`, `.tax_percent`, `.min_gain_percent`, `.npc_only` |
| [`items.bulk_sell`](#sell-everything-check-itemsbulk_sell) | On Sell Inventory Now and Sell Sacks Now: the gain as sell offers or at an NPC, the worst price, and a second click before a bad sale | `bulk_sell.tooltip`, `.ask`, `.min_loss`, `.min_gain_percent`, `.keep` |
| [`items.book_route`](#cheaper-enchanted-books-itemsbook_route) | Lower books and an Anvil for less than the book itself, and held books that sell better combined | `book_route.panel`, `.tooltip`, `.min_percent`, `.min_coins` |
| `items.george` | George's price against net auction proceeds for pets | `george.tooltip`, `.panel`, `.rows`, `.min_gain_percent`, `.show_unknown`, `.extras`, `.levelled` |
| `items.pet_leveling` | Leveling profit 1 → 100 (and 100 → 200 for dragons) after AH fees, coins per XP, XP left, Pets menu ranking and picks, maxed line | `pet_leveling.tooltip`, `.panel`, `.picks`, `.rows`, `.maxed_chat`, `.maxed_title`, `.levels`, `.levels_from` |
| [Fann pet training](#fann-pet-training) | Training offer and comparison beside an open slot | `items.pet_leveling.fann` and `items.pet_leveling.fann_compare` (both on) |
| `items.bazaar_quantity` | Affordable instant buys and buy orders, with Tab presets | `bazaar_quantity.panel`, `.sign`, `.presets`, `.reserve_k`, `.budget_k`, `.margin_percent`, `.order_price` |
| `items.pet_xp` | Level progress, XP to next and max, active pet rate and ETA, overflow at cap with the level it would be (**Level 137 without the limit**, each level at the cost of the last one, as a Golden Dragon goes on) | `pet_xp.enabled` (on), `.shift_only` (off), `.show_overflow` (on) |
| `items.dungeon_quality` | Drop quality out of 50 and floor tier on dungeon items, quality on slots (stars keep their slot). No values | `dungeon_quality.tooltip`, `.tier`, `.slot`, `.slot_min`, `.sought` |
| `items.dungeon_salvage` | Safe-to-salvage and keep marks on dungeon drops in Salvage, Ophelia and Booster Cookie, a guard on keepers (off by default), value `dungeon_salvage.blocked` | `dungeon_salvage.marks`, `.tooltip`, `.guard`, `.safe_value`, `.keep_quality`, `.keep_starred`, `.keep_shiny` |
| `items.rarity_background` | Rarity behind the item, purely visual with no values, triggers or HUD widget | `rarity_background.enabled`, `.shape`, `.opacity`, `.min_rarity`, `.colors`, `.menus`, `.inventory`, `.hotbar`, `.pets`, `.recomb_mark`, `.over_menu_look` |
| `items.fuel_bar` | Drill fuel and Pickonimbus uses on the vanilla durability bar, with low percentages in container slots | `fuel_bar.drills`, `fuel_bar.pickonimbus`, `fuel_bar.warn_percent` |
| `items.slot_text` | Pet level (small, none on a maxed pet), dungeon stars (master stars in red), book level, minion tier, potion level, New Year Cake year, rune level; in menus: skill level in Your Skills (gold from 50), collection tier in a collection category, sack fill percent (green when full), Master Stars and Skulls, Kuudra keys, dungeon potions, Rancher's Boots speed, evolving bonuses, Prehistoric Egg distance, Larva Hook harvests, vacuum pests, SkyBlock level, Bestiary and Garden tiers, Stats Tuning, guide marks, Community Shop upgrades, dungeon class and Catacombs levels, Bazaar book levels, Garden chips, essence shop perks and essence owned, pets in Choose Pet, Bingo goal ranks; also dungeon head floors and edition numbers; top left: a short book name and a Hunting Toolkit mark | `slot_text.<kind>` |
| [`items.upgrade_audit`](#missing-upgrades-itemsupgrade_audit) | On Shift: the next upgrades for gear, most gain per coin first with today's cost and what the purse covers. **Gear upgrades** beside the inventory: the same for all worn gear at once | `upgrade_audit.enchants`, `.panel` (on) |
| [`items.damage`](#more-damage-itemsdamage) | `/sbu damage`: everything that raises your damage as a whole on one page, most for the coins first, and the same for staying alive | `damage.style`, `.target` |
| `items.reforge` | Ranked reforges, requirements, spending and stone warnings | [Settings](#reforge-advice-631-itemsreforge) |
| `items.protection` | Warns before an NPC sale far under the worth, and before anything happens to a locked item. Salvage and trades only when turned on. Repeat within 3 seconds to confirm. Use `/sbu protect` to lock the held item. | `protection.min_value`, `.min_rarity`, `.drop`, `.sell`, `.salvage`, `.trade`, `.sell_ratio`, `.sell_min_loss`, `.locked` |
| `items.quick_craft` | Off by default. Quotes risky quick crafts and asks for a second click within 3 seconds. Those results are darkened. | `quick_craft.dim`, `.min_value`, `.unknown`, `.min_rarity`, `.allow` |
| `items.protect_use` | Off by default. Asks for a second right-click before using a valuable consumable. | `protect_use.min_value`, `.unknown`, `.min_rarity`, `.evolving`, `.allow`, `.protect`, `.tooltip` |
| `items.bazaar_orders` | In the Bazaar order list, green for filled, red for outbid or undercut, tooltip with the best competing price. Reads abbreviated counts and orders without a fill line. | feature switch |
| `items.value` | Lowest BIN plus stars and prestige, enchants, gems, potato books, Art of War, recombination, reforge stone, Necron and power scrolls, modifier books and consumables, drill and rod parts, Etherwarp, tuners and enrichment. Shift lists groups, missing prices and separate cosmetics. Pets excluded. | `items.value.stars`, `breakdown`, `cosmetics` (on), `breakdown_rows` (3) |
| `items.essence` | Next star, remaining cost, balances, lore prices and a panel beside essence shops | See below |
| [`items.trade_value`](#trade-value-351) | Both trade offers, net, price warnings and change alerts | On by default, see below |
| `items.menu_value` | Panel beside storage menus (chests, backpacks, Ender Chest and storage pages, sacks, vault, minions, Accessory Bag, wardrobe, pets): total value, then the most valuable entries with icon, merged count and value, then "+N more". It steps aside where Accessories, Wardrobe overview or Minion storage show a card (`every_menu` keeps it, off in every preset: elsewhere the icons are not the player's). Sacks count the lore's `Stored:` amount | `menu_value.rows` (5), `.min_total`, `.every_menu` |
| [`items.compare`](#item-comparison-itemscompare) | Hold V over gear: what it changes against the worn piece, the hotbar weapon or tool, or a pinned item | `compare.price`, the key in Controls |
| [`items.wardrobe`](#wardrobe-overview-itemswardrobe) | Armor and equipment overview, hover comparison, armor page buttons and worn check | `panel`, `panel_rows`, `hide_empty`, `hide_locked`, `favourites_first`, `hover`, `model`, `stats`, `values`, `page_buttons`, `worn_check` |
| [`items.loadouts`](#wardrobe-and-loadouts-337) | The Loadouts menu: numbers, last equipped mark, list of every page, and the small card for armor set and loadout | `numbers`, `highlight_equipped`, `panel`, `panel_rows`, `favourites.loadouts` |
| `items.search` | Search box above every menu, or left of it level with the title when a six-row menu leaves no room above (Ctrl+F or click; right-click clears): slots that do not match fade out, matches get a blue outline, the box shows the match count. Words match name, lore, id and reforge; initials of three letters or more stand for a name (`aotv`, `hpb`); a number is the level of the word before it (`sharpness 7` or `sharp vii` finds Sharpness VII only); `-word` excludes; `>1m`, `<=500k` filter by stack value. The query stays across menus and clears `keep_seconds` (10) after the last menu closed | `search.keep_seconds` |
| `items.storage_preview` | Hover a backpack or Ender Chest page in Storage for its last contents, age, free slots and base value | `storage_preview.require_shift`, `storage_preview.value`, `storage_preview.stale_hours` |
| [`items.storage`](#storage-search-946) | Search every remembered Backpack, Ender Chest and Rift Storage page beside the storage menus, or everything you own with `/sbu storage`, and a button for each page | `storage.panel`, `storage.buttons`, `storage.rows` |
| [`items.clean_out`](#clean-out-itemsclean_out) | `/sbu clean`: what you own by value, and what to sell, donate, salvage or keep | `clean_out.min_value` |
| [`items.kits`](#kits-itemskits) | Save what you carry as a named kit; later see what is missing and where it lies | `kits.panel` |
| `items.sack_contents` | Remember amounts and capacity per profile, preview sacks, filter the HUD and complete `/gfs` | `sack_contents.price`, `rows`, `sort`, `filter`, `near_full_percent`, `stale_hours`, `hover`, `require_shift`, `panel`, `tooltip`, `gfs`, `full_alert`, `full_sound` |

Reference readers cover the Cookie Buff tab widget lines, the `Cost` /
`N Bits` lore in the Bits shop, and Bazaar order items (`BUY <item>` / `SELL <item>`, lore
`Filled: 32/64`, `Price per unit: 5.1 coins`). Order items only get a status if they carry the
product's SkyBlock id.

## Changed-line marks

`items.modified_mark` is on by default and speaks only while Shift is held. A muted `*` then follows
new wording in the edited range. Blank lines and untouched originals stay unmarked, even when moved. Turn on
`recoloured` to include replacement lines whose words match a line in that range.
Classic tooltips also mark appended lines. Styled tooltips separate them in the tray.

The last tray row names up to three features in display order,
then shows how many more contributed. Hold Ctrl too when an estimated price breakdown
hides the tray. Turn off `added` to omit features that only appended lines, or
`note` to hide the whole row. Both settings default to on.

## Item details (`items.details`)

On by default. Each setting below uses the `items.details.` prefix.

- `obtained` defaults to `shift`, in the styled card and in Classic: detail lines wait for Shift in both.
  Choose `always` for both or `off` to hide it. Epoch milliseconds use the system zone.
  Legacy AM/PM dates are month first and 24-hour dates day first. Both retain the written date.
  Age uses calendar units. Dates before 2019 or beyond tomorrow are hidden.
- `drill` keeps the tank capacity, cooldown, engine stats and requirements together.
  Missing parts share one line. Hold Shift for the full original paragraphs.
- `midas` splits the winning bid and added coins, at the foot if no paid line appears.
  A matching total unlocks the remaining amount or “Full bonus”. Skysoft's Greed lore
  gives 50M for swords and 100M for staffs, rising to 250M and 500M for starred versions.
- `pet_candy` restores a missing positive count above MAX LEVEL, including level 200 pets.
- `egg` shows blocks walked and the next chance from the egg's own lore. Exact thresholds
  count as passed. Without steps only the count appears. Without a count nothing is added.

The four toggles default on. Held-item values are in [customization](customization.md).
No history, alerts or triggers. Slot labels and changed-line marks remain independent.

### Not verified yet

Needs recording. Run the optional **Item details** playtest. Recordings omit custom data,
so also compare the stack fields directly. Check the paid wording and sum, the key
`additional_coins`, which maxed pets hide candy, current egg thresholds and whether
`blocks_walked` exists before step one. The time zone of legacy text dates is unknown.

## Item comparison (`items.compare`)

On by default. Hold **V** over gear in any menu (**Compare hovered item** in Minecraft's Controls) and the
tooltip says what the item changes, instead of what it is. Name, rarity line and what the menu wrote below
(price, seller) stay. It sends nothing.

| Hovered | Compared with |
| --- | --- |
| Helmet, chestplate, leggings, boots | the worn piece |
| Necklace, cloak, belt, gloves or bracelet | the worn piece; look into the Equipment menu once |
| Weapon or tool | the one in the hotbar for the same job, then the one in the hand, then the rarest. A sword may take the place of any sword; other tools only of one for the same job |
| Anything, after **Shift** together with V over another item of its kind | that pinned item. The same press on it takes the pin away; ten minutes without a use as well |
| Pets and accessories | only a pinned one |

- **Stats:** `Health: 350 +15 (+395)` is the new value, the change, and in brackets the change in dungeons, as
  the game's lore writes them. In a dungeon the dungeon numbers come first and stand alone. Stars have a line.
- **Enchantments** gained and lost, ultimate first, then by what they are worth. Levels that rise or fall say the old one.
- **Bonus** and **ability** lines name what is lost and gained, for worn armor with the pieces of the set.
- **Overall** is one sum such as `+6.7% damage, +3.9% defense` ([how](research/upgrade-value.md)). It stays away when it
  could mislead: another job, two different weapons, an enchantment the tables do not know, a tool's fortune for
  one crop or block, equipment seen without its enchantments, inside a dungeon. For another armor piece or tool it
  reads **Without bonuses**, because no table weighs set bonuses and passive text.
  After a look at `/equipment`, both sums skip gains above your caps and losses that only use up the excess.
  At 115 Crit Chance, losing 20 costs just 5. One gray line names the limits that mattered, even if the
  whole sum disappears. The stat rows still show the full differences. With no fresh reading every point counts.
  A pinned piece must be the one worn or held for caps to apply.
- **Price** (`items.compare.price`): the auction's own price, else what copies like it cost, against the same for yours.
  Not shown on Ironman. A difference below 2% is "about the same".

The comparison is worked out once per hovered item and again only after a change of worn gear, inventory, island,
prices or the stats reading (including when it expires). Code: `ItemCompare` picks the other item, `GearFacts` reads the lore, `GearDiff` writes the lines,
`UpgradeWorth.changes` makes the sum, and the experimental `Tooltips.compare` puts it into the tooltip.

Limits: percentages use the totals of a finished player. Passive text without a header and the damage of abilities are
not compared. Not checked live yet (playtest step **Item comparison**).

## Armour colours (`items.armor_color`)

On by default across SkyBlock. A single line above the last rarity shows a colour square,
the kind of colour and its six-digit hex. Without a rarity it goes at the end of the lore.
Hold Shift on an unusual or dyed piece to see the original hex when known.

- `unusual` defaults on. Glitched, Crystal, Fairy, Spook and Exotic colours get a gold label.
  With this off they follow the ordinary colour setting and read “Color”.
- `hex` defaults to `shift`. Choose `always` or `off` for ordinary, dyed and unknown colours.
  An explicit dye takes priority. Missing defaults never count as exotic.

The original comes from Hypixel's daily item list. Normal cycling colours are allowed.
Wither glitches use another set's default for the same slot. Black requires an acquisition
date on or after 20 November 2020 UTC to count as glitched. This is a hover-only comparison
with no values, triggers, alerts, history or price estimate.

The line says more only when that is new: on Seymour's pieces the nearest named color with its distance, and on a
Crystal, Fairy or Spook color "you have none", once every storage page there is was opened.

### The list (`/sbu colors`, #1720)

A page to look things up; no card and no alert. Three tabs:

- **Rare:** the player's pieces by kind (Glitched, Crystal, Fairy, Spook, Exotic), each drawn in its own color, with the
  hex, the place and the nearest named color. Pieces with a dye on them are left out.
- **Seymour:** Velvet Top Hats, Cashmere Jackets, Satin Trousers and Oxford Shoes, the closest to a named color first.
  Two pieces of one kind with the very same hex are "Duplicate". The details list the player's other pieces in a like color.
- **To collect:** all 16 Crystal, 24 Fairy and 25 Spook colors from dark to light, owned or missing. The three armors
  themselves do not count, because these colors are normal on them. Exotic and Seymour colors have no end, so they have no
  such list.

**Distance** is CIEDE2000, worked out in `ColorDistance` and tested against the reference pairs of Sharma, Wu and Dalal.
Under 1 two pieces look the same, up to 6 is close, from 12 on it is another color and none is named. The plain difference
of two hexes misleads: the eye sees less of a step in blue or in bright green than in gray.

**Named colors** are the six full ones ("True red"), all dyes (`dye_colors.tsv`, NotEnoughUpdates-REPO, MIT, written by
`tools/dyes/build_dyes.py`) and the usual color of all leather armor in Hypixel's item list. The Crystal, Fairy and Spook
hexes are those of `ColorTables` (Skyblocker, LGPL-3.0-or-later). NotEnoughUpdates-REPO has no such list to compare with.

**What it knows** is what the player opened: inventory, worn armor, storage pages, wardrobe and island chests. Only the
item itself has its color, so the memory keeps it now: storage pages did already, the wardrobe and island chests note it
from the next time they are opened (`PieceColor`: the hex, whether a dye made it, and whether black Wither armor is new
enough to be Glitched). Saves from before still load, without colors. The Museum shows no colors to us and is not in the list.
No prices: what an exotic color sells for is in none of our price data.

### Not verified yet

Recordings omit stack components. Check live which pieces send a colour, whether dyed items
send `dye_item` and the new or previous colour, and how animated dyes update. Check for
normal event colours missing from the lists and a duplicate vanilla colour line with
advanced tooltips enabled. For the list: whether pieces in the wardrobe and in chests carry their own color.

## Hide duplicate enchants

On by default for real SkyBlock items, including enchanted books. A vanilla Efficiency V
disappears when the visible lore lists Efficiency 5, even beside other enchantments.
Silk Touch matches Silk Touch I because Minecraft supplies level 1 even when it omits the numeral.
A different level, a translated name that differs from the lore, or a mention in a sentence
leaves the vanilla line alone. Works with enchantment layout on or off.

The experimental `Tooltips.filterEnchantments` rule receives displayed lore and localized
vanilla names with numeric levels. The Fabric callback checks for the actual styled lore
before removing any vanilla component above it. Lore edits and menu inserts still count from
the first server line. Check Duplicate enchants in `/sbu status` if the callback is unavailable.

## Enchantment lore (#345)

On every SkyBlock island, hover gear or an enchanted book. The reader checks plain names
against custom-data enchant IDs, including the ultimate prefix. A legacy name can claim a
single unused ID at the same level. Ambiguous names stay blue. A blank line must end the
block within 60 lines. Custom data determines grades even when the displayed numeral differs.

Ultimate enchants are bold purple, maximum gold, above table green, table level blue and
underleveled grey. Items other players `/show` in chat get the same lore on hover, read from their words alone
(no custom data there; not checked live). Unknown grades stay blue. Caps come from the books' own text. A higher Bazaar
book raises a cap, and a new ID can get a cap from the Bazaar alone. Efficiency starts with
a cap of X on pickaxes, drills, gauntlets and shovels and V elsewhere.

Stacking progress uses [our milestones](game/items-gear.md#enchantments) and the shown
count or a single matching numeric attribute. If the count has passed the expected target,
we show the first unmet milestone with the next displayed level. For example, Compact VII
at 152,004 shows 152k / 500k to VIII. Confirm this discrepancy live.

### Settings

Under `items.enchant_lore`, `colors` and `bold_max` default on. With colours off, only
ultimates stand out. The default `layout` is `compact` with up to 34 characters and
`per_line` of 3 (1–4). A longer name stays intact. Choose `list` for individual lines or
`game` to preserve grouping, order and descriptions and only recolour. The latter makes
no edit with colours off. Set `descriptions` to `books` (default), `always` or `never`.
`sort` accepts `best_first` (default), `game` or `a_z`. Both sorted modes put ultimates first.
`stacking_progress` and `upgrade_cost` default on.

Hold Shift for one estimate using one maximum-level Bazaar book per below-cap normal
enchant, instant buy first and instant sell as fallback. Missing prices give `?`. The
estimate excludes ultimate and stacking enchants, anvil costs and missing enchants. On a profile without a market it only says how many are left.
On gear the line is left out while [Missing upgrades](#missing-upgrades-itemsupgrade_audit) lists the enchantments on the same
Shift (`upgrade_audit.enchants`): it names every next level with its price. Books keep the line, and the values below stay.

### Values

Player rules can read these on held-item changes. All clear when the hand is empty.

| Value | Meaning |
| --- | --- |
| `items.held_ultimate` | Shown name and numeral, or title-cased ID without lore. Absent without an ultimate |
| `items.held_enchants_max` | Count graded maximum |
| `items.held_enchants_below_max` | Below-cap normal enchants with known caps |
| `items.held_enchant_cost_to_max` | Whole coins, absent if any required price or cap is unknown, or without a market |

### Not verified yet

Run `/sbu record`, hover your best weapon, armour, a drill or pickaxe, a farming tool
and two enchanted books in your inventory, then run `/sbu record stop`. Capture packed
gear and gear with individual descriptions, an ultimate, a stacking count, Efficiency VI+
on a pickaxe or drill, single- and multi-enchant books and a displayed name that differs
from its ID. Compare the SkyBlock numeral settings and check the rewritten lines in the
theme in game.

Outside this feature are `/show` chat hovers, book slot abbreviations and ultimate markers,
hiding vanilla enchant lines, custom grade colours, Bazaar menu icons and Experimentation Table helpers.
Enchantments the item has no level of are in [Missing upgrades](#missing-upgrades-itemsupgrade_audit).

## Missing upgrades (`items.upgrade_audit`)

Hold Shift on gear: what it can take next, **the most gain per coin first** (Marc, 2026-12-30, #1649), each with what it does for
the job of the piece (`5 Fuming Potato Books · +3.7% damage · 7.6M`). How a gain is worked out, and what experienced players say:
[upgrade-value.md](research/upgrade-value.md). On weapons and armor for fighting only damage and defense count. What does nothing for the job, or less than 0.01% for 1M coins, is left out and only counted
(`4 of little use left out`). What nobody can judge (accessories, a piece without stats) follows by price. The sum is in the title (`+` when a part has no price, is
your choice, or several fit) and how far the purse goes down the list (`purse: first 3 of 9`). Five rows, then
`+N more` with their sum. A part without a price says `no price` and is never counted as free.

- **From the table**: enchantments the Enchantment Table still gives, missing or below its top level. They cost
  experience only, so they come first and have no price.
- **Next level** of every enchantment on the item. The price is the cheapest of four ways: the book of that level, lower
  books combined (`4 V books`), one more book of the level the item has (`1 IV book`), or the item that gives the last
  level (`Critical VII (Pointy Eye)`, Turbo Gourds for Turbo crops). Books only combine where a source says so
  (`EnchantTable`), and only offers count: a buy order nobody answers is no price. Enchantments that grow by use
  (Champion, Compact and so on) are left out.
- **Missing enchantments** from books, with what the first level costs. Those that conflict with one on the item are left
  out, of several that exclude each other it names the one with the most gain per coin (`Execute or Prosecute` where none can be judged), and an ultimate is
  `your choice`. One For All has none missing. A book that one job needs (`data/items/enchant_jobs.tsv`: Pesterminator,
  Green Thumb, Ice Cold, Forest Pledge) is only missing on a piece of that job, as the reforge advice reads it; a level
  the player put on still gets its next one. The table gives Looting V to tools as well, but a bought level is named on
  swords, bows and gauntlets only. A farming tool lacks the Turbo book of its own crop: where the id does not say the
  crop, the row has no price and no part to buy.
- Recombobulator, unless Hypixel's item list says it never takes one, the piece is Very Special, or it is an accessory
  that gains no Accessory Power from it (Mythic and Special ones); a reforge when it has none and its lore says
  `This item can be reforged!`, at the blacksmith's 500 coins a roll (which one is the reforge advice's part); Hot
  Potato Books, then Fuming ones, never the other way; Farming for Dummies, Bookworm, Wet Book, Polarvoid Book, Wood
  Singularity, Mana Disintegrator and Silex on the tools that take them; an Enrichment on Legendary and Mythic
  accessories.
- Stars from Hypixel's item list: a dungeon item's first three, then the last two; elsewhere the next one, then the
  rest. An item that Malik has to make a dungeon item first gets none: those are the items with a
  `dungeon_item_conversion_cost` in the list (`ItemUpgrades.dungeonConvertible`), not those with a Catacombs level. Open gem slots with the Fine gem that
  does most for the job, locked ones at what opening them takes, and the next quality of each gem in the piece (`2 Flawless Jasper`).
- **A reforge stone** (`Ancient reforge (Precursor Gear)`) when the reforge advice is sure that it is better, with its fee.
- Four Transmission Tuners on an Aspect of the End or Void, Divan Powder Coating on a drill. What teleports is judged by range and mana alone.
- A drill gets at most one engine and one stat module, ranked by the change from what is installed. An empty fuel tank slot
  is your choice. For a cheaper Forge step, hover to see the ingredients and click once to add or remove the whole purchase.
  A loose previous part in your inventory counts toward the recipe. A mounted one stays on the drill. The HotM tier is shown
  even when buying the finished part. Sunny Side uses four times the fuel.
- An empty rod line slot gets one pick from Speedy, Titan and Trophy. The fishing cap planner can also use Speedy Line.
  Hooks, sinkers and installed lines stay as you chose them. See [tool parts](research/upgrade-value.md#tool-parts).
- **Last**, one line outside the sum: what nobody can judge from 20M on. Master stars are only named once begun.

**Stats with a cap** (#1728): what goes past a cap is no gain and drops out of the list, such as Wet Books at 300 Fishing Speed. One line names the cap
(`Fishing Speed counts to 200`), which is that of the island where you last fished. The numbers come from `/equipment`; until it was open, a fishing piece says
`Open /equipment to count the stat caps` and everything counts. [Which stats and how](research/upgrade-value.md#how-it-is-worked-out).

On Ironman, Stranded and Bingo there are no market prices and no ways to compare, only the parts. Switch the
enchantments off with `upgrade_audit.enchants`. Without a market the largest gain comes first.

**Gear upgrades**, a small button beside the player's own inventory, opens the same steps for the worn armor, the
equipment and the weapon or tool in the hand (else the first weapon of the hotbar) as one list, the most gain per coin first, with the
piece named and one purse line for all. Pieces below Rare are left out, and so is everything under **Last** and what is
your choice. Hovering a row shows what to buy, a click puts it on the [shopping list](#shopping-list-itemsshopping_list) or takes it
off again, and two pieces that need the same part add up. After a restart the rows find their parts on the shopping list
again, so the first click still takes one off. It sends nothing. Without a market the value is the mob that drops the
part, as far as the bundled list knows. Equipment is known once `/equipment` was open or a piece was put on with it in
the inventory: its upgrades and its own stats, which say its job, are kept with the profile (`WornFacts`); the hint to open it stands only while a slot is unread. The button is not there when nothing is left to
do; switch it off with `upgrade_audit.panel`. The list is worked out when the inventory opens, never while playing.

Which enchantment goes on what, its top level, its conflicts and where it comes from are in `data/items/enchants.tsv`,
read from the text of the game's own books in NotEnoughUpdates-REPO (MIT); rebuild it with
`tools/recipes/build_enchants.py`. The top levels there also raise the caps of Enchantment lore. Not checked live: the
data can lag behind a patch, and Overclocker 3000 is left out because it depends on the tool's level.

**Buying a finished copy instead (looked at for #1714, not built).** The data cannot say it honestly. The lowest BIN file has a price for
"recombobulated" and "with stars", but not how many are listed, nor which books are on it: on 2026-12-31 in 140 of 175 items with both, that price was the
same single listing (Hyperion: recombobulated, five stars and both, all 531M). Averages and counts exist for bare copies only. It needs the data
repository to count listings per upgrade and to say which dear books they carry.

## Fishing caps (`items.fishing_caps`)

Hold your rod, open `/equipment`, then run `/sbu fishing`. The island button starts at the last place you fished
(the current island until then). Changing it here lasts for this page only. The top shows Fishing Speed against
that island's limit and Sea Creature Chance against 100%. Both numbers are **as your stats menu showed it**.
Whether bait, weather and hotspots were included is untested. Switching islands changes the target only.

The page uses the actual totals in `StatReading` from Stats & Equipment or Your Stats Breakdown, before the audit's
temporary bonus allowance. It remembers the last rod through a warp. A different rod, armor, equipment, known pet
change, profile change or expired reading means opening the menu again. No totals are inferred. Only the rod and
known worn pieces are considered for upgrades. Stored sets, wardrobe, pets, attributes and set bonuses are outside
the search.

**How the plan is chosen.** `FishingPlan` runs a deterministic sparse dynamic program on opening or an input change.
For each group it can skip or take one option. It keeps the cheapest path to each pair of remaining gaps, rounded
to thousandths of a stat point. Surplus stays available up to what later replacements can lose. A path costing at
least as much with no better stat can be dropped at the same rarity. The search is exact at that precision for
the listed options. If both caps cannot be met, it minimizes the sum of the two positive shortfalls (one speed
point and one percentage point count equally), then the cost. The selected steps come first, cheapest first
subject to prerequisites. Other rows are alternatives to the original gear.

- The same upgrade data as Missing upgrades supplies the changes. Each stone replaces the old reforge. A stone
  followed by a Recombobulator grows the new reforge. The search remembers the raised rarity through the piece's
  Aquamarine slots. Each slot admits one gem and includes its unlock cost if locked.
- Speedy Line adds 10 Fishing Speed in an empty line slot. Wet Books can be bought individually. Angler and Piscary use one target level each, including earlier levels
  when required. The Enchanting Table costs XP. Expertise grows through play. Normal stars include all earlier
  stars. Potato books add neither fishing stat.
- Prices use instant buy or lowest BIN and known fees. Missing prices and known trade restrictions keep an option
  out of the plan. With NPC valuation the page shows stat changes only. Live prices and menu readings still need
  an in-game check.

## More damage (`items.damage`)

`/sbu damage` (also `dps`, `dmg`) opens one page with every upgrade that raises your damage as a whole: gear, enchantments, another weapon or set,
attributes, Accessory Power, powers and tuning, pets and their items, essence shop perks and skills. Each line says how many percent more
damage it brings and what it costs, the most for the coins first; what is free stands on top, what needs a level first at the end.
A need nobody has seen yet, such as a floor, says "Check …". What lies in your wardrobe or storage is free.
How it is worked out, with sources and limits: [damage-page.md](research/damage-page.md).

- **For what:** the two buttons at the top choose melee, arrows or abilities, and the fight (anything, Catacombs, a slayer, Kuudra, dragons, Diana,
  sea creatures). `/sbu damage voidgloom` or `/sbu damage arrows` does the same.
- **For better numbers** names the one menu to open next. **Counted with** shows the stats behind the list, to compare with your own menu.
- **Pets** compares items on the pet you have out. Open every page of /pets before /equipment. Check what the new item
  replaces, especially on a pet still earning XP. No refund is assumed. Items in your inventory or known storage are free.
  A suggested pet shows what an item would add after you switch. Stay alive checks Defense and relics too.
- **With your purse** counts one item for the current pet at most. Pet swaps and their follow-up items stay separate.
- A line says what to buy, puts it on the [shopping list](#shopping-list-itemsshopping_list) or searches for it when you press the button. Nothing is sent by itself.
- Without a market the order is by damage alone. The page works things out when you open it, never while you play.

Every accessory by itself is on `/sbu ap`; here they come in bundles.

**Stay alive** (the last tab, or `/sbu damage alive`, #1731) ranks the same kinds of steps by more effective health for the coins: Health × (1 + Defense / 100).
A step that also changes your damage says by how much, and what costs more than half a percent of it stands in a group of its own, **Costs damage**. It needs your
real numbers once: open `/equipment` with nothing in your hand. True damage, healing and other armor are not counted, and the page says so
([how](research/damage-page.md#staying-alive)).

## Wardrobe and loadouts (#337)

**Two menus, two features (Marc, 2026-12-28).** `/wardrobe` holds armor and equipment sets and belongs to `items.wardrobe`;
`/loadouts` changes everything at once and belongs to `items.loadouts`. Each numbers, marks and lists the sets of its own menu
only, whether the other is on or off. Until #1577 Loadouts did the numbers of both and listed armor sets while the Wardrobe was off.

Open Armor Sets, Equipment Sets or Loadouts on any SkyBlock island. Visit each page once. Both features
remember each set by the number in its name and take the page from the menu title (`SetShelf`). Armor and
equipment labels use the top piece in the column. Loadouts show the helmet and pet without
the pet level. Labels stop at 40 characters. The separate storage value panel still prices
the wardrobe while the Wardrobe's own list is off.

The Wardrobe tints the worn set. Loadouts tints the last loadout equipped and ticks it in the list. Favorites have gold numbers. Locked and uncustomized slots
get no number. The card "Armor set and loadout" shows the last known armor number and piece, then the last loadout
number and saved pet (or its label); each row names its menu. It wakes after slot changes and on the HUD details key.
These readings persist per profile across restarts. Changing armor by hand leaves the last loadout marked.

In patch 0.28 even the last equipped icon still offers equip. The chat confirmation supplies the number
even with the menu closed. Its label and pet stay absent until known. A locked or unused icon clears
its mark. An edit hint without an equip hint remains a fallback if that older layout returns.
The reopened menu separately shows the active pet (slot 21), current Power Stone (27) and tuning (36).

Type `/wd ` or `/wardrobe ` to see page suggestions, initially 1–3. Each tooltip lists up to
three labels and a count of remaining sets. The equipped page ranks first, then pages with
favorites. Direct page
opening still needs a live check.

### Values and triggers

Values stay absent until known. Slots, pages and counts are whole numbers. Known counts
exclude locked sets. Labels and the pet name are text.

| Menu | Values | Trigger |
| --- | --- | --- |
| Armor Sets | `wardrobe.slot`, `wardrobe.label`, `wardrobe.page`, `wardrobe.known` | `wardrobe.changed` |
| Equipment Sets | `equipment_set.slot`, `equipment_set.label` | `equipment_set.changed` |
| Loadouts | `loadout.slot`, `loadout.label`, `loadout.pet`, `loadout.known` | `loadout.changed` |

Each trigger carries `from`, `to` and `label`. Loadouts also carries `pet`. A rule could show
a slayer card when `to` is 7. Only a change between two known numbers fires. Learning the
first number, restoring a profile and the first menu snapshot after a switch are silent.
A confirmed swap to a different known number fires once, even before a menu opens. Missing label
and pet fields in the trigger are empty. Filling them in, repeating the same number or warping stays silent.

### Settings

`numbers` and `highlight_equipped` stand under both features, each for its own menu, and default to on. Under `items.loadouts`,
`panel` lists the loadouts and `panel_rows` defaults to 12 (4–27), with a count for omitted rows. The card starts hidden: add it
in the HUD editor. `items.wardrobe.complete` suggests the pages for `/wd`. Set `items.wardrobe.favourites.armor`,
`items.wardrobe.favourites.equipment` and `items.loadouts.favourites.loadouts` to comma-separated
absolute numbers such as `1,4,12`. They start empty. Invalid entries are ignored.

An older settings file keeps its effect (`SettingMoves`): favorites and `complete` move to the Wardrobe; numbers or marks that were off, or
Loadouts switched off, stay off in the Wardrobe; who had only Loadouts on gets the Wardrobe with numbers, marks and the plain list alone.
Armor sets that Loadouts had stored are read from there once.

### Keys

Run `/sbu key set 1 wd`, then bind **Command key 1** in Options → Controls → Skyblock Ultimate.
Press it with screens closed to open the wardrobe. Each press sends one command. Use
`/sbu key list` to check the binding and `/sbu key clear 1` to remove it. Pick any of the
ten command keys by replacing 1 with its number. Select the set yourself in the menu.

### Not verified yet

- Capture every Armor Sets and Equipment Sets page to confirm selector names, states and
  the four pieces above each selector.
- Rename a loadout, left-click its icon and record the exact confirmation. Check the tick after reopening.
  We assume the message repeats the exact icon name within two seconds of the click. Equipment messages
  starting with `You equipped a ` or `You equipped an ` never count as a renamed loadout.
- Capture locked and uncustomized wording, and confirm numbering by name on Loadouts pages 2 and 3.
- Check `/wd <page>` and `/wardrobe <page>` after the redesign, and whether `/loadouts` or an
  equipment command takes a page. Check the chat confirmation for equipment sets.

Use `/sbu record`, open `/wd`, visit all three pages, equip a different set and reopen.
Visit all Loadouts pages, equip one and reopen. Visit both Equipment Sets pages and try
`/wd 2`. See the [pattern list](game-state.md#wardrobe-and-loadouts-337).

**Outside this run.** The overview below covers set previews and values beside the real menu.
A replacement screen remains out of scope. Number keys that click slots stay excluded under
[the menu interaction rules](research/hypixel-rules.md).

<a id="wardrobe-overview-itemswardrobe"></a>

## Wardrobe (items.wardrobe)

Visit each Armor Sets and Equipment Sets page once. The mod remembers four pieces per column
on each profile across restarts. It reads selectors through SetBook and pairs SkyBlock items in
slot order, accepting only matching IDs. The side list shows icons, a short name, estimated coins,
a green check for equipped sets, a star for favourites and page tags.
Slot numbers, the worn mark and the page suggestions for `/wd` are described [above](#wardrobe-and-loadouts-337).

Hover a dye or piece to compare the column with the equipped set. The card lists piece prices,
total, Health, Defense, Strength, Crit Damage, Intelligence and two more stats by magnitude.
Hold Shift for all stats. Signed lore values already include bonuses. NPC valuation applies on
Ironman, Stranded and Bingo. A trailing + means a partial estimate. A piece
without a quote shows ?, and a set without any shows no total.
Revisit other pages to refresh stored prices.

The card shows your own character in the armor (#1161, `model`, on): your skin and skin layers, leather
dye, trims, head skins and glint, as the game sent them. The set's name stands in the title and its
pieces are "Helmet", "Boots", also with icons; pieces of different sets keep their own names. Point at
a row of the side list to see that set the same way, also one on another page. Each armor set seen since
the game started keeps its real look, across warps too; a set only known from an earlier start is drawn
from the item list, without its dye and trim, until you open its page. Equipment does not show on a
character, so Equipment Sets keep their icons, as does a set with an item the game cannot draw. The
model is a picture: nothing is equipped and nothing is sent. `performance.armor` does not strip it.

**Page and All.** Beside Armor Sets, **Page** (default) shows this page's sets side by side on your character, three in a row,
with the slot number, a check for the worn set and a star for favourites. Point at one for its card; its column lights up
in the menu. **All** is the list of every page. A click on the switch changes it (`view`). With `model` off, or beside
Equipment Sets, there is only the list.

At GUI scale 4 on a 1080p screen the side list may find no room (#1130); the hover card fits.

Armor page buttons use the platform rate limit. One deliberate left click sends at most one
`wd <n>`. The current page sends nothing. Nothing clicks a menu slot or moves gear.
Equipment Sets has no known page command.

Outside the menu, four worn armor values are compared by UUID when both sides have one,
otherwise by ID and name. All four positions must match. The lower number wins a tie.
`wardrobe.sets` counts usable armor sets, `wardrobe.value` requires four equipped prices,
and `wardrobe.worn` and `wardrobe.worn_label` identify a full match. `wardrobe.worn_mixed`
appears only for a partial match. Zero and unknown readings stay absent.
`wardrobe.worn_changed` reports `from`, `to` and `label` between known sets, ignoring
intermediate mixes and establishing a fresh baseline after activation, profile or island changes.

Under `items.wardrobe`, `panel`, `hide_empty`, `hide_locked`, `hover`, `model`, `stats`, `values`,
`page_buttons` and `worn_check` default on. `panel_rows` defaults to 12 (4–27).
`favourites_first` defaults off and uses `favourites.armor` and `favourites.equipment`.

**Not verified yet.** Check direct page commands, Empty and Locked names, Equipment Sets contents,
price and stat accuracy, custom heads on the model, hand swaps and tooltip clearance in the Hub wardrobe playtest.

## Equipment beside the inventory (#445, `items.equipment`)

Press E on any SkyBlock island: your necklace, cloak, belt and gloves or bracelet stand in four slots
between your character and the crafting grid (Marc, 2026-12-30, #1668). Hover one for its tooltip, click it for the
equipment menu. The slots are pictures (experimental `InventoryColumn`): nothing can be put in or taken out. The fourth
lies on the off hand's slot, which is gone while it is empty; with something in the off hand the game keeps its slot and
the **card** beside the inventory shows instead. The card also shows with `slots` off, once a menu was read.

SkyBlock equipment has no vanilla inventory slots, so both show remembered readings. In the slots a piece older than
`stale_hours` says when it was seen. On the card, the chip ages from
the oldest known slot. A new cloak alone cannot make an old belt look fresh.
`Empty` means a known empty slot and `Not seen` means no reading yet. With the feature off the pieces are still read for
the inventory card, the farming tool check, the ready check and the storage search, as long as `items.storage` is on.

The reader identifies pieces by SkyBlock id and rarity-and-type lore. In Stats & Equipment
or Your Equipment and Stats it waits for the bottom row before clearing missing kinds.
Duplicate kinds keep the previous reading. In Equipment Sets it reads only the four
positions above the single Equipped selector. In Loadouts it reads slots 10, 19, 28 and 37, which show what is worn now:
after a click on a loadout the server opens the menu again with the new pieces, 0.13 to 0.17 s later (3 of 3 swaps in a
silent recording of 2026-12-30). Before #1668 that menu was not read, so a swap left the old pieces standing. The loadout
editor is ignored. A right-click
equip message can refresh one piece by matching its exact name against recent inventory
snapshots and losses within five seconds. Each reading saves to the profile, including
its time. Readings before profile identification merge into the saved set.

Hover a piece to read its item tooltip, built from the name and lore in the last reading and
drawn like every other item tooltip but beside the card. Its last line says what the piece is worth and the
card ends with the value of all four. Opening Stats & Equipment prices each piece with its upgrades and
remembers that. Before, or when a set list shows the same piece twice, a plain copy at lowest BIN stands in.
On Ironman, Stranded and Bingo no value shows. A piece saved before lore was kept has
no tooltip until the next reading. Click a piece to open Stats & Equipment:
one click sends one `/equipment` through the shared command limit, and nothing else sends anything.

Enabled by default, rated SAFE.

### Settings

| Under `items.equipment.` | Default | Effect |
| --- | --- | --- |
| `slots` | true | Show the pieces between player and crafting grid |
| `panel` | true | Show the card when the slots cannot, or are off |
| `tooltip` | true | Show the piece's item tooltip on hover |
| `click` | true | Open Stats & Equipment with a click on a piece |
| `values` | true | What each piece and all four are worth |
| `from_chat` | true | Match right-click equip messages to inventory items |
| `stale_hours` | 24 | Warn when the oldest reading exceeds this many hours (1–720) |
| `separate_islands` | `rift` | Comma- or space-separated island ids with their own sets. Other islands share `main` |

### Values and triggers

`items.equipment_necklace`, `items.equipment_cloak`, `items.equipment_belt` and
`items.equipment_gloves` give the current context's names or `Empty`, absent while unknown.
`items.equipment_known` counts known slots (0–4), including empty ones.
`items.equipment_changed` supplies `slot` (necklace, cloak, belt or gloves), `from`, `to`,
`item_id` (empty on removal), `source` (`menu`, `equipment_sets`, `loadouts` or `chat`) and `context`.
Only changes between observed states in the same context fire. First readings, profile
loads and context switches are silent.

**Outside this run.** Built-in HUD widget, armour display (vanilla
already shows it) or per-piece stats. Players can build a widget from the values.

### Not verified yet

- Record an empty slot in Stats & Equipment, its placeholder and the timing of the bottom row.
- Record Equipment Sets contents, the selector and four positions above it, then equip a set and reopen.
- Check the exact “You equipped …” wording and whether inventory loss happens before or after it.
- Check whether the Rift or other islands keep separate sets.
- Check placement with the recipe book open and status effects on the right. Verify icons for
  equipment ids that use Hypixel item models on paper.


## Auction listing price (302)

**Trained pets.** The market key of a pet ignores its level, so the lowest BIN is mostly a level 1 pet. A pet above level 1 gets no
suggested price and no sign fill-in; the card says **Lowest BIN is for any level**. From level 100 the `+100` or `+200` price is
used as soon as the prices release carries it.

On any island, open Create BIN Auction or Create Auction with one identifiable SkyBlock item.
**List for** suggests a BIN price. **Start at** suggests a classic opening bid. Both use the
lowest BIN of copies at least as good (`ListingPrice`: Recombobulator, 5 or 10 stars) times the stack size, and the card
names them: **Cheapest one recombobulated**. Two corrections: when the estimate is over 5% higher (enchantments, gems, or no
rival with the same upgrades), it is the price to undercut, and when rivals ask over 10% more than building one costs, that cost
is. Each says so in a line. From one hour on the card says how old the prices are. Missing data or a total at
or below one coin gives no suggestion. A Bazaar product without a BIN shows its Bazaar sale
total instead.

The default `round` mode subtracts one coin and rounds down to three significant figures
(1,234,567 becomes 1,230,000). Choose `one_coin` for just the subtraction. Prices stay between
one coin and 50B, with a further cap of five times the stack's NPC sale value for Common items.
The panel flags a lowest BIN more than `outlier_percent` (default 25, range 5–90) away from
the three-day median of hourly lowest BINs. A cheap listing may sell quickly. The suggestion
still undercuts it. An applied NPC cap takes priority over the market warning. Upgrade estimates
use the same breakdown as Item Value.

**Gems still in the item.** Both create menus show what you could keep by removing and
instant-selling the gems, even without a lowest BIN. Each gem must cover the Bazaar tax and
its [removal fee](game/guides/item-upgrades.md). At 100,000 coins combined, the panel names
the profitable gems and points to the Gemstone Grinder in the Dwarven Mines (87.5 199 -115.5).
A `+` means a gem with a known fee had no sell price. Unknown qualities, stacks and NPC
valuation skip the calculation. This advice leaves the bid, BIN guard and sign unchanged.

Rules can read `items.ah_undercut_gems` for the known positive total in whole coins, even
below the display threshold or with the panel hidden. It clears with the other listing values.
Item Value still counts upgrades at their resale shares, so adding this amount to the estimate
would count gems twice.

**You keep** estimates proceeds at the suggested price. Both this and **Fee to list** include
the flat fee on the Duration clock. The December 17 BIN recording shows 45 coins for 6 hours.
At 74,000 coins that makes 785 to list and 73,215 kept. The percentage on the price icon is
separate. If the clock or fee is unreadable, both totals omit it and the panel says
**Duration fee not included**. A quiet comparison appears when the fee reaches both 1,000
coins and 2% of the suggested price. This skips small amounts and fees that barely affect
a large sale. The shorter time is an estimate. The chosen time always uses the menu.

Assumed listing rates are 1% below 10M, 2% from 10M through 100M and 2.5% above for BIN, or 5% for classic.
Claim tax is 1% above 1M, limited to the excess over 1M. The actual final bid may differ.
**Fee to list** is what leaves the purse when listing. The rate jumps at 10M and above 100M, so a BIN just
over a step keeps less than one just below it: 10.1M keeps 9.797M, 9,999,999 keeps 9.8M. `round` mode
then suggests the last price below the step and says so.

**Your own price:** while the price sign of a listing is open, a typed whole number shows what you keep and
the fee to list, or the price just below a step that keeps more. The sign uses the last time
fee read for this listing, even on an item without a lowest BIN.
Shorthand such as `5m` belongs to the calculator, whose Enter turns it into a number. Anywhere,
`/sbu fee 12.5m` answers for a BIN, `/sbu fee 12.5m auction` for a classic auction and
`/sbu fee keep 10m` names the lowest BIN price that keeps 10M. Without a time these omit duration.
Add hours or days with `/sbu fee 500k 14d`, `/sbu fee 500k auction 6h` or `/sbu fee keep 10m 2d`.
The time fee marked `~` is from the [trading guide](game/guides/trading.md). It covers 1, 6, 12,
24 and 48 hours, then 84 hours through 14 days. Other times, including 3 days, get an unknown
fee message. Nothing is sent.
`fees` hides these rows and the sign line when off. The `panel`, `fees` and `sign` switches default on and work independently.

Rules can read `items.ah_undercut_price`, `items.ah_undercut_lowest_bin`, `items.ah_undercut_net`
(whole-stack coins when known, net includes any time fee read even with fee rows hidden) and `items.ah_undercut_flag` (`ok`, `low_outlier`, `above_usual`,
`npc_cap`, `no_data` or `bazaar_item`). They clear on close. Only the sign suggestion and its listing fee context last
another 30 seconds, ending early on another menu or context change. During that window any sign
can show the offer. Check the sign before pressing Tab. Only the player confirms with Done.

### One more click for a BIN far from the market

A click on **Create BIN Auction** is held once, through the item guard every other protection uses ("Kept Create BIN
Auction: lowest BIN is 6.4M, you ask 630k. Click again within 3s to click it."), when the price you typed is:

- below `ask_percent` (default 50, 0 is off) of the market and at least 100k under it. The market is the lower of the
  lowest BIN and the three-day usual price, so one overpriced listing does not make a fair price look like a mistake;
- under what an NPC pays for it, by at least 100k;
- under about half of what its own upgrades are worth on top (stars, books, gems), with the same floor;
- ten times over the highest of those and the fee to list is at least 100k: a zero too many costs the fee
  ("you ask 96M and pay 1.9M to list"). Never for pets or upgraded items, whose price no list knows.

It says the two numbers and nothing else. The same click again within three seconds goes through; nothing is ever
blocked for good. **Quiet when it cannot know:** no lowest BIN, prices older than six hours, a price it cannot read,
or less than 100k at stake.

### Not done yet

The guard reads the button's name ("Create BIN Auction") and the price from a "Item price: N coins" line on the
button or the price icon, both as in the live recording of 2026-12-17. A different text would mean that the guard stays
silent, never that it asks wrongly. Classic auctions are not guarded (a low starting bid is normal).

Record both menu titles, the listing slot (possibly 13) and its SkyBlock ID. Capture the sign
lines (logged once at debug level), confirm Tab edits the correct line and check acceptance
after Done. Verify per-unit lowest BINs for stackables, both listing fee schedules, the claim
tax and the Common 5× NPC limit against live listings.

## Auction comparison (#413, `items.ah_compare`)

On by default across SkyBlock, including remote access with a Booster Cookie. In Auctions
Browser and search results the card counts cheap and overpriced listings and shows the
largest discount. Green marks cheap listings, orange and red mark high prices. Stronger
colour means twice the configured threshold, independent of the rest of the page. Fair
and unknown listings keep their normal slot text. Hover for one comparison line.

The comparison uses whole stacks. Typical is the three-day median of hourly lowest BINs,
falling back to one day and then the live lowest BIN. Below NPC sell value always counts
as cheap. An NPC price alone cannot establish an upper market price. The overpricing
threshold applies above the highest of typical, live lowest BIN and the upgrade estimate
from Item Value. In Manage Auctions, any own BIN above the live lowest BIN of copies like it shows the gap.
Own classic listings are ignored.

Auction View shows the price, typical, lowest BIN and any higher upgrade estimate.
Classic bids can rise and pet prices group levels by tier. These, missing medians and
unknown star costs get lighter marks with a reason and no overpriced alert or trigger.
Old prices give an unknown verdict. Missing update time adds a hint and allows comparison.

An overpriced BIN also marks the buy button. Confirm Purchase needs a BIN view within
60 seconds and a matching item ID and name. A recognised confirmation cost must agree,
otherwise the comparison is suppressed. Without a cost line it uses the remembered
price. An overpriced confirmation marks the Confirm button and shows **Check before you
confirm** on the card. From 100,000 coins too much on, the tooltip of the button that buys begins with
**You pay 12M more than the lowest BIN of 40M**, on both pages: where the player looks before the click.
There is no question and no big message (Marc, 2026-12-30, few questions, no needless pop-ups; big text
lies behind an open menu anyway). All warnings are local. This feature never sends anything to the server,
blocks or delays a purchase, or clicks for you.

### Values and triggers

While listings are shown, `items.ah_compare_cheap` and `items.ah_compare_over` count both
strengths. `items.ah_compare_best` and `items.ah_compare_best_percent` give the best deal's
name and positive discount when available. View and confirmation add `items.ah_compare_view`
(`steal`, `cheap`, `fair`, `over`, `far_over`, `unknown`) and signed
`items.ah_compare_view_percent`. Values clear on close.

- `items.ah_deal` fires once per steal per open menu with `item`, `item_id`, `price`,
  `typical`, signed `percent`, `basis` and `kind` (`bin` or `bid`).
- `items.ah_overpriced` fires once per certain overpriced BIN and stage with `item`,
  `item_id`, `price`, `ceiling`, signed `percent` and `stage` (`view` or `confirm`).

### Settings

Under `items.ah_compare.`, `slots`, `percent_text`, `tooltip`, `panel`, `classic`, `pets`,
`upgrades` and `own` default on. `cheap_percent` defaults to 15 (5–90), `over_percent`
to 25 (5–500) and `max_age_hours` to 12 (1–48). `alert` (on) is the line on
the button. The trigger fires for both pages, also below 100,000 coins. `sound` adds a ping at Confirm Purchase and defaults off.

### Not verified yet

Use `/sbu record` while browsing two categories, searching, opening a BIN and a classic
auction, reaching Confirm Purchase and backing out without buying, then opening Manage
Auctions. Check price lore wording and order, whether it reaches `SkyblockItem.lore()`
unchanged, search title truncation, item and button names and slots in both views and
confirmation, the optional confirm cost, stack counts and pet price keys.

Outside this feature are the separate Auction deals card, local ranking and filters (`items.ah_browser`),
search overlay (`ah-search`), external history links (`ah-history-link`), per-item history
in the card, pet level pricing, next-bid button comparisons, Cosmetics Browser, Your Bids
and Dark Auction. Purchase blocking, delays and automatic clicks are permanently excluded.

## Auctions Browser (`items.ah_browser`)

On by default wherever you open Auctions Browser or its search results. Hypixel handles
all navigation. The card shows the current page and active choices. It replaces the comparison
summary while visible and leaves View and Confirm alone. A known comparison is required.
Prices and percentages use the same stack totals, NPC floor, upgrade checks and stale cutoff
as Auction comparison. A `~` before the percentage flags uncertainty. A bid can still rise.

Only pages you opened count. A row marked `page 3` was last seen on page 3 and might have sold.
The latest observation wins by item UUID, falling back to name, price and seller. Identical
copies without UUIDs may collapse. Known deadlines expire locally. Changing category, sort,
tier, BIN filter or search starts over, as does changing worlds or leaving the browser for
two minutes. Nothing is saved. Hidden tiers share an unknown choice.

Hold Shift over a listing for the stack price, three-day and one-day hourly lowest-BIN
medians, one-day change against three days, live and clean BIN with clean count, NPC value,
estimate, seller, time and bids where available. NPC valuation uses NPC worth and omits
the market estimate. Auction comparisons still show market data.

### Settings

Under `items.ah_browser.`, `panel`, `labels` and `suggest` default on. The suggestion tints
Highest Price when ranking by deal or price. `hover` accepts `off`, `shift` (default) or
`always`. `rows` defaults to 5 (1–10), `memory_pages` to 10 (1–30). Choose `rank` from
`deal` (default, largest percentage saving), `price` (lowest first), `ending` (soonest first,
unknown last) or `gap` (most coins below typical).

Filters dim slots and remove rows locally. Tooltips and clicks stay available.
`min_deal_percent` (0–90), `max_price` (coins per listing) and `ends_within_minutes`
(0–1440, requires a known deadline for classic auctions only) default to zero, meaning off.
`hide_uncertain` defaults off. `ignore_sellers` defaults empty and accepts names separated
by commas, spaces or semicolons, ignoring case. Refreshing sellers never match.

### Values and triggers

The `items.ah_browser_` values clear on close. `open` reports card visibility, `dim` lists
dimmed slots separated by commas (absent when empty), `dimmed` counts them, `page` and
`pages` describe the current menu, `sort` names the server order, and `seen` counts
distinct live listings in memory. `best` and `best_percent` give the top ranked name
and percentage saving, positive for a discount.

With a positive minimum discount, `items.ah_browser_match` fires once per qualifying
listing per browse after the first page baseline on world change. Fields are `item`,
`item_id`, `price`, `typical` (comparison reference), `percent` (negative for discounts),
`page`, `seller` (empty while refreshing) and `kind` (`bin` or `bid`).

### Not verified yet

Run the optional Items playtest step. Record classic `Bids:` wording (no reference),
`Filtered:` with a term, a selected tier hidden under more options and `Can buy in:`
in the browser. Check Shift placement against long tooltips.

## Auction search (#472, `items.ah_search`)

### In the sign

Open Search in the Auctions Browser. The vanilla sign stays open so other sign helpers
can still work. One hint below it offers a search. Enter fills only the focused line
locally. Check the text and use Done yourself. For a known item, the hint shows its
lowest BIN when available. The feature never sends a sign, chat or command, clicks a
menu, opens the Auction House or opens any screen.

**Click a suggestion.** A **Search** card beside the sign lists up to eight names: saved and recent
searches first, then items that match what you typed, words in any order (`dra asp` finds Aspect of
the Dragons), each with its price. A click writes the whole name over both query lines. You still press
Done. Names come from Hypixel's item list, not only from items you have seen. Items it bars from auctions are left out.

**Bazaar and Museum** search signs work the same way. The Bazaar's lists only its own products with
the instant-buy price, the Museum's only items it takes. Each keeps its own recent searches. A
Bazaar or Museum search counts as recent when that menu opens again within ten seconds.

**Stars and levels to click.** With a whole item name on the sign, the card adds it with five stars, for dungeon
items also with all ten. With a pet's name it adds the pet at its top level and at level 1. `shorthand` switches both.

Try `Bow 5*` for five ✪ marks, or `l100 Cat` for `[Lvl 100] Cat`. A final word from
`1*` to `10*` adds stars, with 6–10 using five ✪ and one of ➊ through ➎. Start with
`lvl` or `l` and a level from 1 to 200. A leading word `null` quotes the whole search.

The hint estimates 15 characters per line and splits at words where possible. When
it says “continues on line 2”, move there and press Enter again. “Shortened” means
only a prefix fits, which may still match the name. Pixel width decides the real limit.

### Saved and recent

In `/sbu settings`, put searches in `saved` separated by semicolons. The Searches
card beside Auction House menus numbers saved searches first, then recent searches
without duplicates. Type `#1` through `#9` in the sign. The card shows available lowest
BIN prices. The same searches and learned names appear as chat completions for
`/auctionsearch` and `/ahs`. You send the command.

History comes from the result title, so searches made any way count. A cut-off title
needs a matching sign draft from the last ten seconds. Each stored entry holds up to
40 characters. Edit `saved` and `recent` to pin or remove entries. There is no profile or
device sync, Forge or other search sign, or special auction menu such as Ironman.

### Settings

Safe and on by default in SkyBlock. Under `items.ah_search.`, all switches except `panel` default on.
`sign` enables hints, `prefill` offers the first entry on an empty sign, and `shorthand`
controls stars, pet levels and quoting. `names` learns up to 3,000 item names from
menus and inventory in memory. `prices` shows lowest BIN, `commands` offers chat
completions and `panel` (off: Auction deals has that side) shows the card. `panel_rows` defaults to 6 (1–9).
`history` defaults to 8 (0–20, zero stops recording). `saved` and `recent` start empty.
`choices` shows the card beside the sign, `choice_rows` (8, 3–12) sets its length, `bazaar` and `museum`
switch those signs. Their searches are in `recent_bazaar` and `recent_museum`.

### Values and triggers

`items.ah_search_last` keeps the last remembered query and `items.ah_search_count`
counts searches remembered this session. `items.ah_search_done` carries `query`,
`source` (`sign` for a recovered draft, otherwise `title`), and `item_id` and
`lowest_bin` when known.

### Not verified yet

Record the four sign lines, which lines the server reads, whether it prefills the
previous search, and whether the menu close arrives before or after the first hint.
Check that Enter does not also confirm. Capture long and quoted result titles, test
whether `/ahs` exists, whether stars and pet levels find listings and whether a leading
`null` really needs quotes. Check the Bazaar's and the Museum's sign and menu titles, and that a
clicked name on both lines finds the item.

## Wiki lookup (318)

On any SkyBlock island, hover a stack in a menu or inventory and press **F4**. Rebind it in
Minecraft's Controls. The shortcut stays quiet while inventory search has focus. If the hook
fails, `/sbu status` shows `wiki key unavailable`. Use `/sbu wiki` for the main hand or
`/sbu wiki Farmer's Boots` to look up a name. Turn off `menus` to skip icons without a SkyBlock
ID. This leaves typed searches available.

By default, **Page** and **Search** appear together in local chat with the URLs on hover.
Choose `open=confirm` for Minecraft's confirmation screen for Page alone. A browser always
requires a click. Repeat requests for the same title within one second are ignored.

An enchanted book opens the page of its enchantment by the name in the game (Looting, not `looting_new`); the old
official wiki has it without the word Enchantment. Page uses pet and enchanted book rules, then Hypixel's item list via `Prices.nameForId`,
falling back to the display name. Search uses the display name cleaned of formatting,
matching reforge, stars, counts and progress. Navigation and filler slots are ignored.
Election entries point to Mayor and bonus events drop the Bonus prefix.

The default destination is Fandom. The old official wiki (closed July 2026) remains an option
for archives. For `custom`, set both HTTPS templates with fixed hosts, for example
`https://example.org/wiki/{title}` and `https://example.org/search?q={query}`. Page titles
use underscores and escaped punctuation. Search uses form encoding. If either template is
invalid both links fall back to Fandom with one chat warning per activation.

### Not done yet

Verify F4, rebinding, search focus, chat clicks and return from confirmation in the dev client.
Record pets, single-enchantment books and starred, reforged items to check Fandom titles
(`X Pet`, `X Enchantment` vs `X`). Capture calendar and election labels and whether icons
carry SkyBlock IDs. Check that Fandom's `Special:Search?query=...&scope=internal` returns
results and whether the old official domain still responds.

## Bazaar quantities (#331, `items.bazaar_quantity`)

Enabled on every island. Open Buy Instantly or Create Buy Order to see the maximum,
estimated cost, purse left and the limiting factor. Open Custom Amount and press Tab
to fill a quantity. You always confirm with Done. The panel and sign switches start
on and work independently. The product page stays unchanged.

Only purse coins count. Set `reserve_k` in thousands (default 0, up to 1,000,000) to
keep coins back. Divide the remaining coins by the unit price and round down. Costs
round up to whole coins. A missing purse or price suppresses the plan.

- **Instant buy** uses the fill-inventory total divided by its amount to include deeper
  offers, then falls back to the one-item quote or the lowest sell offer. The quote
  buffer `margin_percent` defaults to 4 (0–10). The fill amount sets the space limit.
  Without it, space is about the empty slots in the last 36-slot snapshot times the
  stack size, plus space in matching partial stacks. Non-SkyBlock items look empty.
  Without either source, space is unknown. The stack button teaches the session the
  product's stack size. Guessed defaults are 1 for enchantments and 64 otherwise.
- **Buy orders** use the highest buy order plus 0.1 coin (`order_price=top_plus`) or
  the highest order itself (`top`), without a buffer. The Custom Amount cap wins,
  falling back to 71,680 or 256 for unstackables. Space does not limit orders.
  The unnamed quantity page needs a product seen within 60 seconds with no intervening
  unrelated menu. Check the final price yourself if you bid higher.

`presets` defaults to `max,space,half,stack`. Space applies only to instant buys.
Add whole numbers such as `160`. Set `budget_k` in thousands (0 disables it, up to
10,000,000) to append a budget choice or place `budget` in the list. Each amount is
capped at the maximum. Only the first six distinct positive amounts appear. The sign
offer lasts up to ten seconds after closing the quantity page. Another menu, a context
change, a price prompt or returning to inventory snapshots after use clears it.

While a plan is open, rules can read `items.bazaar_max`, `items.bazaar_max_limit`
(`purse`, `space` or `cap`), `items.bazaar_affordable`, `items.bazaar_space` (instant
only), `items.bazaar_max_cost` and `items.bazaar_unit_price` (one decimal).
`items.bazaar_quantity` fires once per planned menu with `mode` (`instant` or `order`),
`max`, `limit` and `cost`.

Record the instant buy title, sign prompts, instant choice slots,
names, amounts, totals and unit prices, including whether totals already include the
4% buffer. Check Custom Amount lore and its cap, 16-stack and unstackable examples,
and Piggy purses. Capture both signs' four lines (debug log once per sign), first-line
Tab focus and server acceptance after Done. The [wiki UI](https://hypixel-skyblock.fandom.com/wiki/Bazaar/UI/Oddities)
is a reference for the menu layout.

Separate work covers sell quantities, order price suggestions, daily limits (`bz-limit`),
cancelled orders (`bz-reorder`), clipboard amounts and typed shortcuts such as `max` or `2k`.

## Bazaar order watch (#403, `items.bazaar_watch`)

Open **Manage Orders** to refresh the book. Each profile keeps its own buy orders and sell
offers across restarts, including shared co-op orders. A populated list replaces the prior
reading. Side, product, amount and unit price to the nearest tenth identify each order.
Books and shards go by their name, because their icons share one item id.
Identical orders keep their previous order in the list. Age starts at setup when seen in
chat, otherwise at first sight. Last fill means the last observed increase.

Between readings, Bazaar chat covers setup, fill, claim, cancellation and flip. A fill
goes to the highest matching buy or lowest matching sell, oldest first on ties. A buy
refund has to match one remaining cost within 1%. A sell refund matches product and
remaining amount. **Open Manage Orders to update** means the book needs confirmation. An unknown
price (including a new flip) shows as **No price** and contributes no coins until the next reading.
Before profile identification, chat waits up to two minutes.

Even outside menus, each Bazaar refresh compares buys with the top buy (`bazaarSell`)
and offers with the lowest sell (`bazaarBuy`). A tie is quiet. Prices can lag by a refresh
(normally five minutes). A new alert needs a return to top or tied and a new loss of rank
after the cooldown. The watch checks inactivity and expiry once a minute. Without an
expiry countdown it estimates seven days from placement or first sight, marked `~`.

**Bazaar orders** appears when something is claimable or beaten, or for a minute after an alert.
It prioritizes claims, beaten prices and stale orders, then older orders. The panel beside
Manage Orders includes oldest age, beaten count, locked coins and remaining offer value.
The tooltip adds placement and progress age. All alerts stay local. The feature never sends
chat or commands, clicks, claims, cancels or flips.

Outside #403 are marking orders in the product view’s top lists, hiding owner or trading
partner lore, daily coin limits, re-order shortcuts after cancellation, counting buys in
visitor shopping lists, and flip profit history. In a co-op an order counts as yours when its setup line
came in your chat; the ones you placed before stay unknown. [Attributes](foraging.md) uses that
(`items.bazaar_buy_orders`).

### Values and triggers

All values are whole numbers under `items.bazaar_orders_`. `open` counts tracked entries,
including completed orders awaiting collection. `claimable`, `outbid` (either side) and
`stale` count orders. `coins` and `offer_value` sum remaining quantity times unit price
for buys and sells respectively. `read_hours` is absent until the first list reading.

| Trigger | Fields |
| --- | --- |
| `items.bazaar_order_filled` | `side`, `item`, `amount`, `price` (or `?`) |
| `items.bazaar_order_outbid` | `side`, `item`, `price`, `best` |
| `items.bazaar_order_stale` | `side`, `item`, `hours` |
| `items.bazaar_order_expiring` | `side`, `item`, `hours_left` |
| `items.bazaar_order_claimed` | `side`, `item`, `amount`, `coins` |

Sides are `buy` and `sell`. Rules receive new beaten episodes even when the local alert is muted.

### Settings

Under `items.bazaar_watch.` the feature, `hud`, `panel` and `tooltip` start on.
`rows` defaults to 4 (1–8). The card appears while something waits to be claimed and for a minute after
an alert. `alert_outbid` and `remind_on_join` start on, `alert_filled` off because Hypixel says it in chat.
The reminder gives the number ready on the profile. `outbid_cooldown` defaults to 10
minutes (0–240). `alert_stale` starts off and `stale_hours` defaults to 24 (1–168).
`expire_warn_hours` defaults to 12 (0–72, zero disables). `sound` adds a ping and starts off.
`hide_partners` and `hide_owner` (both off) take lines out of an order's tooltip in Manage Orders: the list under
`Vendors:` or `Customers:`, and the `By:` line. The `By:` line stays while anybody else has an order in the list.
Headings from SkyHanni `BazaarOrderTooltip.kt`. Everything that reads the orders still sees the lines.

### Not verified yet

Use `/sbu record` solo and in a co-op. Place a buy and a sell, open Manage Orders before
and after partial fills, receive a fill notice, claim, cancel one of each side and flip a
completed buy. Check the exact titles, every lore line (abbreviations, 100% marker, claim,
owner, trading partners, countdown and expired wording), every chat line, whether order
icons have SkyBlock ids, and the actual price feed delay.


## Bazaar order fill estimate (#498, `items.bazaar_fill`)

Fill builds on the [Bazaar order watch](#bazaar-order-watch-403-itemsbazaar_watch) and reads its saved orders per profile.

The **Bazaar fill estimate** card under Bazaar orders shows a range such as `~40–65% · Filling · ~2h–5h`, the age
of the prices and the oldest real reading. Orders under 100 use units like `~24–40/64`.
A warning marks prices older than 15 minutes. After an hour the card suggests opening
Manage Orders. Its exact reading replaces the estimate, even if the estimate was higher.
The matching Create Buy Order or Create Sell Offer button marks your own orders under the price
they share in the top orders, as `Yours: 40x in 2 orders`, and shows the queue ahead and
fill for up to three open orders with usable depth. Everything stays local. The feature makes
no requests, sends no commands and never clicks, claims or cancels.

### Where the queue comes from

Between product page visits the queue ahead comes from `Prices.bazaarBook`, the public order
book in the download we already make every five minutes (up to 30 price levels). The newer of
that book and the levels last seen on the product page counts, and both obey `depth_max_hours`.
A queued order shows the items before it: `~1.2k ahead`, `~300–320 ahead` when others share your
price, `~95+ ahead` when your price lies below the listed levels. Levels older than 15 minutes
carry their age. The book also proves fills: it lists every open order at your price, so with
64 ordered and 40 listed at least 24 are gone, and with your price missing altogether the order
is **Likely done**. Both need levels at least two minutes newer than the order and its last
reading, since the feed can lag. What Hypixel's weekly fields count exactly still needs a live check.

### How the range is made

- **Exact** shows the amount you read while the reading is fresh and at least as new as the
  prices. **No estimate yet** means the product, price or timing cannot support a range.
- A buy fills on instant sells, a sell offer on instant buys. The existing five-minute
  Hypixel feed gives the highest buy via `bazaarSell` and the lowest offer via `bazaarBuy`.
  A newer top buy below yours or lowest offer above yours means your order has left
  the book. **Likely filled** is provisional because expiry or a co-op cancellation
  can look the same.
- **Filling** means tied for best. At the same price, older orders go first. From the
  last product page, subtract your remaining units from the level total. Anywhere
  from zero to that excess could be ahead. **In the queue** means better prices go first.
  Add their listed amounts to both bounds. Beyond the visible levels the upper bound
  is unknown. Only snapshots after placement and within the age limit count.
- Two distinct Manage Orders readings at least five minutes apart give a rate when
  the fill increased. Scale it by the low and high factors and subtract the queue.
  When the public book has weekly volumes, the market sets the pace: a week's instant sells
  (for a buy) or instant buys (for an offer) divided by 168 hours. Your own readings can then
  only widen the range, because the slower pace sets the low end and the faster the high end.
  Tied orders count time since the later of the reading and the first tied refresh.
  Queued orders keep the known fill as their lower bound. Without depth, assume at
  least one unit ahead when beaten and no guaranteed progress when tied. Without a
  rate the range spans the known fill through the entire order.
- ETA divides remaining units plus the queue by the fast and slow rates. `~2h+`
  means the upper bound is unknown. The card ages once a minute. Order menu and
  chat changes share a two-tick delay so Orders can finish saving first.

### Values and triggers

Under `items.bazaar_fill_`, `estimated` counts orders with a reading or estimate,
`likely_filled`, `filling` and `queued` count those states, and `text` gives the first row.
`price_age_minutes` waits for prices and `next_eta_minutes` is the shortest lower ETA
when available. `ahead` counts items at better prices than the first queued order, while
levels are known. Counts and minutes are whole numbers. Turning Orders off clears them.

`items.bazaar_fill_likely_filled` carries `side`, `item`, `amount` and `price` on entry.
`items.bazaar_fill_status` carries `side`, `item`, `from`, `to`, `low` and `high` (unit bounds)
once per change except into or out of Read.

### Settings

Under `items.bazaar_fill.`, the feature and `tooltip` start on. The card starts hidden: add it in the
HUD editor. `rows` defaults to 4 (1–8). `alert_likely_filled` and
`sound` start off because Orders already announces confirmed fills. The optional local
line and ping fire at most once per order, including across restarts.
`fresh_seconds` defaults to 60 (10–600), `rate_low_percent` to 50 (10–100),
`rate_high_percent` to 150 (100–500) and `depth_max_hours` to 6 (1–48).

### Not verified yet

Use `/sbu record` with a cheap buy and sell offer on a busy product. Inspect both order
buttons and both instant buttons before and after placing. Open Manage Orders before,
during and after partial fills and once while beaten. Check which buttons show levels,
how many, the exact price, amount and order or offer count wording, and whether the
amount includes your order. Measure the five-minute feed's lag against the menu.
Check whether vanished orders always filled. Compare several ranges with the next
reading and tune `rate_low_percent` and `rate_high_percent`.

### Not done yet

Deferred are estimating co-op
cancellations and a confidence score beyond the range.

## Best way to sell (284)

No answer on Ironman, where nothing can be sold on the Bazaar. A sell offer is not the best way when fewer are bought in a week than
you sell, or under ten: the row says **few buyers**.

Enable `items.sell_method` on any island. The main switch starts off to preserve existing
price tooltips. Both `tooltip` and `panel` start on. The extra line follows the raw prices
and uses the whole stack unless `items.price_tooltips.stack` is off. A comparison needs two
known prices. Turn on `npc_only` to also show an NPC payout alone, without a comparison.

- **Instant** sells into the highest buy order.
- **Offer** estimates proceeds if you list at the lowest sell offer and it fills. A fill
  is uncertain. A flat or crossed book gives the same estimate as instant selling.
- **NPC** pays the item list price without Bazaar tax. For small altar pieces the tooltip compares that
  payout with the guaranteed Dragon Essence after tax. When the altar wins, one line shows both amounts.
  The detailed sacrifice tooltip takes its place in The End when enabled.

Both Bazaar estimates deduct `tax_percent` in hundredths of a percent (0–300, default 125
for 1.25%). If the highest offer proceeds beat instant selling by less than
`min_gain_percent` (0–50, default 2%), the recommendation switches to Instant.
The gain shows the advantage over the next highest payout, zero for ties or when skipping
a small offer premium.

The Bazaar product card highlights the recommendation for all matching stacks in the last
inventory snapshot. Snapshots pause while menus are open, so the count can lag a sale until
you return to gameplay and reopen the Bazaar.
It uses the product matching the title detail, with the item list as a name lookup fallback.
With none carried it shows prices for one, labelled “each”. Missing prices show a dash.
Even with the panel hidden, rules can read `items.sell_method_best` (`insta_sell`,
`sell_order` or `npc`), `items.sell_method_gain` (rounded coins) and `items.sell_method_amount`
(actual count, including zero). They clear when the comparison disappears or the menu closes.

### Not done yet

Live recordings still need to confirm the tax rate and how the Community Shop Bazaar Flipper
upgrade appears, the `bazaar_item` title, the product slot and whether it has a SkyBlock ID.
Check actual NPC payouts against the item list. Your own Bazaar page sets the rate
([one Bazaar tax](#one-bazaar-tax-for-every-feature-1437)); the setting only counts until then.

## George pet sale (#552, `items.george`)

Hover a pet anywhere in SkyBlock to see George's price, estimated auction proceeds,
the winner and the difference in coins. To teach the mod a price, place one pet in
George's **Offer Pets** menu in the Hub and take it back. The reader requires one pet
and one distinct amount on non-pet items. Repeated copies of that amount are fine.

The last observed offer for this profile, pet type and rarity takes priority. Next comes
`george-prices.csv`, which ships with just a header until prices can be verified. Otherwise
the price is unknown. No George price server is contacted.

The auction estimate uses the lower of the lowest BIN and one-day median, or the single
available price. It deducts the BIN listing fee and claim tax using the auction listing
calculator. Duration costs are excluded. The market key groups all levels, so a level 1
pet with zero XP makes the fairest comparison. On Ironman, Stranded and Bingo there is no auction to compare with: only George counts. A trained pet may fetch more. Its tooltip
explains the level mix and its panel marks the estimate as rough. Held items and skins
get separate warnings with names and available values. We add neither to George's offer.

The George panel shows the offered pet first, then carried pets ranked by George minus
AH net, highest first. Unknown George prices come last. Inventory snapshots pause inside
menus, so this list reflects the inventory at opening and may still include the offered pet.

### Settings

Without Shift the tooltip keeps quiet about the price; the panel beside George shows it.
All keys start with `items.george.`. The feature, `tooltip`, `panel`, `extras` and
`levelled` start on. Hiding the panel keeps learning active. Turn off `extras` to hide
the warnings or `levelled` to show only George's price for trained pets. Turn on
`show_unknown` (off by default) for a learning hint. `rows` limits carried pets to
6 by default (1–12). `min_gain_percent` defaults to 5 (0–50). A tie or an advantage
below that percentage of the smaller payout reads “About even”.

### Values and triggers

While the menu is open, `items.george_known` counts learned keys on this profile.
An unambiguous offer sets `items.george_offer`, `items.george_ah_net` when available,
`items.george_best` (`george`, `auction`, `close`, `unknown`) and `items.george_gain`
(absolute difference in coins, zero without a comparison). Closing or disabling clears them.

- `items.george_offer_seen` (`pet`, `coins`, `known_before`) fires on the first read per
  opening and whenever the key or amount changes.
- `items.george_price_changed` (`pet`, `old`, `new`) flags a difference from the prior
  learned price or, on first learning, the bundled price.
- `items.george_better` (`pet`, `gain`) fires once per opening when George wins by the threshold.

### Not verified yet

Use `/sbu record` at George with a level 1 pet and a levelled pet carrying an item.
Offer each and take it back. **Never accept.** Check the title, page count, offer slot,
exact wording and number format. Compare offers by level, held item, Tier Boost and skin.
Whether George returns the item or skin on sale remains unknown. Taking the pet back
cannot prove what happens on sale.

### Not done yet

**George's price table stays empty for a licence reason.** The one published table is
`constants/george.json` in NotEnoughUpdates-REPO. That file carries its own licence, CC BY-NC-SA 3.0
(from the wiki), which rules out commercial use and wins over the repository's MIT. SkyHanni reads that
same file, Skyblocker asks its own server. We ship neither, so prices come from your own offers. A
recording of George's menu with each pet and rarity would fill the table with our own data.
The feature never clicks, accepts or sells anything.

### Pets for the Taming cap (`items.george.taming`)

George's menu lists the pets he still wants to raise your Taming cap from 50 to 60. A second card there
shows each one with the cheapest way to it, cheapest first:

- **have** means a spare at level 30 or below in your inventory or on a Pets page opened on this profile.
  George keeps the pet. The card prefers the exact rarity, then the lowest higher spare through Mythic.
  It counts each spare once and names the starting rarity when it differs. Higher rarities still need a live check.
- The card compares auction listings through Mythic, crafts and coin shops. It checks the starting pet's
  recipe even when Kat will raise its rarity. An opened recipe page takes priority over this profile's
  collection and Slayer levels. An unread requirement still allows the craft.
  For material shops it counts only Oringo's confirmed Legendary during an active Traveling Zoo.
  His other two offers vary. On Ironman, Stranded and Bingo, materials use NPC sell values and auctions stay out.
- A lower copy can go through Kat. `Epic 10.1M · Kat ×2, 7d 1h` includes both full fees and materials.
  Each total adds up the waits because Kat takes one pet at a time. Rock stays out of Kat's routes
  until the catalogue has the Andesite Chunks required since patch 0.28.
- An unpriced pet shows its shop source when known, such as **Rift** for Rift Ferret, or **no price**.
  Without a market a known missing requirement can appear here instead, such as **Needs Mushroom III**.
  A `+` after the total means at least one cost is missing.

Taming XP keeps counting above the cap. Your Skills tells how much, and the table of XP per level (4.3M for
51, then 0.3M more each) gives the **levels waiting**. Hover Taming in Your Skills to see them and what the
cheapest pets for them cost. The pet list and its place (slot 41) come from SkyHanni's reader, not our recording.

## Pet Exp Sharing

Open Pets → Exp Sharing. The panel shows the last level and share rate for each filled slot.
Slots two and three need Sharing is Caring. A corner × means off. An unreadable or
incomplete page leaves the previous complete reading intact. The save belongs to the profile.
The panel flags a maxed pet, a unique active match by name, level and rarity, or an earning pet
without the Exp Share item. Seeing Kuudra in Pets adds a reminder about its automatic share
on the Crimson Isle. It needs no slot.

Each Taming level up to 60 adds 0.2 percentage points. The held Exp Share adds 15,
Sharing is Caring adds 10 and each enabled Why Not More level adds 1. “At least” means
something is not read yet. Open Your Skills to add Taming and Attributes to add Why Not More.
An unknown election leaves the extra slots pending, and so does Jerry until Calendar and Events
shows whose perks he borrows. A quiet chat line names affected pets
when the perk changes, with a fresh baseline after a warp, profile change or gap in election data.

Add **Exp Share** below the pet card in the HUD editor. It shows earning pets from the last
reading. Hold details for disabled pets and missing inputs.

**Shared XP an hour.** While you play, each sharing pet's part of your skill XP is added up. The rate shows
as `~12k/h` until a look into the menu confirms it. Every look compares the sum with the exact XP the pets
gained, and the difference is kept per profile (apart for Diana's time) as a correction. When her perk starts or ends,
XP so far keeps the old correction and that stretch teaches nothing. So pet items,
the Pet XP Buff and whatever a patch changes need no table of ours, and the `~` goes. Each pet shows what it
gained since the look before and how long its next level takes. `items.exp_share_xp_per_hour` holds the sum.
A pet's own skill comes from `api.item.PetSkills` (`pet_skills.tsv`), built with
`python3 -I tools/recipes/build_pet_skills.py <NEU checkout>` from NotEnoughUpdates-REPO (MIT, notice beside it),
with nine pets it leaves out (Hedgehog, Mole, Spinosaurus and others) added in that script.

**Live check pending.** Record both perk states to confirm slots 30–32, locked cell text,
whether pets remain there after Diana, any rate in the lore and what happens with Kuudra in a slot.

## Pet leveling profit (#580, `items.pet_leveling`)

Hover a pet in inventory, menus or the Auction House for estimated profit and coins per pet XP
from level 1 to 100. Shift shows buy and sale prices, lowest BIN, one-day median and fees.
Golden, Jade and Rose Dragons also show 100 → 200 on Shift. Below the cap, see XP left and,
when the active pet matches and has a measured rate, time to max. At the cap, see net proceeds.
Missing level 100 prices hide the normal tooltip addition. Shift explains the gap, except in
the Shift-only Pet XP view when neither side has a price for a level-100-cap pet.

The plain key buys the cheapest copy at any level at live lowest BIN (one-day median fallback).
Counting all XP from level 1 makes the rate conservative. For a plain pet sale, use the lower
of live lowest BIN and the one-day median for `+100` or `+200`, or the available one. A `~`
before profit means no sale median yet. The second dragon step starts at the guarded level 100
price before fees. Sales subtract the BIN fee and claim tax as George does. For example,
a 46M lowest BIN and 45M median give 43.65M net after 900k and 450k in fees. A 1M purchase
leaves 42.65M, or 1.68 coins per XP for a Legendary Blue Whale.
The buyer at Fann sees a separate comparison. With those same live offers, 45M extra divided
by 25,353,230 XP is 1.77 coins per XP before fees.

The Pets card ranks unfinished pets on this page by return per remaining XP. Prorating gain
over the remaining fraction gives the same rate as full gain divided by the rarity's full XP
curve. More accumulated XP wins ties. Picks ranks priced entries from `pet-leveling.txt`
by coins per pet XP too. No pet gets an XP factor: patch 0.28 (2026-12-08) replaced Reindeer's 2× and
Diana's +35% with Pet Growth, and how its sources add up is not confirmed yet. Picks lists only pets that earn something.
On Ironman, Stranded and Bingo there are no prices and no profit, because a pet cannot be sold there.

### Settings

Under `items.pet_leveling.`, `enabled`, `tooltip` (its lines wait for Shift), `picks` and `maxed_chat`
default on. `panel` defaults off: Menu value has that side of the Pets menu. Each section shows up to `rows` (6 by default, 1–12). `maxed_title` defaults off.
`levels` (off) adds the line below for levels from `levels_from` (80 by default, 2–199).
This is a SAFE, display-only SkyBlock feature.

### Level lines

Hypixel already prints each level in chat. With `levels` on, a level from `levels_from` up is also one
small line above the action bar for three seconds, which adds what the chat line leaves out:
`Blue Whale 90 · 13.7M XP to 100 · 4h 34m`.

- **XP left** counts from the start of the new level, so it may be slightly high after a big gain. It
  needs a certain rarity: the active pet's, or that of a pet seen in one rarity only (inventory or Pets).
  A type seen in two rarities, also after a Kat upgrade, shows no XP unless it is the active pet.
- **Time** appears for the active pet once its XP rate is measured.
- **Several gains** within three seconds (Exp Share, fast leveling) share the line, newest last and one
  entry per pet type: `Bee 12 · Blue Whale 41`. XP left returns when one pet is alone on it.
- **The maximum** never gets this line. It stays with `maxed_chat` and `maxed_title`. Golden, Jade and Rose
  Dragons end at 200, so their 100 is an ordinary level, also under the name "Golden Dragon Egg".

### Values and triggers

- `items.pet_leveling_active_gain` and `items.pet_leveling_active_per_xp` cover level 1 to cap.
  `items.pet_leveling_active_xp_left` uses active level and percentage. Unknown values are absent.
- `items.pet_leveling_best` and `items.pet_leveling_best_per_xp` give the leading pick and rate.
- `items.pet_maxed` fires once per pet name per 60 seconds with `pet`, `type`, `tier`, `level`,
  `net` and `gain`. Unknown tier is empty and unknown amounts are zero. The local chat line
  shows net proceeds when known and gain over level 1 when available. The plain level-up line
  must name the active pet or a type seen in inventory or Pets. Active rarity takes priority,
  then the highest-level copy seen. Up to 200 tiers persist per profile in the `seen` label, and
  the types seen in more than one rarity in `mixed`.

### Not verified yet

Use `/sbu record` for a level-up and one reaching 100. Check plain text, a skinned pet's ✦
and other mods' rewrites. Record /pets to check slot `petInfo` for `exp` and `tier` and check
the card beside tooltips. Check the wording for an unhatched dragon (with or without "Egg") and
for pets leveled by Exp Share. After the data release, verify Picks' `+100` keys against level 100
Auction House listings.

### Not done yet

The manager owns the data repository update. Estimates exclude candy use, Tier Boost, held
items and skins (George warns about extras), Kat costs and mid-level purchases needing
per-level prices. Picks lives in the menu without a chat command. No changes to
`items.pet_xp`, `items.george`, `everyday.pet` or `items.value`.

## Pet upgrades at Kat (`items.kat_upgrade`)

Hold **Shift** on a pet that Kat can raise, in any menu or your inventory. Every line it can have (a pet shows the ones that apply):

```
Kat: Legendary for 498.5k coins · 7d
+ 64 Enchanted Raw Fish · 12 in sacks
With items: 562.5k
Needs Taming 20
Level 100 becomes 96
Upgrade, then sell: +1.2M (170k a day)
```

- **Coins** include the 0.3% discount per pet level, so a level 100 pet pays 30% less. Materials stay the same.
- **Sacks** come from Sack contents. Green means enough lie there.
- **With items** adds Kat's discounted coins to every material at Bazaar instant buy, then lowest BIN
  if the Bazaar has no price. Even items in sacks have value because you could sell them. The line needs
  at least one material and a price for each.
- **Buy one instead** appears when the finished rarity costs less than the whole step. Use the higher
  of lowest BIN and one-day median, or the available one. A `~` means no median. At levels 2–19 the
  comparison assumes the replacement starts at level 1 and says so. From level 20 on, skip the suggestion
  because Kat preserves the pet's XP. A cheaper purchase replaces the loss line on a level 1 pet.
- **Taming** shows only when the level last seen in Your Skills is too low (1, 5, 10, 20, 25 by step).
- **Level** shows when the same XP makes a lower level in the next rarity.
- **Upgrade, then sell** compares two sales after auction fees, minus coins and materials. It takes the lower of
  lowest BIN and one-day median for the upgraded pet and the higher one for the pet you give up. `~` means the
  upgraded pet has no median yet. Only for level 1 pets: prices are for a pet of any level and say nothing about a
  trained one. Without a price for every material there is no profit line, and none on Ironman, Stranded and Bingo.
- A pet with a Tier Boost only says to take it off: Kat refuses it.

- **+1 Pet Score** when the step makes the best copy of that kind better. Only once your pets are known, see below.

Values: `items.kat_waiting` (the pet that is done) and `items.kat_free` (after you collected one, until her menu is opened again).

**Next Pet Score reward** (`score`, on). The Pet Score Rewards icon shows the points left to the
next Magic Find. Turn the pages until their sum agrees with Hypixel's score. The best copy of each
kind counts once, Common 1 to Mythic 6, plus one at its cap (200 for some dragons). Kat keeps the
XP, so a maxed pet can lose its bonus. The pages survive warps and clear on a profile switch.

**Cheapest way** shows the total cost, number of pets and combined Kat time. The first three actions
come in order of coins per point. For each kind, compare stopping at every rarity. Combine at most
one choice per kind to minimize coins for at least the missing points, including overshoots.
If priced choices fall short, only the best single action appears. No priced action means no advice.

- Start with the best pet you own, a craft, a plain coin shop offer or lowest BIN. Buyers pay no
  auction fees. Skip offers with requirements, including Angler Marvin's Dolphin, and other currencies.
  A Common within 5% of crafting favors buying. The same recipe checks as George's card apply before
  adding Kat steps. A locked starting pet can still be bought or upgraded from a copy you own.
  Reading a collection or Slayer level updates the plan even with the recipe book turned off.
- **Longest Kat step** (`score_time`) allows one hour, one day (default) or any length per upgrade.
  Each step uses the level discount, Taming gate and full material value. Tier Boost blocks an owned
  copy and Rock upgrades stay out. On Ironman, Stranded and Bingo only crafts and Kat remain, with
  materials at known NPC sale value. A missing material price rules the route out.
- Widgets and rules can read `items.kat_score_missing` once the score agrees and a reward remains.
  A complete plan also gives `items.kat_plan_coins` and `items.kat_plan_pets`.

**Beside Kat** ("Pet Sitter") a list ranks the pets you carry by profit per day, because her one place is blocked
until the upgrade is done. A step shorter than a day counts as one day. Pets without a known profit follow with
their cost, then losses, then those she would refuse. **Best upgrades in Pets menu** (off, Menu value is on that
side) shows the same list for the pages looked at in this visit.

Hover a row in either list to see the materials, known sack counts, Kat's fee and the wait.
Click to put all the materials on the [shopping list](#shopping-list-itemsshopping_list). A ✓ means
another click takes that pet's share off. Coins-only steps, Tier Boost pets and steps above your
known Taming level have no click. Turning off Shopping list hides the marks and disables the click.

Where the steps come from: the recipe catalogue (NotEnoughUpdates-REPO). A pet must also say `Can be upgraded at Kat
in The Hub!`. In the live recording that line and the catalogue agree on every pet of three pages (`KatUpgradeTest`).
The Rock is left out: since patch 0.28 Kat takes Andesite Chunks for it and the catalogue has the old coins.

**Not verified yet:** the menu title (from Feesh), whether Kat's price equals ours to the coin, the Taming steps and the
level after the upgrade (wiki). Kiwi Shards, Kat Flowers and Bouquets are not counted, so the time is the longest it can be.

**Tell me after a fight that Kat is done** (on): when she calls on the Abiphone during a run or slayer fight, "Kat is done:
Guardian" is on the [card after it](settings-search.md#news-that-can-wait). Outside a fight her own chat line is enough.
Once per pet, also across warps; picking the pet up or opening her menu makes room for the next one. The two chat
lines come from Feesh and are not recorded yet. Without her contact there is no call, and the text of her tab line is
unknown, so there is no line then.

## Wasted pet items (`items.pet_item_fit`)

In the Pets menu, a yellow note under the held item says when it does nothing for that pet:

- **Exp Share on a maxed pet:** it only raises what the pet itself receives.
- **A growth boost or urn on a maxed pet,** while no pet earns shared XP. The boost of an active pet also feeds the
  pets in Exp Sharing (SkyHanni counts it that way), so with one earning there this stays silent. Before the
  Exp Sharing page was read for the first time the note is grey: "At max level this only helps Exp Share".

A yellow **!** marks the slot in place of the item's letters, on the pet that is out and on favourites (⭐).
**Mark every pet** (off) adds the rest. 200-level dragons count as maxed at 200.

The pet that is out, still levels and holds nothing gets one grey line with the boost for its own skill as an example.

Not judged: a boost for another skill than the pet's type. An Ammonite is a Fishing pet that many use for mining, where
a mining boost is right.

## Fann pet training

Open a training slot at Fann in the Hub and select a pet. **Level** predicts the final level.
**XP** counts only what fits below the cap and lists any waste separately. **Cost** divides
coins by useful XP. **Bits** shows useful XP per Bit. Free has no training cost or resale line.
For example, 3M coins and 500 Bits for 2.5M usable XP give 1.20 coins/XP and 5,000 XP per Bit.
With only 500k XP left, the same offer costs 6.00 coins/XP and gives 1,000 XP per Bit.

**Resale** estimates what training adds to an Auction House sale after fees, less Fann's
coins. It uses the level 1 to cap rate above, including negative rates. A `~` means the
sale has no one-day median. **Coins per Bit** divides that balance by the Bits spent. Compare
this with other ways to spend Bits. The card assigns no coin price to them. Missing
level prices (#585) hide both money rows. Without exactly one readable pet the card
uses the full promised XP for ratios and skips the level, comparison and resale estimate.

**Level 100 offer** appears with comparisons (`fann_compare`) when the two live lowest BINs are
known and the level 100 copy costs more. Divide the difference from the plain pet price by the XP
from level 1 to 100, even for dragons. Buyers pay the asking prices, so this uses neither seller fees
nor a sale median. Only a rate below the current training's coins per useful XP gets the accent.
No auction comparison on Ironman, Stranded or Bingo.

**Compared** lists the types you selected for this pet in game order and marks as **cheapest**
the lowest coin cost per useful XP. Changing pets or closing the menu (including to
enter days on a sign) clears comparisons. The training offer uses the displayed total
or daily XP times selected days. Until Specific Level uses daily XP times the duration
including partial days. The displayed discounts and bonuses already count.

**Needs recording.** Use the optional Hub step `fann` to check slots 15, 22, 24 and 33,
pet data, plain wording, the running training screen and whether Pet Growth or Taming
changes promised XP. The card stays hidden without an XP offer on slot 22.

## Tuning overview (#587, `items.tuning`)

Talk to Maxwell in the Hub. The card beside Thaumaturgy and Stats Tuning shows the largest
allocations first, with points and the bonus each gives. The spent meter and one hint show
whether to spend points, reopen the menu after auto-assignment or earn more AP. The Stats Tuning
button shows unspent points in gold, otherwise assigned points in white, capped at `999+`.

Stats Tuning supplies the points, bonuses and Load buttons saved for each profile. The reader
learns each rate by dividing the bonus by the points. Only Health, Defense and Speed have
documented fallback rates (5, 1 and 1.5). In Thaumaturgy it looks for `Your tuning:` in any
slot. Rounded bonuses carry a `~` and never replace a fresh, precise bonus.

The selected template is highlighted green. Hover Load to compare the template with your
current points, for example `Strength 34 → 0`. Unchanged entries share one row. When the lore
has names alone the card lists them with “Points not shown here”. The hover uses the menu panel
beside the tooltip. An optional HUD card below Accessory Power shows up to four bonuses and
the unspent count. It starts hidden and stays out of the Rift.

Loadouts shows the current tuning as `Your tuning:`, which refreshes the split without
a visit to Maxwell. A loadout's own page names its template. Once Stats Tuning and that page have been
seen, hovering the loadout lists the template's stats (`items.tuning.loadouts`).

[Accessory Power](everyday.md#accessory-power) supplies totals, the next AP threshold, the only
unassigned alert and the auto-assign flag. A menu count takes priority. A `~` on the chip
means an estimate and “Open it once” means unknown. Without Accessory Power the overview still sums the
stat slots and uses the menu's unassigned count, but cannot detect auto-assignment.
`items.slot_text` still owns both the stat and summary numbers inside Stats Tuning.

### Settings

`items.tuning.enabled` and its five options `panel`, `hover`, `highlight_template`,
`button_text` and `loadouts` default on. In Maxwell's Thaumaturgy menu the card steps aside for Power Stones. Control alerts with `everyday.magical_power.unassigned_alert`.

### Values and triggers

`items.tuning_assigned` sums the last split. `items.tuning_unspent` uses the menu count,
then Accessory Power's count, then total minus assigned while fresh. `items.tuning_unspent_exact`
distinguishes measured counts from estimates. `items.tuning_bonus` lists bonuses by allocation
and `items.tuning_top_stat` names the largest. `items.tuning_templates` counts Load buttons,
`items.tuning_selected_template` gives the selected slot when known and `items.tuning_stale`
flags auto-assignment. Reopen Stats Tuning to refresh the split.

After the first reading per profile, rules can use `items.tuning_changed` (stat key, before,
after, delta) and `items.tuning_template_selected` (slot, previous or -1).

### Not verified yet

Use the optional Hub step `tuning` and `/sbu record` at Maxwell to check:

- The slot holding `Your tuning:` and the exact line shape, such as `+34❁ Strength`.
- Whether the button says `Unassigned Points: 3!!!` or uses another form.
- Stat names and icons, `Stat has:`, `You have: … + …`, decimal Speed and Crit Chance, and zero stats.
- Whether `You are loading:` includes amounts, where `Currently selected!` appears and what an unbought template shows.
- The auto-assign chat line and menu immediately afterward, plus any dungeon or Rift differences.

### Not done yet

An optimiser based on player goals and API profile-viewer
tuning are outside this feature. It uses a HUD card in place of scoreboard lines. It is
display only and will never click or spend points. Accessory Power and Slot Text are unchanged.

## Accessory helper (#926, `items.accessories`)

Open `/accessorybag` and visit each page. The side card ranks ways to add Accessory Power (AP, called Magical Power until patch 0.26.1).
Numbers on slots match the ranking. Hover a grey dye or an upgrade to compare tiers and
read Hypixel’s instructions. A × marks a lower tier owned alongside a higher one. The card
shows their combined sale value when all prices are known. Outside the bag, tooltips flag
ownership and higher tiers, or show the gain and purchase rate for a new item or upgrade.
Partial scans can miss ownership. Changing the sort or page count starts a fresh scan.
An accessory seen on two pages (it moved since the older page was read) is ranked once, where it was seen last.

Skyblocker’s AccessoriesHelper.java confirms the grey dye rule. Hypixel supplies the missing
names (including transferable Rift items), upgrade hints after the long spacer, per-item
`Accessory Power: +N` and used/total slots. The public item list resolves names, tiers,
origin, transfer and recombination flags. An omitted accessory tier counts as COMMON.
Owned power takes priority over rarity estimates. Forecasts double Hegemony. Special and Very Special give none, and the
Rift Prism counts as the Rare it is, since patch 0.27.3.

`accessory-upgrades.json` derives from the MIT NEU recipes in `recipes.json` (notice kept)
and Hypixel’s public item list. Rebuild with
`python3 -I tools/recipes/build_accessories.py <items.json>`. Keep the NEU revision in the
generator and the 180-edge test in sync with the snapshot. Chains only price known steps.

For each missing family compare every direct purchase with buying a base and crafting up.
For an owned item with a hint compare crafting with buying higher and selling the old one.
Crafting keeps a recombobulator, buying a higher tier or trading at an NPC does not, so a recombobulated
accessory gains by its raised rarity only on the crafting route.
Buy at Bazaar instant buy, then lowest BIN. Sell after Bazaar tax (`items.sell_method.tax_percent`) or auction fees. Craft costs include coins
and every other input. The generated `extraCopies` map prices additional copies of the starting
item for 20 recipes, including Master Skulls. Eligible recombs compete per item at the Recombobulator 3000 price.
The cheapest coins per AP wins. Unpriced gains follow by descending AP. NPC profiles
(Ironman, Stranded and Bingo) see AP and how-to text without market prices.
The plan takes affordable steps in order, reserving a free slot per missing family.
Without a slot reading it only plans upgrades and recombs. This greedy estimate assumes
the old item sells at its quoted value.

| Setting under `items.accessories` | Default | Effect |
| --- | --- | --- |
| enabled | on | Read the bag and offer advice |
| panel | on | Side and hover cards |
| tooltip | on | Status outside the bag |
| marks | 5 | Rank count, 0–10, zero hides marks |
| rows | 6 | Candidate rows, 3–12 |
| budget | 0 | Coins up to 100 billion, zero uses the purse |
| include_recomb | on | Compare recombobulation |
| show | all | What the card and the slot numbers list: all, new or upgrades. The switch on the card changes it |
| click | market | A click on a row searches the item in the Bazaar or Auction House (one command), or asks to open its wiki page |
| alert_per_mp | 0 | Whole coins per AP, zero disables alerts |

| Value under `accessory.` | Meaning |
| --- | --- |
| missing | Grey dyes after a complete scan |
| upgradable | Owned items with hints |
| duplicates, pages_unread | Positive counts only |
| free_slots | Capacity less used slots |
| best, best_mp | Top label and gain |
| best_cost, best_coins_per_mp | Top price and rate when priced |
| plan_mp, plan_cost | Gain and coins when a plan fits |
| not_enriched | Legendary and Mythic accessories without an enrichment, on the pages read |

| Trigger | Fields | When |
| --- | --- | --- |
| `accessory.cheap_mp` | name, mp, coins_per_mp | A market refresh takes the best rate across the threshold from above, once per candidate per hour. First readings and world or profile changes stay quiet. |

### The Accessory Power page (`/sbu ap`, #1659)

**What to get next** on the card in the bag, or `/sbu ap`, opens a full page: a list on the left, everything about the chosen piece on the right.

| Tab | What stands there |
| --- | --- |
| Best value | What can be done now, cheapest coins per AP first: what the purse (or the set budget) pays for, then what to save up for, then what needs a free slot, then what is still locked, nearest first |
| Most AP | The best end of every line, most AP first, whatever it costs |
| To earn | What coins cannot buy: Rift finds, quests, contacts for the Abicase |

The details name the gain, the price per AP, **Buy or craft** with what the cheaper way saves, what has to be unlocked and how far the player is, every
material with what is already held and what is still to buy, the crafts in order, and the tiers of the line. **Cheaper once unlocked** says when a collection would
make the piece cheaper than buying it today. The buttons do one thing each: wiki, shopping list, Bazaar or Auction House, recipe, the way to the seller.

How it is worked out (`AccessorySteps`, `AccessoryRoutes`):

- A line may jump: Talisman to Artifact at once when that costs less per AP than the Ring first. Later steps of a line assume the earlier ones are done.
- Every material is bought or crafted, whichever costs less, down through the whole recipe. The order counts
  every material at its price; **Still to buy** in the details takes off what the player holds.
- A craft the player has not unlocked is never the advised way. Its needs come from the collection and slayer menus. A menu nobody opened makes a need
  **unknown**: the row says "Check …" and the top line names the menus to open. Unknown is never treated as locked or as done.
- Crafting keeps a recombobulator, buying does not, and the gain counts that.
- On Ironman, Stranded and Bingo there are no market prices: the order goes by what is ready and what is held.

`AccessoryStore.READING.join(ctx)` gives other features the same result (the damage page uses it). The page itself is a `RankedPage`
(experimental, `api.ui`), which any feature can open through `RankedPages`.

Limits: the needs of trophy fish and frogs and of Melody's Hair are always unknown, Heart of the Mountain is only known while a mining feature runs, and the
price of more bag slots is described but not part of the order.

### Not verified yet

- Are all missing items grey dyes on one-page bags and in other sorts? Does Hypixel show the lowest tier or its suggested next tier?
- Does every hint indicate an upgrade, including Organ Donor and `No-hints-here!`?
- Does an inactive duplicate show positive power, zero or no power line?
- Does an NPC trade or the forge keep a recombobulator? Crafting does (reported on the Hypixel forums).
- Does the slot counter always exclude dyes? The recording shows 129 owned, 129 used and 34 dyes.
- Is the Abicase +19 contact-based?
- Do all Legendary and Mythic accessories take an enrichment? Rift Prism is left out, Special ones are not counted.

### Not done yet

**Full bag.** Upgrades and recombobulators come first. New accessories follow under **Needs a slot**, without a rank number on their grey
dye, and `best` and the price trigger only name what can be done now. What Jacobus asks for more slots is left out: his menu is in no recording.

**Rows.** Point at one to compare its tiers and light up its slot in the bag. The list turns to its next rows on a click on
`1–6 of 43 · more`. On NPC profiles a click asks to open the wiki page set in Wiki lookup. **Not enriched** names what has no enrichment.

No advice on which enrichment to take, milestone pricing, contact forecasts or accessory reforges. Power Stones belong to
`items.power_stones`. Follow up by sharing the AP table through the API and letting everyday read the bag header total.

## Power Stones (#626, `items.power_stones`)

At Maxwell, hover a power to see gains in green and losses in red against your selected power.
Hold Shift for totals. A star marks stats with a unique bonus. The comparison sits beside the
menu and leaves the tooltip alone. Without a known baseline the card shows totals.

The Power Stones card shows your top three stats, the best learned power for your focus and its lead,
plus favourites and their focus values. Auto uses your largest scaled stat before unique bonuses.
Visit each page to fill in the book for this profile. The mod reads selection from
`everyday.magical_power` and uses the guide and selectable powers to identify learned powers.

When Accessory Power changes, the mod multiplies scaled stats by the new multiplier divided by
the recorded one. It keeps unique bonuses fixed and marks estimates with `~`. Reopen Maxwell
for fresh numbers if AP was zero or unknown when the page was read.

In the Power Stones Guide, hover a missing power for the stone, price for nine, Combat
requirement if shown and focus comparison if known. The panel counts learned and missing
powers across visited pages. It shows the cheapest priced power and a total only when all
missing stones have prices. The three cheapest are listed, in plain colour, because cheap is no advice: click one to open the Bazaar on its stone
(`bazaar_click`, on), one command per click. Each quote uses Bazaar instant buy first, then lowest BIN.
A stone without a quote shows no price row. On a profile without a market there are no coins: the hover card says `9 stones · 4 in sacks`,
`in storage` or the mob that drops them, where known. Slot Text still owns the learned marks.

### Settings

Under `items.power_stones`, the feature, `panel`, `hover`, `highlight_favorites` and
`guide_prices` start on. The last switch hides prices on the cards. Set `focus` to `auto`
(default), `health`, `defense`, `strength`, `crit_damage`, `crit_chance`, `attack_speed`,
`intelligence` or `speed`. Enter comma-separated power names in `favorites` (empty by
default, any case). No click is intercepted. The optional HUD card starts hidden.

### Values and triggers

Under `power_stones.`, `learned`, `total` and `missing` count guide entries. `missing_cost`
requires complete prices. `cheapest_missing` names the cheapest priced missing power.
`focus` gives the resolved stat key, `best` the leading learned power, `best_lead` its gain
over the selected power and `favorites` the comma list. `power_stones.learned_new` fires
with `name` only when a previously missing power becomes learned.

### Not verified yet

Record the Hub step `power_stones`. Check `stats_header`, `unique_header`, `stat_line`
(including icons, spacing and percentages), `tier`, `select_hint`, `read_mp` and
`combat_required`. Confirm whether normal stats exclude unique bonuses. Check whether
a tiered power without stats, selection or a select hint is locked, including Combat gates.
Confirm guide item names, stone count prefixes and pages.

### Not done yet

Powers in Loadouts.

## Reforge advice (#631, `items.reforge`)

Hold Shift on gear. The line says one of four things, and nothing when there is nothing sure to say:

- `Reforge: Fierce → Ancient +15 Strength, +6 Crit Damage` (blue): what is better. With Shift one more line: what it
  costs and needs, and the names of the next ones (`2.1M · Mining 30 · stone · or Renowned`). The card at the Blacksmith
  lists every choice with its stats.
- `Reforge: Ancient · good for damage` (green).
- `Reforge: none · Trashy · Mining 5 required` (yellow): your Mining level opens nothing for this piece yet.
- `Reforge: Renowned · …` (grey): only what the stone does besides its stats, no advice.

**Advice is right or silent.** `ReforgeVerdict.of(item, prices, mining, cata)` is the one place in `features/items` to ask whether a
reforge is fine and what is better (`FITS`, `BETTER` with the options best first, `UNSURE`).

- **What a piece is for** comes from its own stats without the brackets (books, reforge, gems, stars), so a random roll does not
  count. Bows, farming tools and rods have one job. Mages and tanks are recognised by id, because many sets carry Intelligence or
  only Health and Defense (an id prefix must not catch a weapon of the same name: Zombie Soldier is a set and a Cutlass). Utility weapons, plain early armor, pest gear, Blossom and the like get no advice.
- **What fits a job** is our own list from the guides, `data/items/reforge_jobs.tsv`, with the page named per row: the best stones, the
  good rolls, and what somebody picks for another reason (Crit Chance, a second stat). None of those is ever called worse.
- **A stone on the piece stays.** No basic roll is suggested over it, and another stone only where the list says the one on it is a
  step (Bustling to Mossy, Moil to Moonglade, Blooming to Rooted). With a stat of your own as `focus` another stone has to win by a
  quarter in that stat, and only over a stone that does nothing besides its stats.
- **Stones are suggested from Epic up**, and not on items with a reforge of their own (Midas, Blaze daggers).
- **What a stone does besides its stats** is in `data/items/reforge_bonuses.tsv` (62 of the 93, after `reforgeAbility` in
  NotEnoughUpdates-REPO, MIT). Two grow with a number we can read: Ancient gives +1 Crit Damage and Withered +1 Strength per Catacombs
  level (our recordings: +24% and 170 + 24 at Catacombs 24). The level is read from the brackets of an Ancient or Withered piece you
  wear or hold. Until then Ancient names the bonus instead of a wrong loss, and Withered is not suggested; it is from Catacombs 32.
  With the level known, such a stone is only called better than a good roll when its numbers are no lower: Ancient gives up
  Fierce's Crit Damage and has it back from about Catacombs 14.
  The rest depends on the place, the mob or the moment (Heated, Glacial, Coldfused, Thorny and so on) and is never counted.

At the Blacksmith the card names the roll to aim for and lists what suits the piece, stones apart. With a stone on the piece it only
warns in red that a roll replaces it, and says when the stone is good. The Hex mixes both and marks a visible target stone blue.
The card names the best five of each kind, with "+n more"; reforges with the stats the item already has are left out.
Green marks the target on the item. The warning estimates the stone price alone. Nothing clicks, cancels or hides chat.

**Without a market** (`prices.valuation` NPC, as on Ironman) stones have no coin price. The line says `2 in sacks`, `1 in storage` or
the mob that drops the stone, where our source table has it.

Without a clear job the card lists everything by the stat in its corner and wants nothing. Damage is a
simple sum. **Health and Defense** (`ehp`) are weighed by what they do for you (#1731): one Defense is worth Health / (100 + Defense) Health, from the numbers in
the action bar, so 1.7 Health at 1,000 Health and 500 Defense. The card says the rate. Before your numbers are known, Defense counts like Health, and the card says that. Options with equal scores sort by lower total cost, unknown last, then name.
Missing or unknown modifiers start at zero. Pets and accessories are excluded.

The bundled `data/items/reforges.tsv` is built with `python3 -I tools/recipes/build_reforges.py <NEU checkout>`
from NotEnoughUpdates-REPO (MIT): all 50 basic reforges and 93 stones, what each goes on, its stats by rarity up to
Divine and the Mining level from the stone's lore (at least 5, which every reforge needs since patch 0.28). The wiki
tables it replaced were behind the game: Calcified and Festive in our recordings have NEU's numbers. The wikis still
list more for Odd at Common and Uncommon; NEU's numbers stand until seen in play.
Application fees come from [`reforge_fees.tsv`](#estimated-value-parts-itemsvalue-issue): since patch 0.27.2 they
follow the stone's rarity, not the item's, and a basic roll is 500 coins.
Special and Very Special use Mythic stats. Divine needs an explicit cell.
Unsupported rarities and known unmet Mining levels show warnings.
Stone totals use Bazaar buy, falling back to lowest BIN, plus the application fee.
A question mark means a missing quote or fee. Apply stones at the advanced Blacksmith,
Malik or The Hex. Basic prices are per roll. Successful rolls use the button price when
readable, otherwise 500 coins, the price for every item since patch 0.27.2. The estimate assumes equal independent odds, so
nine available basic rolls imply nine attempts on average.

### Settings

Under `items.reforge.`, `tooltip`, `panel`, `highlight`, `stones_at_blacksmith` and
`warn_stone_overwrite` default on. `rows` defaults to 3 (1–8). Choose `focus` from
auto, damage, ehp or an individual stat. Set `target` to a name or modifier, ignoring
case. Empty picks the right roll at the Blacksmith and the best overall at The Hex. Click a reforge on
the card to aim for it with this one item, and click it again to go back. The click wins over `target`,
needs an eligible reforge and lasts until the game closes.

### Values and triggers

Under `reforge.`, `item`, `current`, `best`, `best_gain`, `best_cost`, `focus` and
`rolls_expected` clear on close. `rolls` and `coins_spent` persist until a different
item UUID (item ID if unavailable). `rolled` sends item, from, to and coins.
`target_reached` sends item, reforge, rolls and coins. `stone_overwrite` sends item and
reforge once per item session.

### Not verified yet

Record Hub step `reforge` for both titles, Blacksmith 13/22 and Hex 19/48, the Hex
layout, final button line, coin line, success and wait messages, and repeat rolls.
Check whether the normal Anvil uses Reforge Item. Mining requirements beyond the
table are unknown. Your Mining level (`skill.mining.level`) comes from [Skill XP](everyday.md#skill-goals) once it has read
Your Skills, the tab list or the action bar; until then, or with that feature off, no reforge is ruled out by it.
Confirm modifier IDs and panel fit at smaller GUI sizes.

### Not done yet

Bonuses that depend on the place, the mob or the moment are named but not counted. Which stone suits a piece without a clear job,
mining equipment (Royal, Blazing or Oxidizing) and pest gear is left to the player.

## NPC shop resale (#603, `items.npc_shop`)

In Agatha's Shop and Miria's Shop, [Coupons](foraging.md#starlyn-coupon-shops) replaces
the Resale card while `foraging.coupons.enabled` and `foraging.coupons.panel` are on.
Resale still provides slot numbers, tooltips and values using its own per-trade calculation.

The Resale card ranks trades by profit for one click. The number on a priced slot takes
precedence over SlotText enchantment and pet levels in these shops. Hover for profit and hold
Shift for each cost and the sale source. The feature is SAFE, on by default and display only.
It excludes the Rift, Bazaar, auctions and Community Shop from the ranking.

The reader requires `menu.npc_trade.click` (trade or buy), or `menu.npc_trade.short` ("You can't afford this
upgrade!") on an item with a price, since upgrade menus use that line too. It reads after the last
`items.essence_cost_label` (Cost or Cost:) until a blank line or click prompt.
`menu.npc_trade.cost_coins`, `.cost_currency` and `.cost_item` cover coins, named currencies
and materials with quantities on either side. Names resolve through the item list.
`items.essence_cost` maps to the corresponding Bazaar essence product.
`items.cookie.bits_cost` leaves the entire trade to [Bits](everyday.md#bits) for its coins-per-Bit line.

Profit is the displayed stack’s net resale minus coins and what selling the materials would
earn. Both sides use the same mode. Instant uses Bazaar instant sell, then for auction items
the lower of lowest BIN and the one-day median. Offer uses the Bazaar sell offer or the
one-day auction median. Either auction quote works alone. Bazaar tax comes from
`items.sell_method.tax_percent` (125 basis points by default). Auction estimates deduct
listing and claim fees. NPC sell is the final fallback without fees.

Missing prices never count as 0. Only complete trades get profit, and one line counts the trades without a price. For a single material,
divide net resale less coins by the quantity to see the return per unit, even for Copper
or medals. When one of several costs has no price, that one gets what is left after paying for the others.
The card highlights the best return when a majority of trades use that material.

A shop with its own currency is ranked by rate, not profit: one without any price (Copper, Pelts), or one the item
list calls soulbound (Fishy Treats at Lukas the Aquarist in the Year of the Seal, for which an NPC pays 500). Its card
says **Coins per Fishy Treat** and lists the best rate first, in green, with extra materials and coins already paid and
how often you can buy it now. A rate no better than what an NPC pays for the currency itself is red, and an item
nobody sells says `no price`. Slots, tooltips and values keep the profit, with the currency at its NPC price.

### Settings

Under `items.npc_shop.`, `enabled`, `tooltip`, `slot_text` and `panel` default on.
`rows` defaults to 8 (1–20), `price_mode` to `instant` (also `offer`) and `min_profit`
to 10,000 (0–100,000,000). Smaller gains and losses use neutral colours. `stock` defaults to on.

### Stock on hand

A tick in the slot's corner marks a trade you can pay now, and the card adds how often (`buy 3`).
The tooltip says **You can buy 3** or **Missing 20 Green Candy**. Shift adds what you hold to each cost.
It counts the inventory, the sacks, the purse, Brass and essence, and follows the inventory while the shop is
open. A rounded sack count shows `~`. With sacks not yet read, too few in the inventory proves nothing, so
no shortage is claimed. A currency without a known balance leaves the trade unmarked.

Currencies that are no items are counted too, and the line says how many you have: **You can buy 3 · have 7** or
**Missing 2 Economy Safari Tickets · have 1** (#1504). With several costs the count stands beside its own currency. Safari Tickets, medals, Pelts, Carnival Tokens and Kernels come from the
icons of the open shop (`menu.npc_trade.balance`, `menu.npc_trade.ticket_sign`), Gems, North Stars and medals also from what
the mod already knows. Icons without a SkyBlock item, such as the tickets themselves, get the line and the tick only for
trades that cost such a currency.

Ironman, Stranded and Bingo profiles value both sides at NPC prices, since nothing can be resold to players.

### Values and triggers

While at least one trade has a profit figure, `items.npc_shop_name`, `items.npc_shop_best`,
`items.npc_shop_best_profit` (possibly negative), `items.npc_shop_profitable` (at threshold
or above), `items.npc_shop_priced` and `items.npc_shop_trades` describe the open shop.
They clear on close, as does `items.npc_shop_affordable` (trades you can pay now). `items.npc_shop_profit` fires once per opening when the best reaches
the threshold, with `shop`, `item`, `profit` and `profitable`.

### Not verified yet

Record Fear Mongerer, Junker Joel and Terry on 26.x. SkyHanni confirms the generic forms.
Check each title (display only), Cost header, coloured Green Candy x80 suffix, 250,000 Coins,
click prompt and whether Bat Talisman shows x1. Lukas the Aquarist's costs are from NotEnoughUpdates-REPO and his
lore form from SkyHanni; nobody has played his shop with this card yet. Confirm the cost covers the whole displayed stack.

## Chocolate Shop (items.chocolate_shop)

Open `/cf` on any island, then open the Chocolate Shop. The card ranks the displayed stacks by
coins per million chocolate. It subtracts extra coins and materials from resale proceeds using
the Resale price mode and Bazaar tax or auction fees on both sides. Ironman, Stranded and Bingo
use NPC values. Missing prices and unreadable costs stay out of the ranking. The Resale card
steps aside for chocolate entries, including in mixed shops.

Point at a row to see how its rate comes about: worth, extra costs, gain, chocolate, how many you can buy and
what all of them bring. Its slot is outlined in the shop meanwhile.

**Hoppity's shop** starts over with every hunt. If you shopped there in an earlier year, one line a year can say so
once the hunt runs (`yearly_line`, off). Opening the shop answers it for that year.

Slot numbers show the rate, with green for the best positive return and red for a loss.
The card shows how many purchases fit your balance, the wait for one or the shortfall.
**Balance worth** is the most your chocolate can bring, as if the best entry could be bought again and again. The shop sells only
so many of each a year, so it says **up to**, and a row says for how many the chocolate is **enough**, never what all of them bring.
The amount menu narrows the card to the matching item when possible. Hoppity uses the same
ranking for chocolate entries. **To buy** counts click prompts across currencies. A missing
prompt could mean an earlier purchase or insufficient funds.

The balance is an estimate from your last `/cf` visit on this profile. The ~ includes production
up to the time limit. After that the estimate freezes and shows the reading's age. Without a
rate it uses the reading and its age. Matching purchase messages during shopping or within
five seconds of closing the shop or amount menu deduct chocolate. Reopen `/cf` to reset it.
The last page and wallet are saved per profile. The optional Chocolate HUD starts hidden.

### Settings

Under `items.chocolate_shop.`, `enabled`, `panel`, `slot_text` and `tooltip` default on.
`rows` defaults to 6 (1–15). Tooltips warn of losses and purchases using at least
`warn_percent` of your balance (50, range 1–100). `estimate_minutes` defaults to 30
(0–240, zero disables production estimates).

Both stops default off. Enable `guard` to stop a known resale loss or set `guard_percent`
above zero (0–100) for a share of your balance. Each stops your own click once in the
Chocolate Shop only. Click again within three seconds to proceed. The mod never buys or
sends anything for you.

### Values and triggers

`items.chocolate_balance`, `items.chocolate_per_second`, `items.chocolate_best`,
`items.chocolate_best_rate` (coins per million), `items.chocolate_worth` and
`items.chocolate_spent` remain available after closing when known. The estimate updates
on menu and data changes. `items.chocolate_guard_blocked` counts stops this session.
Only open menus set `items.chocolate_shop_open` (`shop`, `options`, `hoppity`),
`items.chocolate_affordable` (positive entries affordable once) and, at Hoppity,
`items.hoppity_to_buy`.

`items.chocolate_shop_read` fires once per opening with a known rate and carries `shop`,
`entries` and, when known, `best`, `rate` and `affordable`. `items.chocolate_guard_stopped`
carries `item`, `reason` and `count`. `items.chocolate_guard_confirmed` carries `item`.

### Not verified yet

Record the shop title, cost header, blank line, Chocolate spacing, extra materials, click prompt,
stock, already bought and unaffordable text, any shop balance and the fit beside tooltips.
Check `Shop Trading Options` and `To Chocolate Shop`, `Chocolate Spent:` in slot 50 and
the exact `You bought …!` receipt. A Sell Item or buyback slot can classify the menu as
`SELL`, bypassing both stops. Check Hoppity's shop and visitor titles, currencies and
bought or unaffordable text. Production elsewhere or offline and the factory's Max Chocolate
cap still need verification.

### Not done yet

Item scale. See [factory upgrades](#chocolate-factory-upgrades-itemschocolate_factory) for production advice.

<a id="stray-rabbits-and-hitman-itemshoppity_rabbits"></a>
## Stray rabbits and Hitman (`items.hoppity_rabbits`, #813)

A meal egg, Hitman egg or accepted Hoppity visitor starts a 30-second wait when
the factory is open. **Next stray within** shows the remaining time beside the menu even
with statistics hidden. Closing early restarts the wait on reopening. A stray,
expiry, island change or profile switch clears it. The countdown never sounds or
blocks clicks or closing. The existing appearance sound has its own setting.

Open `/cf` on any island. A stray in the top three rows gets one sound and a highlight.
The panel shows catches, escapes, chocolate and its equivalent production time, then golden
kinds, eggs to claim, open slots, the next slot timer and the next factory milestone.
It omits unknown rows. A visible replacement lasting a second counts as an escape. Closing
the menu or switching worlds or profiles discards the watch. Catch totals and golden kinds
are tracked per profile, with the current session shown in the panel.

The Hitman menu shows live slot prices. Each Hitman egg message removes one waiting egg
and rests its slot for 20 minutes, after those already resting, until the next reading. Open slots exclude held eggs and slots still cooling, rounded up
at one slot per 20 minutes. The Hitman Cooldown attribute (Rabbit Mafioso Shard) cuts that by 2.5% per level, to 15 minutes at X, once the
[Attribute Menu](foraging.md) showed your level. During Hoppity's Hunt a small line appears when the final
cooldown ends with eggs waiting, unless you're already looking at Hitman.

<a id="hitman-slots-after-the-last-look"></a>
**After the last look** each meal egg that is replaced without a find takes one open slot off, as the
[guide](game/guides/hoppity.md#hoppity-and-the-hitman) has it. When the last one goes, one line: `Hitman is full · eggs from now on are lost · /cf`,
after a run or boss fight as `Hitman is full · /cf`, and not at a login later than five minutes. `Hitman should be full` and `about` stand for eggs
somebody may have found while this game was not running on the profile. The next look into `/cf` replaces all of it. A look from before
the end of the last Hunt says nothing about free slots any more, and its eggs count as `at least`. With Hoppity eggs off nobody follows the
eggs, so the same goes for a look from before the last replaced egg of the running Hunt.

Not checked live: that an egg goes to him at the moment it is replaced, and whether the extra eggs of the Rabbit Godfather Shard take slots
too (then he is full earlier than we say). In a co-op we count your own finds.

Open both milestone menus to learn their requirements. Claimable rewards light up.
Factory targets use all-time production, shop targets use spending from Chocolate Shop.
The estimate shares `items.chocolate_shop.estimate_minutes` and stops advancing at that
limit. A small line marks a newly reached factory target or a newly seen claimable reward.
Returning after a timer expired or a target was reached produces no catch-up alert.

### Settings

Under `items.hoppity_rabbits.`, `enabled`, `highlight`, `slot_text`, `hitman_line` (ready or full)
and `milestone_line` default on. `panel` defaults off: Chocolate Factory upgrades has that side of `/cf`. Choose `off`, `golden` or `all` (default) for `stray_alert`.
`stray_sound` defaults to `ping` and `golden_sound` to `rare`. Both accept `ping`, `level_up`,
`bell`, `rare`, `warning`, `game:<id>`, `file:<name>` or `none`, with optional volume and pitch.
The HUD card starts hidden. When enabled it appears during the hunt with eggs waiting
or a factory milestone under an hour away.

### Values and rules

All names below start with `items.`.

| Readout | Values |
| --- | --- |
| Strays | `strays_session`, `strays_total`, `strays_golden_session`, `strays_escaped_session`, `stray_chocolate_session`, `stray_seconds_session`, `stray_last` |
| Hitman | `hitman_eggs`, `hitman_slots`, `hitman_slots_max`, `hitman_open_slots`, `hitman_taken_since`, `hitman_full_since` (epoch seconds), `hitman_about`, `hitman_next_slot_seconds`, `hitman_all_slots_seconds`, `hitman_cost_left`, `hitman_next_cost` |
| Milestones | `chocolate_all_time`, `chocolate_milestones_claimable`, `chocolate_next_milestone`, `chocolate_next_milestone_seconds`, `shop_next_milestone_left` |

`stray_seen` supplies golden, kind and slot. `stray_caught` supplies rabbit, kind, chocolate,
seconds and session count. `stray_escaped` supplies golden and count. `hitman_ready` gives
eggs and, when known, open_slots even with its line muted. `hitman_claimed` reports count after two
quiet seconds. `chocolate_milestone_ready` gives kind and number when known. Only requirements
are restored from saved menus. Reopen them to refresh claimable counts.

### Not verified yet

Run `/sbu record` with `/cf` open for several minutes during and outside Hoppity's Hunt.
Check stray names, catch lore and line breaks, how long a head stays, whether it becomes
glass and whether updates arrive in time. Check golden strays and Fish outside the hunt.
Confirm cooldown wording and units, the assumed 20 minutes per slot, whether available eggs
are waiting to claim, Claim All chat and exact purchase costs. Check milestone titles,
requirements, shop names (lore identifies unknown names), claimed lore and tooltip clearance.

Rarity needs a formatted name or skull texture on `MenuItem`. Fill and arrival predictions
await a meal schedule from `hoppity-eggs` for `HitmanState`. Collection, duplicates and rarity
totals belong to `hoppity-collection`, upgrade advice to `hoppity-factory` and Time Tower to
everyday. This feature has no 30-second stray timer, close blocking or screen flash.

<a id="factory-upgrades"></a>
## Chocolate Factory upgrades (items.chocolate_factory)

Open `/cf` anywhere to compare the next level of each employee, Coach and Time Tower.
The shortest payback wins. Divide the chocolate cost by extra chocolate per second to get
seconds to recover the cost. A prestige takes employees and upgrades away, so one that would not pay back before it (with the wait
for its cost) is never called best and says so. The green #1 marks the best affordable choice. Gold time marks
a faster return worth saving for. Hover for the comparison and hold Shift for the model,
including Cookie Buff and other costs (Barn, Shrine and Hand-Baked). These three add no
passive production. The panel and HUD disappear when no production upgrades remain.

Base Chocolate (B) times Total Multiplier should agree with production within 0.5%.
Otherwise the panel says `Rates may be off`. Permanent multiplier M keeps Cookie Buff and
removes the active tower part, using Everyday's timer and the tower boost as a fallback.
Bro, Cousin, Sis, Daddy, Granny, Uncle and Dog add 1 through 7 raw units respectively,
verified against all seven recorded levels. Multiply by M. For another employee divide
current production by level first. Coach adds B times the multiplier step (normally 0.01).
Tower adds B times its step (normally 0.1) times active hours divided by hours per charge.

Wait times count the current tower boost only until the known timer ends. Without a timer,
a visible tower part is excluded from future production. Max Chocolate caps the balance.
An upgrade above it says what you can hold. Full appears under one hour. Prestige uses production
this prestige independently of spending. It never competes with purchases for rank.
Reopen after spending elsewhere to refresh the separate factory wallet.

### Settings

Under `items.chocolate_factory.`, `enabled`, `panel`, `slot_marks`, `tooltip` and
`rank_tower` default on, `notify` off. Choose `rows` (5, range 1–10), `tower_hours`
(8, range 4–8, use 7 with Einstein) and `estimate_minutes` (60, range 0–240).
After that limit, affordability and timers disappear until the next reading.
The per-profile HUD starts hidden. Enable it to see what to buy and save for when
something is affordable, prestige is ready or storage is nearly full. With `notify` on, a newly
affordable best upgrade gets one quiet line outside the factory. No clicks or commands are sent.

### Values and triggers

Factory values use the `items.chocolate_` prefix. `upgrade_best`, `upgrade_best_cost`,
`upgrade_best_gain` (per second), `upgrade_best_payback`, `upgrade_best_in`,
`upgrade_buy_now`, `upgrade_buy_now_payback`, `upgrade_affordable` (count),
`multiplier`, `base`, `prestige_in`, `prestige_ready`, `full_in`, `upgrade_checked`
and `factory_card` omit unknowns. Times are seconds. A zero wait means ready.

Triggers use the same prefix. `upgrade_affordable` supplies upgrade, cost, gain and payback
once per best target level. `upgrade_bought` supplies upgrade, level, cost and gain on a level
rise since the previous reading, using the previous single-step quote. `prestige_ready`
supplies level once per prestige. Initial readings after login, island or profile changes are silent.

### Not verified yet

Record the exact lines after PROMOTE and UPGRADE for employees, Coach and Time Tower.
Check total versus delta, unemployed hire text, unaffordable costs and the active tower
multiplier breakdown. Capture a non-max prestige requirement, ready prompt and next
multiplier. Check production while offline and panel clearance alongside hovered tooltips.

**Remind me of what I click** (`goal`, on). A left click on an upgrade you cannot pay yet frames it in gold and
its tooltip says when you can. One line then tells you, on any island, also after a warp, a restart or many hours:
the time is worked out in the menu, so `estimate_minutes` does not limit it. A second click, the purchase, or seeing it
affordable in the menu ends it. Upgrades over your chocolate cap are not taken. A Time Tower started later makes the
real moment earlier than the line.

The goal can also be a **Chocolate Shop** item or a **Chocolate Factory Milestone** (chocolate made of all time): the
same click, the same gold frame and tooltip line. There is one goal at a time. A shop goal counts from the balance at your
last look at the factory, so chocolate spent since then is only counted after the next look. The purchase ends it.
Milestones for chocolate spent in the shop take no waiting and cannot be chosen. When Strays and Hitman already told a
milestone, the goal stays quiet. SkyHanni's custom reminder (off by default) takes the same clicks and repeats itself.

### Rabbit Barn (`items.chocolate_factory.barn`)

A new rabbit that finds the barn full is crushed. The factory's own `Your Barn: 386/398 Rabbits` is kept per
profile and every `NEW RABBIT!` line adds one. During Hoppity's Hunt one line tells when 4 places or fewer
are left (`barn_low`) and one more when it is full, each with what the next level costs. A visit to the factory
counts as told: the panel has the row there. Quiet outside the Hunt, with a maxed barn, and when the barn
already holds every rabbit there is (known after a look at Hoppity's Collection).
Value `items.barn_free`, trigger `items.barn_low` (`free`, `cost`).

### Leaderboard place (`items.chocolate_factory.place_change`)

Off by default. When you open the Factory and your place on the all-time leaderboard has changed, one small line says so:
"Chocolate place #5,127 · up 12 in 2h 5m". It compares with the last line, not with the last look, and comes at most once
an hour, so every look does not say the same. The place is kept with the profile. Value `items.chocolate_place`. The
text is SkyHanni's (`leaderboard.place`).

## Essence and stars

The optional `ItemUpgrades` service reads `upgrade_costs` and `prestige` from the daily Hypixel
item catalog. No separate cost table or extra network request is needed. A missing service leaves
the essence feature idle and keeps existing item estimates available.

The **stars** investment breakdown walks back through previous tiers, counting their
full star lists and prestige ingredients once each. For example, Hot Crimson Chestplate includes
555 Crimson Essence and nine Heavy Pearls for the original stars, then 150 essence and ten Kuudra
Teeth for prestige, plus the Hot stars. The resale estimate counts only the Hot stars because
the Hot base price already covers the earlier tier.

Hovering a three-star Hyperion shows the next 900 Wither and how much of it you have. The way to the last star is
said once: by Missing upgrades, with the essence it takes, or here when that is off, does not cover the item, or the
stars take more than essence (then without the price). What the stars are worth is in the estimated value. Ironman,
Stranded and Bingo see no coins. Dungeon items with five catalog entries then switch to the five master star items.
Purchase estimates use Bazaar instant buy or lowest BIN for auction materials. A trailing `+` marks a known subtotal
and a cost without a price is left out. A known balance comes from the Essence tab widget first, then the
last shop header on this profile. Switching profiles clears the cache.

**Raise or buy.** With `next_star` on, the detail line compares the remaining stars plus one prestige
with the cheapest listed copy of the next tier, including upgraded copies, less the estimated proceeds from
selling this piece. Listing and current claim fees apply, including Quad Taxes. Duration is unknown.
We use the item's estimated base plus the resale share of its applied stars. Prestige clears those stars.
The guides and item list do not establish what happens to attributes, enchants, gems or potato books,
so the comparison gives no credit for those extras on either route. Check the actual listing for upgrades.
Only a difference of at least 10% earns a cheaper label. A subtotal can never win for raising.
Without either price for the exchange, or with a bound piece or a catalog refusal, only raising is shown.
Ironman, Stranded and Bingo get combined materials, with known essence and exact sack counts.
At ten stars a line above it names the essence and teeth of the prestige.

The 2026-12-27 [Hypixel item list](https://api.hypixel.net/v2/resources/skyblock/items) had 80 paths,
all four slots of Crimson, Aurora, Terror, Fervor and Hollow from Basic through Fiery. No other items
had prestige data. The smaller `core/src/test/resources/upgrades.json` has just Basic and Hot Crimson
Chestplates. Other paths use the target item's name and catalog costs alone.
Both sources omit blacksmith coin fees. For ten-star paths with Kuudra Teeth, the comparison fills
missing fees per step from the [star table](https://hypixelskyblock.minecraft.wiki/w/Crimson_Armor)
and [prestige guide](game/guides/item-upgrades.md). From zero stars the [guide totals](game/guides/kuudra.md)
are 3.935M, 6.935M, 11.935M and 21.935M before buying materials. Check the fees at the blacksmith in game.

The shop panel totals one next tier per visible perk, skips unlocked and maxed perks and lists
the cheapest first. It compares instant buy with the current top buy order for the shortfall.
It leaves every slot intact.

**All levels** adds every level still to buy, per perk on hover (`To max (3 levels)`) and for the shop.
Tier costs come from `data/items/essence_perks.tsv`, built with
`python3 -I tools/recipes/build_essence_perks.py <NEU checkout>` from NotEnoughUpdates-REPO (MIT, notice
beside it). The table counts only while the shop asks the price it lists. A perk with another price, one
the table lacks, or one the shop does not show leaves the total at a lower limit, marked `+`.
Hover **Instant buy** or **Buy order** for the amounts and click for the Bazaar search: one click sends one
`/bz <type> Essence`. The Bazaar's amount sign then offers what is missing as **Missing**, for five minutes.
Ironman, Stranded and Bingo profiles see essence only, without Bazaar prices.
Lore costs work for any named essence, including menu icons without a SkyBlock id.

Under `items.essence`, `next_star`, `to_max`, `owned`, `shop_panel`, `lore_cost`, `all_tiers` and `sign` default on.
`shop_rows` defaults to six. `shift_only` defaults off and applies to essence tooltips.
`items.essence_owned` maps uppercase types to counts. While a shop has priced tiers and a known
balance, `items.essence_shop_short` gives the shortage and `items.essence_shop_cost` its instant-buy
cost when known. `items.essence_shop_all_short` and `items.essence_shop_all_cost` are the same for every
tier left. `items.essence_shop_enough` fires once per opening when all visible next tiers
are covered, with `type`, `owned` and `needed`.

<a id="estimated-value-parts-itemsvalue-issue"></a>

## Estimated value parts (`items.value`, #462)

The tooltip, menus, trades, auctions and [profile net worth](everyday.md#net-worth) share
`api.estimate.ItemEstimate`. Parts use Bazaar instant buy, then instant sell, lowest BIN or a
one- or three-day average. Net worth prices the bare copy separately and adds only the weighted
upgrades. This works with the tooltip off and includes bound copies in the locked portion.
The tooltip still skips bound copies. Storage saves the amount per copy and the number of
unpriced parts in version 5 when needed. Older pages fill in on their next full reading.
Each part counts at its resale weight (`api/src/main/resources/data/items/value_weights.tsv`, reasons in
[estimated-value.md](design/overhaul/estimated-value.md)); **Cost to build** on Shift is the unweighted sum.
The base is the lowest BIN of a copy without upgrades when `clean_bin.json` has one (read beside
`lowest_bin.json`; not published yet). Otherwise it is the lowest of any copy, named so, and the
estimate is marked `rough` because that copy may already carry upgrades. No server action, extra library or community data service is involved.
The two local tables under `data/items/` use Hypixel's item list for display-name lookups.

Stacking enchants cost one level-I book. Other enchants use the exact book first. Through V,
an absent quote falls back to the nearest priced lower level, doubling the count per step.
Unlocked gem slots cost what Hypixel's item list asks for them (`gemstone_slots`: coins and gems per
slot). Only slots in the item's own `gems.unlocked_slots` count, never a slot guessed from its gem,
and slots that are open from the start cost nothing. A slot the list does not know shows as unpriced.
A reforge is its stone plus the fee to apply it, from `reforge_fees.tsv`: built with
`python3 -I tools/recipes/build_reforge_fees.py <NEU checkout>` from NotEnoughUpdates-REPO (MIT, notice
beside it). It also maps the reforge names item data really carries: `warped` is Hyper and
`aote_stone` is Warped. Both count at 60 % in the estimate and in full in **Cost to build**.
Efficiency contributes only through Silex on drills and pickaxes, one per level above V up to five.
Boosters on foraging gear count every tier up to the one installed, since a higher one is an upgrade put on top
(`booster_tiers`, #1454). Each distinct blade scroll counts once, up to three. Etherwarp includes both Conduit and Merger.

Hold Shift for normal stars with essence and materials, master stars, earlier prestige tiers,
enchants and ultimates, books, gems, gem slots, reforge with its fee, scrolls, mods, installed parts and enrichment.
Dyes, gear skins and runes are shown separately and never raise the estimate. Missing prices
for counted upgrades or enchants mark the tooltip total with `+`. The red row names and counts
unpriced parts. The gem slots row names the slots; the coins and gems they took are in the price card. When rows overflow, the warning keeps a slot and `+N more` shows how many are hidden.
The last hover is reused until the item, star setting or price revision changes.

### Settings

Under `items.value`, `stars` includes star and prestige investment (gem slots always count), `breakdown` enables Shift rows
and `cosmetics` shows cosmetic costs. All three default on. `breakdown_rows` defaults to 3 (1–20), the largest first.
Changes apply on the next hover. No values or triggers are added.

### Not verified yet

With `/sbu record` active, hover maxed gear, a fitted drill and rod, an AOTV with Etherwarp and
tuners, an enriched accessory, a dyed or skinned helmet, a runed item and a Necron blade with
scrolls. SkyHanni's SkyBlockItemModifierUtils.kt reads `artOfPeaceApplied`, `bookworm_books`, `jalapeno_count`,
`wet_book_count`, `levelable_overclocks`, `sack_pss`, `polarvoid`, `wood_singularity_count`,
`mana_disintegrator_count`, `tuned_transmission` and `farming_for_dummies_count` live.
`booster_tiers` (kind to tier) is read by SkyHanni's pull request 6696 and Cariboustonks (`Modifiers.java`); none of our
recordings holds a boosted axe. Check every other field name and shape in `value_upgrades.tsv`, the modifier ids in
`reforge_fees.tsv` and whether `enchantments` reports actual stacking levels.
Compare one unlock price at the Gemstone Grinder with the **Gem slots** row, and one fee in the Anvil
or at the Blacksmith with the reforge row. The `gemstone_slots` field names come from SkyHanni's
`EliteItemResourceJson.kt` and the amounts were compared with NEU's `gemstonecosts.json`; the live
Hypixel list was out of reach when this was written.

Outside #462 are craft cost as a base and comparable copies (need an auction job in the data repo),
free built-in enchant exceptions (need an item list), attribute shards, pets and their
items or skins, moving the tables to the data repo and
tooltip styling.

## Pet XP tooltips (#227)

The tooltip appends progress from `petInfo.exp`, stored tier and type ID. It ignores the
level in the display name and needs no lore text. Holding Shift is optional through
`Tooltips.addWithShift`. Callers without modifier information report Shift released.

`api.item.PetLeveling` uses a copy of Everyday's [pet XP table](everyday.md) in
`api/src/main/resources/skyblockultimate/item/pet-xp.txt`. Common through Legendary
start at offsets 0, 6, 11, 16 and 20. Mythic uses 20 and `BINGO` always uses 0.
Golden, Jade and Rose Dragons show both remaining targets below 100, then the target
of 200. They repeat the last cost after 100. Verify the hatch transition and level 200
total against live pet data. Other pets cap at 100.

When the active pet panel publishes a positive `pet.xp_per_hour`, the tooltip estimates
time to next level for a matching type, level and known rarity. Identical pets cannot
be distinguished by these values. At cap the tooltip shows the max level or, with
overflow enabled, the excess XP.

## Dungeon item quality (#541, `items.dungeon_quality`)

A roll of 42 adds 42% to the item's base stats. The tooltip shows `Quality 42/50 · Tier 7 (F7/M4)`.
The roll comes from `baseStatBoostPercentage`. Zero counts. A missing or nonnumeric roll adds
nothing. Pets are excluded. This display reads only item data and publishes no game-state values.

The optional `item_tier` identifies a floor band. Tier 0 means Entrance, 1–3 mean F1–F3,
4–7 mean F4/M1 through F7/M4, and 8–10 mean M5–M7. Unknown bands keep their number.
A missing tier leaves the roll visible. A numeric `is_shiny` of 1 adds **Shiny** without
guessing which floor in a shared band produced the drop.

Stars come from `upgrade_level` or the older `dungeon_item_level`. On starred items the slot
stays available for stars. Hold Shift over one to see how upgrades differ from the drop roll.
A 50 is gold and 40–49 are green. Other rolls keep their raw number in gray on the tooltip
and white on the slot.

### Settings

`items.dungeon_quality.enabled` defaults to on across SkyBlock. The five settings below
share the `items.dungeon_quality.` prefix. Cached slots refresh once a second.

- `tooltip` shows the roll and Shiny mark (on).
- `tier` includes the floor band in the tooltip (on).
- `slot` shows quality on unstarred items in container screens (on).
- `slot_min` sets the lowest visible slot roll (0–50, default 0). The tooltip stays visible below it.
- `sought` puts a gold **M7** in the top left corner of sought-after armor (off). It sits beside the roll or the star count.

### Sought-after armor (#1490)

The list holds one piece: a **Skeleton Master Chestplate** with 50/50 and tier 10. The source is our own count of all Buy It Now
offers in Hypixel's open auction data on 2026-12-25 (40,712 offers, 166 of them this chestplate). These are asking prices, not sales.

| Skeleton Master Chestplate | Offers | Cheapest |
| --- | --- | --- |
| 50/50 from M7 (tier 10) | 17 | 110M, 119M, 128M |
| 50/50 from a lower floor | 42 | 2M, 2M, 2.5M (without stars) |
| 45 to 49 from M7 | 7 | 10M, 15.6M, 20M |

SkyHanni has the same single piece in an open pull request (#5524). Other pieces had one to six such offers, too few to call them
sought after: the Skeleton Master Helmet asks 8M, Bouncy pieces 97M with one or two sellers. A piece joins the list
(`DungeonQualityReading.SOUGHT`) only with a new count.

### Not verified yet

Record fresh, starred, Shiny and Master Mode drops in Croesus chests, inventory and the
Auction House. Check numeric types, whether the tier is present and whether starring changes
the roll. Reward previews and listings need a SkyBlock id and the quality field to show a slot number.

### Not done yet

Quality does not affect estimated prices or `items.value`. Inventory search filters, hotbar
numbers and gear score are outside this feature. Per-roll drop alerts would need attributes
on `ItemGained`.

## Dungeon salvage (#546, `items.dungeon_salvage`)

Green marks a safe drop and red means keep. Hover anywhere to see the reason, such as
`Safe to salvage, worth ~12k` or `Keep: quality 50/50`. Keepers also get a gold K, and starred ones their star count.
Gear gets marks in Salvage, Ophelia and Booster Cookie. Sellable junk gets marks only in
the two shops and a `Safe to sell` tooltip when safe.

The shared `item.rarity_line` reader (OBSERVED, SkyHanni UtilsPatterns.kt) identifies dungeon
gear by type, excluding `DUNGEON ITEM`. Sellable junk includes `DEFUSE_KIT`, `TRAINING_WEIGHTS`,
`DUNGEON_LORE_PAPER`, `REVIVE_STONE` and a `POTION` whose name includes
`Healing VIII Splash Potion`. Pets and unrelated items get no verdict.

The first matching rule wins.

1. Keep recombobulated drops.
2. Keep rolls at or above the quality cut-off, including every 50/50 roll.
3. Keep shiny drops, then starred drops, when their switches are on. Then keep what the Museum
   still misses, as far as [Museum](#museum-itemsmuseum) has read it.
4. Keep gear or junk the player put something into: Hot Potato Books, The Art of War, gems, an Ultimate enchantment or
   one above level V. A reforge and enchantments up to V count for nothing: all 25 fresh drops of a live F5 run had both
   (recording 2026-12-29).
5. Without a price, leave the item unmarked. Priced plain junk is safe to sell.
   Plain gear is safe only when the unit value times the stack size is strictly below
   the limit. More expensive gear gets no verdict.

The guard is off by default (Marc, 2026-12-30): the K says it, and SkyBlock has its own Confirm Salvage. Turned on, it stops a keeper on salvage or NPC sale, except one that only the Museum misses: that is a mark, not a lock.
Repeat the same input within three seconds to confirm. The Salvage and Confirm Salvage buttons do not ask again about it. The session value `dungeon_salvage.blocked` counts stopped inputs, including a
bulk action once. The trigger of the same name fires per protected stack with `item` (name),
`reason` and `action` (`salvage` or `sell`). `items.protection` independently handles locks,
value, sale losses and rarity. A green mark does not bypass it.

The existing `menu.salvage` (OBSERVED, SkyHanni HideNotClickableItemsFeature.kt and Skyblocker
SalvageHelper.java) covers both Salvage Item and Salvage Items. Booster Cookie uses the existing
`booster_cookie` type. Skyblocker SellableItemsHighlighter.java supplies both OBSERVED patterns
`menu.ophelia` (exact title) and `item.healing_viii_splash` (allows surrounding text).
No reference confirms a potion name without VIII, so that variant is excluded.

### Settings

`items.dungeon_salvage.enabled` defaults to on across SkyBlock. Under `items.dungeon_salvage.`,
`marks` and `tooltip` default to on, `guard` to off. They switch the three parts independently.
`keep_starred`, `keep_shiny` and `keep_museum` also default to on. `safe_value` defaults to 100,000 coins
(0 to Long.MAX_VALUE). `keep_quality` defaults to 50, perfect rolls only (0 to 50; it was 45 until 2026-12-29).

### Not verified yet

The Salvage menu is known from a recording (title `Salvage Items`, button in slot 40, then `Confirm Salvage`). Check that its slots carry quality and star data. Confirm the exact
Ophelia title and Healing VIII splash name. Check that Ophelia and Booster Cookie expose the sell
controls needed for the platform to classify clicks as SELL. Verify that a keeper stops on the
first salvage attempt and a deliberate repeat goes through.

### Not done yet

Essence returns, salvage profit and hotbar
marks are out of scope. There is no automatic salvage-all action. Only the player clicks.

## Rarity backgrounds (#292)

On all SkyBlock islands, menus, player inventory slots (including armour and equipment) and the
in-game hotbar (including offhand) have separate switches, all on by default. The default circle
uses 45% opacity (10–100%). Square, outline and floor are also available. Colours follow the active
theme's rarity palette with game colours as fallback, or choose `game` for fixed colours.

Only stacks with a SkyBlock id qualify. The reader supplies the final rarity after recombobulation,
with an optional bright corner dot for upgraded items. Names and description mentions never qualify.
Pets use the higher of lore and pet tier after applying Tier Boost once to the pet data, up to
Mythic. Turning pets off excludes them even with lore. Missing rarity and Admin are skipped.
The minimum runs from Common to Mythic and defaults to Uncommon. Divine, Special, Very Special
and Ultimate retain their own colours.

With menu rarity tint on, styled slots defer to the menu look unless `over_menu_look` is on.
This applies to the whole styled panel, even if a particular slot has no floor. Pack menus,
unstyled slots and the hotbar still use the feature. Hidden fillers stay hidden. A missing hook
leaves that surface without backgrounds. Disabling the feature stops stack reads for this layer.

### Not done yet

- Record whether pet lore already includes Tier Boost and whether NPC shops, Bazaar and Auction
  House entries carry SkyBlock ids. Entries without ids intentionally stay clear.
- After opening an inventory and drawing the hotbar, check both 26.4 hooks in `/sbu status`.
  Verify backgrounds sit beneath items and above styled wells when enabled. A client game test
  screenshot can check the vanilla layout.
- Compare all four shapes at 45% on dark and light themes.

## Drill fuel and Pickonimbus (#215)

`SlotOverlays.addBar` supplies a fraction and RGB for vanilla to draw in inventories, menus and
the hotbar. The first provider to answer wins. Bars run from red at empty to green at full.
Drills use `drill_fuel` first and read capacity and fallback fuel from `Fuel: 1,234/3k`, including
plain numbers and decimal k/M amounts. Without capacity only the raw held count is available.
Pickonimbus requires `pickonimbus_durability` and takes its maximum from `Durability: 500/2,000`
or `Uses Remaining: 500/2k`, defaulting to 2,000. **Pickonimbus lore wording is unverified** pending a
recording. No other item had a reliable remaining uses or charges ratio.

`items.held_fuel` (Long) and `items.held_fuel_percent` (Double, 0–100) clear when unknown.
Below `items.fuel_bar.warn_percent` (default 10, zero disables), the first low reading per tool
shows a title, plays a ping and fires `items.low_fuel` with `item`, `remaining` and `percent`.
Holding the tool above the threshold re-arms it. Tools without UUIDs share warning state by item ID.

## Ability cooldowns on slots (#365)

`items.cooldown_slots` works across SkyBlock. It reads only `cooldowns.state`, which `api.item.AbilityTimers`
keeps for it and for [the cooldown card](everyday.md#item-ability-cooldowns-308). Either works with the other
off, and both share the same deadlines, including server corrections. Lore supplies durations for new and
rebalanced items. Mana use confirms a cast, while a mana-free click can start an estimate.

The durability bar fills as the next ability recovers, including on the hotbar. It is asked for
every drawn frame and drawn as fine as the screen's own pixels, so it glides instead of stepping:
at GUI scale 3 it has 39 positions where the game's own bar has 13. A cast, a server correction or
a setting change shows in the next frame, and the time text changes within a tenth of a second.
With nothing recovering the feature does no work per frame or tick.
Inventory and menu slots show time rounded up to seconds, minutes or hours. Gold turns
red with three seconds left. Earlier slot providers take priority. Hover to see every
cooling ability, soonest first. After the last one ends, a full green bar and a green
ready line appear for 1.5 seconds. Only matching item IDs count. The pickaxe timer
has no item ID and leaves drill fuel bars alone.

### Values

- `items.held_cooldown` (String) names the next ability to recover.
- `items.held_cooldown_left` (Double) gives seconds left to one decimal place.
  Both values clear when no qualifying ability is cooling on the held item.
- `items.held_cooldown_ready` (Boolean) is false during recovery, true only during
  the ready flash and absent otherwise. Turning off the flash removes the true phase.

Use the existing `cooldowns.used` and `cooldowns.ready` triggers. Slots add no triggers or alerts.

### Settings

All settings below use `items.cooldown_slots.`. Turning off `everyday.cooldowns`
leaves this feature without timers, so it draws nothing and clears the held values.

| Setting | Default | Effect |
| --- | --- | --- |
| `bar` | true | Replace the durability bar during recovery and the flash |
| `text` | true | Show time in the stack count corner in inventories and menus |
| `tint` | false | Tint those slots red while cooling |
| `tooltip` | true | List ability names and remaining times on hover |
| `ready_flash` | true | Show the brief ready bar and tooltip |
| `min_seconds` | 2 | Ignore shorter total durations, including one-second swings (0–60) |
| `color_cooling` | `FFAA00` | Bar above three seconds left |
| `color_soon` | `FF5555` | Bar in the last three seconds |
| `color_ready` | `55FF55` | Full bar during the flash |

Use six hexadecimal digits (`RRGGBB`). Invalid colours use their defaults.

### Not verified yet

Use `/sbu record` with a long cooldown such as Giant's Sword or a staff and an item
with two abilities. Check the hotbar, open inventory and menus. Verify durability
placement and readability, and list any items where `SlotText` or another provider
wins the text slot. Try two item IDs with the same ability name to see whether they
share a cooldown. Watch a five-second recovery on the hotbar: the bar should glide. `itemBar` in
`GuiGraphicsExtractorMixin` draws it; if that hook is missing the game draws the same value in 13 steps.

The API only supports text in inventories and menus. Matching names across items awaits
recording evidence. Ragnarok phases and other ability-specific handling are outside
this feature. The tracker owns sounds and alerts.

## Backpack and Ender Chest previews (#379)

Open a page once, then hover its icon in `/storage`. A themed card beside the menu shows
the last known grid, stack counts, free slots and age. An unseen page prompts you to open it.
The item's own tooltip stays enabled. The feature only reads menus and never clicks or sends commands.

Once the profile ID is known, every change is read while a page is open. Each changed page updates
one local tracker label (`ender.<n>`, `backpack.<n>` or `rift.<n>`) without waiting for the menu
to close. The label `visits` holds when each page was last open (to the minute), so an unchanged visit
counts too, also after a restart, and it holds the pages Storage lists that were never opened.
The tracker flushes on shutdown, but a crash before its ten-second delayed write
can lose recent changes. A pane in Storage clears the corresponding removed backpack or locked page.

The value (**Without upgrades**) uses the Bazaar sell price, then lowest BIN, then NPC price for each SkyBlock ID,
multiplied by its stack count. A `+` means at least one SkyBlock item lacked a price.
Items without a SkyBlock ID still occupy slots and contribute no coins.

### Settings

`items.storage_preview` is on by default across SkyBlock. Under that prefix, `require_shift`
(off) restricts previews to Shift-hover, `value` (on) shows base value and `stale_hours`
(24, range 1–720) turns the age amber once the snapshot is older. Changes appear on the next
hover rebuild, within a second.

### Values and triggers

`items.storage_pages_known` and `items.storage_free_slots` count cached pages and their free slots
on this profile. `items.storage_stock` lists every opened page with its items for other features
(experimental `api.item.StorageStock`; net worth reads it) and stays while this feature or the storage browser is on. `items.storage_base_value` sums their base values and refreshes when prices change.
All of them clear during a profile switch. Each changed snapshot fires `items.storage_page_saved`
once with `kind` (`ender_chest`, `backpack` or `rift_storage`), `page`, `used`, `free` and the boolean `full`.

### Not verified yet

Use `/sbu record` while opening `/storage`, two Ender Chest pages and a backpack of each available
size. Move items in and out, remove a backpack from its slot and switch profiles. Check exact
titles including single-page chests and skinned backpacks, navigation slots 0–8, overview slots
9–17 and 27–44, panes for locked and empty slots, icon IDs and whether `MenuChanged` arrives
without a new title. Check tooltip clearance and head, pet and enchanted item icons at GUI scales
2, 3 and auto on 1920 × 1080 and in a narrow window.

The first three values and `items.storage_stock` leave Rift Storage out. Searching the pages is
[Storage search](#storage-search-946). Outside this release are inventory backpack item previews and page-arrow previews. The cache keeps plain fields and the enchantment glint, not the full stack, and prices exclude
enchantments, reforges and stars. Cards cannot open pages, export contents or share them.

## Storage search (#946)

`items.storage` finds an item on every Backpack, Ender Chest and Rift Storage page you have opened on this
profile. It is on by default and shows nothing outside the storage menus.

**Beside the menu.** With words in the search box (Ctrl+F) over Storage, an Ender Chest page, a backpack or
Rift Storage, a card lists how many items were found and on how many pages, then each page with its age and its
items. Pages where the item itself is meant come before pages that only mention the words in lore. A press on a
line opens that page. An age past `items.storage_preview.stale_hours` is amber. "Never opened" counts pages the
Storage menu lists that nobody has looked into, so "Not found" is never more certain than it can be.

**Page buttons.** Without words, an open page shows a number for each other known page, placed as in the Storage
menu: amber means full, pale means never opened. The Storage menu itself gets no buttons, since its icons are
the buttons.

**`/sbu storage [words]`** shows every page at once from anywhere: one scrolling view with each Ender Chest page,
backpack, Rift Storage page and the Personal Vault as its real item grid, with its free slots (item count for the Vault: its locked slots look empty to us) and age (amber from
`items.storage_preview.stale_hours` on). Pages never opened stand at the end as a title line that says so, also
while searching, since the item could be in one. Typing searches: pages without a match go, the other items on the
rest are dimmed. Another player's vault, opened from their profile, is never kept. Pointing at an item shows its tooltip with its worth. A press on a page opens it and leaves the
words in the search box, so the item is outlined there. Names in your storage are suggested.

Three pages stand side by side at 480 x 270 (GUI scale 4 at 1920 x 1080), five at scale 2, and all 27 are in view
at scale 1. Keys: type to search, Tab, Down or Enter goes to the first match, Tab to the next page, arrows from slot to slot, Enter opens the page, Shift+Tab goes back to the box and the
button, Page Up and Down scroll, Escape closes. The narrator reads the page, the slot and the item.

**Every other place (#1188).** With words, the view also searches what else the mod remembers and shows each place
that has a match as its own section of lines above the pages (six at first, "more" opens the rest). Without words
nothing changes.

| Section | Where the contents come from | A press |
| --- | --- | --- |
| With you | the inventory, worn armor and the last read of `/equipment` | equipment: `/equipment`; the rest: nothing |
| Sacks | Sack contents, with the sack's name; a count that is not sure shows as `~` | `/sacks` |
| Wardrobe | Wardrobe, by page and set; the worn set is counted under With you when that is known | `/wd <page>` |
| Accessory Bag | the Accessory helper, by page | `/accessories` |
| Hunting Toolkit | its menu, read when you open it; items keep their lore | `/huntingtoolkit` |
| Huntaxe | the weapon your Huntaxe absorbed, read from the Huntaxe's own menu | nothing: no command opens it |
| Hunting Box | the Hunting Box, shards by name; `~` while shards were sent since | `/huntingbox` |
| Island chests | Island chests, at home and away; guest islands are never read | at home: closes the view and outlines that chest, as `/sbu find` does; away: nothing |

Each line says what, how many, where and how old. Old is amber: `items.island_chests.stale_days` for chests, `items.storage_preview.stale_hours`
for the rest, "age unknown" for a wardrobe or bag page saved before ages were kept. The top line has the total over all places.
An item with its own id (gear and accessories) that was seen in two places counts once, at the latest sighting. Stacks have no
id: if you or a co-op member moved one since, both sightings count until one is opened again. The Wardrobe, the Accessory
Bag, the Hunting Box and island chests are missing while their feature is off; sacks and equipment are known without theirs. Streamer mode hides chest coordinates. In the Rift no line sends a command.

Not searched, because the contents are not remembered today: minions and Forge slots.
Museum donations and compactor filters are left out on purpose, since the item does not lie there. Island chests keep price keys and fingerprints.
Search uses the item name and type. Lore is not saved, so a search for enchantment text can miss a book.

Accessory Bag pages nobody has looked at stand at the end, like unopened storage pages, since the item could be there.

Cost: a key press over 27 full pages, 256 chests and 600 sack items takes 2 to 3 ms (`StoragePlacesTest`). Only the lines in
view are drawn: a frame with every place on screen takes 0.1 ms at GUI scale 4 and about 1 ms at scale 1 (software
renderer, `StorageGameTest`).

**List** (the button beside the search box, remembered as `items.storage.grid`) shows the results merged over pages
instead, with the count and age for each place, or the inside of one page (right click). There a left click opens the
page with the most of it. *Every page at once* switches back.

One press sends one command, `/enderchest <n>` or `/backpack <n>`, through the shared sender. No menu slot is ever
clicked. Rift Storage has no known command and the Rift allows none of the others: there a page says so when it is
pointed at, and in the list a left click looks inside the remembered page instead. The words are those of the search box: see `items.search` above.

| Setting | Default | Effect |
| --- | --- | --- |
| `items.storage.grid` | on | `/sbu storage` shows every page at once; off: the list |
| `items.storage.panel` | on | What the search box finds, beside the menu |
| `items.storage.buttons` | on | Page buttons beside an open page |
| `items.storage.rows` | 8 (4 to 16) | Lines of pages and items at most |

**One memory.** `StorageStore` holds the pages for the previews, this search and Museum's owned items. Either
feature fills it alone. It stays through warps, so 27 pages are not read from the file on every island. Pages now
keep the whole tooltip in its colours (at most 80 lines or 6,000 letters an item), deflated: 45 enchanted swords take
under 8 KB. Pages saved by earlier versions still load. Until such a page is opened again its lore is unknown, and the
card says "names only".

Not verified yet: Rift Storage's page size and titles on the live server (`menu.storage.rift_page`, optional
playtest step `storage-search`), and the Hunting Toolkit and Huntaxe menus: no recording has them, their titles come from
SkyHanni and SkyOcean. A Huntaxe menu with more than one other item is not read, since that is a recipe or an upgrade
(optional step `hunting-tools`).

### Your own tags

Hold an item and type `/sbu storage tag fishing set`: every search now finds it by "fishing" and "set" as well, in
storage, sacks, the wardrobe, island chests and the search box of any menu. A tag belongs to the item's SkyBlock id,
so every copy has it wherever it lies. The item's tooltip shows them ("Tags: fishing set", `items.storage.tag_line`). `items.storage.tag_mark` (off) puts a small # on every tagged item's slot. `/sbu storage tag` alone clears the held item's tags and `/sbu storage tags`
opens the list editor, which also takes an item by name. Tags are words to search by (`fishing -rod` works). Up to 200 items (`items.storage.tags`). The experimental `MenuSearch.tags` is the hook.

## Clean out (`items.clean_out`)

`/sbu clean` lists everything the mod remembers you own, by value, with one verdict and a short reason (#1711): **List on the
Auction House**, **Sell on the Bazaar**, **Sell to an NPC**, **Sacrifice at the Draconic Altar**, **Donate to the Museum** or **Salvage** under *Can go*, everything
doubtful under *Your call*, the rest under *Keep*. The title adds up the coins after fees and the slots of *Can go* alone.
Nothing is moved, sold or clicked for you, and there is no card.

**Where it looks** is what [Storage search](#storage-search-946) remembers: backpacks, Ender Chest, sacks, island chests, the
inventory, wardrobe and bags. Each place says when it was last seen. Rift Storage is left out. `items.clean_out.min_value`
(50,000) moves smaller sums into one line. Altar advice stays visible even below this amount.

**Draconic Altar** compares guaranteed Dragon Essence at instant sell after tax with a sale after fees.
Only a plain spare with known upgrades can qualify. A weak listing, a Museum need, a collector's piece or
recent use blocks the advice even after "Don't need it". The [End guide](game/guides/dragons-and-the-end.md)
confirms the exception for naturally co-op soulbound Ender armor and equipment. The item list must confirm
that binding. Other bound gear keeps its usual protection. Without an essence quote or on an NPC profile,
the altar adds nothing. The page counts the winning amount once. Sacrificing destroys the item.

**Verdicts reuse what the mod already says elsewhere**: `ListingPrice` and `SaleFees` for the Auction House, `SellQuote` (with
`items.bulk_sell.min_gain_percent`) for the Bazaar or an NPC, `SalvageVerdict` with the salvage settings, and what the Museum menu
showed as missing. The Museum comes before a sale below `items.museum.resale_min`; an armor set only counts when all of
its pieces are free, and what all of them bring together is compared with that limit. Only one copy goes to the Museum, a
soulbound one first. A donated item can never be sold again, so a piece without a known price is *Your call*. `CleanRules` holds the order of the questions, `CleanRulesTest` one case per typical mistake.

| Stays in Keep | Your call |
| --- | --- |
| Worn, in a wardrobe set, the Accessory Bag, a toolkit or the Personal Vault | Anything upgraded: stars, recombobulated, books, gems, a reforge |
| In one of your [kits](#kits-itemskits) | Gear for a job (mining, farming, fishing, a dungeon class) or with Magic Find |
| On the shopping list, or a material any craft on it needs | Three or more pieces of one armor |
| Locked, in a locked slot, tagged, a pinned sack item, on the bulk sell keep list | A second weapon (never "you have another one"), pets, shards |
| Soulbound, no price known, can't be auctioned | Event items, cakes, dyes, skins, editions, unusual colors |
| Held or worn in the last 30 days of playing, gear in your inventory, consumables (also bait, arrow poison and Booster Cookies in sacks and chests) | A price that rests on fewer than 3 listings, or 1.5x over or under the usual one |
| Everything but dungeon loot on an Ironman, Stranded or Bingo profile | Shared co-op chests, island gear with only a resale estimate and older gear with unknown upgrades |

Salvage goes by what other players pay, on Ironman too, just like the marks in the Salvage menu: a drop that is dear or has no
price is never called a plain one. One seller's far too low price does not count, the usual price does. The top of the page says when
prices are missing or an hour old or more.

Island gear with a fingerprint gets its own row. Its estimate combines the lowest BIN and the resale share
of that copy's upgrades before fees. Soulbound gear stays under *Keep*. Missing quotes, old observations
and incomplete details stay out of *Can go*. Reopen a chest to refresh its upgrade estimates.

Plain gear moves to *Can go* only when an equal or better copy stays, or when 14 days of playing passed without you holding or
wearing it, counted from the day **this very item** was first seen or last used (`CleanDays`). Before that it says "No use seen
yet". Only days on which you play count, and the Rift, where you carry other things, does not. An item is known by a one-way
fingerprint of its own id, so it keeps its days through upgrades and from page to page; without an id it goes by its name, and
another copy starts all of them over. What lies nowhere we can see for more than 3 days of playing is forgotten and starts over too.
Whatever is unclear, an older or a damaged save included, makes an item younger, never older.

What the Museum misses comes from `MuseumReading`, so it is known with Museum donations switched off as well.

**Your word** wins: **Keep** and **Don't need it** hold per profile, **Undo** takes them back. Not even *Don't need it* lets go of
something worn, locked, in a kit or on a list. **Mark in menus**, or `/sbu clean mark` for all of *Can go*, outlines slots in
gold for 15 minutes; `/sbu clean stop` ends it. The main button opens the place, or outlines the chest at home.

To know what a stored piece is worth, storage pages now also keep what was put into gear (stars, books, gems and the like, never
an owner's name or the item's id). Pages read before say "Open Backpack 3 once more".

## Kits (`items.kits`)

`/sbu kit save fishing` remembers what you carry and wear right now: tools, weapons, consumables, armor, equipment and
the pet. `/sbu kit fishing` says later what is missing and where each thing lies: "fishing: 2 missing. Backpack 3: Rod
of the Sea. Sacks: Sea Soup (3 of 64)." (#1696). Nothing is ever moved or clicked for you.

**While you get it together.** With items missing, the page in the Storage menu and the slots in backpacks, Ender Chest
pages, the wardrobe, the Accessory Bag, the Pets menu and island chests are outlined in blue. A small card beside these
menus lists the rest by place; a press on a line opens that place or takes the amount from the sacks, one command a
press. In the Rift it only shows the places. One line says when you have it all, or what cannot be found once the known
ones are with you. **Stop**, `/sbu kit stop` or 15 minutes without progress end it. It survives warps.

**What belongs.** Loot, materials, fresh dungeon drops and menu buttons are left out by themselves. `/sbu kit` opens a page with
a tab for each kit: **Leave out** and **Put in** change the choice, and saving the kit again keeps it.
`/sbu kit add fishing` adds the held item, or puts it in the place of a missing one of its kind. `rename` and `delete`
do what they say. Up to 30 kits of 80 items for each profile.

**What counts as the same item.** Your own copy first: Hypixel gives gear a number of its own, of which we keep a
one-way fingerprint. Upgrades, reforges and new names change nothing, and the kit takes over the new name. If your copy
is known to lie elsewhere, a twin you carry does not count and the page says "Another one is with you". Only when nobody
knows where your copy is does another of its kind do. Stacks need half of what you saved, or one with **One is enough**.
One item may be in any number of kits. Reopen older island chests once so Kits can tell your copy from a twin.

**Where it looks** is what [Storage search](#storage-search-946) remembers. The wardrobe, Accessory Bag and island chests are
known only while their features are on, and a place counts from the first time you opened it. Places not seen for longer than
`items.storage_preview.stale_hours` say how long ago. A pet nobody has read is never called missing.

Values for your own widgets and rules: `items.kit` and `items.kit_missing`. The experimental `SavedKits.SAVED` lists the names, so
that another card can offer `/sbu kit <name>`. `StoragePlaces` is the one search behind this and `/sbu storage`.

## Crops for Carrolyn (`items.carrolyn`)

Carrolyn in Scarleton on the Crimson Isle takes 3,000 of each of eight rare crops (Exportable Carrots, Expired Pumpkin,
Fine Flour, Half-Eaten Mushroom, Potted Cactus, Prickly Kiss, Supreme Chocolate Bar, Warty) for lasting +5 Health and
+12 Fortune for that crop. Their tooltip counts what you have in the inventory, sacks and the storage pages you have
opened: "Carrolyn: 2,940 of 3,000". One small notice when it is enough (`alert`), with the command that leads to her
(`/sbu area carrolyn`), and the trigger
`items.carrolyn_enough` (`item`). Once you open **Miscellaneous** in the SkyBlock Level guide, crops
Carrolyn already has say so and are no longer counted. Ids and amounts are from NotEnoughUpdates-REPO (MIT).

## Last storage page (`items.last_storage`)

`/last` opens the Ender Chest page or backpack you used last, `/last 2` the one before it, so pressing that again swaps between
two pages. `/last ec` and `/last bp` open the last one of that kind. A page counts however it was opened: by a command, a
menu click or a page button. The pages are kept with the profile. Until one is known, `/last` opens `/storage`. Rift Storage does
not count, since no command opens it. One press sends one command, also from a command key (`/sbu key`).

## Menu panels (`MenuPanels` service)

`MenuPanels.add(owner, contents -> element)` draws an `Element` beside the open menu in the HUD's
theme; `MenuContents` has the menu (if the reader knows it) and the SkyBlock items in the menu's
own slots, not the player's inventory. Panels rebuild only when the contents change or once a
second, otherwise the cached draw list is replayed (`core.item.MenuPanelRegistry`). The platform
(`platform.item.MenuExtras`) draws the search box and places panels to the right or left of the
menu, narrowing them to the wider free side when needed so slots, buttons, search and hover cards
stay clear. The search box is our own drawing (not a vanilla text field), takes
the keyboard only while focused, so typing "e" never closes the menu; the query logic is
`core.item.ItemSearch` and `MenuSearchState`.

Experimental `MenuPanels.addHover(owner, (menu, hovered, shiftDown) -> element)` asks providers
about occupied menu slots. The first non-empty card appears on the left beside the hovered row. Its separate draw list
refreshes on title, slot, item, Shift or theme changes and once a second. Providers read cached
state on the client thread and return `Element.EMPTY` to pass.

**Tooltips stay readable.** `platform.item.PanelSpot` places every card. It keeps its home spot
while that is free, and otherwise takes the nearest place on the screen that hides least of the
tooltip, the menu, the search box and the other cards. A hover card may lie on the menu when there
is no room beside it; a standing panel never moves onto the menu for a tooltip that fits elsewhere.
The tooltip's place comes from the last frame, so a card settles one frame after the tooltip.
`PanelSpotTest` checks every chest slot at GUI scales 2, 3 and 4 in a 1920 x 1080 window.

Experimental `MenuPanels.add(owner, provider, parts)` makes a panel answer to the pointer, also
beside the player's own inventory: `parts` names a `PanelPart` for an element, with an `ItemTip`
(a stored item's name and lore, drawn as the real tooltip) and a `MenuButton` for a click.
`SkyblockState.menuTooltip(slot)` gives a menu item's name and lore with their colours to store.

## Sign suggestions (`SignSuggestions` service)

`SignSuggestions.add(owner, provider)` registers a local offer for a sign's lines. The first
provider with a suggestion wins. A suggestion has a short label and 1 to 15 digits, optionally followed by a decimal point and one digit. On 26.4,
`PriceSign` reads the messages through an optional accessor and Tab fills the focused vanilla
edit box once per press. If access fails, providers get an empty list and Tab copies instead.
There is no automatic clipboard write, submission or screen close.
Providers can offer up to six choices, with Tab cycling forward and Shift+Tab going back.
The label previews the next Tab choice and shows its position only for multiple choices.

## Item protection (`ItemGuard` service)

The [Huntrap guard](foraging.md#huntrap-guard-598) uses `Action.MENU` for pickup, shift-click and number-key swaps on a menu’s own slots when no other action recognises the menu.

Drops, NPC sales, salvage and trades use whole-stack value (`min_value` defaults to 1M, 0 disables it), rarity
(`min_rarity` is off by default, includes pet tiers) and the same lock list. Hold an item and
run `/sbu protect` to toggle its slot lock. The comma-separated `items.protection.locked` setting
stores a UUID when present and otherwise the item ID, covering every stack of that ID.

**Few questions (Marc, 2026-12-29).** SkyBlock asks twice before a drop itself ("You must double tap the drop button to drop
this item!", its setting Double Tap to Drop). So `drop` is off by default and only locked items are asked about: our
question, SkyBlock's, and it drops. It took four presses before, because our yes was forgotten after one press. A yes now
holds: 3 seconds after the last press for a drop, 60 seconds for the same item in a sale, a salvage or a trade, so the
button that completes it does not ask again. `min_rarity` is `off` by default (it was `legendary`): what counts is worth,
from `min_value` (1M coins). A shop that pays nearly the full worth is never asked about. Locked items always ask, whatever
the switches say. Saved old defaults follow once (`SettingMoves.calmGuards`).

**Fewer still (Marc, 2026-12-30: "It even asks me before I drink a god potion").** Being rare or dear is never a reason to
ask. A question by default needs three things: the player loses something for good, it is likely a mistake, and SkyBlock does
not ask itself. What is left:

| Asks by default | When |
| --- | --- |
| Locked items and slots | always, the player asked for it |
| Sale to an NPC | pays under half and loses 1M coins or more |
| Sell Inventory or Sacks Now | 500k or more lost on items going for under half |
| [Bazaar order](#bazaar-order-check-itemsorder_guard), [BIN auction](#one-more-click-for-a-bin-far-from-the-market) | the typed price is far off |
| [Supercraft](#supercraft-loss-guard-itemssupercraft_loss) | the materials sell for far more than the result |
| [Inferno Minion fuel](#inferno-minion) | a click that would throw burning fuel away (Marc, 2026-12-28) |

Using an item, Quick Craft, salvage and trades ask nothing: `items.protect_use`, `items.quick_craft`, `salvage`, `trade` and
`dungeon_salvage.guard` are off, and `bulk_sell.keep` is empty. Each can be turned on. Saved old defaults follow once
(`SettingMoves.fewerGuards`). A new guard follows the same three points.

The `sell` switch defaults on, `salvage` and `trade` off. NPC sales also warn when the NPC pays
strictly less than `sell_ratio` (default 0.5) of the estimated value and the stack loses at least
`sell_min_loss` (default 1M coins, 100,000 until 2026-12-30). A lower `min_value` also asks about a sale that loses at least that much. Both quotes must be known for this check. For example,
selling 250 gems worth 5,000 each at 1,000 each loses exactly 1M coins and triggers a warning.

The optional input hook checks drops, clicks and shift-clicks on your own items and cursor placements in
recognised menus: a shop, a salvage menu and a trade take an item on a plain click too. A click that would also
take the item out of a locked slot asks once, about the more costly of the two. Sell Inventory scans player stacks. The salvage button checks staged items.
A bulk warning names the first protected item and counts the rest. Repeat the same action within
3 seconds to proceed. Bulk confirmation requires the same ordered stack identities and counts.
Rift and visitor menus are excluded. Errors allow input. Check hook availability with `/sbu status`.
The [menu patterns](game-state.md) and salvage layout still need live recordings.

`item_protection.blocked` counts stopped inputs this session. `item_protection.coins_saved` adds
positive known losses on guarded sales and reverses the estimate on confirmation. This measures
prevented attempts, not wallet changes. `item_protection.sale_blocked` fires for each protected
stack with `item` (display name), `npc_price` and `value` (stack totals, zero for missing quotes).

Bazaar prices use the best current order: `buy_summary[0]` (lowest sell offer, instant buy) and
`sell_summary[0]` (highest buy order, instant sell), falling back to `quick_status`.
Right-click use of consumables has its own guard, see [Consumable use guard](#consumable-use-guard-371).

Use [slot locks](#slot-locks-436-itemsslot_lock) to protect a position independently of the item marked by `/sbu protect`.

## Sack changes (#260)

`items.sack_changes` reads the counts in each SkyBlock sack summary and prices the listed items
at arrival. `price` defaults to `market` (Bazaar sell, lowest BIN, then NPC). Choose `npc` for
NPC sales only. Net is additions minus removals, so equal-value compaction and round trips
cancel out. A one-way withdrawal is negative. These are sack flows, not wallet profit or stored contents.

- `chat` defaults to `compact`. After the first readable message it replaces the raw line with
  e.g. `[SBU] Sacks +1,204 −3 · +2.31m`. Calm chat folds raw summaries into System but leaves
  the priced line visible. With missing or unreadable hover, only counts are tracked and the
  original line stays subject to normal chat folds.
- `value` keeps the original and adds a priced line. `hide` suppresses readable summaries after
  the same warm-up. `off` leaves chat alone. Tracking and [rules](customization.md) continue.
- `min_value` filters output by absolute net (0–1 billion, default 0). `merge_seconds` combines
  messages by item for up to 300 seconds (default 0). Hover for the top 12 by absolute net,
  added and removed totals, source and omitted counts. A tilde marks partial estimates.
- The Sacks card below Bits shows rolling net over `window_minutes` (1–60, default 10),
  session rate and up to `hud_rows` items (0–8, default 4). Normal HUD row limits apply.
  The details key expands the card and the editor shows all rows.

Values are `sacks.last_net`, `sacks.last_change`, `sacks.window_net`, `sacks.session_net`,
`sacks.net_per_hour` and `sacks.top_items`. Profile changes clear the window and pending batch.
A warp does not: a summary that comes before the profile is known again counts for the last profile.
The per-profile tracker counts messages and saves added, removed and net values from priced rows.

**Unverified** until a minute of farming or mining with `/sbu record` confirms 26.4 ShowText,
separate hover siblings, added/removed headers, row wording, “other items” and the trailing
“This message can be disabled” note. Check gemstone, rune, trophy fish and enchanted book names
against `idForName`. Scrub all chat and hover text before sharing.

## Sack contents (#394)

Open a sack to remember its contents on the current profile. On the sack list, hover a sack
for its top items, fill and last reading. The panel beside the list sorts sacks by known value
and flags unread icons. Inside a sack, the existing slot percentages and menu value remain in
charge. The separate [sack changes](#sack-changes-260) feature measures flows.

Outside contents pages, item tooltips show **In sacks** for positive amounts. Local suggestions
for `/gfs` and `/getfromsacks` favour held items, show amounts and offer the stored count as the
second argument. Accepting a suggestion only fills the player's chat box.

### Certainty and age

A plain count is a menu reading, kept up by chat since,
a trailing **+** means at least this much and **~** marks doubt. A withdrawal below
zero clamps the count to zero and puts it in doubt. Truncated summaries count the omitted
items. A summary covers its last seconds (`Last 30s.`), so a sack opened inside them can already
hold part of it. The count from before the opening plus the summary is used then. If that count
is unknown the menu reading stays, as at least (+) or in doubt (~). Summaries without readable rows count all additions and removals as unknown. Every
sack read before such a gap stays in doubt until reopened, even after a restart. The unknown
count is for this session. Age measures time since the last menu reading, never since a chat
change. HUD age updates with the snapshot and hover age when the card is built.

A summary or an opened sack in the seconds after a warp, before the profile is known, waits and is
counted once the profile is known. Pinned sacks and Sack watch do the same.

Fill uses only entries with known capacity. Compact capacities within 1% of one, two or three
identical [sack tiers](game/economy-minions.md#sacks) snap to the exact capacity. **~** marks
other compact estimates. Gemstone qualities have separate counts. Items use the menu ID,
then a price lookup by name, then a local name key. A missing price shows **?** and leaves
a **+** on the known total.

### Settings

Under `items.sack_contents`, add the hidden **Sack contents** card in `/sbu hud`. It works
throughout SkyBlock. The details key expands the list.

- `price` defaults to `market` (Bazaar sell, lowest BIN, then NPC). Choose `insta_sell` for
  Bazaar sell, `sell_order` for Bazaar buy or `npc` for NPC sell alone.
- `rows` defaults to 5 (1–12). `sort` defaults to `value`, with `amount`, `fill` and `name` available.
  The HUD `filter` starts empty. Combine words in the name or ID, exclusions like `-enchanted`,
  `sack:mining`, `full` and stack values such as `>1m` or `<=500k`. Comparisons accept
  `>`, `>=`, `<`, `<=` and k, m or b. All terms must match.
- `near_full_percent` defaults to 90 (50–100). `stale_hours` defaults to 24 (1–720).
- `hover`, `panel`, `tooltip` and `gfs` start on. `require_shift` starts off.
- `full_alert` starts on and `full_sound` off. A chat change crossing into full gives a local
  line at most once per item per ten minutes. Menu readings are silent.

### Values and triggers

The `items.sacks_` values are `value` (known coins), `items` (total units), `kinds` (positive
counts), `unpriced` (held kinds without a price), `full`, `near_full` (excluding full), `known`
(sacks read), `oldest_hours` (one decimal), `unaccounted`, `top` (highest value item) and
`filtered_value` (all matching stacks before the row limit).

`items.sack_read` gives `sack`, `items` (held kinds), `value` (whole coins) and `full` (count).
`items.sack_full` gives `item`, `item_id` (empty if unknown), `sack`, `amount` and `capacity`
on a chat crossing. `items.sacks_forget` takes no fields and clears this profile's saved sacks.

### Not verified yet

Use `/sbu record` while opening `/sacks`, the Sack of Sacks, a Small or Medium plain sack,
a Large Enchanted sack with multiple pages if available and the Gemstone Sack. Compare list
titles, icon names, contents titles and page suffixes. Check item IDs, exact `Stored:` and
gemstone lore, rounding versus truncation, and rune and trophy fish layouts. Farm or mine for
a minute to capture summaries including `and N other items`. Compare hover sack names and
size words with the titles. Withdraw with `/gfs` and use “Sell Sacks Now” to see whether each
prints a summary. Correct wording in keyed patterns or the data repository.

### Not done yet

A scrolling searchable browser needs a screen API and could join `item-storage`. Special
rune and trophy fish layouts beyond plain `Stored:`, enchanted book or pet sacks, and
membership never seen in a menu or hover are outside this feature. Sharing counts with
visitors, slayer, pickup log or Bazaar helpers needs a later API. The feature never sends
or queues commands, clicks items or opens sacks.

## Pinned sack items (#490, `items.sack_pins`)

Add **Pinned sacks** in `/sbu hud`. The feature is on by default and the card starts hidden.
It starts from the counts saved for the current profile. Sack menus and the hover rows of `[Sacks]`
summaries update its own copy. Forgetting sacks clears it. The feature never opens a sack, clicks or
sends anything to the server.
The sacks are counted and saved as long as one of Sack contents, Pinned sacks and Sack watch is on
(`SackCounts`). Some thirty other features ask what lies there, so switching off Sack contents only takes
its card, panels, tooltips, `/gfs` suggestions, `items.sacks_*` values and alerts.

### Picking pins

Open `/sbu settings sack pins` and put up to 12 names or SkyBlock IDs in `items`.
Try `Coal:20,160<10; ENCHANTED_DIAMOND:1.5k, Enchanted Coal<1k:20k`.
Separate pins with commas or semicolons. Use `:` for a goal and `<` for a low mark in
either order. Positive whole counts accept thousands separators and decimal multiples
of `k`, `m` or `b`. The first spelling wins regardless of case. A bad amount leaves
the rest of the pin working and adds a hint.

**Pin key.** Bind **Pin or star hovered item** in Controls (unbound at first) and press it over an
item in a sack, any menu or your inventory. Press again to unpin. Goals and marks typed in the list stay.

IDs take priority over keys, exact names and unique parts of names. Unmatched or
ambiguous pins stay visible. Open the item's sack to teach the card its contents.
There is no online sack list. A plain count comes from a menu and follows the changes since
that reading, a trailing + means at least this much (chat alone) and ~ means the amount is in doubt.
Missing or truncated hover details can leave counts uncertain until a fresh reading.

### Settings

All settings are under `items.sack_pins`. The `items` list starts empty. With `fill`
set to `recent` (default), the most recently moved items fill spare places up to
`rows` (6, range 1–12). Choose `none` to show only pins. Recent rows show stored
counts and never contribute to pin totals or alerts.

With chat open, left-click the card to cycle `detail` through `rate` (default),
`value` and `fill`. The header sums priced pinned stock, with a trailing + for missing
prices. Set `price` to `market` (default), `insta_sell`, `sell_order`, `npc` or `off`.
Changes flash for `flash_seconds` (4, range 0–30, zero disables). The hourly rate uses
net changes over the span of at least two summaries a minute apart within
`window_minutes` (10, range 1–60). A positive rate adds time remaining below the goal meter.

Only a summary crossing a threshold gives a local alert. Menu readings silently reset
the baseline. `goal_alert` and `low_alert` enable three-second lines by default.
`sound` adds a ping or warning and starts off. A flash or low pin keeps the card active.

### Values and triggers

Use `items.sack_pins_value` (absent with pricing off), `items.sack_pins_count` (resolved),
`items.sack_pins_unresolved`, `items.sack_pins_low`, `items.sack_pins_goals_done`,
`items.sack_pins_text` (resolved counts in order) and `items.sack_pins_last_change`.
Each moved pin fires `items.sack_pin_changed` with `item`, `item_id` (empty if unknown),
`amount`, signed `delta`, `goal` (−1 if absent) and `certain` (false for + or ~).
`items.sack_pin_goal` and `items.sack_pin_low` carry `item`, `item_id`, `amount` and
the crossed `goal` or `low` even with alerts muted.

### Not verified yet

Use `/sbu record` while opening `/sacks` and two or three sacks, including a large
enchanted sack with pages. Farm or mine for several minutes to capture multiple
`[Sacks]` summaries including `and N other items`, then withdraw with `/gfs`.
Compare menu names with hover names, check pinned counts against the rows and
check whether summaries arrive often enough for a useful rate.

### Not done yet

Per-change chat notifications
belong to `chat-sack-watch`. Combining inventory, storage or other sources, sharing
presets and keeping separate pins per island are outside this feature.

## Sack watch (#538, `items.sack_watch`)

Set **Sack watch → Items** in `/sbu settings`. The feature starts enabled with an empty list.
It reads the same summary hovers as Sack changes and works when that feature is off.
Alerts stay local. The watch never opens a sack, clicks or sends a message.

```text
Enchanted Carrot +10k; ENCHANTED_DIAMOND =1.5k; Cropie quiet +5; *Gemstone <20k/h
```

Separate up to 16 entries with semicolons or commas. Thousands commas stay in numbers.
Use positive whole counts or decimal k, m and b amounts that resolve to whole counts.
The first spelling wins for duplicates. A bad modifier leaves the other settings intact.
Matching ignores case and prefers an exact SkyBlock ID, then an exact display name, then
the first matching wildcard. Only `*` expands. `Coal` skips Enchanted Coal, and names work
even when prices have no ID. Wildcard matches have separate thresholds and cooldowns.

Each summary nets additions and removals for the same item. Only positive results count.
Plain gains alert by default. Combine these modifiers in any order.

- `+10k` marks each 10,000 gained this session. One batch reports the highest multiple crossed.
- `=1.5k` marks a rise from below 1,500 stored to at least that much. The read-only mirror
  starts from saved Sack contents and updates from menus and summaries. Menu readings are
  silent. Open the sack once for a baseline. A lower bound (+) can cross a goal, and ~
  marks a doubtful total. Missing or truncated hovers count as unseen once per summary.
  Only visible rows contribute gains.
- `<20k/h` warns once when the rate falls below 20,000 per hour after reaching that pace.
  Recover to that pace to re-arm. The rate uses gains in the window divided by the time
  from first to last gain, with at least 60 seconds between them. An empty window is zero.
  Checks run on summaries and every 20 ticks. An unknown island pauses checks. Changing
  islands clears rate history. Changing profiles or disabling clears the session.
- `quiet` keeps threshold alerts and rules while muting ordinary gains for that item.

What you put into a sack yourself is no gain: items that left your inventory while a sack menu
was open are taken off the next summary, once and for up to a minute. A summary that arrives while
the sack is open waits until it closes. Both still count towards a stored total (`=1.5k`).

One alert lists up to three items, largest gain first, then `+N more`. Chat hover gives the
full list with session and stored amounts. Same-tick messages merge. Ordinary alerts are
at least five seconds apart globally. Each item's cooldown holds and sums further gains
for the next summary after it expires (`+8 since last`). Thresholds bypass the cooldown.
A stored goal that Pinned sack items has just announced for the same item is not said again.

### Settings

All keys start with `items.sack_watch.`. Changes apply immediately. Entries that stay
on the list keep their session counts.

| Setting | Default | Effect |
| --- | --- | --- |
| `items` | empty | Watch list above |
| `alert` | `toast` | `toast` (small notice), `line`, `chat` or `off`. Off keeps values and rules active and mutes sound. |
| `sound` | `ping` | `ping`, `bell`, `rare` or `off`. Crossings use a level-up sound and stalls a warning unless muted. |
| `cooldown_seconds` | 60 | 0–900 per item. Zero allows every summary subject to the global limit. |
| `min_gain` | 1 | 1–1,000,000 for ordinary gains, including held amounts |
| `window_minutes` | 10 | 1–60 for rates |

### Values and rules

Use `items.sack_watch_text` for per-entry session gains and rates in `/sbu widget`.
`items.sack_watch_last` holds the latest merged message. Under the same `items.sack_watch_`
prefix, `session` sums gains, `count` counts entries, `errors` counts invalid modifiers and
`unseen` counts summaries with missing detail while watching.

Each `/sbu rule` event includes `item` and `item_id` (empty if unknown).

| Trigger | Additional fields |
| --- | --- |
| `items.sack_watch_gain` | `delta`, `session`, `stored` (−1 if unknown), `certain` on every gain, including held gains |
| `items.sack_watch_every` | `step`, `session` |
| `items.sack_watch_total` | `amount`, `goal`, `certain` |
| `items.sack_watch_stall` | `per_hour`, `floor` |

### Not verified yet

Use `/sbu record` for a few minutes of farming or mining with a watch list on 26.4.
Check one versus two hover components, the Added items header, the wording and timing of
truncation, actual gaps against the Last Ns window and names unresolved by prices.
Put items into a sack by hand and check that no alert comes, also when its summary arrives
while the sack is still open. Compare `/gfs` with drop rows.

### Not in this run

Removal watches, per-island lists, click-to-pick items (needs a menu key API) and party sharing.

## Manual crafting guide

Use **Guide at crafting table** on a recipe in `/sbu recipe @craft`. At the table, press
**Show hovered item recipes** over an empty slot to search. The book's chest button collects
pinned recipes, resolved buy-list targets on the current profile and the last eight picks.
Pins and history last for the profile session. The active guide lasts through a warp or up to
five minutes away from the table.

Place each item yourself. Empty cells show the ingredient and amount. A gold plus shows how
many to add, a red x means remove or replace the stack, and a tick means enough. **Carried** and
**Grid** fund the displayed whole crafts. Withdraw **Sacks** stock first (a tilde marks an
estimate). For a shortage, check the suggested acquisition route. The cost adds CraftCosts
quotes for the chosen recipe's inputs and compares the batch with its output value. NPC
valuation uses NPC values on both sides. Incomplete comparisons stay hidden.

Without a pick, one match previews automatically. Choose among two or three by clicking the
output. A blank grid, no match or more than three possibilities stays quiet. Positions come
from the catalogue, including repeated ingredients. On a changed grid or catalogue revision,
the matcher checks only the smallest ingredient index bucket. The panel shares MenuPanels
placement and the ghost marks obey the tooltip exclusion used by other slot overlays.

The existing observed `menu.craft_item` (SkyHanni QuickCraftFeatures.kt) and
`sidebar.rift.mirrorverse` (Skyblocker Area.java, SkyHanni RiftApi.kt) select the layout.
Skyblocker SkyblockCraftingTableScreenHandler uses 10-12, 19-21, 28-30 and result 23,
shifted right one cell in Mirrorverse. Quick Craft remains separate. Verify both layouts
and catalogue pictures live, especially items without a known appearance.

## Quick craft (#272)

Off by default since 2026-12-30: a dear result is no loss, and the [loss guard](#supercraft-loss-guard-itemssupercraft_loss) covers
a bad Supercraft. `items.quick_craft.enabled` controls suggestions independently of item locks. The guard checks
the output stack at or above `min_value` (100,000 coins by default). It uses the item ID or,
for icons without one, a price lookup by plain name. Ingredient costs are outside this estimate.
With `unknown` on (default), missing prices prompt at `min_rarity` (default rare) or when rarity
is missing. Choose `off` to prompt for every unknown price. Use `allow` for case-insensitive IDs
or names separated by spaces or commas. Comma-delimited phrases also match as full names.
Each word still counts separately, so use an ID for a precise exception.

Click the same suggestion again within 3 seconds to confirm. The yes holds for 60 seconds after each craft: making six gems
stopped every other click before (recording 2026-12-30). `items.quick_craft_blocked` counts
stopped clicks this session and `items.quick_craft_last` gives the last name. Confirmation reverses
the known output value in `items.quick_craft_kept_value`. Each stop fires `items.quick_craft_stopped`
with `item`, `value` (−1 if unknown) and `reason`. Hook failures let the click through.

Record `Craft Item` (suggestions 16, 25, 34) and `Quick Crafting` to check
`Click to craft!`, the `Quick Crafting Slot` placeholder, whether icons have SkyBlock IDs and
whether their counts equal the output quantity. Grid and result clicks stay untouched.

### Darkened results

With `dim` on (default), every suggestion the guard would stop is darkened, by the same price, rarity and
allow list. The first click lights that one up while the second counts. Its tooltip says
**Click twice to craft** with the worth. The grid, the grid's own result and empty suggestion slots stay
untouched. SkyHanni darkens everything outside a curated list; ours leaves cheap results bright.

## Consumable use guard (#371)

**Off by default** (Marc, 2026-12-30): using an item is what it is for. Whoever wants it turns on Consumable protection.

On any SkyBlock island, `items.protect_use` checks right-clicks in the air and on blocks.
It recognizes [lore hints](game-state.md#consumable-lore-hints-371) so new items with matching
wording need no release. One use spends one item, so the guard quotes the unit price.
Chat names the item and gives the estimated value, “locked” or “price unknown”.
Release and right-click again within 3 seconds with the same item and stack count to confirm.
The game asks twice for one click at a block (block, then item); one confirmation covers both.
Holding the button after a stop silently blocks repeats until release.

The hook checks `ItemGuard.Action.USE` before the cooldown listener sees the input, so a blocked
use cannot start a cooldown. If registration fails, input passes through and `/sbu status`
reports the missing hook.

### Values and triggers

`items.protect_use_blocked` counts stopped uses this session. `items.protect_use_last` gives
the last stopped item's name. `items.protect_use_kept_value` totals known unit prices.
Confirming reverses only that use's contribution to the total. Each stop fires
`items.protect_use_stopped` with `item` (name), `value` (unit price or -1) and `reason`.

### Settings

All settings below use the `items.protect_use.` prefix. Lists accept case-insensitive IDs
separated by spaces or commas, and full names separated by commas. Changes apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `allow` | empty | Always allow these items, even when locked or listed in `protect`. |
| `protect` | empty | Guard these items even without a hint and at any price, including unknown. |
| `evolving` | true | Guard what still grows while you carry it, at any price: New Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby-Duck, Rosewater Flask, Not Very Moldy Bread (ids: Skyblocker). The grown form is another item. |
| `min_value` | 1,000,000 | Guard at or above this unit value. Zero guards every priced consumable. |
| `unknown` | true | Apply the rarity fallback when the price is missing. |
| `min_rarity` | legendary | For unknown prices, guard at or above rare, epic, legendary or mythic. Missing rarity or `off` qualifies at any rarity. |
| `tooltip` | true | Show “Guarded: use twice to consume” on guarded items. |

The shared `/sbu protect` lock takes priority over price and rarity for hinted or explicitly
protected items. Locking an ordinary weapon leaves its ability usable.

### Not verified yet

Run `/sbu record` with a Booster Cookie, God Potion, Travel Scroll and a player-head consumable
in the hotbar. Check all four hints on held items beyond recipe views and verify that
`/sbu status` shows “Item use guard: registered”. Test air and block clicks for no consumption
or cooldown on the first press, no confirmation while held and successful use on a fresh
second press. Check that NPC dialogue still opens. Items that still grow are
known by id and need no hint.

This release leaves out left-click snacks (which need an attack hook), entity right-clicks,
a data-repository list of unhinted consumables, per-item confirmation once per session and slot marks.

## Slot locks (#436, `items.slot_lock`)

Slot locks follow a position across item changes on every SkyBlock island. The feature is SAFE
and on by default. It can veto your input locally. It sends nothing and never clicks or moves
items for you.

### Keys

Press **H** over a player slot in any inventory or menu, or press it with no screen open to
toggle the selected hotbar slot. It was K until 2026-12-23, which also switches Iris shaders. Rebind it under **Lock or unlock slot**. Menu search keeps
the key while focused. You can mark an empty slot in a screen. Protection starts once a
recognised stack occupies it. The HUD draws marks only over occupied hotbar slots.

Release the drop key before pressing again. Holding it after a warning cannot confirm the drop.
Repeat the same action on the same stack and slot within three seconds to proceed. Bulk inputs
must match the whole batch. When `items.protection` stops the same stack first, you see its
reason, the slot guard is skipped and one repeat satisfies both for that action.

### Settings

One item is let go: Shining Coins in the Haunted biome of the Critter Safari, where they are thrown into the water.

`per_profile` (off) keeps a set for each SkyBlock profile, starting from the shared one. After a warp the last set stays
in force until the profile is known. Off again, the shared set counts.

Under `items.slot_lock` in `/sbu settings`, `slots` starts empty. Enter comma- or space-separated
indices from 0 through 35. Hotbar indices 0 through 8 display as slots 1 through 9. Storage
indices 9 through 35 display as inventory slots 1 through 27, left to right from the top row.
The key saves the list in ascending order. All switches default on and apply immediately.

- `drop` covers dropping in the world and throwing from a screen.
- `move` covers pickup, shift-click, swaps targeting a locked player slot and double-click
  gathering of matching SkyBlock IDs. The current input hook omits the number key, so a
  swap initiated over another slot can still take a locked hotbar stack.
- `sell` covers recognised NPC sales including Sell Inventory, salvage and trade. Slot indices
  apply while stacks are in player slots. Once staged in a menu, only item protection follows them.
- `marks` shows a gold square distinct from the item padlock. `tint` adds a warm highlight.
  `feedback` shows a brief line when you lock or unlock a slot.

**Item frames.** Right-clicking an empty item frame with a locked slot in hand, or with an item locked by
`/sbu protect`, is stopped the same way: a second click within three seconds places it. Taking items out of
frames and turning them stays free. It goes with the `drop` switch.

The list is shared across profiles. Other entity interactions, slot binding,
armour, equipment, offhand slots, reserving empty slots against automatic pickup and a command
to lock by number are outside this feature.

### Values and triggers

`items.slot_lock_count` counts locked slots. `items.slot_lock_blocked` counts stopped inputs
this session, once per bulk input. Both are Long values. `items.slot_lock_toggled` supplies
`slot` (zero-based Long), `locked` (Boolean) and `item` (name or empty). `items.slot_lock_stopped`
supplies `slot`, `action` (lower case) and `item` for the first stack stopped by this guard.

### Not verified yet

Record single and held drops from a locked hotbar slot. Test throw, pickup, shift-click,
number-key swaps in both directions and double-click gather in inventory, an NPC shop
(including sell-all), salvage and trade. Check the square glyph, hotbar marks over items,
empty inventory marks and the key and hook lines in `/sbu status`.

## Trade value (#351)

On any SkyBlock island, the trade panel shows your offer, their offer and the difference
in coins and as a percentage of what you give. Each side lists its largest stacks and coins.
An exact amount in coin lore takes priority over the short name. Estimates match tooltips
and storage, including enchantments, gemstones, potato books, Art of War, Recombobulator
and, with `items.value.stars`, stars and prestige.

A total ending in `+` is incomplete: an item has no price, or a part on it has none, as in its tooltip. The percentage is left out while either side is incomplete. Items without a price are
named once per side and get a gold `?` on their slot. The verdict is informational if missing value could reverse
the outcome. Otherwise gains and break-even use success, small losses warning and large losses
danger. NPC-only prices may understate value. The panel flags the largest lowest BIN deviation
per side against the three-day median in either direction. A dip or inflated listing can distort
the estimate, so the panel warns without replacing the price. Missing update times and prices
over 30 minutes old get a hint.

Within one menu the first full snapshot sets the baseline. Changes compare price keys, stack counts
and coins, ignoring slot moves and price refreshes. This check alone can miss equal-key swaps.
Recent changes show additions, removals and prices. Their added items get red `!` marks.
A drop of at least the minimum loss on their side gives a 1.5-second title and ping at most
once every three seconds. Unmatched items show `Reading trade...`. Partial snapshots cannot
fire change or loss triggers or replace the last full quote used for completion.

**Reopened trades.** For two minutes after a cancellation or close, the next trade with the same
named partner (ignoring case) can be compared with their last full, nonempty offer. A plain close
gets five seconds for a completion line, even if the next menu is already open. Cancellation allows
an immediate comparison. Completion, profile changes and warps clear the comparison. Only the latest
offer is kept in memory. Missing names disable matching and a cut-off title may prevent a match.

Empty offers stay quiet. While they put the same offer back, one calm line names what is still missing
(`Last time also: Second`), and items that return before the coins are still a refill. A replacement while an
old item is missing, a smaller stack, or a smaller sum of coins once the items are back shows **Not the same as before** with signed changes.
Red `!` marks follow the new stacks or reduced coin offer until the difference goes away. These
details replace their recent change block. Extra items, extra coins and clearly higher totals are safe.
The check matches copies regardless of slot. It compares price keys, UUIDs, reforges, enchantments,
stars, pet data and other upgrades, and compares priced unit values after repricing both offers
with the same data. Identical copies without distinguishing data can still pass. Estimates cannot
prove a fair exchange, especially with unpriced items. A missing item alone may just be a refill.

With `alert` on, the switch gets at most one title and ping per reopened trade, sharing the
three-second limit. It takes a drop of at least `warn_min_loss`, an unpriced swapped item, or
different item IDs with one display name containing the other, ignoring case.

This is display and sound only. Confirm blocking or delays, tracking the other player's acceptance,
personal lowball targets, breakdown tooltips in the panel and cross-session history are out of scope.

### Values and triggers

While open, `trade.open` and `trade.partner` identify the trade. `trade.give_value` and
`trade.get_value` include `trade.give_coins` and `trade.get_coins`. `trade.net` is get minus give.
`trade.net_percent` needs a positive give amount. `trade.unpriced` counts unpriced stacks.
`trade.changed_seconds` starts at the first change to their side.

- `trade.opened` supplies `partner` once per menu.
- `trade.changed` supplies `partner`, `side` (`you` or `them`), `added` and `removed` (up to three
  names each), signed `value_change` including coins and `coins_change`.
- `trade.switched` fires once at the first switch per reopened trade, even for a silent change.
  It supplies `partner`, `added`, `removed` (up to three names each), `value_change` including coins
  and `coins_change`, both signed against their previous offer.
- `trade.bad_deal` supplies `partner`, `net` and `percent` when a loss reaches both thresholds.
  It rearms after recovery.
- `trade.completed` supplies `partner`, `give`, `get`, `net` and `unpriced` from the last full
  snapshot once chat and close arrive within five seconds of each other, in either order.
  Cancellation discards the quote. The session log totals `trade.session_count` and
  `trade.session_net` reset on profile change.

### Settings

Under `items.trade_value`, `enabled`, `mark_slots`, `avg_check` and `alert` default to on.
`rows` defaults to 3 per side (0–8), `avg_percent` to 30 (5–90), `warn_percent` to 10 (0–100,
zero uses only the coin minimum), `warn_min_loss` to 1,000,000 coins (minimum zero), and
`change_seconds` to 10 (2–60).

### Not verified yet

Use `/sbu record` with a friend. Start empty, add a Bazaar stack, upgraded weapon or armour,
a pet and coins on both sides (1.5M and an odd exact amount). Have the friend remove an item
and add coins after inspection, then complete. Cancel a second trade, reopen with the same friend
and refill in reverse order. Try a cheaper look-alike and a smaller coin offer. Check that the red
mark follows the replacement and clears when the original returns. Check the title, rank and
partner, four rows of four columns per side, divider and button row, coin name and lore, and
completion and cancellation wording and timing around close. Check that every offer retains
its SkyBlock id and full custom data including enchantments and gems. Verify screen order against
menu slot order, especially duplicate ids and names. Assignment prefers the first unused matching
id and name, then the first unused matching id.

<a id="specialized-slot-labels-issue"></a>

## Specialized slot labels (#432)

`items.slot_text` remains SAFE and on by default. It draws one short label in the bottom-right
corner, and for books and Hunting Toolkit tools a smaller one in the top-left corner. It never sends
anything to the server. Existing item labels still win. Menu labels
apply only to the menu's own slots and can cover an item label there.

### Kinds and colours

| Item or menu | What the label means |
| --- | --- |
| Master Star / Master Skull | Star number 1–5 in red, skull tier in aqua |
| Kuudra Key | Basic through Infernal show 1–5 in white, aqua, green, gold and red respectively |
| Dungeon potion | White for I–II, aqua for III–V and gold for VI–VII, in digits |
| Rancher's Boots | Green at or below your cap, red above it. The cap is yours to set regardless of pets or gear |
| Evolving item | Green current bonus without the sign or percent symbol. The lore identifies it, so a new item with the same wording works too |
| Prehistoric Egg | Blocks walked in white, for example `4.2k` |
| Larva Hook | Harvests left in red for 0–1, gold for 2–3 and green for 4 or more |
| Garden vacuum | White below Phillip's limit, gold `40+` from 40 to 999, compact gold count from 1,000. Auction and trade markers suppress it |
| SkyBlock Menu | SkyBlock level in aqua |
| Bestiary / Garden upgrades | Family or upgrade tier in white, gold at completion. Locked grey dye families stay blank |
| Stats Tuning | Assigned points in white, unassigned points in gold. Zero stays blank |
| SkyBlock Guide / Power Stones Guide | Green ✔ for completed or learned, red ✖ otherwise when an explicit mark or learned line is present |
| Community Shop | Account upgrade level in white, gold `Max`, aqua `...` while upgrading or green ✔ to claim. The current menu must have a lime pane directly below the account tab |
| Dungeon Classes / Catacombs / Ready Up | Class and Catacombs levels in white |
| Manage Chips | Garden chip level in white, aqua at the maximum of its rarity (10 or 15), gold at 20. Grey dye chips stay blank |
| Essence shops | The perk level you have: the name shows the next one, so the label is one lower, in white. Finished perks in gold, level 0 blank. The essence icon shows your amount |
| Your Essence / Essence Guide | Amount owned in aqua, for example `2.3k` |
| Choose Pet | Pet level in white, gold from 100. An autopet rule shows the pet it equips. A rule with exceptions stays blank |
| Bingo Card | Your place on a finished goal in gold, up to 9999 |
| Gold / diamond dungeon head | Floor 1–7 of the boss, gold or aqua like the head |
| Edition number | Up to 9999 and never rounded, gold below 1000 |
| Enchanted book, top left | The enchantment in up to three letters, ultimates in pink: `Sha`, `FS`, `Wse`. Single-enchant books and Bazaar books |
| Sack, top left | Two letters for its kind, `Fi` for Fishing and `La` for Lava Fishing, pink for enchanted sacks. No two kinds share letters |
| Hunting Toolkit tool, top left | Red ❒ when the lore says the tool is part of a toolkit |
| /tab widget menus | Green ✔ for a widget that is on, red ✖ for one that is off (SkyHanni's strings, no recording yet) |
| Brewing Stand | Time left in aqua on the progress slot, for example `12s` or `1:05`, only while it brews |
| Bazaar | Enchanted book level in aqua using the existing book format. BUY and SELL orders are excluded |

### Settings

Under `items.slot_text.`, the item switches are `master_star`, `master_skull`, `kuudra_key`,
`dungeon_potion`, `ranchers_speed`, `evolving`, `prehistoric_egg`, `larva_hook` and `vacuum_pests`.
Menu switches are `skyblock_level`, `bestiary_tier`, `upgrade_tier`, `stats_tuning`, `guide_marks`,
`community_upgrades`, `dungeon_levels`, `chip_level`, `essence_shop`, `essence_owned`, `autopet_level`,
`bingo_rank`, `tab_widgets` and `brewing`. More item switches: `dungeon_head`, `edition`, `book_name`, `sack_name`, `toolkit` and `counters`
(accessories that count: Blood God Crest and Sigil, Runebook, General's Medallion, Pulse Ring, Soulflow Pile, Battery and Supercell,
Archaeologist's Compass, and Beastmaster Crests as a percentage of the next tier; it goes when the bonus is full. Lines from the live
recording of 2026-12-14). Bazaar books
share `book_level` and `book_name`. Only `community_upgrades`
defaults off pending tab verification. Set `ranchers_cap` from 100 to 1,000 (default 400).
Menu changes take effect immediately. Item and icon caches refresh within 20 ticks.

The top-left corner is `SlotDecoration.corner`, drawn at three quarters of the text size. A stack keeps
its count bottom right and our label top left, so the corner text is then left out. An overlay that only
fills the corner leaves the main text and the tint to the next feature. `corner` (More) moves every label
to another corner: bottom right (default), top left, top right or bottom left. With the label top left the
small text goes bottom right, and a stack then shows no small text. Not seen in the game yet.

The key **Slot labels** (Minecraft's Controls, not set at first) hides or shows these labels in every menu;
`key` (More) says how: hold to hide (default), hold to show or press to switch. A switched state stays through
warps until the game closes. Marks of other features, such as profits or solver numbers, always show: a feature
opts in with `SlotOverlays.followLabelKey`. A second key, **Tooltips: name only (hold)**, cuts tooltips to the
item's name while it is held; on an auction the price, seller and time below the line stay. Both work with
keyboard keys only and not while you type.

Book names follow one rule (`EnchantShort`: the first three letters of one word, else the
initials, `T` plus the crop for Turbo books) with a small table for clashes; a test keeps all 144 known
enchantments apart. A new enchantment gets a name by the rule and could clash until it is added.

Dungeon item quality (`items.dungeon_quality`), HotM, HotF and crop milestones have their labels in
their own features. The manager owns the Prices and items comparison summary.

### Brewing Stand

`items.slot_text.brewing` (on by default) works only in the menu titled exactly `Brewing Stand`, on SkyBlock.
While the stand brews, the progress slot (21) carries the time left, and a panel beside the menu, at most
120 pixels wide, names the ingredient (slot 13) and the right bottle (slot 42). Long names wrap between
words. A name with " or " is the instruction of an idle stand: then nothing shows. Potions keep their own
level label (`potion_level`).

The title, the three slots and the " or " rule come from SkyHanni `BrewingStandOverlay.kt`, which draws the
full names over the slots. Skyblocker, SBO, SkyOcean and Skysoft have nothing for this menu (Skysoft only
lists vanilla brewing recipes). No reference and no recording shows the progress slot's text while brewing, so
the time forms (`menu.slot_label.brew_time`) are UNVERIFIED. If the time is not recognised, the slot stays
clean and the panel shows the slot's own name instead. A total such as `Brewing Time: 20s` is not read as time
left. Nothing announces the end of a brew. Playtest step `brewing`; `/sbu guide` lists the menu too.

### Not verified yet

Record `ranchers_speed` and `blocks_walked`, the item IDs, and the exact lore on Rancher's Boots,
evolving items, the egg, Larva Hook and vacuums including auction and trade markers. Confirm the
titles, slots and marker items for Bestiary, guides, Garden upgrades, Stats Tuning, dungeon menus
and Community Shop, Manage Chips, the essence menus, Choose Pet, Ready Up and Bingo Card, especially the selected tab and final upgrade line. Check whether the SkyBlock
Menu leveling icon and Bazaar books carry SkyBlock IDs. Check ✔, ✖ and ❒ in the actual slot font. Check that the book name stays readable over the book at GUI scales 2 to 4.
The reference mods give no full example for the "You currently own" and Bingo rank lines, so our amounts and ranks are made up.
The replay fixtures use synthetic examples.

## Piggy Bank repair (`items.piggy_bank`)

After a crack or break, a six-second line gives the repair material and the manual
`/gfs enchanted_pork 8` command. ShareOffers only accepts chat messages. Nothing is sent.
Both repair recipes in `core/src/main/resources/skyblockultimate/recipes.json` produce
`PIGGY_BANK` from a cracked or broken bank surrounded by eight single Enchanted Pork.
The chest recipe makes a new bank and costs more.

The line checks inventory stacks and exact sack readings up to 24 hours old when it appears.
It names the source if there is enough, says what is needed when short and gives only the
material name for unknown stock. It waits for four seconds without damage or attacks after
respawn, drops pending news after a minute or a transfer and skips Dungeons and Kuudra.
The sidebar cannot prove a repair. Each known server gets one line per profile while the
game runs, or one per visit if the server ID is missing.

## Minion helper (#481, `items.minion_helper`)

Turn on **Mark opened minions** to work through a row. The last minion has a brighter outline.
The previous ones stay marked for their own timers. Walls hide the boxes. Opening the same
place refreshes it. Only the latest 60 places on this private island visit count, including
when visiting another player. None are saved.

Open a minion to see what its next tier still needs and what those materials cost now. The
helper prices only the remaining materials, less what your sacks hold. The game's own "You need X
more" already leaves out your inventory. A minion has no market price. Without a quote
the cost row is left out. If the menu does not say what is missing, the recipe does. The cost turns amber above your purse. The menu's action
times give the increase in actions per hour, calculated as `100 × (current seconds / next seconds − 1)`.
The panel shows storage gains and the cost per percentage point of extra speed when available.
A next-tier stats slot without a remaining requirement is treated as ready. Reopen after crafting
to refresh. Tier XII is treated as an NPC exchange and excluded from the craft ranking.

In **Crafted Minions**, each recognized icon shows its first uncrafted tier or a green ✔.
Hover for crafted ranges, the recipe's materials, how many you hold and what the rest costs now.
Hold Shift to see what to buy (**Buy**; **Needs** while the upgrade has no price, as on Ironman) and the storage gain. Every tier is priced from the first look, opened before or not:

- Recipes come from the mod's catalogue (NotEnoughUpdates-REPO, see [Recipe viewers](#recipe-viewers-921-itemsrecipes)).
- Items in sacks and inventory are free, also in a lower form: 1,600 cobblestone counts as 10
  enchanted cobblestone. Missing materials are bought in their cheapest form, also from an NPC.
- Tier XII shows its NPC, coin fee and upgrade stone materials. It is not part of the ranking.
- On Ironman, Stranded and Bingo only NPC shop prices count. Without a price the list ranks by the
  share of materials you hold.

**Slot cost** is the cheapest set of crafts up to your next minion slot, using each held item once.
It appears after every page has been read and enough priced crafts remain to reach the slot.
Both the ranking and the total skip recipes this profile is known to lack. The panel counts them once.
Hover a minion to see the required collection or Slayer level and your progress. An unread requirement
stays beside the suggestion. Crafting any tier proves access to that minion on this profile. Carrying one does not, since it can be bought.
The panel ranks upgrades across pages, with unpriced entries last. A **+** on the
unique count means some pages have yet to be seen this session. Previously seen ticks still
count. The [slot ladder](game/economy-minions.md) covers crafts alone, from five slots at zero
crafts to 26 at 650. Profile upgrades are separate. The tracker keeps up to 128 crafted
records per identified profile, dropping the oldest first.

On your private island the **Minions** card reads placed and total slots from the tab widget.
It shows up to four problems with HUD details held. A line without a status does not raise an
alert. With no tab widget, only the HUD details view shows the missing-widget hint.
All advice is local. The helper never clicks or sends a command.

### Settings

Under `items.minion_helper.`, the feature, `crafted_labels`, `cheapest`, `sacks` and `hud` start on.
`panel` (the next tier beside an open minion) starts off: Minion storage has that side. The card appears
on your own island while a minion needs attention.
`sacks` counts what your sacks hold.
`cheapest_rows` defaults to 5 (1–12). `price` defaults to `insta_buy` for instant Bazaar buys.
`buy_order` estimates an order using the instant-sell price. Both fall back to lowest BIN.
`bin` uses only lowest BIN. `ok_statuses` is a comma-separated list, case insensitive, initially
`ACTIVE`. Enable `status_alert` for a local line and `sound` to add a warning sound. Both start off.

### Values and triggers

- `items.minion_next_cost` and `items.minion_next_ready` clear on menu close or unknown readings.
  `items.minion_ready` fires once per minion and target tier during activation with `minion` and `tier`.
- `items.minion_slot_cost` is the slot cost while a Crafted Minions page is open.
- `items.minion_unique_crafts` is the menu's own total (`Crafted minions: 668/798`), known from the first page;
  without it, the ticks seen so far. `items.minion_crafts_to_next_slot` clears at the cap.
- `items.minions_placed`, `items.minion_slots` and `items.minions_attention` clear away from the
  island or without the widget. Attention includes grouped counts. `items.minion_status` carries
  `minion`, `tier` and `status` on entering attention, independently of alerts. The same name and
  tier must leave attention for 30 seconds before another notification.
  Coming back to your island does not report the same minion again until it was seen working.

### Not verified yet

Use `/sbu record` for a minion that can upgrade, one that cannot, all three Crafted Minions pages
and the island tab list. Check the requirement wording, wrapping and slot, both stat lines,
the upgrade icon name, tier marks, whether icons carry IDs, widget lines and status words.
Confirm the slot milestones against the game. The tests use synthetic readings.

Labels over the minions belong to [Minion storage](#labels-over-minions). The Bazaar key works on
**Hopper coins** (`hopper`) stand in a card beside a minion with a hopper: what it holds, and coins a day after
a second look at least ten minutes later. The time while you are away counts, as minions work then too. Fewer
coins than before means somebody emptied it, so the measurement starts again. Below that: the sum of all your
hoppers, their coins a day and the three fullest others with the age of the reading. Sums are what was last
seen, so they end in `+`. Places are kept per profile (the latest 64), only on your own island, and go when
the minion is picked up or the hopper is gone. Minion value also counts the coins. Values
`items.minion_hopper_coins` and `items.minion_hopper_per_day`, trigger `items.minion_hopper_emptied`
(`minion`, `tier`, `coins`, `per_day`).

Not included: last-emptied markers in the world. The Bazaar key works on
the materials of the [shopping list](#shopping-list-itemsshopping_list).

## Buying skill levels (`/sbu skill alchemy 50`)

`items.skill_buyer` (#1713) ranks what buys Alchemy and Carpentry levels, by coins for each XP at live prices. `/sbu skill alchemy 50`
and `/sbu skill carpentry 30` open it and set the [goal](everyday.md#skill-goals); without a level it takes your goal, or 50. The card
beside the skill's own menu has **Buy the levels**. Nothing shows by itself.

A row says how many crafts or rounds of three bottles the level takes, how many days, and what you pay in the end: materials, minus what
the items or potions bring, minus the coins of the levels. A plus means that you gain. The details list every material, the coins for
the first day and, for potions, the time with ten Brewing Stands (20 seconds a step). **Add to list** puts the materials on the shopping list,
only one day of them when the whole takes longer.

| Group | What is in it |
| --- | --- |
| Best first | Done within a week. **Cheapest mix** leads when several ways together save over 1M coins, or when none does it alone |
| Only one source for the price | Alchemy: brews whose NPC price only one source gives. Sell three first |
| Craft one first | Carpentry: gemstones, because nobody has shown yet that crafting them gives XP. Never in the mix |
| Takes over a week | At daily limits; what takes over 30 days is left out |
| Sales not known | No trade figures for a part or for what comes out |
| Unlock first | The recipe page said that it is locked |

**What limits a day.** A tenth of what the Bazaar trades of an item each day (the planner of minions uses the same share), 640 (6,400 with Shopping Spree) of an item from
an NPC shop, and 500M coins that NPCs pay. A day's amount is bought through the offers that are there, not all at the first price, and
sold into the orders until an NPC pays more. After tax. `items.skill_buyer.buy` counts with buy orders instead.

**The numbers** are in `skill_levels.tsv`, one source per row, built by `tools/recipes/build_skill_levels.py`: XP and coins of each level from
Hypixel's `/v2/resources/skyblock/skills`, the wisdom of a Booster Cookie from its lore (NotEnoughUpdates-REPO), and single facts of Fandom for
five brews and the other rules. The Minecraft Wiki is no source here, because its licence forbids commercial use ([why](research/fusion-list.md)).
Compared with it once, all 114 values were the same. The ingredient alone decides the XP; Glowstone Dust only raises the price. Carpentry gives 3% of what an NPC pays for the ingredients. Wisdom comes from Equipment and Stats (`menu.skill_buyer.wisdom`)
once you opened it, or from `items.skill_buyer.wisdom`; with the Cookie Buff known to be off, Your setup weighs a Booster Cookie.

**Checked** (`SkillBuyerTest`) against [skills.md](game/guides/skills.md) and Fandom: 55,172,425 XP and 17,259,100 coins to level 50, 45,000 XP from one
Enchanted Sugar Cane, 1,227 of them to Alchemy 50 (846 with 45 Wisdom, 26M before the level coins at the prices of 2026-12-24), and Carpentry
ingredients worth 12,500 coins for level 3, 100.7M for 25 and 1.84B for 50.

**On Ironman** (NPC prices) materials count at what an NPC would pay. Most crafts then lose nothing, so the fewest clicks lead.

**Left out:** items that only sell in the Auction House, because nothing tells how many sell; more than 5,000 crafts or rounds, which also removes
the crafts under 4 XP; the Brewing Stand itself; brews without a usable source for XP and price. The one that may matter is Enchanted Cookie
(Adrenaline). **Live checks pending:** that a Flawless gemstone follows the 3% rule, and XP and NPC price of a brew from an Enchanted Cookie: a
recording of both brings it back.

## Minion planner (`/sbu minions`)

`items.minion_planner` (#1710) ranks every minion for you. Nothing shows until you type `/sbu minions`; `/sbu minions 3d` also
says how often you empty them, `/sbu minions 20m` what one may cost, `/sbu minions auto` goes back to purse and bank.

| Tab | Order |
| --- | --- |
| Coins | Coins a day, after tax and what the fuel costs |
| Payback | Days until the minion has paid for itself, within 30 days |
| Skill XP | Skill XP a day when you collect by hand |
| Next slot | The cheapest crafts to your next minion slot, from the Crafted Minions menu |

For each minion it takes the tier, fuel and pair of upgrades that earn most, within your budget and a payback of 180 days
(`patience_days`). A minion that fills up before you come back is also tried with a storage chest, from Small to XX-Large, and gets one when
the chest pays for itself in the same time (only with `upgrades` on `auto`). A chest your minions of that kind already have counts for
free, once Minion storage has looked into it; where they differ, the smallest. Groups: **Best first**, **Save up for** (over the budget), **Unlock first** (a collection or slayer level you
lack), **Earns little** and **No price**. On the right: what a day makes, when storage is full, what each upgrade and fuel adds and
when it has paid back, a hopper against collecting by hand, the unlock, buying against crafting, and how much of the daily sales a
full island of them would be: from 10% on it says that they sell slowly.

| Setting | Default | What it does |
| --- | --- | --- |
| `empty` | `1d` | How often you empty them: `12h`, `1d`, `3d`, `7d`, `14d` |
| `budget` | 0 | Coins for one minion; 0 is purse and bank, and no limit where nothing sells for coins (NPC prices) |
| `fuel` | `auto` | `auto` compares Enchanted Lava, Magma and Plasma Bucket; or one of them, or `none` |
| `upgrades` | `auto` | `auto` tries every pair and storage chests; or `none`, `compactor`, `compactor_diamonds` |
| `patience_days` | 180 | The longest payback a dearer tier may have |

Items count at the price source of Minion storage, materials at that of the Minion helper, and on Ironman both at NPC value.

**The engine** (`MinionYield`) is shared with [Minion storage](#minion-storage-xp-and-production-514-itemsminion_storage), so the
page and the panel beside a minion say the same. Two actions are one harvest; speed boosts add up; the compactor turns items into
the enchanted forms that pay more, and never into one that a day cannot fill; when storage is full, production stops.

**The data** is `minion_facts.tsv`: drops, what a compactor makes of them, unlocks, fuels and upgrades, one source per row.
`python3 -I tools/recipes/build_minion_facts.py <NEU checkout> <cache folder>` builds it. The sources, in the order they are asked:

| Source | What rests on it |
| --- | --- |
| NotEnoughUpdates-REPO (MIT, notice beside the file) | recipes, the lore of minions, fuels and upgrades, slayer levels, and what a mob drops (Chicken, Cow, Zombie, Enderman and ten more) |
| Hypixel | its public collections list, and patch notes 0.27.3 for the Cave Spider's string. The notes were read in a copy, because hypixel.net could not be reached |
| Minecraft's own rules | what a block or a ripe plant drops, the rule is written in the row: clay 4, glowstone 2 to 4, redstone 4 to 5, lapis 4 to 8 |
| The Fandom wiki (CC BY-SA), single facts, page and revision in the row | crops with a bonus, logs, mithril, hard stone, Slime, Magma Cube, Rabbit's second drops, Revenant, Tarantula, Voidling, Vampire, Flower and the fish minions; also one diamond for ten items (Diamond Spreading) and what Corrupt Soil adds |

`single` marks a drop with one source and no rule behind it, `differ` one on which sources disagree (Hard Stone, Sunflower), `low` a weak
one (Sponge, Squid). The page says so on that minion. **Copper and Sven have no usable numbers**: the patch notes and lore name what they
fight, not how much it brings. They stand at the end of the Coins tab under **Drops not known** and are not ranked, and
their panel shows no items or coins until you set your own `items_per_action`.

The Minecraft Wiki is **no source** here, because its licence (CC BY-NC-SA) forbids commercial use: no row comes from it. Do not add one.

**Checked.** Several minions are worked out by hand from the printed seconds and the rule for their drop (`MinionYieldTest`). Once, on
2026-12-31, our values were compared with that wiki's: of its 99 amounts for 67 minions 89 are the same, 6 differ and 4 we do not have. The
six are Slime and Magma Cube (ours 10% lower), Revenant flesh (5% lower), Voidling obsidian (3% lower) and the two flowers of the Sunflower Minion (half: we
count one flower a harvest, and Fandom even three). It also lets Corrupt Soil work in the five fish minions, which the item's lore does not say, so we leave it out.

**Usual prices.** A finished minion counts at its usual lowest BIN, the three-day median (one day without it), and so does a material that only
the Auction House sells. One absurd listing, dear or cheap, changes neither the best tier nor the payback. An item that is sold there counts at
the lower of the two.

**Prices nobody can sell at.** Raw materials have thin buy orders and few offers: 163,000 bones at 8 coins do not exist. A raw item
is therefore worth at least its share of the enchanted item when it is bought, as it already was when sold. That makes tiers dearer
and paybacks longer than in lists that take the raw price.

**Left out,** because it is not proven or fits one minion only: Potato Spreading, Berberis Fuel Injector, Krampus and other
one-minion upgrades, crystals, Beacon and other boosts of the island, Derpy's double output, the Fishing Minion (no recipe) and the
[Inferno Minion](#inferno-minion), which has its own card. Who can use one (Blaze Slayer 3, or one was opened on the island) reads
**Not ranked** and where to look. The collection a chest recipe needs (Oak Log) is not checked. Snow I and Flower I are bought, not crafted, so their cost says **+ Tier I**.

## Bingo minion crafts (`items.bingo_minions`)

On a Bingo profile, new minion tiers you can craft right now from your inventory and sacks (`sacks`, on): the next tier
of a minion you carry, or a first tier you never had. Materials count also as a lower form that compacts into what the
recipe asks for. The [Bingo card](everyday.md#bingo-card-everydaybingo) shows the highest tier as “Craft Cobblestone
Minion II +1”; there is no card, title or sound of its own. Values: `items.bingo_minion`, `items.bingo_minion_crafts`.

Known tiers are the ones in the Crafted Minions menu (read by the Minion helper) and every one you carried since. A
minion placed before either was seen can be named once more. Known missing collections and Slayer levels rule out a suggestion.
An unread collection appears in parentheses. For special first tiers such as Sven, the helper waits for
proof from a recipe page or a known requirement you meet (Wolf Slayer 4 for Sven). With no entry for
that first tier, a Slayer level alone cannot open it.

## Minion storage XP and production (#514, `items.minion_storage`)

Open a minion to see the skill XP waiting in its visible storage. Hover a stack for its share.
A minion you never collected shows it too, from a table of base XP (below).
The first collection teaches the feature how much XP **you** get per item. That includes any
Wisdom, potion, cookie, pet, mayor and co-op effects in the observed gain. Changes in boosts
take further collections to show up. A green total covers every stored type. An approximate
total ending in `+` covers only the learned types. The panel lists how many are missing.
One learned form tells the others: after collecting cobblestone, enchanted cobblestone counts
as 160 of them, or as many as the table below says where that differs. A total with such a share starts
with `~` until that form was collected itself.

**Base XP before the first collection.** `features/items/src/main/resources/data/items/minion_xp.tsv`
holds skill and XP for 268 items, built by `python3 -I tools/recipes/build_minion_xp.py items.json` from
Hypixel's own item list (`experience`, `MINION_STORAGE`). The word **base** after a number means that
at least a part of it comes from this table: `~19.2 Mining XP base`. Learned and table shares are
simply added, each at its own rate, and your own rate replaces the table's as soon as there is one.
When a collection shows another skill than the one learned, the game has changed the item: the old rate is dropped and learning starts over.

- Base XP has no Wisdom, potion, cookie or pet in it, so you usually get more. Derpy's MOAR SKILLZ (+50%)
  is counted while the mayor data says it is active. We do not know your Wisdom, so we do not guess it.
- An item listed with 0 gives no XP: it shows nothing and does not count as missing.
- What the list lacks, such as Derelict Ashe, still needs one collection.
- Every compacted item gives its material times our recipe. Only Mithril does not: 0.1 raw and 64 enchanted, as Hypixel's list says.
- Until 2027-01-01 the table came from SkyHanni-REPO, with the XP of older recipes: Enchanted Cactus 12,800 (now 5,120),
  Super Enchanted Egg 16,560 (4,147), Enchanted Leather 115 (32), Enchanted Bread 1.8 (12).
- An Inferno Minion shows no XP per hour from the table, because one item cannot stand for its mix.

**From the first look.** A new, empty minion already shows what it makes, items and coins per hour
and when it is full. Product, tier speed and storage come from
`features/items/src/main/resources/data/items/minions.tsv`, built by
`python3 -I tools/recipes/build_minions.py <NEU checkout>` from NotEnoughUpdates-REPO (MIT, notice
beside the file). What one harvest gives, second drops too, is in `minion_facts.tsv`, the table of the
[Minion planner](#minion-planner-sbu-minions), with the same engine behind both. The second drops of the table count until your
own minion shows its real mix. The menu's own numbers always win, because they include every boost. When the
table's speed is shown, the card says **Tier speed, without fuel**.

**Storage chest.** Open the chest beside a minion and it shows the XP, items and free slots inside.
Hover a stack for its share. For 20 minutes the minion's own panel counts that chest in its total and
shows a **Chest** row. If a chest stands beside the minion and you have not opened it, the panel says
so. Collect All takes the chest too, so its items count when learning a rate. A collection with an
unopened chest, or one last seen over a minute ago, teaches nothing. The link comes from your own right
clicks on the minion and the chest. A left-clicked minion shows no chest row.
The feature is SAFE and on by default. It never clicks, collects or sends commands.

**Next tier.** The panel shows what the next faster tier costs, what it adds a day and after how long it has paid for
itself. Many tiers only add storage, so at tier V it names VII with the cost of both: `Tier VII 12.4k · +310/day`, `Pays back in ~40 days` (yellow over a year). All materials count at their price, also
those you hold, because you could sell them. The price source is the Minion helper's. The gain is the coins per hour
of this minion, with its fuel and upgrades, times the faster tier speed. For the payback of a tier, of one more minion and of the bucket that income counts after the Bazaar tax (or the Auction House fees for what only sells there; nothing comes off NPC prices), while the **Coins** row stays at the price; the card then says **Payback after tax**. Derpy's double output is left out because it
ends after five days. With an empty minion slot, **One more V** appears when another minion of the same tier, without this
one's fuel and upgrades, pays back sooner. When no higher tier is faster, the next one says **storage only**. Without a price for the product or a material (Ironman, for
example) there is nothing. **Add Lava Bucket** shows what an Enchanted Lava Bucket (25% of the tier's own speed, for good) adds a day
and when it has paid for itself, only while the fuel slot is empty and that takes less than a year. The slot number is
SkyHanni's and the name of the empty slot is a guess ("Fuel"): if it reads differently, the row never shows. Mithril Infusions are not weighed: no text tells whether a minion already has one.

When a stack shrinks, the feature adds up matching action-bar XP until the window after the
last decrease expires. Increases are ignored. An unfamiliar minion must give just one skill.
For Collect All, it subtracts known contributions for that skill only if exactly one item
remains to learn. Items that the table lists with 0 XP or for another skill are left out of the split,
so the rest can still be learned. It skips ambiguous splits, nonpositive gains and, after two samples, rates
more than tenfold above or below the mean. Each new sample gets equal weight through five,
then one fifth. The profile's `rates` label holds up to 256 IDs, dropping the least sampled
first. Closing early or switching minions discards a pending collection.

The displayed seconds between actions cover half a production cycle, so 14 s means about
128.6 actions/h. Multiply by the configured yield and double the output during Derpy's
Turbo Minions perk. Coins/h and XP/h assume the most numerous stored item (ties by ID). Behind a
compactor that is the enchanted form: items/h stays in raw items, coins, XP and time to full use
how many raw items one holds.
The panel omits missing rates and prices. Time to full uses remaining item capacity divided
by items/h, rounded up to minutes. Under an hour gets a warning. Full storage shows **Full**.

The opened minions also give `items.minions_known` (those that can fill up), `items.minions_full` and
`items.minions_next_full_seconds`, on every island, also with the labels off. On a co-op profile only minions opened
in the last day count, as somebody else may have emptied the others.

### Labels over minions

`labels` (off by default) writes over each minion you opened on your own island, so you see which one is worth the walk:

| Label | Meaning |
| --- | --- |
| `XI · full in 3h` | From your last look: what it held, its speed and its storage |
| `XI · full in 3h+`, `maybe full` | A chest stands beside it that you never opened, so this is the earliest time |
| `XI · full` | Red. Amber is less than an hour, or the uncertain one |
| `XI · 151k coins` | It has a hopper, sells what no longer fits and never stops. The coins it held |
| `XI · ~240k coins` | The same with what it earned since, from two looks at least ten minutes apart |

- A minion you never opened has no label: nothing tells what is inside.
- A chest beside it counts with 64 items per free slot, also when you open it later. Collect All empties it; after a last stack taken by hand it counts as not opened (`+`).
- Grey after seven days without a look. Someone else in the co-op may have emptied it, which nothing tells us.
- Up to 64 minions per profile are saved (tracker label `placed`). One is dropped after `You picked up a minion!`, and when its
  stand is missing for five seconds while you are within 12 blocks. Both need that you opened it, the second also that we once saw its head.
- `label_name` adds the name, `label_range` (24, 4 to 48 blocks) the distance. Walls hide the labels. Never on another player's island.

### Settings

All settings use the `items.minion_storage.` prefix and apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `panel`, `hover`, `xp_rate` | on | Storage panel, stack XP card and hourly XP row respectively |
| `payback` | on | Cost, gain and payback time of the next tier |
| `items_per_action` | 0 | 0 uses the usual drop: 4 for clay and snow, 6 for lapis, 5 for melon, 4.5 for redstone, 3 for glowstone and nether wart, else 1. Or set your own, up to 64 |
| `price` | `auto` | Instant sell, or the NPC price where [item values](#item-values-pricesvaluation) are NPC (Ironman, Stranded, Bingo). `bazaar_sell`, `bazaar_buy` and `npc` count on every profile. A raw crop or log counts as 1/160 of its enchanted item, and nothing counts less than an NPC pays. Bazaar prices fall back to lowest BIN, NPC prices to nothing: then the Coins row is absent |
| `window_ms` | 2500 | Wait 500–10000 ms for collection XP |
| `full_alert` | off | Show a local line on the first full reading per name and tier this session |
| `labels`, `label_name`, `label_range` | off, off, 24 | [Labels over minions](#labels-over-minions) |

### Values and triggers

While a minion is open, rules can read `items.minion_storage_xp` (learned subtotal, never from the
table), `items.minion_storage_xp_estimate` (the total on the card, with the table's share),
`items.minion_storage_skill`, `items.minion_storage_known` (every visible type that gives XP learned),
`items.minion_actions_per_hour`, `items.minion_items_per_hour`, `items.minion_coins_per_hour`,
`items.minion_payback_days` and `items.minion_full_in_minutes`. Unknown numbers are absent.
`items.minion_xp_rates_learned` remains available while the profile ID is known.
Each accepted sample fires `items.minion_xp_learned` with `item`, `skill` and `xp_per_item`.
`items.minion_storage_full` fires once per name and tier per session with `minion` and `tier`,
even with alerts off.

### Not verified yet

Use `/sbu record` with full and partial storage, locked slots and attached chests. Confirm
the provisional zero-based slots 21–25, 30–34 and 39–43, the placeholder names (`Locked`
or `Storage Slot Locked`) and whether `Max Storage` counts chest capacity. Record a single
stack and Collect All to check whether XP follows the contents change, how many lines appear
and whether 2500 ms catches them. Check co-op shares and Slayer minions (assumed Combat).
Check the default yield of one and compare `Time Between Actions` with fuel and Minion
Expanders. We assume the menu already includes speed effects from fuel, upgrades, beacons,
crystals and pets.

Check the chest's title (SkyHanni recognises `Minion …` without a Collect All button), that Collect All
empties it, and the usual drops above.

Check the base XP: collect one raw and one compacted stack without boosts and compare, first of all the
items listed above as odd. Check Enchanted Sugar's skill, and whether MOAR SKILLZ counts for minions.

**Second drops.** What lies beside the main item in the storage (carrots and potatoes with rotten flesh) counts into items
and coins per hour in the share it has there, once 64 of the main item lie in it. Before that, and in an emptied minion,
the main item stands alone. Flower, Fishing, Mushroom, Gravel and Inferno Minions give one thing *instead of* another, so theirs
are not added on top.

Check the labels: that a minion's stand wears a head and keeps its place, that the hopper's coins are in slot 28 (SkyHanni and
Skyblocker read them there), the height of the text, and what stands behind `You picked up a minion!`.

Outside #514 are shipping coins and an island-wide
income overview, which would need readings from every minion.

## Inferno minion

Open an Inferno Minion on your Private Island to see the fuel stack, cheapest cost of one fuel
and estimated net coins per 24 hours. **None** warns that no Inferno fuel was recognized.
The ordinary storage panel omits coins/hour here because one main item cannot represent the mix.

SkyHanni MinionFeatures.kt identifies fuel slot 19, pickup slot 53 and the eyedrops exhaustion
message. We prefer the SkyBlock fuel ID. Only an ID-less Inferno Minion Fuel can fall back to its
speed and specialty lore. Skysoft items.json supplies the 15 fuels, yields and tier times in
`features/items/src/main/resources/data/items/inferno_minion.tsv`. Each fuel lasts a day.
If tier base seconds divided by displayed seconds is below six, apply the fuel's 10x, 15x or
20x speed once. Otherwise assume the displayed time includes fuel. This split is provisional.
Rising Celsius adds 18% per minion up to 180%.

[Two actions](game/economy-minions.md) give one harvest. Four fifths produce the specialty,
keeping both endpoints for variable amounts. One fifth produces Crude Gabagool at
`items.minion_storage.items_per_action` (default one). Subtract one fuel quote from the
combined value. Missing inputs or Turbo Minions hide the estimate. Hypergolic's separate Rare
row shows Vertex/day. The independent wiki revisions in Skysoft obtain_sources.json give
Chili and Vertex per harvest, Reaper and Apex per item (double Apex at X and XI), and one
Ceramics at expiry. These rates are unverified live. None contributes to **Profit per day**. No eyedrop
boost is assumed without evidence of active charges. Gabagool the Fish has no known rate here.

The first snapshot with pickup present sets a baseline. Only a new stack high for each fuel ID
in that opening incurs a cost, frozen at the cheapest craft or purchase quote for each added
unit. Decreases give no refund. Running out of eyedrops on the island charges one
`CAPSAICIN_EYEDROPS_NO_CHARGES`. Loot comes from decreases by ID in the minion's own
storage. Close, tier change, profile change and island change break the comparison.
Session profit revalues loot at current prices and subtracts recorded expenses. Per fuel divides
by the number added, since actual burn time is unknown. Missing expense quotes stay unpriced
and suppress profit. NPC valuation hides costs, estimates and profit. Reset with
`/sbu tracker reset inferno_minion`. The next refresh reads the reset counters.

Under `items.inferno_minion`, `panel`, `expected`, `rare` and `after_collect` default on.
A priced collection uses the Minions HUD position for ten seconds, even with Minion Helper off.
It shows value and known profit without sound or banner.
The [values and triggers](customization.md#other-feature-triggers) expose fuel ID, count,
unit cost and the daily net range while open, plus session profit and fuel count.

**Guard is on by default** (Marc, 2026-12-28; [why a guard may stop a click](research/hypixel-rules.md#5-design-rules-derived-see-architecturemd-10)).
It asks only in the menu of your own Inferno Minion while an Inferno fuel burns in it, so nobody else ever meets it. `guard_grade` sets the minimum (any by default, epic or
legendary). It stops only the player's first local fuel or pickup click and shows the stack
cost when known. Repeat within three seconds to proceed. It sends nothing, changes no packets
and never moves items. A shift-click from your inventory asks too when it would put a different fuel in
place of the one that burns (any item with a "Minion Fuel" line, from NotEnoughUpdates-REPO's item lore,
not checked live). The same fuel, Collect All and placing with the cursor pass.

**Recording needed.** Use the optional Inferno playtest step. Capture both slots' names, IDs,
lore and remaining time, the storage layout and Collect All update order. Compare action times
with fuel and Rising Celsius, verify regular yield, removal returns, Derpy timing and the
eyedrops message. The grouped action time comes from item lore and remains unverified in menus.

## Superpairs memory (#559, `items.superpairs`)

During a round, equal letters mark the same reward. Green marks known pairs, amber marks single
cards and blue marks powerups. Brighter green points to the hidden partner of the card just
turned. With letters off, an exclamation mark identifies that partner. A remembered card keeps
showing its item while it is face down. That is a picture only: the real stack, its tooltip and
every click stay as the server sent them. Hover a remembered card
to see its icon, name, age in menu updates and partner position, counting rows and columns
from the top left of the menu.

The side card shows clicks left, known pairs, single cards, unseen slots, collected pairs and
powerups. It lists six pairs, the dearest first by what the reward sells for, and warns when clicks run short:
"Clicks for 2 of 3: take B, A". Pairs beyond your clicks lose their green mark. Face-up XP cards show their
amount and hovering a card shows its worth. During Instant
Find, turn an unseen card to spend the free match on a reward you could otherwise miss.

The helper reads menu snapshots only. It learns slots from hidden names alongside the expected
tier grid, so even an unfamiliar tier or material can work. Item type, name and nonblank lore
identify a reward, ignoring click prompts. This separates book levels and pets with different
stats. The newest unmatched face-up card identifies the current turn. Matching face-up cards
count as collected, including remembered cards that disappear. After the first zero-click
snapshot, only previously identified cards can count toward collection. The final reveal adds
no new memories. Closing or reaching rewards after seeing a card records games, total pairs
and best pairs by tier on the current profile.

### Settings

Under `items.superpairs.`, `enabled`, `marks` (tints), `letters`, `match_hint` (partner mark),
`items` (the remembered item in its slot), `panel`, `hover` and `advice` default on. Turn on `dim_collected` to darken completed pairs.

### Values and triggers

The prefix is `items.superpairs_`. While open, rules can read `tier`, `clicks_left` when shown,
`known_pairs`, `seen_once`, `unseen`, `collected`, `match_ready`, and the tier's `games` and
`best`. These clear when the round closes.

| Trigger suffix | Fields | When |
| --- | --- | --- |
| `started` | `tier`, `cards` | First contents |
| `match_ready` | `label`, `letter` | Once per open card with a remembered partner |
| `powerup` | `label` | Once per powerup slot |
| `finished` | `tier`, `collected`, `seen`, `clicks_unused` | Once per recorded game |

### Not verified yet

Use `/sbu record` through a round, ideally one 5×4 and one 7×4. Check each tier title,
the cycle of `?`, `Click any button!`, `Click a second button!` and the Instant Find prompt,
extra face-up lore, whether collected cards stay up or disappear, the Remaining Clicks item
and slot, whether mismatches flip back in one update or two, powerup names and lore, the final
reveal and `Experiment Over` or `Superpairs Rewards` titles. Compare Guardian cards of two rarities.

### Not done yet

Rewards, profit, XP per pair, ULTRA-RARE book alerts and dry streaks belong to
`item-experiment-profit`. Chronomatron and Ultrasequencer have their own sections. This helper never sends anything,
clicks, blocks or redirects clicks.

## Experiment profit and dry streaks (#566, `items.experiment_profit`)

On the Private Island, open an experiment menu to see session profit, profile profit,
profit per Superpairs attempt, loot, coin costs, Bits, Enchanting XP, attempts and the
current dry streak. The stake count follows the last stake read. Place the Experiments
widget in the HUD editor. It stays available for ten minutes after the last table menu
closes or for a minute after a claim. Changing island or profile clears the live reading.
The experiments tracker keeps separate totals for each profile.

### Before and after a claim

On Experiment Over, hover the reward item or read the Rewards section beside the menu.
The preview comes from slot 13 for Superpairs, slot 11 for add-ons or a matching task
item elsewhere. Only lines between the reward heading and claim prompt count.
Extra Superpairs clicks have no coin value and are skipped.

Only matching claim chat confirms a reading. Closing or declining adds no loot.
A reading expires 60 seconds after closing and increments Unclaimed in the hover.
When the screen was missed, the next three seconds of drop lines after a claim supply
the rewards. With a screen reading, chat only checks it. The summary shows the two
most valuable drops and XP. Hover it for the full list, today's profit (UTC) and dry count.

Books use `ENCHANTMENT_<NAME>_<LEVEL>`. Other items use the item list's name lookup.
The default `sell` mode uses instant sell. Choose `buy` for instant buy. Fallbacks are
one-day and three-day typical BIN, then lowest BIN, with NPC as a floor. Bottles use
the received count when available. A tilde marks the minimum estimate (five Grand,
one otherwise). Guardian uses the received pet price key or the cheapest known rarity's
lowest BIN with a rarity warning. Inventory-dependent summaries can take five seconds
or wait for menu close. Unpriced items stay in the count at zero with “no price”.

Bonus charges cost 150, 300 and 500 Bits. A purse decrease in Bottles of Enchanting
counts as the actual purchase cost. Bottle and Metaphysical Serum losses during the
table session use the selected per-item price. These are timing-based estimates, so
unrelated spending or losses during those windows can affect costs. Profit subtracts
coin costs from loot. Bits stay separate unless you set a coins-per-Bit rate.

**Time.** The card shows the time spent on experiments and the profit per hour of it, from the first contents of
a game to its end, at most ten minutes a game. A claim's hover says how long that game took. Values:
`items.experiment_seconds_total` and `items.experiment_profit_per_hour`.

All three tasks add dry XP. Only Superpairs adds attempts, split by stake. Revealing
an ultra-rare book, Experiment the Fish or the Colossal Experience Bottle Upgrade alerts once per board and name. Winning it ends the streak including
the winning attempt and XP. A miss increments the missed count and keeps the streak.
Experiment the Fish and Colossal Experience Bottle Upgrade also end it, even without
a market price. The tracker saves the longest completed streak, stake counts, last
rare and time. The reward hover includes the Guardian hint when the active pet is known.

### Controls and rules

Under `items.experiment_profit`, enabled by default and display only (SAFE), use
`panel` (off by default: the solver cards have that side), `hover`, `claim_summary`, `addon_summary` (off by default), `rare_alert`,
`price`, `count_bottles_bought`, `count_bottles_used`, `count_serum`,
`bits_as_coins` (0–10,000) and `alert_value` (0 disables the valuable trigger).
Price changes update the preview. Recorded loot retains the claim price.

Values use the prefix `items.experiment_`.

- Live values are `session_open`, `visible`, `stake`, `pending_value` and `pending_unpriced`.
- Profile and session values are `profit_session`, `profit_total`, `per_attempt`,
  `loot_total`, `costs_total`, `bits_total`, `xp_session`, `xp_total`,
  `attempts_session`, `attempts_total` and `unpriced` (any this session).
- Streak values are `dry_attempts`, `dry_xp`, `dry_best`, `rare_missed`,
  `last_rare` and `last_rare_days`.

Triggers share that prefix. Use `claimed` (task, tier, value, xp, rewards),
`rare_seen` (name, tier, dry_attempts), `dry_ended` (name, tier, attempts, xp),
`valuable` (name, value) and `bonus_charge` (charge, bits).

### Not verified yet

Use `/sbu record` through a full Private Island session. Capture Experimentation Table,
both add-on titles, Superpairs with stake, Experiment Over items in slots 13 and 11
with full lore, exact spacing and Superpairs clicks, claim and drop chat, and any
ultra-rare card lore. Check Bottles of Enchanting purchases against purse changes,
bonus charge chat, and whether bottle and Guardian gains arrive on close as
`InventoryShifted` or later as `ItemGained`. Confirm whether Experiment the Fish
and Colossal Experience Bottle Upgrade can actually drop from Superpairs.

### Not done yet

Compact or hidden reward chat (chat filter), daily charge timer,
XP-level start costs, RNG Meter progress and add-on helpers (`item-experiment-chrono`,
`item-experiment-ultra`) are outside this tracker. It never clicks, claims or buys.

## Supercraft max (#574, `items.supercraft_max`)

Open an item recipe from a collection, the recipe book or `/viewrecipe`. The Supercraft
card shows the maximum crafts before you click. Hover the button for the same count.
Hold Shift to see how many of each ingredient you have, how many one craft uses and
how many crafts that allows. A ◀ marks the first ingredient that runs out.

For example, 177,889 dust at 32 per craft makes 5,559 crafts with one dust left.
**Next craft** shows the 31 more dust needed. If several ingredients run out together,
the card totals their shortages. **Cost** adds the Bazaar buy prices for just those
missing quantities and appears only when all are priced. A locked recipe keeps the
materials calculation and shows **Locked** on the card and a warning in the tooltip.

We add repeated stacks across the 3×3 recipe grid. Slot 25 gives the output per craft.
If it gives more than one, both the card and tooltip show total items too. For a material
listed only in the button lore, we divide its required amount by the selected number
of crafts, rounding up. Without a selected amount we assume one craft.

The button's owned counts take priority and appear to include sacks. When a line is
missing, we use available inventory and saved sack counts for this profile. A tilde
(`~`) marks estimates. The Sacks row gives the oldest contributing sack age when known.
With no count for an ingredient, the tooltip names it and the card shows `Max unknown`.

### Settings

All switches default on under `items.supercraft_max`. Use `.enabled` for the feature,
`.panel` for the side card, `.tooltip` for the button line, `.shift_details` for the
breakdown and `.cost` for Bazaar pricing. Turn off `.sacks` to leave missing lore counts
unknown instead of estimating from inventory and sacks.

### Values and triggers

While the recipe is open, `items.supercraft_item`, `items.supercraft_locked` and
`items.supercraft_estimate` describe the reading. Known counts publish
`items.supercraft_max` (crafts), `items.supercraft_max_items` (output),
`items.supercraft_limit` (ingredient) and `items.supercraft_short` (total missing units).
`items.supercraft_next_cost` is absent without a complete quote. Closing clears the values.

`items.supercraft_read` fires once per distinct maximum for the open recipe title.
Fields are `item`, `max`, `max_items`, `limit`, `estimate` and `locked`. Unknown counts
use −1 and an unknown limit uses an empty string.

### Not verified yet

Record plentiful sack-only materials, a shortage and a locked recipe with `/sbu record`.
Compare owned counts with the sack menu. Check line order, wording, spacing, optional
multiples, the default crafting amount and whether short ingredients appear with ✖,
another mark or no line at all. Check grid IDs, multi-output stack sizes and the lock
warning's location. Check tooltip clearance at 1920 × 1080 and GUI scale 3.

### Not done yet

This feature only displays information. The shopping list checks set amounts. Sign filling
is still pending. There are no buy commands. The [sack key](#sack-key-itemssack_key),
the [loss guard](#supercraft-loss-guard-itemssupercraft_loss) and **Can craft now** in the [recipe book](#recipe-book) cover the rest.

## Sack of Sacks guard (items.sack_guard)

In the Sack of Sacks a right click opens a sack and a left click takes it out. With this on, the first left click only says so; the
same click again within 3 seconds goes through. Right clicks, shift-clicks, number keys and putting a sack in are never held back.
Off by default: it changes what a click does, and some players take sacks out on purpose. It knows the menu by its exact title and a
sack by its `Right Click to open!` line, both from the live recording of 2026-12-14; anything else is left alone. It does not know
whether a sack holds items: the menu does not say. Playtest step `menu_focus`.

## Shopping list (items.shopping_list)

One list since 2026-12-28 (#1577): the buy list and the craft plan were two lists of the same things. It says what to craft or
forge first, what is still missing, where it comes from and what it costs, on one card and one panel beside a recipe.

**How old lists arrive.** The targets of the craft plan were one text for all profiles. Each profile's list takes them once, when
the profile is next open; an item on both adds up, as it did before, and what you take off afterwards stays off. The settings with
the same job moved along (`SettingMoves.shoppingList`). Who had turned the buy list off but used the plan gets the list with only
what the plan did: no sign, no Bazaar panel, always craft.

Search settings for **Shopping list** and set **What you want to get** to e.g. `Hyperion:1; Enchanted Hay Bale:1k`.
Names or IDs work, separated by commas or semicolons. Amounts include finished items you
already own. The list is saved per profile and holds 24 items.

[Kat](#pet-upgrades-at-kat-itemskat_upgrade) and Gear upgrades add a whole recipe or leave the list
alone if it won't fit. Kat adds the full material counts, leaving out the pet and her fee. The list
deducts inventory and sacks once. Each Kat row's share is saved with the profile, so taking one off
leaves the amounts you typed or added for another pet or gear. Gear rows count only the remainder.

The core NEU catalogue works without REI or JEI. For each goal in order, `RecipePlan` compares
buying with crafting at every level, rounds up batches and reserves inventory and sack stock
once. **Items with a recipe** (`make`) set to **Always craft** takes the recipe also where buying is cheaper. Open sacks to refresh counts. On a missing amount, ~ means the stock behind it is an estimate or that
the sacks are unknown, so you may need less. The meter tracks reserved units as a share of reserved plus missing units.
Ready means all materials are in hand and no required step is known to be locked. Done means the finished items are in hand.

The most expensive purchases come first. Set `price` to `instant` (default) or `order`.
An item no coins buy shows what a shop asks instead, such as Bits, Brass, Motes, North Stars or Purple Candy (`ShopOffer`,
prices from the shipped recipes, not checked live); the coin total then leaves it out. The sum per currency stands below, with what you
have when the sidebar or tab list told (Bits, Brass, Motes, North Stars, Gems). Offers that ask for several things, or shops that take
different currencies, still say Gather. On Ironman, Stranded and Bingo such offers show for every item no shop sells for coins.
The [crafting helper](#manual-crafting-guide) names the same price for a missing ingredient.
Orders bid 0.1 above the highest bid. An ≈ marks a fallback to the sell quote plus 0.1
or the instant price. AH uses the cheapest copy with or without upgrades for goals and parts. Forge and Gather
have no price. Missing prices suppress the affected total. NPC valuation on Ironman,
Stranded and Bingo hides coins. Without prices a plan (`RecipePlan`, also for minion upgrades) never asks for a block to take the
material out of it: ten Wheat stay ten Wheat, not two Hay Bales. Blocks you hold are still opened. Hold the HUD details key for target batches, missing parts,
finished-item savings, both totals for the selected basket, savings and missing prices.
Standard HUD row limits apply.

Under `items.shopping_list`, `items` starts empty, `depth` defaults to 6 (1–10), `rows` to
6 (1–12) and `islands` accepts comma-separated modes or island IDs (empty shows everywhere).
The card hides when every item is in hand; while only crafting is left it says **Ready ×n**. With an active list, `menu_panel` previews an open
recipe for `menu_multiplier` finished items (1–1,000, default 1). `bazaar_panel` shows need
and prices on listed product pages. `sign` offers List on Tab after the quantity presets
for a recent matching product. You confirm with Done. These switches and `done_line` default
on. A click on a missing material beside a recipe opens the Bazaar on it (`bazaar_click`): one command per click, only for what
the Bazaar sells. Nothing else is sent.

Values under `items.shopping_list_` are `targets`, `ready`, `items`, `units`, `cost`, `next`
and `progress`. After the initial readings, a stock increase can fire `ready` per goal
and `done` for the whole list. The small line lasts three seconds. Warps reset the baseline.

**Not verified yet.** Check recipe slots on 26.4, order sign amounts with the panel open,
tooltip clearance and sack read timing using the Shopping list playtest.

**Adding an item.** In a recipe menu click **Add to shopping list** beside it, and again to take it off. Or bind
**Hovered item on shopping list** (Controls, unbound) and press it over any item in a menu, a Forge recipe's too. Or type `/sbu buy Enchanted Bread 64`; another amount changes it, the same again takes it off, `/sbu buy` reads the list,
`/sbu buy clear` empties it and `/sbu buy copy` puts what is left on the clipboard, one item a line.

**Forge.** Goals plan through Forge recipes as well as crafting, with your time for each job. At Quick Forge 20 you see `Forge 2× Refined Diamond · 5h 36m each`.
The Forge is only one route: buying the finished item wins when it costs less.

**In storage.** Under a missing item, `64 in Backpack 3 · 10 elsewhere` says where storage pages you opened held some.
It is not counted as in hand, since neither a craft nor Supercraft reaches it.

### Where to get it (`/sbu buy sources`, #1719)

A page with the materials you still miss and where each comes from. On Ironman, Stranded and Bingo the card names the place instead
of `Gather`, and the panel beside a recipe has a **Where to get it** button. With a market the page says what buying costs, and the sources
stand in the details of a row. It never buys, crafts or walks: a button shows the way (`/sbu area`) or warps, one command a press.

| Way | From | Time |
| --- | --- | --- |
| Gather | `data/items/gather.tsv`: mine, chop, farm, fish, dungeon fragments and more, each row with its source | Your saved crops an hour, or logs and gems of this session once 640 of that kind came in and little else |
| NPC shop | The recipe catalogue; an NPC sells about 640 of an item a day, 6,400 with Shopping Spree (Diaz) | Only where it costs at most a tenth of your purse |
| Mob, sea creature | The drop tables of the recipe book with your Magic Find; mobs you already killed come first, then the best chance | Your kills an hour of that mob this session |
| Minion | One minion: the highest tier of it you crafted, else your usual tier, else Tier V. Emptied as often as the [minion planner](#minion-planner-sbu-minions) says, with a compactor when yours is unlocked and the list crafts the compacted item | Always, also beside a trip |
| Villager | Emerald trades, on Stranded only | None |

**One trip for several.** Materials of one island stand under one heading, `Hub · 2 in one trip`. Where your own rates give times, the
fastest way counts, and a minion wins only if it is no slower. Where they do not, the island is taken that most of the list can come from.
Then nothing is called fastest: the details list the ways under **No time known**. Mobs lead a trip only where there is no
shop and no place to gather. A way that is locked, or costs more than you have, stands under **Not yet**.

On Stranded only your island, the Garden and fishing count, and an NPC only if it lives on your island.

**Not checked live.** Places and drop chances come from the sources named in the files. More than 100 rare materials have no source we may
use, and those say so. No ore has a time: nothing in the mod counts ores an hour.

**Not done yet.** Museum counts and special yield bonuses. REI and JEI have their own
favourites, so their recipe screens get no button.

### Craft first, locks and amounts

**Craft first** and **Forge first** name the parts you can make right now, parts before what they are for. **Locked · Ice X · 70.8%**
shows the progress read from a collection reward. Otherwise the list can say **Locked · Mushroom III** from this
profile's collection or Slayer level and the shared recipe requirements. An opened recipe wins either way.
An unread requirement leaves the route alone. The list reads progress even with the Recipe book switched off.

After using stock, the list buys a locked item or part finished at any depth, including Forge steps. It uses
the Bazaar or Auction House price, falling back to a coin shop. If that makes the plan more expensive,
hold the HUD details key for **Cheaper once unlocked: Mushroom III**. A goal that is cheapest to buy anyway says nothing about its lock on the HUD. Without a price, or on Ironman, Stranded
or Bingo, the materials stay on the list so you can work toward the recipe. **Always craft** keeps a locked
goal's recipe too, but still buys locked parts when possible. Learning or lifting a lock alone never sends
a ready alert or fires the shopping list's ready trigger.
Open a recipe once to teach this profile its ingredients, output and lock state (menus with the Supercraft button and at least one
ingredient). An item without a recipe in the bundled catalogue (NotEnoughUpdates-REPO, MIT) is planned from the recipe you opened.
The book holds 150 recipes and 400 unlocks (`remember`, off for memory only). Open collection menus to learn which tiers unlock
recipes and how far you are. A reached tier with a locked recipe may have another requirement. Hover an ingredient for how much
is still missing and for what, or a collection tier for the listed item it unlocks (`tooltip`).
The open recipe's counts win, then inventory plus sacks; its counts are trusted for `lore_minutes` (default 30, 0 turns that off).

Set **Craft amounts to check** to `64, 160, 1k` for up to four numbers of **crafts**. Beside each recipe it then says for each
whether your stock is enough, with the first shortage. It never types into the sign.

### Values and triggers from the craft plan

Widgets and rules made for the craft plan keep working and follow the one list. They count every step down to its materials,
whatever buying would cost. With prefix `items.supercraft_`, `targets` counts items with a recipe, `targets_ready`, `targets_done`
and `locked_targets` count their states and `next_target` names the first still needing attention. `missing_items` counts units and
`missing_cost` requires a complete quote. `saved_recipes` counts recipes and `crafted_session` counts items from Supercraft chat.
Triggers: `recipe_saved` (item, ingredients, locked), `plan_ready` (item, crafts), `target_done` (item, goal) and `crafted`
(item, amount, target). Chat never changes stock.

**Not verified yet.** Record Supercraft chat to check glyphs and whether xN means items (assumed) or crafts. Check where
`Recipe not unlocked!` appears, minion tier titles for plural rewards, unstarted collection tiers and glyphs in reward lore.

**Kept apart.** The visitor shopping list (`garden.visitor_stock`) follows the visitors at your Garden and empties itself, and
shard goals (`foraging.shard_goals`) count shards: neither is a list of items you write.

## Anvil helper (#610, `items.anvil`)

Open an Anvil anywhere. The helper pairs slots 29 (left), 33 (right) and 13 (preview)
with live items by plain name and lore. It reads enchantments from custom data.
Slots without a SkyBlock id or a matching stack stay empty until the next reading.

With one side filled, green marks inventory items that add or raise an enchant on
the other side. Equal books that gain a level show `+1`. Amber flags a useful
combination with a catch or a replacement Ultimate. Hover for the reason.
The helper compares enchantments only. Check that the game accepts the item.

With both sides filled, **Preview** compares the game's enchanted result with
the left item, and still warns when an Ultimate or a conflicting enchant would be lost. Otherwise **Expected** uses `EnchantTable`. Equal normal enchants
stop at the level the community wiki names for the Anvil (Life Steal, Experience and
Dedication III, First Strike IV, most others V), else at the table's top level.
Feather Falling and Infinite Quiver combine again from VI to X. The card flags
wasted levels, conflicts, Ultimate swaps and stacking enchants. It shows at most
six rows and never clicks, moves items or blocks Combine.

**Cost** uses the first XP line on slot 22. **Book cost** falls back to the right
book's Apply Cost. For two books with the same single enchant, **Combining** subtracts
both input prices from the result's Bazaar price. Missing quotes hide the row.

### Settings and rules

All switches default on under `items.anvil`. Use `.enabled` for the feature,
`.tint` for highlights and +1, `.tooltip` for hover text, `.panel` for the card
and `.value` for the Bazaar row.

`items.anvil_left` and `items.anvil_right` give the input names. A pair publishes
`items.anvil_result` (first step), `items.anvil_useful`, `items.anvil_warning`,
`items.anvil_preview` and, when known, `items.anvil_cost_levels` and
`items.anvil_value_change` (coins). Closing clears them.

`items.anvil_ready` fires once per distinct pair per opening with `result`,
`useful`, `warning` and `cost_levels` (-1 if unknown). `items.anvil_wasted` fires
once per affected pair with `enchant` and `kind` (`keep_wasted`, `replaces_ultimate`
or `not_combinable`).

### Not verified yet

Record the 26.x slots and placeholders, preview custom data, Combine cost location
and agreement with Apply Cost. Check timing after client-side moves, different
enchants on books and the provisional caps with V + V, Ultimate IV + IV and
Fire Aspect II + II. Check tooltip clearance in the optional Hub playtest.

### Not done yet

Checking affordability needs a published player XP level. An opt-in `ItemGuard`
Combine guard for wasted books is pending. No reference reads `Applicable on:`
for book-to-gear compatibility.

## Evolving items and stacking progress (#615, `items.evolving`)

Carry a Bottle of Jyrre, Dark Cacao Truffle, Rosewater Flask, Not Very Moldy Bread
or another stack with a held-seconds counter. Inventory and hotbar show the
percentage of required time held. Menus keep the bonus from `items.slot_text`.
The bar travels with the stack. Hover for remaining hours and minutes and a
percentage. At the target the label turns green and reads MAX. The tooltip says
“Ready to evolve”. Discrite gains time in the Rift and can be checked anywhere.
Allow 300 hours, or 5,500 minutes for Training Weights. The old Lost bottle is
excluded and `fishing.moby_duck` owns both duck forms.

Hover a stacking tool for the remaining blocks, crops, Combat XP, S runs or logs.
Exact custom data wins. If only the lore count is available, abbreviated counts
put a ~ before the remainder. As in enchant lore, a lagging displayed level
keeps its next numeral while the target skips thresholds already met.
Expertise adds only the kill rate and next ETA once available because
`fishing.rod_parts` shows kills. Maxed items add no line.

The HUD card **Evolving items** (hidden until you add it in `/sbu hud`) shows the carried item closest to evolving with
its time left, and what the held tool's enchant still needs.

Estimates to the next level and X use changes on the same UUID across held,
worn and inventory readings. Two changes or readings spanning at least one
minute in the window are needed. An idle tool loses its estimate as samples
expire. A decrease or a jump faster than 50 times the previous pace starts
fresh. Quiz bonuses can advance held time by an hour immediately. Evolving
time reads directly from the stack and never enters the stacking rate.

Under `items.evolving`, `.enabled`, `.slot`, `.bar`, `.tooltip`, `.stacking` and
`.ready_alert` default on. Set `.rate_minutes` from 2 to 120 (default 15).

Rules can read `items.held_stacking_enchant`, `items.held_stacking_count`,
`items.held_stacking_left`, `items.held_stacking_per_hour` and
`items.held_stacking_eta_seconds` (next level). Unknown values are absent.
With evolving stacks, `items.evolving_items` counts them. `items.evolving_best`,
`items.evolving_best_percent` and `items.evolving_best_seconds_left` describe
the closest stack, favouring the lower slot on ties.

`items.stacking_level_reached` gives `enchant`, `level`, `count` and `item`.
`items.evolving_ready` gives `item` and `held` seconds even with the title and
sound disabled. Both require a crossing on the same UUID. Changing profiles
clears the history.

### Not verified yet

Record the fields in [game state](game-state.md#evolving-items-and-stacking-progress-615)
while carrying each item, including Discrite in the Rift. Check Training Weights
units and span, the refined forms at 300 hours and whether their UUIDs survive.
Measure server update intervals for all seven stacking counters. Absorb and Cultivating follow
the shorter goals of 0.27.1 and spring 2026 (wiki; for Absorb SkyHanni-REPO still has the old ones). Check lagging
Compact levels and Hecatomb V (20 runs in the shared ladder).

### Not done yet

No dedicated HUD card or chat output.
The refined bottle buff belongs to active effects, cakes to anniversary tracking
and Living Metal armour to Rift progress.

## Compactor and Deletor (#642, `items.compactor`)

Hover a Personal Compactor or Personal Deletor anywhere to see its tier, configured
item count and status below the original tooltip. The first six entries appear in
slot order. Hold Shift to see them all. Unrecognized IDs appear as readable words.
The count covers configured slots, including any beyond the estimated capacity.

Inventory and hotbar marks show a green tick for On and a red cross for Off.
A missing flag means Unknown and leaves the slot unmarked. Hovering a listed stack
shows a warning for carried devices that are on or whose status is unknown.
Deletion takes priority if both kinds list the same stack. Only hotbar and main
inventory slots contribute to warnings and the overview.

**The compactors of one skill** (`PERSONAL_COMPACTOR_FARMING_4000` and five more, #1454) keep nothing on the item. Their menu
is read whenever the player opens it, page by page, and remembered per profile (`SkillCompactors`): the tooltip and the card list
the enabled items, or say `Open it once to see its items`. They compact what lies in the Sacks, so no stack gets a warning, and
nobody has seen a switch for the whole device, so they carry no mark and no On or Off.

Show **Compactors** in the HUD editor for one card with device icons, status chips
and item icons. It starts hidden. The shared HUD may fold long cards into a
shorter summary. The editor shows the full card. Inventory hover panels receive
plain menu text without the custom data needed to build this view.

### Settings

Under `items.compactor.`, `enabled`, `tooltip`, `slot_mark` and `warn_listed` default
to on. `rows` limits item rows per device on the card (default 8, range 1–30).

### Values and triggers

`compactor.carried` counts devices, `compactor.active` counts known On devices and
`compactor.listed_items` counts distinct IDs even on disabled devices.
`compactor.deletor_on` is `yes` if any is on, otherwise `unknown` if any flag is
missing, `no` if all are off, or `none` without a deletor. Values are absent
before the first snapshot. An empty inventory gives three zeroes and `none`.

After that first snapshot, `compactor.changed` reports each added, removed or
reconfigured device with `kind` (compactor/deletor), `tier`, `items` and `status`
(on/off/unknown). Removals report the last known state. Moving a device is silent.

### Not verified yet

Record each tier of both devices in the `compactor` playtest. Check field names,
zero-based slots, byte versus boolean flags, the menu of a skill compactor (title and `ENABLED` come from SkyHanni's
pull request 6633 alone; our recordings hold the items but not the menu), whether compactors have a separate
active flag and whether lore repeats status or contents. Count menu slots for
4000 through 7000. Skyblocker suggests 1/3/7/12 and SkyHanni suggests 7/14/21/28.
We use the first set only as hints and never claim empty slot counts.

### Not done yet

An icon grid inside the tooltip needs an API for tooltip icons. The current
provider adds text lines only.

## Chronomatron (items.chronomatron)

The side card shows the round and colours seen while watching. During repeat it names the
next colour, counts consecutive copies (x2, x3), shows the current step and lists the remaining
icons. Green marks cover every copy of that button. A lighter tint shows the next different
colour. The goal is the last bonus chain on the played stake. Without matching lore the card
estimates it from chains 5 and 9, plus 12 at Metaphysical, and marks the estimate with “about”.
Once the next round starts, Goal reads “XP until 15”. Round 15 still earns XP.
Round 16 confirms the chain of 15 and shows “Clicks and XP full”. The goal value,
trigger and optional chat line still refer to the click reward.

Each watch starts fresh. A complete replay can correct an earlier error. When ticks merge,
the reader can restore a missing prefix from the last trusted round if the observed beats fit
in order and the final beat was unambiguous. Otherwise it warns of a missed beat and hides
guidance. The listener only observes local clicks on uniquely named colours. It never blocks,
changes or sends clicks. Progress reflects those clicks, since the server verdict is unavailable.

### Settings

Under `items.chronomatron.`, enabled by default, `panel` shows the card, `mark_next` controls
tints and `look_ahead` controls the lighter mark. Turn off `follow` for the whole list without
a listener, step, next colour or marks. Optional `goal_line` posts one local line when the
round first exceeds the goal. All switches apply immediately.

### Values and triggers

While open, `items.chrono_` values are `tier`, `phase` (watch or repeat), `round`, `length`,
`step` (matched clicks), `next` (trusted repeat with follow), `goal` and `best` (finished
rounds by profile and stake). The card numbers steps from one. A new round confirms the
previous round, and matching the last step also counts as completion locally.

With the same prefix, `round_started` and `goal_reached` carry tier and round. `repeat` also
carries length and trusted. `finished` carries tier and rounds. Goal and finish fire once per game.

### Not verified yet

Use `/sbu record` from Stakes through the end screen at a small stake and at Metaphysical.
Check button IDs, names and glint when lit and dark, beat duration in ticks and the dark gap
between equal beats. Confirm full replay each round, whether `Round:` equals sequence length,
the status item between phases, and whether a click lights the button. Capture the full Stakes
title and chain lore with and without Metaphysical Serum.

### Not done yet

See [Ultrasequencer](#ultrasequencer-itemsultrasequencer). Note playback is outside this feature. Click blocking, click changes and
slot replacements are deliberately excluded. Rewards stay in `items.experiment_profit`.

## Canceled Bazaar orders (items.bazaar_reorder)

The Canceled order panel keeps the latest three cancellations this session. It shows the newest
one and switches to a matching product when you open its page. Compare the old unit price
with the top buy order or lowest sell offer. A warning means the old price has been beaten.
Click Reorder to search. Tab offers the old amount before the usual quantities and the old
price on the corresponding price screen. You confirm each step. The original chat stays
visible and nothing is copied automatically.

For buys, the last populated personal or co-op order list supplies up to 28 orders. The
amount comes from Cancel Order within 60 seconds. Matching allows for rounded fills
(50 for k, 50,000 for M) and a 1% refund difference. A missing price can be inferred
from the refund per item to one decimal place. For a tie, the next populated list within
60 seconds must show exactly one candidate missing, counting duplicates. Without enough
evidence there is no new buy reminder. Sell refunds name the item and amount directly.
Missing or conflicting offer prices show Unknown and give no price suggestion.

### Settings

Under `items.bazaar_reorder.`, `panel`, `button`, `sign_amount` and `sign_price` default
to on. `keep_minutes` defaults to 10 (1 to 60). Changing profile clears the history.
Sign offers require the matching product within 60 seconds and allow 10 seconds after
menu close. With no sign access, Tab uses the preceding amount or price menu to copy.

### Values and triggers

The active entry publishes `items.bazaar_cancelled_item`, `items.bazaar_cancelled_side`
(`buy` or `sell`), `items.bazaar_cancelled_amount` and, when known,
`items.bazaar_cancelled_price`. `items.bazaar_reorder_sign` supplies the amount to the
quantity provider. `items.bazaar_cancelled` fires once with side, item, amount and price
(0.0 if unknown). A setup line removes the newest matching side and item and fires
`items.bazaar_reordered` with side and item.

### Not verified yet

Use `/sbu record` for the order list and Order options for a buy, a sell and a partially
filled order. Capture titles, slots, full lore, any product name, both cancel messages,
the next menu and all four lines of both signs for both sides. Check whether selling
asks for an amount by sign or menu, whether the price sign accepts `5.1` and what
`/bz <item>` does without a Booster Cookie. The price sign wording remains unverified.

### Not done yet

No automatic navigation, submissions, repricing, outbidding or persistence across restarts.
Flips and daily limits are separate features.

## Ultrasequencer (items.ultrasequencer)

During watch, the side card shows the round and numbers seen. During repeat, white numbers
return to the slots where you saw them. Green marks the next slot and a lighter tint marks
the one after. The card spells out the next row and column from the top left, starting at 1.
It shows your step and the last bonus goal for the stake you chose.

Each new watch starts a fresh layout. The reader checks bare numbers in any slot throughout
watch and into repeat until the numbers disappear or a click is observed. It ignores duplicate
numbers, snapshots containing only last round's leftovers, and partial clears. A changed layout
replaces the recording in full. The highest number gives the round. A gap leaves the known
numbers visible with a warning and no suggested move.

The listener only observes your clicks using the last hovered slot. A fast click can beat the
next frame. Progress is a local estimate, since the server verdict is unavailable. If numbers
reappear in order from 1 on their original slots after a clear, they can confirm missed steps.
The display never sends, blocks, delays or changes clicks or replaces items.

### Settings

Under `items.ultrasequencer.`, the feature and all switches except `goal_line` start on.
`numbers` controls text independently of `mark_next` (tints). `look_ahead` adds the second
tint. Turn off `follow` to keep all numbers without listeners, tints, next, place or step.
`panel` controls the card. `goal_line` adds one local chat line when the round exceeds the
goal. Changes apply immediately.

The last Series or Chain line for this stake sets the goal. Estimates show as ~7 or ~9 at
Metaphysical. SkyHanni alerts one round earlier than the lore suggests. We keep the lore
number because playing an extra round costs time and stopping early can cost the bonus.
Once past that goal, the row reads “XP until 20”. The highest number on a complete
board equals its size. Finish all 20 before stopping. The next board shows “Clicks and XP full”.
The [add-on guide](game/guides/enchanting.md) gives both caps. Replay tests feed simulated
watch and repeat frames through each cap at two stakes. Live frame checks are still pending.

### Values and triggers

With prefix `items.ultra_`, values are `tier`, `phase` (watch or repeat), `round`, `step`
(matched steps), `next` (complete repeat with follow and a move left), `goal` and `best`.
Best tracks the highest finished round per profile and stake. The next watch confirms the
previous round. Matching its last number also counts locally. Values clear on exit.

With the same prefix, `round_started` fires on entering repeat and `goal_reached` once when
the round first exceeds the goal. Both carry tier and round. `finished` carries tier and
rounds once on Experiment Over or on closing after a finished round.

### Not verified yet

Use `/sbu record` from Stakes through a full game at two stakes including Metaphysical.
Check names, IDs and counts of number items and hidden panes, ticks visible, staggered
arrival and removal, timer timing, whether each round adds one number with a fresh layout,
and whether the window reopens between rounds. Check what clicked panes show, whether
a Round item exists (unused) and whether fast clicks match the previous frame's hover.
Capture Series or Chain lore with and without Metaphysical Serum and in practice mode.
Confirm which round actually grants the last bonus.

### Not done yet

No pane colour prediction or server confirmation. Rewards and profit stay in
`items.experiment_profit`. Click blocking and item replacement are deliberately excluded.

## Guardian reminder (items.guardian_check)

The Experimentation Table gets one small suggestion to equip a Guardian for more XP.
It follows `pet.name` from `everyday.pet` and disappears immediately on a Guardian,
a missing pet reading or closing the table. Turning off the pet reader also silences it.
Seeing an active Guardian is remembered per profile. Until then the suggestion appears
at most once per game session, even across warps. It never opens Pets or plays a sound.

The experiment readers can see rewards and bonus purchases. Neither proves that today's
last experiment has been used. The hint can therefore appear on a spent table. Record
that table's lore in the optional Guardian check to find a reliable way to suppress it.

## Daily NPC sales (items.npc_limit)

From 1% of the 500 million coin daily limit on, NPC shops show confirmed net sales against it: below, the number
says nothing to a player who sells a few stacks. Buyback confirmations subtract from the total, down to zero. The panel goes
away below that and outside shops. Only sales seen by this client count. A late start
shows “since HH:MM UTC” from the first observation, including on the warning line.
Earlier sales and trades made elsewhere are unknown.

Like the Bazaar tracker, each profile keeps its own UTC ledger and warning state.
Confirmations before identification join the first profile. A new day clears both
the total and the warning at midnight UTC or on the next load. Only crossing the
chosen percentage on a sale gives a short line, once per day even across buybacks
and reconnects. The threshold defaults to 90%. Set it to zero for a silent counter.
The cap is a single constant in `NpcLimit`. The Bazaar cap is a local setting and
neither cap comes from the data repository.

## Shop history (`items.npc_history`)

`/sbu shops` lists your last ten trades at NPC shops with what they cost and how long ago: "Bought 2× Candy Ring · 160×
Green Candy + 10k coins · 2h ago". `/sbu shops bait` finds one item among the last 30, `/sbu shops clear` forgets them.
Sales and buybacks count too. The same item several times within ten minutes is one line.

The chat line proves the trade (`You bought Treasure Bait x16!`, SkyHanni and Feesh). It names no price, so the cost is
read from the lore of the slot you clicked up to five seconds before. Without such a click it says "cost not read" and
never guesses. The Bazaar and auctions are left out. Trades are kept per profile. Pausing the trackers pauses this too.
`items.npc_history.panel` (off) shows the last `rows` (5) trades beside every NPC shop.

## Daily Bazaar limit (items.bazaar_limit)

The share **used** adds the pre-tax coins in your instant buys, instant sales, buy order setups
and sell offer setups since 00:00 UTC. Each trade counts up to 2,147,483,647 coins. Details
show any excess as **Not counted**. Flips, claims and cancellations leave the total alone.
Trades made elsewhere or while tracking was off are missing. All your profiles share one total, as in
SkyHanni. The day is saved with your Minecraft account, so a profile that never saw the trades knows them after a
restart too. A day an older version saved with a profile is still read. The Alpha network counts apart. Trades wait in memory until the profile ID arrives. Whether Hypixel really counts the
limit per player is not checked live.

Tracking and the Bazaar panel are on by default. Under `items.bazaar_limit`, `panel` controls
the panel and `panel_from` sets its minimum share (50%, range 0–100). **For the Bazaar playtest,
set `panel_from` to 0** to see cheap trades. Add its card in the HUD editor for a minute
countdown after the first trade. Hold the details key for the breakdown.

`limit_billions` defaults to 15 (1–1000). `warn_percent` defaults to 80 (0 disables the early
warning, maximum 100). `sound` defaults on. Each threshold alerts once per profile per UTC day.
A trade crossing both gives only the limit alert. Raising the limit can rearm thresholds.

After the first trade, `items.bazaar_limit_used` and `items.bazaar_limit_left` give whole coins,
`items.bazaar_limit_percent` gives the share and `items.bazaar_limit_resets` gives seconds until
midnight at the last refresh. The minute refresh runs only with an active HUD.

- `items.bazaar_traded` gives `side` (buy/sell), `kind` (instant/order), `item`, `amount`, `coins` and `counted`.
- `items.bazaar_limit_near` gives `percent` and `left`.
- `items.bazaar_limit_reached` gives `used` and `resets_seconds`.

### Not verified yet

Record the current cap, Hypixel's message at the limit and the instant Bought and Sold lines.
Check whether cancelling restores coins and whether profiles share the allowance.

### Not done yet

The cap is a setting. There is no repository update. No reference reads
the confirmation total, so there is no advance check for a proposed order. This display never
blocks trades or reads a server limit message. The separate NPC sell limit is outside its scope.

## Dark Auction (items.dark_auction)

On the Dark Auction island, the card takes the event clock's place when the first item
appears and we know a price or a bid for it: the item itself stands on the scoreboard. Sirius supplies the name and starting bid. If you missed the announcement, the
line below Current Item supplies just the name. A stale sidebar cannot reopen the same
lot. Hold details for this auction's results, newest first, with your wins highlighted and
a Spent row when you won something. The card clears three minutes after the last result
or when you leave. The feature never bids, clicks or suggests a bid.

Usual bid is the median of the last 20 winning amounts you saw for that item, once you
have seen three. The profile keeps the 60 most recently seen items in a single `da1`
tracker label, with sale times and a separate no-bids count. Unknown items stay out of
history. Results can wait two minutes for the profile ID during a visit. Changing profiles
clears the current auction. Bidder names stay in the original chat line.

Value uses Bazaar instant sell, then one-day average BIN, then lowest BIN. Book levels
map to enchantment prices. Unpriced items, pets without rarity, Midas' Sword and Midas
Staff omit value, as does NPC valuation.

A win needs a matching item gain or an exact drop from the opening purse by the winning
amount, checked at the result and for ten seconds afterward. Without an opening purse,
only an item gain qualifies. The first proof counts once. A disconnect can leave a paid
win unrecorded.

### Settings

`enabled`, `hud`, `chat_item`, `usual` and `value` start on. `win_line` starts off. The grey item
suffix preserves chat styles and clicks. Compact chat's optional `coins` replacement
takes precedence over the suffix. The card still names the item. `sound` adds a ping
to the win line and starts off. `reset_history` clears profile history and win totals,
then switches off. See [customization](customization.md) for values and triggers.

### Not verified yet

Needs recording. Check the live mode first. If it differs from `dark_auction`, the feature
will never activate. Capture Sirius and Scorpius rounds, speaker names, icon glyphs, book,
pet and final lot wording, the plain sidebar block, purse deductions and refunds, delivery
timing and any winner-only message. Check whether delivery produces an `ItemGained`.

## Stonks Auction (`items.stonks`)

Open Richard's Stonks Auction at the Hub Trade Center during Stock Exchange.
The panel divides each minimum by its Stock count, including one Stock for
everyone else. Minimums start at 2 million coins. Profit is the count times
the Bazaar instant sell price after tax minus the minimum. The highest
nonnegative profit gets the accent and losses get the warning colour.
NPC valuation and missing Bazaar prices leave only the cost per Stock.
Minimums can move. The feature never suggests, places or raises a bid.

Hold details for time left, bid and last seen position. The card shares the
event clock's spot for a minute after a bid and during the last ten minutes.
The paper wins over chat. An increase needs a known total from this round.
The profile's `round` tracker label remembers the timer, participation, bid,
position and both notification flags across warps and restarts.

A rounded timer puts the end between the displayed time and one more unit
of its finest precision. Overlapping readings narrow that window. A gap over
five minutes starts a fresh round. The no-bid reminder uses the early edge
and only applies if you opened the menu. A bid gets one claim line at the
late edge, skipped if you return over ten minutes late. After that, details
can show one estimated end marked `~`, 31 SkyBlock days (37,200 seconds)
later, capped at the term boundary. This requires Stock Exchange on the
mayor or minister. Estimates never supply countdown values, and cause no line but the optional one below.
For a round nobody opened, details show an estimated end at the end of the SkyBlock month, as SkyHanni does, once you
have looked at the auction on this profile. `new_round` (off) adds one line as a round starts, also without that,
and `items.stonks_started` tells rules. Coming back later than ten minutes into a round says nothing.

The reminder's chat line ends in **[Warp to Stonks]**, and the [Help key](everyday.md#help-key) does the same: one press,
one `/warp stonks`. On other islands the key keeps the offer after a warp, without another line, until you open the
auction in the Hub, place a bid or the round ends (#1504).

**Needs recording during Stock Exchange.** No local recording covers this
auction. Check all menu and chat text, especially the position, final rank,
glyphs and last seconds. Check round length, whether a term change cuts a
round short and when Richard allows claims. Use the optional `stonks` step.

## One Bazaar tax for every feature (#1437)

Every feature that shows coins after tax asks the experimental `api.price.BazaarTax`: Selling prices, crafting cost,
the recipe book, NPC and chocolate shops, accessories, flips, Garden shops and Starlyn coupons. No feature may keep a rate
or a second `Setting` of its own. In order:

1. `items.sell_method.tax_percent` at 0 leaves the tax out everywhere.
2. The rate your own Bazaar page showed last (`Current tax: 1%`), kept per profile, whichever features are on.
3. Else the setting (hundredths of a percent, 125 by default). Its id stayed, so saved choices still count.

While a mayor with `QUAD TAXES!!!` rules, a rate read before his term and the setting count four times; a rate read during
the term is taken as it stands, and a quarter of it counts again afterwards. **Not checked live:** whether the page shows
the quadrupled rate, and that `1.1%` is how it writes 1.125%. Derpy may rule again from 2027-01-11.

Use `points()` or `rate()`, `BazaarTax.points(values)` where only the values are at hand, and observe
`BazaarTax.PERCENT` (value `prices.bazaar_tax_percent`) to work a shown figure out again. Custom profit lists show coins
before tax and say so. The Auction House's own fees are `AuctionFees`.

### Collecting an auction under Quad Taxes

Derpy's `QUAD TAXES!!!` also makes collecting a sold auction cost 4% instead of 1%; the listing and time fees stay, and a payout still never falls
below 1M ([trading guide](game/guides/trading.md#mayors-and-taxes), [mayors guide](game/guides/mayors.md)). Every figure after auction fees takes the
rate from one place, `AuctionFees.claimRate(values)` (value `prices.auction_tax_percent`): the listing panel, the price sign and `/sbu fee`, crafting
profit, the recipe book, NPC and chocolate shops, George, Kat, pet leveling, Fann, dice, Starlyn coupons and Garden shops. `claim` and `afterBin` cannot
be called without a rate, so a new caller cannot forget it. Observe `CLAIM_PERCENT` where a figure stays on screen.
Net worth, item values and Selling prices show prices before auction fees, so nothing changes there. Where at least 100,000 coins hang on it, the listing
panel and `/sbu fee` add **Quad Taxes: +1.5M if you collect after this term**.
**Not checked live:** the 4%, and whether the 1M floor also holds under Derpy. He may rule again from 2027-01-11.

**Free order slots are not shown.** The guide gives 14, 21 and 28 orders for Bazaar Flipper 0, I and II, but no reference
mod and none of our recordings has a line with the limit, and nothing says whether filled orders you have not claimed
or a co-op member's orders take a slot. A guess would call the list full too early or too late. To settle it: record
**Your Bazaar Orders** and the refusal when one order too many is placed, with one order filled but not claimed.

## Bazaar flips (items.bazaar_flip)

Flips follows your Bazaar chat on every island. It only displays information. Invested coins
include open buys (from Orders when available, otherwise from chat) and unsold stock at cost.
Listing or cancelling a sell offer leaves that stock in place. Claiming a purchase adds stock,
as does flipping a known order directly. Exact claim totals take priority over unit prices.
For a rounded total we use a matching order price, then the claim price. A rounded fallback
price marks the session profit with ~ once that stock sells.

Each sale uses the oldest matching purchases first. Profit is the proceeds for matched units
less their cost. Unmatched units contribute only to Cost unknown, counted by sale and coins.
We treat offer claims as received and estimate tax from the difference between the listed
price times quantity and the receipt. Only exact figures with a positive gap up to 6% qualify.
An unknown tax says unknown, and a rate from the setting says assumed. Instant sales deduct the current rate. The last Bazaar menu
reading for this profile comes first, see [one Bazaar tax](#one-bazaar-tax-for-every-feature-1437).
A rate change affects future sales only.

Expected profit shows profit on the stock covering open offers, after estimated tax. For direct flips
we prorate the game's estimate. Neither enters booked profit. Stock value uses instant-sell prices
after tax and compares only priced lots with their cost. Missing prices are counted separately.
Kept items shows cost retired from investment after the age limit, with no effect on profit.
What you craft from bought goods keeps their cost (`crafts`, on): when you offer or sell a product with
no stock of its own, its recipe takes the ingredients from stock, through several steps if needed. Missing
ingredients leave that part under No cost, and a product with more than one fitting recipe is marked ≈.
Equal item and price lots share the oldest date. **Open Manage Orders to update** flags uncertain cancellations,
unknown flip costs or overflow beyond 40 orders or 200 lots. The ledger retains 40 item totals,
combining smaller absolute results in Other.

### Settings

The feature, `instant_sales`, `crafts` and `sale_line` start on. `panel` starts off: the price graph has that
side. The HUD card starts hidden; added in the HUD editor, it appears while
invested or for ten minutes after a booked sale. Hold details for the order and stock split.
The shared HUD folds longer cards. The Bazaar panel shows the full breakdown, including up to
`rows` items by absolute session profit (default 3, range 0–8).
`sound` adds a ping and `instant_buys` includes purchases often made for use. Both start off.
`stock_days` defaults to 3 (0–30, zero keeps stock indefinitely). `reset_session` clears session
results. `reset_all` also clears profile totals, stock and tracked orders, retaining the tax
reading. Both switches turn themselves off. Orders can still report locked coins independently.

### Values and triggers

Under `items.bazaar_flip_`, whole coins are `invested`, `locked`, `stock`, `expected`, `stock_now`,
`profit_session`, `profit_total`, `tax_session`, `tax_total` and `per_hour`. Tax counters sum known
tax only. Each tax value is absent if any booked sale in its period has unknown tax.
`return_percent` is session profit divided by sold cost as a percentage, absent until
there is cost. `tax_percent` is the current rate. `sales` and `best_item` cover this session.

- `items.bazaar_flip_bought` gives item, amount, cost and kind (order, flip or instant).
- `items.bazaar_flip_sold` gives item, matched amount, revenue, cost, profit, percent, tax,
  `tax_known`, kind (offer or instant) and `exact` for the purchase cost.

### Not verified yet

Record a full flip and compare sell claims with the purse to check whether they are after tax.
Check whether Sold quotes gross proceeds, whether the flip estimate includes tax, which screens
and items show Current tax and how Flipper I rounds. Capture partial claims and short numbers
on both sides, especially sell claims. Check whether co-op trades reach your chat and what
expired orders, insufficient funds and trade limits print. Those messages have no new routes.

### Not done yet

Forge recipes count like crafts, with the coins the Forge asks. The card shows session and total at once, so there is no switch.

Crafts sold only at the Auction House are not followed. Co-op accounting, Auction House flips, price advice and trade warnings are outside this feature.

## Bazaar market panel (items.bazaar_graph)

Open a Bazaar product on any island. Buy and Sell show instant prices. Spread shows the difference
in coins and as a percentage of Buy. **Flip after tax** is what one item leaves when you buy it by order and sell it
by offer: the spread minus the Bazaar tax (`BazaarTax`), as a share of what you paid. **Flip to NPC** stands there when an
NPC pays more than the offer leaves. A loss is orange. Hover the row for both prices. The row is left out where the downloaded
book shows fewer than 500 instant sales a week (or instant buys, for a sell offer): there the spread is two lonely orders. The graph compares the first and last available prices.
It appears after three points on the selected side. Each column represents the median of its time
bucket, and High and Low use those medians. Blank columns show gaps. **Some prices missing** appears
when coverage is incomplete. Hover a column for its time, both prices and the trade. Hold Shift on a Bazaar item elsewhere for its 24-hour move
and range.

Traded/day is a seventh of the units bought and sold instantly over the last seven days, with its
change over the window. The columns under it start at zero. Hypixel publishes only this moving week,
so a column is the average of the seven days before it, never one day's trade.

Buy orders start with the highest bid and sell offers with the lowest ask. The order buttons'
lore takes priority. A fresh feed can supply deeper levels. With no live readings the panel uses
the cached book. Each bar includes all units down to
that price, scaled to the larger visible side. The numbers give units and order count. You marks an
open order on that side within 0.1 coin. **In orders** totals the entire downloaded summary on each side.
Bought/week and Sold/week report the feed's moving volumes. Unknown rows stay hidden.

The header shows the age of our last successful price download, even beside live orders.
After a restart it uses the cache file time. The chip shows minutes, hours or `>1d old` and warns
above 15 minutes. **Prices update** counts down to our next download. It says now when due or downloading
and shows retry with the remaining wait after a failure. Neither time predicts when the menu
or Hypixel's snapshot will change. Unknown times stay hidden. A live-only ladder shows neither.
The panel reuses the chart and ladder as seconds change. Warps preserve the download schedule.

Core samples the existing keyless Hypixel download every five minutes while on SkyBlock, even
with the feature disabled. Viewing a product sends nothing. The six-hour ring holds 72 slots.
The seven-day ring holds 168 completed hourly medians and the 30-day ring 30 completed daily
medians (UTC), each with both prices and both weekly volumes. Only online time contributes.
There is no interpolation. The rings use up to 10 MB for 2,300 products. Core saves a compressed
cache in `prices/bazaar_history.bin` on the background worker. Check `/sbu status` for coverage.

### Settings and values

Under `items.bazaar_graph.`, `enabled`, `panel`, `refresh`, `history`, `own_orders`, `volume` and `tooltip`
default on. Turn off `refresh` to hide only the countdown row. Choose `window` from 6h, 24h (default), 7d or 30d, and `series` from sell (default) or buy.
`depth_rows` defaults to 5 per side (0 hides depth, maximum 10). `fresh_minutes` defaults to 15
(range 1–60) for extending live levels.

While the page is open, `items.bazaar_graph_` values include `product`, `change_percent` for the
selected window and series, `spread_percent`, `buy_depth` and `sell_depth`. Percentages round to
one decimal. Even with the panel hidden, `price_age` gives whole minutes and `refresh_in` gives
seconds remaining (zero when due, unset during download). Both are Long values. Missing data
stays unset. There are no triggers or alerts.

### Not verified yet

Record both order buttons and compare prices, counts and number of levels against a simultaneous
feed snapshot. Measure feed lag for this panel and Fill. Check whether `buyMovingWeek` and
`sellMovingWeek` count instant purchases and sales over seven days using a known trade.
Check chart readability, width beside a six-row menu and tooltip clearance at GUI scales 2 and 3.
Watch the Refresh row and check that the panel stays steady as seconds change.

### Not done yet

- A SkyblockUltimate-Data hourly median job and core merge could fill offline gaps and the time before install.
- Fill can switch to the book for five-minute queue estimates.
- A clickable window switch and an any-item screen (`/sbu bazaar <item>`) need interactive panel or screen support.
- Price-move alerts are a separate idea.

## Bazaar key (items.bazaar_key)

Hover an item in any menu or your inventory and press F8 (Controls, "Open hovered item at the Bazaar").
A Bazaar product opens with `/bz <name>`. With `auction` on (default), an item the Bazaar does not sell but
the auction house does opens with `/auctionsearch <name>`, the command Skyblocker `ItemPrice.java` uses.

- Enchanted books use the enchantment line of their own lore, pets their plain name, shards their name.
- Icons without an item id work when they name an item: sack rows, essence, Bazaar orders. Buttons do nothing.
- On Ironman, Stranded and Bingo nothing is sent. The key opens the item's recipe instead, or says why not.
- Not in dungeons or Kuudra, and not while a text field has the keyboard (the same ones as for the [sack key](#sack-key-itemssack_key)).

One physical press sends at most one command, through the same gate as command keys. A held key sends nothing
more, also when the next menu opens under the pointer. There are no menu clicks, values or triggers.

What was there before: quick navigation opens `/bz` itself, F4 the wiki, and the price history key Coflnet.
Not verified live: `/bz` with each kind of name (book, shard, essence) and `/auctionsearch`.

## Sack key (items.sack_key)

Hover an item in any menu or your inventory and press F7 (Controls, "Take item from sacks"). Without
a menu open the key refills the item in your hand. It sends `/gfs <id> <amount>`.

- **In a recipe page, or while you follow a recipe** (Guide at crafting table): what one craft still needs in your
  inventory. Otherwise `amount`, 64 by default.
- **With Shift:** as much as fits. Free slots and part stacks count, Ender Pearls, Snowballs and Eggs at 16.
- Never more than the sack held when last read, and what the last press asked for counts until the sack or the inventory shows it.
- The tooltip names the amounts with Shift, and always while a recipe still needs the item (`hint`).
- Nothing is sent for an item no opened sack holds, for a full inventory, in the Rift, or within 1.65 seconds of the
  last request, when Hypixel would refuse it (the delay SkyHanni's `GetFromSackApi` keeps). A line says why.
- Books, pets, runes, potions and shards share one id each, so the key leaves them alone.

One physical press sends at most one command; a held key sends nothing more. Nothing is sent while a text field has the
keyboard: ours, a name field, the recipe book's search, JEI's or REI's. SkyHanni queues several requests with a
timer; we do not, because each command should follow from a press. The shopping list does not set the amount: Supercraft
takes its materials straight from the sacks. Not verified live: the command with ids such as `INK_SACK:3`, and what
Hypixel does with a request larger than the room.

## Supercraft loss guard (items.supercraft_loss)

Clicking **Supercraft** is stopped once when selling the materials would pay far more than the result. The chat line
says how much; click again within 3 seconds to craft anyway. The button's tooltip says it before the click, with both
sums on Shift.

- **Materials** count at what the known Bazaar buy orders pay right now for the whole amount, after tax, or at the NPC
  price. Orders beyond the known ones and items only the Auction House takes count nothing.
- **The result** counts at its best price: instant sale, sell offer, auction after fees or NPC. So the guard errs on
  the quiet side.
- The amount is the one on the button. A Shift click is judged for everything your materials allow.
- A right click, which sets the amount, always goes through.
- Quiet below `min_loss` (2,000,000 coins) or `min_percent` (20 % of the materials), without a price for the result, with
  too few materials, on a locked recipe, on Ironman, Stranded and Bingo, for names in `allow`, and for anything on your buy
  list or crafted on the way to it.

`items.supercraft_loss_stopped` fires for each stopped click with `item` and `loss`. Not verified live: whether a Shift
click crafts at once or only raises the amount.

## Compact recipe key (items.compact_recipe)

Bind **Compact recipe of hovered item** in Controls; it starts unbound. Hover Cobblestone in your inventory, a sack or
any menu and press it: Enchanted Cobblestone's recipe opens with `/viewrecipe ENCHANTED_COBBLESTONE`, ready for Supercraft. Press
again over the result for the next step. One physical press sends at most one command, as with the Bazaar key.

The form comes from the recipes the mod ships, not from the word "Enchanted", so gems, blocks and Lotus work too. It is a
crafting recipe of this item alone, that gives fewer than it takes and that the Bazaar sells (armor, hats and talismans are not sold
there). With several, the one from 160 wins, then the one that takes most: Carrot leads to Enchanted Carrot, not to the candy.
On 2026-12-24 that gave 217 materials a form. Forge recipes are left out. Not verified live: the command over a sack row.

## Bazaar order check (`items.order_guard`)

On the page that confirms a custom buy order or sell offer, one more click is asked when the order is worse than
trading at once:

- a buy order that costs more than buying the same amount right now, "costs 20.7M more than buying now";
- a sell offer that gives less than selling right now, "gives 2M less than selling now".

"Right now" walks the orders that are waiting (`Prices.bazaarBook`), so a large order is compared with what it would
really pay, not with the best price times the amount; what lies beyond the known depth counts at the order's own
price, which can only make the check quieter. It asks when the loss is at least `percent` (default 10) of the trade
**and** at least `min_loss` coins (default 100k). An order at or near the market, which is nearly every order, never
asks. The same line stands in red in the button's tooltip, so the mistake is seen before the click.

The question goes through the item guard: "Kept Buy Order: costs 20.7M more than buying now. Click again within 3s to
click it." It never blocks. **Quiet when it cannot know:** Bazaar prices older than five minutes, a product we cannot
name, a line it cannot read. `items.bulk_sell` guards the two "sell everything" buttons; this one guards your own price.

| Setting | Default | What |
| --- | --- | --- |
| `items.order_guard.percent` | 10 | Ask when the order is worse than trading at once by this share |
| `items.order_guard.min_loss` | 100,000 | and by at least this many coins |

### What it reads

"Confirm Buy Order", its button "Buy Order" and the lines "Price per unit:" and "Order: 64x Name" are in the live
recording of 2026-12-17; the button is the product's own item, so its id names the product (books and shards go by
their name). The sell side ("Confirm Sell Offer", "Sell Offer", "Selling: 64x Name") is OBSERVED from BtrBz, whose
buy side matches the recording. A wrong text means no question. Playtest step `order_guard`.

## Price alerts (`items.price_alerts`)

`/sbu alert booster cookie below 9m` tells you once, with a small notice and a ping, when Booster Cookies can be
bought for 9M or less: "Booster Cookie is 8.9M". `above` is for selling. On the Bazaar "below" watches what one costs
at once and "above" what a sale gives at once; everything else watches its lowest BIN. With a Bazaar product page
open, `/sbu alert below 9m` is enough. The answer names the price now and, with enough of our own samples, the week's
low and high: "Alert: Booster Cookie below 9M · now 9.4M · week 8.8M to 10.1M".

A thin market shows prices nobody can trade at. Add `volume 50k` and an alert waits until so many are bought and sold
at once in a day (Hypixel's week, divided by seven); add `amount 640` and it waits until so many are for sale at your
price or better, or wanted there for `above`: `/sbu alert enchanted diamond below 1200 volume 50k amount 640`. It
speaks when price and market are both there, once. Bazaar items only, and up to five minutes late, since offers are
downloaded that often. The editor has a field for each.

`/sbu alert history` shows the last 20 that went off with price and time, also after a restart, and
`/sbu alert history clear` forgets them. The editor says beside each alert when it last went off.

`/sbu alert` lists them, `/sbu alert edit` opens the shared list editor, `/sbu alert remove <item>` and
`/sbu alert clear confirm` take them away. Up to 30, one for each item and side.

An alert speaks when the price arrives and not again until it has left by 2% and come back; a warp, a restart or the
same price six hours later is no news. An alert whose price is already there when it is set says so once.
Rules can use the trigger `items.price_alert` (fields `item`, `item_id`, `price`, `target`, `side`).

No game text is read. Prices come from the service the mod already polls, so an alert fires only while you play, and
a lowest BIN can be minutes old: it tells you to look, it does not promise the price is still there.

## Pinned Bazaar products (`items.bazaar_pins`)

Open a product in the Bazaar and click **Pin this product** on the panel beside it. From then on every Bazaar page
has a panel **Pinned**: each product with what one costs now and how that moved since yesterday (from our own samples;
no percent until there are enough). Hovering a line shows buy and sell price and a price alert set for it; a click
opens the product with one `/bz <name>`, as typing it would. Up to 12; **Edit** reorders and removes them. Until
something is pinned, only a product page shows the panel, with that one line. A product page is known by its **Buy
Instantly** button: "Mining ➜ Coal" is a list of four products titled like one of them. Gemstones are searched for
without the icon in their name.

## Price history link (items.price_history)

Bind **Look up hovered item price history** in Controls. It starts unbound because Minecraft
26.4 uses F6 for debug options. Hover an item in any SkyBlock menu and press your key, or use
`/sbu history` for the held item and `/sbu history <name>` to search by name. With no item
under the cursor, the key uses the visible Auction House search term, which may be cut short.
Inventory search takes priority while focused. If both shortcuts share a key, wiki wins.

The default `confirm` mode asks in Minecraft. Cancel to return to the menu. Choose `chat`
for a clickable link instead. Only after a click does the browser contact sky.coflnet.com.
The address contains only the item ID or name. No player details, UUIDs or prices are added.

- `/item/<ID>` opens an exact item. Pets share one page per type across rarities.
  A single-enchantment book keeps its level. Empty and multi-enchantment books are skipped.
- `/api/mod/open/<name>` searches by cleaned, encoded name for pet icons, runes, potions,
  missing or unsafe IDs and typed searches. Coflnet chooses the closest match.

Each address is offered at most once per second. `items.price_history_opened` fires on the
prompt or chat offer with `name` and `id` (empty for searches).

### Not verified yet

Check rune and potion matches on Coflnet, whether other mods also use F6, and whether
Coflnet keeps both addresses working.

## Builder's Wand preview (items.wand_preview)

Hold a Builder's Wand on the Private Island or in the Garden and aim at a block with air
in front. See-through copies of the block, with its own texture, colour and shape, mark possible
placements and a count appears at the aimed face.
Both respect depth. Look away or switch items to clear them. There are no cards or alerts.
The count estimates reach without checking inventory or wand storage.

Skysoft item data (`items.json` and `obtain_sources.json`) and Skyblocker identify the wand
as `BUILDERS_WAND`. We check only that SkyBlock ID. The reach model (from Skyblocker
`BuildersWandPreview.java`, unverified, LGPL-3.0-or-later) follows the four sides in the
vanilla crosshair face's plane. Each block must have the exact same state and air in front.
We only follow faces with a clear view to their centre. Where something hides the next face the
count gets a plus (**12+ blocks**): the wand may place more there, and we never say what is behind.
A block standing on the surface in plain sight simply ends it.

Shapes are the outline the game draws around the aimed block. More than six parts, or more than 500
boxes in all, become one box per block. The copies are drawn once per frame from the game's own block
model in the aimed state, without the faces between two copies. Blocks without a model, and any failure
of that pass (for example with a shader pack), fall back to translucent boxes in the same shape.

### Builder's Ruler

Hold `BUILDERS_RULER` (NotEnoughUpdates-REPO) in the Garden. Standing, blue boxes (we cannot tell which block comes next) mark the free
cells in the direction you look, from the cell in front of the aimed face to the first block or the
plot's border. Sneaking, red boxes mark the blocks of the same kind it would collect, away from the
aimed side, or the way you look when you aim at a top or bottom. The line model is Skyblocker's
(`BuildersWandPreview.java`). It also draws blocks buried in a wall. Ours stops at the first one you
cannot see and shows a plus.

### Block Zapper

Hold `BLOCK_ZAPPER` and aim at a block: red boxes go around the connected blocks of the same type, with **12 blocks in view**. The
zapper takes up to 164, also ones you cannot see, so the count only speaks of what is in view, and we never say that something is
hidden. At 164 the label says **164 blocks, the most** without boxes, as nobody knows which ones go first. Chests, crops and
prismarine get no mark, terracotta goes one by one (both from the Minecraft Wiki,
[private-island.md](game/guides/private-island.md)). The zapper also refuses blocks that no player placed and minions: the client cannot
tell those apart. Setting `items.wand_preview.zapper` (on). Not played yet: whether diagonal neighbours count as connected.

The preview refreshes on a new target, every four ticks on the same block and on the tick
after a block use. At 241 visible cells or 600 rays, only the label `241+ blocks` remains.
It signals an incomplete scan. A narrow strip can exhaust the rays before 241 cells.

### Settings

- `items.wand_preview.enabled` defaults on.
- `items.wand_preview.ruler` defaults on.
- `items.wand_preview.boxes` and `items.wand_preview.count` default on.
- `items.wand_preview.texture` (on) draws the block's texture. Off gives boxes.
- `items.wand_preview.texture_opacity` sets how solid the copies are, 10 to 100 percent (default 60).
- `items.wand_preview.opacity` controls edge and box opacity from 10 to 80 percent (default 35).

### Values and triggers

While marks are visible, `items.wand_preview_block` holds the aimed block ID.
`items.wand_preview_blocks` holds the visible count for a complete scan.
An incomplete scan publishes only `true` for `items.wand_preview_partial` in place of the count.
`items.wand_preview_covered` is `true` while cover hides part of it, so the count is a minimum.
All four disappear when the preview clears. The ruler uses the same values.

`items.wand_used` means a right-click with the wand or ruler was seen on the previewed block. The server may refuse it.
Fields are `block` (registry ID) and `blocks` (visible count or -1 for a partial scan).

### Not verified yet

Record the real cap and what happens above it, whether grass, water or snow count as free,
and whether the state or just the block type must match. Check visited and co-op islands,
Garden plot borders and whether vanilla crosshair reach matches the wand's reach.
For the ruler, check side faces (its lore speaks of the top of a block), whether it needs the same
state or only the same block to collect, and that both lines end at the plot's border.

## Off and done marks (items.menu_state)

- **Off:** in a menu with at least three switches, such as **Toggle Potion Effects**, the ones that are off get a red
  background. A page with one switch among other icons stays as it is.
- **Done:** a finished task or category gets a small green check in the corner: Ways to Level Up, its category pages, the
  chapters of the SkyBlock Guide. Open ones get nothing. The list of the tasks with the most XP left stays with
  [SkyBlock XP left](everyday.md#skyblock-xp-left-everydaylevel_tasks).

It goes by the icon's own line ("Click to enable!", "Total Progress: 100%"), recorded live, so new menus with the same words
work too. **Not recorded:** the Toggle Potion Effects menu itself; SkyblockTweaks reads the same line there. Settings: `off`
and `done`, both on.

## Menu focus (items.menu_focus)

While a supported menu is open, a black tint dims items in your inventory (slots 0–35)
that the menu cannot take. Hover for one grey reason below the usual tooltip.
Menu icons, the plain inventory and the HUD stay unchanged. Existing slot marks remain visible.
Menu focus is display only (SAFE) and never blocks clicks. Sale protection guards risky clicks separately.

The menu rules draw on SkyHanni `HideNotClickableItemsFeature.kt` (LGPL-2.1, ideas only).
In every group the SkyBlock Menu star (`SKYBLOCK_MENU`, SkyHanni `ItemUtils.kt`) stays put.

| Menu | Other items dimmed | Evidence |
| --- | --- | --- |
| Auction House, Co-op Auction House, Create Auction and Create BIN Auction | Soulbound and co-op soulbound items, Bazaar products, sacks, what Hypixel's item list refuses (special arrows, gemstone crystals, Power accessories, farming tools) and listed items | SkyHanni `ItemUtils.kt` and `HideNotClickableItemsFeature.kt`, existing `items.soulbound` lore check, list below |
| Bazaar categories and products | Items with neither a buy nor a sell price after Bazaar prices load | Verified `bazaar_category` and `bazaar_item` menus, `Prices.bazaarUpdated()` |
| Player trade | Soulbound and co-op soulbound items, sacks, what Hypixel's item list refuses, and listed items (Builder's Wand, Personal Deletors) | SkyHanni `TradeValue.kt` and `ItemUtils.kt`, list below |
| Accessory Bag | Known types ending in neither `ACCESSORY` nor `HATCESSORY` | Rarity line from `ItemReader`, SkyHanni `UtilsPatterns.kt` |
| NPC shops (a sell slot: "them to this Shop!" or "Click to buyback!") | What the NPC does not buy, Museum donations, recombobulated items, and stacks that gain 10,000 coins and at least double at the Bazaar (not on Ironman, Stranded or Bingo) | SkyHanni `ShiftClickNpcSell.kt`, `HideNotClickableItemsFeature.kt`, Hypixel's item list |
| Salvage Item(s) | Museum donations, recombobulated items and materials, unless the list below or Hypixel's item list says they can be salvaged (fossils, Suspicious Scrap) | SkyHanni `HideNotClickableItemsFeature.kt`, list below, `ItemUpgrades.salvageable` |
| Storage, Ender Chest, backpacks | Listed items: Basket of Seeds, Nether Wart Pouch, Trick or Treat Bag, New Year Cake Bag, Builder's Wand and Ruler | SkyHanni `HideNotClickableItemsFeature.kt`, list below |
| Chest and Large Chest on the private island | Soulbound items, not co-op soulbound | SkyHanni `InventoryUtils.kt`, `ItemUtils.kt` |
| Potion Bag, Basket of Seeds, Nether Wart Pouch, Trick or Treat Bag | Anything but potions, seeds and crops, Nether Wart, and Spooky candy | SkyHanni `HideNotClickableItemsFeature.kt` |
| Stats & Equipment, Equipment Sets | Known types that cannot be worn | SkyHanni `CurrentEquipmentApi.kt`, `HideNotClickableItemsFeature.kt` |
| Attribute Fusion | Items without attributes | SkyHanni `HideNotClickableItemsFeature.kt` |
| Composter | Weapons, tools, armor, accessories, and Bazaar products that are neither organic matter nor fuel | Verified menu title, list below |
| Motes Grubber and shops in the Rift | Items without a Motes price in Hypixel's item list | SkyHanni `HideNotClickableItemsFeature.kt`, Skyblocker `McGrubberUpdater.java` |
| Rift Transfer Chest | Items without a Rift-Transferable, Rift-Exportable or Rift-Exported line | SkyHanni `UtilsPatterns.kt` |
| Fossil Excavator, Research Center, Birdfeeder | Anything but chisels and scrap, fossils, and bird food | SkyHanni `FossilExcavatorApi.kt`, `HideNotClickableItemsFeature.kt` |
| Sack of Sacks | IDs without the `_SACK` suffix | SkyHanni `ItemUtils.kt` and `HideNotClickableItemsFeature.kt`. Only the exact title within menu type `sack` qualifies. |

**Hypixel's item list** (daily, no key) is asked first: `can_auction`, `can_trade`, and for salvage `salvages`,
`salvage`, `salvageable_from_recipe` and `rarity_salvageable`. Core offers them through the experimental
`ItemUpgrades.auctionable`, `tradeable`, `salvageable` and `soulbound`. On 2026-12-24 it refused 177 of 5,962 items for
auctions and 85 for trades, where our bundled list has 7 and 8. The order in both menus: soulbound lore, a yes from
Hypixel, sacks, Bazaar products, a no from Hypixel or the bundled list. So a Booster Cookie still says where it sells.

- No flag means Hypixel says nothing, never that the item is allowed. A flag that is not a real true or false is ignored.
- `ENCHANTED_BOOK` and `ATTRIBUTE_SHARD` are refused, but one id covers every book or shard, so both stay bright. None
  was among the 45,990 auctions running on 2026-12-24. None of the other 175 refused items was on sale either.
- 14 gold and diamond boss heads have `rarity_salvageable: false`. We do not read that as "cannot be salvaged".
- `soulbound` is not used here: the item's own lore decides.
- Until the first download the bundled list answers alone. A list that arrives while a menu is open counts at once.
- The saved copy on disk is Hypixel's answer unchanged, so it has the flags as soon as Hypixel sends them.

**Listed items.** `features/items/src/main/resources/data/items/menu_focus.tsv` is built by
`python -I tools/recipes/build_menu_focus.py <SkyHanni-REPO checkout> <commit>` from SkyHanni-REPO
`constants/HideNotClickableItems.json` (MIT, notice beside the file). The source has display names. We
match SkyBlock ids, so reforges, stars, a Recombobulator, the trademark sign and a renamed item (the
pouch is a Nether Wart Basket today) change nothing, and an item with a similar name stays bright.
Personal Deletors are left out for auctions: 25 were on sale on 2026-12-24. The salvage rows stay although Hypixel's
list proves 92 of 101, because they also work before the first download.
Its `hide_npc_sell` names items that are fine to sell to an NPC. It is left out: our rule already
knows what an NPC buys and what is worth more at the Bazaar.
Gear that nothing lists for salvage stays bright, because the lists lack some that works, such as Kuudra armor.

**What composts.** The same script writes the Composter rows: the crops and fuels of SkyHanni-REPO `constants/Garden.json`
(MIT), everything our recipes craft from those crops, and Fine Flour. An item that is no Bazaar product, such as a
new crop, stays bright, and so does everything until Bazaar prices load.

**Unknown never dims.** Items without a SkyBlock ID stay bright. Missing Bazaar data or a
missing type line skips that check. Independent evidence such as soulbound lore still applies.
Each slot reuses its verdict until the item snapshot changes or the menu, location, Bazaar
prices or settings refresh.

### Settings

`items.menu_focus.enabled` defaults to on. Under `items.menu_focus.`, the switches
`auction`, `bazaar`, `trade`, `accessory_bag`, `sack_of_sacks`, `npc_shop`, `salvage`, `storage` (with island
chests), `bags`, `equipment`, `rift` (Motes and the transfer chest) and `stations` (Attribute Fusion,
Composter, excavator, Research Center and Birdfeeder) default to on.
`reason` shows the hover line by default. `strength` sets opacity from 20 to 85 percent (default 55).

### Values and triggers

None. This is a display aid.

### Not verified yet

Record each menu in the table, including Create Auction, Create BIN Auction and the exact Sack of Sacks
title on page 2 if it exists. Check co-op soulbound items in a co-op trade, the type suffix on
dungeon and enriched accessories, and whether the Bazaar accepts clicks on any non-product.
Check that storage, trade and Create Auction really refuse the listed items and those Hypixel's list names, whether
Create Auction takes any book or attribute shard, whether a trade takes a Personal Deletor or a Builder's Wand (both
can be auctioned), and that the salvage menu takes fossils.

## Tidy inventory (`items.inventory_tidy`)

On SkyBlock, hide the vanilla recipe book and its button to keep your inventory centred.
The crafting table keeps its book. The separate SkyBlock recipes in `/sbu recipe` still work.
The inventory reads the choice when it opens or rebuilds on resize. Changing the setting
while browsing waits until then. There is no card or alert.

The screen reads a temporary closed state both at setup and on every tick. This avoids
the vanilla setter that saves the choice and sends a settings packet. Outside SkyBlock
the inventory reads the player's saved choice. If the book stays open, its button stays too.

### Settings

`items.inventory_tidy.enabled` defaults off. With it enabled, `items.inventory_tidy.recipe_book`
defaults on and hides both the book and the button.

`items.inventory_tidy.crafting_grid` defaults off (Marc, 2026-12-28). It hides the 2×2 crafting grid with its result,
arrow and title. The hidden slots do not exist for the game's screen: no click, drag, hotbar key, tooltip or keyboard focus
reaches them. The slots themselves are read each time, so the grid is back at once while anything lies in it, whoever put it
there, while the item you took out of it is still on the cursor, and while the recipe book is open, which fills it. The crafting table and SkyBlock's own crafting menu stay as they are.

### Values and triggers

`items.inventory_tidy_active` is true when hiding is requested. `items.inventory_tidy_available`
reports hook health, also shown as **Inventory parts** in diagnostics. Both are Boolean.
No trigger.

### Not verified yet

Check whether Hypixel resets the saved preference on join or warp. Check the centred
layout and side panels with REI, JEI and Skyblocker installed. A resource pack that paints the
strip under the grid would show that strip twice where the grid was, in the vanilla look only.

## Most used pets (`items.frequent_pets`)

A list beside the Pets menu with the pets you summon most, the most used first (Marc, 2026-12-30). One click on a row summons that
pet. The pet that is out says **Equipped** and is no button.

| Setting | Default | What |
| --- | --- | --- |
| `items.frequent_pets.enabled` | on | The list. The one feature that clicks for you and starts on ([rule 1](research/hypixel-rules.md#5-design-rules-derived-see-architecturemd-10)) |
| `items.frequent_pets.rows` | 5 (1 to 14) | Pets in the list |

**What counts:** a click on a pet in the menu that the game answers with "You summoned your ...!" within 5 seconds. Autopet does not
count. A use is worth half after 14 days, so the list follows what you do now. While it is short, your favorites (⭐) fill it. Each
profile keeps its own list, by the pet itself: two Bees are two rows.

**What a click does:** one left click by the game on that pet's slot, only while the slot still holds that pet. A second click within a
second is dropped, or it would put the pet away. A pet on another page says **Page 2**: that click turns one page towards it, the next
one summons it. It is never two clicks for one of yours. With an item on the cursor nothing happens.
Right after a click the slot can be empty on our side until the server answers. That pet keeps its place in the list until the menu
is opened again.

On the pets themselves (`items.slot_text`): the level is half the size and a maxed pet has none (level 100, or 200 for the Golden, Jade and Rose Dragon). The two
letters top left were the held item (GB Green Bandana, MR Minos Relic); they are off by default now: `items.slot_text.pet_item`.

Not tried on the live server yet. The menu text comes from our live recording of all pages of the menu.

## Turn pages by key (`items.page_keys`)

Left and right arrow click **Previous Page** and **Next Page** in SkyBlock's menus: Auctions Browser, Pets, Accessory Bag, Hunting
Box, recipes, the calendar, Ender Chest and backpack pages and every other menu with the same button (Marc, 2026-12-28).
One press, one click, one page. Both keys can be changed in Controls: **Menus: previous page** and **Menus: next page**.

`items.page_keys.enabled` is **off by default**, because the arrow keys already do something: the game uses them to step from slot
to slot. With the feature on they do that only in menus without page buttons, or once you step through the slots with Tab or the
up and down arrows.

### What is clicked

Only the one slot in the menu's own part whose item and exact name are a page button in our live recordings: an arrow named "Next
Page" or "Previous Page", or a head named "Next Page →" or "← Previous Page". Two such slots, an item with a SkyBlock id, or a plain
chest: nothing. The Bazaar has no such buttons, and first and last page have no key.

A held key does not repeat. Nothing is clicked with Shift, Ctrl or Alt, while you type (a sign, our search, the recipe book, JEI or
REI), with an item on the cursor, or before the next page has arrived. The click is the game's own left click, so item guards,
slot locks and confirmations answer as they do for the mouse. Diagnostics: **Menu keys**.

## Fame rank (#874, `items.fame`)

Hover Fame Rank in `/boostercookie` or the Community Shop icon in Elizabeth's shop.
The tooltip converts the remaining Fame into Bits, Gems (200 Fame each) and whole cookies
of Bits, rounding up. It shows the next multiplier, Bits per cookie and any increase in
election votes. Hold Shift for up to three more ranks. A rank alone gives just the next
goal. Paragon gets no extra lines. There is no HUD card.

The Booster Cookie lore supplies the account total, next goal, votes and current rates.
The offline [rank table](game/economy-minions.md) supplies exact thresholds and future benefits.
The recorded Councilor multiplier of 2.592 divided by the base 2.16 gives a Museum factor
of 1.2. We keep that factor separately for up to ten profiles because Museum bonuses vary
by profile. Minister then gives 4,800 × 2.2 × 1.2, or 12,672 Bits per cookie. Without a
profile rate, Fame × shows the base multiplier. An implausible factor hides forecasts.

A Bits purse drop in the Community Shop or Bits Shop, or within ten seconds of closing
one, adds the difference to the last total. The first purse reading after activation,
server change or profile change sets a baseline. The profile id that arrives after a warp keeps it. An ≈ marks a lower bound because Gems
and City Project contributions are missed. Reopening Booster Cookie replaces the estimate.
A different rank alone invalidates the total.

| Setting under `items.fame` | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Enable Fame guidance on every island |
| `tooltip` | on | Append hover lines |
| `ladder` | on | Show later ranks with Shift |
| `track_spending` | on | Estimate progress from purchases |
| `rank_up_line` | off | Show one three-second line on rank-up chat (Hypixel announces it too) |
| `state` | hidden | Save readings and profile factors when changed |

Widgets can read `items.fame_` followed by `rank`, `total`, `estimated`, `next_rank`,
`to_next`, `progress` (0–1 within this rank), `multiplier`, `next_multiplier`, `votes`
or `next_votes` (only an increase). Unknown values are absent. Only rank-up chat fires
`items.fame_rank_up` with `rank` and, when known, `next_rank`, `to_next` (the full gap
between thresholds, before any excess Fame) and `multiplier`.

The table loads once. Opening or updating either menu parses its contents. Hover compares
the cached lore and returns prepared lines. Spending follows purse changes and chat uses
a fixed anchor.

### Not verified yet

Record low ranks (k, decimals and other suffixes), Paragon (assumed to omit the bar
and next rank), the Community Shop rank line, Bits Shop titles and the timing of purse
drops. Capture rank-up chat with surrounding lines and check that the shown multiplier
always includes Museum bonuses. For known ranks we prefer the table unless the bar
differs by more than 1%, when the game wins. That fallback needs a live check.

### Not done yet

Gem spending and City Project Fame are untracked. Project and upgrade reminders and
the mayor election vote-weight line are separate features.

## Tooltip scroll (items.tooltip_scroll)

On by default in singleplayer and on every server. A tall game tooltip opens with its name
visible. Scroll down to read the rest. For an unusually wide tooltip, use Shift with the wheel
or scroll horizontally. Only the oversized axis moves. The frame and text stay unchanged.
Fitting tooltips leave both placement and input alone.

The wheel stays with an overflowing tooltip even at the end, so one extra notch cannot scroll
the list underneath. The item card keeps its own body scroll. Both the card and game tooltip
use **Page Up** and **Page Down** (rebind them in Controls). Chat always keeps those keys.
For game tooltips, `step` sets GUI pixels per notch (20 by default, 5–60) and `in_chat`
allows the wheel over a tooltip in chat (on by default). `reversed` turns the wheel around (off).

Changing screen, slot or first-line text resets the position, as does leaving the tooltip for
more than 200 ms. A timer changing farther down the lore keeps your place. Slot overlays use
the moved rectangle. Check hook health and movement counts in `/sbu status`.

The scroll host registers before bundled data loads. Loading data starts always-on features,
so the first hover must work without toggling scrolling. A burst of wheel input accumulates
while the tooltip moves. At the bottom the last line leaves four GUI pixels for the frame,
even when the remaining distance is shorter than one notch.

### Not verified yet

Try long icons in `/sbmenu` in Classic at GUI scale 4, then compare common scales. If all fit,
try a maxed weapon with long lore in Classic. Check auction or Bazaar refreshes, slot changes,
and whether any Hypixel or mod screen needs input while a tall tooltip is open.

### Not done yet

The plain-lines renderer in Overhaul and Lite still needs positioning support. Widget help and
other mods with custom positioners are outside this hook. There is no free movement of fitting
tooltips: it would take the wheel from menus that use it. Leaving the item resets the position, so there is no key for it.

## Custom item looks (`items.custom_look`)

On by default and idle until [a held item is changed](customization.md#give-one-item-a-local-look).
The account keeps up to 200 UUIDs across profiles and warps. A new entry at the limit
replaces the least recently displayed or edited one. Undo goes back up to twenty changes, item by item, and
also restores an evicted entry.

`/sbu look` alone opens a screen for the same edits by mouse. The top row picks the held item or a worn piece
and previews the result, the second row picks name, model, glint, dye, trim or head. Type a name with
buttons for its colours, search models and heads, or press colours: a right-click blends one more into the
dye, with buttons for speed and direction. Every press runs the command it stands for, so both follow
the same rules. Only what suits the item can be picked. The screen is a local chest: nothing is sent.
The account file in `item-looks/` uses the atomic save queue. A damaged file falls back to the
previous save. Without one it starts empty.

The model resolver receives a separate picture for slots, the hotbar and hands. A held
title and tooltip can use coloured spans. The muted second line identifies the real item.
Price cards, protection, notes, slot locks and recordings still read original stacks.
No components on inventory stacks change. All server containers, including unrecognised
shops, show real items from opening through close. This also covers auctions, Bazaar,
trade and salvage without title matching. Real dyes, trims and equipment textures stay intact.

For worn armor, the local avatar's render state supplies both the armor and head layers.
The inventory doll uses the same path. Only the player's own stack supplies an override.
Leather dye and registry trims share a drawing copy. A catalogue head replaces the helmet
on that copy. The armor colour check still sees the actual dye. Animated pictures cache
120 samples per cycle and use one wall clock, so a warp cannot restart the animation.
Version 2 account files also load version 1 names, glints and models.

## Head icon size (`items.head_size`)

Off by default. On SkyBlock, turn it on for 115% player heads. Set `size` from 50 to 200%
(100% is vanilla). The `menus` switch covers inventory and container slots, including the bottom
row inside an open inventory. The `hotbar` switch covers the in-game bar.

Only the icon scales around its centre, inside the current menu transform. The slot, count,
durability, marks and click target stay put. Large custom models may extend past the 18-pixel
cell. Tooltips, HUD cards, worn heads and dropped items keep their own sizes.
Check **Head icon size** in `/sbu diagnostics` or `items.head_size_available` after displaying
items on both surfaces. A missing draw hook leaves that surface vanilla.

## Clear shortbows (`items.shortbow_overlay`)

On by default, no settings. A shortbow shoots at once, but the game still draws its white cooldown
shade over it after every shot. This removes that shade in the hotbar and in every menu. It is on because
it takes away only a flicker that tells you nothing: no card, no alert, no sound.

A shortbow is a bow (`BOW` or `DUNGEON BOW` in the last lore line) with the whole line
`Shortbow: Instantly shoots!`. Ordinary bows, Ender Pearls and all other items keep the shade. So do bow
icons without a SkyBlock id. Our own bars, seconds and marks (`items.cooldown_slots`) are drawn
separately and stay.

Features say which items through the experimental `api.render.CooldownShades`. Check **Cooldown shade** in
`/sbu diagnostics` after an item was drawn. If the hook is missing or fails, the game shades as usual.

## Smooth swap (`items.smooth_swap`)

Off by default. Shift-click a stack or swap it with a hotbar key in your survival inventory,
a Chest, Large Chest, Ender Chest or backpack page. The picture travels for 120 ms by default.
The destination is clickable immediately. Hover, dragging and the cursor stack stay vanilla.
A second transfer starts at the moving picture. A merge leaves the original count in place
while only the incoming amount travels. Reduce motion stops movement. `curve` picks the movement: slow at
the end (default), slow at both ends, even, or springy.

Only local predictions with one source and matching counts animate. Unknown menus, puzzles,
the Storage overview, off-screen slots and ambiguous transfers stay still. The client compares
the slots just before and after the game's own prediction and keeps up to 128 moves until they land or the screen closes.
Check Smooth swap in `/sbu diagnostics` after opening an inventory with items and clicking.
The optional playtest checks storage under menu scaling and rapid swaps.

## Menu and tooltip size (`items.gui_scale`)

SAFE, on by default everywhere. At the defaults everything keeps its normal size. The feature
changes how containers and tooltips are drawn and maps the mouse to the same slots. It never
moves the pointer, clicks or sends anything. The HUD, chat layout, toasts, creative tabs and
SBU screens keep their normal size.

Use `/sbu guiscale` to see both sizes. Try `/sbu guiscale 0.75` and
`/sbu guiscale tooltip 1.5`. Open a Bazaar item, close it and run
`/sbu guiscale last 1.25` to enlarge just that type. Use `/sbu guiscale last reset` to
remove its override. Unknown titles, including Storage and backpacks, use the general size.
Check both hooks in `/sbu diagnostics`.

Factors multiply Minecraft's GUI scale in 0.05 steps. The panel is limited to the available
space with four GUI units around it, down to 0.5x. Tooltip fit uses the game component heights
and leaves four units per edge. If a tooltip still overflows, `items.tooltip_scroll` lets you
read the rest with the wheel or page keys.

| Setting | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Turn off to restore vanilla sizes. |
| `menu` | 1.0 | Container size from 0.5 to 2.0. |
| `menus` | empty | Up to 64 overrides such as `bazaar_item=1.25;player_inventory=0.75`. |
| `tooltip` | 1.0 | Independent tooltip size from 0.5 to 2.0. |
| `tooltip_where` | menus | Choose `everywhere` to include chat hovers and other screens. |
| `fit` | off | Shrink tall tooltips before scrolling. |
| `fit_min` | 0.6 | Smallest fitted factor from 0.5 to 1.0. |
| `whole_pixels` | off | Snap towards the next whole pixel scale in the chosen direction before fitting. |

Layout runs on open, resize or a settings change. It caches the last title lookup. One render
pass uses up to two temporary transforms. Only fit sums tooltip heights. Mouse mapping divides
by the stored layout factor. Minecraft's scale option and item atlas stay unchanged.

### Not verified yet

- Check clicks, overlay placement and the inventory portrait in the client test screenshots.
  Check the recipe book separately because it can widen the inventory beyond the panel.
- Check icons and pixel fonts at 0.75 and 1.5 with whole pixels on and off in Classic and
  Overhaul. The card uses the tooltip transform and keeps the window's font raster scale.
- Check MenuExtras, MenuButtonsHost quick navigation, menu focus tints and slot text at both
  sizes, including side-panel clicks and tooltip overlap.
- A title changed in place keeps its size until the next layout. Check live Hypixel updates.
- Skysoft's separate sizes could stack or conflict. Consider yielding when another scaler is active.

### Not done yet

Pixel-exact item atlases for each scale, loom banner and enchanting-book previews, and
Ctrl+wheel resizing are outside this version.

## Recipe book

Run `/sbu recipe` on SkyBlock to browse the bundled catalogue. Try `/sbu recipe hyperion`,
`/sbu recipe @forge uses:golden plate` or `/sbu recipe @kat frog`. Search accepts all words
in a display name or ID, with prefix matches first. A unique exact match opens directly.
The optional **Show hovered item recipes** key is unbound by default. It reads the item ID,
including pet tier or book enchantment, and falls back to uses for raw ingredients.

**Search inside.** The box above the menu searches as you type. Start typing, click it or press
Ctrl+F. From an item it starts a new search and Back returns to the item. The inventory key closes the
menu until the box has focus, then it types. Right click clears.

**Where to get it.** An item without a recipe opens on its **Sources**: every mob that drops it, best chance
first, with chance, amount, place, level and needs such as a Fishing level, then trades. A recipe with
sources has a **sources** button. Click a mob for all its drops, what each is worth per kill and the sum.
Chances and the sum count your Magic Find where that is known and helps ([your drop chances](drop-chances.md)). The sum
leaves out drops without a known chance or price. Mobs are found by
name too (`/sbu recipe zealot`), and `@drop` or **Kind: Drop** lists only items that drop, and mobs.

**Shop NPCs.** A shop recipe has **Mark**: it saves the NPC as your waypoint on its island, also from
another island, and **Unmark** removes it. The place stands in its tooltip. Nothing is sent.

Drops, trades and places are in `features/items/src/main/resources/data/items/sources.tsv` (516 mobs,
538 NPCs), built by `python3 -I tools/recipes/build_sources.py <NEU checkout>` from
NotEnoughUpdates-REPO (MIT, notice beside the file). They are community data: chances can be old.
A mob's place comes from the picture NEU shows behind it, so for a mob that lives on several islands it
names one. Not included: chests, gifts and other sources without a drop table.

The bottom bar pages through results or alternative recipes. Switch between Makes and Uses,
or cycle All, Craft, Forge, NPC and Kat (`@craft`, `@forge`, `@npc`, `@kat`, `@drop`, `@now`, `@profit`). Click a craftable
ingredient or a Uses output to follow it. Back restores up to 32 pages of history.
Add to shopping list saves one output batch if the list is enabled and has room. A tilde escapes
the tier separator in list targets such as `FROG~1:1`. Variant IDs use `%3A` for a literal colon.

Hover the book for batch totals. Cost includes coins and ingredients at instant or buy-order
prices, with craft graph estimates for unlisted ingredients. Sells uses the profile valuation.
Profit deducts the same estimated Bazaar or auction fees as craft tooltips. Ironman, Bingo
and Stranded use NPC values. A question mark means a price is missing. The stock check uses
the selected recipe's immediate inputs, current inventory, last read sacks and purse. It cannot
verify unlocks, open Forge slots or stale sack counts. Reopen the page to refresh.

**Can craft now.** The button on the list page, or `/sbu recipe @now`, shows every crafting recipe your inventory and
sacks allow at once, with how often and what all of them bring over selling the materials, after fees. Sort by profit,
by new minion tiers (for minions whose tiers the Crafted Minions menu has shown) or by name. Add words to narrow it:
`@now minion`. The list skips recipes and intermediate crafts that need a collection tier or Slayer level
you lack. Materials already on hand still count. Open a collection category to check it. An absent collection
on a fully read page counts as unstarted. Unread categories and levels leave recipes in the list.
A remembered open recipe page or any tier of a minion you crafted outweighs the table (on Bingo, where nobody trades, also one you carried).
A page that said "Recipe not unlocked!" keeps an unproven recipe out. The level or tier it needs lifts that by itself, also from the level-up line in chat. This works with the Shopping list off too: the page remembers that it waits. **Only what is ready** beside the sort button switches to **With parts to craft first**: then missing
parts may be crafted from what you hold, up to four crafts deep, and the item says in which order ("First 6× Enchanted
Iron"). Profit then compares with selling the materials that really go in. One more click, **With the Forge too**, also lists what
the Forge makes from what you hold, with the time and the Heart of the Mountain level, and lets it make missing parts
("First forge 2× Refined Diamond · 8h each"). A part that can be crafted is never sent to the Forge. Free Forge slots
and parts that cost coins to forge are not counted.
Forge times assume you start now. Open `/hotm` to read Quick Forge for this profile. Refined Titanium at level 20 shows
“8h 24m · normally 12h” or “6h 18m (Cole) · normally 12h” while Molten Forge is active. Only known, active perks count.
The same times appear in craft steps, the shopping list and Shift craft costs.

A Forge recipe says its Heart of the Mountain tier ("Needs HotM 7"), and
"Can make now" stays away while the tier the mod has read is lower. What else opens a recipe, a collection tier or a Slayer level, stands
there too: "Needs" when you lack it, "Check" while the mod has not seen it. The list is `data/items/craft_needs.tsv`, built by
`tools/recipes/build_craft_needs.py` from Hypixel's collection list and NotEnoughUpdates-REPO (MIT, notice beside it). **Open Hypixel's recipe page** on a recipe runs
`/viewrecipe <id>` for your click, where Supercraft is.

<a id="crafts-that-pay"></a>
**Crafts that pay (#1714).** `/sbu recipe @profit`, or **Crafts that pay** under Can craft now, lists every recipe that earns coins when the materials are
bought and the item is sold on the Bazaar, best first, after tax. `@profit @forge` or the button does the same for the Forge, by profit
an hour. Add words to narrow it: `@profit enchanted`. What you cannot make yet stands at the end with what opens it.

| | Buy and sell at once (default) | Buy orders, sell offers |
| --- | --- | --- |
| Materials cost | the open offers, one price after the other | the best buy order plus 0.1 |
| It brings | the open buy orders, one price after the other | the best offer, but no more than its usual price of the last three days |
| How many | until the next craft no longer pays, at most a tenth of what is sold a day | a tenth of what is bought a day; one order of 71,680 per material |

The second way says "Profit up to": it takes hours and others put in better offers. `RecipeBookProfit` leaves out what would only look good:

- **Whatever sells at auction.** Our data knows what sellers ask there, not what is sold: on 2026-12-31 the top of such a list was
  items with a single listing. A material may come from an auction when at least four clean copies are listed, at its usual
  price when that is higher. From an NPC at most 640 a day (6,400 with Shopping Spree).
- An offer more than twice the best buy order, and a profit under 2% of the cost or under 10,000 coins: prices are up to five minutes old.
- The Forge list shows your time with Quick Forge and Cole’s Molten Forge. Hourly profit and ranking count at least
  30 minutes per run, or longer if your share of daily sales is lower than what one slot can make.

When the Bazaar prices are an hour old or more, the list is empty and says how old they are.
With NPC prices (Ironman, Stranded, Bingo) the list is empty and says why: of all recipes only three bring more at an NPC than
materials from an NPC cost, and those by 27 coins at most. Checked by hand against live prices on 2026-12-31: each of the
first 30 in every list is really traded every day near the prices used.

`items.recipe_book` defaults on, with `price` set to `instant` (also `order`: materials by buy order, and the item sold by your own offer) and `can_make`
enabled. The local menu works independently of REI and JEI. It sends no container click, and
no command except that of the recipe page button. The command and key fire `items.recipe_book.open` with `query`. Each detail
view fires `items.recipe_book.viewed` with `item`, `kind`, known `cost`, `value` and `profit`,
and `craftable` when stock checking is enabled.

## Recipe viewers (#921, `items.recipes`)

Their item lists keep off our search box, buttons and cards beside a menu.
On SkyBlock, hover an item and use REI or JEI's recipe and uses keys (normally R and U).
Crafting preserves the grid. Forge and Kat show the duration, shops name the merchant, and
coin charges appear alongside the items. The viewer owns the keys. The mod sends no clicks,
keeps vanilla entries and hides its categories when you leave SkyBlock.

- `items.recipes.enabled` defaults on. Core loads the full catalogue even without a viewer. The switch and kinds only affect viewer results.
- `items.recipes.kinds` accepts comma-separated names. The default is
  `crafting,forge,npc_shop,kat_upgrade`.
- `items.recipes.cost` defaults on. Cost includes the coin charge and all input quantities.
  Crafting and Forge also show the sale value of the output stack. Both use `Prices.worthOf`
  (NPC valuation on Ironman, Stranded and Bingo). A missing price gives `?`.

Rebuild with `python3 -I tools/recipes/build_recipes.py <NEU checkout>` from the project root.
The [NEU repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/tree/d4765041f8a1c2bc9b0e817265a3ba722a6cd00b)
supplies the recipes. The generated JSON retains its full MIT notice (Copyright (c) 2020 Moulberry).
Update the size assertion in RecipeDataTest after regeneration. The file loads on the I/O worker,
with no runtime clone. Hypixel's item list supplies appearances. Missing appearances use named
placeholders. A fractional shop price is shown as the smallest whole-coin bundle.
What NEU still has from before a patch is corrected in the script (`SHOP_FIXES`, `FORGE_FIXES`): the Beginner Fishing
Sack's price, and the Speckled piece in each Mithril equipment recipe.

No EMI, viewer item-list additions, info pages, mob drops, trades, transfer handler or automatic
confirmation from viewed menus. The optional Hub playtest covers both viewers separately.

## Craft cost (#932, `items.craft_cost`)

Shift keeps the price and ingredient details even when this profile cannot make the item.
`Locked · Mushroom III` names the missing collection or Slayer level. A locked recipe page
with no known requirement says `Locked`. A page you opened takes precedence over the table.
For a crafted ingredient the line names the part, for example `Bat locked · Mushroom III`.
The check follows crafted parts down to the price search depth, including Forge collection
requirements. Bought parts and a top-level NPC purchase need no unlock.

While locked, the tooltip omits savings and sale profit. `items.craft_cost_last` keeps the cost,
while `items.craft_cost_saving` and `items.craft_cost_profit` clear. Unlocking starts a quiet
baseline for `items.craft_cost_profitable`. An unread collection or Slayer level leaves the
quote unchanged. A complete category page counts an absent collection as unstarted.
Craft cost reads progress even with Recipe book and Shopping list off. With Shopping list off,
new recipe page observations last in memory across warps on the same profile.

**Craft and sell** compares production cost with the proceeds from selling a freshly crafted copy.
With a bare listing it uses `usualClean`. Otherwise it takes the lower of the lowest BIN and the three-day
median (one-day fallback), or the listing alone without history. Savings compare production with
buying the finished item, which can be cheaper with upgrades. Recipe details use the same purchase
rule for auction ingredients. The bulk profit ranking keeps its separate listing-count check.

On by default anywhere on SkyBlock. Hold Shift for the cheapest complete recipe per output,
scaled to the stack when `items.price_tooltips.stack` is on, with quantities, routes,
Forge time and requirements. “Rough” means an alternative could not be priced. An unknown
ingredient never counts as free. If every recipe is incomplete, the line disappears.

- `buy` defaults to `instant`. Set `order` to use the top buy order instead. Orders may take time.
  Each ingredient can also come from the cheapest auction listing with or without upgrades, NPC shops or crafting.
  Ironman, Stranded and Bingo allow only shop and production routes under NPC valuation.
- `depth` defaults to 6 (1–10). Each search visits at most 512 nodes. The depth boundary permits
  purchases only. A recipe that needs its own output, even through another recipe, cannot earn a crafting profit. `forge` defaults on and includes the coin charge. Kat is excluded.
- `min_saving` defaults to 3 percent of the cheapest direct buy. Savings below that stay off
  the tooltip. `profit` defaults on and shows positive returns at Bazaar instant sell after
  the Sell Method tax setting, or a one-coin BIN undercut after listing and claim fees.
  Duration fees, waiting time, market movement and leftover batch quantities can change actual returns.
- The profitable trigger uses the same percentage against production cost. Each item starts
  silently after a server or island change and only a new crossing fires on a price update.

The shared `CraftCosts.quote` chooses the cheapest acquisition. `production` keeps the recipe
even if buying wins, and `direct` supplies the comparison. `rawMaterials` follows the chosen
acquisition and rounds intermediate batches up. Consumers can cache against `version()`.
The viewer's kind filter has no effect on prices. Live Hub recordings are still needed to
compare NEU keys with pet, enchanted book, rune and shard price keys.

## Sell everything check (`items.bulk_sell`)

The Bazaar's Sell Inventory Now and Sell Sacks Now buttons list the dearest products they would sell. Under
"You earn" we add, only when there is something to gain:

- **As sell offers:** the total and the extra coins, from `min_gain_percent` (5) up. "Or more" means part of the
  sale is unknown.
- **An NPC pays:** what products that an NPC buys for more would bring there.
- **Bad price:** the product that loses the most among those going for under half of an offer or NPC price.

The tax is read from the button itself (its lines are before tax, "You earn" is after), so Bazaar Flipper levels
count. An offer price is ignored when fewer than ten, or fewer than you would sell, are bought in a week. "Other
items" are filled in from your inventory or sacks only when they add up to Hypixel's own sum within 10%, because
the Instasell Ignore List and category pages leave products out.

The first click is held back, and a second within three seconds sells, when items at under half price lose
`min_loss` (500,000) coins together, or the sale holds something from `keep` (empty by default: a fair sale is no
loss, however rare the item), an item locked with `/sbu protect`, or a stack in a [locked slot](#slot-locks-436-itemsslot_lock). An
item hidden inside "Other items" is only noticed when that sum agrees.

**Text.** Button names and lines come word for word from our recording of 2026-12-14. No reference mod reads them.
**Not verified yet.** That a held-back click leaves the menu as it was: playtest step `bulk_sell`.

## Cheaper enchanted books (`items.book_route`)

Two books of one level make the next at an Anvil. We compare a book with 2, 4, 8 or 16 lower ones, walking up the Bazaar's sell offers, so a route needs enough books on sale. It shows

- beside the book's Bazaar page: what to buy, the saving and the number of Anvil combines,
- in the Bazaar's book lists: one line under the highest level,
- on a book under Shift.

From `min_percent` (5) and `min_coins` (50,000) saved. When nobody offers the book itself, the cheapest route is
shown without a saving if it costs `min_coins` or more. A book you hold enough copies of says "Combine 2 to V before selling" when that pays more
after tax. Anvil XP levels are not priced. Nothing shows under NPC valuation.

Only enchantments and levels count whose own page on the community wiki says how far books combine (read
2026-12-24, list in `EnchantTable`). Our recorded prices of 2026-12-14 fit it. Most stop at V. Experience, Life
Steal, Dedication and Flowstate stop at III, First Strike and Triple-Strike at IV: their higher books are never made
from lower ones, so nothing shows there. Drain, One For All and every enchantment without such a line stay silent.
SkyHanni, Skyblocker and the NEU data name no levels. Skysoft's list of sources agrees with the wiki.

**Not verified yet.** A recorded product page of a book, and an Anvil combine of each listed enchantment.

## Museum (`items.museum`)

Open Your Museum and visit category pages to learn missing entries on this profile.
Gray dye names identify missing items or sets. Real item IDs and the `donated_museum`
flag confirm donations. Confirm Donation slots 0–17 are pending for ten minutes.
The daily item catalogue supplies `museum_data` and Special items through experimental
`ItemUpgrades.museum(id)` and `museumEntries()`. No account key, sharing setting,
proxy or additional download is needed.

Mapped IDs resolve to the base. Higher donations cover lower tiers through `parent`.
A set costs the sum of its pieces and grants XP once. Shared pieces alone cannot
identify a set. Owned means all required pieces appear in inventory or saved Storage.
The panel shows known missing entries in the open category, or across pages at home.
The price is the cheapest way to what you still lack: market, NPC shop or craft (`CraftCosts`), so a set you
hold half of costs only the other half. Any copy of the missing piece counts, including one with upgrades.
Owned pieces keep their resale value. "Sold by Weaponsmith" or "Cheapest to craft" stands below when that is
cheaper than the market. The list checks collection and Slayer requirements for each missing piece
and its crafted parts. A seen recipe page wins over the table. An unread need keeps the craft in
the list and appears on hover as **Check Coal III**. If buying a locked part still beats buying the
whole piece, the craft includes that purchase. **Cheaper once unlocked: Coal III** appears only on hover.
The revised prices also set coins per XP, the next unlock estimate and `items.museum_cheapest`.

On Ironman, Stranded and Bingo only shops and recipes made from shop goods have a price:
what an NPC would pay you is no cost. Unpriced pieces stay out of the cheapest donation value.
If a locked recipe leaves no price, the row shows its need when known. Click to see the recipe.
Bound items have a Soulbound label. The menu calls POWER_WITHER "Necron's Armor",
so a set is found by the words its piece names share, then by its ID. The Museum icon on a
player's profile is another player's and is never read. The footer combines Museum counts
and the Museum Donations task under SkyBlock Leveling → Tasks → Core.
On the first page a category with everything donated is green.

After you visit the task, the panel shows the next [Museum unlock](game/guides/museum.md),
such as “The Hex in 84 XP” at 716 XP. Each milestone takes 100 XP. After the golden emblem,
the target is the last whole milestone in the task total. The line disappears there.
The estimate counts down the visible list in your chosen order until the entries cover the gap.
It adds their displayed costs, including lost resale value. A + marks a partial sum. There is
no estimate when prices are wholly unknown or the visible XP falls short. Pieces you own that cost nothing show no sum.

| Setting under `items.museum` | Default | Effect |
| --- | --- | --- |
| `tooltip` | on | Show missing status and XP on every island |
| `tooltip_special` | off | Label Special items |
| `panel` | on | Show Missing alongside the menu |
| `panel_rows` | 8 | Limit to 3–20 entries |
| `sort` | `xp_per_coin` | Lowest coins per XP, `cheapest` or highest `xp` |
| `owned_first` | on | Prioritize complete holdings |
| `hide_soulbound` | off | Omit soulbound rows |
| `guard` | off | Stop the first sale or salvage of a missing item |
| `resale_min` | 1,000,000 | From this price a tooltip warns that donating binds the item. 0 turns it off |

**Buy what is missing.** Point at a row for each piece of a set (owned, price or missing) and its coins per XP. A
click on it helps with the first piece you lack: the way to the NPC who sells it (`/sbu area`), its recipe
(`/sbu recipe`) or one Auction House search. Only the search is sent, and never on Ironman, Stranded and Bingo.

**Ask before selling.** The first click that sells to an NPC or salvages an item a visited page shows as missing is
stopped, with its XP. Click again to go on. Each kind of item is asked about once per game session.

**What a donation costs.** A donated item becomes soulbound. An item you could still sell for `resale_min` or
more says so with its price, and its panel row no longer comes first as "owned": it ranks by coins per XP like
something you would buy. Soulbound copies keep their head start. Nothing changes under NPC valuation.

Values under `items.museum_` include `donated`, `total`, `special`, `milestone`,
`xp`, `xp_total`, `goal` (unlock name), `goal_xp` (XP left), task `percent` (profile fraction until known), observed `missing`,
`cheapest` and positive `value` of directly observed donations. The rule triggers
`items.museum_donated` and `items.museum_category_complete` require an observed
transition since the last warp. The first reading stays quiet.

**Not verified yet.** That a donated item turns soulbound comes from the wiki
([skills-collections-progression.md](game/skills-collections-progression.md)), not from a recording.
Record page titles and counts, gray set names, donated lore,
confirmation slots, donation chat and remaining category lore. No donated-lore
pattern is active pending evidence. Check panel placement against long tooltips.

**Not done yet.** Dye recolouring, armor display slots, Appraisal and other players' Museums.

## Island chests

Open a chest on your private island and close it to remember what you saw. Try
`/sbu find diamond -enchanted`. All words must appear in the item name or id, in any
order and case. A leading minus excludes a word. The total covers saved island chests
and the Ender Chest and Backpack pages available from Storage previews. It is a sum of
last observations. Moving an item between containers can leave two sightings until you
reopen both. Storage search, Kits, Clean out and [Net worth](everyday.md#net-worth) use the
newest sighting of a fingerprint. Stacks without one can still count twice. Co-op changes compare
totals by item type and name, so a change to the upgrades alone leaves the card quiet.

At home the nearest 16 matches get outlines and distance labels for 60 seconds. Opening
a match removes its mark. The answer lists the same 16 chests and how many more match.
Elsewhere it gives island coordinates. Old sightings
stay searchable and only the age dims after seven days by default. Use `/sbu find clear`
to remove marks or `/sbu find forget all`, twice within 10 seconds, to erase this profile's island chest history.
[`/sbu storage`](#storage-search-946) with words finds the same chests beside every other place; a press there outlines one.

The profile tracker keeps up to 256 chests or 524,288 ASCII bytes across both labels.
It discards the oldest sightings first and mentions the limit once on the next search.
Each record contains the lower corner, extension axis, free slots, timestamp and totals
by type, name and color, split by individual copy when known. Size follows from the axis.
The original label stays readable in older versions. A second label joins by corner and time
and checks the base record and extra data together. It adds price keys, one-way fingerprints,
soulbound state and upgrade resale with a missing part count. No slot layout, lore or item UUID is retained.
An older client ignores those facts. A changed or damaged record falls back to the basic reading
until you reopen that chest. The double-chest budget test also fills all 54 slots with upgraded copies.
Only a close, observed removal, explicit reset or acknowledgement changes saved history.

In the original base-label measurement, a deliberately full double with 54 distinct ids, 64 per stack and
96-character names including a star took 9,523 bytes including the header. 55 of those
fit in 523,657 bytes. This is a long-name stress case, not a server maximum. On Windows
with JDK 25, replacing one record at capacity, setting the label and producing the shared
tracker JSON took 1.98 ms median and 14.16 ms at the 95th percentile in one loaded build
(5 warmups, 21 samples, other tracker data empty, disk executor excluded). The passing
two-worker build measured 0.80 ms median and 1.53 ms at the 95th percentile. The tracker
normally produces the JSON later after changes settle. This is a synthetic client-thread
measurement, not live frame timing.

### Since your last look

On a co-op profile a small card beside an open chest shows what is gone (−) and new (+) since you closed that chest
last, with how long ago that was. `items.island_chests.changes` (on) switches it. It is not an alert and is gone when the
chest closes. It never says who, because nobody can know from here.

It shows only when what is gone was worth 100,000 coins together (`changes_worth`), or when the chest is 18 slots
fuller or emptier. A pet that is gone, or a Legendary or better item that neither the Bazaar nor the Auction House has a
price for, shows whatever the sum is, first in the list. Other items without a price count as nothing, and an upgraded item
counts as a plain one, so a book or what went into a sword can go unnoticed. A new reforge or name is no change. The card compares the contents on opening with your last look, so what
you move while it is open is never listed.

It says nothing when it cannot be sure:

- the profile is not known as a co-op. Only `You are playing on profile: … (Co-op)` proves one (`skyblock.coop`). An Ironman or
  Stranded profile names its mode there instead, so a co-op of that kind stays without the card.
- your last look was partial (closed within a fifth of a second), or from before this was added;
- the chest became a double or a single one since;
- a hopper touches it, a minion stands beside it, or the blocks around it could not be read. Hopper minecarts are not seen;
- something was taken out before the contents had settled.

## Lost items (`items.lost_items`)

`/sbu find hyperion` also says what became of a valuable item that is no longer where it was, in a group below the rest:

- "sold to an NPC for 400, 12m ago · buy it back within 47m"
- "traded 3d ago", "donated to the Museum 2d ago", "salvaged 1h ago"
- "in the Auction House, seen 2h ago", then "sold in the Auction House for 850M, 1h ago"
- "last seen 2d ago in Backpack 3", when the game said nothing. For an island chest of a co-op: "a co-op partner may have moved it"

**What is remembered:** items with an id of their own (gear, tools, pets as items) worth at least `min_worth` (100,000 coins), and Legendary or
better ones without a price. The item is followed by that id, so a new reforge, name, star or place is still the same item. Stacks have
no id and are left out. Kept per profile, on the PC only: a one-way form of the id, name, worth, last place and time. The 400 seen last stay,
gone ones for 90 days. No menu titles and no player names are kept, so a trade never says with whom.

**When something counts as gone.** A wrong "gone" frightens people, so in doubt the item is still there and nothing is said:

- its page or chest was open again for a second, with all contents, and the item was not in it, **and** it is not with the player afterwards;
- or it is missing from the inventory for three seconds outside menus. The inventory must be the player's own: the SkyBlock Menu star is
  in it, no dungeon, Kuudra run or slayer boss, not the Rift, and not everything vanished at once;
- a menu that keeps items on pages or in sets was open meanwhile (wardrobe, loadouts, equipment, Accessory Bag, Pets, Kat, stash): then it is
  taken to be in there, and nothing is said;
- a page or chest was closed too fast to be read: then it is taken to be in there until that place is seen again. After two such menus nobody
  knows which one took it, so a look at one of them proves nothing. All of this also holds over a warp and before the profile is known.

One sighting anywhere takes it all back. An item that was equipped, put on display or used up without a menu says "last seen … with you".

**Reasons** come from the sale line (`chat.npc.sold`), `Trade completed` with the last offer on the player's side, the auction menus and the
auction lines, `Confirm Donation`, and an item that disappears inside `Salvage Items`. Two items of one name and a single sale: neither is
named. Whether the auction, museum and salvage icons carry the item's id is not proven live; without it the item says "last seen".

**Buying back:** an NPC gives back the last ten items sold, for an hour
([Hypixel support](https://support.hypixel.net/hc/en-us/articles/360019584000-Lost-SkyBlock-Items)). When an NPC paid less than half of the worth and at least
`buy_back_loss` (1,000,000 coins) is lost, one line says so (`buy_back`, on; also for stacks, once per name in ten minutes). It follows the
rules for [small notices](quiet-screen.md#pop-ups): one gray chat line unless notices are on. It never asks anything; the question before such
a sale stays with `items.protection`.

## Pet gear, Pocket Sacks and calendar times

The top left of a pet shows its held item. ES means Exp Share, TB Tier Boost, LC Lucky Clover,
TX Textbook, MR Minos Relic, DS Dwarf Turtle Shelmet, CP Crochet Tiger Plushie, AR Antique
Remedies and GB Green Bandana. Other items take initials from the price catalogue or, while
it loads, the item ID. The level sits at bottom right. On a stack the count keeps that corner
and the level takes priority over gear. A green 1, 2 or 3 on a sack counts Pocket Sack upgrades.
Zero, fractional and out-of-range counts stay blank.

The equipped pet has a thin outline that leaves both labels visible. The outline follows menu
changes, including a new selection, search results and paged menus. Ambiguous matches stay blank.

Hover a calendar event to see a grey local time under its countdown. An hour estimate reads
"about Fri 9 PM" in a US locale. A more precise timer can show minutes. A matching scheduled
event uses its exact boundary when consistent with the countdown. Month days show their local
start under the day name. Opening the calendar provides a fresh time reference.

## Shop upgrades (`items.shop_upgrades`)

Only one account and one profile upgrade run at a time in the Community Shop, and a finished one blocks the next
until it is claimed. The shop page teaches the kind and time of every upgrade; `You started the ... upgrade!` starts
the clock. A small notice says when it is done, once, and again every `repeat_hours` (12, 0 for once) while it waits,
also after a restart. It waits a minute for Elizabeth's own call and leaves the first notice to her when she calls. It stays
quiet while the shop is open and in a dungeon, Kuudra, the Rift or a Mineshaft. An upgrade first seen while it runs shows `<` and the
latest end. Claiming it, or a shop page without a running upgrade of that kind, clears it. The card starts hidden. Beside
the open shop a small panel (`panel`, on) shows the time left, "Ready" or "Free" for each kind.
Values are `items.shop_upgrades_next_seconds`, `items.shop_upgrades_ready`, `items.shop_upgrades_free` (kinds the shop last
had something to start for, with none started since), and `upgrades.account` and `upgrades.profile`
with `_seconds` for the time left; the trigger is
`items.shop_upgrades_done` (`name`, `kind`). A profile upgrade is kept with its SkyBlock
profile, an account upgrade with the Minecraft account, so every profile knows it.

Text from SkyHanni's UpgradeReminder.kt and Skyblocker's CommunityShopAdder.java. A length we cannot read is never called
ready. **UNVERIFIED:** how `Duration:` writes its time and whether it counts down
while the upgrade runs (both are handled). Record the account upgrade page idle, running and done.

## City Project (items.city_project)

Open an active project at Elizabeth in the Hub Community Center. A check marks each
component with a contribution action. The side panel combines matching materials across
open components, leaves out Bits and subtracts your inventory and exact sack counts once.
One quiet row counts fully supplied materials. Completed projects and empty menus stay quiet.

**Material prices** uses instant buy by default. Buy order uses the current Bazaar bid
estimate, as in Minion Helper. Lowest BIN uses the cheapest listing. Each price covers
the missing quantity. A missing quote leaves the total unknown. Approximate, unread or
stale sacks give an upper bound and no exact total. Open the sack again to refresh it.
The age limit comes from Sack contents (24 hours by default).
Materials you just handed in are unknown until the menu closes.

Click **+ Shopping list** to add identified shortages with exact counts as local goals.
Goals include held units because the list subtracts them itself. Existing goals stay
unchanged and the button hides if the new goals would exceed 12 slots. No server action.

**Contribution reminder** starts on. A known timer reaching zero qualifies for one quiet
line under the ready rule. The earliest observed cooldown follows the profile across warps
and restarts. An already expired save stays silent. A live expiry waits out dungeons,
Kuudra and detected boss fights. Under an hour the estimate includes one extra minute
for rounding. “Soon!” means about five seconds.

The first lore line in slot 4 identifies the menu. Its variable title and exact component
cost wording still need a recording. Use the optional City Project step in the Hub playtest.

## Coral's fish (items.coral_fish)

Coral on Galatea wants to see every "... the Fish". Her menu, **(15/31) Fish Family**, shows a gray dye for
each one still missing. The list beside it names those fish, shortest way first:

1. Fish you already have say **Owned**. Hover one to see where: inventory, Ender Chest or Backpack page, or
   island chest. Storage and chests are known from the last time you opened them.
2. Fish to buy, by lowest BIN from cheap to dear. Two editions of Chill the Fish share one name; the cheaper
   one counts.
3. Fish with no quote, under **No price**.

**Total** adds the quotes of the fish you still have to buy. It says **At least** when a fish has no
quote or the menu counts more missing fish than it lists. Click a fish to buy and `/ahs <name>` opens an
auction search; nothing is sent without that click. The list follows the menu, so a fish you show leaves it.
Once all are shown, one line says so. Outside the menu there is nothing: no card and no alert.

On Ironman, Stranded and Bingo there are no prices and no search, only the names and what you own.

**Fish in the list** (8) limits the named fish; the rest are counted. Title, count and names come from SkyHanni's
examples and need a recording. Frog the Fish is written backwards (`hsiF ehT gorF`), as in Skysoft's item list.

## Island NPCs (items.island_npcs)

On a Stranded profile, the **Island NPCs** menu tints each NPC you can still place green and adds a
**+**. One small line beside the menu says how many are left ("3 NPCs to place"). Marks and count
follow the menu, so an NPC you place loses its mark at once. With none left, nothing shows.

An NPC counts as placeable when its last line is `Click to set the location of this NPC!` or
`location!`, and as placed when any line gives its `Location: [x, y, z]`, negative numbers included.

Any other profile mode in the sidebar (Ironman, Bingo) keeps the menu plain. The last mode seen is
remembered for the profile through warps, until the game closes. A normal profile has no mode line,
which looks the same as a line not read yet. In that case the exact menu title and lore decide,
because the only known reader of this menu uses it on Stranded profiles.

The feature and **Count beside the menu** start on: both appear only in this one menu, only while
there is something to do, and without a sound or banner. The lore wording comes from SkyHanni's
patterns, which have no example strings, so it needs a recording from a Stranded profile. Use the
optional Island NPCs step of the playtest.

## RNG meter drop choice

`items.meter_choice` opens **Worth choosing** beside a floor, Crystal Nucleus, Frozen Corpse or
Experimentation Table drop list. It compares only the open page. The five highest values come
first. The arrow marks your choice even outside the five. Unpriced drops count separately and
never compete for first place. On Ironman the eight highest goals appear soonest first with
your choice included and no prices. [Slayers](combat-fishing.md) keep their own tier and boss counts.

| Meter | What the card counts |
| --- | --- |
| Catacombs | S+ runs at 300 score. S gives 70% of score and lower ranks give none. A 231,566 goal takes 772 S+ runs from zero. |
| Crystal Nucleus | Runs at 1,000 XP each. |
| Frozen Corpses | Tungsten or Umber corpses at 2,500 XP each, including the corpse after filling. Lapis gives 500 and Vanguard 25,000. |
| Experimentation Table | XP left and coins per 10,000 XP. XP per round is unknown. |

Each drop is worth its sale price after fees less any known chest cost, multiplied by the share
of the goal one unit fills, capped at one drop. A full meter pays once and keeps the excess.
The estimate leaves out the increased chance before the guarantee. A full run-based meter
shows one remaining collection. An experiment meter at goal shows zero XP left.

For [Catacombs](game/guides/master-mode.md), the Handle costs 100M, the three Wither scrolls
50M each and Master Stars 5M through 9M. These prices already include the chest.
Shadow Fury, Spirit Mask (15M each), Giant's Sword (25M) and Precursor Eye (30M) are known only for Master Mode,
so on a normal floor they carry the asterisk. An asterisk
means **before the chest price**. Such a value can lead the list but gets no best-value highlight.
Chest base prices alone cannot tell us the total for one item. Check the actual reward chest
before buying. The card never selects or buys anything.
