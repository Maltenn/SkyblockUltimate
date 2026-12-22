package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RefillLearnTest {
    @Test void bounds() {
        var low = RefillLearn.EMPTY.observe(96_000, 20, false);
        assertEquals(120_000, low.low());
        assertEquals(180_000, low.base(100_000));
        assertEquals(low, low.observe(59_999, 20, true));
        var both = low.observe(160_000, 20, true).observe(300_000, 0, true);
        assertEquals(200_000, RefillLearn.decode(both.encode()).base(100_000));
        assertEquals(150_000, both.base(150_000));
        assertEquals(200_000, both.base(250_000));
        assertEquals(100_000, both.observe(200_000, 0, false).base(100_000));
        assertEquals(100_000, RefillLearn.decode("bad,1").base(100_000));
        assertEquals(100_000, RefillLearn.decode("0,200000").base(100_000));
    }
}
