package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Map;

/**
 * The item and the colour that stand for an island on the scoreboard: the head Fast Travel shows for it, where one exists.
 */
public record IslandLook(String item, int argb) {
    private static final IslandLook ELSEWHERE = of("compass", 0x8FE6FF);
    private static final Map<String, IslandLook> LOOKS = Map.ofEntries(
            Map.entry("private_island", of("grass_block", 0x9BE37A)),
            Map.entry("hub", of("HUB_PORTAL|minecraft:compass", 0x8FE6FF)),
            Map.entry("garden", of("sunflower", 0xB7F06A)),
            Map.entry("farming_islands", of("FARMING_1_PORTAL|minecraft:hay_block", 0xF0D06A)),
            Map.entry("the_park", of("FORAGING_1_PORTAL|minecraft:jungle_sapling", 0x86D977)),
            Map.entry("galatea", of("MURKWATER_LOCH_PORTAL|minecraft:mangrove_propagule", 0x6FE0B0)),
            Map.entry("torrhus_canyon", of("TORRHUS_CANYON_PORTAL|minecraft:acacia_sapling", 0xF0A060)),
            Map.entry("gold_mine", of("MINING_1_PORTAL|minecraft:gold_ingot", 0xFFD45E)),
            Map.entry("deep_caverns", of("MINING_2_PORTAL|minecraft:diamond_pickaxe", 0x7FC4FF)),
            Map.entry("dwarven_mines", of("DWARVEN_MINES_PORTAL|minecraft:prismarine_crystals", 0x6FE7D8)),
            Map.entry("crystal_hollows", of("CRYSTAL_HOLLOWS_PORTAL|minecraft:amethyst_shard", 0xC79BFF)),
            Map.entry("glacite_mineshafts", of("blue_ice", 0x9CD8FF)),
            Map.entry("spiders_den", of("DANGER_1_PORTAL|minecraft:cobweb", 0xE07A7A)),
            Map.entry("the_end", of("DANGER_3_PORTAL|minecraft:ender_eye", 0xC99BFF)),
            Map.entry("crimson_isle", of("DANGER_2_PORTAL|minecraft:magma_cream", 0xFF9058)),
            Map.entry("kuudras_hollow", of("KUUDRA_SKULL_PORTAL|minecraft:fire_charge", 0xFF7A4E)),
            Map.entry("backwater_bayou", of("FISHING_1_PORTAL|minecraft:tropical_fish", 0x6FC8E8)),
            Map.entry("lotus_atoll", of("LOTUS_ATOLL_PORTAL|minecraft:lily_pad", 0x7FE0C0)),
            Map.entry("jerrys_workshop", of("snowball", 0xCFE8FF)),
            Map.entry("the_rift", of("RIFT_WIZARD_TOWER_PORTAL|minecraft:ender_pearl", 0xD27BFF)),
            Map.entry("dungeon_hub", of("skeleton_skull", 0xB58CFF)),
            Map.entry("dungeon", of("skeleton_skull", 0xB58CFF)));

    private static IslandLook of(String item, int rgb) {
        return new IslandLook(item.contains("|") ? item : "minecraft:" + item, 0xFF000000 | rgb);
    }

    /** The look of a Hypixel mode or one of our island ids; a compass where it is unknown or null. */
    public static IslandLook of(String island) {
        return island == null ? ELSEWHERE : LOOKS.getOrDefault(Islands.id(island), ELSEWHERE);
    }
}
