package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashMap;
import java.util.Map;

/** The picture before a tab section's title. A section that is not here keeps its title alone. */
final class TabIcons {
    private static final Map<String, String> ICONS = new HashMap<>();

    static {
        put("compass", "area", "group_area");
        put("ender_chest", "dungeon", "dungeons", "opened_rooms", "unclaimed_chests", "dungeon_stats");
        put("emerald", "gems", "crystal", "crystals");
        put("nether_star", "fairy_souls", "sb_level");
        put("player_head", "profile", "group_profile", "party", "group_dungeon_party", "player_stats", "dungeon_player_1",
                "dungeon_player_2", "dungeon_player_3", "dungeon_player_4", "dungeon_player_5");
        put("gold_ingot", "bank", "interest", "shens_auction", "shen", "fire_sales");
        put("bone", "pet", "pet_training", "pet_sitter", "kat", "group_pet");
        put("jukebox", "election");
        put("clock", "event", "timers", "island_closes_in", "event_trackers");
        put("diamond_sword", "skills", "slayer", "bestiary", "tracker_mobs");
        put("golden_helmet", "stats");
        put("grass_block", "island", "garden_level");
        put("cobblestone", "minions");
        put("painting", "collection");
        put("wheat", "jacobs_contest", "crop_milestones");
        put("oak_sapling", "agathas_contest", "mirias_contest", "starborn_temple");
        put("writable_book", "daily_quests", "faction_quests", "commissions", "good_to_know");
        put("potion", "active_effects", "dungeon_buffs");
        put("cookie", "cookie_buff");
        put("wither_skeleton_skull", "essence", "dungeon_deaths", "dungeon_downed");
        put("lava_bucket", "forges", "volcano");
        put("lead", "trapper", "shard_traps", "pest_traps", "full_traps", "no_bait", "group_traps");
        put("glowstone_dust", "powders");
        put("iron_pickaxe", "mining_event", "pickaxe_ability");
        put("water_bucket", "rain");
        put("lightning_rod", "thunder");
        put("dragon_egg", "dragon_spawned", "egg_respawning", "dragon");
        put("cobweb", "broodmother");
        put("ender_eye", "eyes_placed", "protector");
        put("blaze_powder", "mage_reputation", "barbarian_reputation", "reputation");
        put("tropical_fish", "trophy_fish", "salts");
        put("mycelium", "rift_info");
        put("composter", "composter");
        put("copper_ingot", "copper", "brass", "sowdust");
        put("silverfish_spawn_egg", "pests");
        put("villager_spawn_egg", "visitors");
        put("packed_ice", "frozen_corpses", "scrap");
        put("filled_map", "bingo", "dungeon_puzzles", "puzzles", "dungeon_discoveries");
        put("prismarine_shard", "shards");
        put("soul_lantern", "soulflow", "pity");
        put("light_blue_dye", "north_stars");
    }

    private TabIcons() {}

    private static void put(String item, String... keys) {
        for (String key : keys) ICONS.put(key, "minecraft:" + item);
    }

    /** An item id, or null for none. */
    static String of(String key) {
        return ICONS.get(key);
    }
}
