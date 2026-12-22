package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CarpetsTest {
    @Test
    void changesAndWarps(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().getFirst());
        var registry = harness.services().blockLooks();
        var settings = harness.kernel().settings();
        var values = harness.kernel().services().get(Values.class);
        var enabled = Setting.toggle("mining.carpets.enabled", false);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        var mines = new Facts.Location("mini1A", "SKYBLOCK", null, "mining_3", null);
        harness.accept(mines);
        assertFalse(settings.get(enabled));
        assertTrue(registry.current().isEmpty());
        settings.set(enabled, true);
        harness.kernel().features().refresh();
        assertEquals(CarpetPlan.looks("mining_3", "red", true, true, true), registry.current());
        assertEquals(3, registry.current().size());
        assertTrue(values.get(Carpets.ACTIVE).orElseThrow());
        assertFalse(values.get(Carpets.AVAILABLE).orElseThrow());
        registry.report(true);
        harness.ticks(20);
        assertTrue(values.get(Carpets.AVAILABLE).orElseThrow());
        settings.set(Carpets.COLOR, "lime");
        settings.set(Carpets.GRAY, false);
        var lime = registry.current();
        assertEquals(CarpetPlan.looks("mining_3", "lime", false, true, true), lime);
        harness.accept(mines);
        harness.ticks(20);
        assertSame(lime, registry.current());

        harness.warp("mini2B", "hub", "Apple", "abc");
        assertEquals(0, registry.handles());
        assertTrue(registry.current().isEmpty());
        harness.warp("mini3C", "mining_3", "Apple", "abc");
        assertEquals(1, registry.handles());
        assertEquals(lime, registry.current());
        settings.set(enabled, false);
        harness.kernel().features().refresh();
        assertTrue(registry.current().isEmpty());
        assertEquals(0, registry.handles());
        assertTrue(values.get(Carpets.ACTIVE).isEmpty());
        assertTrue(values.get(Carpets.AVAILABLE).isEmpty());
        assertEquals(List.of(), harness.alerts());
        assertEquals(List.of(), harness.errors());
    }
}
