package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ComposterMathTest {
    @Test
    void baseAndMaxProduction() {
        var base = new ComposterMath(0, 0, 0, 0, 0);
        assertEquals(600, base.seconds());
        assertEquals(4000, base.matter());
        assertEquals(2000, base.fuel());
        assertEquals(40000, base.maxMatter());
        assertEquals(100000, base.maxFuel());
        assertEquals(6, base.perHour());
        var max = new ComposterMath(25, 25, 25, 25, 25);
        assertEquals(100, max.seconds());
        assertEquals(3000, max.matter());
        assertEquals(1500, max.fuel());
        assertEquals(790000, max.maxMatter());
        assertEquals(850000, max.maxFuel());
        assertEquals(1.75, max.yieldPerCycle());
        assertEquals(63, max.perHour());
    }

    @Test
    void tierRangeAndWholeItems() {
        assertEquals(0, ComposterLevels.roman(null));
        assertEquals(4, ComposterLevels.roman("IV"));
        assertEquals(19, ComposterLevels.roman("XIX"));
        assertEquals(25, ComposterLevels.roman("XXV"));
        assertEquals(-1, ComposterLevels.roman("IIII"));
        assertEquals(-1, ComposterLevels.roman("XXVI"));
        var fuel = new ComposterQuote.Input("Biofuel", 3000, 20000);
        assertEquals(40000, fuel.fillCost(8180));
        assertEquals("2180 short, one more is 820 too much", fuel.gap(8180));
        assertEquals("", fuel.gap(6000));
    }
}
