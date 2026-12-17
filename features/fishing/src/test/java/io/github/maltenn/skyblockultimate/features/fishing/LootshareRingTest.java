package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class LootshareRingTest {
    @Test
    void closedFlatAndDepthTested() {
        Vec3 centre = new Vec3(4, 64, -5);
        var lines = LootshareRing.ring(centre, 30, 48, 123);
        assertEquals(48, lines.size());
        Vec3 previous = lines.getLast().to();
        for (var line : lines) {
            assertFalse(line.throughWalls());
            assertEquals(previous, line.from());
            assertEquals(64.05, line.to().y());
            assertEquals(30, line.to().distanceTo(centre.add(0, .05, 0)), 1e-8);
            previous = line.to();
        }
        Vec3 edge = LootshareRing.edgePoint(centre, centre.add(3, 12, 4), 30);
        assertEquals(0, edge.distanceTo(centre.add(18, .05, 24)), 1e-8);
    }
}
