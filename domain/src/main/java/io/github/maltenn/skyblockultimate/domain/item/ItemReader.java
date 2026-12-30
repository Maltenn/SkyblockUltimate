package io.github.maltenn.skyblockultimate.domain.item;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;

/**
 * Reads a {@link SkyblockItem} from an item's custom data (Hypixel's {@code ExtraAttributes},
 * since 1.20.5 the {@code minecraft:custom_data} component), its name and its lore. The custom data
 * comes in as plain Java values (String, Number, Map, List), so this class needs no Minecraft.
 *
 * <p>Field names, as Hypixel writes them: {@code id}, {@code uuid}, {@code modifier} (reforge),
 * {@code rarity_upgrades} (Recombobulator), {@code upgrade_level} or the older
 * {@code dungeon_item_level} (stars), {@code hot_potato_count}, {@code art_of_war_count},
 * {@code enchantments}, {@code gems} (slot to quality, or to an object with {@code quality};
 * {@code unlocked_slots}; {@code <slot>_gem} names the gem in a universal slot) and
 * {@code petInfo} (a JSON string). Every other field stays reachable through
 * {@link SkyblockItem#attributes()}.
 */
public final class ItemReader {
    private static final Gson GSON = new Gson();
    private static final Set<String> KNOWN = Set.of("id", "uuid", "modifier", "rarity_upgrades", "upgrade_level",
            "dungeon_item_level", "hot_potato_count", "art_of_war_count", "enchantments", "gems", "petInfo");
    /**
     * The rarity line: an optional obfuscated character on each side when recombobulated
     * ({@code a LEGENDARY DUNGEON SWORD a}), the rarity, then the item type.
     * Source: SkyHanni UtilsPatterns.kt; OBSERVED
     */
    public static final TextPattern RARITY_LINE = MenuItemPatterns.RARITY_LINE;
    /** The level in a pet's name; a favourite has a star in front. Source: SkyHanni PetStoragePatterns.kt, live recording 2026-12-17; OBSERVED */
    public static final TextPattern PET_LEVEL = TextPattern.of("item.pet_level",
            "^(?:⭐ ?)?\\[Lvl (?<level>\\d{1,3}(?:,\\d{3}){0,2})].*", "[Lvl 200] [122✦] Golden Dragon", "[Lvl 100] Wither Skeleton",
            "[Lvl 67] T-Rex", "[Lvl 100] Chicken ✦", "⭐ [Lvl 100] Ender Dragon");
    /** The rarity line is one of the last lines; only the menu's own lines (seller, price, clicks) follow it. */
    static final int RARITY_SEARCH = 14;

    private ItemReader() {
    }

    /**
     * Attribute with the gem in each universal slot ({@code COMBAT_0} to {@code SAPPHIRE}); typed
     * slots ({@code RUBY_0}) name their gem themselves.
     */
    public static final String GEM_TYPES = "gem_types";
    /** The color of a leather piece (0xRRGGBB), which the platform adds from the stack itself. */
    public static final String DYED_COLOR = "dyed_color";

    /** An item that somebody shows in chat: its words are all there is, and its {@code id} is empty. */
    public static SkyblockItem shown(String name, List<String> lore) {
        var read = read(Map.of("id", "?"), name, lore, 1).orElseThrow();
        return new SkyblockItem("", read.uuid(), name, read.lore(), 1, read.rarity(), read.type(), false, read.reforge(),
                0, 0, false, Map.of(), Map.of(), List.of(), read.pet(), Map.of());
    }

