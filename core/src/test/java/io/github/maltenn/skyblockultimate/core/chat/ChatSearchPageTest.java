package io.github.maltenn.skyblockultimate.core.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.chat.ChatLine.Hidden;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatSearchPageTest {
    private final Clipboard.Memory clipboard = new Clipboard.Memory();
    private final List<Object> jumped = new ArrayList<>();
    private final List<String> done = new ArrayList<>();
    private String refusal = "";
    private ChatSearchPage page;
    private UiRoot root;

    private static ChatLine line(int id, String text, String channel, String sender) {
        return new ChatLine(id, "14:3" + id, text, channel, sender, null);
    }

    private ChatLine hidden(String text, String by, String kind, boolean again) {
        return new ChatLine(null, "14:20", text, "System", "", new Hidden(by, kind,
                again ? () -> done.add("show " + kind) : null, () -> done.add("settings " + by)));
    }

    @BeforeEach
    void open() {
        page = new ChatSearchPage(line -> {
            jumped.add(line.source());
            return refusal;
        });
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, clipboard));
        root.resize(new Rect(0, 0, 640, 360));
        root.focus(page.search());
        page.setLines(List.of(line(1, "Party > Bob: need carry for F7", "Party", "Bob"),
                        line(2, "Guild > Alice: Carry\n  me please", "Guild", "Alice"),
                        line(3, "You sold a Carrot for 5 coins", "System", "")),
                List.of(hidden("Warping...", "Chat filter", "Warping", true), hidden("Again", "Hide repeats", "", false),
                        hidden("Sending to server", "Chat filter", "Warping", true)));
        draw();
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private boolean drawn(String text) {
        return draw().stream().anyMatch(call -> call.startsWith("text ") && call.contains(text));
    }

    private void type(String text) {
        text.codePoints().forEach(root::typed);
        draw();
    }

    private boolean key(Key key) {
        boolean used = root.key(new KeyEvent(key, Modifiers.NONE));
        draw();
        return used;
    }

    private List<Object> found() {
        return page.shown().stream().map(ChatLine::source).toList();
    }

    private Component button(String label) {
        return root.focusOrder().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    private void click(float x, float y) {
        var at = new PointerEvent(x, y, PointerEvent.LEFT, 0);
        root.pointerDown(at);
        root.pointerUp(at);
        draw();
    }

    @Test
    void everyWordCountsAndFromReadsTheSender() {
        assertEquals(List.of(1, 2, 3), found());
        type("CARRY");
        assertEquals(List.of(1, 2), found());
        type(" me");
        assertEquals(List.of(2), found());
        page.search().setText("from:bo carry");
        assertEquals(List.of(1), found());
        page.search().setText("from:carry");
        assertEquals(List.of(), found());
        assertTrue(drawn("No match"));
        // A message of two rows is one line.
        assertEquals("Guild > Alice: Carry me please", line(2, "Guild > Alice: Carry\n  me please", "Guild", "").text());
    }

    @Test
    void keysChooseALineAndEnterGoesToIt() {
        assertTrue(key(Key.DOWN));
        key(Key.ENTER);
        assertEquals(List.of(2), jumped);
        refusal = "No longer in chat";
        key(Key.UP);
        key(Key.ENTER);
        assertEquals(List.of(2, 1), jumped);
        assertTrue(drawn("No longer in chat"));
        type("carry");
        assertFalse(drawn("No longer in chat"));
        assertTrue(key(Key.ESCAPE));
        assertEquals("", page.search().state().text());
        assertFalse(key(Key.ESCAPE)); // the screen closes
    }

    @Test
    void hiddenLinesSayWhoAndComeBack() {
        page.showHidden(true);
        assertTrue(drawn("Chat filter · Warping"));
        assertTrue(drawn("Hide repeats"));
        var again = button("Show again").bounds();
        click(again.centerX(), again.centerY());
        assertEquals(List.of("show Warping"), done);
        assertTrue(drawn("Warping shown from now on"));
        // Both lines of that kind are settled, the other one is not.
        assertTrue(root.focusOrder().stream().noneMatch(c -> c.label().equals("Show again")));
        var settings = button("Settings").bounds();
        click(settings.centerX(), settings.centerY());
        assertEquals(List.of("show Warping", "settings Hide repeats"), done);
        key(Key.UP);
        key(Key.UP);
        root.focus(page.search());
        key(Key.ENTER);
        assertEquals("Warping...", clipboard.get());
        assertTrue(jumped.isEmpty());
    }

    @Test
    void emptyListsSaySo() {
        page.setLines(List.of(), List.of());
        assertTrue(drawn("No chat yet"));
        page.showHidden(true);
        assertTrue(drawn("Nothing hidden yet"));
        assertFalse(key(Key.A));
        key(Key.ENTER);
        key(Key.DOWN);
        assertTrue(jumped.isEmpty());
    }

    @Test
    void aFarMatchIsBroughtIntoSight() {
        page.setLines(List.of(line(1, "x".repeat(300) + " needle " + "y".repeat(300), "Public", "Bob"),
                line(2, "\u0130".repeat(4) + " needle \uD83D\uDE00".repeat(60), "Public", "Bob")), List.of());
        page.search().setText("needle");
        assertTrue(draw().stream().anyMatch(call -> call.startsWith("text needle ")));
        for (int width : new int[] {120, 200, 427}) {
            root.resize(new Rect(0, 0, width, 120));
            draw();
        }
    }
}
