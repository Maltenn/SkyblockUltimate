package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.HeadSizes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.HeadSizeRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HeadSizeTest {
    private final Setting<Boolean> enabled = Setting.toggle("items.head_size.enabled", false);
    private ReplayHarness harness;
    private Settings settings;
    private Values values;
    private HeadSizeRegistry registry;

    private final ArrayList<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.services().alerts().log().listen(entry -> lines.add(entry.text()));
        var services = harness.kernel().services();
        registry = (HeadSizeRegistry) services.get(HeadSizes.class);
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
        assertEquals(new HeadSizeRegistry.Sizes(100, 100), registry.current());
        assertTrue(values.get(HeadSize.AVAILABLE).isEmpty());
    }

    @Test
    void followsSettingsAndHookHealthUntilDisabled() {
        withdrawn();
        enable(true);
        assertEquals(new HeadSizeRegistry.Sizes(115, 115), registry.current());
        assertFalse(values.get(HeadSize.AVAILABLE).orElseThrow());
        registry.report(true);
        harness.ticks(20);
        assertTrue(values.get(HeadSize.AVAILABLE).orElseThrow());
        settings.set(HeadSize.MENUS, false);
        settings.set(HeadSize.SIZE, 80L);
        assertEquals(new HeadSizeRegistry.Sizes(100, 80), registry.current());
        settings.set(HeadSize.HOTBAR, false);
        settings.set(HeadSize.MENUS, true);
        assertEquals(new HeadSizeRegistry.Sizes(80, 100), registry.current());
        settings.set(HeadSize.SIZE, 100L);
        assertEquals(new HeadSizeRegistry.Sizes(100, 100), registry.current());
        enable(false);
        withdrawn();
    }

    @Test
    void warpReappliesOnePairAndLobbyWithdrawsIt() {
        enable(true);
        settings.set(HeadSize.HOTBAR, false);
        harness.warp("mini2B", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertEquals(1, registry.handles());
        assertEquals(new HeadSizeRegistry.Sizes(115, 100), registry.current());
        harness.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        harness.ticks(20);
        withdrawn();
    }
}
