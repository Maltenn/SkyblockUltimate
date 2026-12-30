package io.github.maltenn.skyblockultimate.core.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.item.GearFacts;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Weapons and armor of the item list with the stats that fight. About 700 of 6,000 items. */
final class GearList {
    private static final Map<String, String> STATS = Map.of("damage", "damage", "strength", "strength",
            "critical_damage", "crit_damage", "critical_chance", "crit_chance", "attack_speed", "attack_speed",
            "ferocity", "ferocity", "intelligence", "intelligence", "ability_damage_percent", "ability_damage",
            "health", "health", "defense", "defense");
    private static final List<String> KINDS = List.of("SWORD", "LONGSWORD", "BOW", "GAUNTLET", "HELMET", "CHESTPLATE",
            "LEGGINGS", "BOOTS", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET");

    private GearList() {
    }

    /** Empty for everything else, for gear of the Rift, and for what the list says too little about. */
    static Optional<GearFacts> read(String id, JsonObject item) {
        String category = text(item, "category");
        String name = text(item, "name");
        if (!KINDS.contains(category) || name.isEmpty() || !(item.get("stats") instanceof JsonObject listed)) return Optional.empty();
        var stats = new HashMap<String, Double>();
        for (var stat : listed.entrySet()) {
            String key = stat.getKey().toLowerCase(Locale.ROOT);
            // Gear of the Rift counts there alone.
            if (key.startsWith("rift_")) return Optional.empty();
            String known = STATS.get(key);
            if (known != null) stats.put(known.intern(), number(stat.getValue()));
        }
        if (stats.isEmpty()) return Optional.empty();
        return Optional.of(new GearFacts(id, name.replaceAll("\u00a7.", ""), category.intern(), Rarity.parse(text(item, "tier")),
                stats, number(item.get("ability_damage_scaling")), needs(item.get("requirements"))));
    }

    private static List<GearFacts.Need> needs(JsonElement requirements) {
        if (!(requirements instanceof JsonArray list)) return List.of();
        var needs = new ArrayList<GearFacts.Need>();
        for (JsonElement entry : list) {
            if (!(entry instanceof JsonObject one)) continue;
            String what = "";
            for (String field : new String[] {"skill", "slayer_boss_type", "dungeon_type", "kuudra_tier", "faction", "collection"}) {
                if (what.isEmpty()) what = text(one, field).toLowerCase(Locale.ROOT);
            }
            double level = Math.max(number(one.get("level")), Math.max(number(one.get("tier")), number(one.get("reputation"))));
            needs.add(new GearFacts.Need(text(one, "type").intern(), what.intern(), (int) level));
        }
        return needs;
    }

    private static String text(JsonObject item, String field) {
        return item.get(field) instanceof JsonPrimitive value ? value.getAsString() : "";
    }

    private static double number(JsonElement value) {
        return value instanceof JsonPrimitive number && number.isNumber() ? number.getAsDouble() : 0;
    }
}
