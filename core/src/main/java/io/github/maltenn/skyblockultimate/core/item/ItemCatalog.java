package io.github.maltenn.skyblockultimate.core.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.GearFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemNeed;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.data.JsonRows;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The appearance of every SkyBlock item, by SkyBlock id ({@code ASPECT_OF_THE_END}). Immutable,
 * so any thread may read it.
 *
 * <p>Parsed from Hypixel's keyless {@code /v2/resources/skyblock/items} answer: an {@code items}
 * array whose entries carry {@code id}, a 1.8 {@code material} name, an optional
 * {@code durability}, a player-head {@code skin} (an object with {@code value}, or the value as a
 * string), a leather {@code color} as {@code "r,g,b"}, an optional {@code glowing} flag and, for items
 * with art in Hypixel's own resource pack, its {@code item_model} (as SkyHanni and SBO read it). The
 * parser is lenient: an entry it cannot read is skipped and counted, never fatal.
 */
public final class ItemCatalog {
    public static final ItemCatalog EMPTY = new ItemCatalog(
            Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), new Upgrades(), 0, 0);

    /** Nothing on SkyBlock sells for ten trillion; a number above it is damage, and would drown every total. */
    private static final double MOST_COINS = 1e13;

    static final int AUCTION_YES = 1, AUCTION_NO = 2, TRADE_YES = 4, TRADE_NO = 8, SALVAGEABLE = 16, SOLO = 32, COOP = 64,
            CONVERTS = 128;

    private final Map<String, ItemAppearance> items;
    private final Map<String, String> byTexture;
    private final Map<String, Double> npcPrices;
    private final Map<String, Double> motesPrices;
    private final Map<String, String> names;
    final Map<String, List<List<UpgradeCost>>> stars;
    final Map<String, List<UpgradeCost>> salvages;
    /** The bits above, only for items with one: about 700 of 6,000. */
    private final Map<String, Byte> flags;
    final Map<String, Integer> catacombs;
    final Map<String, List<ItemNeed>> needs;
    private final Map<String, String> sources;
    final Map<String, Map<String, List<UpgradeCost>>> gemSlots;
    final Map<String, Prestige> prestiges;
    final Map<String, CatalogFacts> facts;
    final Map<String, GearFacts> gear;
    final Map<String, String> previous;
    final List<MuseumEntry> memberships;
    final Map<String, MuseumEntry> museum;
    private final long lastUpdated;
    private final int skipped;
    private volatile Map<String, List<String>> byName;
    private volatile Map<String, Integer> colors;
    private final Comparator<String> likelier = Comparator.comparing(
                    (String id) -> id.startsWith("BUILDER_") || id.startsWith("STARRED_"))
            .thenComparing(id -> npcSellPrice(id).orElse(0) <= 0).thenComparing(id -> flag(id, SOLO | COOP))
            .thenComparing(Comparator.naturalOrder());

    private ItemCatalog(Map<String, ItemAppearance> items, Map<String, Double> npcPrices,
                        Map<String, Double> motesPrices, Map<String, String> names,
                        Map<String, String> textures, Upgrades upgrades, long lastUpdated, int skipped) {
        this.items = items;
        byTexture = Map.copyOf(textures);
        this.npcPrices = npcPrices;
        this.names = names;
        this.motesPrices = Map.copyOf(motesPrices);
        this.lastUpdated = lastUpdated;
        stars = Map.copyOf(upgrades.stars);
        salvages = Map.copyOf(upgrades.salvages);
        flags = Map.copyOf(upgrades.flags);
        catacombs = Map.copyOf(upgrades.catacombs);
        needs = Map.copyOf(upgrades.needs);
        sources = Map.copyOf(upgrades.sources);
        gemSlots = Map.copyOf(upgrades.gemSlots);
        prestiges = Map.copyOf(upgrades.prestiges);
        memberships = List.copyOf(upgrades.memberships);
        Map<String, MuseumEntry> index = new HashMap<>();
        for (var entry : memberships) {
            index.putIfAbsent(entry.id(), entry);
            entry.mapped().forEach(alias -> index.putIfAbsent(alias, entry));
        }
        museum = Map.copyOf(index);
        facts = Map.copyOf(upgrades.facts);
        gear = Map.copyOf(upgrades.gear);
        previous = Map.copyOf(upgrades.previous);
        this.skipped = skipped + upgrades.skipped;
    }

    /** The usual color of every leather piece, by id. Collected when somebody asks, which few do. */
    Map<String, Integer> colors() {
        var known = colors;
        if (known == null) {
            var all = new HashMap<String, Integer>();
            // The list also names a color for a few pieces of chain and diamond, which never show it.
            items.forEach((id, look) -> look.dyeColor().ifPresent(rgb -> {
                if (look.item().startsWith("minecraft:leather_")) all.put(id, rgb);
            }));
            colors = known = Map.copyOf(all);
        }
        return known;
    }

    public static ItemCatalog parse(byte[] json) throws DataFormatException {
        Map<String, ItemAppearance> items = new HashMap<>(8192);
        Map<String, Double> npcPrices = new HashMap<>();
        Map<String, Double> motesPrices = new HashMap<>();
        Map<String, String> names = new HashMap<>(8192);
        Map<String, String> textures = new HashMap<>();
        Upgrades upgrades = new Upgrades();
        int[] skipped = {0};
        JsonObject root = JsonRows.read(json, "item list", "items", (none, entry) -> {
            try {
                if (!entry.isJsonObject()) {
                    skipped[0]++;
                    return;
                }
                JsonObject item = entry.getAsJsonObject();
                String id = string(item, "id");
                String material = string(item, "material");
                if (id == null || id.isBlank() || material == null || material.isBlank()) {
                    skipped[0]++;
                    return;
                }
                int durability = item.has("durability") && item.get("durability").isJsonPrimitive()
                        ? item.get("durability").getAsInt() : 0;
                String modern = LegacyMaterials.modernId(material, durability);
                Optional<String> skin = skin(item);
                if (skin.isPresent() && !modern.equals("minecraft:player_head")) {
                    // A skin only shows on a player head; some entries carry one with another material.
                    modern = "minecraft:player_head";
                }
                // Interned: the price tables, the recipes and the features' own lists name the same items.
                String key = id.toUpperCase(Locale.ROOT).intern();
                if (modern.equals(ItemStandIns.PAPER)) modern = ItemStandIns.of(key, string(item, "category"));
                items.put(key, upgrades.one(new ItemAppearance(modern.intern(), skin, color(string(item, "color")),
                        bool(item, "glowing"), model(string(item, "item_model")))));
                // Some head skins are shared (Overflux and the Dungeon Master Key). For a
                // stand, prefer a deployable to a generic item regardless of catalogue order.
                skin.flatMap(ItemCatalog::textureHash).ifPresent(hash -> {
                    if ("DEPLOYABLE".equals(string(item, "category"))) {
                        textures.put(hash, key);
                    } else {
                        textures.putIfAbsent(hash, key);
                    }
                });
                upgrades.read(key, item);
                double npc = price(item.get("npc_sell_price"));
                if (npc > 0) {
                    npcPrices.put(key, npc);
                }
                double motes = price(item.get("motes_sell_price"));
                if (motes > 0) {
                    motesPrices.put(key, motes);
                }
                String name = string(item, "name");
                if (name != null && !name.isBlank()) {
                    names.put(key, name.replaceAll("\u00a7.", ""));
                }
            } catch (RuntimeException e) {
                skipped[0]++;
            }
        });
        if (root.has("success") && !bool(root, "success")) {
            throw new DataFormatException("item list answered success=false");
        }
        if (!root.has("items") || !root.get("items").isJsonArray()) {
            throw new DataFormatException("item list has no items array");
        }
        long lastUpdated = root.get("lastUpdated") instanceof JsonPrimitive when && when.isNumber() ? when.getAsLong() : 0;
        return new ItemCatalog(Map.copyOf(items), Map.copyOf(npcPrices), motesPrices, Map.copyOf(names), textures,
                upgrades, lastUpdated, skipped[0]);
    }

    /** A price that can be one, else 0. */
    private static double price(JsonElement value) {
        if (!(value instanceof JsonPrimitive number) || !number.isNumber()) return 0;
        double coins = number.getAsDouble();
        return coins > 0 && coins <= MOST_COINS ? coins : 0;
    }

    private static final class Upgrades {
        final Map<String, List<List<UpgradeCost>>> stars = new HashMap<>();
        final Map<String, List<UpgradeCost>> salvages = new HashMap<>();
        final Map<String, Byte> flags = new HashMap<>();
        final Map<String, Integer> catacombs = new HashMap<>();
        final Map<String, List<ItemNeed>> needs = new HashMap<>();
        final Map<String, String> sources = new HashMap<>();
        final Map<String, Map<String, List<UpgradeCost>>> gemSlots = new HashMap<>();
        final Map<String, Prestige> prestiges = new HashMap<>();
        final Map<String, CatalogFacts> facts = new HashMap<>();
        final Map<String, GearFacts> gear = new HashMap<>();
        final Map<String, String> previous = new HashMap<>();
        int skipped;

        final List<MuseumEntry> memberships = new ArrayList<>();
        /** Most stars and gem slots cost the same as many others, and most items look like many others. */
        private final Map<Object, Object> known = new HashMap<>();

        /** The first of all equal ones, for values that never change. */
        @SuppressWarnings("unchecked")
        <T> T one(T value) {
            Object first = known.putIfAbsent(value, value);
            return first == null ? value : (T) first;
        }

        private void museum(String id, JsonObject item) {
            boolean bound = item.has("soulbound") && !"false".equals(string(item, "soulbound"));
            if (!item.has("museum_data")) {
                if (bool(item, "museum")) {
                    memberships.add(new MuseumEntry(id, "", "", 0, Optional.empty(), Optional.empty(),
                            List.of(), true, bound));
                }
                return;
            }
            JsonObject data = item.getAsJsonObject("museum_data");
            JsonObject parents = data.getAsJsonObject("parent");
            JsonObject sets = data.getAsJsonObject("armor_set_donation_xp");
            List<String> mapped = new ArrayList<>();
            if (data.has("mapped_item_ids")) {
                data.getAsJsonArray("mapped_item_ids").forEach(value -> mapped.add(value.getAsString()));
            }
            for (String key : sets == null ? List.of(id) : sets.keySet()) {
                int xp = (sets == null ? data.get("donation_xp") : sets.get(key)).getAsInt();
                memberships.add(new MuseumEntry(id, data.get("category").getAsString().intern(),
                        Optional.ofNullable(string(data, "game_stage")).map(String::intern).orElse(""), xp,
                        sets == null ? Optional.empty() : Optional.of(key),
                        Optional.ofNullable(parents == null ? null : string(parents, key)), mapped, false, bound));
            }
        }

        private void flags(String key, JsonObject item) {
            int bits = switch (truth(item, "can_auction")) {
                case Boolean yes -> yes ? AUCTION_YES : AUCTION_NO;
                case null -> 0;
            };
            bits |= switch (truth(item, "can_trade")) {
                case Boolean yes -> yes ? TRADE_YES : TRADE_NO;
                case null -> 0;
            };
            // A false (gold and diamond boss heads have one for rarity) is not taken as "cannot be salvaged".
            if (Boolean.TRUE.equals(truth(item, "salvageable_from_recipe"))
                    || Boolean.TRUE.equals(truth(item, "rarity_salvageable"))
                    || item.get("salvages") instanceof JsonArray returns && !returns.isEmpty()
                    || item.get("salvage") instanceof JsonObject one && !one.isEmpty()) {
                bits |= SALVAGEABLE;
            }
            if (item.get("soulbound") instanceof JsonPrimitive bound) {
                bits |= switch (bound.getAsString()) {
                    case "SOLO" -> SOLO;
                    case "COOP" -> COOP;
                    default -> 0;
                };
            }
            // {@code "dungeon_item_conversion_cost":{"essence_type":"SPIDER","amount":30}}: Malik makes it a dungeon item.
            if (item.get("dungeon_item_conversion_cost") instanceof JsonObject) bits |= CONVERTS;
            if (bits != 0) flags.put(key, (byte) bits);
        }

        /** Only a real JSON true or false: anything else stays unknown. */
        private static Boolean truth(JsonObject item, String field) {
            return item.get(field) instanceof JsonPrimitive value && value.isBoolean() ? value.getAsBoolean() : null;
        }

        /** {@code "salvage":{"item_id":"FIRE_SOUL","amount":12}}, the older form with one return and no type. */
        private void salvage(String key, JsonElement one) {
            try {
                String product = id(one.getAsJsonObject(), "item_id");
                int amount = one.getAsJsonObject().getAsJsonPrimitive("amount").getAsBigDecimal().intValueExact();
                if (product != null && amount > 0) {
                    salvages.putIfAbsent(key, List.of(new UpgradeCost(UpgradeCost.Kind.ITEM, product, amount)));
                    return;
                }
            } catch (RuntimeException malformed) {
                // Counted below.
            }
            skipped++;
        }

        /** {@code "catacombs_requirements":[{"type":"DUNGEON_SKILL","dungeon_type":"CATACOMBS","level":12}]}. */
        private void catacombs(String key, JsonElement requirements) {
            if (!(requirements instanceof JsonArray list)) return;
            for (JsonElement entry : list) {
                if (entry instanceof JsonObject one && "DUNGEON_SKILL".equals(string(one, "type"))
                        && one.get("level") instanceof JsonPrimitive level && level.isNumber()
                        && level.getAsInt() > 0 && level.getAsInt() <= 50) {
                    catacombs.merge(key, level.getAsInt(), Math::max);
                }
            }
        }

        /**
         * {@code "requirements":[{"type":"SLAYER","slayer_boss_type":"zombie","level":3}]}: a type, one or two words that say
         * of what, and a level or tier.
         */
        private void needs(String key, JsonElement requirements) {
            if (!(requirements instanceof JsonArray list)) return;
            var result = new ArrayList<ItemNeed>();
            for (JsonElement entry : list) {
                if (!(entry instanceof JsonObject one) || string(one, "type") == null) continue;
                String what = Stream.of("slayer_boss_type", "skill", "trophy_type", "dungeon_type", "collection", "faction", "kuudra_tier",
                        "reward").map(field -> string(one, field)).filter(Objects::nonNull).collect(Collectors.joining(" "));
                int level = Stream.of("level", "tier", "reputation").map(one::get)
                        .filter(value -> value instanceof JsonPrimitive number && number.isNumber()).mapToInt(JsonElement::getAsInt).findFirst().orElse(0);
                result.add(one(new ItemNeed(string(one, "type").intern(), what.intern(), level)));
            }
            if (!result.isEmpty()) needs.put(key, one(List.copyOf(result)));
        }

        void read(String key, JsonObject item) {
            flags(key, item);
            needs(key, item.get("requirements"));
            if (string(item, "obtainment") != null && "ACCESSORY".equals(string(item, "category"))) sources.put(key, string(item, "obtainment"));
            catacombs(key, item.get("catacombs_requirements"));
            if (item.has("salvages")) {
                var returns = costs(item.get("salvages"));
                if (!returns.isEmpty()) salvages.put(key, returns);
            }
            if (item.has("salvage")) salvage(key, item.get("salvage"));
            try {
                museum(key, item);
            } catch (RuntimeException malformedMuseumData) {
                skipped++;
            }
            String category = string(item, "category");
            if (category != null) {
                facts.put(key, one(new CatalogFacts(category.intern(),
                        Optional.ofNullable(string(item, "tier")).flatMap(Rarity::parse),
                        Optional.ofNullable(string(item, "origin")), bool(item, "rift_transferrable"),
                        Optional.ofNullable(string(item, "can_recombobulate")).map(Boolean::valueOf))));
            }
            GearList.read(key, item, needs.getOrDefault(key, List.of())).ifPresent(known -> gear.put(key, known));
            JsonElement levels = item.get("upgrade_costs");
            if (levels != null && levels.isJsonArray()) {
                List<List<UpgradeCost>> rows = new ArrayList<>();
                for (JsonElement level : levels.getAsJsonArray()) {
                    // Preserve star indices even if an entire row is unreadable.
                    rows.add(costs(level));
                }
                stars.put(key, one(List.copyOf(rows)));
            } else if (levels != null) {
                skipped++;
            }
            gemSlots(key, item.get("gemstone_slots"));
            JsonElement tier = item.get("prestige");
            if (tier != null) {
                JsonObject obj = tier.isJsonObject() ? tier.getAsJsonObject() : new JsonObject();
                String next = id(obj, "item_id");
                if (next == null || !obj.has("costs") || !obj.get("costs").isJsonArray()) {
                    skipped++;
                    return;
                }
                prestiges.put(key, new Prestige(next, costs(obj.get("costs"))));
                previous.put(next, key);
            }
        }

        /**
         * {@code [{"slot_type":"SAPPHIRE","costs":[{"type":"COINS","coins":250000},{"type":"ITEM",
         * "item_id":"FLAWLESS_SAPPHIRE_GEM","amount":4}]}]}. Item data numbers slots of one type in this order.
         */
        private void gemSlots(String key, JsonElement slots) {
            if (slots == null) return;
            if (!slots.isJsonArray()) {
                skipped++;
                return;
            }
            Map<String, Integer> seen = new HashMap<>();
            Map<String, List<UpgradeCost>> result = new HashMap<>();
            for (JsonElement entry : slots.getAsJsonArray()) {
                String type = entry.isJsonObject() ? id(entry.getAsJsonObject(), "slot_type") : null;
                if (type == null) {
                    // Without its type the numbers of later slots are unknown too.
                    skipped++;
                    return;
                }
                JsonElement costs = entry.getAsJsonObject().get("costs");
                boolean free = costs == null || costs.isJsonArray() && costs.getAsJsonArray().isEmpty();
                List<UpgradeCost> paid = free ? List.of() : costs(costs);
                String slot = (type + "_" + (seen.merge(type, 1, Integer::sum) - 1)).intern();
                // A cost read only in part would look cheap, so such a slot stays unknown.
                if (free || costs.isJsonArray() && paid.size() == costs.getAsJsonArray().size()) {
                    result.put(slot, paid);
                }
            }
            this.gemSlots.put(key, one(Map.copyOf(result)));
        }

        private List<UpgradeCost> costs(JsonElement row) {
            if (!row.isJsonArray() || row.getAsJsonArray().isEmpty()) {
                skipped++;
                return List.of();
            }
            List<UpgradeCost> result = new ArrayList<>();
            for (JsonElement entry : row.getAsJsonArray()) {
                try {
                    JsonObject obj = entry.getAsJsonObject();
                    UpgradeCost.Kind kind = UpgradeCost.Kind.valueOf(string(obj, "type"));
                    if (kind == UpgradeCost.Kind.COINS) {
                        // Seen on gem slots only.
                        result.add(one(new UpgradeCost(kind, UpgradeCost.COINS, coins(obj))));
                        continue;
                    }
                    boolean essence = kind == UpgradeCost.Kind.ESSENCE;
                    String product = id(obj, essence ? "essence_type" : "item_id");
                    var amount = obj.getAsJsonPrimitive("amount");
                    int count = amount.isNumber() ? amount.getAsBigDecimal().intValueExact() : 0;
                    if (product == null || count <= 0) {
                        skipped++;
                        continue;
                    }
                    result.add(one(new UpgradeCost(kind, essence ? ("ESSENCE_" + product).intern() : product, count)));
                } catch (RuntimeException malformed) {
                    skipped++;
                }
            }
            return one(List.copyOf(result));
        }

        private static int coins(JsonObject obj) {
            int coins = obj.getAsJsonPrimitive("coins").getAsBigDecimal().intValueExact();
            if (coins <= 0) throw new IllegalArgumentException("coins " + coins);
            return coins;
        }

        private static String id(JsonObject obj, String field) {
            String value = string(obj, field);
            return value == null || value.isBlank() || !obj.getAsJsonPrimitive(field).isString()
                    ? null : value.toUpperCase(Locale.ROOT).intern();
        }
    }

    /** The appearance of a SkyBlock item id, in any letter case. */
    public Optional<ItemAppearance> appearance(String skyblockId) {
        return Optional.ofNullable(items.get(skyblockId.toUpperCase(Locale.ROOT)));
    }

    /** {@link #appearance}, else {@link Pictures}, else a stand-in for a kind of key the list leaves out ({@code INK_SACK:15}). */
    public Optional<ItemAppearance> picture(String key) {
        return appearance(key).or(() -> Pictures.of(key)).or(() -> ItemStandIns.missing(key).map(ItemAppearance::of));
    }

    boolean flag(String skyblockId, int bit) {
        Byte bits = flags.get(skyblockId.toUpperCase(Locale.ROOT));
        return bits != null && (bits & bit) != 0;
    }

    /** Empty when the list says neither. */
    Optional<Boolean> answer(String skyblockId, int yes, int no) {
        return flag(skyblockId, yes) ? Optional.of(true) : flag(skyblockId, no) ? Optional.of(false) : Optional.empty();
    }

    /** What an NPC pays for one, from the list's {@code npc_sell_price}. */
    public OptionalDouble npcSellPrice(String skyblockId) {
        Double price = npcPrices.get(skyblockId.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    /** What the Grubber pays before bonuses, from the list's {@code motes_sell_price}. */
    public OptionalDouble motesSellPrice(String skyblockId) {
        Double price = motesPrices.get(skyblockId.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    /** Immutable display names by SkyBlock id. */
    public Map<String, String> names() {
        return names;
    }

    /** The item's display name without colour codes, for example {@code Aspect of the End}. */
    public Optional<String> name(String skyblockId) {
        return Optional.ofNullable(names.get(skyblockId.toUpperCase(Locale.ROOT)));
    }

    /** The first of {@link #idsForName}, which is right in nearly every case without knowing the Bazaar. */
    public Optional<String> idForName(String displayName) {
        return idsForName(displayName).stream().findFirst();
    }

    /**
     * The ids of a display name, any letter case, colour codes and an icon before it ignored. About a hundred names
     * belong to several items.
     * The likelier meaning comes first: a builder's copy of a block ({@code BUILDER_CACTUS}, NPC 10) after the crop
     * itself and the fragged copy of a weapon ({@code STARRED_TERMINATOR}) after the plain one, then what an NPC buys,
     * then what can be traded ({@code GOD_POTION_2}, not the soulbound {@code GOD_POTION}), then the alphabet.
     */
    public List<String> idsForName(String displayName) {
        Map<String, List<String>> index = byName;
        if (index == null) {
            Map<String, List<String>> built = new HashMap<>(names.size() * 2);
            names.forEach((id, name) -> built.merge(ProductNames.withoutIcon(name).toLowerCase(Locale.ROOT), List.of(id), (a, b) ->
                    Stream.concat(a.stream(), b.stream()).sorted(likelier).toList()));
            byName = index = Map.copyOf(built);
        }
        return index.getOrDefault(ProductNames.withoutIcon(displayName.replaceAll("§.", "").strip()).toLowerCase(Locale.ROOT),
                List.of());
    }

    /** How the game says one gets it, a sentence with names instead of ids. */
    public Optional<String> source(String skyblockId) {
        return Optional.ofNullable(sources.get(skyblockId.toUpperCase(Locale.ROOT)))
                .map(raw -> ObtainText.read(raw, id -> name(id).orElse(id))).filter(text -> !text.isEmpty());
    }

    /** Stand skin to item id. Prefer a deployable when the catalogue reuses a skin. */
    public Optional<String> itemForTexture(String hash) {
        return Optional.ofNullable(byTexture.get(hash));
    }

    /** Both catalogue skins and head profile properties use the same base64 payload. */
    public static Optional<String> textureHash(String encoded) {
        try {
            byte[] bytes = java.util.Base64.getDecoder().decode(encoded);
            var root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            var url = root.getAsJsonObject("textures").getAsJsonObject("SKIN").getAsJsonPrimitive("url");
            String path = java.net.URI.create(url.getAsString()).getPath();
            int slash = path.lastIndexOf('/');
            return slash < 0 || slash == path.length() - 1 ? Optional.empty() : Optional.of(path.substring(slash + 1));
        } catch (RuntimeException malformed) {
            return Optional.empty();
        }
    }

    public int size() {
        return items.size();
    }

    /** How many items have art in Hypixel's resource pack; 0 would mean the list no longer says so. */
    public long packModels() {
        return items.values().stream().filter(item -> item.model().isPresent()).count();
    }

    /** Hypixel's own timestamp of the list (milliseconds since 1970), or 0 if it gave none. */
    public long lastUpdated() {
        return lastUpdated;
    }

    /** Entries that could not be read. */
    public int skipped() {
        return skipped;
    }

    private static Optional<String> skin(JsonObject item) {
        JsonElement skin = item.get("skin");
        String value = null;
        if (skin != null && skin.isJsonObject()) {
            value = string(skin.getAsJsonObject(), "value");
        } else if (skin != null && skin.isJsonPrimitive()) {
            value = skin.getAsString();
        }
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    /** Only models of Hypixel's pack: a vanilla one says no more than the material. */
    private static Optional<String> model(String id) {
        return Optional.ofNullable(id).filter(value -> value.startsWith("hypixel_skyblock:"));
    }

    /** {@code "r,g,b"} to 0xRRGGBB. */
    static OptionalInt color(String text) {
        if (text == null) {
            return OptionalInt.empty();
        }
        String[] parts = text.split(",");
        if (parts.length != 3) {
            return OptionalInt.empty();
        }
        try {
            int rgb = 0;
            for (String part : parts) {
                int channel = Integer.parseInt(part.trim());
                if (channel < 0 || channel > 255) {
                    return OptionalInt.empty();
                }
                rgb = rgb << 8 | channel;
            }
            return OptionalInt.of(rgb);
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    private static boolean bool(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsBoolean();
    }
}
