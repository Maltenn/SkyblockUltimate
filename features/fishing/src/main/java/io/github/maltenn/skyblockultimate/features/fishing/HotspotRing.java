package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;

final class HotspotRing {
    private final int[] votes = new int[12];
    private int leader;
    // Packets for a flat ring normally repeat exactly one height. Only outliers need storage.
    private double surfaceY;
    private int same;
    private double[] other = new double[16];
    private int different;
    private int below;
    private boolean dirty;

    static int cap(String island) {
        return switch (island) {
            case "crimson_isle", "torrhus_canyon" -> 5;
            case "hub", "jerrys_workshop", "lotus_atoll" -> 4;
            default -> 3;
        };
    }

    /** The pink of the ring's dust. Source: SkyOcean HotspotAPI.kt (MIT), 1.0 0.4117647 0.7058824; OBSERVED. */
    static final int DUST = 0xFF69B4;

    /** How far a channel may be off: the server may round or shade it, a pet's dust is another colour altogether. */
    private static final int SHADE = 24;

    static boolean pink(int color) {
        if (color < 0) return false;
        for (int shift = 0; shift <= 16; shift += 8)
            if (Math.abs((color >> shift & 255) - (DUST >> shift & 255)) > SHADE) return false;
        return true;
    }

    // A negative count denotes a client-side observation without packet metadata.
    static boolean accepts(String island, String type, int count, double spread) {
        return switch (type) {
            case "minecraft:dust" -> !island.equals("crimson_isle")
                    && (count < 0 || count == 0 && spread >= .99 && spread <= 1.01);
            case "minecraft:smoke" -> island.equals("crimson_isle") && (count < 0 || count == 2 || count == 5);
            default -> false;
        };
    }

    static double horizontal(Vec3 a, Vec3 b) {
        double x = a.x() - b.x(), z = a.z() - b.z();
        return Math.sqrt(x * x + z * z);
    }

    void vote(double distance, double y, int cap) {
        if (distance > cap + .5 || !Double.isFinite(y)) return;
        int bin = (int) Math.round(distance * 2);
        if (bin == 0) return;
        if (++votes[bin] > votes[leader]) leader = bin;
        if (same == 0) surfaceY = y;
        if (y == surfaceY) same++;
        else {
            if (different == other.length) other = Arrays.copyOf(other, different * 2);
            other[different++] = y;
            if (y < surfaceY) below++;
            dirty = true;
        }
    }

    double radius() {
        return votes[leader] >= 8 ? leader * .5 : 0;
    }

    // Evaluate once per mob snapshot, never sort in a particle callback.
    double surface(double fallback) {
        if (same == 0) return fallback;
        if (same > different) return surfaceY;
        if (dirty) {
            Arrays.sort(other, 0, different);
            dirty = false;
        }
        int size = same + different;
        return (height((size - 1) / 2) + height(size / 2)) / 2;
    }

    private double height(int rank) {
        if (rank < below) return other[rank];
        if (rank < below + same) return surfaceY;
        return other[rank - same];
    }
}
