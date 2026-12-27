package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalDouble;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class GeorgeQuoteTest {
    private static GeorgeQuote quote(long george, double bin, double median) {
        return GeorgeQuote.quote(OptionalLong.of(george), OptionalDouble.of(bin), OptionalDouble.of(median),
                0, new GeorgeQuote.Extras(OptionalDouble.empty(), OptionalDouble.empty()), 5, .01);
    }

    @Test
    void netAndThreshold() {
        var q = quote(11_000_000, 10_000_000, 30_000_000);
        assertEquals("george", q.best());
        assertEquals(9_700_000, q.ahNet().orElseThrow());
        assertEquals(1_300_000, q.gain());
        assertEquals("auction", quote(500, 1000, 0).best());
        assertEquals("close", quote(1000, 1000, 1000).best());
        assertEquals("auction", quote(1000, 1061, 0).best());
        assertEquals(99, quote(10, 100, 100000).ahNet().orElseThrow());
        assertEquals(99, quote(10, 100000, 100).ahNet().orElseThrow());
    }

    @Test
    void missingAndExtreme() {
        assertEquals("unknown", quote(0, 100, 0).best());
        assertEquals("unknown", quote(100, 0, Double.NaN).best());
        assertTrue(quote(Long.MAX_VALUE, Double.MAX_VALUE, 0).gain() > 0);
        var extras = new GeorgeQuote.Extras(OptionalDouble.of(22), OptionalDouble.of(44));
        var q = GeorgeQuote.quote(OptionalLong.empty(), OptionalDouble.empty(), OptionalDouble.of(100), 1, extras, 5, .01);
        assertEquals("unknown", q.best());
        assertTrue(q.levelled());
        assertEquals(99, q.ahNet().orElseThrow());
        assertEquals(extras, q.extras());
    }
}
