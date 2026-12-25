package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.JunkBookRulesTest.book;
import static io.github.maltenn.skyblockultimate.features.fishing.JunkBooks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class JunkBooksTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem listed = book(1, "\"corruption\":1", "Corruption I", "", "COMMON");
    private final SkyblockItem cheap = book(1, "\"frail\":6", "Frail VI");
    private final SkyblockItem valuable = book(1, "\"ultimate_wise\":5");

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("fishing.junk_books"))).toList());
        game = ReplayHarness.withServices(folder, () -> now, only);
        settings = game.kernel().settings();
        settings.set(MAX_VALUE, 20_000L);
        game.prices().bazaar("ENCHANTMENT_FRAIL_6", 4000, 3200)
                .bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 30000, 25000);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("fishing.junk_book_added"), events::add);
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
    void slotSurfaces() {
        var slots = game.services().slotOverlays();
        var expected = Optional.of(new SlotDecoration(Optional.of("I"), 0x55FFFF, OptionalInt.of(0x60F7768E)));
        var item = Optional.of(listed);
        assertEquals(expected, slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY));
        assertEquals(expected, slots.decoration(listed, Optional.empty()));
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.HOTBAR).isEmpty());
        settings.set(HOTBAR, true);
        assertEquals(expected, slots.playerSlotDecoration(3, item, SlotSurface.HOTBAR));
        settings.set(INVENTORY, false);
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isEmpty());
        settings.set(LEVEL, false);
        assertEquals(Optional.of(SlotDecoration.highlight(0x60F7768E)), slots.decoration(listed, Optional.empty()));
        settings.set(MENUS, false);
        assertTrue(slots.decoration(listed, Optional.empty()).isEmpty());
    }

    @Test
    void invalidatesHitsAndMisses() {
        var slots = game.services().slotOverlays();
        assertTrue(slots.decoration(listed, Optional.empty()).isPresent());
        settings.set(NAMES, "");
        assertTrue(slots.decoration(listed, Optional.empty()).isEmpty());
        settings.set(NAMES, "Corruption");
        assertTrue(slots.decoration(listed, Optional.empty()).isPresent());
        settings.set(KEEP, "Corruption 1");
        assertTrue(slots.decoration(listed, Optional.empty()).isEmpty());
        settings.set(KEEP, "");
        assertTrue(slots.decoration(cheap, Optional.empty()).isPresent());
        settings.set(MAX_VALUE, 3200L);
        assertTrue(slots.decoration(cheap, Optional.empty()).isEmpty());
        assertTrue(slots.decoration(valuable, Optional.empty()).isEmpty());
        var stone = ItemReader.read(ItemReader.parseJson("{\"id\":\"STONE\"}"), "Stone", List.of(), 1).orElseThrow();
        assertTrue(slots.decoration(stone, Optional.empty()).isEmpty());
        ItemLocks.toggle(settings, listed);
        assertTrue(slots.decoration(listed, Optional.empty()).isEmpty());
        assertTrue(game.services().tooltips().lines(listed).isEmpty());
    }

    @Test
    void explainsMarks() {
        var tips = game.services().tooltips();
        assertEquals(List.of(new TooltipLine("Junk · in your list", TooltipLine.RED)), tips.lines(listed));
        assertEquals(List.of(new TooltipLine("Junk · 3.2k each (under 20k)", TooltipLine.RED)), tips.lines(cheap));
        settings.set(NAMES, "Frail, Corruption");
        assertEquals(List.of(new TooltipLine("Junk · in your list · 3.2k each", TooltipLine.RED)), tips.lines(cheap));
        assertEquals(List.of(new TooltipLine("Junk · in your list · 2 enchants", TooltipLine.RED)),
                tips.lines(book(1, "\"frail\":6,\"corruption\":1")));
        assertTrue(tips.lines(valuable).isEmpty());
        settings.set(TOOLTIP, false);
        assertTrue(tips.lines(cheap).isEmpty());
    }

    @Test
    void totalsAndArrival() {
        var values = game.session().values();
        game.prices().bazaar("ENCHANTMENT_CORRUPTION_1", 5000, 3100);
        var three = book(3, "\"corruption\":1");
        carry(three, valuable);
        assertEquals(3L, values.get(COUNT).orElseThrow());
        assertEquals(9300L, values.get(VALUE).orElseThrow());
        assertTrue(events.isEmpty());
        carry(three, valuable, listed);
        assertEquals(List.of(Map.of("name", "Corruption I", "count", 1L, "coins", 3100L)), events);
        carry();
        assertEquals(0L, values.get(COUNT).orElseThrow());
        assertTrue(values.get(VALUE).isEmpty());
    }

    @Test
    void resetsAndReclassification() {
        carry(cheap, valuable);
        settings.set(NAMES, "Ultimate Wise, Corruption");
        carry(cheap, valuable);
        assertTrue(events.isEmpty());
        carry(cheap, valuable, listed);
        assertEquals(List.of(Map.of("name", "Corruption I", "count", 1L)), events);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        carry(cheap, valuable, listed, listed);
        assertEquals(1, events.size());
    }

    @Test
    void mixedArrivalUsesEachBooksPrice() {
        game.prices().bazaar("ENCHANTMENT_CORRUPTION_1", 5000, 3100);
        carry();
        carry(cheap, listed);
        assertEquals(List.of(Map.of("name", "Frail VI", "count", 2L, "coins", 6300L)), events);
    }

    @Test
    void newPricesReachStacksAlreadyRead() {
        var slots = game.services().slotOverlays();
        var tips = game.services().tooltips();
        Optional<SkyblockItem> item = Optional.of(cheap);
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isPresent());
        assertEquals(List.of(new TooltipLine("Junk · 3.2k each (under 20k)", TooltipLine.RED)), tips.lines(cheap));
        game.prices().bazaar("ENCHANTMENT_FRAIL_6", 5000, 4500);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(List.of(new TooltipLine("Junk · 4.5k each (under 20k)", TooltipLine.RED)), tips.lines(cheap));
        game.prices().bazaar("ENCHANTMENT_FRAIL_6", 50000, 45000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isEmpty());
        assertTrue(tips.lines(cheap).isEmpty());
    }

    @Test
    void settingsAndLocksReachStacksAlreadyRead() {
        var slots = game.services().slotOverlays();
        Optional<SkyblockItem> item = Optional.of(cheap);
        carry(cheap, listed);
        assertEquals(2L, game.session().values().get(COUNT).orElseThrow());
        settings.set(KEEP, "Frail");
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isEmpty());
        assertEquals(1L, game.session().values().get(COUNT).orElseThrow());
        settings.set(KEEP, "");
        ItemLocks.toggle(settings, cheap);
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isEmpty());
        settings.set(ItemLocks.LOCKED, "");
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isPresent());
        carry(cheap);
        assertTrue(events.isEmpty());
    }

    @Test
    void priceChangeAloneIsNotAnArrival() {
        carry(valuable);
        game.prices().bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 30000, 15000);
        carry(valuable);
        assertEquals(1L, game.session().values().get(COUNT).orElseThrow());
        assertTrue(events.isEmpty());
    }

    @Test
    void marksOnlyAroundFishingWhenAsked() {
        var slots = game.services().slotOverlays();
        var item = Optional.of(listed);
        settings.set(FISHING, true);
        assertTrue(slots.decoration(listed, Optional.empty()).isEmpty());
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isEmpty());
        assertTrue(game.services().tooltips().lines(listed).isEmpty());
        carry(listed);
        assertEquals(1L, game.session().values().get(COUNT).orElseThrow());
        var bobber = game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.BOBBER_TENTHS);
        bobber.set(10L);
        assertTrue(slots.decoration(listed, Optional.empty()).isPresent());
        assertTrue(slots.playerSlotDecoration(3, item, SlotSurface.INVENTORY).isPresent());
        bobber.clear();
        assertTrue(slots.decoration(listed, Optional.empty()).isPresent());
        now = Instant.EPOCH.plusSeconds(301);
        game.ticks(20);
        assertTrue(slots.decoration(listed, Optional.empty()).isEmpty());
    }
}
