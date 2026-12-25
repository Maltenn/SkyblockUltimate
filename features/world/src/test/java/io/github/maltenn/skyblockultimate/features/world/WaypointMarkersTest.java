package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoint.Mark;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** What each kind of marker draws, and that a faint marker keeps a readable name. */
class WaypointMarkersTest {
    private static List<Shape> shapes(Mark mark, boolean beams) {
        return shapes(new Waypoint("Bank", 1, 70, -3, 0x4055FFFF, mark), beams);
    }

    private static List<Shape> shapes(Waypoint point, boolean beams) {
        return WaypointMarkers.shapes(Optional.of("hub"), new Waypoints() {
            public List<Waypoint> on(String island) { return List.of(point); }
            public List<Waypoint> savedOn(String island) { return List.of(point); }
            public Subscription temporary(String island, Waypoint waypoint) { throw new AssertionError(); }
            public void put(String island, Waypoint waypoint) { throw new AssertionError(); }
            public boolean remove(String island, String name) { throw new AssertionError(); }
            public Subscription onChange(Runnable listener) { throw new AssertionError(); }
        }, beams);
    }

    private static String kinds(Mark mark, boolean beams) {
        var names = new StringBuilder();
        for (Shape shape : shapes(mark, beams)) {
            names.append(switch (shape) {
                case Shape.Outline o -> o.filled() ? "filled " : "edges ";
                case Shape.Beam ignored -> "beam ";
                case Shape.Label ignored -> "name";
                default -> "?";
            });
        }
        return names.toString();
    }

    @Test
    void eachMarkDrawsItsParts() {
        assertEquals("filled beam name", kinds(Mark.FULL, true));
        assertEquals("filled name", kinds(Mark.FULL, false));
        assertEquals("filled name", kinds(Mark.BOX, true));
        assertEquals("edges name", kinds(Mark.OUTLINE, true));
        assertEquals("beam name", kinds(Mark.BEAM, true));
        assertEquals("name", kinds(Mark.BEAM, false));
        assertEquals("name", kinds(Mark.NAME, true));
    }

    @Test
    void aHiddenOneDrawsNothing() {
        assertEquals(List.of(), shapes(new Waypoint("Bank", 1, 70, -3, 0x4055FFFF).shown(false), true));
    }

    @Test
    void opacityIsTheMarkersNotTheNames() {
        for (Shape shape : shapes(Mark.FULL, true)) {
            assertTrue(switch (shape) {
                case Shape.Outline o -> o.argb() == 0x4055FFFF;
                case Shape.Beam b -> b.argb() == 0x4055FFFF;
                case Shape.Label l -> l.argb() == 0xFF55FFFF;
                default -> false;
            });
        }
    }
}
