package io.github.maltenn.skyblockultimate.core.dialogue;

import java.util.Arrays;

/**
 * The NPC portrait's idle life (round 7, Marc: "animate them a tiny bit with like 30-40 idle
 * animations they can have so it doesn't get repetitive, without causing lag").
 *
 * <p>A pose is six channels: how far the bust rises ({@link #LIFT}, blocks), the body's turn
 * toward the text ({@link #BODY_YAW}), the head's extra turn ({@link #HEAD_YAW}) and tilt
 * ({@link #HEAD_PITCH}, positive looks down), a lean of the whole bust ({@link #LEAN}, degrees of
 * roll, a weight shift) and the arms' swing ({@link #ARM}, degrees). On top of a resting pose
 * turned toward the text, an always-on breath (its rate and depth set per NPC and drifting) and
 * one small motion at a time: {@value #MOTION_COUNT} motions, each a few keyed poses eased in
 * and out (glances, nods, tilts, shrugs, sighs, weight shifts, arm sways ...). The next motion is
 * picked by a random seeded per NPC, never one of the last {@value #NO_REPEAT} played, after a
 * short rest. A new line gets a reaction (a glance at the text, a nod, a lean in), blended in
 * from wherever the pose was, so nothing jumps.
 *
 * <p>Cheap by design: one object per portrait, no allocation per frame, only a few sines and
 * smoothsteps. With reduced motion the resting pose holds still.
 */
public final class PortraitIdle {
    public static final int LIFT = 0;
    public static final int BODY_YAW = 1;
    public static final int HEAD_YAW = 2;
    public static final int HEAD_PITCH = 3;
    public static final int LEAN = 4;
    public static final int ARM = 5;
    public static final int CHANNELS = 6;

    /** The resting pose: turned toward the text on the right, the head a little further. */
    static final float[] REST = {0, 18, 8, 4, 0, 0};
    /** How many of the last motions are never picked again next. */
    public static final int NO_REPEAT = 8;
    /** Rest between motions, in milliseconds. */
    static final double REST_MIN_MS = 500;
    static final double REST_MAX_MS = 2200;
    /** Blend into a reaction from wherever the pose was. */
    static final double BLEND_MS = 280;

    /**
     * One idle motion: its length, and keyed offsets from the resting pose at fractions of it.
     * It starts and ends at the resting pose; between keys the pose eases (smoothstep).
     */
    record Motion(String name, int ms, float[] at, float[][] keys) {
    }

    private static Motion m(String name, int ms, float[] at, float[]... keys) {
        if (at.length != keys.length) {
            throw new IllegalArgumentException(name);
        }
        return new Motion(name, ms, at, keys);
    }

    private static float[] t(float... at) {
        return at;
    }

    /** Offsets: lift, body yaw, head yaw, head pitch, lean, arm. */
    private static float[] p(float lift, float body, float yaw, float pitch, float lean, float arm) {
        return new float[] {lift, body, yaw, pitch, lean, arm};
    }

