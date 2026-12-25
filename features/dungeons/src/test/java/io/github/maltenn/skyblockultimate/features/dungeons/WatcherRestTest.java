package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class WatcherRestTest {
    private final WatcherRest rest = new WatcherRest();

    private void see(int tick, double x, double spoken) {
        rest.see(new Vec3(x, 70, 0), tick, spoken);
    }

    @Test
    void onlyTheDepartureAfterHisLineCounts() {
        for (int t = 0; t <= 40; t += 4) see(t, 0, -1);
        see(44, 3, -1);
        assertEquals(-1, rest.left(), "before the line he only fetches the next head");
        for (int t = 48; t <= 200; t += 4) see(t, 6 + (t % 8) / 20.0, 60);
        assertEquals(-1, rest.left(), "he floats on the spot");
        see(204, 8, 60);
        assertEquals(202, rest.left());
        see(300, 0, 60);
        assertEquals(202, rest.left());
    }

    @Test
    void aGapProvesNothing() {
        for (int t = 0; t <= 40; t += 4) see(t, 0, 0);
        see(90, 9, 0);
        assertEquals(-1, rest.left());
    }

    @Test
    void passingByIsNoRest() {
        for (int t = 0; t <= 80; t += 4) see(t, t, 0);
        assertEquals(-1, rest.left());
    }
}
