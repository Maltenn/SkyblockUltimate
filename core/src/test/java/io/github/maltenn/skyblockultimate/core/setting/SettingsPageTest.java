package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.hud.CardSwitches;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The settings screen without Minecraft (design-language.md 9.12 and the 6.1 click gate): the three
 * levels (areas, features, settings) opening in place, rows clickable anywhere, every control kind
 * clicked at its centre and edges, scrolling, search, undo, the popup layer, the narrow and wide
 * layouts and the open animation.
 */
class SettingsPageTest {
    private static final Setting<String> PRESET = Setting.choice("performance.limits.preset", "off", "off", "light", "strong");
    private static final Setting<Boolean> PEST_ALERT = Setting.toggle("garden.pests.alert", true);
    private static final Setting<Long> PEST_AT = Setting.wholeNumber("garden.pests.alert_at", 4, 0, 8);
    private static final Setting<String> CROPS = Setting.text("garden.contest.crops", "");
    private static final Setting<String> THEME = Setting.choice("look.style.theme", "modern", "modern", "vanilla");
    private static final Setting<String> ACCENT = Setting.choice("look.style.accent", "indigo", "indigo", "blue", "violet");
    private static final Setting<String> SHOW = Setting.choice("look.style.show", "always", "always", "active", "never",
            "garden", "dungeons", "combat");
    private static final Setting<Long> OPACITY = Setting.wholeNumber("look.style.opacity", 92, 80, 100);
    private static final Setting<String> COLOR = Setting.color("look.style.color", "#7C74FF");
    private static final Setting<Boolean> MOTION = Setting.toggle("look.style.motion", true);

    private static final Setting<Long> BIG_AT = Setting.wholeNumber("big.card.at", 4, 0, 8);

    private SettingsStore store;
    private SettingsCatalog catalog;
    private List<ModuleDescriptor> modules;
    private final AtomicInteger refreshed = new AtomicInteger();
    private final AnimationClock clock = new AnimationClock();

