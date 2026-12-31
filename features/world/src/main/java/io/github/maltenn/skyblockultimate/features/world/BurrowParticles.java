package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;

/** OBSERVED: SkyHanni GriffinBurrowParticleFinder.kt and SBO read the same ids and kinds; no ritual of ours recorded yet. */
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

    /** Source: ArrowGuessBurrow.kt and DianaArrowDistance.kt.
     * OBSERVED (references: SkyHanni, SBO, Skysoft). Live check: playtest diana_arrow. */
    static final String DUST = "minecraft:dust";
    static final double ARROW_STEP = .1, ARROW_HEAD = .08, ARROW_TOLERANCE = .005;
    static final int ARROW_POINTS = 20;

    enum ArrowBand {
        NEAR(0, 117, "near", "Near · up to 117 blocks"),
        MID(112, 282, "medium", "Medium · 112 to 282 blocks"),
        FAR(281, 600, "far", "Far · over 280 blocks");

        final int min, max;
        final String value, words;

        ArrowBand(int min, int max, String value, String words) {
            this.value = value;
            this.words = words;
            this.min = min;
            this.max = max;
        }
    }

    static ArrowBand band(Vec3 spread) {
        if (!(Math.abs(spread.z()) < .001)) return null;
        if (Math.abs(spread.x()) < .001 && Math.abs(spread.y() - 128) < .001) return ArrowBand.NEAR;
        if (Math.abs(spread.x() - 255) < .001) {
            if (Math.abs(spread.y() - 255) < .001) return ArrowBand.MID;
            if (Math.abs(spread.y()) < .001) return ArrowBand.FAR;
        }
        return null;
    }

    static boolean arrow(ParticleSent p) {
        return DUST.equals(p.type()) && p.count() == 0 && Math.abs(p.speed() - 1) < .0001
                && band(p.spread()) != null;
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
