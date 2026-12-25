package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SoundBoardTest {
    @Test void settingsAndLifetime(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var settings = game.kernel().settings();
        var library = game.services().alerts();
        var values = game.session().values();
        var signals = new ArrayList<Object>();
        game.services().triggers().listen(Id.of("sounds.rescanned"), fields -> signals.add(fields.get("files")));
        game.ticks(1);
        assertTrue(signals.isEmpty());
        library.rescan();
        game.ticks(1);
        assertTrue(signals.contains(0L));
        assertTrue(values.get(Id.of("sounds.last")).isEmpty());
        settings.set(SoundBoard.BELL, "warning");
        settings.set(SoundBoard.VOLUME, 60L);
        settings.set(SoundBoard.ROUTES, "dungeons.quiz=file:a; rule:drop=rare; broken; bad.key=file:../oops");
        assertEquals(0.6, library.setup().volume());
        assertEquals(3L, values.get(Id.of("sounds.routes")).orElseThrow());
        assertEquals(2L, values.get(Id.of("sounds.route_errors")).orElseThrow());
        library.sound(Alerts.Sound.BELL);
        assertTrue(game.alerts().contains("sound WARNING"));
        assertEquals("warning", values.get(Id.of("sounds.last")).orElseThrow());
        settings.set(SoundBoard.MODE, "off");
        assertEquals(SoundLibrary.Mode.OFF, library.setup().mode());
        settings.set(Setting.toggle("everyday.sounds.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(SoundLibrary.SoundSetup.DEFAULT, library.setup());
        for (String key : List.of("mode", "files", "routes", "route_errors", "last")) {
            assertTrue(values.get(Id.of("sounds." + key)).isEmpty());
        }
        assertEquals(List.of(), game.errors());
    }

    @Test void warnsOnce(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var signals = new ArrayList<Object>();
        game.services().triggers().listen(Id.of("sounds.missing"), fields -> signals.add(fields.get("route")));
        game.kernel().settings().set(SoundBoard.BELL, "file:missing");
        game.services().alerts().sound(Alerts.Sound.BELL);
        game.services().alerts().sound(Alerts.Sound.BELL);
        assertEquals(1, game.alerts().stream().filter(line -> line.contains("missing.ogg")).count());
        assertEquals(List.of("cue:bell"), signals);
        game.kernel().settings().set(SoundBoard.WARN_MISSING, false);
        game.kernel().settings().set(SoundBoard.PING, "file:quiet");
        game.services().alerts().sound(Alerts.Sound.PING);
        assertFalse(game.alerts().stream().anyMatch(line -> line.contains("quiet.ogg")));
        assertEquals(List.of("cue:bell", "cue:ping"), signals);
        assertEquals(List.of("problem: Sound unavailable: missing.ogg", "problem: Sound unavailable: quiet.ogg"),
                game.errors());
    }

    @Test void aBrokenRouteIsReportedOnceNotAfterEveryWarp(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", id);
        var settings = game.kernel().settings();
        settings.set(SoundBoard.ROUTES, "broken");
        settings.set(SoundBoard.VOLUME, 60L);
        game.warp("mini2", "garden", "Apple", id);
        game.ticks(20);
        assertEquals(1, game.said().stream().filter(line -> line.contains("Not used: the sound for broken.")).count(),
                game.said().toString());
        settings.set(SoundBoard.ROUTES, "broken; worse");
        assertEquals(1, game.said().stream().filter(line -> line.contains("Not used: the sound for broken, worse.")).count());
        settings.set(SoundBoard.ROUTES, "");
        settings.set(SoundBoard.ROUTES, "broken");
        assertEquals(2, game.said().stream().filter(line -> line.contains("Not used: the sound for broken.")).count());
    }
}
