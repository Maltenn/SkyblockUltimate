package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkyViewTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.sky.enabled", false);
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
        assertTrue(values.get(SkyView.HIDDEN).isEmpty());
        assertTrue(values.get(SkyView.AVAILABLE).isEmpty());
        assertTrue(values.get(SkyView.DARKENED).isEmpty());
    }

    private void check(boolean clouds, int percent) {
        assertEquals(new RenderLimits.Sky(clouds, percent), registry.current().sky());
        assertEquals(clouds, values.get(SkyView.HIDDEN).orElseThrow());
        assertEquals(percent < 100, values.get(SkyView.DARKENED).orElseThrow());
    }

    @Test
    void defaultsAndLiveModes() {
        visit("mining_3");
        assertOff();
        enable(true);
        check(true, 100);
        for (String mode : List.of("crystal_hollows", "mineshaft", "dungeon", "dungeon_hub", "kuudra")) {
            visit(mode);
            check(true, 100);
        }
        visit("crimson_isle");
        check(false, 25);
        visit("hub");
        check(false, 100);
    }

    @Test
    void editsApplyImmediatelyAndUnknownModesStayVanilla() {
        enable(true);
        settings.set(SkyView.CLOUD_ISLANDS, " , ALL , typo");
        settings.set(SkyView.NIGHT_ISLANDS, "all");
        check(true, 25);
        visit("typo");
        check(false, 100);
        visit("mining_3");
        settings.set(SkyView.CLOUD_ISLANDS, "  Mining_3, ,");
        settings.set(SkyView.NIGHT_ISLANDS, " , DWARVEN_MINES ");
        check(true, 25);
        settings.set(SkyView.NIGHT_BRIGHTNESS, 100L);
        check(true, 100);
        settings.set(SkyView.NIGHT_BRIGHTNESS, 0L);
        check(true, 0);
        settings.set(SkyView.CLOUD_ISLANDS, "");
        check(false, 0);
        settings.set(SkyView.NIGHT_ISLANDS, "");
        check(false, 100);
    }

    @Test
    void bothHooksRequiredForHealth() {
        enable(true);
        registry.reportSky(true, false);
        harness.ticks(20);
        assertFalse(values.get(SkyView.AVAILABLE).orElseThrow());
        registry.reportSky(true, true);
        harness.ticks(20);
        assertTrue(values.get(SkyView.AVAILABLE).orElseThrow());
        registry.reportSky(false, true);
        harness.ticks(20);
        assertFalse(values.get(SkyView.AVAILABLE).orElseThrow());
    }

    @Test
    void warpsReplaceRulesAndDisableWithdrawsEverything() {
        enable(true);
        visit("mining_3");
        check(true, 100);
        harness.warp("mini2", "hub", "Apple", "abc").ticks(20);
        check(false, 100);
        harness.warp("mini3", "mining_3", "Apple", "abc").ticks(20);
        check(true, 100);
        harness.warp("mini4", "mining_3", "Apple", "abc").ticks(20);
        check(true, 100);
        enable(false);
        assertOff();
    }

    @Test
    void updatesHandleOnlyWhenSelectionChanges() {
        class CountingRender implements RenderLimits, RenderLimits.Handle {
            int sets;
            Limits current = Limits.NONE;
            public Limits current() { return current; }
            public Handle apply(Limits limits) { current = limits; return this; }
            public void set(Limits limits) { current = limits; sets++; }
            public void close() { current = Limits.NONE; }
        }
        var fake = new CountingRender();
        var enabled = new java.util.concurrent.atomic.AtomicBoolean();
        var game = new ReplayHarness(feature -> enabled.get() && feature.id().value().equals("performance.sky"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(RenderLimits.class, fake);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enabled.set(true);
        for (String mode : List.of("hub", "mineshaft", "crystal_hollows", "dungeon")) {
            game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
            game.ticks(20);
        }
        game.kernel().settings().set(SkyView.NIGHT_BRIGHTNESS, 20L);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertEquals(1, fake.sets);
    }

    @Test
    void ownColourOnChosenIslands() {
        enable(true);
        settings.set(SkyView.COLOR, "#203060");
        assertEquals(0x203060, registry.current().sky().color());
        settings.set(SkyView.COLOR_ISLANDS, "dwarven_mines");
        assertEquals(-1, registry.current().sky().color());
        visit("mining_3");
        assertEquals(0x203060, registry.current().sky().color());
        settings.set(SkyView.COLOR, "bluish");
        assertEquals(-1, registry.current().sky().color());
    }
}
