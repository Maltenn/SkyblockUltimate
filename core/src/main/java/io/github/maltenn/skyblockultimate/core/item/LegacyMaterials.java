package io.github.maltenn.skyblockultimate.core.item;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns the Minecraft 1.8 material names that Hypixel's item list uses ({@code SKULL_ITEM} with
 * durability 3, {@code INK_SACK} with durability 4, {@code GOLD_SPADE}) into modern item ids
 * ({@code minecraft:player_head}, {@code minecraft:lapis_lazuli}, {@code minecraft:golden_shovel}).
 *
 * <p>Written from the vanilla 1.13 "flattening" rename tables (public game knowledge), not from
 * another mod. Names that did not change fall through as their lower-case form, so a name missing
 * here still works whenever it kept its name. The platform draws a placeholder for any result that
 * is not a real item.
 */
public final class LegacyMaterials {
    private static final List<String> COLORS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    private static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak");

    /** Materials whose durability picks the item: the item for each durability, from 0. */
    private static final Map<String, List<String>> BY_DURABILITY = new HashMap<>();
    /** Plain renames. */
    private static final Map<String, String> RENAMED = new HashMap<>();

    static {
        BY_DURABILITY.put("SKULL_ITEM", List.of("skeleton_skull", "wither_skeleton_skull", "zombie_head",
                "player_head", "creeper_head", "dragon_head"));
        BY_DURABILITY.put("INK_SACK", List.of("ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli",
                "purple_dye", "cyan_dye", "light_gray_dye", "gray_dye", "pink_dye", "lime_dye", "yellow_dye",
                "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"));
        colored("WOOL", "_wool");
        colored("CARPET", "_carpet");
        colored("STAINED_GLASS", "_stained_glass");
        colored("STAINED_GLASS_PANE", "_stained_glass_pane");
        colored("STAINED_CLAY", "_terracotta");
        // 1.8 banners count their base colour the other way round (0 is black).
        BY_DURABILITY.put("BANNER", COLORS.reversed().stream().map(c -> c + "_banner").toList());
        wooden("LOG", "_log", 0, 4);
        wooden("LOG_2", "_log", 4, 6);
        wooden("WOOD", "_planks", 0, 6);
        wooden("LEAVES", "_leaves", 0, 4);
        wooden("LEAVES_2", "_leaves", 4, 6);
        wooden("SAPLING", "_sapling", 0, 6);
        wooden("WOOD_STEP", "_slab", 0, 6);
        BY_DURABILITY.put("STONE", List.of("stone", "granite", "polished_granite", "diorite", "polished_diorite",
                "andesite", "polished_andesite"));
        BY_DURABILITY.put("DIRT", List.of("dirt", "coarse_dirt", "podzol"));
        BY_DURABILITY.put("SAND", List.of("sand", "red_sand"));
        BY_DURABILITY.put("SANDSTONE", List.of("sandstone", "chiseled_sandstone", "smooth_sandstone"));
        BY_DURABILITY.put("RED_SANDSTONE", List.of("red_sandstone", "chiseled_red_sandstone", "smooth_red_sandstone"));
        BY_DURABILITY.put("SMOOTH_BRICK", List.of("stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
                "chiseled_stone_bricks"));
        BY_DURABILITY.put("QUARTZ_BLOCK", List.of("quartz_block", "chiseled_quartz_block", "quartz_pillar"));
        BY_DURABILITY.put("PRISMARINE", List.of("prismarine", "prismarine_bricks", "dark_prismarine"));
        BY_DURABILITY.put("SPONGE", List.of("sponge", "wet_sponge"));
        BY_DURABILITY.put("COAL", List.of("coal", "charcoal"));
        BY_DURABILITY.put("GOLDEN_APPLE", List.of("golden_apple", "enchanted_golden_apple"));
        BY_DURABILITY.put("RAW_FISH", List.of("cod", "salmon", "tropical_fish", "pufferfish"));
        BY_DURABILITY.put("COOKED_FISH", List.of("cooked_cod", "cooked_salmon"));
        BY_DURABILITY.put("RED_ROSE", List.of("poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip",
                "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy"));
        BY_DURABILITY.put("DOUBLE_PLANT", List.of("sunflower", "lilac", "tall_grass", "large_fern", "rose_bush",
                "peony"));
        BY_DURABILITY.put("LONG_GRASS", List.of("dead_bush", "short_grass", "fern"));
        BY_DURABILITY.put("STEP", List.of("smooth_stone_slab", "sandstone_slab", "oak_slab", "cobblestone_slab",
                "brick_slab", "stone_brick_slab", "nether_brick_slab", "quartz_slab"));
        BY_DURABILITY.put("COBBLE_WALL", List.of("cobblestone_wall", "mossy_cobblestone_wall"));
        BY_DURABILITY.put("ANVIL", List.of("anvil", "chipped_anvil", "damaged_anvil"));

        String[] tools = {"SWORD", "AXE", "PICKAXE", "HOE"};
        for (String tool : tools) {
            RENAMED.put("GOLD_" + tool, "golden_" + tool.toLowerCase(Locale.ROOT));
            RENAMED.put("WOOD_" + tool, "wooden_" + tool.toLowerCase(Locale.ROOT));
        }
        for (String armor : new String[] {"HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"}) {
            RENAMED.put("GOLD_" + armor, "golden_" + armor.toLowerCase(Locale.ROOT));
        }
        RENAMED.put("GOLD_SPADE", "golden_shovel");
        RENAMED.put("WOOD_SPADE", "wooden_shovel");
        RENAMED.put("STONE_SPADE", "stone_shovel");
        RENAMED.put("IRON_SPADE", "iron_shovel");
        RENAMED.put("DIAMOND_SPADE", "diamond_shovel");
        RENAMED.put("GOLD_BARDING", "golden_horse_armor");
        RENAMED.put("IRON_BARDING", "iron_horse_armor");
        RENAMED.put("DIAMOND_BARDING", "diamond_horse_armor");
        String[][] pairs = {
            {"WATCH", "clock"}, {"SULPHUR", "gunpowder"}, {"SNOW_BALL", "snowball"}, {"SEEDS", "wheat_seeds"},
            {"NETHER_STALK", "nether_wart"}, {"CARROT_ITEM", "carrot"}, {"POTATO_ITEM", "potato"},
            {"MELON", "melon_slice"}, {"MELON_BLOCK", "melon"}, {"SPECKLED_MELON", "glistering_melon_slice"},
            {"RAW_BEEF", "beef"}, {"RAW_CHICKEN", "chicken"}, {"PORK", "porkchop"}, {"GRILLED_PORK", "cooked_porkchop"},
            {"MUSHROOM_SOUP", "mushroom_stew"}, {"HUGE_MUSHROOM_1", "brown_mushroom_block"},
            {"HUGE_MUSHROOM_2", "red_mushroom_block"}, {"EXP_BOTTLE", "experience_bottle"}, {"FIREBALL", "fire_charge"},
            {"EYE_OF_ENDER", "ender_eye"}, {"ENDER_STONE", "end_stone"}, {"ENDER_PORTAL_FRAME", "end_portal_frame"},
            {"NETHER_BRICK", "nether_bricks"}, {"NETHER_BRICK_ITEM", "nether_brick"}, {"QUARTZ_ORE", "nether_quartz_ore"},
            {"BOOK_AND_QUILL", "writable_book"}, {"EMPTY_MAP", "map"}, {"MAP", "filled_map"}, {"SKULL", "skeleton_skull"},
            {"FIREWORK", "firework_rocket"}, {"FIREWORK_CHARGE", "firework_star"}, {"CARROT_STICK", "carrot_on_a_stick"},
            {"LEASH", "lead"}, {"COMMAND", "command_block"}, {"WEB", "cobweb"}, {"THIN_GLASS", "glass_pane"},
            {"IRON_FENCE", "iron_bars"}, {"FENCE", "oak_fence"}, {"FENCE_GATE", "oak_fence_gate"},
            {"WOOD_PLATE", "oak_pressure_plate"}, {"STONE_PLATE", "stone_pressure_plate"},
            {"IRON_PLATE", "heavy_weighted_pressure_plate"}, {"GOLD_PLATE", "light_weighted_pressure_plate"},
            {"WOOD_BUTTON", "oak_button"}, {"TRAP_DOOR", "oak_trapdoor"}, {"WORKBENCH", "crafting_table"},
            {"BURNING_FURNACE", "furnace"}, {"SIGN", "oak_sign"}, {"BOAT", "oak_boat"}, {"MOB_SPAWNER", "spawner"},
            {"MYCEL", "mycelium"}, {"WATER_LILY", "lily_pad"}, {"CLAY_BRICK", "brick"}, {"BRICK", "bricks"},
            {"HARD_CLAY", "terracotta"}, {"RAILS", "rail"}, {"DIODE", "repeater"}, {"REDSTONE_COMPARATOR", "comparator"},
            {"REDSTONE_TORCH_ON", "redstone_torch"}, {"REDSTONE_LAMP_OFF", "redstone_lamp"},
            {"PISTON_BASE", "piston"}, {"PISTON_STICKY_BASE", "sticky_piston"}, {"ENCHANTMENT_TABLE", "enchanting_table"},
            {"BREWING_STAND_ITEM", "brewing_stand"}, {"CAULDRON_ITEM", "cauldron"}, {"FLOWER_POT_ITEM", "flower_pot"},
            {"WOOD_DOOR", "oak_door"}, {"WOODEN_DOOR", "oak_door"}, {"IRON_DOOR_BLOCK", "iron_door"},
            {"STORAGE_MINECART", "chest_minecart"}, {"POWERED_MINECART", "furnace_minecart"},
            {"EXPLOSIVE_MINECART", "tnt_minecart"}, {"COMMAND_MINECART", "command_block_minecart"},
            {"GRASS", "grass_block"}, {"SOIL", "farmland"}, {"SUGAR_CANE_BLOCK", "sugar_cane"}, {"COCOA", "cocoa_beans"},
            {"YELLOW_FLOWER", "dandelion"}, {"MONSTER_EGG", "pig_spawn_egg"}, {"MONSTER_EGGS", "infested_stone"},
            {"BED", "red_bed"}, {"CAKE_BLOCK", "cake"}, {"NETHER_WARTS", "nether_wart"}, {"SMOOTH_STAIRS", "stone_brick_stairs"},
            {"WOOD_STAIRS", "oak_stairs"}, {"GLOWING_REDSTONE_ORE", "redstone_ore"}, {"STATIONARY_WATER", "water_bucket"},
            {"STATIONARY_LAVA", "lava_bucket"}, {"GOLD_RECORD", "music_disc_13"}, {"GREEN_RECORD", "music_disc_cat"},
            {"RECORD_3", "music_disc_blocks"}, {"RECORD_4", "music_disc_chirp"}, {"RECORD_5", "music_disc_far"},
            {"RECORD_6", "music_disc_mall"}, {"RECORD_7", "music_disc_mellohi"}, {"RECORD_8", "music_disc_stal"},
            {"RECORD_9", "music_disc_strad"}, {"RECORD_10", "music_disc_ward"}, {"RECORD_11", "music_disc_11"},
            {"RECORD_12", "music_disc_wait"},
        };
        for (String[] pair : pairs) {
            RENAMED.put(pair[0], pair[1]);
        }
    }

    private LegacyMaterials() {
    }

    private static void colored(String material, String suffix) {
        BY_DURABILITY.put(material, COLORS.stream().map(c -> c + suffix).toList());
    }

    private static void wooden(String material, String suffix, int from, int to) {
        BY_DURABILITY.put(material, WOODS.subList(from, to).stream().map(w -> w + suffix).toList());
    }

    /**
     * The modern id, with the {@code minecraft:} namespace, for a 1.8 material and durability.
     * Unknown names come back lower-cased; an unknown durability falls back to the first variant.
     */
    public static String modernId(String material, int durability) {
        String name = material.trim().toUpperCase(Locale.ROOT);
        if (name.startsWith("MINECRAFT:")) {
            name = name.substring("MINECRAFT:".length());
        }
        List<String> variants = BY_DURABILITY.get(name);
        if (variants != null) {
            return "minecraft:" + variants.get(durability >= 0 && durability < variants.size() ? durability : 0);
        }
        String renamed = RENAMED.get(name);
        return "minecraft:" + (renamed != null ? renamed : name.toLowerCase(Locale.ROOT));
    }
}
