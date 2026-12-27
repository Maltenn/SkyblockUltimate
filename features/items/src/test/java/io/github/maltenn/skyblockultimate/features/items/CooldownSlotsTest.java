package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.item.AbilityTimers;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CooldownSlotsTest {
    private final SkyblockItem staff = ItemReader.read(ItemReader.parseJson("{\"id\":\"STAFF\"}"),
            "Staff", List.of(), 1).orElseThrow();
    private ReplayHarness harness;
    private AbilityTimers timers;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        timers = AbilityTimers.READING.running(harness.session().values()).orElseThrow();
        timers.show(new AbilityCooldowns(List.of(new Entry("Wave", "STAFF", 0, 10000))));
    }

    private void dropCache() {
        for (int i = 0; i < 20; i++) harness.services().slotOverlays().tick();
    }

    @Test
    void sharedTimerDrivesSlotsAndHeldValuesThroughExpiry() {
        var slots = harness.services().slotOverlays();
        var values = harness.session().values();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(staff);
        assertEquals("Wave", values.get(CooldownSlots.HELD).orElseThrow());
        assertEquals(false, values.get(CooldownSlots.READY).orElseThrow());
        assertEquals(new ItemBar(0, SlotText.GOLD), slots.bar(staff).orElseThrow());
        now = 5000;
        harness.ticks(2);
        dropCache();
        assertEquals(new ItemBar(.5f, SlotText.GOLD), slots.bar(staff).orElseThrow());
        assertEquals("5s", slots.decoration(staff, Optional.empty()).orElseThrow().text().orElseThrow());
        assertEquals(List.of(new TooltipLine("Wave: ready in 5s", TooltipLine.GOLD)),
                harness.services().tooltips().lines(staff));
        assertEquals(5.0, values.get(CooldownSlots.LEFT).orElseThrow());
        var drill = ItemReader.read(ItemReader.parseJson("{\"id\":\"DRILL\",\"drill_fuel\":90}"),
                "Drill", List.of("Fuel: 950/1k"), 1).orElseThrow();
        held.set(drill);
        assertEquals(.09f, slots.bar(drill).orElseThrow().fill());
        assertTrue(values.get(CooldownSlots.HELD).isEmpty());
        assertTrue(values.get(CooldownSlots.LEFT).isEmpty());
        assertTrue(values.get(CooldownSlots.READY).isEmpty());
        held.set(staff);
        now = 10000;
        harness.ticks(2);
        assertTrue(values.get(CooldownSlots.HELD).isEmpty());
        assertTrue(values.get(CooldownSlots.LEFT).isEmpty());
        assertEquals(true, values.get(CooldownSlots.READY).orElseThrow());
        timers.show(new AbilityCooldowns(List.of()));
        dropCache();
        assertEquals(new ItemBar(1, SlotText.GREEN), slots.bar(staff).orElseThrow());
        assertEquals(List.of(new TooltipLine("Wave: ready", TooltipLine.GREEN)),
                harness.services().tooltips().lines(staff));
        now = 11500;
        harness.ticks(2);
        dropCache();
        assertTrue(values.get(CooldownSlots.READY).isEmpty());
        assertTrue(slots.bar(staff).isEmpty());
        assertTrue(harness.errors().isEmpty());
    }

    @Test
    void barMovesEveryFrameAndTextFollowsWithoutWaitingForTheCache() {
        var slots = harness.services().slotOverlays();
        assertEquals("10s", slots.decoration(staff, Optional.empty()).orElseThrow().text().orElseThrow());
        // No tick between these frames.
        for (long frame : new long[] {16, 33, 50}) {
            now = frame;
            assertEquals(frame / 10_000f, slots.movingBar(staff).orElseThrow().fill());
        }
        now = 1000;
        harness.ticks(2);
        assertEquals("9s", slots.decoration(staff, Optional.empty()).orElseThrow().text().orElseThrow());
        // A new cast shows in the next frame.
        now = 1010;
        timers.show(new AbilityCooldowns(List.of(new Entry("Wave", "STAFF", 1010, 31010))));
        assertEquals("30s", slots.decoration(staff, Optional.empty()).orElseThrow().text().orElseThrow());
        assertEquals(0, slots.bar(staff).orElseThrow().fill());
    }

    @Test
    void nothingRecoveringAsksNothingPerFrame() {
        var slots = harness.services().slotOverlays();
        assertTrue(slots.hasMovingBars());
        now = 10_000;
        harness.ticks(2);
        assertEquals(new ItemBar(1, SlotText.GREEN), slots.movingBar(staff).orElseThrow());
        now = 11_500;
        harness.ticks(2);
        assertTrue(!slots.hasMovingBars());
        now = 20_000;
        timers.show(new AbilityCooldowns(List.of(new Entry("Swing", "STAFF", 20_000, 20_500))));
        assertTrue(!slots.hasMovingBars(), "below min_seconds");
        timers.show(new AbilityCooldowns(List.of(new Entry("Wave", "STAFF", 20_000, 25_000))));
        assertTrue(slots.hasMovingBars());
        harness.kernel().settings().set(CooldownSlots.BAR, false);
        assertTrue(!slots.hasMovingBars());
        harness.kernel().settings().reset(CooldownSlots.BAR);
        assertTrue(slots.hasMovingBars());
        timers.show(null);
        assertTrue(!slots.hasMovingBars());
        assertTrue(harness.errors().isEmpty());
    }

    @Test
    void independentSwitchesAndBadColors() {
        var settings = harness.kernel().settings();
        var slots = harness.services().slotOverlays();
        var tips = harness.services().tooltips();
        settings.set(CooldownSlots.COLOR_COOLING, "no color");
        assertEquals(SlotText.GOLD, slots.bar(staff).orElseThrow().rgb());
        // The settings screen takes eight digits too, so the bar uses that color; it is always solid.
        settings.set(CooldownSlots.COLOR_COOLING, "80FF0000");
        dropCache();
        assertEquals(0xFF0000, slots.bar(staff).orElseThrow().rgb());
        settings.set(CooldownSlots.BAR, false);
        dropCache();
        assertTrue(slots.bar(staff).isEmpty());
        assertTrue(slots.decoration(staff, Optional.empty()).isPresent());
        assertEquals(1, tips.lines(staff).size());
        settings.reset(CooldownSlots.BAR);
        settings.set(CooldownSlots.TEXT, false);
        dropCache();
        assertTrue(slots.bar(staff).isPresent());
        assertTrue(slots.decoration(staff, Optional.empty()).isEmpty());
        assertEquals(1, tips.lines(staff).size());
        settings.reset(CooldownSlots.TEXT);
        settings.set(CooldownSlots.TOOLTIP, false);
        dropCache();
        assertTrue(slots.bar(staff).isPresent());
        assertTrue(slots.decoration(staff, Optional.empty()).isPresent());
        assertTrue(tips.lines(staff).isEmpty());
    }

    @Test
    void unheldExpirySurvivesAnEmptySnapshotButNotAStoppedTracker() {
        now = 10000;
        timers.show(new AbilityCooldowns(List.of()));
        var values = harness.session().values();
        values.publish(SkyblockValues.HELD_ITEM).set(staff);
        assertEquals(true, values.get(CooldownSlots.READY).orElseThrow());
        timers.show(null);
        assertTrue(values.get(CooldownSlots.READY).isEmpty());
        assertTrue(harness.services().tooltips().lines(staff).isEmpty());
    }

    @Test
    void correctionChangesTheDeadlineAndFlashCanBeDisabled() {
        var values = harness.session().values();
        values.publish(SkyblockValues.HELD_ITEM).set(staff);
        now = 1250;
        timers.show(new AbilityCooldowns(List.of(new Entry("Wave", "STAFF", 0, 4000))));
        assertEquals(2.8, values.get(CooldownSlots.LEFT).orElseThrow());
        harness.kernel().settings().set(CooldownSlots.READY_FLASH, false);
        now = 4000;
        timers.show(new AbilityCooldowns(List.of()));
        assertTrue(values.get(CooldownSlots.READY).isEmpty());
        assertTrue(harness.services().slotOverlays().bar(staff).isEmpty());
    }

    @Test
    void disablingFeatureReleasesProvidersAndValues() {
        var values = harness.session().values();
        values.publish(SkyblockValues.HELD_ITEM).set(staff);
        harness.kernel().settings().set(Setting.toggle("items.cooldown_slots.enabled", true), false);
        harness.kernel().features().refresh();
        dropCache();
        var slots = harness.services().slotOverlays();
        assertTrue(slots.bar(staff).isEmpty());
        assertTrue(!slots.hasMovingBars());
        assertTrue(slots.decoration(staff, Optional.empty()).isEmpty());
        assertTrue(harness.services().tooltips().lines(staff).isEmpty());
        assertTrue(values.get(CooldownSlots.HELD).isEmpty());
        assertTrue(harness.errors().isEmpty());
    }
}
