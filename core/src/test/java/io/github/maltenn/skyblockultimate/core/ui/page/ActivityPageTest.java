package io.github.maltenn.skyblockultimate.core.ui.page;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ActivityPageTest {
    private Optional<Activity> picked = Optional.empty();
    private int closed;
    private final Doing doing = new Doing() {
        @Override public Optional<Activity> now() { return picked.or(() -> Optional.of(Activity.TREES)); }
        @Override public Optional<Activity> picked() { return picked; }
        @Override public void did(Activity activity, double proof) { }
        @Override public void pick(Optional<Activity> activity) { picked = activity; }
        @Override public boolean begun(Activity activity) { return true; }
        @Override public Subscription onChange(Runnable listener) { return () -> { }; }
        @Override public Handle follow() { throw new AssertionError(); }
    };
    private ActivityPage page;
    private UiRoot root;

    private void open(String island, float width, float height) {
        page = new ActivityPage(doing, island);
        page.onDone(() -> closed++);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), new AnimationClock(), new Clipboard.Memory()));
        root.resize(new Rect(0, 0, width, height));
        root.focus(page.first());
        root.render(new RecordingPainter());
    }

    private Component tile(String label) {
        return page.children().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    private void click(Component c) {
        root.pointerDown(new PointerEvent(c.bounds().centerX(), c.bounds().centerY(), PointerEvent.LEFT, 0));
    }

    @Test void oneClickPicksAndCloses() {
        open("torrhus_canyon", 640, 360);
        assertEquals("Auto", page.children().getFirst().label());
        assertEquals("what you are doing", tile("Trees").valueText());
        click(tile("Honeyhives"));
        assertEquals(Optional.of(Activity.HIVES), picked);
        assertEquals(1, closed);
        open("torrhus_canyon", 640, 360);
        assertEquals("picked", tile("Honeyhives").valueText());
        click(tile("Auto"));
        assertTrue(picked.isEmpty());
    }

    @Test void whatBelongsHereComesFirst() {
        open("garden", 640, 360);
        assertEquals("Farming", page.children().get(1).label());
        assertEquals(Activity.values().length + 2, page.children().size());
    }

    @Test void worksWithTheKeyboard() {
        open("garden", 640, 360);
        root.key(new KeyEvent(Key.RIGHT, 0));
        root.key(new KeyEvent(Key.ENTER, 0));
        assertEquals(Optional.of(Activity.FARMING), picked);
    }

    @Test void staysInsideASmallWindow() {
        open("hub", 320, 180);
        for (var c : page.children()) {
            var b = c.bounds();
            assertTrue(b.x() >= 0 && b.y() >= 0 && b.right() <= 320 && b.bottom() <= 180 && b.height() >= 14, c.label() + b);
        }
    }
}
