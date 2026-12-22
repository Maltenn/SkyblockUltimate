package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import java.util.List;
import org.junit.jupiter.api.Test;

class HotspotReadTest {
    private final HotspotRead read = new HotspotRead();
    private final Vec3 centre = new Vec3(0, 65, 0);
    private final NameTag tag = new NameTag(10, " HOTSPOT ", centre);
    private final NameTag stat = new NameTag(11, "+5α Sea Creature Chance", centre.add(.1, -1.1, .1));

    @Test
    void pairsEitherOrderAndWaitsForBonus() {
        read.update(List.of(stat), centre, 0);
        assertTrue(read.live.isEmpty());
        read.update(List.of(tag, new NameTag(12, "+1 Treasure Chance", centre.add(2, 0, 0))), centre, 50);
        var spot = read.live.getFirst();
        assertEquals("unknown", spot.bonus.stat());
        read.update(List.of(new NameTag(12, "+15 Fishing Speed", centre), stat, tag), centre, 100);
        assertEquals("Sea Creature Chance +5", spot.bonus.label());
        read.update(List.of(tag, new NameTag(20, "+15 Fishing Speed", centre.add(.6, -.2, 0))), centre, 150);
        assertEquals("Fishing Speed +15", spot.bonus.label());
    }

    @Test
    void graceAndRange() {
        read.update(List.of(tag), centre, 0);
        read.update(List.of(), centre, 50);
        read.update(List.of(), centre, 1049);
        assertEquals(1, read.live.size());
        read.update(List.of(tag), centre, 1050);
        read.update(List.of(), centre, 1100);
        read.update(List.of(), centre, 2100);
        assertEquals(1, read.gone.size());
        read.update(List.of(tag), centre, 2200);
        assertFalse(read.live.getFirst().pendingSpawn);
        read.update(List.of(), centre.add(41, 0, 0), 2300);
        read.update(List.of(), centre, 3300);
        assertTrue(read.live.isEmpty());
        assertTrue(read.gone.isEmpty());
    }

    @Test
    void capThenMeasuredEdgeAndHeight() {
        var spot = new HotspotRead.Spot(tag, false);
        assertEquals(.25, spot.edge(centre.add(3.25, 2, 0), 3));
        assertTrue(Double.isInfinite(spot.edge(centre.add(0, 2.1, 0), 3)));
        for (int i = 0; i < 8; i++) spot.ring.vote(2, 63, 3);
        assertEquals(1.5, spot.edge(centre.add(3.5, 0, 0), 3));
        assertTrue(Double.isInfinite(spot.edge(centre.add(0, 2, 0), 3)));
    }
}
