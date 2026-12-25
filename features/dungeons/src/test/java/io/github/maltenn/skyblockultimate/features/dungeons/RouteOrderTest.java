package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RouteOrderTest {
    private static List<Integer> round(double from, double... places) {
        return RouteOrder.round(IntStream.range(0, places.length).mapToDouble(i -> Math.abs(places[i] - from)).toArray(),
                (a, b) -> Math.abs(places[a] - places[b]));
    }

    @Test void noGoingBackAndForth() {
        assertEquals(List.of(0, 1, 2, 3), round(0, -3, 4, 12, 20));
        assertEquals(List.of(3, 2, 1, 0), round(16, -3, 4, 12, 20));
        assertEquals(List.of(), round(0));
        assertEquals(List.of(0), round(0, 5));
    }

    @Test void aWayThatOnlyLeadsDownCountsInItsDirection() {
        // From the balcony (0) down to 1 is a drop; back up is a long way around.
        double[][] cost = {{0, 2, 9}, {40, 0, 9}, {40, 9, 0}};
        assertEquals(List.of(0, 1, 2), RouteOrder.round(new double[] {12, 10, 11}, (a, b) -> cost[a][b]));
    }

    @Test void manyPlacesStayCheap() {
        double[] places = IntStream.range(0, 24).mapToDouble(i -> i * 7 % 24).toArray();
        var order = round(-1, places);
        assertEquals(24, order.size());
        for (int i = 0; i < 24; i++) assertEquals(i, places[order.get(i)], .01);
    }
}
