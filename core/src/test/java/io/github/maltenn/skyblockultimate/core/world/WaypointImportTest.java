package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointImportTest {
    private static final Point ROCK = new Point("rock", 512, 70, 488, -1);
    private static final Group PLAIN = new Group("Mine", Optional.empty(), false,
            List.of(ROCK, new Point("Rock", 1, 2, 3, -1), ROCK));

    private static Group route(int size) {
        return new Group("gem", Optional.of("hub"), true, Collections.nCopies(size, ROCK));
    }

    @Test
    void previewThenReplace(@TempDir Path folder) {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var store = new WaypointStore(thread, folder.resolve("waypoints.json"), Runnable::run, message -> fail(message));
        for (int i = 1; i <= 30; i++) store.put("hub", new Waypoint("Gem: " + i, 0, 0, 0, -1));
        store.put("garden", new Waypoint("rock", 0, 0, 0, -1));
        var plan = WaypointImport.plan(List.of(PLAIN, route(24)), Optional.of("garden"), store::savedOn);
        assertEquals(30, store.savedOn("hub").size());
        assertTrue(plan.lines().contains("gem → hub: 24 stops (replaces 30)"));
        assertTrue(plan.lines().contains("Mine → garden: 3 points (replaces 1)"));
        plan.apply(store);
        assertEquals(24, store.savedOn("hub").size());
        assertEquals("gem 24", store.savedOn("hub").getLast().name());
        assertTrue(store.savedOn("hub").stream().noneMatch(w -> w.name().endsWith("30")));
        assertEquals(List.of("rock", "Rock 2", "rock 3"), store.savedOn("garden").stream().map(Waypoint::name).toList());
    }

    @Test
    void anImportKeepsTheLookItSaysNothingAbout() {
        var saved = List.of(new Waypoint("rock", 0, 0, 0, 0x80FF0000, Waypoint.Mark.OUTLINE));
        var plain = new Group("Mine", Optional.of("hub"), false,
                List.of(new Point("rock", 1, 2, 3, 0xFF7AA2F7), new Point("new", 1, 2, 3, 0xFF00FF00)));
        var puts = WaypointImport.plan(List.of(plain), Optional.empty(), id -> saved).changes().getFirst().puts();
        assertEquals(new Waypoint("rock", 1, 2, 3, 0x80FF0000, Waypoint.Mark.OUTLINE), puts.getFirst());
        assertEquals(new Waypoint("new", 1, 2, 3, 0xFF00FF00), puts.getLast());
        var ours = new Group("Mine", Optional.of("hub"), false,
                List.of(new Point("rock", 1, 2, 3, 0xFF00FF00, Waypoint.Mark.BEAM, false)));
        assertEquals(new Waypoint("rock", 1, 2, 3, 0xFF00FF00, Waypoint.Mark.BEAM, false),
                WaypointImport.plan(List.of(ours), Optional.empty(), id -> saved).changes().getFirst().puts().getFirst());
    }

    @Test
    void skipsOnlyMissingDestinationsAndLimitsRoutes() {
        var plan = WaypointImport.plan(List.of(PLAIN, route(999)), Optional.empty(), id -> List.of());
        assertEquals(1, plan.changes().size());
        assertTrue(plan.lines().stream().anyMatch(s -> s.contains("join SkyBlock first or use a format that names the island")));
        assertThrows(IllegalArgumentException.class,
                () -> WaypointImport.plan(List.of(route(1000)), Optional.empty(), id -> List.of()));
    }

    @Test
    void loneNumberedWaypointIsNotAnOldRoute() {
        var plan = WaypointImport.plan(List.of(route(2), route(2)), Optional.empty(),
                id -> List.of(new Waypoint("gem 30", 0, 0, 0, -1)));
        assertTrue(plan.changes().getFirst().removes().isEmpty());
        assertEquals("gem 2 1", plan.changes().getLast().puts().getFirst().name());
    }

    @Test
    void singleUse() {
        var pending = new WaypointImport.Pending();
        var plan = WaypointImport.plan(List.of(route(24)), Optional.empty(), id -> List.of());
        assertEquals("24 waypoints into 1 route on hub", plan.summary());
        pending.preview(plan, 10);
        assertSame(plan, pending.confirm(60009));
        assertThrows(IllegalArgumentException.class, () -> pending.confirm(60009));
        pending.preview(plan, 10);
        assertEquals("no import waiting", assertThrows(IllegalArgumentException.class,
                () -> pending.confirm(60010)).getMessage());
        pending.preview(plan, 10);
        pending.cancel();
        assertThrows(IllegalArgumentException.class, () -> pending.confirm(11));
    }
}
