package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuPanelWidthTest {
    private final ClientThread thread = new ClientThread();
    private final MenuPanelRegistry panels = new MenuPanelRegistry(thread, (id, during, e) -> fail(e));
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private final MenuContents contents = new MenuContents(Optional.empty(), List.of());
    private final Id owner = Id.of("items.test");
    private int calls;

    MenuPanelWidthTest() {
        thread.bindToCurrentThread();
    }

    private Size update(float width) {
        return panels.update(contents, Themes.MODERN, layout, width);
    }

    private List<String> paint() {
        RecordingPainter painter = new RecordingPainter();
        panels.drawList().replay(painter);
        return painter.calls;
    }

    @Test void keepsTheValueAndOriginalPartAndCachesByWidth() {
        var row = Ui.row("Long label for a rare item", "12345");
        var tip = new ItemTip("STONE", "Stone", List.of());
        var part = new PanelPart(Optional.of(tip), Optional.empty(), Optional.of(() -> calls++));
        panels.add(owner, menu -> {
            calls++;
            return row;
        }, e -> e == row ? Optional.of(part) : Optional.empty());
        Size natural = panels.update(contents, Themes.MODERN, layout);
        var original = paint();
        assertTrue(natural.width() > 100);
        assertEquals(natural, update(300));
        assertEquals(original, paint());
        assertEquals(100, update(100).width());
        assertEquals(100, update(100).width());
        assertEquals(3, calls);
        // The name keeps its words and the value stands under it, at the right edge.
        assertTrue(paint().get(0).startsWith("text Long label for a 0,0 "), paint().toString());
        assertTrue(paint().get(1).startsWith("text rare item 0,9 "), paint().toString());
        assertTrue(paint().getLast().startsWith("text 12345 65,18 "), paint().toString());
        assertEquals(tip, panels.partAt(99, 4).orElseThrow().tip().orElseThrow());
        assertTrue(panels.partAt(101, 4).isEmpty());
        panels.partAt(5, 4).orElseThrow().local().orElseThrow().run();
        assertEquals(4, calls);
        assertEquals(natural, panels.update(contents, Themes.MODERN, layout));
        assertEquals(original, paint());
    }

    @Test void aValueTooWideOnItsOwnKeepsBothColours() {
        panels.add(owner, menu -> Ui.row("Label", Span.of("12", ThemeTokens.ACCENT),
                Span.of("3456789012345", ThemeTokens.TEXT)));
        update(70);
        assertEquals(List.of("text Label 0,0 " + colour(ThemeTokens.HUD_LABEL),
                "text 12 0,9 " + colour(ThemeTokens.ACCENT),
                "text 3456789… 14,9 " + colour(ThemeTokens.TEXT)), paint());
    }

    private static String colour(ColorRef token) {
        return "#%08X".formatted(Themes.MODERN.color(token));
    }

    private static final String QUIET = " " + colour(ThemeTokens.HUD_LABEL);
    private static final String VALUE = " " + colour(ThemeTokens.TEXT);

    @Test void aShortValueStandsBesideTheLastLineOfALongName() {
        panels.add(owner, menu -> Ui.itemRow("STONE", "Enchanted Sugar Cane", "?"));
        assertEquals(100, update(100).width());
        assertEquals(List.of("item STONE 0,4.50", "text Enchanted 12,0" + QUIET, "text Sugar Cane 12,9" + QUIET,
                "text ? 93,9" + VALUE), paint());
    }

    @Test void aNameAfterPicturesMovesUnderThem() {
        panels.add(owner, menu -> Element.row(3, new Element.ItemIcon("STONE", 40),
                Element.flex(Element.text("Ancient Dragon"))));
        update(100);
        assertTrue(paint().get(0).startsWith("item STONE 0,0"), paint().toString());
        assertTrue(paint().get(1).startsWith("text Ancient Dragon 16,40 "), paint().toString());
    }

    @Test void noWordIsCutWhileThereIsALineLeft() {
        panels.add(owner, menu -> Ui.itemRow("STONE", "Recombobulator 3000", "15.2M"));
        panels.add(owner, menu -> Element.row(4, Element.text("Obsidian"), Element.flex(new Element.Spacer(8, 0)),
                Ui.chip("Best with key", Tone.ACCENT), Element.text("29.2M")));
        panels.add(owner, menu -> Ui.row("Epic", Span.of("+40 Str +35 CD ", ThemeTokens.SUCCESS),
                Span.of("5k roll", ThemeTokens.TEXT)));
        update(100);
        assertTrue(paint().stream().noneMatch(s -> s.contains("…")), paint().toString());
        assertTrue(shows("5k roll") && shows("29.2M") && shows("Recombobulator"), paint().toString());
    }

    @Test void aNumberIsNeverCutForABadgeOrANameBesideIt() {
        panels.add(owner, menu -> Element.row(4, Element.text("Obsidian"), Element.flex(new Element.Spacer(8, 0)),
                Element.row(4, Ui.chip("Best with key", Tone.ACCENT), Element.text("29.2M"))));
        panels.add(owner, menu -> Element.row(3, new Element.ItemIcon("STONE", 40),
                Element.flex(Element.text("Crown of Avarice")), Element.text("1.1M+")));
        update(100);
        assertTrue(shows("29.2M") && shows("1.1M+"), paint().toString());
        assertTrue(paint().stream().noneMatch(s -> s.contains("…")), paint().toString());
    }

    @Test void aSentenceWrapsAndALongValueStaysRight() {
        panels.add(owner, menu -> Ui.hint("Minimums move until the end · each day"));
        panels.add(owner, menu -> Ui.row("Mole", "3,109 Mithril · 6,575 Gem"));
        update(110);
        assertEquals(List.of("text Minimums move 0,0" + QUIET, "text until the end 0,9" + QUIET, "text each day 0,18" + QUIET,
                "text Mole 0,31" + QUIET, "text 3,109 Mithril 19,40" + VALUE, "text 6,575 Gem 47,49" + VALUE), paint());
    }

    @Test void aBadgeMovesUnderItsTitleWhole() {
        panels.add(owner, menu -> Ui.card(Ui.header("Reforge", Ui.chip("Strength", Tone.ACCENT)), Ui.row("Rolls", "9")));
        update(90);
        assertTrue(paint().stream().anyMatch(s -> s.startsWith("text Reforge ")), paint().toString());
        assertTrue(paint().stream().anyMatch(s -> s.startsWith("text Strength ")), paint().toString());
    }

    @Test void aRowBeforeABadgeLeavesItItsPlace() {
        panels.add(owner, menu -> Ui.card(Ui.header("Bait"),
                Element.row(4, Ui.row("Cheese", "Rat"), Ui.chip("In trap", Tone.SUCCESS)),
                Ui.row("Jelly", "Firefly, Dragonfly, Praying Mantis")));
        for (float width : new float[] {Float.POSITIVE_INFINITY, 120}) {
            Size size = update(width);
            var chip = paint().stream().filter(s -> s.startsWith("text In trap ")).findFirst().orElseThrow();
            float x = Float.parseFloat(chip.substring("text In trap ".length(), chip.indexOf(',')));
            assertTrue(x + 7 * 7 <= size.width(), size + " " + paint());
        }
    }

    private MenuPanelRegistry.Room room(float width, float height) {
        return new MenuPanelRegistry.Room() {
            @Override
            public float maxWidth() {
                return width;
            }

            @Override
            public float maxHeight(float naturalWidth) {
                return height;
            }
        };
    }

    private boolean shows(String text) {
        return paint().stream().anyMatch(s -> s.startsWith("text " + text + " "));
    }

    private Element list(String title, int rows) {
        Element[] kids = new Element[rows + 1];
        kids[0] = Ui.header(title);
        for (int i = 0; i < rows; i++) {
            kids[i + 1] = i == rows - 1 ? Ui.row(title + i, "low", Tone.WARNING) : Ui.row(title + i, "1");
        }
        return Ui.card(kids);
    }

    @Test void theTallestCardFoldsAndTheWheelMovesItsRows() {
        Element tall = list("Perk", 20);
        Element small = list("Gem", 2);
        panels.add(owner, menu -> tall);
        panels.add(Id.of("mining.test"), menu -> small);
        float natural = panels.update(contents, Themes.MODERN, layout).height();
        assertEquals(natural, panels.update(contents, Themes.MODERN, layout, room(400, natural)).height());
        Size size = panels.update(contents, Themes.MODERN, layout, room(400, 150));
        assertTrue(size.height() <= 150, size.toString());
        assertTrue(shows("Perk") && shows("Perk0") && shows("Perk19"), paint().toString());
        assertTrue(shows("Gem0") && shows("Gem1"), paint().toString());
        assertTrue(paint().stream().anyMatch(s -> s.contains(" more · scroll ")), paint().toString());
        assertFalse(panels.wheel(10, size.height() - 5, 2), "nothing is hidden in the small card");
        assertTrue(panels.wheel(10, 30, 2));
        size = panels.update(contents, Themes.MODERN, layout, room(400, 150));
        assertTrue(shows("Perk") && !shows("Perk0") && shows("Perk2"), paint().toString());
        for (int i = 0; i < 30; i++) {
            assertTrue(panels.wheel(10, 30, 2));
            size = panels.update(contents, Themes.MODERN, layout, room(400, 150));
            assertTrue(size.height() <= 150, size.toString());
        }
        assertTrue(shows("Perk18") && shows("Perk19"), paint().toString());
        assertFalse(paint().stream().anyMatch(s -> s.contains(" more")), paint().toString());
        assertEquals(natural, panels.update(contents, Themes.MODERN, layout).height());
    }

    @Test void whereNotEvenFoldedCardsFitTheLastOnesWait() {
        for (String area : List.of("a", "b", "c")) panels.add(Id.of("items." + area), menu -> list("Card" + area, 9));
        Size size = panels.update(contents, Themes.MODERN, layout, room(400, 70));
        assertTrue(size.height() <= 70, size.toString());
        assertTrue(shows("Carda") && !shows("Cardc"), paint().toString());
    }

    @Test void nestedBoxesChipsMetersAndFixedBarsStayInsideThePadding() {
        panels.add(owner, menu -> Element.panel(Ui.card(Ui.chip("abcdefghijklmnopqrstuvwxyz", Tone.ACCENT),
                Element.bar(0.5f, 210, 3), Ui.meter(0.2f), new Element.Spacer(200, 1))));
        assertEquals(96, update(96).width());
        // Two six-pixel insets and three pixels of chip padding on each side leave 66 pixels.
        assertTrue(paint().stream().anyMatch(s -> s.startsWith("text Abcdefghij… 15,")), paint().toString());
        assertTrue(paint().stream().filter(s -> s.startsWith("fill 12,") && s.contains(" 72x3 ")).count() >= 2);
    }

    @Test void dropsOnlyTheOversizeGridAndRing() {
        panels.add(owner, menu -> new Element.Ring(0.3f, 160, ThemeTokens.ACCENT, ThemeTokens.BAR_TRACK));
        var row = Element.text("Still here");
        var icon = new Element.ItemIcon("STONE", 40);
        panels.add(owner, menu -> Element.column(4, Element.row(2, icon, icon), row),
                e -> e == row ? Optional.of(PanelPart.local(() -> {})) : Optional.empty());
        assertEquals(new Size(60, 9), update(70));
        assertTrue(panels.partAt(3, 2).isPresent());
        assertEquals(1, paint().size());
    }
}
