package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.items.PlacedMinion.Beside;
import org.junit.jupiter.api.Test;

class PlacedMinionTest {
    private static final long HOUR = 3_600_000, NOW = 100 * HOUR;
    private static final Vec3 AT = new Vec3(-10.5, 70, 10.5);

    private static PlacedMinion minion(long readAt, long fullAt, Beside chest, long coins) {
        return new PlacedMinion(AT, "Snow Minion", 11, false, readAt, fullAt, 64, chest, coins, 0);
    }

    private static PlacedMinion full(long fullAt, Beside chest) { return minion(NOW, fullAt, chest, PlacedMinion.NONE); }

    @Test
    void timeUntilFull() {
        assertEquals("XI · full in 3h", full(NOW + 3 * HOUR, Beside.NOTHING).text(NOW, false));
        assertEquals("Snow XI · full in 45m", full(NOW + HOUR * 3 / 4, Beside.NOTHING).text(NOW, true));
        assertEquals("XI · full in 3d", full(NOW + 72 * HOUR, Beside.NOTHING).text(NOW, false));
        assertEquals("XI · full", full(NOW, Beside.NOTHING).text(NOW, false));
        assertEquals("XI", full(0, Beside.NOTHING).text(NOW, false));
        assertEquals(PlacedMinion.PLAIN, full(NOW + 3 * HOUR, Beside.NOTHING).color(NOW));
        assertEquals(PlacedMinion.WARN, full(NOW + HOUR / 2, Beside.NOTHING).color(NOW));
        assertEquals(PlacedMinion.FULL, full(NOW, Beside.NOTHING).color(NOW));
        assertEquals(PlacedMinion.GREY, full(NOW, Beside.NOTHING).color(NOW + PlacedMinion.OLD + 1));
    }

    @Test
    void theChestTakesTheRest() {
        // Two free slots at 64 items an hour are two hours more, from when the minion itself is full.
        assertEquals("XI · full in 5h", full(NOW + 3 * HOUR, new Beside(2, 9, NOW)).text(NOW, false));
        assertEquals("XI · full in 2h", full(NOW - 9 * HOUR, new Beside(2, 9, NOW)).text(NOW, false));
        assertEquals("XI · full", full(NOW, new Beside(0, 9, NOW)).text(NOW, false));
        // Nobody looked inside, so this is the earliest time and never a certain "full".
        assertEquals("XI · full in 3h+", full(NOW + 3 * HOUR, Beside.CLOSED).text(NOW, false));
        assertEquals("XI · maybe full", full(NOW, Beside.CLOSED).text(NOW, false));
        assertEquals(PlacedMinion.WARN, full(NOW, Beside.CLOSED).color(NOW));
        assertEquals(new Beside(9, 9, NOW), new Beside(0, 9, 5).emptied(NOW));
        assertEquals(Beside.CLOSED, Beside.CLOSED.emptied(NOW));
    }

    @Test
    void anotherLookAtAFullMinionDoesNotPutItOff() {
        var first = full(NOW + HOUR, new Beside(4, 9, NOW));
        assertEquals("XI · full in 5h", first.text(NOW, false));
        var again = minion(NOW + 3 * HOUR, NOW + 3 * HOUR, Beside.CLOSED, PlacedMinion.NONE).after(first);
        assertEquals("XI · full in 2h", again.text(NOW + 3 * HOUR, false));
        var early = minion(NOW + HOUR / 2, NOW + HOUR / 2, Beside.CLOSED, PlacedMinion.NONE).after(first);
        assertEquals(NOW + HOUR / 2, early.fullAt(), "sooner than expected");
    }

    @Test
    void aHopperNeverFillsAndItsCoinsGrow() {
        var first = minion(NOW, NOW, Beside.NOTHING, 100_000);
        assertEquals("XI · 100k coins", first.text(NOW + HOUR, false));
        assertEquals(PlacedMinion.PLAIN, first.color(NOW + HOUR));
        var second = minion(NOW + 10 * HOUR, NOW, Beside.NOTHING, 200_000).after(first);
        assertEquals(10_000, second.coinRate(), 1e-9);
        var emptied = minion(NOW + 10 * HOUR, NOW, Beside.NOTHING, 0).after(second);
        assertEquals("XI", emptied.text(NOW + 10 * HOUR, false));
        assertEquals("XI · ~50k coins", emptied.text(NOW + 15 * HOUR, false));
        // Another tier earns something else, and a minute says nothing.
        var upgraded = new PlacedMinion(AT, "Snow Minion", 12, false, NOW + 20 * HOUR, 0, 64, Beside.NOTHING, 9, 0);
        assertEquals(0, upgraded.after(emptied).coinRate());
        assertEquals(0, minion(NOW + 60_000, NOW, Beside.NOTHING, 200_000).after(first).coinRate());
    }

    @Test
    void savedAndDamaged() {
        var minion = new PlacedMinion(AT, "Cave Spider Minion", 5, true, NOW, NOW + 1, 12.25, new Beside(3, 9, NOW), 7, 1.5);
        assertEquals(minion, PlacedMinion.decode(minion.encode()).orElseThrow());
        for (String bad : new String[]{"", "x", minion.encode() + "|1", minion.encode().replace("12.25", "NaN"),
                minion.encode().replace("|5|", "|13|"), minion.encode().replace("3 9 ", "3 "),
                minion.encode().replace("-10.5 70.0", "-10.5")}) {
            assertTrue(PlacedMinion.decode(bad).isEmpty(), bad);
        }
    }
}
