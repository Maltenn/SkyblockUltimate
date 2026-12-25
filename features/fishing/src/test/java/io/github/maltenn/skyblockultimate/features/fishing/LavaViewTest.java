package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LavaViewTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.lava_view.enabled", false);
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Values values;
    private RenderLimits limits;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().getFirst());
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        limits = replay.services().renderLimits();
        assertFalse(settings.get(ENABLED));
        settings.set(ENABLED, true);
        replay.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    /** Thinner fog has no color: without seeing through lava neither the tint nor the own color shows. */
    @Test
    void bothColorsNeedLavaToSeeThrough() {
        assertEquals(LavaView.TINT.needs(), LavaView.COLOR.needs());
    }

    @Test
    void quietChangesAndExit() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        var rod = RodKindTest.item("MAGMA_ROD", "");
        held.set(rod);
        var first = limits.current();
        assertEquals(new Lava(true, 45, "ember", true), first.lava());
        held.set(rod);
        values.publish(SkyblockValues.BOBBER_LIQUID).set("lava");
        replay.ticks(40);
        org.junit.jupiter.api.Assertions.assertSame(first, limits.current());
        assertFalse(values.get(LavaView.AVAILABLE).orElseThrow());
        assertFalse(values.get(LavaView.ACTIVE).orElseThrow());
        settings.set(LavaView.TINT, "water");
        settings.set(LavaView.OPACITY, 65L);
        assertEquals(new Lava(true, 65, "water", true), limits.current().lava());
        assertTrue(replay.hud().widgets().stream().noneMatch(id -> id.toString().contains("lava_view")));
        assertTrue(replay.alerts().isEmpty());
        replay.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        replay.ticks(20);
        assertEquals(Lava.NONE, limits.current().lava());
    }

    @Test
    void pollsHookHealthAndExpiresWithoutAnotherItemChange() {
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        liquid.set("lava");
        var registry = (io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry) limits;
        registry.report(RenderLimits.Stats.NONE, false, false, false, true, false);
        replay.ticks(20);
        assertTrue(values.get(LavaView.ACTIVE).orElseThrow());
        assertTrue(values.get(LavaView.AVAILABLE).orElseThrow());
        assertFalse(values.get(LavaView.FOG_AVAILABLE).orElseThrow());
        liquid.clear();
        now = now.plusSeconds(29);
        replay.ticks(20);
        assertTrue(limits.current().lava().see());
        now = now.plusSeconds(1);
        replay.ticks(20);
        assertEquals(Lava.NONE, limits.current().lava());
        assertFalse(values.get(LavaView.ACTIVE).orElseThrow());
    }

    @Test
    void stopClearsOwnedState() {
        settings.set(LavaView.WHEN, "island");
        assertTrue(limits.current().lava().see());
        settings.set(ENABLED, false);
        replay.kernel().features().refresh();
        assertEquals(RenderLimits.Limits.NONE, limits.current());
        assertTrue(values.get(LavaView.ACTIVE).isEmpty());
        assertTrue(values.get(LavaView.AVAILABLE).isEmpty());
        assertTrue(values.get(LavaView.FOG_AVAILABLE).isEmpty());
    }

    @Test
    void anOwnColourWinsOnceItIsComplete() {
        assertThrows(IllegalArgumentException.class, () -> new Lava(true, 45, "#12345", true));
        assertEquals("#00ff88", new Lava(true, 45, "#00ff88", true).tint());
    }

    @Test
    void galateaAndStrandedIslandsHaveLavaFishingToo() {
        values.publish(SkyblockValues.HELD_ITEM).set(RodKindTest.item("MAGMA_ROD", ""));
        for (String mode : List.of("foraging_2", "dynamic")) {
            replay.accept(new Facts.Location("mini3C", "SKYBLOCK", null, mode, null));
            replay.ticks(20);
            assertTrue(limits.current().lava().see(), mode);
        }
        replay.accept(new Facts.Location("mini4D", "SKYBLOCK", null, "foraging_1", null));
        replay.ticks(20);
        assertEquals(Lava.NONE, limits.current().lava());
    }
}
