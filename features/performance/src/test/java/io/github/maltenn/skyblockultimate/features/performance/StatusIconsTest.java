package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StatusIconsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.status_icons.enabled", false);
    private ReplayHarness harness;
    private RenderLimitRegistry registry;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
        var services = harness.kernel().services();
        registry = (RenderLimitRegistry) services.get(RenderLimits.class);
        settings = services.get(Settings.class);
        values = services.get(Values.class);
    }

    private void visit(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
        harness.ticks(20);
    }

    private void enable(boolean on) {
        settings.set(ENABLED, on);
        harness.kernel().features().refresh();
    }

    @AfterEach
    void noFailures() {
        assertTrue(harness.alerts().isEmpty());
        assertTrue(harness.links().offers().isEmpty());
        assertTrue(harness.links().confirmations().isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void assertOff() {
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertTrue(values.get(StatusIconFilter.ACTIVE).isEmpty());
        assertTrue(values.get(StatusIconFilter.AVAILABLE).isEmpty());
        assertTrue(values.get(StatusIconFilter.SHOWN).isEmpty());
        assertTrue(values.get(StatusIconFilter.HIDDEN).isEmpty());
    }

    @Test
    void defaultsAndReportsAcrossLiveModes() {
        assertOff();
        enable(true);
        var expected = new StatusIcons(30, true, Set.of("minecraft:mining_fatigue"), Set.of(), true);
        for (String mode : List.of("hub", "mining_3", "dynamic")) {
            visit(mode);
            assertEquals(expected, registry.current().statusIcons(), mode);
            assertTrue(values.get(StatusIconFilter.ACTIVE).orElseThrow());
        }
        assertFalse(values.get(StatusIconFilter.AVAILABLE).orElseThrow());
        registry.reportStatusIcons(true, 2, 3);
        harness.ticks(20);
        assertTrue(values.get(StatusIconFilter.AVAILABLE).orElseThrow());
        assertEquals(2L, values.get(StatusIconFilter.SHOWN).orElseThrow());
        assertEquals(3L, values.get(StatusIconFilter.HIDDEN).orElseThrow());
        enable(false);
        assertOff();
    }

    @Test
    void settingsApplyImmediately() {
        enable(true);
        settings.set(StatusIconFilter.KEEP_HARMFUL, false);
        assertFalse(registry.current().statusIcons().keepHarmful());
        settings.set(StatusIconFilter.INVENTORY, false);
        assertFalse(registry.current().statusIcons().inventory());
        settings.set(StatusIconFilter.KEEP, "Night Vision");
        assertEquals(Set.of("minecraft:night_vision"), registry.current().statusIcons().keep());
        settings.set(StatusIconFilter.LASTING, 0L);
        assertEquals(0, registry.current().statusIcons().lastingSeconds());
        assertTrue(registry.current().statusIcons().active());
        settings.set(StatusIconFilter.HIDE, "");
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertFalse(values.get(StatusIconFilter.ACTIVE).orElseThrow());
    }
}
