package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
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

class PlayerArmorTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.armor.enabled", false);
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
        assertTrue(values.get(PlayerArmor.ACTIVE).isEmpty());
        assertTrue(values.get(PlayerArmor.AVAILABLE).isEmpty());
        assertTrue(values.get(PlayerArmor.PLAYERS).isEmpty());
    }

    @Test
    void defaultsStatusAndShutdown() {
        assertOff();
        enable(true);
        assertEquals(new Armor(true, false, false, true, true, true, false, true), registry.current().armor());
        assertTrue(values.get(PlayerArmor.ACTIVE).orElseThrow());
        assertFalse(values.get(PlayerArmor.AVAILABLE).orElseThrow());
        assertEquals(0L, values.get(PlayerArmor.PLAYERS).orElseThrow());
        var changes = new ArrayList<Object>();
        values.observe(PlayerArmor.ACTIVE, value -> value.ifPresent(changes::add));
        values.observe(PlayerArmor.AVAILABLE, value -> value.ifPresent(changes::add));
        values.observe(PlayerArmor.PLAYERS, value -> value.ifPresent(changes::add));
        registry.reportArmor(true, 42);
        harness.ticks(60);
        settings.set(PlayerArmor.HEAD, true);
        assertEquals(List.of(true, 42L), changes);
        registry.reportArmor(true, 3);
        harness.ticks(20);
        assertEquals(List.of(true, 42L, 3L), changes);
        enable(false);
        assertOff();
    }

    @Test
    void piecesAreIndependent() {
        enable(true);
        settings.set(PlayerArmor.CHEST, false);
        assertEquals(new Armor(true, false, false, false, true, true, false, true), registry.current().armor());
        settings.set(PlayerArmor.LEGS, false);
        assertEquals(new Armor(true, false, false, false, false, true, false, true), registry.current().armor());
        settings.set(PlayerArmor.FEET, false);
        assertTrue(registry.current().none());
        assertFalse(values.get(PlayerArmor.ACTIVE).orElseThrow());
        settings.set(PlayerArmor.HEAD, true);
        assertEquals(new Armor(true, false, true, false, false, false, false, true), registry.current().armor());
        settings.set(PlayerArmor.HEADS, true);
        settings.set(PlayerArmor.HEAD, false);
        assertEquals(new Armor(true, false, false, false, false, false, true, true), registry.current().armor());
    }

    @Test
    void targetsAndInventoryPreviewApplyImmediately() {
        enable(true);
        settings.set(PlayerArmor.WHO, "everyone");
        assertEquals(new Armor(true, true, false, true, true, true, false, true), registry.current().armor());
        settings.set(PlayerArmor.WHO, "self");
        assertEquals(new Armor(false, true, false, true, true, true, false, true), registry.current().armor());
        settings.set(PlayerArmor.PREVIEWS, false);
        assertEquals(new Armor(false, true, false, true, true, true, false, false), registry.current().armor());
    }

    @Test
    void liveModesFollowAreaAndSettingChanges() {
        enable(true);
        for (String mode : List.of("dynamic", "hub", "dungeon", "mining_3", "dungeon_hub", "crimson_isle")) {
            visit(mode);
            boolean busy = !mode.equals("dynamic") && !mode.equals("dungeon");
            assertEquals(busy, registry.current().armor().active(), mode);
            assertEquals(busy, values.get(PlayerArmor.ACTIVE).orElseThrow(), mode);
            settings.set(PlayerArmor.WHERE, "everywhere");
            assertTrue(registry.current().armor().active(), mode);
            settings.set(PlayerArmor.WHERE, "busy");
            assertEquals(busy, registry.current().armor().active(), mode);
        }
    }

    @Test
    void seeThroughInsteadOfHidden() {
        enable(true);
        settings.set(PlayerArmor.OPACITY, 40L);
        assertEquals(new Armor(true, false, false, true, true, true, false, true, 40), registry.current().armor());
        settings.set(PlayerArmor.OPACITY, 0L);
        assertEquals(0, registry.current().armor().opacity());
    }
}