    static final Motion[] MOTIONS = {
        m("glance at text", 2600, t(0.25f, 0.75f), p(0, 0, 9, 7, 0, 0), p(0, 0, 9, 8, 0, 0)),
        m("look left", 3000, t(0.25f, 0.72f), p(0, -2, -15, 0, 0, 0), p(0, -2, -16, 1, 0, 0)),
        m("look right", 2800, t(0.25f, 0.72f), p(0, 2, 12, -1, 0, 0), p(0, 2, 13, -2, 0, 0)),
        m("look up, thinking", 3400, t(0.3f, 0.75f), p(0.004f, 0, -6, -11, 0.8f, 0), p(0.004f, 0, -8, -12, 0.8f, 0)),
        m("slow nod", 2400, t(0.3f, 0.55f, 0.8f), p(0, 0, 0, 7, 0, 0), p(0, 0, 0, 1, 0, 0), p(0, 0, 0, 5, 0, 0)),
        m("single nod", 1300, t(0.4f), p(-0.003f, 0, 0, 8, 0, 0)),
        m("head tilt left", 2600, t(0.3f, 0.7f), p(0, 0, 3, 2, -2.4f, 0), p(0, 0, 3, 2, -2.6f, 0)),
        m("head tilt right", 2600, t(0.3f, 0.7f), p(0, 0, 5, 1, 2.4f, 0), p(0, 0, 5, 1, 2.6f, 0)),
        m("shrug", 1700, t(0.3f, 0.55f), p(0.03f, 0, 0, 3, 0, 5), p(0.028f, 0, 0, 4, 0, 4)),
        m("deep breath", 3600, t(0.45f, 0.6f), p(0.022f, 0, 0, -3, 0, 1), p(0.022f, 0, 0, -3, 0, 1)),
        m("sigh", 3000, t(0.3f, 0.65f), p(0.018f, 0, 0, -2, 0, 0), p(-0.012f, 0, 0, 7, 0, -2)),
        m("weight shift left", 3800, t(0.3f, 0.75f), p(0, -4, -2, 0, -1.8f, -2), p(0, -4, -2, 0, -1.8f, -2)),
        m("weight shift right", 3800, t(0.3f, 0.75f), p(0, 4, 2, 0, 1.8f, 2), p(0, 4, 2, 0, 1.8f, 2)),
        m("arm sway", 2400, t(0.3f, 0.65f), p(0, 0, 0, 0, 0.4f, 8), p(0, 0, 0, 0, -0.3f, -6)),
        m("gentle sway", 3200, t(0.25f, 0.5f, 0.75f), p(0, 1, 0, 0, 0.5f, 4), p(0, -1, 0, 0, -0.5f, -4),
                p(0, 0.5f, 0, 0, 0.3f, 2)),
        m("look around", 3800, t(0.25f, 0.4f, 0.65f, 0.8f), p(0, -2, -14, 0, 0, 0), p(0, -2, -14, -1, 0, 0),
                p(0, 2, 15, -2, 0, 0), p(0, 2, 14, -1, 0, 0)),
        m("dip", 800, t(0.35f), p(-0.004f, 0, 0, 4, 0, 0)),
        m("turn to viewer", 3200, t(0.3f, 0.75f), p(0, -9, -8, -1, 0, 0), p(0, -9, -9, -1, 0, 0)),
        m("lean in", 2600, t(0.3f, 0.7f), p(-0.01f, 5, 3, 5, 0.6f, 0), p(-0.01f, 5, 3, 5, 0.6f, 0)),
        m("lean back", 2800, t(0.3f, 0.7f), p(0.01f, -2, 0, -5, -0.4f, 0), p(0.01f, -2, 0, -6, -0.4f, 0)),
        m("glance down", 2400, t(0.3f, 0.7f), p(0, 0, 3, 14, 0, 0), p(0, 0, 4, 13, 0, 0)),
        m("small head shake", 1600, t(0.2f, 0.42f, 0.62f, 0.8f), p(0, 0, 5, 2, 0, 0), p(0, 0, -5, 2, 0, 0),
                p(0, 0, 4, 2, 0, 0), p(0, 0, -3, 1, 0, 0)),
        m("ponder", 4200, t(0.25f, 0.8f), p(0, 0, -7, -7, -0.8f, 3), p(0, 0, -9, -8, -0.8f, 3)),
        m("stretch neck", 2600, t(0.3f, 0.6f), p(0.012f, 0, 0, -10, 0, 0), p(0.01f, 0, 6, -4, 0.8f, 0)),
        m("restless", 2400, t(0.3f, 0.65f), p(0, 3, 2, 0, 0.6f, 3), p(0, -3, -2, 0, -0.6f, -3)),
        m("agreeing nods", 2200, t(0.18f, 0.36f, 0.54f, 0.72f), p(0, 0, 0, 5, 0, 0), p(0, 0, 0, 0, 0, 0),
                p(0, 0, 0, 5, 0, 0), p(0, 0, 0, 0, 0, 0)),
        m("side glance left", 1400, t(0.25f, 0.6f), p(0, 0, -20, 1, 0, 0), p(0, 0, -19, 1, 0, 0)),
        m("side glance right", 1400, t(0.25f, 0.6f), p(0, 0, 18, 2, 0, 0), p(0, 0, 18, 2, 0, 0)),
        m("settle", 3000, t(0.4f, 0.75f), p(-0.012f, -2, 0, 2, 0.8f, -2), p(-0.012f, -2, 0, 2, 0.8f, -2)),
        m("proud chin", 3000, t(0.3f, 0.75f), p(0.01f, -3, -2, -7, 0, 0), p(0.01f, -3, -2, -7, 0, 0)),
        m("listen", 3200, t(0.3f, 0.75f), p(0, 0, 6, 3, -1.6f, 0), p(0, 0, 6, 3, -1.6f, 0)),
        m("curious", 2800, t(0.3f, 0.7f), p(0, 1, 10, -4, 2, 0), p(0, 1, 10, -4, 2, 0)),
        m("shift feet", 3000, t(0.3f, 0.65f), p(0, 1, 0, 0, 1.2f, -3), p(0, -1, 0, 0, -1.2f, 3)),
        m("loose arms", 2200, t(0.35f, 0.7f), p(0, 0, 0, 1, 0, -6), p(0, 0, 0, 1, 0, 3)),
        m("look far away", 4400, t(0.25f, 0.8f), p(0, -1, -10, -4, 0, 0), p(0, -1, -11, -5, 0, 0)),
        m("tired breath", 3800, t(0.45f, 0.7f), p(0.018f, 0, 0, 2, 0, 0), p(-0.008f, 0, 0, 6, 0, -1)),
        m("small bow", 2000, t(0.35f, 0.6f), p(-0.01f, 3, 2, 12, 0, 0), p(-0.01f, 3, 2, 11, 0, 0)),
        m("quick look back", 1800, t(0.25f, 0.6f), p(0, -6, -14, 0, -0.5f, 0), p(0, -6, -13, 0, -0.5f, 0)),
    };
    public static final int MOTION_COUNT = 38;

