package io.github.maltenn.skyblockultimate.core.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage.Entry;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage.Target;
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
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SoundPickerPageTest {
    private final String[] saved = {"", "game:block.bell.use 0.5 1.5"};
    private final List<String> played = new ArrayList<>();
    private String note = "";
    private boolean opened;
    private SoundPickerPage page;
    private UiRoot root;

    private static Entry entry(String label, String detail, String spec) {
        return new Entry(label, detail, SoundChoice.parse(spec).orElseThrow());
    }

    private static List<Entry> entries() {
        var all = new ArrayList<>(List.of(entry("No sound", "Silent", "none"), entry("rare drop.ogg", "My sound", "file:\"rare drop.ogg\""),
                entry("Ping", "Built-in", "ping"), entry("block.bell.use", "Bell rings", "game:block.bell.use"),
                entry("entity.experience_orb.pickup", "Experience gained", "game:entity.experience_orb.pickup")));
        IntStream.range(0, 200).forEach(i -> all.add(entry("filler." + i, "", "game:filler." + i)));
        return all;
    }

    @BeforeEach
    void open() {
        page = new SoundPickerPage(List.of(new Target("Ping", () -> saved[0], v -> saved[0] = v),
                new Target("Bell", () -> saved[1], v -> saved[1] = v)), choice -> played.add(choice.spec()), () -> note,
                () -> opened = true);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.focus(page.search());
        page.setEntries(entries());
        draw();
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private void key(Key key) {
        root.key(new KeyEvent(key, Modifiers.NONE));
    }

    private void type(String text) {
        text.codePoints().forEach(root::typed);
    }

    private void click(Component c) {
        var at = new PointerEvent(c.bounds().x() + 10, c.bounds().y() + 5, PointerEvent.LEFT, 0);
        root.pointerDown(at);
        root.pointerUp(at);
    }

    private Component named(String label) {
        return page.children().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    private void clickRow(String label) {
        var list = page.children().stream().filter(c -> c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList)
                .findFirst().orElseThrow();
        click(list.children().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow());
    }

    /** The list was filled before it had a size, and then stood just below the chosen sound. */
    @Test
    void theSoundInUseIsInViewFromTheStart() {
        for (String spec : List.of("ping", "game:filler.150")) {
            saved[0] = spec;
            open();
            var list = page.children().stream().filter(c -> c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList)
                    .findFirst().orElseThrow();
            var row = list.children().stream().filter(c -> c.label().equals(page.picked().label())).findFirst().orElseThrow();
            assertTrue(row.bounds().y() >= list.bounds().y() && row.bounds().bottom() <= list.bounds().bottom(), spec);
        }
    }

    @Test
    void clickPlaysAndOnlyUseSaves() {
        clickRow("block.bell.use");
        assertEquals(List.of("game:minecraft:block.bell.use"), played);
        assertEquals("", saved[0]);
        click(named("Use"));
        assertEquals("game:minecraft:block.bell.use", saved[0]);
        assertEquals(1, played.size());
        click(named("Default"));
        assertEquals("", saved[0]);
        assertNull(page.picked());
        click(named("My sounds"));
        assertTrue(opened);
    }

    @Test
    void anAlertOpensWithWhatItPlaysNow() {
        click(named("Bell"));
        assertEquals("block.bell.use", page.picked().label());
        assertTrue(played.isEmpty());
        saved[1] = "";
        key(Key.ENTER);
        assertEquals("game:minecraft:block.bell.use 0.5 1.5", saved[1]);
        click(named("Play"));
        assertEquals(List.of("game:minecraft:block.bell.use 0.5 1.5"), played);
        root.focus(named("Ping"));
        key(Key.ENTER);
        assertEquals("Ping", page.target().name());
        assertEquals("", saved[0]);
        assertEquals("game:minecraft:block.bell.use 0.5 1.5", saved[1]);
        saved[1] = "nonsense:";
        assertEquals("Not a sound", named("Bell").valueText());
        saved[1] = "none";
        assertEquals("Silent", named("Bell").valueText());
        assertEquals("Default", named("Ping").valueText());
    }

    @Test
    void aWindowTooSmallForThePageDoesNotBreakIt() {
        root.resize(new Rect(0, 0, 90, 30));
        root.layout();
        assertTrue(page.bounds().width() > 0);
    }

    @Test
    void searchReadsNamesSubtitlesAndGroups() {
        type("bell ring");
        assertEquals(List.of("block.bell.use"), page.shown().stream().map(Entry::label).toList());
        key(Key.ESCAPE);
        assertEquals(entries().size(), page.shown().size());
        type("Experience Orb");
        assertEquals(1, page.shown().size());
        key(Key.DOWN);
        assertEquals(List.of("game:minecraft:entity.experience_orb.pickup"), played);
        page.search().setText("my sound");
        assertEquals("rare drop.ogg", page.shown().getFirst().label());
        page.search().setText("zzz");
        assertTrue(draw().stream().anyMatch(c -> c.startsWith("text No match")));
        key(Key.DOWN);
        key(Key.UP);
        assertEquals(1, played.size());
    }

    @Test
    void keysWalkTheListAndKeepTheRowInView() {
        for (int i = 0; i < 40; i++) key(Key.DOWN);
        assertEquals(40, played.size());
        assertEquals(page.shown().get(39), page.picked());
        draw();
        assertTrue(draw().stream().anyMatch(c -> c.startsWith("text " + page.picked().label() + " ")));
        key(Key.UP);
        assertEquals(page.shown().get(38), page.picked());
        // New files arrive while the player is choosing.
        var more = new ArrayList<>(entries());
        more.add(1, entry("new.wav", "My sound", "file:new.wav"));
        var before = page.picked().label();
        page.setEntries(more);
        assertEquals(before, page.picked().label());
    }

    @Test
    void saysWhenAlertsAreSilentAndFitsSmallScreens() {
        assertFalse(draw().toString().contains("Alert sounds are off"));
        note = "Alert sounds are off";
        page.repaint();
        assertTrue(draw().toString().contains("Alert sounds are off"));
        root.resize(new Rect(0, 0, 320, 180));
        draw();
        for (Component c : page.children()) {
            assertTrue(c.bounds().x() >= 0 && c.bounds().right() <= 320 && c.bounds().bottom() <= 180
                    && c.bounds().height() > 0 && c.bounds().width() > 0, c.label() + " " + c.bounds());
        }
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        WithoutMouse.check(root);
    }
}
