# Pattern re-audit 2026-12-21: features/items

Second, deeper pass over every game-text pattern in `features/items` (main and test), after the first
audit (#529/#534). Every `OBSERVED` label was re-proved against the named reference file; reference
REGEX-TEST and captured strings were run against our regexes. Extra evidence: the live recording
`testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz` and Hypixel item lore in
`sources/skysoft` (item_list) and `sources/neu-repo`. Branch `claude/audit2-items`.

## Totals

| | Count |
| --- | --- |
| Patterns checked | 201 |
| OBSERVED (or VERIFIED) confirmed | 146 |
| Fixed (regex or examples changed) | 35 |
| Relabelled (source corrected or extended) | 15 |
| UNVERIFIED -> OBSERVED/VERIFIED | 17 |
| Still UNVERIFIED (playtest step listed) | 29 |
| Hidden game-text reads found / moved into a pattern | 27 / 3 |

Fixes most likely to have broken features live (now fixed):
- `tab.minions.entry`: live tab rows have no word "Minion" ("1x Cobblestone XI [ACTIVE]", Skyblocker MinionWidget), so the minion helper read zero rows.
- `item.slot_label.evolving_bonus`: real lore has the stat after the number; never matched live.
- `item.slot_label.rancher_speed`: read the boots' `Speed: +50` stat line instead of `Current Speed Cap`.
- `item.slot_label.larva_harvests`: invented wording; real line `You may harvest 8 larvas per hook.`
- `items.bazaar_order_owner`: real co-op line is `By: [MVP+] name`; co-op orders all counted as ours.
- `menu.experiment.stakes_menu`: `.*Stakes` also matched the Superpairs and Ultrasequencer stakes menus.
- `menu.experiment.chain_goal` / `powerup`: missed "Series of N:" and "Powerups".
- Booster Cookie timer read only an optional "Cookie Buff" tab widget; now falls back to the tab footer (Skyblocker EffectWidget, live recording).
- Compactor on/off never read: both kinds store `PERSONAL_DELETOR_ACTIVE` (SkyHanni, Skyblocker).
- Use guard missed most real consume wordings ("Right-click to consume" without "!", "Consumed on use!", "Consume to ...").
- Loadout equipped state needed an unproven "Right-click to edit" line; now follows SkyHanni LoadoutApi.
- Equipment "separate islands" compared raw mode ids, so `the_rift` never matched `rift` (now through `Islands.id`).

## Bug #505 (slot count labels garble in the Auctions Browser)

Not a pattern mismatch, left unfixed. The labels come from `AuctionMarks.label` (AuctionCompare,
PERCENT_TEXT mode: `+45%`, `-100`, `2.3x`, `999+`, `57x`). `platform/item/ItemHooks.draw` draws slot
text at full font size with no width limit: right-aligned at x+17-width for single items (spills left
into the neighbour once wider than 16 px, about 3 characters) and top-left for stacks (spills right over
the vanilla count). Neighbouring labels then run together (`909896x` is several labels side by side).
Fix: scale or clip slot text to 16 px in platform, and/or shorter AuctionMarks forms (`3x`, `1k`, no `%`).

## ItemPatterns.java (23 patterns)

- Confirmed OBSERVED: `items.soulbound` (SkyHanni ItemUtils.kt, recording), `items.minion_id` (item id, not text),
  `menu.items.levelled` (Skyblocker CollectionAdder), `items.cookie.duration_part` (SkyHanni TextHelperTest, recording),
  `items.cookie.bits_cost` (Skyblocker BitsHelper, recording), `menu.items.confirm_purchase_button` (SkyHanni OwnInventoryData
  "Confirm" in "Confirm Purchase"), `menu.trade.lump_sum` (SkyHanni TradeValue), `menu.items.create_buy`/`create_sell`
  (Skyblocker BazaarOrderTracker), `menu.items.navigation` (Skyblocker radialMenu WardrobeMenu), `items.wiki.bonus`/`election`
  (Skyblocker EventCalendarLookup).

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| items.cookie.inactive | invented example "Cookie: not active" | SkyHanni BitsApi.kt (both no-cookie patterns) | example "You do not currently have a"; source names both patterns |
| items.fuel.drill | no captured example | Hypixel item data, Skyblocker ItemUtils FUEL_PREDICATE | example "Fuel: 3,000/3k" |
| menu.items.equipment_sets | captured form missing | SkyHanni EquipmentWardrobeApi.kt REGEX-TEST | example "(1/2) Equipment Sets", source extended |
| tab.minions.slots | UNVERIFIED | SkyHanni TabWidget.kt `Minions: used/max`, recording "Minions: 31/31" | OBSERVED, recorded examples |
| menu.items.storage_icon | UNVERIFIED | SkyOcean StoragePreview.kt, ItemHighlighter.kt | OBSERVED (locked "Locked Backpack Slot N" correctly unmatched) |
| menu.loadout.label | UNVERIFIED | recording 2026-12-14-menus ("Helmet: Ancient Necron's Helmet ✪✪✪✪✪") | VERIFIED, recorded examples |

Still UNVERIFIED here: `menu.items.storage_title` (broad fallback behind the menu type check),
`items.fuel.pick` (likely dead: no reference, item data or recording shows a "Durability:" lore line;
Skyblocker reads only the `pickonimbus_durability` value, which Fuel.java prefers), `items.bazaar.fill_inventory`
and `items.bazaar.stack` (Buy Instantly buttons: open a product, Buy Instantly, record the button names),
`menu.minion.upgrade` (open a minion, record the upgrade and next-tier icon names).


## Bazaar and orders (BazaarMenus, OrderPatterns, ReorderPatterns, FillPatterns + readers)

Counts: 31 patterns checked (BazaarMenus 7, OrderPatterns 15, ReorderPatterns 8, FillPatterns 1).
24 OBSERVED claims re-proved against the named file (all hold); 6 patterns changed (1 regex, 5 examples only);
0 relabelled; 2 UNVERIFIED -> OBSERVED; 5 still UNVERIFIED. Hidden game-text reads: 4 found, 1 moved into a
TextPattern, 3 confirmed against references and kept (reasons below).

Checked by running our regexes against every SkyHanni REGEX-TEST, Feesh comment and Skyblocker string
for these lines (scratch harness, all match; our FILLED also takes "Filled: 3/4" which Skyblocker's does not).

| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| items.bazaar_order_owner | Real co-op lore line is `By: [MVP+] hannibal2`; our regex only knew made-up `Owner:/Placed by:` prefixes, so co-op owner was never read (every co-op order counted as ours) | SkyHanni BazaarOrderApi.kt ownerPattern | Added `By` prefix and both REGEX-TEST lines as examples; UNVERIFIED -> OBSERVED |
| menu.items.bazaar_instant_buy | Labelled "no reference" | SkyHanni HarpFeatures.kt (REGEX-FAIL `Harpy ➜ Instant Buy`, a captured title), Feesh GuiUtils.kt contains("Instant Buy") | Added `Harpy ➜ Instant Buy` example; UNVERIFIED -> OBSERVED |
| chat.bazaar.setup | Missing a captured example | SkyHanni ShortenCoins.kt REGEX-TEST | Added `Sell Offer Setup! 5x Enchanted Melon Block for 250,303 coins.` |
| chat.bazaar.claimed_buy | Only one real example | Feesh InventoryItemPickupPublisher.kt, SacksItemPickupPublisher.kt | Added two Feesh lines, source names Feesh |
| chat.bazaar.cancelled_sell | Examples were made up (ChatFilter only has a formatted regex) | Feesh InventoryItemPickupPublisher.kt | Added `Cancelled! Refunded 26x Titanoboa Shard from cancelling Sell Offer!` and the Prosperity I line |
| items.bazaar_top_order | Examples did not use the real `- <price> coins each | <n>x in <k> orders` form | Skyblocker BazaarOrderTracker.java ORDER_PATTERN | Added two examples in that form; FillPatternsTest expectations extended |

Hidden reads:
- TopOrdersReader: `item.name().contains("Buy Order"/"Sell Offer")` -> now `ItemPatterns.CREATE_BUY` / `CREATE_SELL`
  (Skyblocker BazaarOrderTracker CREATE_BUY_ORDER_TEXT). Test added for the real lore form.
- BazaarMenus.cap: `menu.item("Custom Amount")` literal item name: confirmed by SkyHanni BazaarApi.kt (hoverName
  "Custom Amount", first lore "Buy Order Quantity"); kept because `Menu.item` looks up by exact name.
- BazaarReorder.amountSign: sign lines 2 and 3 (`Enter amount` / `to order|to sell`, 4 lines): same indexes as
  SkyHanni SignUtils.isBazaarSign; kept.
- BazaarMenus.total: `contains(":")`/`contains("coin")` guard runs on a line TOTAL already matched; logic, not a
  text read; kept.
Not game text (left): OrderCodec/FillCodec/WatchList parsing (our own files and user input), `menu.type()` ids,
SkyBlock item ids (`ENCHANTMENT_`).

Still UNVERIFIED (no reference in any mod in sources/):
| Key | Feature | In-game step |
| --- | --- | --- |
| items.bazaar_lore_amount | Bazaar quantity (instant-buy page) | Open any product, click Buy Instantly, hover "Buy only one!", "Buy a stack!", "Fill my inventory!": record the Amount lore line |
| items.bazaar_lore_price | Bazaar quantity | Same menu: record the total price lore line of each button |
| items.bazaar_sign_price | Bazaar quantity / reorder (price sign) | Create Buy Order -> Custom Price: record the four sign lines |
| chat.bazaar.filled | Bazaar watch / fill estimate | Place a small buy order at top price; record the "[Bazaar] Your Buy Order ... was filled!" line (and the Sell Offer one) |
| chat.bazaar.claimed_sell | Bazaar watch | Claim coins from a filled sell offer in Your Bazaar Orders; record the "[Bazaar] Claimed ... coins from selling ..." line |

Live risks:
- items.bazaar_order_expiry needs a digit after "Expires in"; Skyblocker only checks startsWith("Expires in"), so a
  worded form ("Expires in 2 days") would leave expiry NONE. Record an order's lore to settle the format.
- items.bazaar_order_claim coins form ("You have 1,234 coins to claim!") is inferred from the items form; not seen in a reference.
- Product page detection relies on the domain menu type `bazaar_item` and its titleDetail (`Category ➜ Product`);
  long product names are truncated in titles, so the name lookup by title can miss (domain, not this area).
- Order icon names are read stripped ("BUY Wheat"); SkyHanni requires the bold §l prefix, which we drop. A
  non-order item named "BUY ..." in that menu would be read as an order (unlikely).
- Bazaar features have no island scope (correct: Booster Cookie menu works anywhere).

Files changed:
- features/items/src/main/java/.../items/BazaarMenus.java
- features/items/src/main/java/.../items/OrderPatterns.java
- features/items/src/main/java/.../items/FillPatterns.java
- features/items/src/main/java/.../items/TopOrdersReader.java
- features/items/src/test/java/.../items/FillPatternsTest.java
- features/items/src/test/java/.../items/TopOrdersReaderTest.java

## auction, search sign, trade, NPC shop, George, pet leveling

### Counts
- Patterns checked: 20 (AuctionComparePatterns 6, SearchPatterns 2, TradePatterns 5, NpcShopPatterns 4, GeorgePatterns 2, PetLevelingPatterns 1)
- OBSERVED confirmed against the reference file: 16 (BIN, BID, VIEW_PRICE, SEARCH_TITLE, CONFIRM_TITLE, PROMPT, MARKS, trade PARTNER, EXACT, COMPLETED, npc CLICK, COST_COINS, COST_CURRENCY, COST_ITEM, george TITLE, pet UP)
- Fixed (examples changed): 4 (menu.ah_search.prompt, menu.ah_search.marks, chat.trade.completed, chat.trade.cancelled)
- Relabelled (source list corrected or extended): 7 (BIN, BID, VIEW_PRICE, SEARCH_TITLE, PROMPT, MARKS, pet UP); no OBSERVED claim was wrong
- UNVERIFIED -> OBSERVED: 1 (chat.trade.cancelled, Feesh)
- Still UNVERIFIED: 3 (menu.ah_compare.cost, menu.trade.coins, menu.george.offer)
- Hidden game-text reads found: 4, moved: 0 (none needed a pattern, see below)
- No regex changed: every reference REGEX-TEST string (colours stripped) already matched.
- New test: features/items/src/test/.../AuctionTradeAuditTest.java runs every captured reference string (with § codes, stripped as the readers do) and checks the named groups.

### Fixes
| key | what was wrong | reference file | change |
| --- | --- | --- | --- |
| menu.ah_search.prompt | example "Search here" was invented | Skyblocker LocalPlayerMixin.java (sign line 4 equalsIgnoreCase "enter query"), AbstractSignEditScreenMixin.java | examples now only "Enter query"; source names both files |
| menu.ah_search.marks | invented examples "^^^^^^^^", "^ ^ ^ ^" | Skyblocker AbstractSignEditScreenMixin.java, SkyHanni SignUtils.kt, Skysoft InputMath.kt | examples are the two real markers (15 and 6 carets) |
| chat.trade.completed | missing the ranked captured form | SkyHanni CarryTracker.kt REGEX-TEST, Feesh InventoryItemPickupPublisher.kt | added "Trade completed with [MVP+] ClachersHD!", "Trade completed with [MVP+] Player!" |
| chat.trade.cancelled | UNVERIFIED, no ranked example | Feesh InventoryItemPickupPublisher.kt ("You cancelled the trade!", "[MVP+] Player cancelled the trade!") | OBSERVED, both captured strings added |
| menu.ah_compare.bin / bid | source list incomplete | SkyHanni AuctionHouseCopyUnderbidPrice.kt (same strings) | source extended |
| menu.ah_compare.search_title | source incomplete | SkyHanni AuctionHouseOpenPriceWebsite.kt, AuctionHouseCopyUnderbidPrice.kt | source extended |
| menu.ah_compare.view_price | Skyblocker finds the line by "price:" and splits at ":"; no captured example exists | Skyblocker AuctionViewScreen.java getPriceFromTooltip | comment says so; examples kept as our assumed form |
| chat.items.pet_level_up | source incomplete | Skysoft PetXpEstimator.kt (same text) | source extended |

### Still UNVERIFIED
| key | feature | in-game step |
| --- | --- | --- |
| menu.ah_compare.cost | items.ah_compare (confirm-screen price check) | Open a BIN listing, click Buy, hover the green Confirm button in "Confirm Purchase": the lore line should read "Cost: <n> coins" |
| menu.trade.coins | items.trade_value (coins offered by name) | Trade a player, have them add coins: read the coin item's name (e.g. "1.5M coins") and its last lore line |
| menu.george.offer | items.george_sale | Hub, George, "Offer Pets", place a pet: read the line that names the coin offer |

### Hidden reads (not moved)
- ShopTrade.java `"???"`: cost-line name Hypixel writes in the Great Spook shop; matches SkyHanni's cost.invalid-currency-names. Literal is the whole name, fine as is.
- AuctionSearch.java `menu.title().endsWith("\"")`: detects a truncated search title after SEARCH_TITLE matched; structural, not a new pattern.
- AuctionSearch/AuctionUndercut/NpcShopProfit/SellMethod/PetLevelProfit/TradeValue compare menu type ids (auction_house, auctions_browser, create_auction, create_bin_auction, community_shop, bazaar_item, pets, player_trade): all exist in domain MenuTypes.
- Everything else matched by literals is our own data (settings modes, codecs, CSV rows), not game text.

### Live risks
- ShopTrade finds the cost block with api EssencePatterns.LABEL ("Cost:?"); SkyHanni's header also allows "Costs", "Cost to unlock:" and "Donation Cost:". A shop writing "Costs" would be skipped silently (api file, not changed here).
- NPC shop cost lines with a k/M amount in front ("1.5k Enchanted Pork") or without the "x" are read by SkyHanni (item.amount.front allows [km] and an optional x) but fail our COST_ITEM before-amount; such a line makes the trade unreadable, not wrong.
- TradeQuote takes the first lore line that is only a number on the lump-sum coin item; SkyHanni takes the last line. Same today, differs if Hypixel adds another numeric line.
- AuctionUndercut needs exactly one SkyBlock item in "Create (BIN) Auction"; if any button there carries a SkyBlock id the panel never shows.
- Search sign detection relies on a line containing "query"/"search"; Skyblocker checks the 4th line only. A future sign that says "search" in a prompt that is not the AH one would also get suggestions.
- Pet level-up skin star "✦" handling is our extension; no reference shows a skinned pet in the line.

### Files changed
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/AuctionComparePatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/SearchPatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/TradePatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/GeorgePatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/PetLevelingPatterns.java
- features/items/src/test/java/io/github/maltenn/skyblockultimate/features/items/AuctionTradeAuditTest.java (new)
(NpcShopPatterns.java: unchanged in effect, the edit was a no-op.)

## experiments (Experimentation Table, Superpairs, Chronomatron, Ultrasequencer)

Files: ExperimentPatterns, SuperpairsPatterns, ChronomatronPatterns, UltraPatterns, plus the readers
(Chronomatron, ChronoFrame/Goal/Color, CardKey, PairBoard, Superpairs, Ultrasequencer, UltraFrame,
RewardLine, RewardScreen, RewardPricer, ExperimentProfit).
References: SkyHanni ExperimentationTableApi.kt, ExperimentationSuperpairApi.kt, ExperimentsAddonsHelper.kt,
SuperpairsClicksAlert.kt, CompactExperimentRewards.kt, ExperimentationXPOverlay.kt; Skyblocker
experiment/ChronomatronSolver, SuperpairsSolver, UltrasequencerSolver; Skysoft ExperimentationTableHelper.kt.
Odin, SBO, Feesh and SkyOcean have no experiment features.

### Counts
- Patterns checked: 32 (Experiment 15, Superpairs 9, Chronomatron 5, Ultra 3)
- OBSERVED confirmed: 32 (every REGEX-TEST from SkyHanni, stripped of colour codes, matches ours; Skyblocker titles `^X \(\w+\)$`, "Timer: " prefix, "Remember the pattern!", `\d+` numbers all covered)
- Fixed (regex or examples changed): 4
- Relabelled: 0 (source comments sharpened on the 3 fixed regexes)
- UNVERIFIED -> OBSERVED: 0; still UNVERIFIED: 0
- Hidden game-text reads found: 2 text literals (plus 4 internal-id reads, not game text); moved: 0

### Fixes
| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| menu.experiment.stakes_menu | `.*Stakes` also matched "Superpairs ➜ Stakes" and "Ultrasequencer ➜ Stakes", so opening those menus replaced the Chronomatron chain goals (with fallbacks) | SkyHanni ExperimentationTableApi.kt `inventories` (`Chronomatron ?➜ Stakes`) | `Chronomatron ?➜ Stakes`; test asserts the other two stakes titles do not match |
| menu.experiment.chain_goal | Only "Chain of N:"; SkyHanni reads `(?:Chain\|Series) of (\d+):` for both add-ons | SkyHanni SuperpairsClicksAlert.kt | `(?:Chain\|Series) of (?<chain>[0-9]+):`, example "Series of 9:" added |
| menu.experiment.powerup | `\bpowerup\b` missed "Powerups"; SkyHanni uses `(?i).*powerup.*` | SkyHanni ExperimentationSuperpairApi.kt `powerups.lore` | same expression as SkyHanni |
| text.experiment.enchanting_xp | Missing some reference examples | SkyHanni ExperimentationXPOverlay.kt | added "41k", "137k", "3.5k Enchanting Exp" |

### Hidden reads (not moved, why)
- CardKey `name.equals("Enchanted Book")`: vanilla item name of the card; the enchant itself is read from lore through `menu.experiment.book_enchant`. Low risk.
- RewardLine `reward.equals("Guardian")`: fallback after `menu.experiment.reward` strips "[Lvl 1] "; same as SkyHanni's guardian-pet name read.
- ChronoColor `_terracotta` / `_stained_glass` item ids, ExperimentProfit `GUARDIAN;` and `METAPHYSICAL_SERUM`, RewardPricer name-to-id fallback: item ids, not game text (SkyHanni and Skysoft use the same terracotta/stained-glass ids).

### Still UNVERIFIED
None.

### Live risks
- Guardian pet rarity: SkyHanni takes it from the name colour (§9/§5/§6/§d); we read plain text, so without an inventory gain the price is the cheapest Guardian BIN, labelled "rarity unknown".
- `chat.experiment.drop` is anchored on "+" only; any chat line starting with "+" within 3 s of a claim message is taken as a drop.
- ExperimentProfit only reads menus when ISLAND is "dynamic" or "private_island"; if the island value lags behind the menu opening, the first menu of a session is skipped. Superpairs, Chronomatron and Ultrasequencer have no island scope; they are gated on the menu title only (SkyHanni limits to PRIVATE_ISLAND), which is fine as the titles exist only there.
- Ultra-rare book: SkyHanni reads lore line 2 after the "ULTRA-RARE BOOK!" line; we take the first later lore line that looks like "Name ROMAN". A description line ending in a roman numeral would be misread.
- Chain/Series goal lines are searched with find() in colour-stripped lore, as SkyHanni does; the exact full lore line is not in any reference (examples are ours).
- RewardLine book levels only map I to X.

### Files changed
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/ChronomatronPatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/SuperpairsPatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/ExperimentPatterns.java
- features/items/src/test/java/io/github/maltenn/skyblockultimate/features/items/ChronomatronPatternsTest.java

Not built (per instructions); regexes checked with a standalone Java program against every reference example.

## slot labels, tuning, power stones, reforge

Scope: SlotLabelPatterns, TuningPatterns, PowerStonePatterns, ReforgePatterns, plus hidden reads in
SlotLabels, SlotText, Slot*, Cooldown*, Tuning*, PowerStone*, Reforge*, Evolving*, StackingProgress,
ProgressRate, Rarity*. Gradle not run (lead builds). Regexes checked with a scratch Java program.

### Counts
- Patterns checked: 50 (SlotLabel 25, Tuning 9, PowerStone 8, Reforge 8)
- OBSERVED confirmed unchanged: 32
- Fixed (regex or examples changed): 6 (rancher_speed, evolving_bonus, larva_harvests, dungeon_menu, read_mp, template_line)
- Relabelled (source named, no regex change): 2 (class_level, bazaar_book)
- UNVERIFIED -> OBSERVED: 4 (larva_harvests, class_level, bazaar_book, read_mp)
- Removed: 1 (menu.slot_label.upgrades_tab, replaced by Skyblocker's slot rule); added: 1 (menu.slot_label.bestiary_kills)
- Still UNVERIFIED: 10
- Hidden game-text reads found: 4; moved into a TextPattern: 1 (bestiary "Deaths:"/"Kills:" gate, new key)

### Fixes
| Key | What was wrong | Reference | Change |
| --- | --- | --- | --- |
| item.slot_label.rancher_speed | Also accepted `Speed: N`; real boots lore has a `Speed: +50` stat line before `Current Speed Cap: 400`, so the lore fallback showed 50 | Skyblocker RancherBootsSpeedAdder.java; line in Skysoft item list | Only `Current Speed Cap: N( N)?`, second number wins; examples are the real line |
| item.slot_label.evolving_bonus | Required the line to end after the number; every real line has the stat after it (`Current Bonus: +0\ue051 Cocoa Beans Fortune`), so it never matched live. Invented labels (`Current Intelligence Bonus`) | Skyblocker EvolvingItemAdder.java; lines from Skysoft item list | Three Skyblocker labels, number then any stat text; real examples (glyph icons). SlotLabels now also gates by Skyblocker's 8 item ids |
| item.slot_label.larva_harvests | Invented `Harvests Left: N`; real lore is `You may harvest 8 larvas per hook.` | SkyHanni ItemDisplayOverlayFeatures.kt (harvest); Skysoft item list | New regex `You may harvest (?<left>N) .+`, OBSERVED |
| menu.slot_label.dungeon_menu | Missed Skyblocker's `Dungeoneering` menu | Skyblocker CatacombsLevelAdder.java | Added `Dungeoneering`; removed the unreferenced lore fallback (CATACOMBS on any lore line) in SlotLabels.dungeon |
| menu.power_stones.read_mp | Only invented `You have: N Magical Power`; thaumaturgy shows `Total: 419 Accessory Power` | SkyHanni MaxwellApi.kt gui.thaumaturgy.magicalpower | Accepts `Total:` form, its REGEX-TEST as example; OBSERVED for that form |
| menu.tuning.template_line | Would drop a line with a leading stat icon | SkyHanni StatsTuning.kt (split on ":") | Optional icon prefix; still UNVERIFIED |
| menu.slot_label.class_level | Labelled no reference | Skyblocker CatacombsLevelAdder.java getBracketedLevelFromName | Relabelled OBSERVED |
| menu.slot_label.bazaar_book | Labelled no reference | Skyblocker EnchantmentLevelAdder.java (Bazaar book level = last word) | Relabelled OBSERVED |
| menu.slot_label.upgrades_tab (removed) | Unverified tab name used to find the selected tab | Skyblocker CommunityShopAdder.java | Selected = lime pane in slot 11; upgrades only in slots 18 to 44 (both Skyblocker's rules) |
| menu.slot_label.bestiary_kills (new) | Family label fired on any icon with a trailing numeral in a Bestiary menu | SkyHanni BestiaryApi.kt kills.line, ItemDisplayOverlayFeatures.kt (needs "Deaths: ") | Family label now needs a Kills/Deaths line |

### Still UNVERIFIED
| Key | Feature | In-game step |
| --- | --- | --- |
| item.slot_label.egg_distance | Prehistoric Egg slot label (lore fallback only; NBT blocks_walked is read first, as Skyblocker does) | Walk with a Prehistoric Egg, hover it, record the lore |
| menu.tuning.tuning_line | Tuning overview (thaumaturgy "Your tuning:" lines) | Hub, Maxwell, open Accessory Bag Thaumaturgy, record the Stats Tuning button lore |
| menu.tuning.template_line | Tuning templates | Maxwell > Stats Tuning, hover a template Load button, record "You are loading:" lines |
| menu.power_stones.stats_header, unique_header, stat_line, tier, select_hint, combat_required | Power stone picker and guide | Maxwell > Accessory Bag Thaumaturgy, record a power's lore; open Power Stones Guide, record a not-learned entry |
| lore.reforge.cost | Reforge helper button cost (falls back to rarity cost) | Blacksmith, put an item in, record the Reforge button lore |

### Live risks
- Hypixel 26.x lore uses font glyphs (U+E000 range) for stat icons (Skysoft item list); patterns using `\S` cope, tests mostly use the old symbols.
- Fishing bestiary titles like `Fishing ➜ Spooky` and guide titles are typed `bazaar_item` by MenuTypes; labels rely on byTitle running first there.
- Community Shop selection depends on the lime pane at slot 11 (Skyblocker's layout); a layout change silently hides the labels (feature is off by default).
- Dungeon Classes level comes from `[Lvl N] <Class>` names (Skyblocker reads only the `[Lvl ` prefix); the class-name list in our regex is unconfirmed.
- Rancher's Boots: the `ranchers_speed` attribute wins over lore; lore only covers boots whose cap was never set.
- PowerStoneReading strips a `9x`/`x9` prefix from the stone name with a literal (hidden read, not moved: unverified, harmless if absent).

### #505 (detail)
Not a pattern mismatch. The labels come from AuctionMarks.label (AuctionCompare, setting PERCENT_TEXT):
`+45%`, `-100`, `2.3x`, `999+`, `57x`, up to 4 to 5 characters. platform/item/ItemHooks.draw renders slot text at
full font size with no width limit: right-aligned at x+17-width (spills left into the neighbour slot when
wider than 16 px, about 3 characters), and for stacks with count > 1 at the top-left (spills right and sits
over the vanilla count). Neighbouring labels then run into each other (`909896x` is several labels side by side).
Fix belongs in platform (scale text down to fit 16 px, or clip) and/or AuctionMarks (shorter forms, for example
`3x`, `1k`, drop the `%`); not in my scope, left unchanged.

### Files changed
- features/items/src/main/java/.../SlotLabelPatterns.java
- features/items/src/main/java/.../SlotLabels.java
- features/items/src/main/java/.../PowerStonePatterns.java
- features/items/src/main/java/.../TuningPatterns.java
- features/items/src/test/java/.../SlotLabelPatternsTest.java
- features/items/src/test/java/.../SlotLabelsTest.java
- features/items/src/test/java/.../SlotLabelsReplayTest.java
- docs/game-state.md rows for rancher_speed, evolving_bonus, larva_harvests, upgrades_tab (removed), bestiary_kills (new), read_mp etc. need the lead's update (not edited).

## sacks, storage, minions, supercraft

Files audited: SackContentPatterns, StoragePatterns, MinionPatterns, MinionStorageReading, SupercraftPatterns;
hidden reads in Sack*, Storage*, Minion*, CraftedMinions, Supercraft*, QuickCraftGuard, ProductionEstimate,
PinBoard, PinList, CollectWatch, InventorySearch, ItemCompactor.

### Counts
- Patterns checked: 21 (sacks 5, storage 3, minion 5, minion storage 1, supercraft 7)
- OBSERVED claims confirmed: 15 of 15 (menu.sacks.gem_row needed a widening, menu.sacks.hub source note corrected)
- Fixed (regex or examples changed): 3 (tab.minions.entry, menu.sacks.gem_row, menu.crafted_minions.tier examples)
- Relabelled: 1 (menu.sacks.hub: source now names the files that actually show "Sack of Sacks"; "Sacks" has no reference)
- UNVERIFIED -> OBSERVED: 2 (menu.crafted_minions.tier, tab.minions.entry)
- Still UNVERIFIED: 4 (menu.minion.action_time, menu.minion.max_storage, lore.items.supercraft_short, menu.minion_storage.locked)
- Hidden game-text reads found: 4; moved: 0 (each is either covered by a pattern already or not game text; see below)

### Fixes
| key | what was wrong | reference file | change |
| --- | --- | --- | --- |
| tab.minions.entry | Required "<Name> Minion <tier>". Live tab rows have no word "Minion" ("1x Cobblestone XI [ACTIVE]"), so the minion helper's island status would read zero rows live. | Skyblocker skyblock/tabhud/widget/MinionWidget.java (MINION_PATTERN; its icon map is keyed by the bare name "Cobblestone", "Dark Oak") | " Minion" optional; a row without the "Nx" count must still contain " Minion" (lookahead), so "Tier III" and other stray lines never match. MinionStatus adds " Minion" back, so labels, triggers and alerts keep "Snow Minion XI". Live-form examples added; new MinionStatusTest case. |
| menu.sacks.gem_row | Gem counts took digits and commas only; SkyHanni's reader also takes k/M counts (`1.2k`). A rounded count would drop the whole gem row. | SkyHanni data/SackApi.kt (gemstone.count.colorless) | `have` uses the same VALUE form as `Stored:`; SackReading parses it through `scaled` and marks k/M counts approximate. New SackReadingTest case (example kept out of the catalogue because no reference has one). |
| menu.crafted_minions.tier | UNVERIFIED | Skyblocker profileviewer2/widgets/MinionWidget.java (rebuilds the in-game line as "✔ Tier I" / "✖ Tier II"); SkyOcean data/profile/MinionStorage.kt (counts "✔" lines on each Crafted Minions head) | OBSERVED, examples "✖ Tier II", "✔ Tier XII" added. |
| menu.sacks.hub | Source named Skyblocker SackOfSacksMenu.java for both titles; that file only has "sack of sacks" (case-insensitive equals). | Skyblocker radialMenu/menus/SackOfSacksMenu.java, SkyOcean config/features/inventory/Buttons.kt (/sacks opens "Sack of Sacks") | Comment says "Sacks" has no reference. Regex unchanged. |

Confirmed as they are (regex run against every reference REGEX-TEST):
menu.sacks.sack (SkyHanni SackApi.kt `^(?:.* Sack|Enchanted .* Sack)$`; ours also accepts a page suffix),
menu.sacks.stored (SkyHanni SackDisplay.kt storedPattern, SackApi.kt numPattern), menu.sacks.gem_name (SkyHanni
SackApi.kt gemstone.name.colorless, all 14 REGEX-TESTs are our examples), menu.storage.overview (Skyblocker
BackpackPreview.java STRORAGE_PATTERN, SkyOcean Buttons.kt "Storage"), menu.storage.ender_page (SkyHanni
StorageApi.kt, Skyblocker BackpackPreview.java ECHEST_PATTERN), menu.storage.backpack_page (SkyHanni StorageApi.kt
"Jumbo Backpack§r (Slot #2)" stripped = our example; Skyblocker BACKPACK_PATTERN), menu.minion.need_more (SkyHanni
MinionUpgradeHelper.kt, both REGEX-TESTs; it reads slot 50 lore with wrapped lines joined, as we do),
menu.items.recipe_title / supercraft_button / crafting_table_button / lore.items.supercraft_have /
lore.items.supercraft_amount (SkyHanni SuperCraftingInventory.kt and CraftMaterialCollector.kt, all REGEX-TESTs),
lore.items.recipe_locked (Skyblocker SupercraftReminder.java literal).

### Still UNVERIFIED (no reference mod reads these)
| key | feature | in-game step |
| --- | --- | --- |
| menu.minion.action_time | items.minion_helper, items.minion_storage | Open a placed minion; hover the minion info icon and the next-tier icon; check the lore line "Time Between Actions: 14s" (also a decimal one, e.g. 12.5s). |
| menu.minion.max_storage | items.minion_helper, items.minion_storage | Same minion menu; check "Max Storage: 64" / "Max Storage: 1,024" on the same icons. |
| lore.items.supercraft_short | items.supercraft_max | Open a recipe from the recipe book for something you lack materials for; hover Supercraft (slot 32); check the missing-material line ("✖ 12/32 Enchanted Cocoa Beans"). |
| menu.minion_storage.locked | items.minion_storage | Open a low-tier minion; hover a locked storage slot; note its exact name (harmless today: the reader also requires a SkyBlock id, which filler panes lack). |

### Hidden game-text reads (not moved)
- MinionMenuReading: `slot.name().endsWith(" " + roman(tier + 1))` picks the next-tier icon by its name, along with ItemPatterns.MINION_UPGRADE (lead's file). No reference names that slot (SkyHanni reads slot 50 by index). Needs the same playtest step as action_time.
- MinionStatus / MinionHelper: `widget.name().equals("Minions")`. The tab widget name is confirmed by SkyHanni data/model/TabWidget.kt (MINION "Minions: (?<used>\d+)/(?<max>\d+)") and Skyblocker MinionWidget.java (`super("Minions", ...)`).
- CraftedMinions.read: parses "(n/m)" from the title with indexOf. SkyHanni MinionCraftHelper.kt REGEX-TEST "(1/3) Crafted Minions" confirms the page prefix; the code finds it at either end.
- SackReading/StorageLayout `itemId().endsWith("_pane")`: vanilla item id, not game text.
- SackChanges/SackMessage/SackWatch/SackPins use api SackPatterns (shared, not in this area). QuickCraftGuard, PinList, SackFilter, PinBoard, InventorySearch, ItemCompactor, CollectWatch, ProductionEstimate: only player input, settings or our own data.

### For the lead (ItemPatterns.java, not edited)
- items.minion_id / tab.minions.slots: SkyHanni data/model/TabWidget.kt MINION confirms the "Minions: 20/25" header; MINION_SLOTS can become OBSERVED (source SkyHanni TabWidget.kt, Skyblocker MinionWidget.java uses widget.detail()).
- menu.items.storage_icon (PAGE_NAME): SkyOcean features/item/search/highlight/ItemHighlighter.kt ("Ender Chest Page (\d)", "Backpack Slot (\d+)") and SkyOcean features/item/lore/StoragePreview.kt confirm both names; can become OBSERVED. Skyblocker mixins/AbstractContainerScreenMixin.java FILLER_ITEMS shows the locked forms "Locked Page" and "Locked Backpack Slot 2".."18"; those correctly do not match PAGE_NAME, so StorageLayout.noPage treats them as no page.
- menu.minion.upgrade (MINION_UPGRADE): no reference found for the upgrade slot's name.

### Live risks
- Runes Sack items show per-level lines ("I: 12/64", SkyHanni SackApi.kt numPattern level group), not "Stored:", so sack contents reads nothing there (not wrong, just missing).
- Tab "Minions" widget only exists on the private island with the widget enabled in /tablist; rows past the visible limit become "...and N more" (Skyblocker handles that line), so counts can be partial.
- MinionStatus now accepts any "Nx <words> <roman>" row in the Minions widget; if Hypixel puts another such row there it would count as a minion.
- Gemstone Sack rows read lore lines after `strip()`; SkyHanni's examples have one leading space, which both forms handle.
- Sack titles with a page suffix "(2/3)" are accepted by us but no reference shows them; harmless if they never appear.

### Files changed
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/MinionPatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/MinionStatus.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/SackContentPatterns.java
- features/items/src/main/java/io/github/maltenn/skyblockultimate/features/items/SackReading.java
- features/items/src/test/java/io/github/maltenn/skyblockultimate/features/items/MinionStatusTest.java
- features/items/src/test/java/io/github/maltenn/skyblockultimate/features/items/SackReadingTest.java

## Gear and lore (loadouts, equipment, compactor, consume, enchant, salvage, anvil, wiki, cookie)

Evidence used besides the reference mods: the live recording `testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz`
(menu titles, item names, lore, tab footer) and Hypixel's own item data shipped in `sources/skysoft/.../item_list/items.json`
and `sources/neu-repo/items/*.json` (lore lines). Nothing was built with Gradle; changed files compile with javac against the
api/domain jars and every changed pattern's examples load (TextPattern validates them).

### Counts
- Patterns checked: 24 (LoadoutPatterns 6, EquipmentPatterns 3, CompactorPatterns 3, ConsumeHints 4, EnchantBlock 2,
  SalvagePatterns 2, AnvilPatterns 1, WikiTitles 3)
- OBSERVED/VERIFIED confirmed as they were: 12 (menu.loadout.locked, menu.loadout.equip_hint, menu.equipment.stats_title,
  item.equipment.type_line, chat.equipment.equipped, item.compactor.id, item.compactor.slot_field, items.enchant_entry,
  items.enchant_line, menu.ophelia, item.healing_viii_splash, items.wiki.pet, items.wiki.count)
- Fixed (regex, examples or reading code changed): 7 (menu.wardrobe.selector, menu.loadout.unused, item.consume.right_click,
  item.consume.on_use, item.consume.permanent, lore.items.exp_levels, item.compactor.active_field)
- UNVERIFIED -> OBSERVED/VERIFIED: 5 (menu.loadout.icon, menu.loadout.edit_hint, item.consume.on_use, item.consume.tag,
  item.consume.permanent)
- Still UNVERIFIED: 2 (items.wiki.progress; the PERSONAL_COMPACTOR_ACTIVE half of item.compactor.active_field)
- Hidden game-text reads found: 9, moved into a pattern: 1 (rest listed below with why)
- Logic fixes from reference behaviour (not regex): 5 (loadout equipped detection, renamed loadouts, wardrobe dye states,
  compactor active byte, Cookie Buff from the tab footer) plus 1 island-scope fix (equipment separate islands)

### Fixes
| key / place | what was wrong | reference | change |
| --- | --- | --- | --- |
| menu.loadout.edit_hint + SetBook | equipped loadout needed "Right-click to edit" present (our own, unverified idea) | SkyHanni LoadoutApi.kt (equipped = no "Left-click to equip!" and no customize hint) | EQUIPPED = has a loadout hint, no EQUIP line, not unused; EDIT relabelled VERIFIED (every icon in the recording has it) |
| menu.loadout.icon + SetBook | a renamed loadout ("Rename Loadout" exists in the edit menu, SkyHanni stores the icon's custom name) fails "Loadout N" and was dropped | SkyHanni LoadoutApi.kt, Skyblocker/Odin LoadoutKeybinds (icons by slot 14-16, 23-25, 32-34, 41-43) | fallback to slot index, number = (page-1)*12 + index + 1, only when the icon has a loadout hint; ICON relabelled VERIFIED (recording "Loadout 1".."Loadout 12") |
| menu.loadout.unused | full match failed if Hypixel adds words after "this loadout" | SkyHanni/SBO read it with find | allow trailing text `(?:[!.]| .*)?` |
| menu.wardrobe.selector + SetBook | states Ready/Empty/Locked are invented; only "Equipped" is in any reference; a multi-word state failed the regex | SkyHanni AbstractWardrobeApi.kt, Odin WardrobeKeybinds.kt, Skyblocker WardrobeKeybinds.java (lime dye equipped, gray ready, red locked) | state group allows spaces; unknown states fall back to the button dye; WornReader also takes the lime dye as equipped |
| item.consume.right_click | missed "Right-click to consume" (no "!"), "Hold and right-click to consume,", "... consume and/this item and" | Hypixel item data (Scornclaw Brew, Jerry Candy, Teleporter Pill), live recording | regex `(?:Hold and )?[Rr]ight-click to (?:consume|drink|eat)(?:[!,]|\b.*)?`, anchor "ight-click to "; left-click and menu "Click to consume!" stay excluded (not a use the guard sees) |
| item.consume.on_use | missed "Consumed on use!", "This item is consumed on use.", "... This item will be consumed on use." | Hypixel item data, live recording | `(?:.* )?[Cc]onsumed on use[.!]?`, anchor "onsumed on use" |
| item.consume.permanent | missed "Consume to ..." (Booster Cookie, cake packs, Moby-Duck, bread) and lower-case "consume this item to permanently gain:" | SkyHanni ItemUtilsTest.kt ("Consume to unwrap"), Hypixel item data | `[Cc]onsume (?:this item )?to .+`, anchor "onsume " |
| ConsumeHints.consumable | required each lore line to start with the anchor (anchor means "contains") | - | `contains` |
| lore.items.exp_levels + AnvilSlots | book cost found with a literal `startsWith("Apply Cost: ")` | SkyHanni XPInInventories.kt, live recording "Apply Cost: 25 Exp Levels" | named group `apply`, code checks the group; recorded examples added |
| item.compactor.active_field + CompactorReading | a compactor ignored PERSONAL_DELETOR_ACTIVE, so its on/off stayed unknown live | SkyHanni SkyBlockItemModifierUtils.getPersonalCompactorActive and Skyblocker CompactorDeletorPreview read PERSONAL_DELETOR_ACTIVE for both kinds | own byte wins, else the deletor byte; one test expectation changed from UNKNOWN to ON and a new test added |
| CookieAndBits | Cookie Buff read only from a "Cookie Buff" tab widget, which exists only if the player adds it in /tab; the live recording has it only in the tab footer | Skyblocker EffectWidget (footer "Cookie Buff\n<time>"), SkyHanni TabListReader / TextHelperTest ("Cookie Buff", "10 months, 19 days") | poll the footer every 20 ticks when no widget; `footerSeconds` with live and inactive tests |
| Equipment separate islands | setting compared raw Mod API mode, so "the_rift" never matched | Islands.id | both sides through Islands.id; stored context name unchanged |

### Still UNVERIFIED
| key | feature | in-game step |
| --- | --- | --- |
| items.wiki.progress | item wiki key (strips "(1/10)" from names) | hover a menu item with a "(x/y)" suffix (collection or commission item) and press the wiki key; check the page title |
| item.compactor.active_field (PERSONAL_COMPACTOR_ACTIVE) | compactor on/off | toggle a Personal Compactor on and off, `/sbu record`, check which NBT key changes |
| menu.wardrobe.selector states other than Equipped | wardrobe panel | open /wardrobe with an empty and a locked slot, `/sbu record`; read the slot button names and dyes |
| renamed loadout slot fallback | loadouts panel | rename a loadout (edit menu, Rename Loadout), reopen Loadouts, check the panel keeps its number |

### Notes for the lead (ItemPatterns keys read by these files)
- menu.loadout.label (`Helmet|Pet: value`): live recording has "Helmet: Groovy Helix Helmet ✦", "Pet: [Lvl 200] [132✦] Jade Dragon": can be VERIFIED.
- menu.items.equipment_sets: SkyHanni EquipmentWardrobeApi REGEX-TEST "(1/2) Equipment Sets" confirms the form.
- items.soulbound: recording has "* Co-op Soulbound *", "* Soulbound *". items.cookie.bits_cost: recording "5,000 Bits".
  items.cookie.duration_part: recording "Duration: 12d 10h 0m 0s" and footer "12 days, 10 hours". items.fuel.drill: Hypixel data "Fuel: 3,000/3k".
- items.fuel.pick (lore "Durability: x/y"): no reference and no such lore in Hypixel data or the recording; Skyblocker reads
  only NBT `pickonimbus_durability` (2000 when missing). Fuel.java already prefers the NBT; the lore pattern is likely dead.
  Our Fuel returns nothing for a pick without the NBT key where Skyblocker shows 2000/2000 (left as is, FuelTest asserts it).
- docs/game-state.md rows for menu.loadout.icon/edit_hint, item.consume.* need the new labels; LiveEvidence (domain) could
  add menu.loadout.icon, menu.loadout.edit_hint, menu.loadout.equip_hint, item.consume.* if LiveRecordingsTest covers feature patterns.

### Hidden game-text reads (not moved, why)
- SetBook `value.equals("None")`: value of a matched menu.loadout.label line (recording shows "None"); a constant inside a parsed field.
- WikiTitles.clean: strips § codes, ✪ ★ ➊-➎ star glyphs, "✔ "/"✖ " prefixes, "glass pane" fillers: name cleanup, not a recognised line.
- CookieAndBits `WIDGET = "Cookie Buff"`: tab widget/footer header, same string as domain tab.known_widget and SkyHanni TabListReader "Cookie Buff".
- SalvageVerdict `"DUNGEON ITEM"`, UpgradeAudit `"DUNGEON "`, EnchantTable `type.contains("PICKAXE"...)`, Fuel `type.equals("DRILL")`: compare the domain item type (from the rarity line, read by domain), not raw text.
- WornReader `group("state").equals("Equipped")`: group of the selector pattern.
- EnchantBlock `split(", ")`: splits a line already matched by items.enchant_line.
- AnvilSlots `startsWith("Apply Cost: ")`: moved into the pattern (group `apply`).

### Live risks
- Loadout equipped state: the recording shows all 12 icons with "Left-click to equip!", so no equipped icon was ever seen; detection follows SkyHanni only.
- Wardrobe states: only "Slot N: Equipped" is proven; the dye fallback assumes 26.4 item ids minecraft:lime_dye / gray_dye / red_dye.
- Consume guard: anything with "Consume to ..." in lore is now guarded (Booster Cookie, cake packs); a menu-only "Click to consume!" is not.
- Cookie footer: Hypixel can hide the footer section during events; widget still wins when added.
- Equipment chat "You equipped a X!" matches the held item by name (SBO does the same); a reforge rename between hold and chat misses.
- items.enchant_line matches many plain description lines ("Personal Combat Compactor 4000"); EnchantBlock only starts a block on a line whose name maps to a real enchant id.

### Files changed (not committed)
features/items/src/main/java/.../items/: LoadoutPatterns.java, SetBook.java, WornReader.java, ConsumeHints.java,
AnvilPatterns.java, AnvilSlots.java, CompactorPatterns.java, CompactorReading.java, CookieAndBits.java, Equipment.java
features/items/src/test/java/.../items/: SetBookTest.java, ConsumeHintsTest.java, CompactorReadingTest.java, ItemsTest.java

## Cross-area notes for the lead

- `docs/game-state.md` rows need updating for: rancher_speed, evolving_bonus, larva_harvests, upgrades_tab (removed),
  bestiary_kills (new), read_mp, menu.loadout.*, item.consume.*, tab.minions.*, the new VERIFIED/OBSERVED labels above.
- Shared api `EssencePatterns.LABEL` ("Cost:?") misses SkyHanni's "Costs" / "Cost to unlock:" forms (NPC shops); not changed.
- Test: `./gradlew :features:items:test -PskipPlatform --no-daemon` with the Java 25 JDK: BUILD SUCCESSFUL, 805 tests, 0 failures.
