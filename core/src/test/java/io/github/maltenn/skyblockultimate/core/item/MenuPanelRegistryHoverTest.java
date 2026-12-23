package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuPanelRegistryHoverTest {
    private final Id owner = Id.of("items.test");
    private final List<String> errors = new ArrayList<>();
    private final ClientThread thread = new ClientThread();
    private final MenuPanelRegistry panels = new MenuPanelRegistry(thread, (id, during, e) -> {
        assertEquals(owner, id);
        errors.add(during);
    });
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private int calls;

    MenuPanelRegistryHoverTest() {
        thread.bindToCurrentThread();
    }

    private Size hover(int slot) {
        var item = new MenuItem(slot, "minecraft:stone", Optional.empty(), 1, "Stone", List.of());
        var menu = new Menu(Menu.UNKNOWN, "Storage", Optional.empty(), 54, List.of(item));
        return panels.hover(menu, item, false, Themes.MODERN, layout);
    }

    @Test
    void aRowsCardIsBuiltOnceAndGivesWayToASlots() {
        var row = new Element.Spacer(30, 10);
        panels.add(owner, contents -> row, element -> element == row ? Optional.of(PanelPart.card(shift -> {
            calls++;
            return new Element.Spacer(shift ? 40 : 20, 20);
        })) : Optional.empty());
        panels.addHover(owner, (m, i, s) -> new Element.Spacer(16, 16));
        panels.update(new MenuContents(Optional.empty(), List.of()), Themes.MODERN, layout);
        var part = panels.partAt(5, 5).orElseThrow();
        assertEquals(new Size(20, 20), panels.card(part, false, Themes.MODERN, layout));
        assertEquals(new Size(20, 20), panels.card(part, false, Themes.MODERN, layout));
        assertEquals(1, calls);
        assertEquals(new Size(40, 20), panels.card(part, true, Themes.MODERN, layout));
        assertEquals(new Size(16, 16), hover(9));
        assertEquals(new Size(20, 20), panels.card(part, false, Themes.MODERN, layout));
        assertEquals(new Size(16, 16), hover(9));
        assertEquals(new Size(0, 0), panels.card(new PanelPart(Optional.empty(), Optional.empty()), false, Themes.MODERN, layout));
    }

    @Test
    void aBrokenCardIsReportedToItsOwner() {
        panels.add(owner, contents -> new Element.Spacer(30, 10), element -> Optional.of(PanelPart.card(shift -> {
            throw new IllegalStateException();
        })));
        panels.update(new MenuContents(Optional.empty(), List.of()), Themes.MODERN, layout);
        assertEquals(Size.ZERO, panels.card(panels.partAt(5, 5).orElseThrow(), false, Themes.MODERN, layout));
        assertEquals(List.of("menu panel card"), errors);
    }

    @Test
    void cachesFirstAnswerUntilSlotOrRefreshChanges() {
        panels.addHover(owner, (m, i, s) -> Element.EMPTY);
        panels.addHover(owner, (m, i, s) -> {
            calls++;
            return new Element.Spacer(16, 16);
        });
        panels.addHover(owner, (m, i, s) -> fail("Already answered"));
        assertEquals(new Size(16, 16), hover(9));
        assertEquals(hover(9), hover(9));
        assertEquals(1, calls);
        hover(10);
        assertEquals(2, calls);
        for (int i = 0; i < 20; i++) panels.tick();
        hover(10);
        assertEquals(3, calls);
        assertTrue(errors.isEmpty());
    }

    @Test
    void reportsAndSkipsFailuresAndInvalidatesOnRemoval() {
        var bad = panels.addHover(owner, (m, i, s) -> { throw new IllegalStateException(); });
        var good = panels.addHover(owner, (m, i, s) -> Element.text("Card"));
        assertTrue(panels.hasHoverProviders());
        assertTrue(hover(10).width() > 0);
        assertEquals(List.of("menu hover panel"), errors);
        bad.close();
        good.close();
        assertFalse(panels.hasHoverProviders());
        assertEquals(Size.ZERO, hover(10));
    }

    @Test
    void partsCoverTheirElementsInEveryStackedPanel() {
        var button = new MenuButtons.MenuButton("open", "Open", "STONE", "equipment", MenuButtons.State.NORMAL, false);
        var part = new PanelPart(Optional.empty(), Optional.of(button));
        var row = new Element.Spacer(30, 10);
        panels.add(owner, contents -> new Element.Spacer(16, 16), element -> { throw new IllegalStateException(); });
        panels.add(owner, contents -> Element.column(2, new Element.Spacer(30, 10), row),
                element -> element == row ? Optional.of(part) : Optional.empty());
        panels.add(owner, contents -> new Element.Spacer(8, 8));
        panels.update(new MenuContents(Optional.empty(), List.of()), Themes.MODERN, layout);
        assertEquals(List.of("menu panel parts"), errors);
        // 16 high, 4 between the panels, the first row and its gap of 2.
        assertTrue(panels.partAt(5, 16 + 4 + 9).isEmpty());
        assertEquals(Optional.of(part), panels.partAt(5, 16 + 4 + 12));
        assertEquals(Optional.of(part), panels.partAt(29, 16 + 4 + 21));
        assertTrue(panels.partAt(31, 16 + 4 + 12).isEmpty());
        assertTrue(panels.partAt(5, 16 + 4 + 23).isEmpty());
    }
}
