package io.github.maltenn.skyblockultimate.features.world.fairy;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SoulRouteTest {
    private static final Vec3 START = new Vec3(0, 0, 0);

    private double length(List<Pos> points) {
        double total = 0;
        Vec3 p = START;
        for (var point : points) {
            total += p.distanceTo(point.center());
            p = point.center();
        }
        return total;
    }

    @Test void improvesOrTiesNearestAndKeepsFirst() {
        var random = new Random(13);
        for (int size : List.of(10, 120, 160)) {
            var input = IntStream.range(0, size).mapToObj(i -> new Pos(i, random.nextInt(80), random.nextInt(200))).toList();
            var nearest = List.of(SoulRoute.nearest(START, null, input));
            var route = SoulRoute.plan(START, input);
            assertEquals(Math.min(120, size), route.size());
            assertEquals(nearest.getFirst(), route.getFirst());
            assertEquals(new HashSet<>(nearest), new HashSet<>(route));
            assertTrue(length(route) <= length(nearest) + 1e-8);
            if (size == 120) {
                for (int i = 0; i < 30; i++) SoulRoute.plan(START, input);
                long[] times = new long[21];
                for (int i = 0; i < times.length; i++) {
                    long start = System.nanoTime();
                    route = SoulRoute.plan(START, input);
                    times[i] = System.nanoTime() - start;
                    assertEquals(size, route.size());
                }
                java.util.Arrays.sort(times);
                assertTrue(times[10] < 2_000_000, "median ns: " + times[10]);
            }
        }
    }
}
