package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PaceBookTest {
    @Test
    void independentWindowsAndExpiry() {
        var p = new PaceBook();
        p.read("a", 10, 0);
        p.read("b", 10, 0);
        p.read("a", 12, 10000);
        assertTrue(p.perHour("a", 10000).isEmpty());
        p.read("a", 15, 30000);
        assertEquals("a", p.focus(30000).orElseThrow());
        p.read("b", 20, 30000);
        assertEquals(600, p.perHour("a", 30000).orElseThrow());
        assertEquals(1200, p.perHour("b", 30000).orElseThrow());
        assertEquals("b", p.focus(30000).orElseThrow());
        assertTrue(p.focus(90000).isEmpty());
        assertFalse(p.read("a", 200, 91000));
        assertEquals(5, p.session("a"));
        assertFalse(p.read("a", 300, 200000));
        assertTrue(p.perHour("a", 200000).isEmpty());
        assertFalse(p.read("a", 400, 100000));
        assertTrue(p.perHour("a", 100000).isEmpty());
    }
}