    private static FeatureDescriptor feature(String id, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { },
                () -> List.of(settings));
    }

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
        modules = new ArrayList<>(List.of(
                new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(feature("garden.pests", PEST_ALERT, PEST_AT),
                        feature("garden.contest", CROPS), feature("garden.visitors"))),
                new ModuleDescriptor(Id.of("look"), Set.of(), List.of(feature("look.style", THEME, ACCENT, SHOW, OPACITY,
                        COLOR, MOTION))),
                new ModuleDescriptor(Id.of("performance"), Set.of(), List.of(feature("performance.limits", PRESET)))));
        // Enough features for the mining area to scroll.
        List<FeatureDescriptor> many = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            many.add(feature("mining.f" + i, Setting.toggle("mining.f" + i + ".x", false)));
        }
        modules.add(new ModuleDescriptor(Id.of("mining"), Set.of(), many));
        Setting<?>[] eight = new Setting<?>[8];
        for (int i = 0; i < 8; i++) {
            eight[i] = i == 2 ? BIG_AT : Setting.toggle("big.card.t" + i, false);
        }
        modules.add(new ModuleDescriptor(Id.of("big"), Set.of(), List.of(feature("big.card", eight))));
        modules.add(new ModuleDescriptor(Id.of("tuned"), Set.of(), List.of(feature("tuned.one"), feature("big.tuned", Setting.toggle("big.tuned.a", true), Setting.toggle("big.tuned.b", true),
                        Setting.wholeNumber("big.tuned.n1", 1, 0, 9), Setting.wholeNumber("big.tuned.n2", 1, 0, 9),
                        Setting.wholeNumber("big.tuned.n3", 1, 0, 9), Setting.wholeNumber("big.tuned.n4", 1, 0, 9),
                        Setting.wholeNumber("big.tuned.n5", 1, 0, 9)))));
        catalog = new SettingsCatalog(modules, (key, fallback) -> switch (key) {
            case "setting.look.style.motion.desc" -> "Slow colour drift on meters.";
            case "feature.garden.pests.desc" -> "Pests alive and the next spray.";
            case "module.look" -> "Look";
            default -> fallback;
        });
        // The logic tests run without the open animation; animationGrowsRowsOpen runs with it.
        clock.setReducedMotion(true);
    }

    private UiRoot open(SettingsPage page, float width, float height) {
        UiRoot root = new UiRoot(page.root(), new UiContext(new FixedWidthMeasurer(5, 9), Themes.MODERN, clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, width, height));
        root.render(new RecordingPainter());
        Component first = page.initialFocus();
        if (first != null) {
            root.focus(first);
        }
        return root;
    }

    private static void click(UiRoot root, float x, float y) {
        root.pointerMove(new PointerEvent(x, y, -1, 0));
        root.pointerDown(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        root.render(new RecordingPainter());
    }

    private static void click(UiRoot root, Component c) {
        root.layout();
        click(root, c.bounds().centerX(), c.bounds().centerY());
    }

    private static KeyEvent key(Key k) {
        return new KeyEvent(k, Modifiers.NONE);
    }

    @SuppressWarnings("unchecked")
    private static <C> C find(UiRoot root, Class<C> type, int skip) {
        int seen = 0;
        for (Component c : root.focusOrder()) {
            if (type.isInstance(c) && seen++ == skip) {
                return (C) c;
            }
        }
        return null;
    }

    /** The control labelled {@code label} in any live row of the list. */
    private static Component control(SettingsPage page, String label) {
        for (int i = 0; i < page.list().count(); i++) {
            Component row = page.list().row(i);
            for (Component c : row.children()) {
                if (label.equals(c.label())) {
                    page.list().reveal(i);
                    return c;
                }
            }
        }
        return null;
    }

    /** The row a control sits in. */
    private static Rect rowOf(Component control) {
        return control.parent().bounds();
    }

    /** The centre and the four inner edges (2 gp in) of a box (6.1 gate). */
    private static List<float[]> points(Rect b) {
        return List.of(new float[] {b.centerX(), b.centerY()}, new float[] {b.x() + 2, b.centerY()},
                new float[] {b.right() - 2, b.centerY()}, new float[] {b.centerX(), b.y() + 2},
                new float[] {b.centerX(), b.y() + Math.min(b.height(), SettingsPage.ROW_HEIGHT) - 2});
    }

    @Test
    void opensOnTheListOfAreasAndEachOpensInPlace() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        // Level 1: only the areas, nothing open.
        assertNull(page.area());
        assertTrue(page.rows().isEmpty());
        assertEquals(new Rect(16, 6, 448, 258), page.sheetBounds());
        assertEquals(Rect.EMPTY, page.previewBounds());
        assertFalse(page.narrow());
        assertNull(root.focused(), "the search field is not focused without a query");
        for (String module : List.of("garden", "mining", "performance", "look")) {
            assertNotNull(page.areaRow(module), module);
        }
        assertEquals("Look", page.areaRow("look").label());

        // Level 2: a click on Garden lists its three features (name, description, switch).
        click(root, page.areaRow("garden"));
        assertEquals("garden", page.area());
        assertEquals(3, page.rows().size());
        assertNull(page.openFeature());

        // Another area closes the first; a click on the open one closes it.
        click(root, page.areaRow("performance"));
        assertEquals("performance", page.area());
        // An area with one feature opens it too: its settings show at once (level 3).
        assertEquals("performance.limits", page.openFeature());
        assertEquals(2, page.rows().size());
        click(root, page.areaRow("performance"));
        assertNull(page.area());
        assertTrue(page.rows().isEmpty());
    }

    @Test
    void aListOfThePlayersOwnShowsEditInPlaceOfItsText() {
        store.set(CROPS, "wheat\ncarrot");
        var opened = new java.util.ArrayList<String>();
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden.contest");
        page.setLists(CROPS.id().value()::equals, opened::add);
        UiRoot root = open(page, 480, 270);
        Component edit = root.focusOrder().stream().filter(c -> c.label().equals("Edit")).findFirst().orElseThrow();
        // Where other changed settings have their reset mark, a click only selects the row.
        click(root, edit.bounds().x() - 10, edit.bounds().centerY());
        assertEquals("wheat\ncarrot", store.get(CROPS));
        click(root, edit);
        assertEquals(List.of("garden.contest.crops"), opened);
    }

    @Test
    void featureRowsOpenTheirSettingsUnderThem() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        UiRoot root = open(page, 480, 270);
        assertEquals("garden", page.area());
        assertNull(root.focused(), "an area name opens the area, not a search");
        Toggle pests = (Toggle) control(page, "Pests");
        root.render(new RecordingPainter());
        Rect row = rowOf(pests);
        // The switch is its own target: one change, the row stays closed.
        click(root, pests.bounds().centerX(), pests.bounds().centerY());
        assertFalse(store.get(Setting.toggle("garden.pests.enabled", true)));
        assertEquals(1, refreshed.get());
        assertNull(page.openFeature());
        // The rest of the row opens the feature's settings under it.
        click(root, row.x() + 30, pests.bounds().centerY());
        assertEquals("garden.pests", page.openFeature());
        assertEquals(5, page.rows().size(), "three features and the two settings of the open one");
        // Its settings are disabled while the feature is off, with the reason as the description.
        Toggle alert = (Toggle) control(page, "Alert");
        root.render(new RecordingPainter());
        assertFalse(alert.enabled());
        click(root, alert.bounds().centerX(), alert.bounds().centerY());
        assertTrue(store.get(PEST_ALERT), "a disabled row does not react");
        assertTrue(page.description().startsWith("Off while"), page.description());
        // A feature row's description is on the row itself, not repeated in the description line.
        Toggle again = (Toggle) control(page, "Pests");
        root.render(new RecordingPainter());
        root.pointerMove(new PointerEvent(rowOf(again).x() + 30, again.bounds().centerY(), -1, 0));
        assertEquals("", page.description());
        // A second click on the open feature closes it; Escape closes an open feature too.
        click(root, rowOf(again).x() + 30, again.bounds().centerY());
        assertNull(page.openFeature());
        assertEquals("garden", page.area(), "the area stays open");
        page.openFeature("garden.contest");
        assertTrue(root.key(key(Key.ESCAPE)));
        assertNull(page.openFeature());
        assertFalse(root.key(key(Key.ESCAPE)), "Escape with no feature open is left to the screen, which closes");
    }

    @Test
    void wideWithoutACardKeepsTheWidthAndClicks() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "look");
        UiRoot root = open(page, 854, 480);
        assertEquals(Rect.EMPTY, page.previewBounds());
        Segmented accent = find(root, Segmented.class, 1);
        Rect seg = accent.segment(2);
        click(root, seg.centerX(), seg.centerY());
        assertEquals("violet", store.get(ACCENT), "segment at " + seg + " list " + page.list().bounds());
    }

    @Test
    void everyControlKindReactsAtItsCentreAndEdges() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "look");
        UiRoot root = open(page, 480, 270);
        assertEquals("look", page.area());
        assertEquals("look.style", page.openFeature(), "an area of one feature opens it");
        // The feature's switch and its six settings.
        assertEquals(7, page.rows().size());

        // Segmented choice (2 and 3 options): each segment chooses itself at its centre and edges.
        Segmented accent = find(root, Segmented.class, 1);
        assertEquals(List.of("indigo", "blue", "violet"), accent.options());
        for (int i = 0; i < 3; i++) {
            for (float[] p : points(accent.segment(i))) {
                store.set(ACCENT, i == 0 ? "violet" : "indigo");
                page.list().setCount(page.list().count());
                root.render(new RecordingPainter());
                Segmented fresh = find(root, Segmented.class, 1);
                Rect seg = fresh.segment(i);
                float x = Math.max(seg.x() + 2, Math.min(seg.right() - 2, p[0]));
                click(root, x, p[1]);
                assertEquals(accent.options().get(i), store.get(ACCENT), "segment " + i + " at " + p[0] + "," + p[1]);
            }
        }
        store.reset(ACCENT);
        page.list().setCount(page.list().count());
        root.render(new RecordingPainter());

        // A click on the row's label goes to the next option (the whole row is a target).
        Segmented theme = find(root, Segmented.class, 0);
        Rect themeRow = rowOf(theme);
        float labelX = themeRow.x() + 40;
        for (float[] p : points(new Rect(labelX, theme.bounds().y(), theme.bounds().x() - 20 - labelX, 16))) {
            String before = store.get(THEME);
            click(root, p[0], p[1]);
            assertFalse(before.equals(store.get(THEME)), "row label click at " + p[0] + "," + p[1]);
        }

        // Slider: a click near its left end sets a low value; centre in the middle.
        Slider opacity = find(root, Slider.class, 0);
        Rect track = opacity.track();
        click(root, track.x() + 2, track.centerY());
        assertEquals(80L, store.get(OPACITY));
        click(root, track.right() - 2, track.y() + 2);
        assertEquals(100L, store.get(OPACITY));
        click(root, track.centerX(), track.y() + 14);
        assertEquals(90L, store.get(OPACITY));
        // Released outside the track keeps the last value of the drag.
        Slider live = find(root, Slider.class, 0);
        root.pointerDown(new PointerEvent(track.x() + 2, track.centerY(), PointerEvent.LEFT, 0));
        root.pointerMove(new PointerEvent(track.right() + 100, track.centerY() + 60, PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(track.right() + 100, track.centerY() + 60, PointerEvent.LEFT, 0));
        assertEquals(100L, store.get(OPACITY));
        assertEquals(100, live.value());

        // Dropdown: opens a popup; a click on an option chooses it; a click outside only closes.
        Dropdown show = find(root, Dropdown.class, 0);
        for (float[] p : points(show.bounds())) {
            click(root, p[0], p[1]);
            assertTrue(show.isOpen(), "dropdown opens at " + p[0] + "," + p[1]);
            click(root, 2, 2);
            assertFalse(show.isOpen());
        }
        assertEquals("always", store.get(SHOW));
        click(root, show.bounds().centerX(), show.bounds().centerY());
        Dropdown.Menu menu = (Dropdown.Menu) show.menu();
        Rect fourth = menu.option(3);
        // Something under the menu must not react: remember the state of what lies beneath.
        Component under = root.hit(fourth.centerX(), fourth.centerY());
        assertSame(menu, under, "the popup is hit first");
        click(root, fourth.centerX(), fourth.centerY());
        assertEquals("garden", store.get(SHOW));
        assertFalse(show.isOpen());

        // Colour text field: a click focuses it, typing changes the colour once it is valid.
        TextField color = find(root, TextField.class, 1);
        click(root, color.bounds().right() - 2, color.bounds().centerY());
        assertSame(color, root.focused());
        root.key(key(Key.END));
        root.key(key(Key.BACKSPACE));
        root.typed('0');
        assertEquals("#7C74F0", store.get(COLOR));
        root.key(key(Key.BACKSPACE));
        assertEquals("#7C74F0", store.get(COLOR), "an incomplete colour is not stored");

        // The feature's own switch, on its row above its settings.
        Toggle master = find(root, Toggle.class, 0);
        assertEquals("Style", master.label());
        click(root, master.bounds().centerX(), master.bounds().centerY());
        assertFalse(store.get(Setting.toggle("look.style.enabled", true)));

        // Undo walks back the session's changes, newest first.
        assertTrue(page.canUndo());
        Rect undo = page.undoButton().bounds();
        click(root, undo.centerX(), undo.centerY());
        assertTrue(store.get(Setting.toggle("look.style.enabled", true)));
    }

    @Test
    void theResetMarkRestoresTheDefault() {
        store.set(OPACITY, 85L);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "look");
        UiRoot root = open(page, 480, 270);
        Slider opacity = find(root, Slider.class, 0);
        click(root, opacity.bounds().x() - 10, opacity.bounds().centerY());
        assertEquals(92L, store.get(OPACITY));
        page.undo();
        assertEquals(85L, store.get(OPACITY));
    }

    @Test
    void scrollingKeepsClicksOnTheVisibleRowsOnly() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "mining");
        UiRoot root = open(page, 480, 270);
        Rect list = page.list().bounds();
        assertTrue(page.list().contentHeight() > list.height());
        float start = page.list().scroll();
        assertTrue(start > 0, "opening Mining scrolls its heading to the top");
        assertTrue(root.scroll(list.centerX(), list.centerY(), -1));
        float scrolled = page.list().scroll() - start;
        assertTrue(scrolled > 0 && scrolled <= 64, "one notch is three rows: " + scrolled);
        root.render(new RecordingPainter());
        // A point just outside the list never reaches a row, even one cut by the list's edge.
        Component above = root.hit(list.centerX(), list.y() - 1);
        for (Component c = above; c != null; c = c.parent()) {
            assertFalse(c == page.list(), "a clipped row reacted outside the list");
        }
        // Every visible switch flips exactly its own setting.
        Toggle first = null;
        for (Component c : root.focusOrder()) {
            if (c instanceof Toggle t && t.bounds().y() >= list.y() && t.bounds().bottom() <= list.bottom()) {
                first = t;
                break;
            }
        }
        assertNotNull(first);
        String id = first.label();
        click(root, first.bounds().centerX(), first.bounds().centerY());
        assertEquals(23, countOn(), "one click changed exactly one switch (" + id + ")");
        // With the scrollbar showing, the switch's right edge is still the switch: the scrollbar
        // has its own gutter right of the rows.
        root.pointerMove(new PointerEvent(first.bounds().right() - 2, first.bounds().centerY(), -1, 0));
        assertTrue(page.list().scrollbarShown());
        assertTrue(first.bounds().right() <= list.right() - SettingsPage.GUTTER);
        click(root, first.bounds().right() - 2, first.bounds().centerY());
        assertEquals(24, countOn(), "the right edge flipped the switch back");
        root.scroll(list.centerX(), list.centerY(), 1);
        assertEquals(start, page.list().scroll());
    }

    @Test
    void searchFocusesOnlyWhenGivenAndFindsAcrossAreas() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "preset");
        UiRoot root = open(page, 480, 270);
        assertSame(page.searchField(), root.focused());
        assertEquals(3, page.rows().size());
        page.search("nothing like this");
        assertEquals(0, page.rows().size());
        root.render(new RecordingPainter());
        // "No matches" with a Clear button that empties the search.
        Component clear = null;
        for (Component c : root.focusOrder()) {
            if ("Clear".equals(c.label())) {
                clear = c;
            }
        }
        assertNotNull(clear);
        click(root, clear.bounds().centerX(), clear.bounds().centerY());
        assertEquals("", page.query());
        // Ctrl+F and "/" focus the search; Escape clears it first.
        root.focus(null);
        root.key(new KeyEvent(Key.F, Modifiers.CTRL));
        assertSame(page.searchField(), root.focused());
        root.focus(null);
        root.typed('/');
        assertSame(page.searchField(), root.focused());
        root.typed('a');
        root.typed('c');
        assertEquals("ac", page.query());
        assertTrue(root.key(key(Key.ESCAPE)));
        assertEquals("", page.query());
    }

    @Test
    void keyboardMovesThroughRowsOpensAndCloses() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "performance");
        UiRoot root = open(page, 480, 270);
        root.focus(page.searchField());
        root.key(key(Key.DOWN));
        assertTrue(root.focused() instanceof Toggle, "Down from the search goes into the open area");
        root.key(key(Key.DOWN));
        assertTrue(root.focused() instanceof Segmented);
        root.key(key(Key.ENTER));
        assertEquals("light", store.get(PRESET));
        root.key(key(Key.UP));
        root.key(key(Key.SPACE));
        assertFalse(store.get(Setting.toggle("performance.limits.enabled", true)));
        // Left on a feature closes its settings, Left again closes the area and focuses its heading.
        root.key(key(Key.LEFT));
        assertNull(page.openFeature());
        root.key(key(Key.LEFT));
        assertNull(page.area());
        assertEquals("Performance", root.focused().label());
        // Right (and Enter) open the focused area.
        root.key(key(Key.RIGHT));
        assertEquals("performance", page.area());
    }

    @Test
    void narrowScreensKeepTheListAndWideOnesAPreview() {
        SettingsPage narrow = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(narrow, 320, 240);
        assertTrue(narrow.narrow());
        assertEquals(new Rect(8, 6, 304, 228), narrow.sheetBounds());
        click(root, narrow.areaRow("mining"));
        assertEquals("mining", narrow.area());

        // Wide, but no HUD card for the area: no empty window, the content keeps the width.
        SettingsPage bare = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        open(bare, 640, 360);
        assertEquals(Rect.EMPTY, bare.previewBounds());

        // Nothing open, nothing to preview.
        SettingsPage closed = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        closed.setPreviews(cardFor("garden"));
        open(closed, 640, 360);
        assertEquals(Rect.EMPTY, closed.previewBounds());

        SettingsPage wide = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        wide.setPreviews(cardFor("garden"));
        open(wide, 640, 360);
        assertEquals(new Rect(48, 30, 544, 300), wide.sheetBounds());
        Rect preview = wide.previewBounds();
        assertEquals(150, preview.width());
        assertTrue(wide.list().bounds().width() >= 280, "content column " + wide.list().bounds().width());
        // The rows end a gutter before the preview; the list's scrollbar sits in that gutter.
        assertTrue(preview.x() >= wide.list().bounds().right());
        assertTrue(preview.x() - (wide.list().bounds().right() - SettingsPage.GUTTER) >= 8);
    }

    @Test
    void animationGrowsRowsOpenAndShut() {
        clock.setReducedMotion(false);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        float closedHeight = page.list().contentHeight();
        click(root, page.areaRow("garden"));
        assertEquals("garden", page.area(), "the model changes at once");
        assertTrue(page.animating());
        assertEquals(closedHeight, page.list().contentHeight(), 0.01f, "the new rows start closed");
        clock.advanceMillis(100);
        root.render(new RecordingPainter());
        float half = page.list().contentHeight();
        assertTrue(half > closedHeight, "the rows grow: " + half);
        clock.advanceMillis(100);
        root.render(new RecordingPainter());
        clock.advanceMillis(100);
        root.render(new RecordingPainter());
        assertFalse(page.animating());
        float openHeight = page.list().contentHeight();
        assertTrue(openHeight > half);
        // Shut: the rows shrink away, then leave the list.
        click(root, page.areaRow("garden"));
        assertNull(page.area());
        assertTrue(page.animating());
        for (int i = 0; i < 3; i++) {
            clock.advanceMillis(100);
            root.render(new RecordingPainter());
        }
        assertFalse(page.animating());
        assertEquals(closedHeight, page.list().contentHeight(), 0.01f);
        // The pixel look grows open too (round 8), in whole pixels.
        SettingsPage lite = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot liteRoot = new UiRoot(lite.root(), new UiContext(new FixedWidthMeasurer(5, 9), Themes.LITE, clock,
                new Clipboard.Memory()));
        liteRoot.resize(new Rect(0, 0, 480, 270));
        liteRoot.render(new RecordingPainter());
        click(liteRoot, lite.areaRow("garden"));
        assertTrue(lite.animating());
        for (int i = 0; i < 20; i++) {
            float h = lite.list().contentHeight();
            assertEquals(Math.round(h), h, 0.001f, "whole pixels");
            clock.advanceMillis(13);
            liteRoot.render(new RecordingPainter());
        }
        assertFalse(lite.animating());
    }

    @Test
    void anotherAreaMidwayTurnsAroundWithoutAJump() {
        clock.setReducedMotion(false);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        clock.advanceMillis(400);
        click(root, page.areaRow("garden"));
        clock.advanceMillis(60);
        root.render(new RecordingPainter());
        float before = page.list().contentHeight();
        page.toggleArea("garden"); // closed again while still opening
        root.render(new RecordingPainter());
        assertEquals(before, page.list().contentHeight(), 0.5f, "it goes on from where it was");
        for (int i = 0; i < 6; i++) {
            clock.advanceMillis(100);
            root.render(new RecordingPainter());
        }
        assertFalse(page.animating());
        assertNull(page.area());
    }

    @Test
    void clicksLandWhileTheScreenIsStillArriving() {
        clock.setReducedMotion(false);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        UiRoot root = open(page, 480, 270); // the very first frame
        Toggle pests = (Toggle) control(page, "Pests");
        click(root, pests);
        assertFalse(store.get(Setting.toggle("garden.pests.enabled", true)), "motion never holds input back");
    }

    @Test
    void theListReachesTheSheetsFoot() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        open(page, 480, 270);
        assertEquals(page.sheetBounds().bottom() - SheetFrame.FOOT, page.list().bounds().bottom(), "no empty strip over the foot");
    }

    /** One HUD card linked to the area's module, for the preview window. */
    private static io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog cardFor(String module) {
        Id card = Id.of(module + ".card");
        return new io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog() {
            @Override
            public List<Id> widgets() {
                return List.of(card);
            }

            @Override
            public io.github.maltenn.skyblockultimate.api.hud.Placement defaultPlacement(Id widget) {
                return null;
            }

            @Override
            public io.github.maltenn.skyblockultimate.api.ui.Size previewSize(Id widget) {
                return new io.github.maltenn.skyblockultimate.api.ui.Size(100, 20);
            }

            @Override
            public void paintPreview(Id widget, io.github.maltenn.skyblockultimate.core.ui.DrawList out) {
            }

            @Override
            public String name(Id widget) {
                return "card";
            }

            @Override
            public Id settingsLink(Id widget) {
                return card;
            }
        };
    }

    @Test
    void memoryRestoresAreaFeatureAndScroll() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        open(page, 480, 270);
        page.openFeature("garden.pests");
        SettingsPage.Memory memory = page.memory();
        SettingsPage again = new SettingsPage(catalog, store, refreshed::incrementAndGet, "", memory);
        assertEquals("garden", again.area());
        assertEquals("garden.pests", again.openFeature());
    }

    private long countOn() {
        long on = 0;
        for (int i = 0; i < 24; i++) {
            if (store.get(Setting.toggle("mining.f" + i + ".enabled", true))) {
                on++;
            }
        }
        return on;
    }

    private static Toggle toggle(Component c, String id) {
        if (c instanceof Toggle t && t.label().equalsIgnoreCase(id)) {
            return t;
        }
        for (Component child : c.children()) {
            Toggle found = toggle(child, id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static Toggle toggle(SettingsPage page, String id) {
        for (int i = 0; i < page.list().count(); i++) {
            Toggle found = toggle(page.list().row(i), id);
            if (found != null) {
                page.list().reveal(i);
                return found;
            }
        }
        return null;
    }

    @Test
    void manySettingsPutShortSwitchesInTwoColumns() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "big.card");
        UiRoot root = open(page, 480, 270);
        assertEquals("big.card", page.openFeature());
        assertEquals(9, page.rows().size());
        // t0 and t1 share a row; the number keeps its own; t3 and t4 share the next.
        Toggle t0 = toggle(page, "t0");
        Toggle t1 = toggle(page, "t1");
        assertNotNull(t0);
        assertNotNull(t1);
        root.layout();
        assertEquals(t0.bounds().y(), t1.bounds().y());
        assertTrue(t0.bounds().right() < t1.bounds().x());
        assertTrue(toggle(page, "t3").bounds().y() > t1.bounds().bottom());

        // Each half answers its own click, on the switch and on its name.
        click(root, t1);
        assertEquals(true, store.get(Setting.toggle("big.card.t1", false)));
        assertEquals(false, store.get(Setting.toggle("big.card.t0", false)));
        Rect half = t0.parent().bounds();
        click(root, half.x() + SettingsPage.INDENT_OPTION + 4, t0.bounds().centerY());
        assertEquals(true, store.get(Setting.toggle("big.card.t0", false)));

        // Left on a setting goes back to its feature.
        root.focus(toggle(page, "t1"));
        root.key(key(Key.LEFT));
        root.render(new RecordingPainter());
    }

    /** "One block" changes how the rows are drawn and how far in they stand, never what is there or what a click does. */
    @Test
    void aFeatureAndItsSettingsCanBeOneBlock() {
        store.set(SettingsPage.ROWS, "block");
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "big.card");
        UiRoot root = open(page, 480, 270);
        assertEquals("big.card", page.openFeature());
        assertEquals(9, page.rows().size());
        Toggle t0 = toggle(page, "t0");
        Toggle t1 = toggle(page, "t1");
        root.layout();
        assertEquals(t0.bounds().y(), t1.bounds().y());
        assertTrue(t0.bounds().right() < t1.bounds().x());
        click(root, t0.parent().bounds().x() + 30, t0.bounds().centerY());
        assertEquals(true, store.get(Setting.toggle("big.card.t0", false)));
        root.render(new RecordingPainter());
        // While it is open, the choice can be changed.
        store.set(SettingsPage.ROWS, "branch");
        root.render(new RecordingPainter());
    }

    @Test
    void fineTuningOpensBehindOneRow() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "big.tuned");
        UiRoot root = open(page, 480, 270);
        assertEquals(4, page.rows().size()); // both features of the area and two switches
        Component row = row(root, "5 more");
        click(root, row);
        assertTrue(page.showsMore());
        assertEquals(9, page.rows().size());
        // Left closes it again, and Left once more goes to the feature.
        root.focus(row(root, "5 more"));
        root.key(key(Key.LEFT));
        assertFalse(page.showsMore());
        root.render(new RecordingPainter());
        root.key(key(Key.RIGHT));
        assertTrue(page.showsMore());
        // Another visit starts tidy.
        page.closeFeature();
        page.openFeature("big.tuned");
        assertFalse(page.showsMore());
    }

    private static Component row(UiRoot root, String label) {
        root.render(new RecordingPainter());
        return root.focusOrder().stream().filter(c -> label.equals(c.label())).findFirst().orElseThrow();
    }

    @Test
    void narrowScreensStackThem() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "big.card");
        UiRoot root = open(page, 320, 240);
        Toggle t0 = toggle(page, "t0");
        Toggle t1 = toggle(page, "t1");
        root.layout();
        assertTrue(t1.bounds().y() >= t0.bounds().bottom());
        assertEquals(t0.bounds().right(), t1.bounds().right());
    }

    @Test
    void aLongListOfNamesCanBeEdited() {
        String names = "Lord Jawbus, ".repeat(25);
        store.set(CROPS, names);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        UiRoot root = open(page, 700, 400);
        page.openFeature("garden.contest");
        root.render(new RecordingPainter());
        TextField field = find(root, TextField.class, 1);
        click(root, field.bounds().right() - 2, field.bounds().centerY());
        root.key(key(Key.END));
        root.typed('Y');
        assertEquals(names + "Y", store.get(CROPS));
        root.key(key(Key.BACKSPACE));
        assertEquals(names, store.get(CROPS));
    }

    /** The features read RRGGBB: with the # they fell back to their default while the row showed the chosen colour. */
    @Test
    void aColourTypedWithAHashIsStoredTheWayFeaturesReadIt() {
        Setting<String> set = Setting.color("marks.one.color", "7C74FF");
        Setting<String> empty = Setting.color("marks.one.color_next", "");
        catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("marks"), Set.of(),
                List.of(feature("marks.one", set.main(), empty.main())))), (key, fallback) -> fallback);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "marks");
        UiRoot root = open(page, 700, 400);
        page.openFeature("marks.one");
        root.render(new RecordingPainter());
        for (int i = 0; i < 2; i++) {
            TextField field = find(root, TextField.class, i + 1);
            click(root, field.bounds().right() - 2, field.bounds().centerY());
            root.key(key(Key.END));
            for (int n = 0; n < 6; n++) root.key(key(Key.BACKSPACE));
            "#FF0000".chars().forEach(c -> root.typed((char) c));
        }
        assertEquals("FF0000", store.get(set));
        assertEquals("FF0000", store.get(empty));
    }

    @Test
    void theEverydayButtonsFitBesideTheSearchAndOpenTheirPages() {
        catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("everyday"), Set.of(), List.of(feature("everyday.clock")))),
                (key, fallback) -> fallback);
        for (float width : new float[] {427, 480, 960}) {
            SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
            AtomicInteger opened = new AtomicInteger();
            page.setSounds(() -> { });
            page.setKeys(() -> { });
            page.setStudio(opened::incrementAndGet);
            UiRoot root = open(page, width, 270);
            page.selectArea("everyday");
            root.layout();
            Rect studio = page.studioButton().bounds();
            assertTrue(studio.width() > 60 && studio.right() < page.keysButton().bounds().x(), width + ": " + studio);
            Component search = root.focusOrder().stream().filter(c -> c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.TextField)
                    .findFirst().orElseThrow();
            assertTrue(search.bounds().bottom() <= studio.y(), width + ": " + search.bounds() + " " + studio);
            var at = new PointerEvent(studio.centerX(), studio.centerY(), PointerEvent.LEFT, 0);
            root.pointerDown(at);
            root.pointerUp(at);
            assertEquals(1, opened.get());
        }
    }

    @Test
    void theBarNeverSqueezesTheSearchAndKeepsWhatFits() {
        // Letters as wide as in the Overhaul look (5) and in the game's font (6), at 854 x 480 and larger.
        for (float letter : new float[] {5, 6}) {
            for (float width : new float[] {427, 480, 960}) {
                String at = letter + " at " + width + ": ";
                SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
                page.setSounds(() -> { });
                page.setKeys(() -> { });
                page.setStudio(() -> { });
                page.setTour(() -> { });
                page.setHudEditor(() -> { });
                UiRoot root = new UiRoot(page.root(), new UiContext(new FixedWidthMeasurer(letter, 9), Themes.MODERN,
                        new AnimationClock(), new Clipboard.Memory()));
                root.resize(new Rect(0, 0, width, 270));
                barFits(root, page, at + "areas");
                assertTrue(root.focusOrder().contains(page.hudButton()), at);
                store.set(PEST_AT, 6L);
                page.root().relayout();
                barFits(root, page, at + "areas, changed");
                assertTrue(root.focusOrder().contains(page.changedButton()), at);
                assertTrue(root.focusOrder().contains(page.hudButton()), at);
                store.reset(PEST_AT);
                page.selectArea("garden");
                barFits(root, page, at + "an area");
                page.search("hud");
                barFits(root, page, at + "a search");
                assertTrue(root.focusOrder().contains(page.hudButton()), at);
            }
        }
    }

    @Test
    void recentStandsBesideChangedWhereNothingMakesWayForIt() {
        for (float letter : new float[] {5, 6}) {
            for (float width : new float[] {427, 480, 960}) {
                String at = letter + " at " + width;
                SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
                AtomicInteger opened = new AtomicInteger();
                page.setSounds(() -> { });
                page.setKeys(() -> { });
                page.setStudio(() -> { });
                page.setTour(() -> { });
                page.setHudEditor(() -> { });
                UiRoot root = new UiRoot(page.root(), new UiContext(new FixedWidthMeasurer(letter, 9), Themes.MODERN,
                        new AnimationClock(), new Clipboard.Memory()));
                root.resize(new Rect(0, 0, width, width / 16 * 9));
                root.layout();
                var before = List.copyOf(root.focusOrder());
                page.setRecent(opened::incrementAndGet);
                barFits(root, page, at);
                assertTrue(root.focusOrder().containsAll(before), at);
                if (width == 960) assertTrue(root.focusOrder().contains(page.recentButton()), at);
                page.search("missed alerts");
                barFits(root, page, at + " searched");
                click(root, page.recentButton());
                assertEquals(1, opened.get(), at);
                page.search("");
                page.selectArea("garden");
                root.layout();
                assertFalse(root.focusOrder().contains(page.recentButton()), at + ": only beside the list of areas");
            }
        }
    }

    private static void barFits(UiRoot root, SettingsPage page, String when) {
        root.layout();
        Component search = root.focusOrder().stream()
                .filter(c -> c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.TextField).findFirst().orElseThrow();
        List<Rect> buttons = java.util.stream.Stream.of(page.soundsButton(), page.keysButton(), page.studioButton(),
                page.hudButton(), page.tourButton(), page.changedButton(), page.recentButton(), page.undoButton())
                .filter(root.focusOrder()::contains).map(Component::bounds).toList();
        assertTrue(search.bounds().width() >= SettingsPage.LEAST_SEARCH, when + " " + search.bounds());
        for (int i = 0; i < buttons.size(); i++) {
            Rect foot = page.sheetBounds(), at = buttons.get(i);
            assertTrue(at.y() >= foot.bottom() - SheetFrame.FOOT && at.bottom() <= foot.bottom(), when + " " + at);
            assertTrue(at.x() >= foot.x() + SettingsPage.PAD && at.right() <= foot.right() - SettingsPage.PAD, when + " " + at);
            for (int j = 0; j < i; j++) {
                assertFalse(buttons.get(i).intersects(buttons.get(j)), when + " " + buttons);
            }
        }
    }

    private static List<String> painted(UiRoot root) {
        RecordingPainter painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private static boolean says(UiRoot root, String text) {
        return painted(root).stream().anyMatch(c -> c.contains(text));
    }

    @Test
    void changedSettingsAreListedAndGoBack() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        assertFalse(root.focusOrder().contains(page.changedButton()), "nothing to list yet");
        page.search("changed");
        assertTrue(says(root, "Nothing changed"));
        page.search("");
        store.set(PEST_AT, 6L);
        store.set(Setting.toggle("mining.f3.enabled", true), false);
        page.root().relayout();
        root.layout();
        assertTrue(root.focusOrder().contains(page.changedButton()));
        click(root, page.changedButton());
        assertEquals("changed", page.query());
        assertEquals(List.of("garden", "garden.pests.enabled", "garden.pests.alert_at", "mining", "mining.f3.enabled"),
                page.rows().stream().map(r -> r.setting() == null ? r.module() : r.setting().id().value()).toList());
        // Other words a player may use for it.
        for (String asked : List.of("what did i change", "changed settings", "modified")) {
            page.search(asked);
            assertEquals(5, page.rows().size(), asked);
        }
    }

    private SettingsPage withPresets(String query) {
        var presets = new io.github.maltenn.skyblockultimate.core.preset.Presets(store, modules, () -> { });
        presets.begin(false, problem -> { });
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, query);
        page.setPresets(presets);
        return page;
    }

    private static final Setting<Boolean> PLOTS = Setting.toggle("garden.pests.enabled", true);

    @Test
    void aPresetIsPickedForEverythingAndForAnArea() {
        for (float width : new float[] {640, 480, 427, 320}) {
            setUp();
            SettingsPage page = withPresets("Garden");
            UiRoot root = open(page, width, 270);
            var all = page.presetPicker(null);
            assertTrue(says(root, "How much the mod shows") || width < 480, "" + width);
            press(root, all.levels(), 2);
            assertEquals("everything", store.get(io.github.maltenn.skyblockultimate.core.preset.Presets.GLOBAL), "" + width);
            var garden = page.presetPicker("garden");
            press(root, garden.levels(), 0);
            assertFalse(store.get(PLOTS), "off switches the area off, " + width);
            assertTrue(says(root, "Only this area"), "" + width);
            page.undo();
            assertTrue(store.get(PLOTS));
            assertEquals("everything", store.get(io.github.maltenn.skyblockultimate.core.preset.Presets.GLOBAL));
            page.undo();
            assertEquals("balanced", store.get(io.github.maltenn.skyblockultimate.core.preset.Presets.GLOBAL));
            assertFalse(page.canUndo());
        }
    }

    /** Clicks the one of the levels with this number. */
    private static void press(UiRoot root, Segmented levels, int which) {
        root.render(new RecordingPainter());
        Rect b = levels.bounds();
        int count = levels.label().equals("Preset") ? 3 : 4;
        float[] at = which == 0 ? new float[] {b.x() + 4} : new float[] {b.right() - 4};
        assertTrue(which == 0 || which == count - 1);
        click(root, at[0], b.centerY());
    }

    @Test
    void whatThePlayerChangedIsCountedAndGoesBackToThePreset() {
        store.set(PEST_AT, 6L);
        store.set(CROPS, "wheat");
        SettingsPage page = withPresets("Garden");
        UiRoot root = open(page, 480, 270);
        var garden = page.presetPicker("garden");
        root.render(new RecordingPainter());
        assertTrue(says(root, "Reset 1"));
        click(root, garden.reset());
        assertEquals(4L, store.get(PEST_AT));
        assertEquals("wheat", store.get(CROPS), "the player's own words stay");
        page.undo();
        assertEquals(6L, store.get(PEST_AT));

        // For everything it asks first.
        var all = page.presetPicker(null);
        root.render(new RecordingPainter());
        click(root, all.reset());
        assertEquals(6L, store.get(PEST_AT));
        assertTrue(says(root, "Reset 1?"));
        click(root, page.presetPicker(null).reset());
        assertEquals(4L, store.get(PEST_AT));
        root.render(new RecordingPainter());
        assertFalse(says(root, "Reset "), "nothing left to put back");
    }

    @Test
    void theChoiceOfAPresetIsFoundAndNeverCoversItsName() {
        SettingsPage page = withPresets("");
        for (float width : new float[] {640, 480, 427, 320}) {
            UiRoot root = open(page, width, 270);
            for (String words : List.of("preset", "minimal", "everything")) {
                page.search(words);
                root.render(new RecordingPainter());
                var picker = page.presetPicker(null);
                assertNotNull(picker, words);
                assertFalse(says(root, "Nothing found"), words);
                Rect levels = picker.levels().bounds();
                assertTrue(levels.x() >= picker.bounds().x() && levels.right() <= picker.bounds().right(), width + " " + levels);
            }
            page.search("");
        }
    }

    @Test
    void aFeatureGoesBackToDefaultAsOneStep() {
        store.set(PEST_AT, 6L);
        store.set(PEST_ALERT, false);
        store.set(CROPS, "wheat");
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden");
        UiRoot root = open(page, 480, 270);
        Component contest = page.featureRow("garden.contest");
        root.layout();
        // The player's own text is never thrown away from outside: a click there opens the feature.
        click(root, contest.children().getFirst().bounds().x() - 10, contest.children().getFirst().bounds().centerY());
        assertEquals("wheat", store.get(CROPS));
        Component pests = page.featureRow("garden.pests");
        root.layout();
        Rect toggle = pests.children().getFirst().bounds();
        root.pointerMove(new PointerEvent(toggle.x() - 10, toggle.centerY(), -1, 0));
        assertTrue(says(root, "Put 2 changes back"));
        click(root, toggle.x() - 10, toggle.centerY());
        assertEquals(4L, store.get(PEST_AT));
        assertTrue(store.get(PEST_ALERT));
        page.undo();
        assertEquals(6L, store.get(PEST_AT));
        assertFalse(store.get(PEST_ALERT));
        assertFalse(page.canUndo());
    }

    /** A feature the kill switch holds off shows "off"; Undo must not store that as the player's choice. */
    @Test
    void undoPutsBackThePlayersOwnChoiceUnderARemoteSwitchOff() {
        Setting<Boolean> pests = Setting.toggle("garden.pests.enabled", true);
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        HudRuntime hud = new HudRuntime(new ValueRegistry(thread), new HudLayout(), new FixedWidthMeasurer(5, 9), Themes.MODERN,
                (owner, during, error) -> { }, thread);
        for (boolean chosen : new boolean[] {false, true}) {
            if (chosen) store.set(pests, true);
            store.override(pests, false);
            SettingsPage page = new SettingsPage(catalog, chosen ? new CardSwitches(store, hud, () -> { }) : store,
                    refreshed::incrementAndGet, "Garden");
            UiRoot root = open(page, 480, 270);
            click(root, find(root, Toggle.class, 0));
            page.undo();
            store.clearOverride(pests);
            assertTrue(store.get(pests), "the player never switched it off");
        }
    }

    @Test
    void longLinesTakeTwoAndLongChoicesOpenAsAList() {
        Setting<String> when = Setting.choice("long.one.when", "a", "a", "b", "c");
        Setting<Boolean> plain = Setting.toggle("long.one.plain", true);
        String line = "Says in chat when the last of the three things on the far side of the island is ready again.";
        catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("long"), Set.of(), List.of(feature("long.one", when, plain)))),
                (key, fallback) -> switch (key) {
                    case "setting.long.one.plain.desc" -> line;
                    case "choice.long.one.when.a", "choice.long.one.when.b", "choice.long.one.when.c" ->
                            "While casting, active or on cooldown";
                    default -> fallback;
                });
        for (float width : new float[] {320, 480, 960}) {
            SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "long.one");
            UiRoot root = open(page, width, 270);
            var out = new RecordingPainter();
            root.render(out);
            // The line is whole over its two rows, or cut only at the end of the second.
            var shown = out.calls.stream().filter(c -> c.startsWith("text ") && c.length() > 20 && line.contains(c.substring(5, 14))).toList();
            assertEquals(2, shown.size(), width + ": " + out.calls);
            Toggle toggle = toggle(page, "plain");
            Rect row = toggle.parent().bounds();
            assertEquals(SettingsPage.FEATURE_STEP + SettingsPage.LINE_STEP, row.height());
            assertEquals(row.centerY(), toggle.bounds().centerY(), 1.5f, "the switch stands in the middle");
        }
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "long.one");
        UiRoot root = open(page, 480, 270);
        assertTrue(root.focusOrder().stream().noneMatch(c -> c instanceof Segmented), "three long names do not fit a strip");
        Dropdown list = find(root, Dropdown.class, 0);
        assertTrue(list.bounds().right() <= page.list().bounds().right());
        click(root, list);
        assertTrue(list.isOpen());
    }

    @Test
    void undoingAWholeFeatureAlsoKeepsWhatAnotherSettingWrites() {
        store.set(THEME, "vanilla");
        store.set(ACCENT, "blue");
        // Like the look: choosing it writes other settings, here and in other features.
        store.set(PEST_AT, 6L);
        store.onChange(THEME, theme -> {
            store.set(OPACITY, theme.equals("vanilla") ? 100L : 92L);
            store.set(PEST_AT, theme.equals("vanilla") ? 8L : 4L);
        });
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "look");
        UiRoot root = open(page, 480, 270);
        Component look = page.featureRow("look.style");
        root.layout();
        Rect toggle = look.children().getFirst().bounds();
        click(root, toggle.x() - 10, toggle.centerY());
        assertEquals("modern", store.get(THEME));
        assertEquals(4L, store.get(PEST_AT));
        page.undo();
        assertEquals("vanilla", store.get(THEME));
        assertEquals("blue", store.get(ACCENT));
        assertEquals(92L, store.get(OPACITY), "the player had it at the default");
        assertEquals(6L, store.get(PEST_AT), "written by the look, in another feature");
    }

    private static final Setting<Long> COINS = Setting.wholeNumber("money.alert.coins", 100_000, 0, Long.MAX_VALUE);
    private static final Setting<Double> SHARE = Setting.number("money.alert.share", 0.5, 0, 2);
    private static final Setting<Long> AFTER = Setting.wholeNumber("money.alert.after", 3, 0, 8);

    private SettingsPage money(UiRoot[] root) {
        var modules = List.of(new ModuleDescriptor(Id.of("money"), Set.of(), List.of(
                feature("money.alert", COINS, SHARE, AFTER), feature("money.other", Setting.toggle("money.other.x", false)))));
        var page = new SettingsPage(new SettingsCatalog(modules, (key, fallback) -> fallback), store, refreshed::incrementAndGet, "");
        root[0] = open(page, 480, 270);
        page.openFeature("money.alert");
        root[0].render(new RecordingPainter());
        return page;
    }

    @Test
    void aLargeNumberIsTypedAndOnlyWhatIsANumberInRangeCounts() {
        var root = new UiRoot[1];
        money(root);
        TextField coins = find(root[0], TextField.class, 1);
        assertEquals("100000", coins.state().text());
        root[0].focus(coins);
        coins.setText("2500000");
        assertEquals(2_500_000L, store.get(COINS));
        for (String no : List.of("", "-", "-5", "99999999999999999999", "5-5")) {
            coins.setText(no);
            assertEquals(2_500_000L, store.get(COINS), "typed " + no);
        }
        root[0].key(new KeyEvent(Key.A, Modifiers.CTRL));
        "7k 0".codePoints().forEach(root[0]::typed);
        assertEquals("70", coins.state().text(), "letters do not get in");
        assertEquals(70L, store.get(COINS));
    }

    @Test
    void aFractionIsSetWithTheKeysAndUndoneInOneStep() {
        var root = new UiRoot[1];
        SettingsPage page = money(root);
        Slider share = find(root[0], Slider.class, 0);
        root[0].focus(share);
        root[0].key(key(Key.RIGHT));
        root[0].key(key(Key.RIGHT));
        assertEquals(0.54, store.get(SHARE), 1e-9, "a hundredth of the way each");
        click(root[0], page.undoButton());
        assertEquals(0.5, store.get(SHARE), 1e-9);
        assertFalse(page.canUndo());
    }

    @Test
    void aCutLineUnfoldsUnderThePointerAndTheKeyboard() {
        Setting<Boolean> notes = Setting.toggle("shop.sale.notes", true);
        String line = "Every offer that is cheaper than the usual price of the last three days, with the name of the seller "
                + "and the time that is left";
        catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("shop"), Set.of(), List.of(feature("shop.sale", notes)))),
                (key, fallback) -> key.endsWith("notes.desc") ? line : fallback);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "shop");
        UiRoot root = open(page, 320, 270);
        root.pointerMove(new PointerEvent(1, 1, -1, 0));
        assertFalse(says(root, "time that is left"), "cut while nobody asks");
        Component row = control(page, "Notes");
        root.pointerMove(new PointerEvent(rowOf(row).x() + 30, row.bounds().centerY(), -1, 0));
        assertTrue(says(root, "left"), painted(root).toString());
        root.pointerMove(new PointerEvent(1, 1, -1, 0));
        assertFalse(says(root, "left"));
        root.focus(row);
        root.key(key(Key.UP));
        root.key(key(Key.DOWN));
        assertTrue(says(root, "left"), "also for the keyboard");
    }

    @Test
    void deletePutsTheFocusedSettingBack() {
        store.set(PEST_ALERT, false);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden.pests");
        UiRoot root = open(page, 480, 270);
        control(page, "Alert").requestFocus();
        root.key(key(Key.DELETE));
        assertTrue(store.get(PEST_ALERT));
    }

    @Test
    void theFeatureSaysWhyItsSettingsAreGrey() {
        store.set(Setting.toggle("garden.pests.enabled", true), false);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "garden.pests");
        UiRoot root = open(page, 480, 270);
        assertTrue(says(root, "Off. Turn it on"));
        store.set(Setting.toggle("garden.pests.enabled", true), true);
        page.root().relayout();
        assertTrue(says(root, "Pests alive and the next spray"));
    }

    @Test
    void aTypedNumberSaysWhatFits() {
        Setting<Long> coins = Setting.wholeNumber("shop.sale.coins", 500, 100, 5000);
        catalog = new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("shop"), Set.of(), List.of(feature("shop.sale", coins)))),
                (key, fallback) -> fallback);
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "shop");
        UiRoot root = open(page, 480, 270);
        assertTrue(says(root, "100 to 5,000"));
        TextField field = (TextField) control(page, "Coins");
        field.requestFocus();
        root.typed('0');
        assertEquals(5000L, store.get(coins));
        root.typed('0');
        assertEquals(5000L, store.get(coins), "50000 does not fit");
        assertTrue(says(root, "Not set: type a number, 100 to 5,000"));
        root.focus(null);
        assertEquals("5000", field.state().text(), "the field shows the number that counts");
    }

    @Test
    void theHudEditorIsOneClickAway() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        AtomicInteger opened = new AtomicInteger();
        page.setHudEditor(opened::incrementAndGet);
        UiRoot root = open(page, 480, 270);
        click(root, page.hudButton());
        assertEquals(1, opened.get());
        page.search("move hud");
        root.layout();
        assertTrue(root.focusOrder().contains(page.hudButton()));
        page.search("pests");
        root.layout();
        assertFalse(root.focusOrder().contains(page.hudButton()));
    }
    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        for (String search : List.of("", "look", "pests")) {
            WithoutMouse.check(open(new SettingsPage(catalog, store, refreshed::incrementAndGet, search), 640, 360));
        }
    }

    @Test
    void leftGoesFromAnOptionToItsFeatureAndToItsArea() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        root.focus(page.areaRow("garden"));
        root.key(key(Key.RIGHT));
        root.render(new RecordingPainter());
        assertEquals("garden", page.area());
        root.focus(page.featureRow("garden.pests"));
        root.key(key(Key.RIGHT));
        root.render(new RecordingPainter());
        assertEquals("garden.pests", page.openFeature());
        Component alert = control(page, "Alert");
        root.focus(alert);
        assertSame(alert, root.focused());
        root.key(key(Key.LEFT));
        root.render(new RecordingPainter());
        assertNull(page.openFeature());
        assertSame(page.featureRow("garden.pests"), root.focused().parent(), "on its switch");
        root.key(key(Key.LEFT));
        root.render(new RecordingPainter());
        assertNull(page.area());
        assertSame(page.areaRow("garden"), root.focused());
        root.key(key(Key.LEFT));
        assertNull(page.area(), "a closed area stays closed");
    }

    @Test
    void theKeysOpenTheFineTuningAndLeaveIt() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        page.openFeature("big.tuned");
        root.render(new RecordingPainter());
        int closed = page.list().count();
        Component more = null;
        for (int i = 0; i < closed; i++) if ("collapsed".equals(page.list().row(i).valueText()) && page.list().row(i).label().contains("ore")) more = page.list().row(i);
        assertNotNull(more);
        root.focus(more);
        root.key(key(Key.ENTER));
        root.render(new RecordingPainter());
        assertTrue(page.showsMore());
        assertTrue(page.list().count() > closed);
        assertEquals("expanded", root.focused().valueText(), "the keyboard stays on the row");
        root.key(key(Key.LEFT));
        root.render(new RecordingPainter());
        assertFalse(page.showsMore());
        assertEquals("big.tuned", page.openFeature());
        root.key(key(Key.LEFT));
        root.render(new RecordingPainter());
        assertNull(page.openFeature());
        assertSame(page.featureRow("big.tuned"), root.focused().parent(), "on its switch");
    }

    @Test
    void theTabsUnderTheTitleOpenTheAreas() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        var tabs = page.root().children().stream().filter(c -> c instanceof TabRow).map(c -> (TabRow) c).findFirst().orElseThrow();
        assertEquals(-1, tabs.open(), "the plain list of areas");
        assertTrue(says(root, "Settings"));
        int garden = tabs.tabs().indexOf(page.areaRow("garden").label());
        Rect at = tabs.tab(garden);
        click(root, at.centerX(), at.centerY());
        root.layout();
        assertEquals("garden", page.area());
        assertEquals(garden, tabs.open());
        page.search("pests");
        root.layout();
        assertEquals(-1, tabs.open(), "results are from everywhere");
        root.resize(new Rect(0, 0, 427, 240));
        root.layout();
        assertFalse(page.root().children().contains(tabs), "a low window keeps the room for its rows");
    }

    @Test
    void theCloseButtonWorksWithPointerAndKeys() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        var closed = new AtomicInteger();
        page.onClose(closed::incrementAndGet);
        UiRoot root = open(page, 480, 270);
        click(root, page.closeButton());
        root.focus(page.closeButton());
        root.key(key(Key.ENTER));
        assertEquals(2, closed.get());
        Component x = page.closeButton();
        root.pointerDown(new PointerEvent(x.bounds().centerX(), x.bounds().centerY(), PointerEvent.RIGHT, 0));
        assertEquals(2, closed.get(), "only the left button");
        // It closes on the release, so nothing behind the screen gets half a click.
        root.pointerDown(new PointerEvent(x.bounds().centerX(), x.bounds().centerY(), PointerEvent.LEFT, 0));
        assertEquals(2, closed.get());
        root.pointerUp(new PointerEvent(x.bounds().x() - 30, x.bounds().centerY(), PointerEvent.LEFT, 0));
        assertEquals(2, closed.get(), "let go beside it");
    }

    @Test
    void openingAnAreaNearTheFootGlidesItUp() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 200);
        root.render(new RecordingPainter());
        clock.setReducedMotion(false);
        page.toggleArea("mining");
        float before = page.list().scroll();
        for (int i = 0; i < 4; i++) {
            clock.advanceMillis(16);
            root.render(new RecordingPainter());
        }
        float between = page.list().scroll();
        for (int i = 0; i < 60; i++) {
            clock.advanceMillis(16);
            root.render(new RecordingPainter());
        }
        assertFalse(page.animating());
        float after = page.list().scroll();
        assertTrue(after > before && between > before && between < after, before + ", " + between + ", " + after);
        assertTrue(page.areaRow("mining").bounds().y() < page.list().bounds().y() + 40, "its name is at the top");
        assertEquals(after, page.list().scroll(), "and in view already");
    }

    @Test
    void anUnknownNameOpensNothing() {
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = open(page, 480, 270);
        page.selectArea("kitchen");
        page.openFeature("garden.sprinklers");
        page.openFeature("garden.visitors"); // it has a switch and nothing else
        root.render(new RecordingPainter());
        assertNull(page.area());
        assertNull(page.openFeature());
        assertNull(page.areaRow("kitchen"));
        page.selectArea("garden");
        assertNull(page.featureRow("mining.f1"), "in another area");
    }
}
