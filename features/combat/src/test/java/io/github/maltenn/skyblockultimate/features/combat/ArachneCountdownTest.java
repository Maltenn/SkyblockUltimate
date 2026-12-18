package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.ArachneCountdown.*;
import static io.github.maltenn.skyblockultimate.features.combat.ArachneCountdown.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.HashMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ArachneCountdownTest {
    private final ArachneCountdown timer = new ArachneCountdown();

    @Test
    void callingAndExpiry() {
        timer.placed(CALLING, 0);
        assertEquals(new Range(19, 19), timer.remaining(0).orElseThrow());
        assertEquals(new Range(0, 0), timer.remaining(28999).orElseThrow());
        assertTrue(timer.remaining(29000).isEmpty());
        timer.placed(CRYSTAL, 0);
        assertEquals(new Range(21, 37), timer.remaining(0).orElseThrow());
        timer.clear();
        assertTrue(timer.remaining(0).isEmpty());
    }

    @Test
    void firstBurstUsesFixedWindow() {
        timer.placed(CRYSTAL, 0);
        timer.particle(ALTAR, 2999);
        timer.particle(ALTAR.add(31, 0, 0), 3000);
        for (int i = 0; i < 20; i++) timer.particle(ALTAR.add(30, 0, 0), 3000 + i * 3);
        assertTrue(timer.refining());
        timer.particle(ALTAR, 3060);
        assertFalse(timer.refining());
        assertEquals(new Range(18, 18), timer.remaining(3060).orElseThrow());
        assertEquals(new Sample(CRYSTAL_SHORT, 21), timer.arrived(21000).orElseThrow());

        timer.placed(CRYSTAL, 0);
        timer.threshold(1);
        timer.particle(ALTAR, 3000);
        timer.particle(ALTAR, 3059);
        assertEquals(new Range(34, 34), timer.remaining(3060).orElseThrow());
        assertEquals(new Sample(CRYSTAL_LONG, 36), timer.arrived(36000).orElseThrow());
    }

    @Test
    void samplesAndMedian() {
        for (long t : new long[]{4999, 90001}) {
            timer.placed(CALLING, 0);
            assertTrue(timer.arrived(t).isEmpty());
        }
        timer.placed(CALLING, 0);
        timer.learned(CALLING, List.of(16L));
        assertFalse(timer.exact());
        timer.learned(CALLING, List.of(16L, 20L));
        assertTrue(timer.exact());
        assertEquals(new Range(18, 18), timer.remaining(0).orElseThrow());
        timer.placed(CRYSTAL, 0);
        assertEquals(CRYSTAL_LONG, timer.arrived(38000).orElseThrow().kind());
    }

    @Test
    void bookKeepsOnlyEight() {
        var labels = new HashMap<String, String>();
        var book = new ArachneBook(new ArachneBook.Store() {
            public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
            public void setLabel(String key, String value) { labels.put(key, value); }
        });
        for (long n = 10; n < 20; n++) book.record(new Sample(CALLING, n));
        assertEquals(List.of(12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L), book.samples(CALLING));
        assertTrue(book.samples(CRYSTAL_LONG).isEmpty());
    }
}
