package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Set;

final class DeviceBlocks {
    static final String EMERALD = "minecraft:emerald_block"; // Skyblocker TargetPractice.java, Odin ArrowsDevice.kt
    static final String BLUE = "minecraft:blue_terracotta"; // Skyblocker TargetPractice.java, Odin ArrowsDevice.kt
    static final String PLATE = "minecraft:light_weighted_pressure_plate"; // Skyblocker TargetPractice.java
    static final String LEVER = "minecraft:lever"; // Skyblocker LightsOn.java
    static final Set<String> TARGETS = Set.of(EMERALD, BLUE);

    private DeviceBlocks() {}
}
