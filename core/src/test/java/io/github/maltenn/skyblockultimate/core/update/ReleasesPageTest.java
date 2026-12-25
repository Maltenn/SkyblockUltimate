package io.github.maltenn.skyblockultimate.core.update;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.data.ModRelease;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReleasesPageTest {
    private static ModRelease release(String version, String... changes) {
        return new ModRelease(SemVer.parse(version), ModRelease.Channel.STABLE, List.of("26.4"),
                LocalDate.of(2026, 12, 20), Optional.empty(), false, List.of(changes));
    }

    private static List<String> draw(ReleasesPage page) {
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        var root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    @Test
    void opensOnTheRunningVersionAndWrapsLongChanges() {
        String change = "Garden visitors show their profit and what you still need to buy from the Bazaar before you accept";
        var page = new ReleasesPage(List.of(release("0.4.0", "Next"), release("0.3.0", change)), Optional.of(SemVer.parse("0.3.0")));
        assertEquals(1, page.chosen());
        var drawn = draw(page);
        assertTrue(drawn.stream().anyMatch(s -> s.contains("You have it")));
        assertTrue(drawn.stream().anyMatch(s -> s.contains("Garden visitors")));
        assertTrue(drawn.stream().noneMatch(s -> s.contains(change)), "wrapped");
        assertTrue(drawn.stream().anyMatch(s -> s.contains("accept")), "to the last word");
        assertTrue(page.onKey(new KeyEvent(Key.UP, 0)));
        page.select(-4);
        assertEquals(0, page.chosen());
        assertTrue(draw(page).stream().anyMatch(s -> s.contains("Next")));
    }

    @Test
    void emptyListSaysSo() {
        var page = new ReleasesPage(List.of(), Optional.empty());
        assertTrue(draw(page).stream().anyMatch(s -> s.contains("No release notes yet")));
        assertTrue(page.onKey(new KeyEvent(Key.DOWN, 0)));
    }
}
