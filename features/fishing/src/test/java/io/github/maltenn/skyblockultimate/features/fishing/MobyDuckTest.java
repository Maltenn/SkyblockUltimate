package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.MobyDuck.*;
import static io.github.maltenn.skyblockultimate.features.fishing.MobyProgress.*;
import static io.github.maltenn.skyblockultimate.features.fishing.MobyProgressTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class MobyDuckTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem duck = item(ID, 540000L);
    private final SkyblockItem edition = item(EVOLVED, null);

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("fishing.moby_duck"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("fishing.moby_duck_evolved"), events::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void surfacesAndToggles() {
        var slots = game.services().slotOverlays();
        var tips = game.services().tooltips();
        var settings = game.kernel().settings();
        var expected = Optional.of(SlotDecoration.text("50%", TooltipLine.AQUA));
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(duck), SlotSurface.INVENTORY));
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(duck), SlotSurface.HOTBAR));
        assertTrue(slots.playerSlotDecoration(3, Optional.of(duck), SlotSurface.MENU).isEmpty());
        assertEquals(expected, slots.decoration(duck, Optional.empty()));
        assertEquals(new ItemBar(.5f, TooltipLine.AQUA), slots.bar(duck).orElseThrow());
        assertEquals(List.of(new TooltipLine("Evolves after 150h 0m more held · 50.0%", TooltipLine.AQUA)),
                tips.lines(duck));
        settings.set(SLOT, false);
        assertTrue(slots.playerSlotDecoration(3, Optional.of(duck), SlotSurface.HOTBAR).isEmpty());
        assertTrue(slots.decoration(duck, Optional.empty()).isEmpty());
        assertTrue(slots.bar(duck).isPresent());
        settings.set(BAR, false);
        assertTrue(slots.bar(duck).isEmpty());
        assertFalse(tips.lines(duck).isEmpty());
        settings.set(TOOLTIP, false);
        assertTrue(tips.lines(duck).isEmpty());
        settings.set(SLOT, true);
        settings.set(BAR, true);
        assertEquals(expected, slots.decoration(duck, Optional.empty()));
        assertTrue(slots.bar(duck).isPresent());
    }

    @Test
    void readyAndOtherItems() {
        var slots = game.services().slotOverlays();
        var ready = item(ID, SPAN);
        assertEquals(Optional.of(SlotDecoration.text("MAX", TooltipLine.GREEN)), slots.decoration(ready, Optional.empty()));
        assertEquals(new ItemBar(1, TooltipLine.GREEN), slots.bar(ready).orElseThrow());
        assertEquals(List.of(new TooltipLine("Ready to evolve", TooltipLine.GREEN)), game.services().tooltips().lines(ready));
        for (var other : List.of(edition, item("OTHER", SPAN))) {
            assertTrue(slots.playerSlotDecoration(0, Optional.of(other), SlotSurface.HOTBAR).isEmpty());
            assertTrue(slots.decoration(other, Optional.empty()).isEmpty());
            assertTrue(slots.bar(other).isEmpty());
            assertTrue(game.services().tooltips().lines(other).isEmpty());
        }
    }

    private void carry(SkyblockItem... items) {
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        for (int i = 0; i < items.length; i++) slots.put(i, items[i]);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    @Test
    void bestAndEvolution() {
        carry(item(ID, null), duck);
        assertEquals(2L, values.get(DUCKS).orElseThrow());
        assertEquals(50.0, values.get(PERCENT).orElseThrow());
        assertEquals(540000L, values.get(SECONDS_LEFT).orElseThrow());
        carry(item(ID, SPAN - 60));
        carry(edition);
        carry(edition);
        assertEquals(0L, values.get(DUCKS).orElseThrow());
        assertTrue(values.get(PERCENT).isEmpty());
        assertTrue(values.get(SECONDS_LEFT).isEmpty());
        assertEquals(List.of(Map.of("held", SPAN - 60)), events);
        assertEquals(List.of("title Moby-Duck evolved", "sound LEVEL_UP"), game.alerts());
    }

    @Test
    void purchaseAndSilentEvolution() {
        carry(item(ID, SPAN / 10));
        carry(edition);
        carry(item(ID, SPAN));
        carry(item(ID, SPAN), edition);
        carry(edition);
        assertTrue(events.isEmpty());
        game.kernel().settings().set(EVOLVED_ALERT, false);
        carry(item(ID, SPAN - 600));
        carry(edition);
        assertEquals(List.of(Map.of("held", SPAN - 600)), events);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void profileForgetsSnapshot() {
        carry(item(ID, SPAN));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertTrue(values.get(DUCKS).isEmpty());
        assertTrue(values.get(PERCENT).isEmpty());
        assertTrue(values.get(SECONDS_LEFT).isEmpty());
        carry(edition);
        assertTrue(events.isEmpty());
    }
}
