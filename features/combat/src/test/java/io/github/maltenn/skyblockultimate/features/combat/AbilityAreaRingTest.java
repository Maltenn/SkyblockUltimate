package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class AbilityAreaRingTest {
    private final AbilityAreaRing ring = new AbilityAreaRing(3.5);
    private final Vec3 centre = new Vec3(-2, 60, 8);

    @Test
    void closedFlatDepthTestedRing() {
        var lines = ring.lines(centre, 123);
        assertTrue(lines.size() <= 48);
        var previous = assertInstanceOf(Shape.Line.class, lines.getLast()).to();
        for (var shape : lines) {
            var line = assertInstanceOf(Shape.Line.class, shape);
            assertEquals(previous, line.from());
            assertFalse(line.throughWalls());
            assertEquals(60.1, line.to().y());
            assertEquals(3.5, line.to().distanceTo(centre.add(0, .1, 0)), 1e-9);
            previous = line.to();
        }
    }

    @Test
    void nearestBoxPointAndFallbackFeetIncludeExactEdges() {
        var edge = centre.add(4, 5, 0);
        assertEquals(1, ring.count(centre, 5, List.of(mob(edge, Box.around(edge, 1, 2)))));
        assertEquals(0, ring.count(centre, 5, List.of(mob(edge, null))));
        assertEquals(1, ring.count(centre, 5, List.of(mob(centre.add(0, -5, 3.5), null))));
        var high = centre.add(0, 5.01, 0);
        assertEquals(0, ring.count(centre, 5, List.of(mob(high, Box.around(high, 1, 2)))));
    }

    private Mob mob(Vec3 feet, Box box) {
        return new Mob(1, "Zombie", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), feet, Optional.ofNullable(box));
    }
}
