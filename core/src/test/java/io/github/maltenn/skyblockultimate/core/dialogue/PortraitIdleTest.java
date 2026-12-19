package io.github.maltenn.skyblockultimate.core.dialogue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PortraitIdleTest {
    private static final double FRAME = 1000 / 60.0;

    /** The motions started while playing {@code ms} at 60 frames a second, in order. */
    private static List<Integer> play(PortraitIdle idle, double from, double ms) {
        List<Integer> started = new ArrayList<>();
        int played = idle.played();
        for (double t = from; t < from + ms; t += FRAME) {
            idle.update(t, true);
            if (idle.played() != played) {
                played = idle.played();
                started.add(idle.current());
            }
        }
        return started;
    }

    @Test
    void thirtyToFortyDistinctSmallMotions() {
        assertEquals(PortraitIdle.MOTION_COUNT, PortraitIdle.MOTIONS.length);
        assertTrue(PortraitIdle.MOTION_COUNT >= 30 && PortraitIdle.MOTION_COUNT <= 40);
        assertTrue(PortraitIdle.MOTION_COUNT <= 64, "the distinct count is a 64-bit mask");
        Set<String> names = new HashSet<>();
        Set<String> shapes = new HashSet<>();
        for (PortraitIdle.Motion m : PortraitIdle.MOTIONS) {
            assertTrue(names.add(m.name()), "unique name: " + m.name());
            StringBuilder shape = new StringBuilder();
            float last = 0;
            for (int k = 0; k < m.at().length; k++) {
                assertTrue(m.at()[k] > last && m.at()[k] < 1, m.name() + ": keys in order inside the motion");
                last = m.at()[k];
                float[] key = m.keys()[k];
                assertEquals(PortraitIdle.CHANNELS, key.length, m.name());
                assertTrue(Math.abs(key[PortraitIdle.LIFT]) <= 0.0175f, m.name() + ": a lift, not a jump");
                assertTrue(Math.abs(key[PortraitIdle.BODY_YAW]) <= 5, m.name());
                assertTrue(Math.abs(key[PortraitIdle.HEAD_YAW]) <= 11, m.name());
                assertTrue(Math.abs(key[PortraitIdle.HEAD_PITCH]) <= 7.5f, m.name());
                assertTrue(Math.abs(key[PortraitIdle.LEAN]) <= 1.5f, m.name());
                assertTrue(Math.abs(key[PortraitIdle.ARM]) <= 5, m.name());
                shape.append(java.util.Arrays.toString(key));
            }
            assertTrue(m.ms() >= 1200 && m.ms() <= 7000, m.name());
            assertTrue(shapes.add(shape.toString()), m.name() + ": not a copy of another motion");
        }
        for (int r : PortraitIdle.REACTIONS) {
            assertTrue(r >= 0 && r < PortraitIdle.MOTION_COUNT);
        }
    }

    @Test
    void noMotionComesBackWithinTheLastEightAndMostAreSeenInHalfAnHour() {
        PortraitIdle idle = new PortraitIdle(PortraitIdle.seedFor("Farmhand Ezra"));
        List<Integer> started = play(idle, 0, 30 * 60_000);
        assertTrue(started.size() > 100, "a motion every eight seconds or so: " + started.size());
        for (int i = 0; i < started.size(); i++) {
            for (int j = Math.max(0, i - PortraitIdle.NO_REPEAT + 1); j < i; j++) {
                assertNotEquals(started.get(i), started.get(j), "no repeat within " + PortraitIdle.NO_REPEAT + " at " + i);
            }
        }
        assertTrue(new HashSet<>(started).size() >= 34, "variety: " + new HashSet<>(started).size());
        assertEquals(new HashSet<>(started).size(), idle.distinct());
    }

    @Test
    void itMostlyRestsAndTheBigMotionsAreRare() {
        int kinds = 0;
        for (int i = 0; i < PortraitIdle.MOTION_COUNT; i++) {
            kinds += PortraitIdle.big(i) ? 1 : 0;
        }
        assertTrue(kinds >= 6 && kinds <= 14, "big motions: " + kinds);
        int big = 0;
        int all = 0;
        double resting = 0;
        double time = 0;
        for (String name : List.of("Jacob", "Banker", "Elizabeth", "Mort", "Kat", "Fetchur")) {
            PortraitIdle idle = new PortraitIdle(PortraitIdle.seedFor(name));
            List<Integer> started = play(idle, 0, 20 * 60_000);
            all += started.size();
            big += (int) started.stream().filter(PortraitIdle::big).count();
            PortraitIdle again = new PortraitIdle(PortraitIdle.seedFor(name));
            for (double t = 0; t < 20 * 60_000; t += FRAME) {
                again.update(t, true);
                resting += again.current() < 0 ? FRAME : 0;
                time += FRAME;
            }
        }
        assertTrue(big > 0 && big < all * 0.15, "big " + big + " of " + all);
        assertTrue(resting > time * 0.45, "at rest " + resting / time);
    }

    @Test
    void theSameNpcPlaysTheSameSequenceAndAnotherNpcADifferentOne() {
        List<Integer> a = play(new PortraitIdle(PortraitIdle.seedFor("Jacob")), 0, 120_000);
        List<Integer> b = play(new PortraitIdle(PortraitIdle.seedFor("Jacob")), 0, 120_000);
        List<Integer> c = play(new PortraitIdle(PortraitIdle.seedFor("Banker")), 0, 120_000);
        assertEquals(a, b, "deterministic per seed");
        assertNotEquals(a, c, "each NPC its own rhythm");
    }

    @Test
    void aNewLineGetsAReactionThatBlendsInWithoutAJump() {
        PortraitIdle idle = new PortraitIdle(42);
        float[] before = new float[PortraitIdle.CHANNELS];
        float[] now = new float[PortraitIdle.CHANNELS];
        double t = 0;
        int reacted = 0;
        Set<Integer> reactions = new HashSet<>();
        int lastReaction = -1;
        for (int frame = 0; frame < 60 * 120; frame++, t += FRAME) {
            if (frame % 200 == 137) { // a new line every 3.3 s, mid-motion or at rest
                idle.react(t);
                int r = idle.current();
                assertTrue(contains(PortraitIdle.REACTIONS, r), "a reaction motion");
                assertNotEquals(lastReaction, r, "not the same reaction twice in a row");
                lastReaction = r;
                reactions.add(r);
                reacted++;
            }
            idle.update(t, true);
            sample(idle, now);
            if (frame > 0) {
                assertTrue(Math.abs(now[PortraitIdle.HEAD_YAW] - before[PortraitIdle.HEAD_YAW]) < 0.8f, "smooth yaw at " + t);
                assertTrue(Math.abs(now[PortraitIdle.HEAD_PITCH] - before[PortraitIdle.HEAD_PITCH]) < 0.8f, "smooth pitch at " + t);
                assertTrue(Math.abs(now[PortraitIdle.BODY_YAW] - before[PortraitIdle.BODY_YAW]) < 0.5f, "smooth body at " + t);
                assertTrue(Math.abs(now[PortraitIdle.LEAN] - before[PortraitIdle.LEAN]) < 0.15f, "smooth lean at " + t);
                assertTrue(Math.abs(now[PortraitIdle.ARM] - before[PortraitIdle.ARM]) < 0.4f, "smooth arm at " + t);
                assertTrue(Math.abs(now[PortraitIdle.LIFT] - before[PortraitIdle.LIFT]) < 0.0015f, "smooth lift at " + t);
            }
            System.arraycopy(now, 0, before, 0, now.length);
        }
        assertTrue(reacted > 30);
        assertTrue(reactions.size() >= 5, "reactions vary too: " + reactions);
    }

    @Test
    void itStaysSmallAroundARestingPoseTurnedTowardTheTextAndBreathes() {
        PortraitIdle idle = new PortraitIdle(7);
        float[] pose = new float[PortraitIdle.CHANNELS];
        float lowLift = Float.MAX_VALUE;
        float highLift = -Float.MAX_VALUE;
        for (double t = 0; t < 120_000; t += FRAME) {
            idle.update(t, true);
            sample(idle, pose);
            for (int c = 0; c < PortraitIdle.CHANNELS; c++) {
                float off = Math.abs(pose[c] - PortraitIdle.REST[c]);
                float limit = c == PortraitIdle.LIFT ? 0.025f : c == PortraitIdle.LEAN ? 1.5f : 11;
                assertTrue(off <= limit, "channel " + c + " off by " + off);
            }
            assertTrue(pose[PortraitIdle.BODY_YAW] > 5, "the body keeps facing the text");
            lowLift = Math.min(lowLift, pose[PortraitIdle.LIFT]);
            highLift = Math.max(highLift, pose[PortraitIdle.LIFT]);
        }
        assertTrue(highLift > 0.0045f && lowLift < -0.0045f, "it breathes");
    }

    @Test
    void reducedMotionHoldsTheRestingPose() {
        PortraitIdle idle = new PortraitIdle(1);
        float[] a = new float[PortraitIdle.CHANNELS];
        float[] b = new float[PortraitIdle.CHANNELS];
        idle.update(1234, false);
        sample(idle, a);
        idle.update(98_765, false);
        sample(idle, b);
        assertEquals(java.util.Arrays.toString(PortraitIdle.REST), java.util.Arrays.toString(a));
        assertEquals(java.util.Arrays.toString(a), java.util.Arrays.toString(b));
        assertTrue(a[PortraitIdle.BODY_YAW] > 0, "the body turned toward the text");
        assertTrue(Math.abs(a[PortraitIdle.BODY_YAW] + a[PortraitIdle.HEAD_YAW]) <= 8, "the face toward the player");
    }

    @Test
    void seedsComeFromTheName() {
        assertEquals(PortraitIdle.seedFor("Jacob"), PortraitIdle.seedFor("Jacob"));
        assertNotEquals(PortraitIdle.seedFor("Jacob"), PortraitIdle.seedFor("Jacoc"));
    }

    private static void sample(PortraitIdle idle, float[] out) {
        out[PortraitIdle.LIFT] = idle.lift();
        out[PortraitIdle.BODY_YAW] = idle.bodyYaw();
        out[PortraitIdle.HEAD_YAW] = idle.headYaw();
        out[PortraitIdle.HEAD_PITCH] = idle.headPitch();
        out[PortraitIdle.LEAN] = idle.lean();
        out[PortraitIdle.ARM] = idle.arm();
    }

    private static boolean contains(int[] values, int value) {
        for (int v : values) {
            if (v == value) {
                return true;
            }
        }
        return false;
    }
}