    /** Motions that greet a new line: toward the text, a nod, a lean in. */
    static final int[] REACTIONS = {0, 5, 18, 31, 36, 2, 25};

    private long random;
    private final float breathMs;
    private final float breathDepth;
    private final int[] recent = new int[NO_REPEAT];
    private int recentCount;
    private int recentNext;
    private int current = -1;
    private double start;
    private double end;
    private double nextAt;
    private boolean started;
    private final float[] blendFrom = new float[CHANNELS];
    private double blendStart = Double.NEGATIVE_INFINITY;
    private final float[] pose = new float[CHANNELS];
    private final float[] scratch = new float[CHANNELS];
    private int played;
    private long seen;

    /** An idle for one NPC: the same seed plays the same motions. */
    public PortraitIdle(long seed) {
        random = seed ^ 0x5DEECE66DL;
        breathMs = 3700 + nextFloat() * 1100;
        breathDepth = 0.010f + nextFloat() * 0.004f;
    }

    /** A seed from the NPC's name, so each NPC keeps its own rhythm. */
    public static long seedFor(String speaker) {
        long h = 1125899906842597L;
        for (int i = 0; i < speaker.length(); i++) {
            h = 31 * h + speaker.charAt(i);
        }
        return h;
    }

    /**
     * Updates the pose to {@code now} (UI milliseconds). With {@code motion} false the resting
     * pose holds still.
     */
    public void update(double now, boolean motion) {
        if (!motion) {
            System.arraycopy(REST, 0, pose, 0, CHANNELS);
            return;
        }
        if (!started || now < start - 1) {
            started = true;
            current = -1;
            end = now;
            nextAt = now + 400;
            blendStart = Double.NEGATIVE_INFINITY;
        }
        if (current >= 0 && now >= end) {
            current = -1;
            nextAt = end + REST_MIN_MS + nextFloat() * (REST_MAX_MS - REST_MIN_MS);
        }
        if (current < 0 && now >= nextAt) {
            begin(pick(null), now);
        }
        evaluate(now, scratch);
        double b = (now - blendStart) / BLEND_MS;
        if (b < 1) {
            float k = smooth((float) Math.max(0, b));
            for (int i = 0; i < CHANNELS; i++) {
                scratch[i] = blendFrom[i] + (scratch[i] - blendFrom[i]) * k;
            }
        }
        // The breath: per-NPC rate and depth, its depth drifting slowly so no two breaths match.
        double depth = breathDepth * (0.8 + 0.2 * Math.sin(now / (breathMs * 3.7) * 2 * Math.PI));
        float breath = (float) (Math.sin(now / breathMs * 2 * Math.PI) * depth);
        for (int i = 0; i < CHANNELS; i++) {
            pose[i] = REST[i] + scratch[i];
        }
        pose[LIFT] += breath;
        pose[HEAD_PITCH] -= breath * 40; // the chin lifts a touch on the in-breath
    }

