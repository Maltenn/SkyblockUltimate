package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.Symbols;
import java.util.HashMap;
import java.util.Map;

/** The picture before a tab section's title. A section that is not here keeps its title alone. */
final class TabIcons {
    private static final Map<String, String> ICONS = new HashMap<>();

    static {
        put("compass", "area", "group_area");
        put("skeleton_skull", "dungeon", "dungeons", "opened_rooms", "dungeon_stats");
        put("chest", "unclaimed_chests");
        put("emerald", "gems");
        put("CRYSTAL_HOLLOWS_PORTAL|minecraft:amethyst_shard", "crystal", "crystals");
        put("PLACEABLE_FAIRY_SOUL_RIFT|minecraft:nether_star", "fairy_souls");
        put("experience_bottle", "sb_level");
        put("player_head", "profile", "group_profile", "party", "group_dungeon_party", "player_stats", "dungeon_player_1",
                "dungeon_player_2", "dungeon_player_3", "dungeon_player_4", "dungeon_player_5");
        put("PERSONAL_BANK_ITEM|minecraft:gold_block", "bank", "interest");
        put("golden_horse_armor", "shens_auction", "shen");
        put("ENCHANTED_BLAZE_POWDER|minecraft:blaze_powder", "fire_sales");
        put("bone", "pet", "pet_training", "pet_sitter", "kat", "group_pet");
        put("jukebox", "election");
        put("clock", "event", "timers", "island_closes_in", "event_trackers");
        put("diamond_sword", "skills");
        put("AATROX_BATPHONE|minecraft:rotten_flesh", "slayer");
        put("writable_book", "bestiary", "tracker_mobs");
        put("golden_helmet", "stats");
        put("grass_block", "island");
        put("sunflower", "garden_level");
        put("COBBLESTONE_GENERATOR_1|minecraft:cobblestone", "minions");
        put("painting", "collection");
        put("wheat", "jacobs_contest", "crop_milestones");
        put("oak_sapling", "starborn_temple");
        put("AGATHA_COUPON|minecraft:name_tag", "agathas_contest");
        put("MIRIA_COUPON|minecraft:name_tag", "mirias_contest");
        put("writable_book", "daily_quests", "faction_quests", "commissions", "good_to_know");
        put("potion", "active_effects", "dungeon_buffs");
        put("BOOSTER_COOKIE|minecraft:cookie", "cookie_buff");
        put("ESSENCE_WITHER", "essence");
        put("wither_skeleton_skull", "dungeon_deaths", "dungeon_downed");
        put("furnace", "forges");
        put("lava_bucket", "volcano");
        put("TRAPPER_CREST|minecraft:rabbit_hide", "trapper");
        put("RETIA_BASICA|minecraft:lead", "shard_traps", "group_traps");
        put("PEST_TRAP|minecraft:iron_trapdoor", "pest_traps", "full_traps", "no_bait");
        put("glowstone_dust", "powders");
        put("iron_pickaxe", "mining_event", "pickaxe_ability");
        put("water_bucket", "rain");
        put("lightning_rod", "thunder");
        put("dragon_egg", "dragon_spawned", "egg_respawning", "dragon");
        put("cobweb", "broodmother");
        put("SUMMONING_EYE|minecraft:ender_eye", "eyes_placed");
        put("end_stone", "protector");
        put("blaze_powder", "reputation");
        put("magenta_banner", "mage_reputation");
        put("black_banner", "barbarian_reputation");
        put("tropical_fish", "trophy_fish");
        put("LUSHLILAC|minecraft:sugar", "salts");
        put("RIFT_WIZARD_TOWER_PORTAL|minecraft:mycelium", "rift_info");
        put("composter", "composter");
        put("SKYBLOCK_PEST", "pests");
        put("villager_spawn_egg", "visitors");
        put("packed_ice", "frozen_corpses");
        put("SUSPICIOUS_SCRAP|minecraft:iron_nugget", "scrap");
        put("BINGO_CARD|minecraft:filled_map", "bingo");
        put("filled_map", "dungeon_puzzles", "puzzles", "dungeon_discoveries");
        put("prismarine_shard", "shards");
        put("SOULFLOW|minecraft:soul_lantern", "soulflow");
        put("soul_lantern", "pity");
        for (String word : new String[] {"Copper", "Brass", "Sowdust", "North Stars"}) {
            ICONS.put(word.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'), Symbols.of(word).orElseThrow());
        }
    }

    private TabIcons() {}

    private static void put(String item, String... keys) {
        for (String key : keys) ICONS.put(key, Character.isUpperCase(item.charAt(0)) ? item : "minecraft:" + item);
    }

    /** An item id, or null for none. */
    static String of(String key) {
        return ICONS.get(key);
    }
}
