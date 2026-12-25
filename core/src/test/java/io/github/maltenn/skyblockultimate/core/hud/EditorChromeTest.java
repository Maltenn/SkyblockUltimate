package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Button;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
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

    /** Switching a feature off and on adds its card again, at the end of what the HUD knows. */
    @Test
    void aCardAddedAgainKeepsItsRow() {
        List<Id> known = new java.util.ArrayList<>(List.of(COINS, CLOCK, ITEMS));
        HudEditor again = new HudEditor(new HudLayout(), new Catalog() {
            @Override
            public List<Id> widgets() {
                return known;
            }

            @Override
            public boolean live(Id id) {
                return true;
            }
        }, id -> {});
        again.setScreen(400, 300, 2, Map.of());
        for (Id moved : List.of(COINS, CLOCK, ITEMS)) {
            known.remove(moved);
            known.add(moved);
            chrome.paint(again, Themes.MODERN, new DrawList(), 400, 300, 0, 0, false, "", 0);
            assertEquals(List.of(CLOCK, COINS, ITEMS), buttons(Action.WIDGET).stream().map(Button::target).toList());
        }
    }

    private void paint() {
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 300, 0, 0, false, "", 0);
    }

    private List<Button> buttons(Action action) {
        return chrome.buttons().stream().filter(b -> b.action() == action).toList();
    }

    @Test
    void groupsKeepTheOrderOfTheTabsAndTheSelectedGroupIsOpen() {
        editor.select(ITEMS);
        paint();
        assertEquals(List.of("always", "farming", "mining"),
                buttons(Action.GROUP).stream().map(Button::label).toList());
        assertEquals(List.of(CLOCK, COINS, ITEMS, MINING),
                buttons(Action.WIDGET).stream().map(Button::target).toList());
        assertTrue(chrome.groupCollapsed("farming"));
        assertFalse(chrome.groupCollapsed("always"));
        assertEquals(7, chrome.listRowCount(editor));
    }

    @Test
    void headerTogglesBothCardsAndRemembersChoiceAcrossReopening() {
        paint();
        assertEquals(7, chrome.listRowCount(editor));
        Rect header = buttons(Action.GROUP).getFirst().rect();
        Button hit = chrome.buttonAt(header.centerX(), header.centerY());
        assertEquals(Action.GROUP, hit.action());
        assertEquals("always", hit.label());
        assertNull(hit.target());
        chrome.toggleGroup(hit.label());
        chrome.setWidgetListOpen(false);
        chrome.setWidgetListOpen(true);
        paint();
        assertTrue(chrome.groupCollapsed("always"));
        assertEquals(4, chrome.listRowCount(editor));
        assertEquals(List.of(MINING), buttons(Action.WIDGET).stream().map(Button::target).toList());
        chrome.toggleGroup("always");
        assertEquals(7, chrome.listRowCount(editor));
    }

    @Test
    void openingAnActivityShowsItsCardsOnTheCanvasAndTabsFollow() {
        chrome.openGroup("farming");
        editor.setActivity("farming");
        chrome.setTabs(true);
        paint();
        assertEquals(List.of("now", "always", "farming", "mining"),
                buttons(Action.TAB).stream().map(Button::label).toList());
        assertEquals(List.of("farming"), buttons(Action.TAB).stream().filter(Button::active).map(Button::label).toList());
        assertTrue(editor.widgets().stream().filter(id -> id.value().startsWith("garden."))
                .allMatch(editor::onCanvas), "wherever the player is");
        assertFalse(editor.onCanvas(MINING));
        assertTrue(editor.onCanvas(CLOCK) && editor.background(CLOCK), "always-on cards stay, quieter");
        editor.setActivity(null);
        assertTrue(editor.onCanvas(MINING));
        assertFalse(editor.background(CLOCK));
    }

    /** The game test failed in the minute before each Jacob's Contest: its reminder lay on the canvas like a card. */
    @Test
    void anAlertThatIsUpWhileAnActivityIsOpenIsNoCardToKeepClearOf() {
        Id alert = Id.of("sbu.alert.toast");
        HudEditor busy = new HudEditor(new HudLayout(), new Catalog() {
            @Override
            public List<Id> widgets() {
                return List.of(GARDEN, CLOCK, alert);
            }

            @Override
            public boolean live(Id id) {
                return true;
            }
        }, id -> {});
        busy.setScreen(400, 300, 2, Map.of());
        assertTrue(busy.onCanvas(alert), "on the HUD now, so it can be placed");
        busy.setActivity("farming");
        assertFalse(busy.onCanvas(alert));
        assertTrue(busy.onCanvas(CLOCK));
        busy.setActivity("always");
        assertTrue(busy.onCanvas(alert), "its own tab still has it");
    }

    @Test
    void hiddenCardHasSeparateSelectionAndToggleTargets() {
        editor.select(COINS);
        editor.toggleHidden();
        paint();
        Button toggle = buttons(Action.WIDGET).stream().filter(b -> COINS.equals(b.target())).findFirst().orElseThrow();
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

    @Test
    void theTypedPercentSetsTheScaleAndOnlyDigitsCount() {
        editor.select(COINS);
        paint();
        chrome.editScale(buttons(Action.SCALE).getFirst());
        "1x35".codePoints().forEach(chrome::typeScale);
        paint();
        chrome.applyScale(editor);
        assertFalse(chrome.editingScale());
        assertEquals(1.35f, editor.entry(COINS).placement().scale(), 0.001f);
        chrome.editScale(buttons(Action.SCALE).getFirst());
        chrome.applyScale(editor); // clicked and left: nothing changes
        chrome.editScale(buttons(Action.SCALE).getFirst());
        chrome.eraseScale();
        chrome.applyScale(editor); // emptied: nothing changes
        assertEquals(1.35f, editor.entry(COINS).placement().scale(), 0.001f);
        editor.undo();
        assertEquals(1f, editor.entry(COINS).placement().scale(), 0.001f);
    }

    @Test
    void aCardsPageHasItsSwitchesAndGoesBackToTheList() {
        editor.select(COINS);
        chrome.openCard(COINS, "Coins");
        paint();
        assertEquals(COINS, buttons(Action.FEATURE).getFirst().target());
        assertTrue(buttons(Action.WIDGET).isEmpty(), "the list is away");
        assertFalse(buttons(Action.POSITION).getFirst().active());
        editor.toggleLocked();
        paint();
        assertTrue(buttons(Action.POSITION).getFirst().active());
        assertEquals(1, buttons(Action.MORE).size());
        Button back = buttons(Action.BACK).getFirst();
        assertEquals(Action.BACK, chrome.hit(back.rect().centerX(), back.rect().centerY()));
        chrome.closeCard();
        paint();
        assertFalse(buttons(Action.WIDGET).isEmpty());
    }

    @Test
    void aSwitchedOffFeatureKeepsItsPageWithoutItsCard() {
        chrome.setFeatureOn(id -> false);
        chrome.openCard(Id.of("gone.card"), "Gone");
        paint();
        assertFalse(buttons(Action.FEATURE).getFirst().active());
        assertTrue(buttons(Action.HIDE).isEmpty() && buttons(Action.MORE).isEmpty());
    }

    /** COINS is on the canvas at x, y of the 400 x 300 screen. */
    private void coinsAt(float x, float y) {
        editor.select(COINS);
        Rect at = editor.rects().get(COINS);
        editor.nudge(x - at.x(), y - at.y());
    }

    private Rect drawer() {
        return buttons(Action.BACK).isEmpty() ? buttons(Action.GROUP).getFirst().rect() : buttons(Action.BACK).getFirst().rect();
    }

    @Test
    void theDrawerComesInWhereTheSelectedCardStaysInView() {
        chrome.setWidgetListOpen(false);
        coinsAt(10, 10);
        paint();
        chrome.openCard(COINS, "Coins");
        chrome.setWidgetListOpen(true);
        paint();
        Rect card = editor.rects().get(COINS);
        assertFalse(chrome.covers(card.centerX(), card.centerY()), "the card is not under its own page");
        assertTrue(buttons(Action.MORE).getFirst().rect().bottom() <= 296, "the whole page fits");
        assertEquals(Rect.EMPTY, chrome.selectionBar(), "the page has the same controls");
        float y = drawer().y();
        coinsAt(10, 200);
        paint();
        assertEquals(y, drawer().y(), "it never moves while it is open");
    }

    @Test
    void aCardsPageIsNeverCutAndNeverOnTheStrip() {
        boolean low = false;
        for (int wide = 240; wide <= 400; wide += 40) {
            editor.setScreen(wide, 300, 2, Map.of());
            for (float scale : new float[] {1, 3, 8}) {
                for (int y = 5; y < 200; y += 25) {
                    editor.select(COINS);
                    editor.setScale(scale);
                    coinsAt(10, y);
                    chrome.setWidgetListOpen(false);
                    chrome.paint(editor, Themes.MODERN, new DrawList(), wide, 300, 0, 0, false, "", 0);
                    chrome.openCard(COINS, "Coins");
                    chrome.setWidgetListOpen(true);
                    chrome.paint(editor, Themes.MODERN, new DrawList(), wide, 300, 0, 0, false, "", 0);
                    String at = wide + " wide, scale " + scale + ", card at " + y;
                    Rect last = buttons(Action.MORE).getFirst().rect();
                    Rect bar = chrome.bar();
                    low |= bar.y() > 150;
                    assertTrue(chrome.covers(last.x() - 2, last.bottom() + 1), "the panel reaches its last row: " + at);
                    assertTrue(last.bottom() <= 296, "the page is on the screen: " + at);
                    assertTrue(bar.x() >= last.right() || bar.y() >= last.bottom() || bar.bottom() <= drawer().y(),
                            "the strip is free: " + at);
                }
            }
        }
        assertTrue(low, "a strip near the hotbar was among them");
    }

    @Test
    void theListKeepsAFewRowsWhereverTheStripGoes() {
        chrome.setKeepClear(java.util.Set.of(VanillaElement.BOSS_BAR, VanillaElement.HOTBAR));
        boolean middle = false;
        // The list opens while the strip is near the hotbar, then the strip moves up.
        editor.setScreen(320, 270, 2, Map.of(VanillaElement.BOSS_BAR, new Rect(0, 0, 320, 100)));
        chrome.setWidgetListOpen(false);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 320, 270, 0, 0, false, "", 0);
        chrome.openGroup("mining");
        chrome.setWidgetListOpen(true);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 320, 270, 0, 0, false, "", 0);
        for (int top = 0; top < 120; top += 5) {
            // The strip stands between a tall boss bar and what is over the hotbar.
            editor.setScreen(320, 270, 2, Map.of(VanillaElement.BOSS_BAR, new Rect(0, 0, 320, top),
                    VanillaElement.HOTBAR, new Rect(0, top + 40, 320, 230 - top)));
            chrome.paint(editor, Themes.MODERN, new DrawList(), 320, 270, 0, 0, false, "", 0);
            Rect bar = chrome.bar();
            middle |= bar.y() > 40 && bar.bottom() < 180;
            var rows = new java.util.ArrayList<>(buttons(Action.GROUP));
            rows.addAll(buttons(Action.SELECT_WIDGET));
            assertTrue(rows.size() >= 3, "only " + rows.size() + " rows with the strip at " + bar);
            for (var row : rows) {
                assertFalse(row.rect().intersects(bar), "a row under the strip at " + bar);
            }
        }
        assertTrue(middle, "a strip in the middle of the screen was among them");
    }

    @Test
    void theListIsAsTallAsItsRowsAndItsTabSaysWhatIsBehindIt() {
        chrome.openGroup(null);
        paint();
        Rect last = buttons(Action.GROUP).getLast().rect();
        assertTrue(chrome.covers(20, last.bottom() + 2));
        assertFalse(chrome.covers(20, last.bottom() + 8), "no empty panel under the last row");
        float open = buttons(Action.WIDGETS).getFirst().rect().width();
        chrome.setWidgetListOpen(false);
        paint();
        assertTrue(buttons(Action.WIDGETS).getFirst().rect().width() > open + 20, "the word stands on it");
    }

    @Test
    void anOpenedActivityScrollsToItsCards() {
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 110, 0, 0, false, "", 0);
        chrome.openGroup("mining");
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 110, 0, 0, false, "", 0);
        assertEquals(List.of(MINING), buttons(Action.WIDGET).stream().map(Button::target).toList());
        assertTrue(buttons(Action.GROUP).stream().anyMatch(b -> b.label().equals("mining")));
    }

    private List<String> calls(float pointerX, float pointerY) {
        DrawList out = new DrawList();
        chrome.paint(editor, Themes.MODERN, out, 400, 300, pointerX, pointerY, false, "", 0);
        var painter = new RecordingPainter();
        out.replay(painter);
        return painter.calls;
    }

    private static boolean says(List<String> calls, String words) {
        return calls.stream().anyMatch(c -> c.startsWith("text " + words + " "));
    }

    @Test
    void aButtonWithoutAWordSaysItUnderThePointer() {
        chrome.setWidgetListOpen(false);
        editor.select(COINS);
        paint();
        Rect eye = buttons(Action.HIDE).getFirst().rect();
        String hide = buttons(Action.HIDE).getFirst().label();
        assertFalse(says(calls(0, 0), hide));
        assertTrue(says(calls(eye.centerX(), eye.centerY()), hide));
        editor.toggleHidden();
        editor.select(COINS);
        paint();
        String show = buttons(Action.HIDE).getFirst().label();
        assertFalse(show.equals(hide));
        assertTrue(says(calls(eye.centerX(), eye.centerY()), show), "a hidden card's eye brings it back");
    }

    @Test
    void editingOneIslandHasAButtonBackToAll() {
        paint();
        assertTrue(buttons(Action.SCOPE).isEmpty());
        float plain = chrome.bar().width();
        editor.setScope(Id.of("island.garden"));
        paint();
        Button scope = buttons(Action.SCOPE).getFirst();
        assertTrue(scope.label().contains("Garden"), scope.label());
        assertEquals(Action.SCOPE, chrome.hit(scope.rect().centerX(), scope.rect().centerY()));
        assertTrue(chrome.bar().width() > plain && scope.rect().right() < chrome.bar().right());
    }

    @Test
    void theTypedPercentTakesThreeDigitsAndIsErasedOneByOne() {
        editor.select(COINS);
        paint();
        Button scale = buttons(Action.SCALE).getFirst();
        chrome.editScale(scale);
        "1504".codePoints().forEach(chrome::typeScale);
        assertTrue(says(calls(0, 0), "150%"), "a fourth digit does not count");
        chrome.eraseScale();
        assertTrue(says(calls(0, 0), "15%"));
        for (int i = 0; i < 5; i++) chrome.eraseScale();
        "0".codePoints().forEach(chrome::typeScale);
        chrome.applyScale(editor);
        assertEquals(1f, editor.entry(COINS).placement().scale(), 0.001f, "nought percent is no size");
        chrome.typeScale('5');
        assertFalse(chrome.editingScale(), "typing without the field does nothing");
    }

    @Test
    void cardsOfDifferentSizesShowNoCommonPercent() {
        editor.select(COINS);
        editor.setScale(1.5f);
        editor.select(COINS, CLOCK);
        assertTrue(says(calls(0, 0), "-%"));
        editor.setScale(1.5f);
        assertTrue(says(calls(0, 0), "150%"));
    }

    @Test
    void ownWordsReplaceTheEnglishOnesAndAMissingOneFallsBack() {
        chrome.setText(key -> key.equals("undo") ? "Zurueck" : null);
        paint();
        assertEquals("Zurueck", buttons(Action.UNDO).getFirst().label());
        assertEquals("Redo", buttons(Action.REDO).getFirst().label());
    }

    @Test
    void theStripKeepsOffABossBar() {
        Rect bar = new Rect(109, 0, 182, 30);
        editor.setScreen(400, 300, 2, Map.of(VanillaElement.BOSS_BAR, bar));
        chrome.setWidgetListOpen(false);
        paint();
        assertTrue(chrome.bar().intersects(bar), "nothing shows there now");
        chrome.setKeepClear(java.util.Set.of(VanillaElement.BOSS_BAR));
        paint();
        assertFalse(chrome.bar().intersects(bar), chrome.bar().toString());
    }

    @Test
    void theControlsFadeWhileACardIsDraggedAndTheNoticeStays() {
        editor.select(COINS);
        List<String> rest = calls(0, 0);
        chrome.setPresence(0);
        List<String> dragged = calls(0, 0);
        String done = rest.stream().filter(c -> c.startsWith("text Done ")).findFirst().orElseThrow();
        String faded = dragged.stream().filter(c -> c.startsWith("text Done ")).findFirst().orElseThrow();
        int before = Integer.parseInt(done.substring(done.indexOf('#') + 1, done.indexOf('#') + 3), 16);
        int now = Integer.parseInt(faded.substring(faded.indexOf('#') + 1, faded.indexOf('#') + 3), 16);
        assertTrue(now > 0 && now < before, now + " of " + before);
    }
}
