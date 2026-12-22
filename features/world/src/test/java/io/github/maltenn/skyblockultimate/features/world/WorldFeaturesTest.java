package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Waypoint markers through the real wiring: the island's waypoints become beams, boxes and labels. */
class WorldFeaturesTest {
    @TempDir
    Path folder;

    @Test
    void drawsTheWaypointsOfTheIslandYouAreOn() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        ReplayHarness harness = ReplayHarness.withServices(folder,
                (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"), modules.toArray(ModuleDescriptor[]::new));
        harness.services().waypoints().put("hub", new Waypoint("Race Test 1", 1, 70, 0, -1));
        harness.services().waypoints().put("hub", new Waypoint("Race Test 2", 8, 70, 0, -1));
        harness.services().waypoints().put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        harness.services().waypoints().put("garden", new Waypoint("Desk", 0, 72, 0, 0xFFFF5555));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));

        List<Shape> shapes = harness.services().worldShapes().shapes();
        assertTrue(harness.services().worldShapes().tagged().stream().anyMatch(group -> "personal".equals(group.category())));
        assertEquals(3, shapes.size(), "box, beam and label for Bank");
        assertTrue(shapes.stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Bank")));

        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        assertTrue(harness.services().worldShapes().shapes().stream()
                .anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Desk")));

        harness.kernel().services().get(Settings.class).set(WaypointMarkers.BEAMS, false);
        assertEquals(2, harness.services().worldShapes().shapes().size());

        harness.services().waypoints().put("garden", new Waypoint("Composter", 5, 72, 5, 0xFFFFFFFF));
        assertEquals(4, harness.services().worldShapes().shapes().size());

        harness.accept(new Facts.Connection(false));
        assertEquals(List.of(), harness.services().worldShapes().shapes(), "nothing off SkyBlock");
    }
}
