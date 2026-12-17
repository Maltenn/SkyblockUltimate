package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.FillModel.*;
import static io.github.maltenn.skyblockultimate.features.items.OrderBook.HOUR;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class FillModelTest {
    private final long now = 10 * HOUR;
    private long knownAt = now - HOUR, bestAt = now, placed = HOUR;
    private boolean buy = true;
    private double price = 5;
    private long amount = 100;
    private OptionalDouble rate = OptionalDouble.of(40);
    private Depth depth = new Depth("W", true, List.of(new Level(6, 10, 1), new Level(5, 85, 2)), now);
    private Tuning tuning = new Tuning(60000, .5, 1.5, 6 * HOUR);

    private Estimate run(double top) {
        return estimate(new Input(buy, price, amount, 20, knownAt, top == 0 ? OptionalDouble.empty()
                : OptionalDouble.of(top), bestAt, placed, Optional.ofNullable(depth), rate, 0, tuning), now);
    }

    @Test void readingWinsAndOldPricesCannotProveAnything() {
        knownAt = now;
        assertEquals(new Estimate(Status.READ, 20), run(4));
        knownAt -= HOUR;
        assertEquals(new Estimate(Status.UNKNOWN, 20), run(0));
        bestAt = knownAt - 1;
        assertEquals(Status.UNKNOWN, run(4).status());
        amount = 20;
        assertEquals(Status.READ, run(0).status());
    }

    @Test void goneOnEitherSide() {
        assertEquals(new Estimate(Status.LIKELY_FILLED, 100), run(4.9));
        buy = false;
        assertEquals(new Estimate(Status.LIKELY_FILLED, 100), run(5.1));
        assertEquals(Status.QUEUED, run(4.9).status());
        assertEquals(-1, run(5).aheadHigh());
    }

    @Test void tiedAndQueued() {
        assertEquals(new Estimate(Status.FILLING, 35, 80, 0, 5, HOUR / 3, 7 * HOUR / 2), run(5));
        assertEquals(new Estimate(Status.QUEUED, 20, 70, 10, 15, 2 * HOUR / 3, 19 * HOUR / 4), run(6));
        price = 4;
        assertEquals(new Estimate(Status.QUEUED, 20, 20, 95, -1, 175 * HOUR / 60, -1), run(6));
        depth = null;
        assertEquals(1, run(6).aheadLow());
        rate = OptionalDouble.empty();
        assertEquals(new Estimate(Status.FILLING, 20, 100, -1, -1, -1, -1), run(4));
        assertEquals(100, run(6).high());
    }

    @Test void oldDepthCannotNarrowTheRange() {
        for (long time : List.of(placed - 1, placed, now - 7 * HOUR, now + 1)) {
            depth = new Depth("W", true, depth.levels(), time);
            assertEquals(new Estimate(Status.FILLING, 20, 80, -1, -1, HOUR / 3, -1), run(5));
        }
    }

    @Test void tuningAndBounds() {
        tuning = new Tuning(60000, .25, 3, HOUR);
        assertEquals(25, run(5).low());
        assertEquals(100, run(5).high());
        rate = OptionalDouble.of(10000);
        assertEquals(100, run(5).low());
        rate = OptionalDouble.of(1);
        assertEquals(20, run(5).low());
    }

    @Test void invalidInputs() {
        var unknown = new Estimate(Status.UNKNOWN, 20);
        bestAt++;
        assertEquals(unknown, run(5));
        bestAt--;
        rate = OptionalDouble.of(-1);
        assertEquals(unknown, run(4));
        rate = OptionalDouble.empty();
        price = Double.NaN;
        assertEquals(unknown, run(4));
        price = 0;
        assertEquals(unknown, run(4));
        price = 5;
        amount = 0;
        assertEquals(unknown, run(4));
    }
}
