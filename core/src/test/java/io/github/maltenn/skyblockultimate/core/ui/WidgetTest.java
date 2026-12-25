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
}
