package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.DropSizeRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DropSizeTest {
    private final Setting<Boolean> enabled = Setting.toggle("performance.drop_size.enabled", false);
    private ReplayHarness harness;
    private Settings settings;
    private Values values;
    private DropSizeRegistry registry;

    private final ArrayList<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.services().alerts().log().listen(entry -> lines.add(entry.text()));
        var services = harness.kernel().services();
        registry = (DropSizeRegistry) services.get(DropSizes.class);
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
    }

    private void visit(String mode) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        harness.ticks(20);
    }

    private void enable(boolean on) {
        settings.set(enabled, on);
        harness.kernel().features().refresh();
    }

    @AfterEach
    void quiet() {
        assertTrue(lines.isEmpty(), lines.toString());
        assertTrue(harness.alerts().isEmpty(), harness.alerts().toString());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void withdrawn() {
        assertEquals(0, registry.handles());
        assertTrue(registry.current().isEmpty());
        assertTrue(values.get(DropSize.ACTIVE).isEmpty());
        assertTrue(values.get(DropSize.AVAILABLE).isEmpty());
    }

    @Test
    void followsSettingsAndHookHealthUntilDisabled() {
        withdrawn();
        enable(true);
        assertEquals(DropSizePlanTest.DEFAULTS, registry.current());
        assertTrue(values.get(DropSize.ACTIVE).orElseThrow());
        assertFalse(values.get(DropSize.AVAILABLE).orElseThrow());
        registry.report(true);
        harness.ticks(20);
        assertTrue(values.get(DropSize.AVAILABLE).orElseThrow());
        settings.set(DropSize.EPIC, 80L);
        var changed = registry.current();
        assertEquals(80, changed.get(Rarity.EPIC));
        settings.set(DropSize.EPIC, 80L);
        assertSame(changed, registry.current());
        assertEquals(1, registry.handles());
        for (var size : DropSize.SIZES) settings.set(size, 100L);
        assertFalse(values.get(DropSize.ACTIVE).orElseThrow());
        assertTrue(registry.current().isEmpty());
        enable(false);
        withdrawn();
    }

    @Test
    void warpsKeepExactlyOneOwnerWithoutAnnouncements() {
        enable(true);
        var rules = registry.current();
        assertEquals(1, registry.handles());
        for (String island : new String[]{"dynamic", "foraging_1"}) {
            harness.warp("mini" + island, island, "Apple", "123456781234123412341234567890ab").ticks(20);
            assertEquals(1, registry.handles());
            assertEquals(rules, registry.current());
        }
    }
}
