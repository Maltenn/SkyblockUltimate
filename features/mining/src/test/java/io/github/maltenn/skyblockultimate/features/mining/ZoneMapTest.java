package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsZone.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class ZoneMapTest {
    private final ZoneMap map = new ZoneMap();
    private final Vec3 p = new Vec3(513, 100, 400);

    @Test void startMap() {
        for (double d : new double[]{-.01, 0, .01}) {
            assertSame(d < 0 ? JUNGLE : MITHRIL, map.zoneAt(p.add(d, 0, 0)));
            assertSame(d < 0 ? JUNGLE : GOBLIN, map.zoneAt(new Vec3(400, 100, 513 + d)));
            assertSame(d < 0 ? MITHRIL : PRECURSOR, map.zoneAt(new Vec3(600, 100, 513 + d)));
            assertSame(d < 0 ? MAGMA : MITHRIL, map.zoneAt(p.add(0, d - 36, 0)));
        }
    }

    @Test void needsThreeSpacedContradictions() {
        map.learn(JUNGLE, p.add(-1, 0, 0), 0);
        for (int i = 0; i < 3; i++) map.learn(JUNGLE, p.add(9, 0, 0), i * 1000);
        assertSame(MITHRIL, map.zoneAt(p));
        map.learn(JUNGLE, p.add(4, 0, 0), 3000);
        map.learn(JUNGLE, p, 3500);
        map.learn(JUNGLE, p.add(2, 0, 0), 4000);
        assertSame(MITHRIL, map.zoneAt(p));
        map.learn(JUNGLE, p.add(1, 0, 0), 5000);
        assertEquals(514.5, map.borders(p, JUNGLE).getFirst().plane());
        map.learn(MITHRIL, p.add(3, 0, 0), 6000);
        assertEquals(515, map.borders(p, JUNGLE).getFirst().plane());
        for (int i = 7; i <= 9; i++) map.learn(MITHRIL, p, i * 1000);
        assertSame(MITHRIL, map.zoneAt(p));
        assertTrue(map.save().startsWith("x||;"));
    }

    @Test void exactFloor() {
        Vec3 feet = p.add(0, -36, 0);
        for (int i = 0; i < 3; i++) map.learn(MAGMA, feet, i * 1000);
        assertSame(MAGMA, map.zoneAt(feet));
    }

    @Test void independentSidesAndClipping() {
        var wall = map.borders(p, JUNGLE).getFirst();
        assertEquals(64, wall.minV());
        assertEquals(473, wall.maxU(), "up to the estimated Nucleus");
        map.learn(NUCLEUS, new Vec3(500, 100, 500), 0);
        map.learn(NUCLEUS, new Vec3(525, 100, 525), 1);
        assertEquals(0, map.sides());
        map.learn(JUNGLE, new Vec3(498, 100, 501), 2);
        assertEquals(0, map.sides());
        map.learn(JUNGLE, new Vec3(498, 100, 507), 3);
        assertEquals(1, map.sides());
        var borders = map.borders(new Vec3(498, 100, 507), JUNGLE);
        assertSame(NUCLEUS, borders.getFirst().zone());
        assertEquals(499, borders.stream().filter(b -> b.zone() == GOBLIN).findFirst().orElseThrow().maxU());
        map.learn(NUCLEUS, new Vec3(497, 100, 507), 4);
        assertEquals(0, map.sides());
    }

    @Test void theNucleusIsAnEstimateUntilCrossed() {
        assertEquals(0, map.sides());
        // Area points of the island graph, inside and outside, and those of the other side of each corner.
        for (int x : new int[]{476, 550}) for (int z : new int[]{476, 550}) {
            assertSame(NUCLEUS, map.zoneAt(new Vec3(x, 117, z)));
        }
        assertSame(JUNGLE, map.zoneAt(new Vec3(469, 117, 469)));
        assertSame(GOBLIN, map.zoneAt(new Vec3(468, 118, 558)));
        assertSame(MITHRIL, map.zoneAt(new Vec3(556, 117, 470)));
        assertSame(PRECURSOR, map.zoneAt(new Vec3(556, 117, 555)));
        assertSame(MAGMA, map.zoneAt(new Vec3(547, 61, 546)));
        Vec3 before = new Vec3(465, 100, 500);
        var side = map.borders(before, JUNGLE).getFirst();
        assertSame(NUCLEUS, side.zone());
        assertEquals(8, side.distance());
        assertTrue(side.rect().estimate());
        // Still the Jungle behind it: the line steps back.
        map.learn(JUNGLE, new Vec3(474, 100, 500), 0);
        assertEquals(474.5, map.borders(before, JUNGLE).getFirst().plane());
        String text = map.save();
        assertTrue(text.contains("west||474.00"));
        map.load(text);
        assertSame(JUNGLE, map.zoneAt(new Vec3(474, 100, 500)));
        map.learn(NUCLEUS, new Vec3(476, 100, 500), 1);
        side = map.borders(before, JUNGLE).getFirst();
        assertEquals(475, side.plane());
        assertFalse(side.rect().estimate());
        assertEquals(1, map.sides());
    }

    @Test void roundTripAndSkipDamagedEntries() {
        Locale old = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            map.load("x|512.25|514;west|500|498;east|525|527;north|500|498;south|525|527");
            assertSame(NUCLEUS, map.zoneAt(new Vec3(513, 100, 513)));
            String text = map.save();
            assertTrue(text.contains("512.25"));
            map.load(text);
            assertEquals(text, map.save());
            for (String bad : new String[]{"oops|512|514", "x|510", "x|NaN|514", "x||Infinity",
                    "x|100|", "x||925", "x|514|512", "west|500|501", "floor|25|", "x|bad|"}) {
                map.load(bad + ";z|512|514");
                assertEquals("x||;z|512.00|514.00;floor||;west||;east||;north||;south||", map.save());
            }
        } finally {
            Locale.setDefault(old);
        }
    }
}
