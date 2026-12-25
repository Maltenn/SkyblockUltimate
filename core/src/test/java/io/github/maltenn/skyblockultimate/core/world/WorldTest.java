package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.io.IOException;
import java.nio.file.Files;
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
    void aWordThatCountsDownFollowsWhileItsMarkStays() {
        var registry = new WorldShapeRegistry(thread);
        registry.setSafeColors(true);
        Shape chest = new Shape.Beam(new Vec3(1, 2, 3), 0xFF123456);
        var nine = new Shape.Label(new Vec3(1, 4, 3), "9s", 0xFF123456, false, false);
        var eight = new Shape.Label(new Vec3(1, 4, 3), "8s", 0xFF123456, false, false);
        var mark = registry.add(List.of());
        mark.set(List.of(chest), List.of(nine));
        assertEquals(List.of(chest, nine), registry.shapes());
        mark.set(List.of(chest), List.of(eight));
        assertEquals(List.of(chest, eight), registry.shapes());
        mark.set(List.of(chest));
        assertEquals(List.of(chest), registry.shapes());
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
        var later = new Shape.Label(word.position(), "12s", 0xFFFFFFFF, false, false);
        mark.set(List.of(good, picked), List.of(later));
        assertEquals(later, registry.shapes().get(2), "a word that counts down, over a mark that stays");
        mark.set(List.of(picked));
        assertEquals(List.of(picked, good), registry.shapes(), "the words go with their marks");
        registry.setSafeColors(false);
        name.close();
        assertEquals(List.of(picked), registry.shapes());
    }

    /** A chest's box stays the same for many seconds while the seconds beside it run. */
    @Test
    void wordsChangeWhileTheirMarksStay() {
        WorldShapeRegistry registry = new WorldShapeRegistry(thread);
        registry.setSafeColors(true);
        Shape box = new Shape.Beam(new Vec3(1, 2, 3), 0xFFFFFFFF);
        var nine = new Shape.Label(new Vec3(1, 4, 3), "9s", 0xFFFFFFFF, false, false);
        var eight = new Shape.Label(new Vec3(1, 4, 3), "8s", 0xFFFFFFFF, false, false);
        WorldShapes.Handle mark = registry.add(List.of());
        mark.set(List.of(box), List.of(nine));
        assertEquals(List.of(box, nine), registry.shapes());
        mark.set(List.of(box), List.of(eight));
        assertEquals(List.of(box, eight), registry.shapes());
        mark.set(List.of(box));
        assertEquals(List.of(box), registry.shapes());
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

    private WaypointStore store(Path file, List<String> problems) {
        return new WaypointStore(thread, file, Runnable::run, problems::add);
    }

    @Test
    void aDamagedWaypointFileComesBackFromItsBackupOrIsReported(@TempDir Path dir) throws IOException {
        List<String> problems = new ArrayList<>();
        Path file = dir.resolve("waypoints.json");
        WaypointStore first = store(file, problems);
        first.put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        first.flush();
        first.put("hub", new Waypoint("Desk", 0, 72, 0, 0xFFFF5555));
        first.flush();
        Files.writeString(file, "{\"version\":1,\"isl");
        WaypointStore loaded = store(file, problems);
        loaded.load();
        assertEquals(List.of("Bank"), loaded.on("hub").stream().map(Waypoint::name).toList(), "the save before the last");
        assertEquals(List.of(), problems);

        Files.writeString(dir.resolve("waypoints.json.bak"), "[]");
        loaded = store(file, problems);
        loaded.load();
        assertEquals(List.of(), loaded.on("hub"));
        assertEquals(1, problems.size(), "both copies damaged is said");

        problems.clear();
        store(dir.resolve("never.json"), problems).load();
        assertEquals(List.of(), problems, "a first start is no problem");
    }

    @Test
    void oneBadWaypointDoesNotTakeTheOthers() {
        List<String> problems = new ArrayList<>();
        WaypointStore store = store(folder.resolve("waypoints.json"), problems);
        String good = "{\"name\":\"Bank\",\"x\":1,\"y\":70,\"z\":-3,\"color\":\"FF55FFFF\"";
        store.loadJson("{\"islands\":{\"hub\":[5,{\"name\":\"NoPlace\"}," + good.replace("FF55FFFF", "blue") + "},"
                + good + ",\"mark\":{\"shape\":\"round\"}}],\"garden\":\"gone\",\"rift\":[null]}}");
        assertEquals(List.of(new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF)), store.on("hub"));
        assertEquals(4, problems.size());
        assertFalse(store.toJson().contains("rift"));
        store.loadJson("{\"islands\":[]}");
        assertEquals(List.of(), store.on("hub"));
    }

    @Test
    void temporaryPlacesAreShownButNeverSaved() {
        WaypointStore store = store(folder.resolve("waypoints.json"), new ArrayList<>());
        int[] changes = {0};
        store.onChange(() -> changes[0]++);
        var place = new Waypoint("Here", 1, 70, -3, 0xFF55FFFF);
        Subscription one = store.temporary("hub", place);
        Subscription two = store.temporary("hub", place);
        assertEquals(2, store.on("hub").size());
        assertEquals(List.of(), store.on("garden"));
        assertEquals(List.of(), store.savedOn("hub"));
        assertFalse(store.toJson().contains("Here"));
        one.close();
        one.close();
        assertEquals(List.of(place), store.on("hub"), "a second close leaves the other feature's place");
        assertEquals(3, changes[0]);
        two.close();
        assertEquals(List.of(), store.on("hub"));
    }

    @Test
    void severalAreAddedTogetherOrNotAtAll() {
        WaypointStore store = store(folder.resolve("waypoints.json"), new ArrayList<>());
        var bank = new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF);
        var desk = new Waypoint("Desk", 0, 72, 0, 0xFFFF5555);
        store.put("hub", bank);
        assertFalse(store.append("hub", List.of(desk, new Waypoint("BANK", 5, 70, 5, -1))));
        assertFalse(store.append("hub", List.of(desk, new Waypoint("desk", 5, 70, 5, -1))), "twice in the list itself");
        assertEquals(List.of(bank), store.on("hub"));
        assertTrue(store.append("hub", List.of(desk)));
        assertEquals(List.of(bank, desk), store.on("hub"));
        assertFalse(store.remove("garden", "Bank"));
        assertFalse(store.remove("hub", "Nowhere"));
    }

    @Test
    void aSaveWaitsUntilTheChangesHaveSettled(@TempDir Path dir) {
        Path file = dir.resolve("waypoints.json");
        WaypointStore store = store(file, new ArrayList<>());
        store.put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        for (int i = 0; i < 39; i++) store.tick();
        store.put("hub", new Waypoint("Bank", 2, 70, -3, 0xFF55FFFF));
        for (int i = 0; i < 39; i++) store.tick();
        assertFalse(Files.exists(file));
        store.tick();
        WaypointStore loaded = store(file, new ArrayList<>());
        loaded.load();
        assertEquals(2, loaded.on("hub").getFirst().x());
    }
}
