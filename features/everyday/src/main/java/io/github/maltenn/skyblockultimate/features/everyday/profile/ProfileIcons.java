package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import java.util.*;

final class ProfileIcons {
    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("networth", "gold_block"), Map.entry("overview", "nether_star"), Map.entry("skills", "experience_bottle"),
            Map.entry("combat", "stone_sword"), Map.entry("gear", "armor_stand"),
            Map.entry("wardrobe", "leather_chestplate"), Map.entry("inventory", "chest"),
            Map.entry("sacks", "MENU_SACKS"), Map.entry("profiles", "player_head"),
            Map.entry("mining", "stone_pickaxe"), Map.entry("farming", "golden_hoe"),
            Map.entry("foraging", "jungle_sapling"), Map.entry("fishing", "fishing_rod"),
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
            Map.entry("collections", "bookshelf"), Map.entry("bestiary", "writable_book"), Map.entry("garden", "sunflower"), Map.entry("minions", "COBBLESTONE_GENERATOR_1|minecraft:cobblestone"),
            Map.entry("plots", "grass_block"), Map.entry("wheat", "wheat"), Map.entry("carrot", "carrot"), Map.entry("potato", "potato"),
            Map.entry("pumpkin", "pumpkin"), Map.entry("sugar_cane", "sugar_cane"), Map.entry("melon", "melon_slice"),
            Map.entry("cactus", "cactus"), Map.entry("cocoa_beans", "cocoa_beans"), Map.entry("mushroom", "red_mushroom"),
            Map.entry("nether_wart", "nether_wart"), Map.entry("sunflower", "sunflower"), Map.entry("moonflower", "blue_orchid"),
            Map.entry("wild_rose", "rose_bush"),
            Map.entry("purse", "sbu:coin"), Map.entry("bank", "PERSONAL_BANK_ITEM|minecraft:gold_block"), Map.entry("bits", "diamond"),
            Map.entry("gems", "emerald"), Map.entry("motes", "pink_dye"), Map.entry("fairy_souls", "PLACEABLE_FAIRY_SOUL_RIFT|minecraft:nether_star"),
            Map.entry("zombie", "rotten_flesh"), Map.entry("spider", "cobweb"), Map.entry("wolf", "mutton"),
            Map.entry("enderman", "ender_pearl"), Map.entry("blaze", "blaze_powder"), Map.entry("vampire", "redstone"),
            Map.entry("healer", "splash_potion"), Map.entry("mage", "blaze_rod"), Map.entry("berserk", "iron_sword"),
            Map.entry("archer", "bow"), Map.entry("tank", "leather_chestplate"),
            Map.entry("equipment", "gold_nugget"), Map.entry("armor", "diamond_chestplate"),
            Map.entry("accessories", "MENU_ACCESSORY_BAG"), Map.entry("pets", "bone"), Map.entry("storage", "chest"),
            Map.entry("island_chests", "chest"),
            Map.entry("museum", "MUSEUM_PORTAL|minecraft:item_frame"), Map.entry("quiver", "MENU_QUIVER"), Map.entry("fishing_bag", "MENU_FISHING_BAG"),
            Map.entry("potion_bag", "MENU_POTION_BAG"), Map.entry("essence", "ESSENCE_WITHER"), Map.entry("shards", "prismarine_shard"), Map.entry("back", "arrow"), Map.entry("close", "barrier"), Map.entry("accessory", "MENU_ACCESSORY_BAG"));

    static String collectionCategory(String name) {
        return ICONS.containsKey(name.toLowerCase(Locale.ROOT)) ? name : "collections";
    }

    /** The item's own picture, with a plain one by its type for while the item list is not there. */
    static String of(String skyblockId, String type) {
        return skyblockId.isBlank() || skyblockId.indexOf(' ') >= 0 ? type : "@" + skyblockId + " " + type;
    }

    static Optional<String> skyblock(String icon) {
        int end = icon.indexOf(' ');
        return icon.startsWith("@") && end > 1 ? Optional.of(icon.substring(1, end)) : Optional.empty();
    }

    static String id(String type) {
        if (type.equals("head")) return ClientMenus.OWN_HEAD;
        String word = type.substring(type.lastIndexOf(' ') + 1).toLowerCase(Locale.ROOT);
        String icon = ICONS.getOrDefault(word, "paper");
        return icon.indexOf(':') >= 0 || Character.isUpperCase(icon.charAt(0)) ? icon : "minecraft:" + icon;
    }
}
