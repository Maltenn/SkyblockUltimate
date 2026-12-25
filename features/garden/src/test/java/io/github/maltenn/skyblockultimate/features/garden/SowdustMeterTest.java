package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.garden.SowdustMeter.Reading;
import org.junit.jupiter.api.Test;

class SowdustMeterTest {
    private final SowdustMeter meter = new SowdustMeter();

    private void at(long seconds, String amount) {
        meter.farming(true, seconds * 1000 + 1);
        meter.read(Reading.read("Sowdust: " + amount).orElseThrow());
    }

    private static Reading reading(String text) { return Reading.read(text).orElseThrow(); }

    @Test void readsWholeAndShortNumbers() {
        assertEquals(new Reading(116_235_794, 1), reading(" Sowdust: 116,235,794"));
        assertEquals(new Reading(6_500, 100), reading("Sowdust: 6.5k (+912)"));
        assertEquals(new Reading(30_100_000, 100_000), reading("Sowdust: 30.1M (+798)"));
        assertEquals(new Reading(30_000_000, 100_000), reading("Sowdust: 30M (+1.2M)"));
        assertTrue(Reading.read("Sowdust is dropped from harvesting").isEmpty());
        assertTrue(Reading.read("Copper: 4,432").isEmpty());
    }

    @Test void exactReadings() {
        at(0, "1,000,000");
        at(10, "1,002,000");
        assertTrue(meter.perHour().isEmpty(), "ten seconds say little");
        at(60, "1,012,000");
        assertEquals(720_000, meter.perHour().orElseThrow());
    }

    @Test void shortNumbersCountWhenTheyStep() {
        at(0, "30,120,093");
        at(1, "30.1M (+12)");
        at(200, "30.2M (+798)");
        assertTrue(meter.perHour().isEmpty(), "one step says nothing about the gain");
        at(700, "30.3M (+798)");
        assertEquals(720_000, meter.perHour().orElseThrow());
    }

    @Test void breaksSpendingAndOtherGains() {
        at(0, "1,000,000");
        at(100, "1,020,000");
        assertEquals(720_000, meter.perHour().orElseThrow());
        meter.farming(true, 120_001); // the crop rate lasts 20 s longer than the farming
        meter.farming(false, 121_000);
        at(1000, "1M (+12)");
        at(1100, "1,040,000");
        assertEquals(720_000, meter.perHour().orElseThrow());
        meter.farming(false, 1_121_000);
        meter.read(reading("Sowdust: 1,300,000")); // Greenhouse
        assertTrue(meter.perHour().isEmpty());
        at(2000, "1,300,000");
        at(2100, "1,310,000");
        assertEquals(360_000, meter.perHour().orElseThrow());
        at(2110, "310,000"); // spent
        assertTrue(meter.perHour().isEmpty());
    }
}
