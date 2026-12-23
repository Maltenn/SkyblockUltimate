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
        assertTrue(paint().getFirst().startsWith("text Long lab… "), paint().toString());
        assertTrue(paint().getLast().startsWith("text 12345 65,0 "), paint().toString());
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
        assertEquals(List.of("text 12 0,0 " + colour(ThemeTokens.ACCENT),
                "text 3456789… 14,0 " + colour(ThemeTokens.TEXT)), paint());
    }

    private static String colour(ColorRef token) {
        return "#%08X".formatted(Themes.MODERN.color(token));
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
