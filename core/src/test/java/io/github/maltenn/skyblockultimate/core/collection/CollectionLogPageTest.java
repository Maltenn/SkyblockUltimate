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
}
