package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Map;

/** The item and the colour that stand for an island on the scoreboard. */
public record IslandLook(String item, int argb) {
    private static final IslandLook ELSEWHERE = of("compass", 0x8FE6FF);
    private static final Map<String, IslandLook> LOOKS = Map.ofEntries(
            Map.entry("private_island", of("grass_block", 0x9BE37A)),
            Map.entry("hub", ELSEWHERE),
            Map.entry("garden", of("wheat", 0xB7F06A)),
            Map.entry("farming_islands", of("hay_block", 0xF0D06A)),
            Map.entry("the_park", of("jungle_sapling", 0x86D977)),
            Map.entry("galatea", of("mangrove_propagule", 0x6FE0B0)),
            Map.entry("torrhus_canyon", of("acacia_sapling", 0xF0A060)),
            Map.entry("gold_mine", of("gold_ingot", 0xFFD45E)),
            Map.entry("deep_caverns", of("diamond_pickaxe", 0x7FC4FF)),
            Map.entry("dwarven_mines", of("prismarine_crystals", 0x6FE7D8)),
            Map.entry("crystal_hollows", of("amethyst_shard", 0xC79BFF)),
            Map.entry("glacite_mineshafts", of("blue_ice", 0x9CD8FF)),
            Map.entry("spiders_den", of("cobweb", 0xE07A7A)),
            Map.entry("the_end", of("ender_eye", 0xC99BFF)),
            Map.entry("crimson_isle", of("magma_cream", 0xFF9058)),
            Map.entry("kuudras_hollow", of("fire_charge", 0xFF7A4E)),
            Map.entry("backwater_bayou", of("tropical_fish", 0x6FC8E8)),
            Map.entry("lotus_atoll", of("lily_pad", 0x7FE0C0)),
            Map.entry("jerrys_workshop", of("snowball", 0xCFE8FF)),
            Map.entry("the_rift", of("ender_pearl", 0xD27BFF)),
            Map.entry("dungeon_hub", of("skeleton_skull", 0xB58CFF)),
            Map.entry("dungeon", of("skeleton_skull", 0xB58CFF)));

    private static IslandLook of(String item, int rgb) {
        return new IslandLook("minecraft:" + item, 0xFF000000 | rgb);
    }

    /** The look of a Hypixel mode or one of our island ids; a compass where it is unknown or null. */
    public static IslandLook of(String island) {
        return island == null ? ELSEWHERE : LOOKS.getOrDefault(Islands.id(island), ELSEWHERE);
    }
}
