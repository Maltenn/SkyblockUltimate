package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CalcSignsTest {
    @Test
    void examplesAndExclusions() {
        for (var pattern : List.of(CalcSigns.MARKER, CalcSigns.NUMBER, CalcSigns.SEARCH)) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        assertTrue(CalcSigns.isNumberSign(List.of("", "^^^^^^", "Enter amount", "")));
        assertTrue(CalcSigns.isNumberSign(List.of("", "Enter BID", "", "^^^^^^^^")));
        assertFalse(CalcSigns.isNumberSign(List.of("", "^^^^^^", "Search", "Enter price")));
        assertFalse(CalcSigns.isNumberSign(List.of("", "^^^^^^", "Item name", "")));
        assertFalse(CalcSigns.isNumberSign(List.of("", "^^^^^", "Enter amount", "")));
        assertFalse(CalcSigns.isNumberSign(List.of("Enter price", "^^^^^^", "", "")));
        assertFalse(CalcSigns.isNumberSign(List.of("", "", "", "")));
    }
}
