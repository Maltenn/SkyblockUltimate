package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class BloodMotionTest {
    private final BloodMotion motion = new BloodMotion();
    private final Vec3 anchor = new Vec3(0, 64, 0);

    private HeadStand head(int id, Vec3 place) {
        return new HeadStand(id, Optional.empty(), "", place, OptionalLong.empty());
    }

    private HeadStand head(int id, double x) {
        return head(id, anchor.add(x, 0, 0));
    }

    private BloodMotion.Read read(double tick, boolean spoken) {
        return new BloodMotion.Read((long) (tick * 50), tick, true, spoken, BloodTimes.EARLY, BloodTimes.LATE);
    }

    private void scan(double tick, HeadStand... heads) {
        motion.update(List.of(heads), p -> p.distanceTo(anchor) <= 10, read(tick, false));
    }

    /** One flight as the server flies it, seen every fourth tick through the client's smoothing and the given faults. */
    private void fly(Vec3 start, Vec3 way, BloodTimes.Flight real, boolean spoken, DoubleUnaryOperator shown,
                     double tolerance, double blocks) {
        double began = 101.5, length = way.distanceTo(new Vec3(0, 0, 0));
        double landing = began + real.ticks();
        for (double tick = 80; tick < landing; tick += 4) {
            double done = Math.clamp((shown.applyAsDouble(tick) - began) / real.ticks(), 0, 1) * real.distance() / length;
            motion.update(List.of(head(1, start.add(way.x() * done, way.y() * done, way.z() * done))), p -> true, read(tick, spoken));
            if (tick < began + 14) continue;
            var track = motion.flying(tick).getFirst();
            assertEquals(landing - tick, track.left(tick), Math.min(tolerance, track.margin() + 0.01), "at " + (tick - began));
            double k = real.distance() / length;
            assertTrue(track.stop().distanceTo(start.add(way.x() * k, way.y() * k, way.z() * k)) < blocks,
                    track.stop() + " at " + (tick - began));
            assertEquals(!spoken, track.early);
        }
    }

    @ParameterizedTest
    @CsvSource({"0, false", "90, false", "180, false", "270, false", "0, true", "90, true", "180, true", "270, true"})
    void everyRotationAndBothSpeeds(int degrees, boolean spoken) {
        double a = Math.toRadians(degrees + 20);
        fly(new Vec3(-100, 80, -60), new Vec3(Math.cos(a) * 9, -4, Math.sin(a) * 9),
                spoken ? BloodTimes.LATE : BloodTimes.EARLY, spoken, t -> t - 1.5, 4, 0.2);
        motion.update(List.of(), p -> true, read(200, spoken));
        assertTrue(motion.flying(200).isEmpty());
        assertEquals(1, motion.launches());
        assertEquals(spoken, motion.resumed());
    }

    /** Hypixel's times vary from 37 to 41 ticks. */
    @ParameterizedTest
    @ValueSource(ints = {37, 38, 39, 40, 41})
    void theMarginCoversTheSpread(int ticks) {
        fly(anchor, new Vec3(3, -1, 7), new BloodTimes.Flight(11.9, ticks), true, t -> t - 1, 4, 0.2);
    }

    /** Position packets come every third tick and one in four of them is lost. */
    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5})
    void lostPackets(long seed) {
        var random = new Random(seed);
        var last = new double[]{0};
        fly(anchor, new Vec3(-8, 2, 3), BloodTimes.EARLY, false, t -> {
            if (random.nextInt(4) > 0) last[0] = t - t % 3;
            return last[0];
        }, 12, 0.2);
    }

    @Test
    void aStallIsNotALanding() {
        // Without heartbeats our clock runs on for 40 ticks while the server stands still.
        var early = BloodTimes.EARLY;
        for (int tick = 0; tick <= 200; tick += 4) {
            double server = tick <= 40 ? tick : Math.max(40, tick - 40);
            double x = Math.clamp((server - 10) * early.speed(), 0, early.distance());
            scan(tick, head(1, x));
            double left = 10 + early.ticks() - server;
            if (tick > 100 && left > REST_SURE) {
                var track = motion.flying(tick).getFirst();
                assertEquals(left, track.left(tick), track.margin() + 0.01, "at " + tick);
            }
        }
        assertTrue(motion.flying(200).isEmpty());
        assertEquals(early.distance(), motion.distance(true), 1e-6, "it was seen lying there");
    }

    private static final double REST_SURE = 4;

    @Test
    void seenOnlyOnTheWay() {
        // Coming into the room late: the first look is in the middle of the flight.
        var late = BloodTimes.LATE;
        for (int tick = 20; tick < 38; tick += 4) {
            motion.update(List.of(head(1, tick * late.speed())), p -> true, read(tick, true));
        }
        var track = motion.flying(36).getFirst();
        assertTrue(track.margin() >= 7, "says how unsure it is");
        assertEquals(new Vec3(1, 0, 0), direction(track), "the direction is right all the same");
        motion.update(List.of(), p -> true, read(40, true));
        assertEquals(0, motion.ticks(false), "and nothing is learned from it");
    }

    private static Vec3 direction(BloodMotion.Track track) {
        var way = new Vec3(track.stop().x() - track.start.x(), track.stop().y() - track.start.y(), track.stop().z() - track.start.z());
        double length = way.distanceTo(new Vec3(0, 0, 0));
        return new Vec3(way.x() / length, way.y() / length, way.z() / length);
    }

    @Test
    void theFirstToStandUpComesFirst() {
        var ids = new ArrayList<Integer>();
        scan(0, head(1, 0), head(2, 0), head(3, 0));
        scan(4, head(1, 0), head(2, 1), head(3, 0));
        scan(8, head(1, 0), head(2, 2), head(3, 1));
        scan(12, head(1, 1), head(2, 3), head(3, 2));
        motion.flying(12).forEach(t -> ids.add(t.id));
        assertEquals(List.of(2, 3, 1), ids);
    }

    @Test
    void onlyWhatTakesOffInsideCounts() {
        scan(0, head(1, 11), head(2, 9));
        scan(4, head(1, 8), head(2, 7));
        scan(8, head(1, 6), head(2, 5));
        assertEquals(1, motion.flying(8).size());
        assertEquals(1, motion.launches());
        motion.stopAccepting();
        scan(12, head(2, 4), head(4, 0));
        scan(16, head(2, 3), head(4, 2));
        assertEquals(1, motion.launches());
        assertEquals(1, motion.tracks().size());
    }

    @Test
    void standsThatNeverMovedAreForgotten() {
        scan(0, head(1, 1));
        scan(4);
        assertEquals(1, motion.tracks().size());
        scan(100);
        assertTrue(motion.tracks().isEmpty());
    }
}
