package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.ChargeBottle.*;
import static io.github.maltenn.skyblockultimate.features.fishing.BottleCharge.*;
import static io.github.maltenn.skyblockultimate.features.fishing.BottleChargeTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ChargeBottleTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final List<Map<String, Object>> reminders = new ArrayList<>();
    private final SkyblockItem empty = item(THUNDER_EMPTY, "u1", null, "Charge: 18,500/50,000");
    private final SkyblockItem charged = item(THUNDER, "u1", null);
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("fishing.charge_bottle"))).toList());
        game = ReplayHarness.withServices(folder, () -> now, only);
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("fishing.bottle_charged"), events::add);
        game.services().triggers().listen(Id.of("fishing.bottle_full_reminder"), reminders::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void carry(SkyblockItem... items) {
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        for (int i = 0; i < items.length; i++) slots.put(i, items[i]);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    @Test
    void surfacesAndToggles() {
        var slots = game.services().slotOverlays();
        var tips = game.services().tooltips();
        var settings = game.kernel().settings();
        var expected = Optional.of(SlotDecoration.text("37%", TooltipLine.AQUA));
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(empty), SlotSurface.INVENTORY));
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(empty), SlotSurface.HOTBAR));
        assertTrue(slots.playerSlotDecoration(3, Optional.of(empty), SlotSurface.MENU).isEmpty());
        assertEquals(expected, slots.decoration(empty, Optional.empty()));
        assertEquals(new ItemBar(.37f, TooltipLine.AQUA), slots.bar(empty).orElseThrow());
        assertEquals(List.of(new TooltipLine("Charge 18,500 / 50,000 · 37%", TooltipLine.AQUA)),
                tips.lines(empty));
        settings.set(SLOT, false);
        assertTrue(slots.playerSlotDecoration(3, Optional.of(empty), SlotSurface.HOTBAR).isEmpty());
        assertTrue(slots.decoration(empty, Optional.empty()).isEmpty());
        assertTrue(slots.bar(empty).isPresent());
        settings.set(BAR, false);
        assertTrue(slots.bar(empty).isEmpty());
        assertFalse(tips.lines(empty).isEmpty());
        settings.set(TOOLTIP, false);
        assertTrue(tips.lines(empty).isEmpty());
        settings.set(SLOT, true);
        settings.set(BAR, true);
        assertEquals(expected, slots.decoration(empty, Optional.empty()));
        assertTrue(slots.bar(empty).isPresent());
    }

    @Test
    void fullUnknownAndUnrelated() {
        var slots = game.services().slotOverlays();
        assertEquals(Optional.of(SlotDecoration.text("MAX", TooltipLine.GREEN)), slots.decoration(charged, Optional.empty()));
        assertEquals(new ItemBar(1, TooltipLine.GREEN), slots.bar(charged).orElseThrow());
        var fallback = item(HURRICANE_EMPTY, null, 18500L);
        // Custom data only: thunder_charge against the 5M Hurricane charge (Feesh).
        assertEquals(Optional.of(SlotDecoration.text("0.3%", TooltipLine.AQUA)), slots.decoration(fallback, Optional.empty()));
        assertTrue(slots.bar(fallback).isPresent());
        for (var other : List.of(item("OTHER", null, 10L), item(STORM_EMPTY, null, null))) {
            assertTrue(slots.playerSlotDecoration(0, Optional.of(other), SlotSurface.HOTBAR).isEmpty());
            assertTrue(slots.decoration(other, Optional.empty()).isEmpty());
            assertTrue(slots.bar(other).isEmpty());
            assertTrue(game.services().tooltips().lines(other).isEmpty());
        }
    }

    @Test
    void chargedOnceEvenWhenMoved() {
        carry(empty);
        carry(item("OTHER", null, null), charged);
        carry(charged);
        assertEquals(List.of(Map.of("kind", "thunder")), events);
        assertEquals(List.of("title Thunder Bottle charged", "sound LEVEL_UP"), game.alerts());
    }

    @Test
    void silentChargeWithoutUuid() {
        game.kernel().settings().set(FULL_ALERT, false);
        carry(item(STORM_EMPTY, null, null));
        carry(item(STORM, null, null));
        assertEquals(List.of(Map.of("kind", "storm")), events);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void firstSeenPickupAndUnrelatedReplacement() {
        carry(charged);
        carry(charged, item(THUNDER_EMPTY, "u2", null));
        carry(charged, item(THUNDER_EMPTY, "u2", null), item(THUNDER, "u3", null));
        carry(charged, item(THUNDER, "u3", null), item(THUNDER, "u4", null));
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void profileForgetsSnapshot() {
        carry(empty);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertTrue(values.get(CHARGING).isEmpty());
        assertTrue(values.get(PERCENT).isEmpty());
        carry(charged);
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void reminderUsesClockAndFishingState() {
        game.kernel().settings().set(REMINDER, true);
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        carry(charged);
        game.ticks(200);
        bobber.set(1L);
        carry(charged, item(STORM_EMPTY, null, null));
        game.ticks(200);
        assertTrue(game.alerts().isEmpty());
        carry(charged, item(HURRICANE, null, null));
        game.ticks(200);
        assertEquals(List.of(Map.of("kinds", "thunder,hurricane")), reminders);
        assertEquals(1, game.alerts().size());
        assertTrue(game.alerts().getFirst().contains("Thunder Bottle, Hurricane Bottle full: empty them to keep charging"));
        now = now.plusSeconds(599);
        game.ticks(100);
        bobber.set(2L);
        game.ticks(200);
        assertEquals(1, game.alerts().size());
        now = now.plusSeconds(1);
        game.ticks(200);
        assertEquals(2, game.alerts().size());
        game.kernel().settings().set(REMINDER, false);
        now = now.plusSeconds(600);
        game.ticks(200);
        assertEquals(2, reminders.size());
        bobber.close();
    }

    @Test
    void bestKnownEmptyAndCounts() {
        carry(empty, item(STORM_EMPTY, null, null, "Charge: 1/2"), item(HURRICANE, null, null));
        assertEquals(50.0, values.get(PERCENT).orElseThrow());
        assertEquals("storm", values.get(KIND).orElseThrow());
        assertEquals(1L, values.get(FULL).orElseThrow());
        assertEquals(2L, values.get(CHARGING).orElseThrow());
        // Custom data alone now gives a percent against the 500k Storm charge (Feesh).
        carry(item(STORM_EMPTY, null, 100L));
        assertEquals(0.02, values.get(PERCENT).orElseThrow(), 1e-9);
        assertEquals("storm", values.get(KIND).orElseThrow());
        assertEquals(0L, values.get(FULL).orElseThrow());
        carry();
        assertTrue(values.get(PERCENT).isEmpty());
        assertTrue(values.get(KIND).isEmpty());
        assertTrue(values.get(FULL).isEmpty());
        assertTrue(values.get(CHARGING).isEmpty());
    }
}