    /**
     * @param data the custom data; an item without a SkyBlock {@code id} is not a SkyBlock item
     * @param name display name without colour codes
     * @param lore lore lines without colour codes
     */
    public static Optional<SkyblockItem> read(Map<String, Object> data, String name, List<String> lore, int count) {
        Object id = data.get("id");
        if (!(id instanceof String text) || text.isBlank()) {
            return Optional.empty();
        }
        Optional<Rarity> rarity = Optional.empty();
        String type = "";
        // Menus add lines under the rarity (an auction's seller and price, a shop's cost and clicks).
        for (int i = lore.size() - 1, seen = 0; i >= 0 && seen < RARITY_SEARCH; i--) {
            String line = lore.get(i).strip();
            if (line.isEmpty()) {
                continue;
            }
            seen++;
            Matcher matcher = RARITY_LINE.compiled().matcher(line);
            if (matcher.matches() && !LorePatterns.NOT_RARITY.compiled().matcher(line).matches()) {
                rarity = Rarity.parse(matcher.group("rarity"));
                type = matcher.group("type") == null ? "" : matcher.group("type").strip();
                break;
            }
        }
        int stars = integer(data.get("upgrade_level"));
        if (stars == 0) {
            stars = integer(data.get("dungeon_item_level"));
        }
        Map<String, Integer> enchantments = new HashMap<>();
        if (data.get("enchantments") instanceof Map<?, ?> map) {
            map.forEach((key, level) -> enchantments.put(String.valueOf(key), integer(level)));
        }
        Map<String, String> gems = new HashMap<>();
        Map<String, String> gemTypes = new HashMap<>();
        List<String> unlocked = new ArrayList<>();
        if (data.get("gems") instanceof Map<?, ?> map) {
            map.forEach((key, value) -> {
                String slot = String.valueOf(key);
                if (slot.equals("unlocked_slots")) {
                    if (value instanceof List<?> list) {
                        list.forEach(entry -> unlocked.add(String.valueOf(entry)));
                    }
                } else if (slot.endsWith("_gem")) {
                    if (value instanceof String gemType) {
                        gemTypes.put(slot.substring(0, slot.length() - 4), gemType);
                    }
                } else {
                    if (value instanceof String quality) {
                        gems.put(slot, quality);
                    } else if (value instanceof Map<?, ?> gem && gem.get("quality") instanceof String quality) {
                        gems.put(slot, quality);
                    }
                }
            });
        }
        Map<String, Object> attributes = new HashMap<>();
        data.forEach((key, value) -> {
            if (!KNOWN.contains(key) && value != null) {
                attributes.put(key, value);
            }
        });
        if (!gemTypes.isEmpty()) {
            // Universal slots (COMBAT_0) name their gem in a separate "COMBAT_0_gem" field.
            attributes.put(GEM_TYPES, Map.copyOf(gemTypes));
        }
        Object uuid = data.get("uuid");
        Object modifier = data.get("modifier");
        return Optional.of(new SkyblockItem(
                text,
                uuid instanceof String u && !u.isBlank() ? Optional.of(u) : Optional.empty(),
                name,
                lore,
                count,
                rarity,
                type,
                integer(data.get("rarity_upgrades")) > 0,
                modifier instanceof String m && !m.isBlank() ? Optional.of(m) : Optional.empty(),
                stars,
                integer(data.get("hot_potato_count")),
                integer(data.get("art_of_war_count")) > 0,
                enchantments,
                gems,
                unlocked,
                pet(data.get("petInfo"), name),
                attributes));
    }

    /** {@code petInfo}: a JSON string on live items, an object in some older copies. */
    public static Optional<PetInfo> pet(Object raw, String name) {
        Map<String, Object> info;
        if (raw instanceof String json) {
            try {
                info = GSON.fromJson(json, new TypeToken<Map<String, Object>>() { }.getType());
            } catch (JsonParseException e) {
                return Optional.empty();
            }
        } else if (raw instanceof Map<?, ?> map) {
            info = new HashMap<>();
            map.forEach((key, value) -> info.put(String.valueOf(key), value));
        } else {
            return Optional.empty();
        }
        if (info == null || !(info.get("type") instanceof String type) || !(info.get("tier") instanceof String tier)) {
            return Optional.empty();
        }
        Optional<Rarity> rarity = Rarity.parse(tier);
        if (rarity.isEmpty()) {
            return Optional.empty();
        }
        Matcher level = PET_LEVEL.compiled().matcher(name.strip());
        return Optional.of(new PetInfo(
                type,
                rarity.get(),
                level.matches() ? OptionalInt.of(Integer.parseInt(level.group("level").replace(",", ""))) : OptionalInt.empty(),
                info.get("exp") instanceof Number exp ? exp.doubleValue() : 0,
                nonBlank(info.get("heldItem")),
                nonBlank(info.get("skin")),
                integer(info.get("candyUsed")),
                uuid(info.get("uniqueId")).or(() -> uuid(info.get("uuid"))),
                info.get("active") instanceof Boolean active ? Optional.of(active) : Optional.empty()));
    }

    private static Optional<UUID> uuid(Object value) {
        if (!(value instanceof String id)) return Optional.empty();
        if (id.length() == 32) {
            id = id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16)
                    + "-" + id.substring(16, 20) + "-" + id.substring(20);
        }
        if (id.length() != 36) return Optional.empty();
        try {
            UUID parsed = UUID.fromString(id);
            return parsed.toString().equalsIgnoreCase(id) && !parsed.equals(new UUID(0, 0))
                    ? Optional.of(parsed) : Optional.empty();
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private static Optional<String> nonBlank(Object value) {
        return value instanceof String text && !text.isBlank() ? Optional.of(text) : Optional.empty();
    }

    /** Hypixel stores small numbers as int, byte or a numeric string, depending on the field's age. */
    static int integer(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return (int) Double.parseDouble(text.strip());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    /** Parses custom data that arrives as a JSON object text (how the platform hands it over). */
    public static Map<String, Object> parseJson(String json) {
        try {
            Map<String, Object> map = GSON.fromJson(json, new TypeToken<Map<String, Object>>() { }.getType());
            return map == null ? Map.of() : map;
        } catch (JsonParseException e) {
            return Map.of();
        }
    }
}
