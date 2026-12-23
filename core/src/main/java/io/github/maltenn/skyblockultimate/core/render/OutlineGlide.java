package io.github.maltenn.skyblockultimate.core.render;

/** Immutable segment. Only changing target starts a new segment. Times in milliseconds. */
public record OutlineGlide(int x, int y, int z, double fromX, double fromY, double fromZ, long start) {
    public static OutlineGlide target(OutlineGlide previous, int x, int y, int z, long now, boolean smooth) {
        if (smooth && previous != null && Math.abs(x - previous.x) + Math.abs(y - previous.y)
                + Math.abs(z - previous.z) == 1) {
            return new OutlineGlide(x, y, z, previous.xAt(now), previous.yAt(now), previous.zAt(now), now);
        }
        return new OutlineGlide(x, y, z, x, y, z, now);
    }

    private double progress(long now) {
        double t = Math.clamp((now - start) / 80.0, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public double xAt(long now) { return fromX + (x - fromX) * progress(now); }
    public double yAt(long now) { return fromY + (y - fromY) * progress(now); }
    public double zAt(long now) { return fromZ + (z - fromZ) * progress(now); }
}
