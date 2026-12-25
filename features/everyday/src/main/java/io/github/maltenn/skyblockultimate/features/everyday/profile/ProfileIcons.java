package io.github.maltenn.skyblockultimate.features.everyday.profile;

import java.util.*;

final class ProfileIcons {
    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("networth", "gold_block"), Map.entry("overview", "nether_star"), Map.entry("skills", "experience_bottle"),
            Map.entry("combat", "golden_sword"), Map.entry("gear", "armor_stand"),
            Map.entry("wardrobe", "leather_chestplate"), Map.entry("inventory", "chest"),
            Map.entry("sacks", "bundle"), Map.entry("profiles", "player_head"),
            Map.entry("mining", "golden_pickaxe"), Map.entry("farming", "golden_hoe"),
            Map.entry("foraging", "golden_axe"), Map.entry("fishing", "fishing_rod"),
            Map.entry("alchemy", "brewing_stand"), Map.entry("enchanting", "enchanting_table"),
            Map.entry("carpentry", "crafting_table"), Map.entry("taming", "polar_bear_spawn_egg"),
            Map.entry("hunting", "lead"), Map.entry("social", "emerald"), Map.entry("runecrafting", "magma_cream"),
            Map.entry("helmet", "diamond_helmet"), Map.entry("chestplate", "diamond_chestplate"),
            Map.entry("leggings", "diamond_leggings"), Map.entry("boots", "diamond_boots"),
            Map.entry("necklace", "gold_nugget"), Map.entry("belt", "leather"),
            Map.entry("cloak", "elytra"), Map.entry("gloves", "rabbit_hide"),
            Map.entry("sword", "iron_sword"), Map.entry("bow", "bow"), Map.entry("pickaxe", "iron_pickaxe"),
            Map.entry("axe", "iron_axe"), Map.entry("hoe", "iron_hoe"), Map.entry("pet", "player_head"),
            Map.entry("head", "player_head"), Map.entry("worth", "gold_ingot"), Map.entry("collection", "book"),
            Map.entry("back", "arrow"), Map.entry("close", "barrier"), Map.entry("accessory", "emerald"),
            Map.entry("armor", "diamond_chestplate"), Map.entry("equipment", "gold_nugget"),
            Map.entry("accessories", "emerald"), Map.entry("pets", "bone"), Map.entry("storage", "ender_chest"),
            Map.entry("museum", "painting"), Map.entry("purse", "gold_nugget"), Map.entry("bank", "gold_ingot"));

    /** A row's icon for one item: its kind, for a picture without the item list, and its own id. */
    static String of(String type, String iconId) {
        return iconId.isEmpty() ? type : type + "#" + iconId;
    }

    /** The item's own id, if the row has one; rows saved before that have only the kind. */
    static Optional<String> item(String icon) {
        int at = icon.indexOf('#');
        return at < 0 ? Optional.empty() : Optional.of(icon.substring(at + 1));
    }

    static String id(String icon) {
        int at = icon.indexOf('#');
        String type = at < 0 ? icon : icon.substring(0, at);
        String word = type.substring(type.lastIndexOf(' ') + 1).toLowerCase(Locale.ROOT);
        return "minecraft:" + ICONS.getOrDefault(word, "paper");
    }
}
