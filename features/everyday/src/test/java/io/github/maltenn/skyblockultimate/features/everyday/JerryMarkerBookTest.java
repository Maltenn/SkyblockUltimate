package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class JerryMarkerBookTest {
    private static final Vec3 FEET = new Vec3(0, 0, 0);
    private final JerryMarkerBook book = new JerryMarkerBook();

    private Mob mob(int id, double z, String colour, int hits) {
        String owner = id == 0 ? "Other" : "Me";
        String name = owner + "'s " + colour + " Jerry";
        return new Mob(id, name, OptionalInt.of(1), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.of(owner), id != 0, List.of("Extra", name + " " + hits + " Hits"),
                new Vec3(0, 0, z), Optional.empty());
    }

    @Test
    void nearestFourAndOptIn() {
        var mobs = List.of(mob(5, 5, "Green", 3), mob(0, 0, "Golden", 7), mob(1, 1, "Green", 3),
                mob(4, 4, "Purple", 3), mob(3, 3, "Blue", 3), mob(2, 2, "Golden", 7));
        book.update(mobs, FEET);
        assertEquals(List.of(0xFF55FF55, 0xFFFFAA00, 0xFF5555FF, 0xFFAA00AA),
                book.entries().stream().map(e -> e.tag().argb()).toList());
        book.others = true;
        book.update(mobs, FEET);
        assertEquals(0, book.entries().getFirst().mob().id());
        assertEquals(1, book.nearest().mob().id());
        assertEquals(4, book.entries().size());
        assertEquals(List.of(new Shape.Line(new Vec3(0, 1, 0), new Vec3(0, .5, 1), 0xFF55FF55, false),
                new Shape.Label(new Vec3(0, 1.2, 1), "Green Jerry", 0xFF55FF55, false, true),
                new Shape.Outline(Box.around(new Vec3(0, 0, 2), .3, 5), 0x59FFAA00, true, false)), book.shapes(FEET, true, true, true, true));
    }

    @Test
    void memoAndMovementHaveIndependentLifetimes() {
        book.update(List.of(mob(1, 2, "Green", 3)), FEET);
        var drawn = List.copyOf(book.entries());
        book.update(List.of(mob(1, 2.1, "Green", 3)), FEET);
        assertSame(drawn.getFirst().tag(), book.nearest().tag());
        book.update(List.of(mob(1, 2.2, "Green", 2)), FEET);
        assertEquals(2, book.nearest().tag().hits());
        assertFalse(book.moved(drawn));
        book.update(List.of(mob(1, 2.25, "Green", 2)), FEET);
        assertTrue(book.moved(drawn));
        book.update(List.of(mob(1, 2, "Golden", 2)), FEET);
        assertTrue(book.moved(drawn));
        book.update(List.of(mob(1, 2, "Red", 2)), FEET);
        assertNull(book.nearest());
        book.update(List.of(mob(1, 2, "Green", 3)), FEET);
        book.update(List.of(), FEET);
        assertTrue(book.entries().isEmpty());
    }
}
