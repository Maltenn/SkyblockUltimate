package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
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

    /**
     * Source: SBO PreciseGuessBurrow.kt, SkyHanni PreciseGuessBurrow.kt; OBSERVED by two
     * references, live check in playtest step diana_spade. SBO reports ~100 ms between points.
     * Treasure has speed .01 and spread .35/.1/.35 (SBO ParticleTypes.kt).
     */
    static final int TRAIL_COUNT = 2;
    static final float TRAIL_SPEED = -.5f;

    static boolean trail(ParticleSent packet) {
        return TREASURE.equals(packet.type()) && packet.count() == TRAIL_COUNT
                && Math.abs(packet.speed() - TRAIL_SPEED) < 1e-4;
    }

    static BurrowKind kind(String type) {
        return switch (type) {
            case START -> BurrowKind.START;
            case MOB -> BurrowKind.MOB;
            case TREASURE -> BurrowKind.TREASURE;
            default -> BurrowKind.UNKNOWN;
        };
    }
}