    /** A new line started: greet it with a reaction, blended in from the current pose. */
    public void react(double now) {
        if (!started) {
            update(now, true);
        }
        evaluate(now, blendFrom);
        blendStart = now;
        begin(pick(REACTIONS), now);
    }

    private void begin(int index, double now) {
        current = index;
        start = now;
        end = now + MOTIONS[index].ms();
        recent[recentNext] = index;
        recentNext = (recentNext + 1) % NO_REPEAT;
        recentCount = Math.min(NO_REPEAT, recentCount + 1);
        played++;
        seen |= 1L << index;
    }

    /** A random motion (from {@code among}, or all) that is not one of the recent ones. */
    private int pick(int[] among) {
        int size = among == null ? MOTIONS.length : among.length;
        int offset = (int) (nextFloat() * size);
        for (int step = 0; step < size; step++) {
            int index = among == null ? (offset + step) % size : among[(offset + step) % size];
            if (!isRecent(index)) {
                return index;
            }
        }
        // Every candidate is recent (only possible for the short reaction list): any but the last.
        int last = last();
        for (int step = 0; step < size; step++) {
            int index = among == null ? (offset + step) % size : among[(offset + step) % size];
            if (index != last) {
                return index;
            }
        }
        return among == null ? offset : among[offset];
    }

    private boolean isRecent(int index) {
        for (int i = 0; i < recentCount; i++) {
            if (recent[i] == index) {
                return true;
            }
        }
        return false;
    }

    private int last() {
        return recentCount == 0 ? -1 : recent[(recentNext + NO_REPEAT - 1) % NO_REPEAT];
    }

    /** The current motion's offsets at {@code now}, into {@code out}. */
    private void evaluate(double now, float[] out) {
        if (current < 0) {
            Arrays.fill(out, 0);
            return;
        }
        Motion motion = MOTIONS[current];
        float f = (float) Math.min(1, Math.max(0, (now - start) / motion.ms()));
        float[] at = motion.at();
        float[][] keys = motion.keys();
        int n = at.length;
        // Find the span: before the first key, between two keys, or after the last.
        float t0 = 0;
        float[] from = null;
        float t1 = 1;
        float[] to = null;
        for (int i = 0; i <= n; i++) {
            float ti = i < n ? at[i] : 1;
            if (f <= ti) {
                t1 = ti;
                to = i < n ? keys[i] : null;
                break;
            }
            t0 = ti;
            from = i < n ? keys[i] : null;
        }
        float k = t1 > t0 ? smooth((f - t0) / (t1 - t0)) : 1;
        for (int c = 0; c < CHANNELS; c++) {
            float a = from == null ? 0 : from[c];
            float b = to == null ? 0 : to[c];
            out[c] = a + (b - a) * k;
        }
    }

    private static float smooth(float x) {
        x = Math.min(1, Math.max(0, x));
        return x * x * (3 - 2 * x);
    }

    /** SplitMix64: deterministic, no allocation. */
    private float nextFloat() {
        long z = (random += 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (z >>> 40) / (float) (1L << 24);
    }

    public float lift() {
        return pose[LIFT];
    }

    public float bodyYaw() {
        return pose[BODY_YAW];
    }

    public float headYaw() {
        return pose[HEAD_YAW];
    }

    public float headPitch() {
        return pose[HEAD_PITCH];
    }

    public float lean() {
        return pose[LEAN];
    }

    public float arm() {
        return pose[ARM];
    }

    /** The motion playing now, or -1 while resting. */
    int current() {
        return current;
    }

    /** How many motions have started. */
    public int played() {
        return played;
    }

    /** How many different motions have started. */
    public int distinct() {
        return Long.bitCount(seen);
    }

    static String name(int index) {
        return MOTIONS[index].name();
    }
}
