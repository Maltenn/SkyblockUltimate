package io.github.maltenn.skyblockultimate.core.ui.page;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RankedListPageTest {
    private final List<String> done = new ArrayList<>();
    private final List<MenuButton> sent = new ArrayList<>();
    private List<RankedPage.Row> rows = List.of(row("a", "Ring", "+3", "1.2M", RankedPage.State.READY, "In your purse"),
            row("b", "Relic", "+16", "40M", RankedPage.State.READY, "Later"),
            row("c", "Orb", "+8", "", RankedPage.State.MISSING, "Later"));
    private long version;
    private RankedListPage page;
    private UiRoot root;

    private static RankedPage.Row row(String id, String name, String gain, String price, RankedPage.State state, String group) {
        return new RankedPage.Row(id, "minecraft:stone", name, ThemeTokens.TEXT, "note " + id, gain, price, state, group);
    }

    private final RankedPage model = new RankedPage() {
        public String title() { return "Accessory Power"; }
        public String facts() { return "812 AP"; }
        public long version() { return version; }
        public List<Element> summary() { return List.of(Ui.line("Two pages of your bag are not read yet")); }
        public List<String> tabs() { return List.of("Best value", "Empty"); }
        public List<Row> rows(int tab) { return tab == 0 ? rows : List.of(); }
        public String nothing(int tab) { return "Nothing left"; }
        public List<Element> details(String id) { return List.of(Ui.line("details of " + id + " v" + version)); }
        public List<Action> actions(String id) {
            return List.of(Action.local("Recipe", () -> done.add(id + version)),
                    Action.command(new MenuButton("bz", "Bazaar", "minecraft:stone", "bz " + id, MenuButtons.State.NORMAL, false)).asMain());
        }
        public Optional<String> start() { return Optional.empty(); }
    };

    @BeforeEach
    void open() {
        page = new RankedListPage(model, sent::add);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        draw();
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private boolean says(String text) {
        return draw().stream().anyMatch(call -> call.startsWith("text " + text));
    }

    private void click(Component c) {
        draw();
        var event = new PointerEvent(c.bounds().centerX(), c.bounds().centerY(), 0, 0);
        root.pointerMove(new PointerEvent(event.x(), event.y(), -1, 0));
        root.pointerDown(event);
        root.pointerUp(event);
        draw();
    }

    private void key(Key key) {
        root.key(new KeyEvent(key, 0));
        draw();
    }

    @Test
    void showsTheListAndTheDetailsOfTheFirstRow() {
        assertEquals("a", page.picked());
        for (String text : List.of("Ring", "+16", "40M", "In your purse", "Later", "Two pages", "details of a")) assertTrue(says(text), text);
    }

    @Test
    void arrowsSkipTheHeadings() {
        key(Key.DOWN);
        assertEquals("b", page.picked());
        assertTrue(says("details of b"));
        key(Key.UP);
        key(Key.UP);
        assertEquals("a", page.picked());
    }

    @Test
    void newNumbersKeepThePickedRowAndTheButton() {
        page.pick("b");
        draw();
        var button = page.buttons().getFirst();
        version++;
        rows = List.of(rows.get(1), rows.get(0));
        page.refresh();
        draw();
        assertEquals("b", page.picked());
        assertSame(button, page.buttons().getFirst());
        assertTrue(says("details of b v1"));
        click(button);
        assertEquals(List.of("b1"), done, "the action of now, not the one from before");
    }

    @Test
    void aRowThatIsGoneGivesTheFirstOne() {
        page.pick("c");
        version++;
        rows = rows.subList(0, 2);
        page.refresh();
        assertEquals("a", page.picked());
    }

    @Test
    void onePressIsOneCommand() {
        click(page.buttons().getLast());
        assertEquals(1, sent.size());
        assertEquals("bz a", sent.getFirst().command());
    }

    @Test
    void searchNarrowsAndEscapeClearsItFirst() {
        "/orb".codePoints().forEach(root::typed);
        draw();
        assertEquals(List.of("c"), page.shown());
        assertEquals("c", page.picked());
        key(Key.ESCAPE);
        assertEquals(3, page.shown().size());
        "zzz".codePoints().forEach(root::typed);
        draw();
        assertTrue(says("No match"));
        assertTrue(page.buttons().isEmpty());
    }

    @Test
    void anEmptyTabSaysSo() {
        root.focus(page.children().getFirst());
        key(Key.RIGHT);
        assertTrue(says("Nothing left"));
        assertEquals("", page.picked());
    }

    @Test
    void staysInsideASmallWindow() {
        root.resize(new Rect(0, 0, 320, 180));
        draw();
        assertTrue(page.sheetBounds().right() <= 320 && page.sheetBounds().bottom() <= 180);
        for (var button : page.buttons()) assertTrue(button.bounds().right() <= 320, button.label());
    }
}
