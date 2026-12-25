package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HealthLabelTest {
    @Test
    void roundedCellsAndStyles() {
        var max = new MaxHealthBook.Estimate(100, true);
        assertEquals("□□□□□□□□□□", HealthLabel.text(0, max, "bar"));
        assertEquals("■□□□□□□□□□", HealthLabel.text(5, max, "bar"));
        assertEquals("■■■■■□□□□□ 50%", HealthLabel.text(50, max, "percent"));
        assertEquals("■■■■■■■■■■ 99%", HealthLabel.text(99, max, "invalid"));
        assertEquals("■■■■■■■■■■ 100/100", HealthLabel.text(100, max, "numbers"));
        assertEquals("■■■■■■□□□□ 1.2M/~2M", HealthLabel.text(1200000,
                new MaxHealthBook.Estimate(2000000, false), "numbers"));
        assertEquals("?", HealthLabel.maximum(new MaxHealthBook.Estimate(0, false)));
    }

    @Test
    void colorThresholds() {
        assertEquals(0xff123456, HealthLabel.color(50, "123456", "abcdef", "bad!"));
        assertEquals(0xffabcdef, HealthLabel.color(25, "123456", "abcdef", "bad!"));
        assertEquals(0xff112233, HealthLabel.color(24, "123456", "abcdef", "ff112233"));
        assertEquals(0xffff5555, HealthLabel.color(0, "123456", "abcdef", "bad!"));
    }

    @Test
    void compactNumbers() {
        assertEquals("999", HealthLabel.number(999));
        assertEquals("1k", HealthLabel.number(1000));
        assertEquals("9.5k", HealthLabel.number(9500));
        assertEquals("1.2M", HealthLabel.number(1200000));
        assertEquals("2B", HealthLabel.number(2000000000));
    }

    @Test
    void numberBesideTheBar() {
        var guess = new MaxHealthBook.Estimate(2000, false);
        assertEquals("~25%", HealthLabel.beside(500, guess, "percent"));
        assertEquals("500/~2k", HealthLabel.beside(500, guess, "health"));
        assertEquals("", HealthLabel.beside(500, guess, "off"));
        assertEquals("500", HealthLabel.beside(500, new MaxHealthBook.Estimate(0, false), "percent"));
    }
}
