package io.github.maltenn.skyblockultimate.api.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ShapeArcTest {
    @Test
    void dropBetweenAndPastTheEntries() {
        var arc = new Shape.Arc(List.of(0.0, 1.0, 4.0), 2, -1);
        assertEquals(0, arc.drop(-3));
        assertEquals(.5, arc.drop(.5));
        assertEquals(2.5, arc.drop(1.5));
        assertEquals(4, arc.drop(2));
        assertEquals(4, arc.drop(9));
    }

    @Test
    void refusesWhatCannotBeDrawn() {
        assertThrows(IllegalArgumentException.class, () -> new Shape.Arc(List.of(0.0), 0, -1));
        assertThrows(IllegalArgumentException.class, () -> new Shape.Arc(List.of(0.0, 1.0), 1.5, -1));
        assertThrows(IllegalArgumentException.class, () -> new Shape.Arc(List.of(0.0, 1.0), Double.NaN, -1));
        assertThrows(IllegalArgumentException.class, () -> new Shape.Arc(List.of(0.0, 1.0), -1, -1));
        assertThrows(NullPointerException.class, () -> new Shape.Lead(null, -1));
    }
}
