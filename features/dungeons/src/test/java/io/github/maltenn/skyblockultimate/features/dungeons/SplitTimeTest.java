package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SplitTimeTest {
    @Test
    void roundsAcrossSecondAndMinuteBoundaries() {
        assertEquals("0.00", SplitTime.seconds(4, true));
        assertEquals("0.01", SplitTime.seconds(5, true));
        assertEquals("1.00", SplitTime.seconds(995, true));
        assertEquals("1.1", SplitTime.seconds(1050, false));
        assertEquals("−0.00", SplitTime.signed(-1, true, "−"));
        assertEquals("-0.01", SplitTime.signed(-5, true, "-"));
        assertEquals("+0.0", SplitTime.signed(0, false, "−"));
        assertEquals("1m 0.0s", KuudraSplitCard.clock(59950));
        assertEquals("1:09", SplitTime.clock(69));
    }
}
