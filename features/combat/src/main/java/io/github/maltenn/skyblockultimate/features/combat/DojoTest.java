package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.Locale;
import java.util.Set;

enum DojoTest {
    Force, Stamina, Mastery, Discipline, Swiftness, Control, Tenacity;

    /** Skyblocker Stamina, Mastery, Swiftness, Control and Tenacity TestHelpers. UNVERIFIED. */
    static final String CENTRE = "minecraft:chiseled_stone_bricks";
    static final String LIME = "minecraft:lime_wool";
    static final Set<String> WOOL = Set.of(LIME, "minecraft:yellow_wool", "minecraft:red_wool", "minecraft:orange_wool");
    static final String TARGET = "minecraft:wither_skeleton";
    static final String FLAME = "minecraft:flame";

    final Setting<Boolean> enabled = Setting.toggle("combat.dojo." + name().toLowerCase(Locale.ROOT), true);
}
