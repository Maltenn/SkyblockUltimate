package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.CameraZoom;
import io.github.maltenn.skyblockultimate.api.render.ZoomEnded;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.ZoomRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZoomTest {
    private final List<Double> ended = new ArrayList<>();
    private ReplayHarness game;
    private ZoomRegistry zoom;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var onlyZoom = module.features().stream().filter(f -> f.id().value().equals("everyday.zoom")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), onlyZoom));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
        zoom = game.services().cameraZoom();
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.kernel().events().subscribe(Id.of("test"), ZoomEnded.class, EventPriority.NORMAL,
                event -> ended.add(event.magnification()));
    }

    private void visit(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.ticks(2);
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void configurationAndCleanup() {
        assertEquals(1, zoom.handles());
        assertEquals(new CameraZoom.Config("smart", 4, 1.25, 180, "scaled", true), zoom.config());
        long version = zoom.version();
        settings.set(Zoom.MODE, "hold");
        settings.set(Zoom.MODE, "hold");
        assertEquals(version + 1, zoom.version());
        zoom.command();
        game.ticks(2);
        settings.set(Setting.toggle("everyday.zoom.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, zoom.handles());
        zoom.key(true, 1);
        assertFalse(zoom.zoomed());
        assertTrue(values.get(Zoom.ZOOMED).isEmpty());
        assertTrue(values.get(Zoom.ZOOM_LEVEL).isEmpty());
        assertTrue(values.get(Zoom.AVAILABLE).isEmpty());
    }

    @Test
    void islandMemoryAndValues() {
        visit("crystal_hollows");
        zoom.report(true);
        zoom.key(true, 0);
        game.ticks(2);
        assertTrue(values.get(Zoom.ZOOMED).orElseThrow());
        assertTrue(values.get(Zoom.AVAILABLE).orElseThrow());
        assertEquals(4, values.get(Zoom.ZOOM_LEVEL).orElseThrow());
        zoom.scroll(1);
        zoom.scroll(1);
        game.ticks(2);
        assertEquals(6.3, values.get(Zoom.ZOOM_LEVEL).orElseThrow());
        zoom.key(false, 300_000_000);
        game.ticks(2);
        assertEquals(List.of(6.25), ended);
        assertFalse(values.get(Zoom.ZOOMED).orElseThrow());
        assertTrue(values.get(Zoom.ZOOM_LEVEL).isEmpty());
        visit("hub");
        assertEquals(4, zoom.config().start());
        visit("crystal_hollows");
        assertEquals(6.25, zoom.config().start());
        visit("dynamic");
        zoom.command();
        zoom.scroll(1);
        zoom.cancel();
        visit("private_island");
        assertEquals(5, zoom.config().start());
        assertEquals("crystal_hollows=6.3;private_island=5",
                game.services().trackers().tracker(Id.of("everyday.zoom")).label("levels").orElseThrow());
    }

    @Test
    void lateCancelCreditsOldIslandAndSessionSurvivesReactivation() {
        zoom.command();
        zoom.scroll(1);
        visit("mining_3");
        zoom.cancel();
        assertEquals(4, zoom.config().start());
        visit("hub");
        assertEquals(5, zoom.config().start());
        settings.set(Zoom.REMEMBER, "session");
        zoom.command();
        zoom.scroll(-1);
        game.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        game.ticks(2);
        assertEquals(0, zoom.handles());
        visit("dungeon");
        assertEquals(3.2, zoom.config().start());
    }

    @Test
    void baselineAndSharedMemory() {
        var changes = new ArrayList<>();
        values.observe(Zoom.ZOOMED, changes::add);
        values.observe(Zoom.AVAILABLE, changes::add);
        values.observe(Zoom.ZOOM_LEVEL, changes::add);
        changes.clear();
        long version = zoom.version();
        visit("mining_3");
        visit("dungeon");
        assertEquals(version, zoom.version());
        assertTrue(changes.isEmpty());
        assertTrue(ended.isEmpty());
        settings.set(Zoom.REMEMBER, "session");
        zoom.command();
        zoom.scroll(1);
        zoom.cancel();
        visit("hub");
        assertEquals(5, zoom.config().start());
        settings.set(Zoom.REMEMBER, "off");
        zoom.command();
        zoom.scroll(-1);
        zoom.cancel();
        assertEquals(4, zoom.config().start());
    }
}
