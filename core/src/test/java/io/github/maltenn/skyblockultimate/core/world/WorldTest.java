package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldTest {
    @TempDir
    Path folder;

    private final ClientThread thread = new ClientThread();

    WorldTest() {
        thread.bindToCurrentThread();
    }

    @Test
    void safeColorsFollowWhatAMarkMeans() {
        WorldShapeRegistry registry = new WorldShapeRegistry(thread);
        Shape good = new Shape.Beam(new Vec3(1, 2, 3), 0x4055FF55), picked = new Shape.Beam(new Vec3(1, 2, 3), 0xFF55FF56);
        var word = new Shape.Label(new Vec3(1, 4, 3), "Ready", 0xFF55FF55, false, false);
        WorldShapes.Handle mark = registry.add(List.of());
        WorldShapes.Handle name = registry.add(List.of(good));
        mark.meaning(0x55FF55, Tone.SUCCESS);
        mark.set(List.of(good, picked), List.of(word));
        assertEquals(List.of(good, picked, good), registry.shapes());
        assertSame(good, registry.shapes().getFirst(), "off, a mark is the very one the feature gave");
        registry.setSafeColors(true);
        assertEquals(List.of(new Shape.Beam(new Vec3(1, 2, 3), 0x4086DCFF), picked,
                new Shape.Label(word.position(), "Ready", 0xFF86DCFF, false, false), good), registry.shapes(),
                "only this group's green means good, and a color the player picked stays");
        mark.set(List.of(picked));
        assertEquals(List.of(picked, good), registry.shapes(), "the words go with their marks");
        registry.setSafeColors(false);
        name.close();
        assertEquals(List.of(picked), registry.shapes());
    }

    @Test
    void shapesFollowTheirHandles() {
        WorldShapeRegistry registry = new WorldShapeRegistry(thread);
        Shape beam = new Shape.Beam(new Vec3(1, 2, 3), 0xFFFFFFFF);
        Shape label = new Shape.Label(new Vec3(1, 4, 3), "Here", 0xFFFFFFFF, true, true);
        WorldShapes.Handle a = registry.add(List.of(beam));
        WorldShapes.Handle b = registry.add(List.of(label));
        assertEquals(List.of(beam, label), registry.shapes());
        List<Shape> first = registry.shapes();
        assertSame(first, registry.shapes(), "no rebuild without a change");
        a.set(List.of());
        assertEquals(List.of(label), registry.shapes());
        b.close();
        b.close();
        assertTrue(registry.shapes().isEmpty());
    }

    @Test
    void waypointsAreKeptPerIslandAndSaved() {
        Path file = folder.resolve("waypoints.json");
        List<String> problems = new ArrayList<>();
        WaypointStore store = new WaypointStore(thread, file, Runnable::run, problems::add);
        int[] changes = {0};
        store.onChange(() -> changes[0]++);
        store.put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        store.put("hub", new Waypoint("bank", 2, 70, -3, 0xFF55FFFF));
        store.put("garden", new Waypoint("Desk", 0, 72, 0, 0xFFFF5555));
        assertEquals(1, store.on("hub").size(), "same name replaces");
        assertEquals(2, store.on("hub").get(0).x());
        store.flush();

        WaypointStore loaded = new WaypointStore(thread, file, Runnable::run, problems::add);
        loaded.load();
        assertEquals(store.on("hub"), loaded.on("hub"));
        assertEquals(store.on("garden"), loaded.on("garden"));
        assertTrue(loaded.remove("garden", "DESK"));
        assertEquals(List.of(), loaded.on("garden"));
        assertEquals(3, changes[0]);
        assertEquals(List.of(), problems);
    }

    @Test
    void anEditedWaypointKeepsItsPlaceAndItsMark(@TempDir Path dir) {
        List<String> problems = new ArrayList<>();
        Path file = dir.resolve("waypoints.json");
        WaypointStore store = new WaypointStore(thread, file, Runnable::run, problems::add);
        int[] changes = {0};
        store.onChange(() -> changes[0]++);
        store.put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        store.put("hub", new Waypoint("Desk", 0, 72, 0, 0xFFFF5555));
        var edited = new Waypoint("Bank", 1, 70, -3, 0x8055FFFF, Waypoint.Mark.OUTLINE);
        store.put("hub", edited);
        store.put("hub", edited);
        assertEquals(edited, store.on("hub").getFirst());
        assertEquals(3, changes[0], "the same waypoint again is no change");
        store.flush();
        WaypointStore loaded = new WaypointStore(thread, file, Runnable::run, problems::add);
        loaded.load();
        assertEquals(store.on("hub"), loaded.on("hub"));
        loaded.loadJson(store.toJson().replace("outline", "something newer"));
        assertEquals(Waypoint.Mark.FULL, loaded.on("hub").getFirst().mark());
        assertEquals(List.of(), problems);
    }
}
