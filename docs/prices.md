# Items and prices

How the mod reads SkyBlock items and prices them (milestone 2). Code: `api.item`, `api.price`,
`domain.item.ItemReader`, `core.price`, `core.item.{TooltipRegistry,SlotOverlayRegistry}`,
`platform.item`; features in `features/items`.

## Reading items

Hypixel keeps an item's identity in its custom data (`minecraft:custom_data`, the old
`ExtraAttributes`). The platform converts that NBT to plain values and `ItemReader` builds a
`SkyblockItem`: id, uuid, rarity and type (from the last lore line, also when recombobulated),
reforge (`modifier`), stars (`upgrade_level`, older `dungeon_item_level`), Hot Potato Books,
Art of War, enchantments, gems and unlocked gem slots, pet data (`petInfo`, a JSON string) and
every other field as `attributes`. Results are cached per stack, so a slot drawn every frame is
read once.

## Prices (`Prices` service)

| Price | Source | Refresh |
| --- | --- | --- |
| Bazaar instant buy and sell | Hypixel's keyless `api.hypixel.net/v2/skyblock/bazaar` (`quick_status`) | every 5 min, only while on SkyBlock |
| NPC sell price | Hypixel's keyless item list (`npc_sell_price`), already loaded for item icons | daily |
| Lowest BIN | `SkyblockUltimate-Data`, release `prices`, file `lowest_bin.json` | every 10 min, only while on SkyBlock |

**Lowest BIN (decided by Marc 2026-12-14):** the data repository computes it, so players download
one small file instead of the whole auction list and we depend on no third party. Its workflow
`prices.yml` reads every page of Hypixel's public auction list every 15 minutes, keeps the
lowest BIN per item (per single item for stacks) and replaces the release asset. The file is
display data only and is not signed; a broken file just means no lowest BIN lines.

Everything is cached on disk (`.minecraft/skyblockultimate/prices/`), so prices show right after
joining. `/sbu status` shows when each source last updated.

**Price keys** (`Prices.priceKey`, shared with the data repository's script): the SkyBlock id;
enchanted books with one enchantment `ENCHANTMENT_<NAME>_<LEVEL>` (also the Bazaar product id);
pets `<TYPE>;<tier index>` (COMMON 0 to MYTHIC 5); runes `<NAME>_RUNE;<level>`; potions
`POTION_<NAME>;<level>`. `Prices.value(item)` is the Bazaar sell price, else lowest BIN, else NPC.

## Tooltips and slot overlays

`Tooltips.add(owner, item -> lines)` appends lines under SkyBlock item tooltips.
`SlotOverlays.add(owner, (item, menu) -> decoration)` puts a short text (bottom right, or top left
on stacks) or a colour tint on slots of container screens; answers are cached per item and menu
and refreshed once a second. A provider that throws is reported against its feature and skipped.

## Features (`features/items`)

| Feature | Shows | Settings (`items.*`) |
| --- | --- | --- |
| `items.price_tooltips` | Bazaar buy/sell, lowest BIN, NPC, per item and per stack | `price_tooltips.bazaar`, `.lowest_bin`, `.npc`, `.stack` |
| `items.slot_text` | Pet level, dungeon stars (master stars in red), book level, minion tier, potion level, New Year Cake year | `slot_text.<kind>` |
| `items.upgrade_audit` | "Missing: Recombobulator, Reforge, 5 Fuming Potato Books, The Art of War, 3 stars, 1 empty gem slot" on weapons, armour and accessories | feature switch |
| `items.cookie_bits` | HUD: Bits and Cookie Buff time left (value `cookie.seconds_left`); in the Bits shop, coins per Bit | feature switch |

Unverified wording (needs an `/sbu record`): the Cookie Buff tab widget lines and the
`Cost` / `N Bits` lore in the Bits shop.
