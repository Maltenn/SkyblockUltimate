package io.github.maltenn.skyblockultimate.features.world;

import java.util.Set;

/** Unverified registry ids and kind mapping, pending a ritual recording. */
public final class BurrowParticles {
    private BurrowParticles() {}

    public static final String ENCHANT = "minecraft:enchant";
    public static final String START = "minecraft:enchanted_hit";
    public static final String MOB = "minecraft:crit";
    public static final String TREASURE = "minecraft:dripping_lava";
    public static final String SMOKE = "minecraft:large_smoke";
    public static final Set<String> ALL = Set.of(ENCHANT, START, MOB, TREASURE, SMOKE);

    static BurrowKind kind(String type) {
        return switch (type) {
            case START -> BurrowKind.START;
            case MOB -> BurrowKind.MOB;
            case TREASURE -> BurrowKind.TREASURE;
            default -> BurrowKind.UNKNOWN;
        };
    }
}
