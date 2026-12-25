package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class KeysPageTest {
    private final ClientThread thread = new ClientThread();
    private KeyBook book;
    private KeysPage page;
    private UiRoot root;

    @BeforeEach
    void open() {
        thread.bindToCurrentThread();
        book = new KeyBook(new SettingsStore(thread));
        page = new KeysPage(book, new KeysPage.Game() {
            public String binding(int n) { return n == 3 ? "F7" : ""; }
            public String keyName(String key) { return key.toUpperCase(java.util.Locale.ROOT); }
            public String usedFor(String key) { return key.equals("q") ? "Drop Item" : ""; }
            public Function<String, Object> lookup() { return Map.<String, Object>of("island", "garden")::get; }
        });
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        draw();
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private void click(Component c) {
        draw();
        var at = new PointerEvent(c.bounds().x() + 5, c.bounds().y() + 5, PointerEvent.LEFT, 0);
        root.pointerDown(at);
        root.pointerUp(at);
    }

    private Component named(String label) {
        return page.children().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    private void press(String text) {
        page.recorded(text.contains("ctrl+"), text.contains("shift+"), text.contains("alt+"), text.substring(text.lastIndexOf('+') + 1));
    }

    @Test
    void aCommandIsSavedAsItIsTyped() {
        root.focus(page.command());
        "/warp hub".codePoints().forEach(root::typed);
        assertEquals("warp hub", book.plan(1).otherwise());
        assertEquals("Now: /warp hub. No key yet.", page.status());
        page.select(3);
        assertEquals("", page.command().valueText());
        page.command().setText("pets");
        assertEquals("Now: /pets", page.status(), "Controls has a key for it");
        page.command().setText("");
        assertTrue(book.plan(3).isEmpty());
        assertEquals("warp hub", book.plan(1).otherwise());
        assertTrue(draw().stream().anyMatch(call -> call.contains("/warp hub")));
    }

    @Test
    void conditionsSaveOnlyWhenEveryLineReads() {
        page.command().setText("warp garden");
        click(named("Add condition"));
        assertEquals("", page.error(), "an empty line is no mistake");
        "island ==".codePoints().forEach(root::typed);
        assertTrue(page.error().startsWith("Not saved. Line 1: "), page.error());
        assertTrue(book.plan(1).variants().isEmpty());
        page.condition(1).setText("island == \"garden\"");
        page.conditionCommand(1).setText("warp hub");
        assertEquals("", page.error());
        assertEquals("Now: /warp hub. No key yet.", page.status());
        click(named("Add condition"));
        page.condition(2).setText("shift");
        page.conditionCommand(2).setText("pets");
        draw();
        click(page.children().stream().filter(c -> c.label().equals("↑")).toList().get(1));
        assertEquals("pets", book.plan(1).variants().getFirst().command());
        click(named("×"));
        assertEquals(List.of("warp hub"), book.plan(1).variants().stream().map(KeyVariant::command).toList());
        for (int i = 0; i < 9; i++) click(named("Add condition"));
        assertEquals("", page.condition(KeyPlan.MAX_VARIANTS).valueText());
        draw();
        assertTrue(named("Add condition").bounds().bottom() <= 360);
        assertFalse(named("Add condition").enabled());
    }

    @Test
    void recordsACombination() {
        page.command().setText("pets");
        click(named("Press keys"));
        assertTrue(page.recording());
        press("ctrl+left.control");
        press("ctrl+shift+g");
        assertTrue(book.combo(1).isEmpty(), "a second key may follow");
        press("enter");
        assertFalse(page.recording());
        assertEquals("ctrl+shift+g", book.combo(1).orElseThrow().text());

        click(named("Press keys"));
        press("g");
        press("enter");
        assertEquals("Add Ctrl, Shift or Alt, or a second key", page.error());
        assertEquals("ctrl+shift+g", book.combo(1).orElseThrow().text(), "the old one stays");

        click(named("Press keys"));
        press("q");
        press("b");
        press("n");
        assertEquals("q b n", book.combo(1).orElseThrow().text());
        assertEquals("Q also: Drop Item", page.comboNote());
        click(named("Press keys"));
        press("escape");
        assertEquals("q b n", book.combo(1).orElseThrow().text());
        assertTrue(draw().stream().anyMatch(call -> call.contains("Q, B, N")));

        page.select(2);
        page.command().setText("storage");
        book.combo(2, KeyCombo.parse("q b n"));
        assertEquals("Key 1 comes first", page.comboNote());
        click(named("Clear"));
        assertTrue(book.combo(2).isEmpty());
    }

    @Test
    void smallScreensKeepEverythingInside() {
        root.resize(new Rect(0, 0, 320, 180));
        page.command().setText("a");
        for (int i = 0; i < 8; i++) page.children().stream().filter(c -> c.label().equals("Add condition")).findFirst()
                .ifPresent(c -> click(c));
        draw();
        for (Component c : page.children()) {
            assertTrue(c.bounds().height() > 0 && c.bounds().width() > 0 && c.bounds().bottom() <= 180 && c.bounds().right() <= 320,
                    c.label() + c.bounds());
        }
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        WithoutMouse.check(root);
    }
}
