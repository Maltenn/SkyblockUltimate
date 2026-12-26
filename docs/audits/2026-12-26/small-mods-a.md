# Batch 8 study, part A

Mods read (in `G:\SkyblockUltimate\sources`): modern-warp-menu, skyblock-pv, enhanced-skyrecipes, bazaar-utils, btrbz,
marketguard, skycofl, firmament, loshtils, better-together. Read only; nothing was run or copied.

How ours was searched: all 15 language files under `platform/src/main/re`sources/assets/sbu_*/lang/en_us.json` joined
into one text (8,610 lines) and searched by meaning; then `docs/parity.md`, `docs/better-than.md`,
`docs/audits/options/*.md`, `docs/everyday.md`, `docs/prices.md`, `docs/research/hypixel-rules.md`.

Short answer: one thing is worth a batch, and it needs a yes from Marc first. Four of these mods (BtrBz, Bazaar Utils,
MarketGuard, SkyCofl) are already named in `docs/better-than.md` and their ideas are built.

## Licences

| Mod | Licence | Code and data usable |
| --- | --- | --- |
| modern-warp-menu | MIT | yes (its island pictures come from Fancy Warp Menu; their terms not checked, draw our own) |
| skyblock-pv | custom ("SkyBlockPv License v1.1") | ideas only |
| enhanced-skyrecipes | GPL-3.0 | ideas only |
| bazaar-utils | CC-BY-NC-4.0 | ideas only |
| btrbz | LGPL-3.0 | yes |
| marketguard | GPL-3.0 | ideas only |
| skycofl | AGPL-3.0 | ideas only |
| firmament | GPL-3.0-or-later | ideas only |
| loshtils | CC0-1.0 | ideas only (not on our list of four) |
| better-together | MIT | yes |

## Worth building

| Feature | Mod | Who gains, how often | How ours could be better | Effort | Where in our code | Proof that we lack it |
| --- | --- | --- | --- | --- | --- | --- |
| **Warp picture**: one screen with every island and its warps as buttons, in place of (or beside) the Fast Travel chest and on a key | Modern Warp Menu (MIT; `data/layout/*.java`, `layouts/layout.json`, 11 settings: island labels, hide unobtainable warps, show Jerry island only in season, button back to the normal menu, Rift layout) | Everyone, many times a day. It helps most the players who do not know warp names, which is exactly who our `/crypt` shortcuts, wheel and menu buttons do not reach | Locked warps greyed with what their scroll costs and where it comes from (`warp_alias.locked` already knows), the warp nearest to the current guide target marked (`world.warp_suggest`), event hints on islands (Hoppity places left, weather, Jerry season), our three looks, search by typing, one click sends one `/warp` through `CommandSend`. Shows no players, mobs or positions, so it is a menu, not a minimap | M | New feature in `features/everyday` next to `Radial.java`; destinations and locks from `domain/.../command/WarpCatalog.java` and `warps.csv`; screen through `api.ui`; add to `CritiqueSheets` | Settings searched for `warp (menu\|map)`, `island map`, `fast travel`: only `world.hoppity_eggs.warp_count`. All 12 features with "warp" in the id read: aliases, wheel, menu buttons, suggestions, pest key, none is a picture of islands. `docs/parity.md`, `better-than.md`, `audits/options`: 0 hits for `fancy warp`, `warp map`, `warp menu` |

Doubt on that row: an earlier study (`rivals-a.md`, item 5 `world-map`) put this under a full island
map and said "ask Marc" because Hypixel names minimaps as disallowed. The warp half alone has no such problem, but it
was not split off there, so Marc has not said yes to it. We also already have five ways to warp; this is the sixth.

## Small, not worth a batch

- **Cheapest SkyBlock XP in one list** (Loshtils `/ltxp`: missing tasks sorted by coins per XP, with a budget line).
  Real gap: `docs/everyday.md` line 2611 says finding the cheapest XP is outside `everyday.level_tasks`, and coins per
  XP exists only per feature (Museum, accessories, minion crafts). Not in the table because the earlier study
  (`new-ideas.md` line 107) already held it for Lucas, and Loshtils gets its numbers with the player's own API key,
  which `hypixel-rules.md` rules out; ours would have to work from opened menus only. Effort M if Lucas agrees.
- **Picture preview for chat links** (Firmament `chat/ChatLinks.kt`, four allowed hosts). Ours: `chat.click_target`
  shows where a link goes, no picture; settings searched for `image`, `link preview`, `imgur`: only screenshots.
  Already raised in `rivals-a.md` item 16 and left for Marc: loading a stranger's link shows the player's IP address.
- **Recipe search by numbers** (SkyRecipes: `damage>100 rarity:legendary type:sword`, phrases, regex). Our recipe book
  searches names, ids, kinds and mobs; menu search has value filters. Few players would type this.
- **Nicknames in the recipe book** (SkyRecipes: `aote`, `gdrag`, `valk`). Menu search already takes initials
  (`aotv`, `hpb`); whether `/sbu recipe` does was not checked beyond "prefix matches first". An S fix if not.
- **Auction flips in the flip tracker** (MarketGuard `profittracker/TrackedAuctionPosition`). `items.bazaar_flip` is
  Bazaar only; settings searched for `auction.*(profit|flip)`, `bought.*sold`: 0. Only flippers gain.
- **Liquidity alerts** (BtrBz: tell me when N items can be bought at once under a price). `better-than.md` line 118
  already lists it as BtrBz's; `items.price_alerts` has price and market conditions. Rare need.
- **Session card as a picture** (Loshtils `SessionCard`: PNG of the session's kills, profit and drops for Discord).
  Settings searched for `session (card|summary)`: 0. Nice, but few would use it; Earnings shows the same numbers.
- **Blaze fight report** (Loshtils `FightAnalyzer`: time on the wrong dagger, reaction time, a ghost of the best
  kill). Blaze slayer only, and its text would need a recording.
- **Own slayer boss without the "Spawned by" tag** (Loshtils `SpawnLock`; its comment says Hypixel is removing the
  tag). Not checked against the game; worth a look in the next recording, not a feature.
- **No hurt tilt, hide the off hand** (Firmament Fixes). The game has its own Damage Tilt slider; the off hand is a
  look few would miss. Settings searched for `hurt cam`, `damage tilt`, `off.?hand`: 0.

Dropped by the rules of the brief:
- **Other players' profiles** (`/pv <name>`, the Party Finder "open profile" line, click a name in chat; Loshtils
  `/ltxp <player>`): needs a keyed API or a proxy; `hypixel-rules.md` section 3 says features must not assume it.
- **Better Together** (Mineshaft queues and invites) and **SkyCofl** flips, lore prices and info displays: a server.
- **Firmament texture packs** (`firmskyblock:` models, armor and block re-texturing): `docs/architecture.md` line 623
  decided on Catharsis-compatible packs instead.
- **Wardrobe number keys, slot binding** (Firmament, Loshtils `SlotBinding`), **auto sprint**: clicks or movement made
  for the player; `audits/options/inventory.md` "Deliberately not taken" and `docs/mods/Skysoft.md` line 147.
- **Bazaar Utils buttons that open the sign filled in, "automatically open the Bazaar" on outbid**: acts by itself.
  Ours fills the sign on Tab (`items.bazaar_quantity`).
- **Loshtils AH sniper**, PronounDB, developer capes, theme files: out of scope or cosmetic.

## Looked at and already ours

- **modern-warp-menu**: warp completion and aliases (`chat.autocomplete`, `everyday.warp_alias`), locked warps explained, `/warp` suggestions; only the picture itself is missing (table).
- **skyblock-pv**: own profile pages for skills, combat, gear, inventory, wardrobe, accessories, Museum, Bestiary, Garden, Minions and net worth (`everyday.profile`, `/sbu pv`), built from opened menus.
- **enhanced-skyrecipes**: crafting, Forge, NPC shop, Kat and mob drop recipes with search, uses and sources (`items.recipe_book`, `items.recipes`), NPC waypoint from a shop recipe, reforge advice (`items.reforge`), essence costs (`items.essence`), mutations (`garden.mutations`), shard fusion (`foraging.fusion`), calculator in chat and signs.
- **bazaar-utils**: amount presets and max (`items.bazaar_quantity`), pins (`items.bazaar_pins`), bulk sell warning (`items.bulk_sell`), order status and outbid or filled notices (`items.bazaar_watch`), daily limit (`items.bazaar_limit`), flip price help (`items.bazaar_flip`, `BazaarTax`), price history (`items.bazaar_graph`, `items.price_history`), stash lines (`everyday.chat_compact`).
- **btrbz**: order card outside the Bazaar, queue and fill time (`items.bazaar_fill`), order book and spread (`items.bazaar_graph`), price alerts with history (`items.price_alerts`), order check (`items.order_guard`), canceled orders (`items.bazaar_reorder`), essence shop cost, order value panel, daily limit, hidden order chat lines (`chat_filter.order_setup`).
- **marketguard**: BIN far from the market, both buying and listing (`items.ah_compare`, `items.ah_undercut`), trade value and warning (`items.trade_value`), Forge and minion profit (`mining.forge`, `items.minion_storage`), Bazaar flip profit.
- **skycofl**: sell and BIN protection, Bazaar chart, trade value, cookie warning (`everyday.bits`); the rest comes from its server.
- **firmament**: item list and recipes, NPC waypoints (`/sbu area`), storage overlay (`items.storage`), crafting overlay (`items.crafting_helper`), keep cursor (`menus.keep_cursor`), slot locks, Fairy Souls, HUD editor, copy chat, party commands, `/join`-style shortcuts, Diana guesses, Carnival, Century Raffle, Shiny Pigs, composter mute, menu buttons (`everyday.quicknav`), item hotkeys, rarity backgrounds, junk marks, missing enchantments (`items.upgrade_audit`), pet card, creation date (`items.details`), Block Zapper (`items.wand_preview`), Etherwarp, key combinations and wheel, commissions, pickaxe ability, drill fuel, Pristine profit, timers, waypoints, chat peek, hidden recipe book, status icons, ping and FPS cards.
- **loshtils**: slayer boss card, kill timer and best (`combat.slayer_best`), effects, quiver, loadouts, slayer tracker, chat filters, miniboss alert, settings packs (`/sbu pack`), SkyBlock XP left (`everyday.level_tasks`), Bazaar flips after tax, zoom key (`everyday.zoom`), fire overlay (`performance.fire`), chat tabs, server lag (`everyday.connection`), Kuudra tracker.
- **better-together**: nothing without its server; shaft type and corpses are in our Glacite Mineshaft features.
