package io.github.maltenn.skyblockultimate.core.command;

/** Clockwise from twelve o'clock, in GUI units. */
public final class RadialLayout {
    private final float[] x, y;
    private final float deadSquared;
    private final double angle;

    private RadialLayout(int count, float radius, float deadZone) {
        x = new float[count];
        y = new float[count];
        deadSquared = deadZone * deadZone;
        angle = Math.TAU / Math.max(count, 1);
        for (int i = 0; i < count; i++) {
            x[i] = (float) (radius * Math.sin(i * angle));
            y[i] = (float) (-radius * Math.cos(i * angle));
        }
    }

    public static RadialLayout of(int count, float radius, float deadZone) {
        return new RadialLayout(count, radius, deadZone);
    }

    public float centerX(int i) { return x[i]; }
    public float centerY(int i) { return y[i]; }

    public int pick(float dx, float dy) {
        if (x.length == 0 || !Float.isFinite(dx) || !Float.isFinite(dy)
                || dx * dx + dy * dy < deadSquared) return -1;
        double position = Math.atan2(dx, -dy) / angle;
        if (position < 0) position += x.length;
        int low = (int) position;
        int high = (low + 1) % x.length;
        double delta = position - low - .5;
        // Allow for rounding a boundary vector to float GUI coordinates.
        if (Math.abs(delta) <= 1e-7) return Math.min(low, high);
        return delta < 0 ? low % x.length : high;
    }

    public static int step(int current, int count, int direction) {
        if (count == 0) return -1;
        if (current < 0) return direction > 0 ? 0 : count - 1;
        return Math.floorMod(current + direction, count);
    }
}
