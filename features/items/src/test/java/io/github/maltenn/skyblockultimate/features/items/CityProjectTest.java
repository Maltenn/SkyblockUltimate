package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CityProjectTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private long now = 100000;
    private static final SlotItem MARKER = slot(4, "Mayor", "§8City Project");
    private static final SlotItem OPEN = slot(11, "Contribute this component!", "Cost:", " Coal x10",
            "5,000 Bits", "", "§eClick to contribute!");

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().name("COAL", "Coal").bazaar("COAL", 6, 4);
        warp("hub", 1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String mode, int profile) {
        game.warp("mini" + profile, mode, profile == 1 ? "Apple" : "Pear",
                "00000000-0000-0000-0000-00000000000" + profile);
        game.ticks(2);
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:coal", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String draw() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        assertTrue(panels.naturalWidth() <= 120, "" + panels.naturalWidth());
        var canvas = new TextCanvas(120, 200);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void stock() {
        open("Mining Sack", slot(11, "Coal", "Stored: 3/20.1k"), slot(12, "Iron", "Stored: 0/20.1k"));
        var coal = ItemReader.read(ItemReader.parseJson("{\"id\":\"COAL\"}"), "Coal", List.of(), 4).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(1, coal)));
    }

    private Optional<Long> seconds() { return game.session().values().get(CityProject.SECONDS); }
    private Optional<Long> missing() { return game.session().values().get(CityProject.MISSING); }
    private long lines() { return game.said().stream().filter(s -> s.contains("City Project ready")).count(); }
    private void pass(int seconds) {
        now += seconds * 1000L;
        game.ticks(21);
    }

    @Test void patternsAndRounding() {
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        for (var e : catalog.entries()) {
            if (e.declared().equals(CityProjectPatterns.COST)) assertEquals(Confidence.UNVERIFIED, e.confidence());
            if (e.declared().equals(CityProjectPatterns.AGAIN)) assertEquals(Confidence.OBSERVED, e.confidence());
        }
        assertEquals(5, CityProjectReading.delay("Very Soon!"));
        assertEquals(60, CityProjectReading.delay("0m"));
        assertEquals(180, CityProjectReading.delay("2m"));
        assertEquals(3600, CityProjectReading.delay("59m"));
        assertEquals(5400, CityProjectReading.delay("1h 30m"));
        assertEquals(97200, CityProjectReading.delay("1d 3h"));
        assertEquals(0, CityProjectReading.delay("invalid"));
    }

    @Test void combinedStockPriceMarkAndLocalClick() {
        stock();
        open("Town", MARKER, OPEN, slot(12, "Contribute this component!", "Donation Cost: 2 Coal"));
        assertEquals(Optional.of(5L), missing());
        String text = draw();
        assertTrue(text.contains("30"), text);
        assertFalse(text.contains("Bits"));
        assertTrue(game.services().slotOverlays().menuSlotDecoration(menu().item(11).orElseThrow(), menu()).isPresent());
        assertTrue(game.services().slotOverlays().menuSlotDecoration(menu().item(12).orElseThrow(), menu()).isEmpty());
        var settings = game.kernel().settings();
        settings.set(CityProject.PRICE, "order");
        assertTrue(draw().contains("20"));
        assertEquals("", settings.get(ShoppingList.ITEMS));
        var action = java.util.stream.IntStream.range(0, 200).mapToObj(y -> game.services().menuPanels().partAt(20, y))
                .flatMap(Optional::stream).flatMap(p -> p.local().stream()).findFirst().orElseThrow();
        action.run();
        action.run();
        assertEquals("COAL:12", settings.get(ShoppingList.ITEMS));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(missing().isEmpty());
    }

    @Test void stockAndPriceAreNeverFabricated() {
        open("Town", MARKER, OPEN);
        assertTrue(draw().contains("Open your sacks"));
        assertTrue(missing().isEmpty());
        stock();
        game.kernel().settings().set(CityProject.PRICE, "bin");
        open("Town", MARKER, OPEN);
        assertTrue(draw().contains("Price unknown"));
        assertEquals(Optional.of(3L), missing());
        pass(86401);
        assertTrue(draw().contains("Open your sacks"));
        assertTrue(missing().isEmpty());
    }

    @Test void readyIsQuietAndClosedOrUnrelatedMenusClearEverything() {
        stock();
        open("Town", MARKER, slot(10, "Contribute this component!", "Costs", "Coal x7", "Click to contribute!"));
        assertTrue(draw().contains("1 material ready"));
        assertEquals(Optional.of(0L), missing());
        for (String status : List.of("released", "being built")) {
            open("Town", slot(4, "Mayor", "City Project", "Project is " + status + "!"), OPEN);
            assertTrue(missing().isEmpty());
            assertFalse(draw().contains("City Project"));
        }
        open("Town", slot(4, "Mayor", "Other", "City Project"), OPEN);
        assertTrue(missing().isEmpty());
        open("Town", MARKER);
        assertFalse(draw().contains("City Project"));
        pass(200);
        assertEquals(0, lines());
    }

    private void soon() {
        open("Town", MARKER, slot(10, "Done", "§7Contribute again: §e1d 3h"),
                slot(11, "Done", "Contribute again: Soon!"));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test void warpAndDeferredOnce() {
        soon();
        assertEquals(Optional.of(5L), seconds());
        warp("dungeon", 1);
        pass(6);
        assertEquals(0, lines());
        warp("kuudra", 1);
        pass(1);
        assertEquals(0, lines());
        warp("hub", 1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        pass(1);
        assertEquals(0, lines());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        pass(1);
        assertEquals(1, lines());
        warp("hub", 1);
        pass(60);
        assertEquals(1, lines());
    }

    @Test void profileAndRestart() {
        soon();
        warp("hub", 2);
        assertTrue(seconds().isEmpty());
        pass(1);
        warp("hub", 1);
        assertEquals(Optional.of(4L), seconds());
        game.services().trackers().flush();
        start();
        assertEquals(Optional.of(4L), seconds());
        pass(5);
        assertEquals(1, lines());
    }

    @Test void pastOrDamagedSaveAndFirstReadyMenuAreQuiet() {
        var tracker = game.services().trackers().tracker(Id.of("items.city_project"));
        for (String value : List.of("broken", "1", Long.toString(Long.MAX_VALUE))) {
            tracker.setLabel("due", value);
            warp("hub", 1);
            assertTrue(seconds().isEmpty());
        }
        open("Town", MARKER, OPEN);
        pass(60);
        assertEquals(0, lines());
    }

    @Test void guideRequiresProjectLoreAndACostBlock() {
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        var guide = new io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide(catalog, List.of());
        var cost = CityProjectPatterns.COST.key();
        guide.accept(new Facts.MenuContents(1, List.of(OPEN)), ignored -> {});
        assertFalse(guide.seen().contains(cost));
        guide.accept(new Facts.MenuContents(1, List.of(MARKER, slot(11, "Contribute this component!",
                "Coal x10"))), ignored -> {});
        assertFalse(guide.seen().contains(cost));
        guide.accept(new Facts.MenuContents(1, List.of(MARKER, OPEN)), ignored -> {});
        assertTrue(guide.seen().contains(cost));
        assertTrue(guide.seen().contains(CityProjectPatterns.BITS.key()));
    }

    @Test void roundedSacksAndLargeQuantities() {
        stock();
        open("Mining Sack", slot(11, "Coal", "Stored: 1.1k/25k"));
        assertFalse(game.session().values().get(SackStock.STOCK).orElseThrow().forItem("COAL").orElseThrow().exact());
        open("Town", MARKER, slot(11, "Contribute this component!", "Cost", "Coal x2,500", "1.5k Bits"),
                slot(12, "Contribute this component!", "Costs:", "1.5k Coal"));
        assertEquals(Map.of("Coal", 4000L), CityProjectReading.read(menu()).costs());
        assertTrue(missing().isEmpty());
        assertTrue(draw().contains("Open your sacks"));
    }

    @Test void duplicateCountdownDoesNotDriftAndMutedDeadlineIsConsumed() {
        soon();
        pass(2);
        soon();
        assertEquals(Optional.of(3L), seconds());
        game.kernel().settings().set(CityProject.REMINDER, false);
        pass(4);
        game.kernel().settings().set(CityProject.REMINDER, true);
        warp("hub", 1);
        pass(60);
        assertEquals(0, lines());
    }

    @Test void staleClickCannotChangeAnotherProfile() {
        stock();
        open("Town", MARKER, OPEN);
        draw();
        var action = java.util.stream.IntStream.range(0, 200).mapToObj(y -> game.services().menuPanels().partAt(20, y))
                .flatMap(Optional::stream).flatMap(p -> p.local().stream()).findFirst().orElseThrow();
        warp("hub", 2);
        action.run();
        assertEquals("", game.kernel().settings().get(ShoppingList.ITEMS));
    }

    @Test void completionCancelsPending() {
        soon();
        open("Town", MARKER, slot(11, "Contribute this component!", "Cost: 10 Coal",
                "Contribute again: Soon!", "Project is released!"));
        pass(6);
        assertTrue(seconds().isEmpty());
        assertEquals(0, lines());
    }

    private Optional<Runnable> button() {
        draw();
        return java.util.stream.IntStream.range(0, 200).mapToObj(y -> game.services().menuPanels().partAt(20, y))
                .flatMap(Optional::stream).flatMap(p -> p.local().stream()).findFirst();
    }

    private static SlotItem cooling(int slot, String time) {
        return slot(slot, "Done", "Contribute again: " + time);
    }

    @Test void aMaterialWithAColonInItsIdIsAddedOnce() {
        game.prices().name("INK_SACK:4", "Lapis Lazuli").bazaar("INK_SACK:4", 6, 4);
        stock();
        open("Mining Sack", slot(11, "Lapis Lazuli", "Stored: 0/20.1k"));
        open("Town", MARKER, slot(11, "Contribute this component!", "Cost:", "Lapis Lazuli x10"));
        button().orElseThrow().run();
        assertEquals("INK_SACK%3A4:10", game.kernel().settings().get(ShoppingList.ITEMS));
        assertTrue(button().isEmpty(), "the goal is on the list, so there is nothing to add");
    }

    @Test void contributingRightAfterTheReminderStartsTheNextDay() {
        open("Town", MARKER, cooling(11, "23h 59m"));
        game.accept(new Facts.MenuClosed(1));
        pass(86340);
        assertEquals(1, lines());
        pass(20);
        open("Town", MARKER, cooling(11, "23h 59m"));
        assertEquals(Optional.of(86340L), seconds());
        game.accept(new Facts.MenuClosed(1));
        pass(86340);
        assertEquals(2, lines());
    }

    @Test void contributingBeforeAHeldBackReminderDoesNotSayReady() {
        open("Town", MARKER, cooling(11, "23h 59m"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        pass(86345);
        open("Town", MARKER, cooling(11, "23h 59m"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        pass(1);
        assertEquals(0, lines());
        assertEquals(Optional.of(86339L), seconds());
    }

    @Test void theLastMinuteOnScreenIsOneReminder() {
        open("Town", MARKER, cooling(11, "0m"));
        pass(61);
        open("Town", MARKER, cooling(11, "0m"), slot(12, "Repainted"));
        pass(61);
        assertEquals(1, lines());
    }

    /** The inventory is not read again before the menu closes, so what was just handed in is still counted. */
    @Test void handedInMaterialsAreNotCountedForTheNextComponent() {
        stock();
        var second = slot(12, "Contribute this component!", "Cost: 7 Coal");
        open("Town", MARKER, slot(11, "Contribute this component!", "Cost: 7 Coal"), second);
        assertEquals(Optional.of(7L), missing());
        open("Town", MARKER, cooling(11, "23h 59m"), second);
        assertTrue(missing().isEmpty(), "" + missing());
        assertTrue(draw().contains("Need up to 7"), draw());
        game.accept(new Facts.MenuClosed(1));
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        open("Town", MARKER, cooling(11, "23h 58m"), second);
        assertEquals(Optional.of(4L), missing());
        open("Village", MARKER, OPEN);
        assertEquals(Optional.of(7L), missing(), "another project is not a contribution");
    }
}
