package io.github.maltenn.skyblockultimate.core.ui.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The bar, the tabs and the foot that every full screen shares. */
class SheetFrameTest {
    private final CloseButton close = new CloseButton();
    private final SheetFrame frame = new SheetFrame(close);
    private final TextField search = new TextField("Search", new TextEditState(), text -> { });

    private static UiContext context(Theme theme) {
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        return new UiContext(new FixedWidthMeasurer(5, 9), theme, clock, new Clipboard.Memory());
    }

    private List<String> paint(UiContext ctx) {
        var list = new DrawList();
        frame.paint(list, ctx);
        var painter = new RecordingPainter();
        list.replay(painter);
        return painter.calls;
    }

    @Test
    void theBarKeepsTheTitleTheSearchAndTheCrossApartAtEverySize() {
        for (Theme theme : List.of(Themes.MODERN, Themes.LITE, Themes.VANILLA)) {
            var ctx = context(theme);
            for (float width : new float[] {960, 427, 320, 240}) {
                Rect sheet = SheetFrame.centred(new Rect(0, 0, width, 240), 460, 250);
                assertEquals(228, sheet.height());
                frame.place(sheet, null, true, ctx);
                frame.bar("Collection log", "112/542", search, List.of(), ctx);
                Rect field = search.bounds(), cross = close.bounds();
                assertTrue(field.width() >= 60 && field.right() <= cross.x() && cross.right() <= sheet.right(), width + " " + field);
                assertTrue(field.bottom() <= sheet.y() + SheetFrame.BAR && cross.bottom() <= sheet.y() + SheetFrame.BAR);
                var calls = paint(ctx);
                String title = calls.stream().filter(c -> c.startsWith("text ")).findFirst().orElseThrow();
                assertTrue(title.contains("Collection log") || title.contains("…"), title);
            }
        }
    }

    @Test
    void theCountLeavesWholePartsWhereThereIsNoRoom() {
        var ctx = context(Themes.MODERN);
        frame.place(new Rect(0, 0, 280, 200), null, false, ctx);
        frame.bar("Storage", "20 pages · 310 free · 1 never opened", search, List.of(), ctx);
        String all = String.join("\n", paint(ctx));
        assertTrue(all.contains("20 pages") && !all.contains("never"), all);
        frame.bar("Storage", "", search, List.of(), ctx);
        assertFalse(String.join("\n", paint(ctx)).contains("20 pages"));
    }

    @Test
    void theFootHasTheMainActionLastAndDeleteRightOfTheGap() {
        var ctx = context(Themes.MODERN);
        var create = new Button("New", () -> { });
        var copy = new Button("Copy code", () -> { });
        var delete = new Button("Delete", () -> { });
        var main = new Button("Save this look", () -> { }).primary();
        for (float width : new float[] {460, 304, 240}) {
            frame.place(new Rect(10, 10, width, 200), null, true, ctx);
            frame.foot(List.of(create, copy), delete, main, ctx);
            Rect foot = frame.foot();
            assertEquals(18, create.bounds().x());
            assertEquals(foot.right() - SheetFrame.PAD, main.bounds().right());
            var row = List.of(create, copy, delete, main);
            for (int i = 0; i < row.size(); i++) {
                Rect at = row.get(i).bounds();
                assertTrue(at.y() >= foot.y() && at.bottom() <= foot.bottom(), width + " " + at);
                if (i > 0) assertTrue(row.get(i - 1).bounds().right() <= at.x(), width + " " + at);
            }
            assertTrue(frame.between().x() >= copy.bounds().right() && frame.between().right() <= delete.bounds().x());
            assertTrue(frame.body().bottom() <= foot.y());
        }
        Rect asked = delete.bounds();
        delete.setText("Sure?");
        frame.foot(List.of(create, copy), delete, null, ctx);
        assertTrue(asked.width() >= 40, "still under the pointer when it asks");
    }

    @Test
    void aWindowOfNoSizeIsNoError() {
        var ctx = context(Themes.MODERN);
        for (float size : new float[] {1, 10, 30}) {
            frame.place(SheetFrame.centred(new Rect(0, 0, size, size), 460, 250), null, true, ctx);
            frame.bar("Title", "1", search, List.of(), ctx);
            frame.body();
            paint(ctx);
        }
    }

    @Test
    void onlyTheDeepLooksHaveLightFromAbove() {
        for (Theme theme : List.of(Themes.MODERN, Themes.LITE, Themes.VANILLA)) {
            assertTrue(theme.number(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.SHEET_DEPTH, 0) > 0,
                    "a sheet lies over the world in every look");
        }
        assertTrue(Themes.MODERN.color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.SHEET_LIGHT) != 0);
        assertEquals(0, Themes.VANILLA.color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.SHEET_LIGHT));
    }

    @Test
    void tabsOpenWithAClickAndTheArrowKeysAndTheOpenOneIsInView() {
        var opened = new ArrayList<Integer>();
        var names = List.of("All", "Farming", "Mining", "Fishing", "Combat", "Foraging", "Everyday");
        var tabs = new TabRow("Areas", names, 0, opened::add);
        var root = new UiRoot(tabs, context(Themes.MODERN));
        root.resize(new Rect(0, 0, 120, 20));
        root.render(new RecordingPainter());
        assertEquals("Areas", tabs.label());
        assertEquals("All", tabs.valueText());
        Rect second = tabs.tab(1);
        root.pointerDown(new PointerEvent(second.centerX(), 8, PointerEvent.LEFT, 0));
        assertEquals(List.of(1), opened);
        assertEquals(1, tabs.open());
        root.focus(tabs);
        for (int i = 0; i < 9; i++) root.key(new KeyEvent(Key.RIGHT, 0));
        root.render(new RecordingPainter());
        assertEquals("Everyday", tabs.valueText());
        Rect last = tabs.tab(6);
        assertTrue(last.x() >= 0 && last.right() <= 120, "the row moved to it: " + last);
        assertTrue(tabs.tab(0).right() < 0);
        // Only whole names; the arrow at the left end opens the next one there.
        var calls = new RecordingPainter();
        root.render(calls);
        root.pointerDown(new PointerEvent(3, 8, PointerEvent.LEFT, 0));
        assertTrue(tabs.open() < 6 && tabs.tab(tabs.open()).x() >= 0, "the arrow goes back: " + tabs.valueText());
        opened.removeLast();
        tabs.show(-1);
        assertEquals("", tabs.valueText());
        assertEquals(List.of(1, 2, 3, 4, 5, 6), opened, "showing tells nobody");
    }
}
