package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

record GemVein(Gem.Type gem, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
               Vec3 anchor, int blocks) {
    /** A bundled place to go to, not a vein the player has seen ({@link TunnelSpots}). */
    boolean place() { return blocks == 0; }

    double distance(Vec3 feet) { return anchor.distanceTo(feet); }

    Box box() {
        return new Box(new Vec3(minX, minY, minZ), new Vec3(maxX + 1., maxY + 1., maxZ + 1.));
    }

    boolean valid() {
        if (minY < -64 || maxY > 320 || blocks < 1 || !fits()) return false;
        Vec3 closest = new Vec3(Math.clamp(anchor.x(), minX, maxX + 1.),
                Math.clamp(anchor.y(), minY, maxY + 1.), Math.clamp(anchor.z(), minZ, maxZ + 1.));
        return distance(closest) <= 8;
    }

    boolean fits() {
        return side(minX, maxX) && side(minY, maxY) && side(minZ, maxZ);
    }

    private static boolean side(int min, int max) {
        return min <= max && (long) max - min < 24;
    }

    boolean near(GemVein other, int gap) {
        return gem == other.gem && (long) minX - other.maxX <= gap && (long) other.minX - maxX <= gap
                && (long) minY - other.maxY <= gap && (long) other.minY - maxY <= gap
                && (long) minZ - other.maxZ <= gap && (long) other.minZ - maxZ <= gap;
    }

    GemVein union(GemVein other, boolean merge) {
        GemVein result = new GemVein(gem, Math.min(minX, other.minX), Math.min(minY, other.minY),
                Math.min(minZ, other.minZ), Math.max(maxX, other.maxX), Math.max(maxY, other.maxY),
                Math.max(maxZ, other.maxZ), anchor, blocks + other.blocks);
        if (!merge) return result;
        Vec3 center = result.box().center();
        return distance(center) <= other.distance(center) ? result :
                new GemVein(gem, result.minX, result.minY, result.minZ, result.maxX, result.maxY,
                        result.maxZ, other.anchor, result.blocks);
    }
}
