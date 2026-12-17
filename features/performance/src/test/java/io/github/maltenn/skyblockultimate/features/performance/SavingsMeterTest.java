package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SavingsMeterTest {
    private final SavingsMeter meter = new SavingsMeter();

    @Test
    void windowSessionPeakAndRestart() {
        meter.sample(Instant.EPOCH, new Stats(5, 3, 3, 100, 50, 60, true));
        meter.sample(Instant.ofEpochSecond(1), new Stats(5, 5, 5, 200, 51, 60, true));
        assertEquals(100, meter.rate());
        meter.sample(Instant.ofEpochSecond(6), new Stats(4, 4, 4, 250, 60, 60, true));
        assertEquals(10, meter.rate());
        assertEquals(10, meter.sounds());
        assertEquals(5, meter.takePeak());
        meter.sample(Instant.ofEpochSecond(7), new Stats(4, 2, 2, 1, 0, 60, true));
        assertEquals(0, meter.rate());
        assertEquals(0, meter.sounds());
        assertEquals(2, meter.takePeak());
    }

    @Test
    void settledTimeBothWaysAndOutlierDiscard() {
        for (int second = 0; second <= 160; second++) {
            boolean on = second > 0 && (second - 1) / 30 % 2 == 0;
            boolean spike = second == 40;
            int fps = spike || (second - 1) % 30 < 3 ? 999 : on ? 80 : 100;
            var result = meter.measure(Instant.ofEpochSecond(second),
                    new Stats(spike ? 14 : 10, 0, 0, 0, 0, fps, true), true, 4);
            if (second < 160) {
                assertNull(result);
                assertEquals(second / 30 % 2 == 0, meter.filtering());
            } else {
                assertEquals(new SavingsMeter.Result(80, 100, -20), result);
            }
        }
        assertNull(meter.measure(Instant.ofEpochSecond(161), Stats.NONE, false, 4));
    }
}
