package io.github.maltenn.skyblockultimate.core.note;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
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
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class NotePageTest {
    private final List<String> saved = new ArrayList<>();
    private NotePage page;
    private UiRoot root;

    private void open(int topics, float width, float height) {
        page = new NotePage(IntStream.range(0, topics).mapToObj(i -> new NoteDraft.Topic("card." + i, "Card number " + i))
                .toList(), (text, about) -> saved.add(text + about));
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, width, height));
        root.focus(page.field());
        root.render(new RecordingPainter());
    }

    private void press(Key key) {
        root.key(new KeyEvent(key, Modifiers.NONE));
    }

    private void click(int child) {
        Rect b = page.children().get(child).bounds();
        var at = new PointerEvent(b.centerX(), b.centerY(), PointerEvent.LEFT, 0);
        root.pointerDown(at);
        root.pointerUp(at);
    }

    @Test
    void typedWordsAndPickedCardsAreSavedOnEnter() {
        open(3, 640, 360);
        "too big".chars().forEach(root::typed);
        click(2);
        press(Key.ENTER);
        assertEquals(List.of("too big[card.1]"), saved);
    }

    @Test
    void typingGoesOnAfterPickingACard() {
        open(2, 640, 360);
        click(1);
        "why".chars().forEach(root::typed);
        press(Key.ENTER);
        assertEquals(List.of("why[card.0]"), saved);
    }

    @Test
    void anEmptyNoteIsNotSaved() {
        open(1, 640, 360);
        press(Key.ENTER);
        assertEquals(List.of(), saved);
    }

    @Test
    void everythingFitsOnASmallScreen() {
        open(NoteDraft.TOPICS, 240, 135);
        for (var child : page.children()) {
            Rect b = child.bounds();
            assertTrue(b.x() >= 0 && b.right() <= 240 && b.y() >= 0 && b.bottom() <= 135, b.toString());
        }
    }

    @Test
    void theBoxStaysOverTheHotbarAndTheHearts() {
        open(NoteDraft.TOPICS, 427, 240);
        for (var child : page.children()) {
            assertTrue(child.bounds().bottom() <= 240 - 44, child.bounds().toString());
        }
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        open(3, 640, 360);
        WithoutMouse.check(root);
    }
}
