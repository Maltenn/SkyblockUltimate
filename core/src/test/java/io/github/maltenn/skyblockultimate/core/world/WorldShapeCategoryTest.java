package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Collections;
import java.util.List;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class WorldShapeCategoryTest {
    @Test
    void bothViewsShareOrderAndLimit() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new WorldShapeRegistry(thread);
        var a = new Shape.Beam(new Vec3(0, 0, 0), -1);
        var b = new Shape.Beam(new Vec3(1, 0, 0), -1);
        var group = registry.add(List.of(a));
        registry.add(List.of());
        registry.add(Collections.nCopies(WorldShapeRegistry.MAX_SHAPES, b)).category("route");
        registry.add(List.of(a));
        var original = registry.shapes();
        group.category("route");
        var tagged = registry.tagged();
        assertEquals(2, tagged.size());
        assertEquals("route", tagged.getFirst().category());
        assertEquals(List.of(a), tagged.getFirst().shapes());
        assertEquals(Collections.nCopies(WorldShapeRegistry.MAX_SHAPES - 1, b), tagged.getLast().shapes());
        assertEquals(original, registry.shapes());
        group.category("route");
        assertSame(tagged, registry.tagged());
        assertThrows(IllegalArgumentException.class, () -> group.category("other"));
        group.category(null);
        assertNull(registry.tagged().getFirst().category());
        assertFalse(registry.tagged().getFirst().living());
        group.living();
        assertTrue(registry.tagged().getFirst().living());
    }

    /** A guide sets its line again every few ticks. Only a line that moved may cost a new list. */
    @Test
    void theSameMarksAgainChangeNothing() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new WorldShapeRegistry(thread);
        var group = registry.add(List.of(new Shape.Beam(new Vec3(0, 0, 0), -1)));
        var before = registry.tagged();
        group.set(List.of(new Shape.Beam(new Vec3(0, 0, 0), -1)));
        assertSame(before, registry.tagged());
        group.set(List.of(new Shape.Beam(new Vec3(0, 0, 1), -1)));
        assertEquals(new Vec3(0, 0, 1), ((Shape.Beam) registry.shapes().getFirst()).base());
        group.set(List.of());
        assertEquals(List.of(), registry.shapes());
    }
}
