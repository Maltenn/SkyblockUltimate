package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsZone.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class ZoneTrailTest {
    private final ZoneTrail trail = new ZoneTrail();
    private final Vec3 p = new Vec3(512, 100, 400);

    @Test void dropsLateName() {
        assertNull(trail.visit(0, p, JUNGLE, "a"));
        assertNull(trail.visit(1999, p.add(2, 0, 0), JUNGLE, "a"));
        assertEquals(p, trail.visit(2000, p.add(2, 0, 0), JUNGLE, "a").feet());
        assertNull(trail.visit(2200, p.add(2, 0, 0), MITHRIL, "a"));
        assertNull(trail.visit(4000, p.add(2, 0, 0), MITHRIL, "a"));
        assertSame(MITHRIL, trail.visit(4200, p.add(2, 0, 0), MITHRIL, "a").zone());
    }

    @Test void resetsAndStaysBounded() {
        for (int i = 0; i < 1000; i++) trail.visit(i * 200, p, JUNGLE, "a");
        assertTrue(trail.size() <= 16);
        assertNull(trail.visit(200000, p, JUNGLE, "b"));
        assertEquals(1, trail.size());
        assertNull(trail.visit(202000, p.add(9, 0, 0), JUNGLE, "b"));
        assertEquals(1, trail.size());
        trail.visit(202200, null, JUNGLE, "b");
        assertEquals(0, trail.size());
    }
}
