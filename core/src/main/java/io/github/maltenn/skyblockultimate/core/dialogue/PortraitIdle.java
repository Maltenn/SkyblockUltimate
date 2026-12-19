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
 * <p>Very subtle on purpose (round 8, Marc: "it should be very subtle"): every offset is half of
 * round 7's, every motion takes half as long again, the rests between are three to four times
 * longer, and the larger looks and turns ({@link #big}) come up a quarter as often as the rest.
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

    /**
     * The resting pose: the body a quarter turned toward the text on the right, the head turned back
     * so the face looks at the player (round 9, Marc: "them all looking away feels weird"). Before,
     * the head went 8 degrees further than the body and 4 down.
     */
    static final float[] REST = {0, 12, -6, 1, 0, 0};
    /** How many of the last motions are never picked again next. */
    public static final int NO_REPEAT = 8;
    /** Rest between motions, in milliseconds. */
    static final double REST_MIN_MS = 2000;
    static final double REST_MAX_MS = 6500;
    /** A motion whose largest turn or tilt of the head reaches this many degrees is a big one. */
    static final float BIG_DEGREES = 5.5f;
    /** How often a big motion that comes up is let through. */
    static final float BIG_CHANCE = 0.25f;
    /** Blend into a reaction from wherever the pose was. */
    static final double BLEND_MS = 450;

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
        m("glance at text", 3900, t(0.25f, 0.75f), p(0, 0, 4.5f, 3.5f, 0, 0), p(0, 0, 4.5f, 4, 0, 0)),
        m("look left", 4500, t(0.25f, 0.72f), p(0, -1, -7.5f, 0, 0, 0), p(0, -1, -8, 0.5f, 0, 0)),
        m("look right", 4200, t(0.25f, 0.72f), p(0, 1, 6, -0.5f, 0, 0), p(0, 1, 6.5f, -1, 0, 0)),
        m("look up, thinking", 5100, t(0.3f, 0.75f), p(0.002f, 0, -3, -5.5f, 0.4f, 0), p(0.002f, 0, -4, -6, 0.4f, 0)),
        m("slow nod", 3600, t(0.3f, 0.55f, 0.8f), p(0, 0, 0, 3.5f, 0, 0), p(0, 0, 0, 0.5f, 0, 0), p(0, 0, 0, 2.5f, 0, 0)),
        m("single nod", 2000, t(0.4f), p(-0.0015f, 0, 0, 4, 0, 0)),
        m("head tilt left", 3900, t(0.3f, 0.7f), p(0, 0, 1.5f, 1, -1.2f, 0), p(0, 0, 1.5f, 1, -1.3f, 0)),
        m("head tilt right", 3900, t(0.3f, 0.7f), p(0, 0, 2.5f, 0.5f, 1.2f, 0), p(0, 0, 2.5f, 0.5f, 1.3f, 0)),
        m("shrug", 2600, t(0.3f, 0.55f), p(0.015f, 0, 0, 1.5f, 0, 2.5f), p(0.014f, 0, 0, 2, 0, 2)),
        m("deep breath", 5400, t(0.45f, 0.6f), p(0.011f, 0, 0, -1.5f, 0, 0.5f), p(0.011f, 0, 0, -1.5f, 0, 0.5f)),
        m("sigh", 4500, t(0.3f, 0.65f), p(0.009f, 0, 0, -1, 0, 0), p(-0.006f, 0, 0, 3.5f, 0, -1)),
        m("weight shift left", 5700, t(0.3f, 0.75f), p(0, -2, -1, 0, -0.9f, -1), p(0, -2, -1, 0, -0.9f, -1)),
        m("weight shift right", 5700, t(0.3f, 0.75f), p(0, 2, 1, 0, 0.9f, 1), p(0, 2, 1, 0, 0.9f, 1)),
        m("arm sway", 3600, t(0.3f, 0.65f), p(0, 0, 0, 0, 0.2f, 4), p(0, 0, 0, 0, -0.15f, -3)),
        m("gentle sway", 4800, t(0.25f, 0.5f, 0.75f), p(0, 0.5f, 0, 0, 0.25f, 2), p(0, -0.5f, 0, 0, -0.25f, -2),
                p(0, 0.25f, 0, 0, 0.15f, 1)),
        m("look around", 5700, t(0.25f, 0.4f, 0.65f, 0.8f), p(0, -1, -7, 0, 0, 0), p(0, -1, -7, -0.5f, 0, 0),
                p(0, 1, 7.5f, -1, 0, 0), p(0, 1, 7, -0.5f, 0, 0)),
        m("dip", 1200, t(0.35f), p(-0.002f, 0, 0, 2, 0, 0)),
        m("turn to viewer", 4800, t(0.3f, 0.75f), p(0, -4.5f, -4, -0.5f, 0, 0), p(0, -4.5f, -4.5f, -0.5f, 0, 0)),
        m("lean in", 3900, t(0.3f, 0.7f), p(-0.005f, 2.5f, 1.5f, 2.5f, 0.3f, 0), p(-0.005f, 2.5f, 1.5f, 2.5f, 0.3f, 0)),
        m("lean back", 4200, t(0.3f, 0.7f), p(0.005f, -1, 0, -2.5f, -0.2f, 0), p(0.005f, -1, 0, -3, -0.2f, 0)),
        m("glance down", 3600, t(0.3f, 0.7f), p(0, 0, 1.5f, 7, 0, 0), p(0, 0, 2, 6.5f, 0, 0)),
        m("small head shake", 2400, t(0.2f, 0.42f, 0.62f, 0.8f), p(0, 0, 2.5f, 1, 0, 0), p(0, 0, -2.5f, 1, 0, 0),
                p(0, 0, 2, 1, 0, 0), p(0, 0, -1.5f, 0.5f, 0, 0)),
        m("ponder", 6300, t(0.25f, 0.8f), p(0, 0, -3.5f, -3.5f, -0.4f, 1.5f), p(0, 0, -4.5f, -4, -0.4f, 1.5f)),
        m("stretch neck", 3900, t(0.3f, 0.6f), p(0.006f, 0, 0, -5, 0, 0), p(0.005f, 0, 3, -2, 0.4f, 0)),
        m("restless", 3600, t(0.3f, 0.65f), p(0, 1.5f, 1, 0, 0.3f, 1.5f), p(0, -1.5f, -1, 0, -0.3f, -1.5f)),
        m("agreeing nods", 3300, t(0.18f, 0.36f, 0.54f, 0.72f), p(0, 0, 0, 2.5f, 0, 0), p(0, 0, 0, 0, 0, 0),
                p(0, 0, 0, 2.5f, 0, 0), p(0, 0, 0, 0, 0, 0)),
        m("side glance left", 2100, t(0.25f, 0.6f), p(0, 0, -10, 0.5f, 0, 0), p(0, 0, -9.5f, 0.5f, 0, 0)),
        m("side glance right", 2100, t(0.25f, 0.6f), p(0, 0, 9, 1, 0, 0), p(0, 0, 9, 1, 0, 0)),
        m("settle", 4500, t(0.4f, 0.75f), p(-0.006f, -1, 0, 1, 0.4f, -1), p(-0.006f, -1, 0, 1, 0.4f, -1)),
        m("proud chin", 4500, t(0.3f, 0.75f), p(0.005f, -1.5f, -1, -3.5f, 0, 0), p(0.005f, -1.5f, -1, -3.5f, 0, 0)),
        m("listen", 4800, t(0.3f, 0.75f), p(0, 0, 3, 1.5f, -0.8f, 0), p(0, 0, 3, 1.5f, -0.8f, 0)),
        m("curious", 4200, t(0.3f, 0.7f), p(0, 0.5f, 5, -2, 1, 0), p(0, 0.5f, 5, -2, 1, 0)),
        m("shift feet", 4500, t(0.3f, 0.65f), p(0, 0.5f, 0, 0, 0.6f, -1.5f), p(0, -0.5f, 0, 0, -0.6f, 1.5f)),
        m("loose arms", 3300, t(0.35f, 0.7f), p(0, 0, 0, 0.5f, 0, -3), p(0, 0, 0, 0.5f, 0, 1.5f)),
        m("look far away", 6600, t(0.25f, 0.8f), p(0, -0.5f, -5, -2, 0, 0), p(0, -0.5f, -5.5f, -2.5f, 0, 0)),
        m("tired breath", 5700, t(0.45f, 0.7f), p(0.009f, 0, 0, 1, 0, 0), p(-0.004f, 0, 0, 3, 0, -0.5f)),
        m("small bow", 3000, t(0.35f, 0.6f), p(-0.005f, 1.5f, 1, 6, 0, 0), p(-0.005f, 1.5f, 1, 5.5f, 0, 0)),
        m("quick look back", 2700, t(0.25f, 0.6f), p(0, -3, -7, 0, -0.25f, 0), p(0, -3, -6.5f, 0, -0.25f, 0)),
    };
    public static final int MOTION_COUNT = 38;

    /** Motions that greet a new line: toward the text, a nod, a lean in. */
    static final int[] REACTIONS = {0, 5, 18, 31, 36, 2, 25};

    /** The motions that move the head the most, one bit each: the rare ones. */
    private static final long BIG = bigOnes();

    private static long bigOnes() {
        long bits = 0;
        for (int i = 0; i < MOTIONS.length; i++) {
            for (float[] key : MOTIONS[i].keys()) {
                if (Math.max(Math.abs(key[HEAD_YAW]), Math.abs(key[HEAD_PITCH])) >= BIG_DEGREES) {
                    bits |= 1L << i;
                }
            }
        }
        return bits;
    }

    static boolean big(int index) {
        return (BIG >> index & 1) != 0;
    }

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
        breathMs = 4800 + nextFloat() * 1400;
        breathDepth = 0.005f + nextFloat() * 0.002f;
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
            nextAt = now + 1200;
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
        if (among == null && big(offset) && nextFloat() >= BIG_CHANCE) {
            // A big one, and not its turn: any other, so the usual motion is a small one.
            do {
                offset = (int) (nextFloat() * size);
            } while (big(offset));
        }
        boolean smallOnly = among == null && !big(offset);
        for (int step = 0; step < size; step++) {
            int index = among == null ? (offset + step) % size : among[(offset + step) % size];
            if (!isRecent(index) && !(smallOnly && big(index))) {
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
