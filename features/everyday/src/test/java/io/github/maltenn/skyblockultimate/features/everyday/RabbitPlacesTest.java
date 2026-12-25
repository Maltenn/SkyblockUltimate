package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitMenuRead.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RabbitPlacesTest {
    private static final Instant HUNT = SkyblockCalendar.startOfDay(400L * 372);

    private static Head missing(String name, String resident, String hotspot, String eggs, long found) {
        return new Head(name, null, false, 0L, new Tie(resident, hotspot, eggs, found, eggs == null ? 0 : 15));
    }

    private static RabbitBook book(Head... heads) {
        var book = new RabbitBook();
        book.read(new RabbitMenuRead(null, List.of(heads), 1, 3), HUNT.toEpochMilli());
        return book;
    }

    @Test
    void theIslandWithTheMostFirst() {
        var book = book(missing("Rochie", "The Farming Islands", null, null, 0),
                missing("Farmer", null, null, "Farming Islands", 3),
                missing("Arnie", null, "The End", null, 0),
                missing("Done", null, null, "Hub", 15),
                new Head("Pearl", null, true, 1L, null));
        var places = RabbitPlaces.of(book, HUNT);
        assertEquals(List.of("The Farming Islands", "The End"), places.stream().map(RabbitPlaces.Place::name).toList());
        assertEquals(List.of("Farmer", "Rochie"), places.getFirst().rabbits());
        assertEquals("1 resident · 3/15 eggs", places.getFirst().details());
        assertEquals(2, book.unread());
        // Fewer eggs to go wins between equals.
        places = RabbitPlaces.of(book(missing("A", null, null, "Hub", 2), missing("B", null, null, "Gold Mine", 14)), HUNT);
        assertEquals("Gold Mine", places.getFirst().name());
    }

    @Test
    void aHotspotIsForItsHuntOnly() {
        var book = book(missing("Arnie", "Hub", "The End", null, 0));
        assertEquals(2, RabbitPlaces.of(book, HUNT).size());
        assertEquals(1, RabbitPlaces.of(book, HUNT.plusSeconds(372 * 1200)).size(), "the next Hunt");
        assertEquals(1, RabbitPlaces.of(book, HUNT.plusSeconds(200 * 1200)).size(), "after the Hunt");
    }

    @Test
    void aFoundRabbitLeavesTheList() {
        var book = book(missing("Rochie", "Hub", null, null, 0));
        book.apply(new RabbitFind("Rochie", io.github.maltenn.skyblockultimate.api.item.Rarity.RARE,
                RabbitFind.Source.OTHER, RabbitFind.Outcome.NEW, 0, 0, HUNT));
        assertTrue(RabbitPlaces.of(book, HUNT).isEmpty());
        assertEquals(book.opened, RabbitBook.decode(book.encode()).opened);
        assertNotNull(RabbitBook.decode("{\"rabbits\":{\"A\":{\"found\":false,\"seenAt\":1}}}").rabbits.get("A"), "an older save");
    }

    @Test
    void besideTheCollectionOnly(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> HUNT, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.accept(new Facts.MenuOpened(1, GameText.of("(1/2) Hoppity's Collection"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:gray_dye", null, 1, GameText.of("Castle"),
                List.of(GameText.of("Hub Resident"), GameText.of(""), GameText.of("You have not found this rabbit yet!"))))));
        String shown = panel(game);
        assertTrue(shown.contains("Missing by island") && shown.contains("Hub") && shown.contains("1 rabbit"), shown);
        assertTrue(shown.contains("1 page not opened yet"), shown);
        game.kernel().settings().set(HoppityCollection.ISLANDS, false);
        assertFalse(panel(game).contains("Missing by island"));
        game.kernel().settings().set(HoppityCollection.ISLANDS, true);
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Chest"), 54));
        game.accept(new Facts.MenuContents(2, List.of()));
        assertFalse(panel(game).contains("Missing by island"));
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.said());
    }

    private static String panel(ReplayHarness game) {
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 200);
        var canvas = new TextCanvas(200, 300);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }
}
