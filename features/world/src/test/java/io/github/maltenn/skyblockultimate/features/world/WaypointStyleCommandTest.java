package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.WaypointStyle.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointStyleCommandTest {
    @Test
    void listingEditsAndReset(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        Settings settings = game.kernel().settings();
        assertEquals("All markers use the normal look. Change one with /sbu waypoint style diana opacity 60", WaypointStyleCommand.run(settings, "").message());
        assertEquals("diana: normal look", WaypointStyleCommand.run(settings, "diana").message());
        var all = WaypointStyleCommand.run(settings, "all opacity 70");
        assertEquals(new WaypointStyleCommand.Change<>(OPACITY, 70L), all.changes().getFirst());
        settings.set(OPACITY, 70L);
        var one = WaypointStyleCommand.run(settings, "diana beam_height 20");
        assertEquals("diana: beam_height=20", one.message());
        assertEquals(new WaypointStyleCommand.Change<>(DIANA, "beam_height=20"), one.changes().getFirst());
        settings.set(DIANA, "beam_height=20");
        assertEquals("all: opacity=70\ndiana: beam_height=20", WaypointStyleCommand.run(settings, "").message());
        assertEquals("diana: opacity=70 beam_height=20", WaypointStyleCommand.run(settings, "diana").message());
        assertEquals(new WaypointStyleCommand.Change<>(DIANA, null),
                WaypointStyleCommand.run(settings, "diana reset").changes().getFirst());
        var reset = WaypointStyleCommand.run(settings, "all reset");
        assertEquals(18, reset.changes().size());
        assertTrue(reset.changes().stream().allMatch(c -> c.value() == null && c.setting() != DIANA));
        settings.set(DIANA, "bad=x");
        settings.set(ENABLED, false);
        String listing = WaypointStyleCommand.run(settings, "").message();
        assertTrue(listing.contains("(ignored: bad=x (no such setting))"));
        assertTrue(listing.contains("Waypoint look is off, so nothing changes. Turn it on: /sbu settings waypoint look"));
        for (String args : new String[]{"all beam_hieght 20", "race opacity bad", "helpers beam yes", "bad"}) {
            assertTrue(WaypointStyleCommand.run(settings, args).changes().isEmpty());
        }
        assertTrue(WaypointStyleCommand.run(settings, "bad").message().contains("/sbu waypoint style diana opacity 60"));
        assertTrue(WaypointStyleCommand.run(settings, "all beam_hieght 20").message().contains("'beam_hieght'"));
        assertTrue(WaypointStyleCommand.run(settings, "race opacity bad").message().contains("bad"));
        assertEquals(2.0, WaypointStyleCommand.run(settings, "all label_size 9").changes().getFirst().value());
    }
}
