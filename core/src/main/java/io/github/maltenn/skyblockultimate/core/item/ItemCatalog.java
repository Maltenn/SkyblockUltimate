package io.github.maltenn.skyblockultimate.core.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * The appearance of every SkyBlock item, by SkyBlock id ({@code ASPECT_OF_THE_END}). Immutable,
 * so any thread may read it.
 *
 * <p>Parsed from Hypixel's keyless {@code /v2/resources/skyblock/items} answer: an {@code items}
 * array whose entries carry {@code id}, a 1.8 {@code material} name, an optional
 * {@code durability}, a player-head {@code skin} (an object with {@code value}, or the value as a
 * string), a leather {@code color} as {@code "r,g,b"} and an optional {@code glowing} flag. The
 * parser is lenient: an entry it cannot read is skipped and counted, never fatal.
 */
public final class ItemCatalog {
    public static final ItemCatalog EMPTY = new ItemCatalog(Map.of(), Map.of(), Map.of(), 0, 0);

    private final Map<String, ItemAppearance> items;
    private final Map<String, Double> npcPrices;
    private final Map<String, String> names;
    private final long lastUpdated;
    private final int skipped;
    private volatile Map<String, String> byName;

    private ItemCatalog(Map<String, ItemAppearance> items, Map<String, Double> npcPrices, Map<String, String> names,
                        long lastUpdated, int skipped) {
        this.items = items;
        this.npcPrices = npcPrices;
        this.names = names;
        this.lastUpdated = lastUpdated;
        this.skipped = skipped;
    }

    public static ItemCatalog parse(byte[] json) throws DataFormatException {
        JsonObject root;
        try {
            JsonElement element = JsonParser.parseString(new String(json, StandardCharsets.UTF_8));
            if (!element.isJsonObject()) {
                throw new DataFormatException("item list is not a JSON object");
            }
            root = element.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new DataFormatException("item list is not valid JSON", e);
        }
        if (root.has("success") && !bool(root, "success")) {
            throw new DataFormatException("item list answered success=false");
        }
        if (!root.has("items") || !root.get("items").isJsonArray()) {
            throw new DataFormatException("item list has no items array");
        }
        JsonArray array = root.getAsJsonArray("items");
        Map<String, ItemAppearance> items = new HashMap<>(array.size() * 2);
        Map<String, Double> npcPrices = new HashMap<>();
        Map<String, String> names = new HashMap<>(array.size() * 2);
        int skipped = 0;
        for (JsonElement entry : array) {
            try {
                if (!entry.isJsonObject()) {
                    skipped++;
                    continue;
                }
                JsonObject item = entry.getAsJsonObject();
                String id = string(item, "id");
                String material = string(item, "material");
                if (id == null || id.isBlank() || material == null || material.isBlank()) {
                    skipped++;
                    continue;
                }
                int durability = item.has("durability") && item.get("durability").isJsonPrimitive()
                        ? item.get("durability").getAsInt() : 0;
                String modern = LegacyMaterials.modernId(material, durability);
                Optional<String> skin = skin(item);
                if (skin.isPresent() && !modern.equals("minecraft:player_head")) {
                    // A skin only shows on a player head; some entries carry one with another material.
                    modern = "minecraft:player_head";
                }
                String key = id.toUpperCase(Locale.ROOT);
                items.put(key, new ItemAppearance(modern, skin, color(string(item, "color")), bool(item, "glowing")));
                JsonElement npc = item.get("npc_sell_price");
                if (npc != null && npc.isJsonPrimitive() && npc.getAsJsonPrimitive().isNumber() && npc.getAsDouble() > 0) {
                    npcPrices.put(key, npc.getAsDouble());
                }
                String name = string(item, "name");
                if (name != null && !name.isBlank()) {
                    names.put(key, name.replaceAll("\u00a7.", ""));
                }
            } catch (RuntimeException e) {
                skipped++;
            }
        }
        long lastUpdated = root.has("lastUpdated") && root.get("lastUpdated").isJsonPrimitive()
                ? root.get("lastUpdated").getAsLong() : 0;
        return new ItemCatalog(Map.copyOf(items), Map.copyOf(npcPrices), Map.copyOf(names), lastUpdated, skipped);
    }

    /** The appearance of a SkyBlock item id, in any letter case. */
    public Optional<ItemAppearance> appearance(String skyblockId) {
        return Optional.ofNullable(items.get(skyblockId.toUpperCase(Locale.ROOT)));
    }

    /** What an NPC pays for one, from the list's {@code npc_sell_price}. */
    public OptionalDouble npcSellPrice(String skyblockId) {
        Double price = npcPrices.get(skyblockId.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    /** The item's display name without colour codes, for example {@code Aspect of the End}. */
    public Optional<String> name(String skyblockId) {
        return Optional.ofNullable(names.get(skyblockId.toUpperCase(Locale.ROOT)));
    }

    /**
     * The id for a display name, any letter case, colour codes ignored. When several items share a
     * name, the first in the list wins.
     */
    public Optional<String> idForName(String displayName) {
        Map<String, String> index = byName;
        if (index == null) {
            Map<String, String> built = new java.util.HashMap<>();
            names.forEach((id, name) -> built.merge(name.toLowerCase(Locale.ROOT), id, (a, b) -> a.compareTo(b) <= 0 ? a : b));
            byName = index = Map.copyOf(built);
        }
        String key = displayName.replaceAll("§.", "").strip().toLowerCase(Locale.ROOT);
        return Optional.ofNullable(index.get(key));
    }

    public int size() {
        return items.size();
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
