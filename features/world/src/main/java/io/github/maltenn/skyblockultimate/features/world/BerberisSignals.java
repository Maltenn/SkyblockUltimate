package io.github.maltenn.skyblockultimate.features.world;

import java.util.Map;
import java.util.Set;

final class BerberisSignals {
    private BerberisSignals() {}

    /** Source: SkyHanni RiftApi.kt inDreadfarm. */
    static final String FARM = "Dreadfarm";
    /** Source: SkyHanni RiftApi.kt inWestVillage. */
    static final String VILLAGE = "West Village";
    /** Source: SkyHanni RiftApi.kt inWestVillage. */
    static final String HOUSE = "Infested House";
    /** Source: SkyHanni RiftApi.kt farmingTool and Skysoft items.json. */
    static final String WAND = "FARMING_WAND";
    /** Source: Skysoft items.json. */
    static final String ITEM = "WILTED_BERBERIS";
    /** Source: SkyHanni RiftWiltedBerberisHelper.kt. */
    static final String SPARK = "minecraft:firework";
    /** Source: SkyHanni RiftWiltedBerberisHelper.kt. */
    static final String GROW = "minecraft:happy_villager";
    /** Source: SkyHanni RiftWiltedBerberisHelper.kt. */
    static final String BUSH = "minecraft:dead_bush";
    /** Source: SkyHanni RiftWiltedBerberisHelper.kt. */
    static final String AIR = "minecraft:air";
    /** Source: SkyHanni RiftWiltedBerberisHelper.kt. */
    static final String DEATH = "minecraft:entity.donkey.death";
    /** Source: SkyHanni RiftWiltedBerberisHelper.kt. */
    static final String HURT = "minecraft:entity.donkey.hurt";

    static final Set<String> TYPES = Set.of(SPARK, GROW);
    static final Set<String> BLOCKS = Set.of(BUSH);
    static final Map<String, Integer> QUIET = Map.of(DEATH, 0, HURT, 0);
}
