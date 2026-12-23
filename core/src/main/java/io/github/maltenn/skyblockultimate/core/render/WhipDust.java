package io.github.maltenn.skyblockultimate.core.render;

/** Client-thread history, discarded along with the render request on warp or settings change. */
public final class WhipDust {
    private final Line flay;
    private final Line whip;

    WhipDust(int flay, int whip) {
        this.flay = new Line(flay);
        this.whip = new Line(whip);
    }

    /** Only called for server dust. Spread triples from SkyHanni FlamingFlayHider, pending live verification. */
    public boolean hide(int count, float sx, float sy, float sz, double r, double g, double b,
                        double x, double y, double z, double distanceSquared, long millis) {
        if (count != 0 || sx != 1 || sy != 1 || sz != 1) return false;
        Line line;
        if (near(r, 1) && (near(g, 0) || near(g, 1)) && near(b, 0)) {
            line = flay;
        } else if (near(r, 59 / 255.0) && near(g, 13 / 255.0) && near(b, 8 / 255.0)
                || near(r, 1 / 255.0) && near(g, 1 / 255.0) && near(b, 1 / 255.0)) {
            line = whip;
        } else {
            return false;
        }
        return line.radiusSquared > 0 && distanceSquared <= line.radiusSquared && line.advance(x, y, z, millis);
    }

    private static boolean near(double value, double expected) {
        return Math.abs(value - expected) <= 0.00001;
    }

    private static final class Line {
        final double radiusSquared;
        private double x, y, z, dx, dy, dz, lengthSquared;
        private long last, previous;
        private boolean started;

        Line(int radius) {
            radiusSquared = (double) radius * radius;
        }

        // Three distinct points within 100 ms. Adjacent steps up to two blocks, within ~18 degrees.
        boolean advance(double nx, double ny, double nz, long now) {
            double ax = nx - x, ay = ny - y, az = nz - z;
            double step = ax * ax + ay * ay + az * az;
            boolean fresh = started && now >= last && now - last <= 100;
            if (fresh && step < 0.0001) return false;
            double dot = ax * dx + ay * dy + az * dz;
            boolean linked = fresh && step <= 4;
            boolean hide = linked && lengthSquared > 0 && now - previous <= 100
                    && dot > 0 && dot * dot >= 0.90 * step * lengthSquared;
            started = true;
            previous = last;
            last = now;
            x = nx;
            y = ny;
            z = nz;
            dx = ax;
            dy = ay;
            dz = az;
            lengthSquared = linked ? step : 0;
            return hide;
        }
    }
}
