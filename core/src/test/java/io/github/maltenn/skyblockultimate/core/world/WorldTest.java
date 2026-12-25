package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void aRenamedWaypointKeepsItsPlaceInTheList(@TempDir Path dir) {
        WaypointStore store = new WaypointStore(thread, dir.resolve("w.json"), Runnable::run, problem -> { });
        store.put("hub", new Waypoint("Bank", 1, 70, -3, -1));
        store.put("hub", new Waypoint("Desk", 0, 72, 0, -1));
        int[] changes = {0};
        store.onChange(() -> changes[0]++);
        var vault = new Waypoint("Vault", 1, 70, -3, -1).shown(false);
        assertTrue(store.replace("hub", "BANK", vault));
        assertEquals(vault, store.savedOn("hub").getFirst());
        assertEquals(1, changes[0], "one change, never a moment without it");
        org.junit.jupiter.api.Assertions.assertFalse(store.replace("hub", "Vault", new Waypoint("desk", 0, 0, 0, -1)));
        org.junit.jupiter.api.Assertions.assertFalse(store.replace("hub", "Bank", vault), "gone");
        assertEquals(List.of("hub"), store.islands());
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
