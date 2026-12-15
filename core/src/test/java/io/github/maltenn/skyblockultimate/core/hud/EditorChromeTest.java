package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Button;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EditorChromeTest {
    private static final Id GARDEN = Id.of("garden.hud");
    private static final Id COINS = Id.of("everyday.coins");
    private static final Id MINING = Id.of("mining.hud");
    private static final Id CLOCK = Id.of("everyday.clock.time");
    private static final Id ITEMS = Id.of("items.hud");
    private final EditorChrome chrome = new EditorChrome(new FixedWidthMeasurer());
    private final HudEditor editor = new HudEditor(new HudLayout(), new Catalog(), id -> {});

    private static class Catalog implements WidgetCatalog {
        @Override
        public List<Id> widgets() {
            return List.of(GARDEN, COINS, MINING, CLOCK, ITEMS);
        }

        @Override
        public boolean live(Id id) {
            return id.equals(MINING) || id.equals(CLOCK);
        }

        @Override
        public Placement defaultPlacement(Id id) {
            return Placement.screen(Anchor.TOP_RIGHT, -10, 50);
        }

        @Override
        public Size previewSize(Id id) {
            return new Size(40, 10);
        }

        @Override
        public void paintPreview(Id id, DrawList out) {}

        @Override
        public String name(Id id) {
            return id.value();
        }

        @Override
        public Id settingsLink(Id id) {
            return id;
        }
    }

    @BeforeEach
    void open() {
        editor.setScreen(400, 300, 2, Map.of());
        chrome.setWidgetListOpen(true);
    }

    private void paint() {
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 300, 0, 0, false, "", 0);
    }

    private List<Button> buttons(Action action) {
        return chrome.buttons().stream().filter(b -> b.action() == action).toList();
    }

    @Test
    void liveGroupsFirstInOrderOfFirstCardAndSelectedGroupOpen() {
        editor.select(ITEMS);
        paint();
        assertEquals(List.of("everyday", "mining", "garden", "items"),
                buttons(Action.GROUP).stream().map(Button::label).toList());
        assertEquals(List.of(COINS, CLOCK, MINING, ITEMS),
                buttons(Action.WIDGET).stream().map(Button::target).toList());
        assertTrue(chrome.groupCollapsed("garden"));
        assertFalse(chrome.groupCollapsed("items"));
        assertEquals(8, chrome.listRowCount(editor));
    }

    @Test
    void headerTogglesBothCardsAndRemembersChoiceAcrossReopening() {
        paint();
        assertEquals(7, chrome.listRowCount(editor));
        Rect header = buttons(Action.GROUP).getFirst().rect();
        Button hit = chrome.buttonAt(header.centerX(), header.centerY());
        assertEquals(Action.GROUP, hit.action());
        assertEquals("everyday", hit.label());
        assertNull(hit.target());
        chrome.toggleGroup(hit.label());
        chrome.setWidgetListOpen(false);
        chrome.setWidgetListOpen(true);
        paint();
        assertTrue(chrome.groupCollapsed("everyday"));
        assertEquals(5, chrome.listRowCount(editor));
        assertEquals(List.of(MINING), buttons(Action.WIDGET).stream().map(Button::target).toList());
        chrome.toggleGroup("everyday");
        assertEquals(7, chrome.listRowCount(editor));
    }

    @Test
    void hiddenCardHasSeparateSelectionAndToggleTargets() {
        editor.select(COINS);
        editor.toggleHidden();
        paint();
        Button toggle = buttons(Action.WIDGET).getFirst();
        assertFalse(toggle.active());
        Rect zone = toggle.rect();
        assertEquals(24, zone.width());
        assertEquals(16, zone.height());
        Button select = chrome.buttonAt(zone.x() - 1, zone.centerY());
        assertEquals(Action.SELECT_WIDGET, select.action());
        assertEquals(COINS, select.target());
        assertEquals(toggle, chrome.buttonAt(zone.centerX(), zone.centerY()));
        assertEquals(COINS, toggle.target());
    }
}
