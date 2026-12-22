package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AxeTrailTest {
    @Test
    void exactSignatureOnly() {
        String wax = "minecraft:wax_on";
        assertTrue(AxeTrail.matches(wax, 2, 1, 1, 1, 0, 0, 0, false));
        assertFalse(AxeTrail.matches("minecraft:wax_off", 2, 1, 1, 1, 0, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 1, 1, 1, 1, 0, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 3, 1, 1, 1, 0, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 2, .9, 1, 1, 0, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 2, 1, .9, 1, 0, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 2, 1, 1, .9, 0, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 2, 1, 1, 1, .01, 0, 0, false));
        assertFalse(AxeTrail.matches(wax, 2, 1, 1, 1, 0, -.01, 0, false));
        assertFalse(AxeTrail.matches(wax, 2, 1, 1, 1, 0, 0, .01, false));
        assertFalse(AxeTrail.matches(wax, 2, 1, 1, 1, 0, 0, 0, true));
    }

    @Test
    void inclusiveSphereAndLifetime() {
        var trail = new AxeTrail();
        trail.add(1, 2, 3, 10);
        assertFalse(trail.near(1, 2, 3, 9));
        assertTrue(trail.near(1, -9.99, 3, 129));
        assertTrue(trail.near(1, 14, 3, 130));
        assertFalse(trail.near(1, 14, 3.01, 130));
        assertFalse(trail.near(1, 2, 3, 131));
    }

    @Test
    void oldestLeavesFirst() {
        var trail = new AxeTrail();
        for (int i = 0; i < 128; i++) trail.add(i * 20, 0, 0, 1);
        assertTrue(trail.near(0, 0, 0, 1));
        trail.add(-20, 0, 0, 2);
        assertFalse(trail.near(0, 0, 0, 2));
        assertTrue(trail.near(20, 0, 0, 2));
        assertTrue(trail.near(-20, 0, 0, 2));
        trail.clear();
        assertFalse(trail.near(-20, 0, 0, 2));
    }
}
