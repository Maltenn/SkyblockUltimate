package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudLayer;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HudLayerFeatureTest {
    @Test
    void onlyChangesFireAndDisablingReleasesEverything(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        Id id = Id.of("everyday.hud_layer");
        var only = module.features().stream().filter(f -> f.id().equals(id)).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), only));
        var layer = game.services().hudLayer();
        var settings = game.kernel().settings();
        var values = game.kernel().services().get(Values.class);
        var events = new ArrayList<Boolean>();
        game.services().triggers().listen(id, fields -> events.add((Boolean) fields.get("shown")));
        game.ticks(2);
        assertEquals(1, layer.handles());
        assertEquals(new HudLayer.Config("hold", false), layer.config());
        assertFalse(values.get(HudLayerFeature.SHOWN).orElseThrow());
        assertFalse(values.get(HudLayerFeature.AVAILABLE).orElseThrow());
        layer.report(true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", "Hub"));
        game.ticks(2);
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "garden", "Garden"));
        game.ticks(2);
        assertTrue(events.isEmpty());
        assertTrue(values.get(HudLayerFeature.AVAILABLE).orElseThrow());
        long version = layer.version();
        settings.set(HudLayerFeature.MODE, "replace");
        settings.set(HudLayerFeature.MODE, "replace");
        assertEquals(version + 1, layer.version());
        assertTrue(layer.replace());
        layer.key(true, true, false);
        game.ticks(3);
        assertTrue(values.get(HudLayerFeature.SHOWN).orElseThrow());
        layer.key(false, true, false);
        game.ticks(2);
        assertFalse(values.get(HudLayerFeature.SHOWN).orElseThrow());
        assertEquals(List.of(true, false), events);
        settings.set(Setting.toggle("everyday.hud_layer.enabled", true), false);
        game.kernel().features().refresh();
        layer.key(true, true, false);
        assertEquals(0, layer.handles());
        assertFalse(layer.shown());
        assertTrue(values.get(HudLayerFeature.SHOWN).isEmpty());
        assertTrue(values.get(HudLayerFeature.AVAILABLE).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }
}
