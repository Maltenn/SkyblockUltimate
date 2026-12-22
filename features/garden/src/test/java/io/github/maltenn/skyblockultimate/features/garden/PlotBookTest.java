package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.PlotBook.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlotBookTest {
    record Capture(Facts.MenuOpened open, Facts.MenuContents contents) {
        List<MenuItem> items() {
            return contents.items().stream().map(item -> new MenuItem(item.slot(), item.itemId(),
                    Optional.ofNullable(item.skyblockId()), item.count(), CleanText.clean(item.name().plain()).strip(),
                    item.lore().stream().map(line -> CleanText.clean(line.plain())).toList())).toList();
        }
    }

    static Capture capture() {
        var recording = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        Facts.MenuOpened menu = null;
        for (var timed : recording.facts()) {
            if (timed.fact() instanceof Facts.MenuOpened open) menu = open;
            if (menu != null && menu.title().plain().equals("Configure Plots")
                    && timed.fact() instanceof Facts.MenuContents contents
                    && contents.items().stream().anyMatch(i -> i.name().plain().contains("CLEARED"))) {
                return new Capture(menu, contents);
            }
        }
        throw new AssertionError("Missing Configure Plots");
    }

    private static void check(PlotBook book) {
        var grid = new PlotGrid();
        var five = book.info(grid.cell("5").orElseThrow());
        assertEquals("CLEARED", five.name());
        assertEquals("5", five.number());
        for (String n : List.of("21", "22", "17", "23", "24")) {
            assertEquals(State.LOCKED, book.info(grid.cell(n).orElseThrow()).state());
        }
        assertEquals(State.GREENHOUSE, book.info(grid.cell("1").orElseThrow()).state());
        assertEquals("FullInfinite1", book.info(grid.cell("13").orElseThrow()).preset().orElseThrow());
        assertEquals("Potato Farm", book.info(grid.cell("11").orElseThrow()).preset().orElseThrow());
        assertEquals(19, book.open());
        assertEquals("minecraft:emerald", five.icon().orElseThrow());
        assertEquals("minecraft:potato", book.info(grid.cell("11").orElseThrow()).icon().orElseThrow());
        assertTrue(book.info(grid.cell("15").orElseThrow()).icon().isEmpty()); // the game's own pane
        assertTrue(book.info(grid.cell("21").orElseThrow()).icon().isEmpty()); // locked
        assertEquals(24, book.plots().byCell().size());
    }

    @Test
    void recordedPlotsSurviveReload() {
        var items = capture().items();
        var lines = items.stream().flatMap(item -> item.lore().stream()).map(String::strip).toList();
        for (var pattern : List.of(PRESET, COST, GREENHOUSE)) {
            for (String example : pattern.examples()) {
                assertTrue(lines.contains(example), example);
                assertTrue(pattern.compiled().matcher(example).matches());
            }
        }
        var book = new PlotBook();
        assertEquals(-1, book.open());
        assertFalse(book.readMenu("Other", items));
        assertTrue(book.readMenu("Configure Plots", items));
        assertFalse(book.readMenu("Configure Plots", items));
        check(book);
        var labels = new HashMap<String, String>();
        book.save(labels::put, labels::remove);
        assertEquals("greenhouse", labels.get("state_1"));
        var restored = new PlotBook();
        restored.load(key -> Optional.ofNullable(labels.get(key)));
        check(restored);
    }

    @Test
    void invalidLabelsAndSidebarLearning() {
        var book = new PlotBook();
        var bad = Map.of("name_2", " ", "preset_2", "\n", "state_2", "sold");
        book.load(key -> Optional.ofNullable(bad.get(key)));
        book.learnHere("Beans", -49, 0);
        assertEquals(new PlotInfo("2", "2", Optional.empty(), State.UNKNOWN), book.at(-96, 0).orElseThrow().info());
        assertEquals(-1, book.open());
        book.learnHere("Beans", -96, 0);
        assertEquals("Beans", book.at(-146, 0).orElseThrow().across().orElseThrow());
        book.learnHere("11", -96, 0);
        assertEquals("11", book.at(-96, 0).orElseThrow().info().number());
    }

    @Test
    void nearestBorder() {
        var book = new PlotBook();
        assertEquals(48, book.at(-192, 0).orElseThrow().edge());
        var east = book.at(-149, 0).orElseThrow();
        assertEquals(5, east.edge());
        assertEquals(Side.EAST, east.side());
        assertEquals("2", east.across().orElseThrow());
        assertEquals(Side.SOUTH, book.at(-149, 47).orElseThrow().side());
        assertTrue(book.at(-240, 0).orElseThrow().across().isEmpty());
        assertEquals("Barn", book.at(-49, 0).orElseThrow().across().orElseThrow());
        assertTrue(book.at(0, 0).isEmpty());
        assertTrue(book.at(241, 0).isEmpty());
    }
}
