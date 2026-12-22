package io.github.maltenn.skyblockultimate.core.render;

/** Client-thread ring of confirmed Throwing Axe sparks. */
public final class AxeTrail {
    private static final int CAPACITY = 128;
    // Skysoft ThrowingAxeThrowTracker keeps throws for 120 ticks. Our 12-block radius needs a live check.
    private static final int AGE = 120;
    private static final int RADIUS = 12;
    private final double[] xs = new double[CAPACITY];
    private final double[] ys = new double[CAPACITY];
    private final double[] zs = new double[CAPACITY];
    private final long[] times = new long[CAPACITY];
    private int next;
    private int size;

    /** Packet signature observed in Skysoft ThrowingAxeParticleHider.kt. */
    public static boolean matches(String type, int count, double speedX, double speedY, double speedZ,
            double spreadX, double spreadY, double spreadZ, boolean overrideLimiter) {
        return count == 2 && "minecraft:wax_on".equals(type) && !overrideLimiter
                && speedX == 1 && speedY == 1 && speedZ == 1
                && spreadX == 0 && spreadY == 0 && spreadZ == 0;
    }

    public void add(double x, double y, double z, long tick) {
        xs[next] = x;
        ys[next] = y;
        zs[next] = z;
        times[next] = tick;
        next = (next + 1) % CAPACITY;
        if (size < CAPACITY) size++;
    }

    public boolean near(double x, double y, double z, long tick) {
        for (int offset = 1; offset <= size; offset++) {
            int i = (next + CAPACITY - offset) % CAPACITY;
            long age = tick - times[i];
            if (age > AGE) break;
            if (age < 0) continue;
            double dx = x - xs[i], dy = y - ys[i], dz = z - zs[i];
            if (dx * dx + dy * dy + dz * dz <= RADIUS * RADIUS) return true;
        }
        return false;
    }

    public void clear() {
        size = 0;
        next = 0;
    }
}
