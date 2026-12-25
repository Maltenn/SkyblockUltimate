package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Label;
import io.github.maltenn.skyblockultimate.core.ui.widget.Panel;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class WidgetTest {
    private final Clipboard.Memory clipboard = new Clipboard.Memory();
    private final UiContext ctx = new UiContext(new FixedWidthMeasurer(), Themes.VANILLA, new AnimationClock(), clipboard);

    private static KeyEvent key(Key k) {
        return new KeyEvent(k, Modifiers.NONE);
    }

    private static KeyEvent key(Key k, int mods) {
        return new KeyEvent(k, mods);
    }

    @Test
    void tabMovesFocusInTreeOrderAndKeysReachTheFocused() {
        AtomicInteger clicks = new AtomicInteger();
        List<Boolean> toggled = new ArrayList<>();
        Button button = new Button("Go", clicks::incrementAndGet);
        Toggle toggle = new Toggle("Enabled", false, toggled::add);
        Slider slider = new Slider("Size", 0, 10, 1, 5, v -> { });
        Panel panel = Panel.column().padding(Insets.all(4)).add(new Label("Title")).add(button).add(toggle).add(slider);
        UiRoot root = new UiRoot(panel, ctx);
        root.resize(new Rect(0, 0, 200, 200));
        root.render(new RecordingPainter());

        assertEquals(List.of(button, toggle, slider), root.focusOrder());
        root.key(key(Key.TAB));
        assertSame(button, root.focused());
        root.key(key(Key.ENTER));
        assertEquals(1, clicks.get());
        root.key(key(Key.TAB));
        root.key(key(Key.SPACE));
        assertEquals(List.of(true), toggled);
        assertEquals("on", toggle.valueText());
        root.key(key(Key.TAB));
        root.key(key(Key.RIGHT, Modifiers.SHIFT));
        assertEquals(10, slider.value());
        root.key(key(Key.TAB, Modifiers.SHIFT));
        assertSame(toggle, root.focused());
    }

    @Test
    void buttonFiresOnlyWhenReleasedInside() {
        AtomicInteger clicks = new AtomicInteger();
        Button button = new Button("Go", clicks::incrementAndGet);
        UiRoot root = new UiRoot(Panel.column().add(button), ctx);
        root.resize(new Rect(0, 0, 100, 100));
        root.render(new RecordingPainter());
        Rect b = button.bounds();
        root.pointerDown(new PointerEvent(b.x() + 1, b.y() + 1, 0, 0));
        root.pointerUp(new PointerEvent(b.x() + 1, b.y() + 1, 0, 0));
        root.pointerDown(new PointerEvent(b.x() + 1, b.y() + 1, 0, 0));
        root.pointerUp(new PointerEvent(500, 500, 0, 0));
        assertEquals(1, clicks.get());
        button.setEnabled(false);
        root.pointerDown(new PointerEvent(b.x() + 1, b.y() + 1, 0, 0));
        root.pointerUp(new PointerEvent(b.x() + 1, b.y() + 1, 0, 0));
        assertEquals(1, clicks.get());
    }

    @Test
    void sliderDragsAndSnapsToSteps() {
        Slider slider = new Slider("s", 0, 1, 0.25, 0, v -> { });
        UiRoot root = new UiRoot(Panel.column().gap(0).add(slider), ctx);
        root.resize(new Rect(0, 0, 100, 50));
        root.render(new RecordingPainter());
        Rect b = slider.bounds();
        root.pointerDown(new PointerEvent(b.x() + b.width() * 0.3f, b.y() + 1, 0, 0));
        assertEquals(0.25, slider.value());
        root.pointerMove(new PointerEvent(b.x() + b.width() * 0.9f, b.y() + 1, 0, 0));
        assertEquals(1.0, slider.value());
        root.pointerUp(new PointerEvent(0, 0, 0, 0));
    }

    @Test
    void drawListIsRecordedOnlyAfterChanges() {
        Toggle toggle = new Toggle("t", false, v -> { });
        UiRoot root = new UiRoot(Panel.column().add(toggle), ctx);
        root.resize(new Rect(0, 0, 100, 50));
        root.render(new RecordingPainter());
        root.render(new RecordingPainter());
        assertEquals(1, root.paintCount());
        root.focus(toggle);
        root.key(key(Key.SPACE));
        root.render(new RecordingPainter());
        assertEquals(2, root.paintCount());
        // The knob animates, so frames keep recording until it stops, then stop again.
        for (int i = 0; i < 30; i++) {
            ctx.clock().advanceMillis(16);
            root.render(new RecordingPainter());
        }
        int settled = root.paintCount();
        root.render(new RecordingPainter());
        assertEquals(settled, root.paintCount());
        assertFalse(toggle.animating());
    }

    @Test
    void textEditingHandlesWordsSelectionAndClipboard() {
        TextEditState s = new TextEditState();
        s.insert("hello brave world");
        s.key(key(Key.LEFT, Modifiers.CTRL), clipboard);
        assertEquals(12, s.caret());
        s.key(key(Key.LEFT, Modifiers.CTRL | Modifiers.SHIFT), clipboard);
        assertEquals("brave ", s.selectedText());
        s.key(key(Key.X, Modifiers.CTRL), clipboard);
        assertEquals("hello world", s.text());
        assertEquals("brave ", clipboard.get());
        s.key(key(Key.END), clipboard);
        s.key(key(Key.V, Modifiers.CTRL), clipboard);
        assertEquals("hello worldbrave ", s.text());
        s.key(key(Key.BACKSPACE, Modifiers.CTRL), clipboard);
        assertEquals("hello ", s.text());
        s.key(key(Key.A, Modifiers.CTRL), clipboard);
        s.typed('x');
        assertEquals("x", s.text());
    }

    @Test
    void textEditingRespectsLimitsAndSurrogates() {
        TextEditState s = new TextEditState(5, cp -> cp != '§');
        s.insert("ab§c😀def");
        assertEquals("abc😀", s.text());
        s.key(key(Key.BACKSPACE), clipboard);
        assertEquals("abc", s.text());
        s.key(key(Key.HOME), clipboard);
        s.key(key(Key.DELETE), clipboard);
        assertEquals("bc", s.text());
    }

    @Test
    void aSavedTextOverTheLimitCanOnlyShrink() {
        TextEditState s = new TextEditState(5, cp -> true);
        s.setText("abcdefgh");
        s.typed('x');
        assertEquals("abcdefgh", s.text());
        s.key(key(Key.BACKSPACE), clipboard);
        assertEquals("abcdefg", s.text());
        s.key(key(Key.HOME), clipboard);
        s.key(key(Key.DELETE), clipboard);
        assertEquals("bcdefg", s.text());
        s.key(key(Key.A, Modifiers.CTRL), clipboard);
        s.insert("123456");
        assertEquals("12345", s.text());
    }

    @Test
    void textFieldTakesTypedCharacters() {
        List<String> changes = new ArrayList<>();
        TextField field = new TextField("Search", new TextEditState(), changes::add);
        UiRoot root = new UiRoot(Panel.column().add(field), ctx);
        root.resize(new Rect(0, 0, 200, 50));
        root.render(new RecordingPainter());
        root.pointerDown(new PointerEvent(field.bounds().x() + 2, field.bounds().y() + 2, 0, 0));
        root.pointerUp(new PointerEvent(field.bounds().x() + 2, field.bounds().y() + 2, 0, 0));
        assertSame(field, root.focused());
        root.typed('h');
        root.typed('i');
        root.key(key(Key.BACKSPACE));
        assertEquals(List.of("h", "hi", "h"), changes);
        assertTrue(root.key(key(Key.TAB)));
    }

    @Test
    void aLongTextReadsFromItsStartWhenNobodyTypesInIt() {
        TextField field = new TextField("Command", new TextEditState(), ignored -> { });
        TextField number = new TextField("Coins", new TextEditState(), ignored -> { }).number();
        UiRoot root = new UiRoot(Panel.column().add(field).add(number), ctx);
        root.resize(new Rect(0, 0, 90, 60));
        field.setText("first word and then very much more text that ends with last");
        number.setText("1000000");
        root.focus(field);
        var typing = new RecordingPainter();
        root.render(typing);
        root.focus(number);
        var resting = new RecordingPainter();
        root.render(resting);
        assertFalse(typing.calls.stream().anyMatch(c -> c.contains("…")));
        assertTrue(typing.calls.stream().anyMatch(c -> c.contains("1,000,000")));
        assertTrue(resting.calls.stream().anyMatch(c -> c.contains("first") && !c.contains("last")));
        assertTrue(resting.calls.stream().anyMatch(c -> c.contains("…")));
        assertTrue(resting.calls.stream().anyMatch(c -> c.contains("1000000")));
        assertEquals("1000000", number.valueText());
        assertEquals("19.8", TextField.grouped("19.8"));
        assertEquals("0123", TextField.grouped("0123"));
    }

    @Test
    void scrollListCreatesOnlyVisibleRows() {
        AtomicInteger created = new AtomicInteger();
        ScrollList list = new ScrollList(10_000, 10, i -> {
            created.incrementAndGet();
            return new Label("row " + i);
        });
        UiRoot root = new UiRoot(Panel.column().gap(0).add(list), ctx);
        root.resize(new Rect(0, 0, 200, 100));
        root.render(new RecordingPainter());
        assertEquals(0, list.firstVisible());
        assertEquals(10, list.endVisible());
        assertEquals(10, created.get());

        list.scrollTo(5_000);
        assertEquals(500, list.firstVisible());
        assertTrue(list.liveRows() <= 20, "live rows " + list.liveRows());
        list.scrollTo(1e9f);
        assertEquals(10_000 * 10 - 100, list.scroll());
        assertTrue(created.get() < 40, "created " + created.get());
        list.reveal(3);
        assertEquals(30, list.scroll());
    }

    @Test
    void aNumberCanBeTypedOnASlider() {
        Slider slider = new Slider("s", 10, 60, 1, 30, v -> { }).showValue();
        UiRoot root = new UiRoot(Panel.column().gap(0).add(slider), ctx);
        root.resize(new Rect(0, 0, 200, 50));
        root.render(new RecordingPainter());
        // A click on the number waits for a new one and changes nothing.
        Rect b = slider.bounds();
        root.pointerDown(new PointerEvent(b.right() - 2, b.centerY(), PointerEvent.LEFT, 0));
        root.pointerMove(new PointerEvent(b.right() - 40, b.centerY(), PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(b.right() - 40, b.centerY(), PointerEvent.LEFT, 0));
        assertEquals(30, slider.value());
        root.typed('4');
        assertEquals(30, slider.value(), "4 is too small, more digits may come");
        assertEquals("4", slider.valueText());
        root.typed('5');
        assertEquals(45, slider.value());
        root.typed('0');
        assertEquals(60, slider.value(), "450 is past the end");
        root.key(key(Key.BACKSPACE));
        root.key(key(Key.ENTER));
        assertEquals("60", slider.valueText(), "what does not fit is dropped");
        root.key(key(Key.LEFT));
        assertEquals(59, slider.value());
    }

    private static PointerEvent left(float x, float y) {
        return new PointerEvent(x, y, PointerEvent.LEFT, Modifiers.NONE);
    }

    private UiRoot show(io.github.maltenn.skyblockultimate.core.ui.widget.Component c, float width, float height) {
        UiRoot root = new UiRoot(Panel.column().gap(0).add(c), ctx);
        root.resize(new Rect(0, 0, width, height));
        root.render(new RecordingPainter());
        return root;
    }

    /** The clock takes a tenth of a second at a time at most. */
    private void pass(double ms) {
        for (double left = ms; left > 0; left -= 100) ctx.clock().advanceMillis(left);
    }

    @Test
    void theScrollbarIsDraggedAndAClickBesideItJumps() {
        var pressed = new AtomicInteger();
        ScrollList list = new ScrollList(100, 10, i -> new Button("row " + i, pressed::incrementAndGet));
        UiRoot root = show(list, 200, 100);
        root.pointerMove(left(196, 50));
        root.pointerDown(left(196, 50)); // the strip under the thumb: its middle comes here
        assertEquals(450, list.scroll(), 1);
        root.pointerMove(left(196, 71)); // a quarter of the way the thumb can go
        assertEquals(675, list.scroll(), 1);
        root.pointerMove(left(20, 5000));
        assertEquals(900, list.scroll(), "held at the end, also with the pointer elsewhere");
        root.pointerUp(left(20, 5000));
        root.pointerMove(left(196, 10));
        assertEquals(900, list.scroll(), "let go");
        root.pointerDown(left(196, 95)); // on the thumb: it stays under the pointer
        assertEquals(900, list.scroll());
        root.pointerUp(left(196, 95));
        assertEquals(0, pressed.get(), "no row under the bar was pressed");
        root.pointerDown(left(100, 5));
        root.pointerUp(left(100, 5));
        assertEquals(1, pressed.get());
    }

    @Test
    void aListThatFitsHasNoScrollbarAndItsRowsTakeTheWholeWidth() {
        var pressed = new AtomicInteger();
        ScrollList list = new ScrollList(3, 10, i -> new Button("row " + i, pressed::incrementAndGet));
        UiRoot root = show(list, 200, 100);
        root.pointerMove(left(196, 5));
        assertFalse(list.scrollbarShown());
        root.pointerDown(left(196, 5));
        root.pointerUp(left(196, 5));
        assertEquals(1, pressed.get());
        assertFalse(root.scroll(50, 5, -3));
        assertEquals(0, list.scroll());
    }

    @Test
    void theScrollbarFadesAfterTheWheel() {
        ScrollList list = new ScrollList(100, 10, i -> new Label("row " + i));
        UiRoot root = show(list, 200, 100);
        root.pointerMove(left(-5, -5));
        pass(5000);
        root.scroll(50, 5, -3);
        assertEquals(30, list.scroll());
        java.util.function.Supplier<Integer> bar = () -> {
            var painter = new RecordingPainter();
            list.repaint();
            root.render(painter);
            return painter.calls.stream().filter(c -> c.matches("fill 197,\\S+ 2x16 .*"))
                    .map(c -> Integer.parseInt(c.substring(c.indexOf('#') + 1, c.indexOf('#') + 3), 16)).findFirst().orElse(0);
        };
        int full = bar.get();
        assertTrue(full > 0);
        pass(640);
        int half = bar.get();
        assertTrue(half > 0 && half < full, half + " of " + full);
        pass(100);
        assertEquals(0, bar.get());
    }

    @Test
    void pageKeysGoAViewAtATime() {
        ScrollList list = new ScrollList(100, 10, i -> new Label("row " + i));
        show(list, 200, 100);
        list.onKey(key(Key.PAGE_DOWN));
        list.onKey(key(Key.PAGE_DOWN));
        assertEquals(200, list.scroll());
        list.onKey(key(Key.PAGE_UP));
        assertEquals(100, list.scroll());
        assertFalse(list.onKey(key(Key.LEFT)));
    }

    private Dropdown months(List<String> picked, boolean enabled) {
        var all = java.util.stream.IntStream.range(0, 12).mapToObj(i -> "m" + i).toList();
        var out = new Dropdown("Month", all, String::toUpperCase, "m1", picked::add);
        out.setEnabled(enabled);
        return out;
    }

    @Test
    void theMenuIsUsedWithTheKeysAlone() {
        var picked = new ArrayList<String>();
        Dropdown month = months(picked, true);
        UiRoot root = show(month, 300, 400);
        root.focus(month);
        root.key(key(Key.RIGHT));
        root.key(key(Key.LEFT));
        assertEquals(List.of("m2", "m1"), picked, "without opening it");
        picked.clear();
        root.key(key(Key.ENTER));
        assertTrue(month.isOpen());
        assertEquals("M1", month.menu().valueText(), "it opens on the value there is");
        root.key(key(Key.DOWN));
        root.key(key(Key.DOWN));
        root.key(key(Key.UP));
        assertEquals("M2", month.menu().valueText());
        root.key(key(Key.END));
        root.key(key(Key.DOWN));
        assertEquals("M11", month.menu().valueText());
        root.key(key(Key.HOME));
        root.key(key(Key.UP));
        assertEquals("M0", month.menu().valueText());
        assertTrue(picked.isEmpty(), "looking changes nothing");
        root.key(key(Key.TAB));
        assertFalse(month.isOpen());
        assertEquals("m1", month.value());
        root.focus(month);
        root.key(key(Key.SPACE));
        root.key(key(Key.DOWN));
        root.key(key(Key.ENTER));
        assertFalse(month.isOpen());
        assertEquals(List.of("m2"), picked);
        root.key(key(Key.LEFT));
        root.key(key(Key.LEFT));
        root.key(key(Key.LEFT));
        assertEquals(List.of("m2", "m1", "m0"), picked, "the first one is the end");
    }

    @Test
    void aMenuCutByTheScreenScrollsToEveryOption() {
        var picked = new ArrayList<String>();
        Dropdown month = months(picked, true);
        UiRoot root = show(month, 300, 100);
        month.open();
        var menu = (Dropdown.Menu) month.menu();
        assertEquals(12, menu.count());
        assertTrue(menu.bounds().bottom() <= 100 && menu.bounds().y() >= 0, menu.bounds().toString());
        assertTrue(menu.option(11).y() > menu.bounds().bottom());
        for (int i = 0; i < 20; i++) root.scroll(menu.bounds().centerX(), menu.bounds().centerY(), -1);
        assertTrue(menu.option(11).bottom() <= menu.bounds().bottom(), menu.option(11).toString());
        Rect last = menu.option(11);
        root.pointerMove(left(last.centerX(), last.centerY()));
        assertEquals("M11", menu.valueText());
        root.pointerDown(left(last.centerX(), last.centerY()));
        root.pointerUp(left(last.centerX(), last.centerY()));
        assertEquals(List.of("m11"), picked);
        assertFalse(month.isOpen());
        month.open();
        menu = (Dropdown.Menu) month.menu();
        assertTrue(menu.option(11).bottom() <= menu.bounds().bottom(), "it opens with the value in sight");
        root.key(key(Key.HOME));
        assertTrue(menu.option(0).y() >= menu.bounds().y(), "and follows the keys");
    }

    @Test
    void aMenuThatUnrollsStartsAtItsControl() {
        Dropdown month = months(new ArrayList<>(), true);
        UiRoot root = show(month, 300, 400);
        month.open();
        Rect whole = month.menu().bounds();
        var first = new RecordingPainter();
        root.render(first);
        String clip = first.calls.stream().filter(c -> c.startsWith("clip ")).reduce((a, b) -> b).orElseThrow();
        assertTrue(Float.parseFloat(clip.split("x")[1]) < whole.height() / 2, clip);
        pass(1000);
        var last = new RecordingPainter();
        root.render(last);
        String open = last.calls.stream().filter(c -> c.startsWith("clip ")).reduce((a, b) -> b).orElseThrow();
        assertEquals(12 * ((Dropdown.Menu) month.menu()).option(0).height(), Float.parseFloat(open.split("x")[1]), 0.5, "every option shows");
    }

    @Test
    void aControlThatIsOffDoesNothing() {
        var picked = new ArrayList<String>();
        Dropdown month = months(picked, false);
        UiRoot root = show(month, 300, 400);
        root.pointerDown(left(month.bounds().centerX(), month.bounds().centerY()));
        root.pointerUp(left(month.bounds().centerX(), month.bounds().centerY()));
        month.onKey(key(Key.RIGHT));
        month.open();
        assertFalse(month.isOpen());
        assertTrue(picked.isEmpty());
    }

    @Test
    void aSwitchSetFromElsewhereShowsItWithoutCallingBack() {
        var calls = new ArrayList<Boolean>();
        Toggle toggle = new Toggle("Alerts", false, calls::add);
        UiRoot root = show(toggle, 200, 40);
        toggle.setOn(true);
        assertEquals("on", toggle.valueText());
        assertTrue(calls.isEmpty());
        root.focus(toggle);
        root.key(key(Key.SPACE));
        assertEquals(List.of(false), calls);
        assertEquals("off", toggle.valueText());
    }

    @Test
    void theSwitchOfTheDefaultLookShowsItsStateBySideAndColour() {
        ctx.clock().setReducedMotion(true);
        Toggle toggle = new Toggle("Alerts", false, on -> { });
        UiRoot root = new UiRoot(toggle, new UiContext(ctx.measurer(), Themes.blocky(Themes.MODERN), ctx.clock(), clipboard));
        root.resize(new Rect(0, 0, 200, 16));
        java.util.function.Supplier<List<String>> calls = () -> {
            var painter = new RecordingPainter();
            root.render(painter);
            return painter.calls;
        };
        var knob = (java.util.function.Function<List<String>, Float>) all -> all.stream().filter(c -> c.startsWith("stroke ")).findFirst()
                .map(c -> Float.parseFloat(c.split(" ")[1].split(",")[0])).orElseThrow();
        var off = calls.get();
        root.focus(toggle);
        root.key(key(Key.SPACE));
        var on = calls.get();
        assertTrue(knob.apply(on) > knob.apply(off) + 5, knob.apply(off) + " to " + knob.apply(on));
        root.key(key(Key.SPACE));
        assertEquals(knob.apply(off), knob.apply(calls.get()));
    }
}
