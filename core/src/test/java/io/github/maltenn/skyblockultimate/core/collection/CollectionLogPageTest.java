package io.github.maltenn.skyblockultimate.core.collection;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.collection.CollectionLogPage.Model;
import io.github.maltenn.skyblockultimate.core.collection.CollectionLogPage.Slot;
import io.github.maltenn.skyblockultimate.core.collection.CollectionLogPage.Source;
import io.github.maltenn.skyblockultimate.core.collection.CollectionLogPage.Tab;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CollectionLogPageTest {
    private final AnimationClock clock = new AnimationClock();
    private CollectionLogPage page;
    private UiRoot root;

    private static Slot slot(String id, String name, long count, long kc, long oneIn) {
        return new Slot(id, name, count, count > 0 ? 1_700_000_000_000L : 0, kc, kc, oneIn);
    }

    private static final Model MODEL = new Model(List.of(
            new Tab("Slayers", List.of(
                    new Source("Revenant Horror", "Kills", 1532, List.of(
                            slot("SCYTHE_BLADE", "Scythe Blade", 1, 1532, 500),
                            slot("WARDEN_HEART", "Warden Heart", 0, 0, 5000))),
                    new Source("Sven Packmaster", "Kills", 10, List.of(slot("OVERFLUX_CAPACITOR", "Overflux Capacitor", 0, 0, 2000))))),
            new Tab("Dungeons", List.of(
                    new Source("Floor 7 · Necron", "Runs", 40, List.of(slot("NECRON_HANDLE", "Necron's Handle", 2, 30, 1000)))))),
            2, 4);

    @BeforeEach
    void open() {
        clock.setReducedMotion(true);
        page = new CollectionLogPage(() -> MODEL, null);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.focus(page);
        root.render(new RecordingPainter());
    }

    private RecordingPainter render() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter;
    }

    private static KeyEvent key(Key k) {
        return new KeyEvent(k, Modifiers.NONE);
    }

    @Test
    void showsTheFirstSourceWithItsCountAndIcons() {
        var calls = render().calls;
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text Collection log ")), calls.toString());
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text 2/4 · 50%")), calls.toString());
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text Kills 1,532")), calls.toString());
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("item SCYTHE_BLADE")), calls.toString());
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("item WARDEN_HEART")));
        assertEquals(2, page.slots().size());
    }

    @Test
    void keysMoveBetweenSourcesAndTabs() {
        root.key(key(Key.DOWN));
        assertEquals(1, page.source());
        assertEquals("Overflux Capacitor", page.slots().getFirst().name());
        root.key(key(Key.RIGHT));
        assertEquals(1, page.tab());
        assertEquals(0, page.source());
        assertEquals("Necron's Handle", page.slots().getFirst().name());
        root.key(key(Key.RIGHT));
        assertEquals(1, page.tab(), "stays on the last tab");
    }

    @Test
    void typingSearchesEveryTabAndBackspaceClears() {
        for (char c : "heart".toCharArray()) root.typed(c);
        assertEquals("heart", page.query());
        assertEquals(List.of("Warden Heart"), page.slots().stream().map(Slot::name).toList());
        assertTrue(render().calls.stream().anyMatch(c -> c.startsWith("text 1 match")));
        root.key(key(Key.ESCAPE));
        assertEquals("", page.query());
        assertEquals(2, page.slots().size());
    }

    @Test
    void theSlashOpensTheFieldAndTheCrossCloses() {
        root.typed('/');
        assertTrue(page.field().isFocused());
        assertEquals("", page.query());
        root.typed('h');
        assertEquals("h", page.query());
        int[] closed = {0};
        page.closeButton().onClose(() -> closed[0]++);
        for (float width : new float[] {320, 427, 640}) {
            root.resize(new Rect(0, 0, width, 240));
            render();
            Rect field = page.field().bounds();
            Rect cross = page.closeButton().bounds();
            assertTrue(field.width() >= 60 && field.right() <= cross.x(), width + ": " + field + " " + cross);
            root.pointerDown(new PointerEvent(cross.centerX(), cross.centerY(), PointerEvent.LEFT, 0));
            root.pointerUp(new PointerEvent(cross.centerX(), cross.centerY(), PointerEvent.LEFT, 0));
        }
        assertEquals(3, closed[0]);
    }

    @Test
    void hoveringASlotShowsWhenAndHowLucky() {
        root.layout();
        var calls = render().calls;
        String icon = calls.stream().filter(c -> c.startsWith("item SCYTHE_BLADE")).findFirst().orElseThrow();
        String[] at = icon.split(" ")[2].split(",");
        float x = Float.parseFloat(at[0]) + 4;
        float y = Float.parseFloat(at[1]) + 4;
        root.pointerMove(new PointerEvent(x, y, -1, 0));
        assertEquals(0, page.hoveredSlot());
        var tip = render().calls;
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text Obtained ×1")), tip.toString());
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text 1 in 500 · dry ×3.1")), tip.toString());
    }

    @Test
    void hoveringASlotAsksOnceForThePlayersOdds() {
        open(new Model(List.of(new Tab("Slayers", List.of(new Source("Revenant Horror", "Kills", 9, List.of(
                new Slot("WARDEN_HEART", "Warden Heart", 0, 0, 0, 0, 5000, "revenant/WARDEN_HEART", false)))))), 0, 1));
        float[] icon = at(render().calls, "item WARDEN_HEART ");
        var asked = new java.util.ArrayList<String>();
        page.odds(key -> {
            asked.add(key);
            return List.of("About 1 in 195 with your 156 Magic Find");
        });
        root.pointerMove(new PointerEvent(icon[0], icon[1], -1, 0));
        var tip = render().calls;
        for (int i = 0; i < 3; i++) {
            root.pointerMove(new PointerEvent(icon[0] + i, icon[1], -1, 0));
            tip = render().calls;
        }
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text About 1 in 195 with your 156 Magic Find ")), tip.toString());
        assertEquals(1, asked.size(), "worked out once, not every frame");
        page.refresh();
        render();
        assertEquals(2, asked.size(), "again when the log changed");
    }

    @Test
    void clickingATabAndASourceSelectsThem() {
        var calls = render().calls;
        String dungeons = calls.stream().filter(c -> c.startsWith("text Dungeons ")).findFirst().orElseThrow();
        String[] at = dungeons.split(" ")[2].split(",");
        float x = Float.parseFloat(at[0]) + 2;
        float y = Float.parseFloat(at[1]) + 2;
        root.pointerDown(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        assertEquals(1, page.tab());
        var memory = page.memory();
        var again = new CollectionLogPage(() -> MODEL, memory);
        assertEquals(1, again.tab());
    }

    @Test
    void anEmptyLogSaysSo() {
        page = new CollectionLogPage(() -> Model.EMPTY, null);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.MODERN, clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 400, 240));
        assertTrue(render().calls.stream().anyMatch(c -> c.startsWith("text No log on this profile yet")));
    }

    private static Model many(int sources, int slots) {
        var list = new java.util.ArrayList<Source>();
        for (int i = 0; i < sources; i++) {
            var items = new java.util.ArrayList<Slot>();
            for (int j = 0; j < slots; j++) items.add(slot("DROP_" + i + "_" + j, "Drop " + j, 0, 0, 10));
            list.add(new Source("Boss " + i, "Kills", 1, items));
        }
        return new Model(List.of(new Tab("Slayers", list)), 0, sources * slots);
    }

    private void open(Model model) {
        page = new CollectionLogPage(() -> model, null);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.focus(page);
        root.render(new RecordingPainter());
    }

    @Test
    void theOpenTabLeavesASearchAtTheTopOfTheGrid() {
        open(many(20, 20));
        for (char c : "drop".toCharArray()) root.typed(c);
        for (int i = 0; i < 40; i++) root.scroll(300, 200, -3);
        assertFalse(render().calls.stream().anyMatch(c -> c.startsWith("item DROP_0_0 ")), "scrolled away");
        String tab = render().calls.stream().filter(c -> c.startsWith("text Slayers ")).findFirst().orElseThrow();
        String[] at = tab.split(" ")[2].split(",");
        root.pointerDown(new PointerEvent(Float.parseFloat(at[0]) + 2, Float.parseFloat(at[1]) + 2, PointerEvent.LEFT, 0));
        assertEquals("", page.query());
        assertTrue(render().calls.stream().anyMatch(c -> c.startsWith("item DROP_0_0 ")), "the first drop is in sight");
    }

    @Test
    void clickPinsASlotThatHasAKey() {
        var pins = new java.util.ArrayList<String>();
        var one = new Slot("SCYTHE_BLADE", "Scythe Blade", 0, 0, 0, 0, 500, "revenant/SCYTHE_BLADE", true);
        var model = new Model(List.of(new Tab("Slayers", List.of(new Source("Revenant Horror", "Kills", 1,
                List.of(one, slot("X", "Found", 1, 0, 0)))))), 0, 2);
        page = new CollectionLogPage(() -> model, null);
        page.onPin(pins::add);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        render();
        for (float x = 200; x < 300; x += 25) {
            for (float y = 90; y < 120; y += 25) {
                root.pointerMove(new PointerEvent(x, y, -1, 0));
                if (page.hoveredSlot() < 0) continue;
                root.pointerDown(new PointerEvent(x, y, PointerEvent.LEFT, 0));
                root.pointerUp(new PointerEvent(x, y, PointerEvent.LEFT, 0));
            }
        }
        assertEquals(java.util.Set.of("revenant/SCYTHE_BLADE"), java.util.Set.copyOf(pins));
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        WithoutMouse.check(root);
    }

    @Test
    void theChosenSourceStaysInSight() {
        open(many(20, 1));
        for (int i = 0; i < 19; i++) root.key(key(Key.DOWN));
        assertEquals(19, page.source());
        assertTrue(listed("Boss 19"), "followed down");
        page = new CollectionLogPage(() -> many(20, 1), page.memory());
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.focus(page);
        assertTrue(listed("Boss 19"), "in sight when the log opens again");
        for (int i = 0; i < 19; i++) root.key(key(Key.UP));
        assertTrue(listed("Boss 0"), "followed up");
    }

    /** Whether the list on the left draws this source whole. The heading beside it shows the name too. */
    private boolean listed(String name) {
        return render().calls.stream().filter(c -> c.startsWith("text " + name + " ")).map(c -> c.split(" ")[3].split(","))
                .anyMatch(at -> Float.parseFloat(at[0]) < 100 && Float.parseFloat(at[1]) > 65 && Float.parseFloat(at[1]) < 325);
    }

    private static float[] at(List<String> calls, String start) {
        String[] at = calls.stream().filter(c -> c.startsWith(start)).findFirst().orElseThrow(() -> new AssertionError(start + " in " + calls))
                .substring(start.length()).split(" ")[0].split(",");
        return new float[] {Float.parseFloat(at[0]) + 2, Float.parseFloat(at[1]) + 2};
    }

    private void click(float[] at) {
        root.pointerDown(new PointerEvent(at[0], at[1], PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(at[0], at[1], PointerEvent.LEFT, 0));
    }

    @Test
    void theListScrollsAndAClickTakesTheSourceUnderIt() {
        open(many(30, 2));
        float[] list = at(render().calls, "text Boss 3 ");
        click(list);
        assertEquals(3, page.source());
        for (int i = 0; i < 40; i++) root.scroll(list[0], list[1], -1);
        click(at(render().calls, "text Boss 29 "));
        assertEquals(29, page.source());
        assertEquals("DROP_29_0", page.slots().getFirst().itemId());
        for (int i = 0; i < 40; i++) root.scroll(list[0], list[1], 1);
        click(at(render().calls, "text Boss 0 "));
        assertEquals(0, page.source());
    }

    /** Its count stands in the list on the left, whole; the name alone is also the heading of its drops. */
    private void assertInTheList(int source) {
        var calls = render().calls;
        // The first clip is the search field's.
        String list = calls.stream().filter(c -> c.startsWith("clip ")).skip(1).findFirst().orElseThrow();
        float top = Float.parseFloat(list.split(" ")[1].split(",")[1]), foot = top + Float.parseFloat(list.split("x")[1]);
        float left = Float.parseFloat(list.split(" ")[1].split(",")[0]), right = left + Float.parseFloat(list.split(" ")[2].split("x")[0]);
        var name = calls.stream().filter(c -> c.startsWith("text Boss " + source + " ")).map(c -> c.split(" ")[3].split(","))
                .filter(at -> Float.parseFloat(at[0]) < right).findFirst();
        assertTrue(name.isPresent(), "Boss " + source + " is out of sight");
        float y = Float.parseFloat(name.get()[1]);
        assertTrue(y >= top && y + 14 <= foot, "Boss " + source + " at " + y + " in " + list);
    }

    @Test
    void theKeysKeepTheChosenSourceInSight() {
        open(many(30, 2));
        assertInTheList(0);
        for (int i = 1; i < 30; i++) {
            root.key(key(Key.DOWN));
            assertInTheList(i);
        }
        for (int i = 28; i >= 0; i--) {
            root.key(key(Key.UP));
            assertInTheList(i);
        }
    }

    @Test
    void aLargerWindowLeavesNoEmptyRestBelowTheDrops() {
        open(many(1, 200));
        root.resize(new Rect(0, 0, 640, 160));
        for (int i = 0; i < 60; i++) root.scroll(500, 120, -1);
        root.render(new RecordingPainter());
        root.resize(new Rect(0, 0, 640, 360));
        int rows = (int) render().calls.stream().filter(c -> c.startsWith("item DROP_"))
                .map(c -> c.split(",")[1]).distinct().count();
        root.scroll(500, 200, -100);
        int full = (int) render().calls.stream().filter(c -> c.startsWith("item DROP_"))
                .map(c -> c.split(",")[1]).distinct().count();
        assertEquals(full, rows);
    }

    @Test
    void backspaceTakesAWholeCharacter() {
        "a\uD83D\uDC80".codePoints().forEach(root::typed);
        root.key(key(Key.BACKSPACE));
        assertEquals("a", page.query());
        root.key(key(Key.BACKSPACE));
        assertEquals("", page.query());
        assertFalse(page.onKey(key(Key.BACKSPACE)), "nothing left to take");
        assertFalse(page.onKey(key(Key.ESCAPE)), "Escape closes the page now");
    }

    @Test
    void anEmptySlotAndASearchResultSaySo() {
        for (char c : "warden".toCharArray()) root.typed(c);
        float[] icon = at(render().calls, "item WARDEN_HEART ");
        root.pointerMove(new PointerEvent(icon[0], icon[1], -1, 0));
        var tip = render().calls;
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text Not obtained yet ")), tip.toString());
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text Revenant Horror ")), "a match says where it drops: " + tip);
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text 1 in 5,000 ")), tip.toString());
    }

    @Test
    void aStackSaysHowManyAndWhenTheLastCame() {
        open(new Model(List.of(new Tab("Slayers", List.of(new Source("A source with a very long name indeed", "", 0, List.of(
                new Slot("MANY", "Many", 1500, 1_700_000_000_000L, 10, 1200, 100)))))), 1, 1));
        var calls = render().calls;
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text 999+ ")), calls.toString());
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text A source") && c.contains("…")), "a long name is cut");
        float[] icon = at(calls, "item MANY ");
        root.pointerMove(new PointerEvent(icon[0], icon[1], -1, 0));
        var tip = render().calls;
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text Obtained ×1,500 ")), tip.toString());
        assertTrue(tip.stream().anyMatch(c -> c.matches("text First 1[45] Nov 2023 at 10 .*")), tip.toString());
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text Last at 1,200 ")), tip.toString());
        assertTrue(tip.stream().anyMatch(c -> c.startsWith("text 1 in 100 · lucky ")), tip.toString());
    }

    @Test
    void aLogThatShrankKeepsAValidPlace() {
        var now = new Model[] {many(20, 5)};
        page = new CollectionLogPage(() -> now[0], new CollectionLogPage.Memory(7, 19));
        assertEquals(0, page.tab(), "a saved tab that is gone");
        assertEquals(19, page.source());
        now[0] = many(3, 5);
        page.refresh();
        assertEquals(2, page.source());
        now[0] = null;
        page.refresh();
        assertTrue(page.slots().isEmpty());
    }
}
