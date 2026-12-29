package io.github.maltenn.skyblockultimate.core.world;

/**
 * How high each dot of a trail sounds: one after the other they go up five calm notes and down again, so a run of them
 * is a melody and never the same click over and over. After a pause it starts low.
 */
public final class TrailNotes {
    /** Half tones above the first: no two of them clash. */
    private static final int[] STEPS = {0, 2, 4, 7, 9, 12, 9, 7, 4, 2};
    private static final double PAUSE_MS = 2_500;
    /** Faster than this they would run into each other. */
    private static final double GAP_MS = 90;

    private int next;
    private double last = Double.NEGATIVE_INFINITY;

    /** The pitch for a dot picked up now, or 0 for none: another one has only just sounded. */
    public float pitch(double ms) {
        if (ms - last < GAP_MS) return 0;
        if (ms - last > PAUSE_MS) next = 0;
        last = ms;
        float pitch = (float) Math.pow(2, STEPS[next] / 12.0);
        next = (next + 1) % STEPS.length;
        return pitch;
    }
}
