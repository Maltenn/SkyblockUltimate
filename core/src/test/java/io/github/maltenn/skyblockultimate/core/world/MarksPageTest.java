package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.MarkList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MarksPageTest {
    private final List<String> calls = new ArrayList<>();
    private final Map<String, String> group = new TreeMap<>(Map.of("a", "One", "b", "Two", "c", "Two"));
    private boolean two = true;
    private MarksPage page;
    private UiRoot root;

    @BeforeEach
    void open() {
        page = new MarksPage(new MarkList() {
            public String title() { return "Altar"; }
            public String hint() { return "Add one"; }
            public List<Entry> entries() {
                return group.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(e -> new Entry(e.getKey(), e.getKey(), "1 2 3",
                        e.getValue(), two || e.getValue().equals("One"), 0xFF7AA2F7, List.of(
                                new Field("label", "Name", Type.TEXT, e.getKey()),
                                new Field("color", "Colour", Type.COLOR, ""),
                                new Field("kind", "Kind", Type.CHOICE, "k3", options(7)),
                                new Field("pack", "Pack", Type.CHOICE, "k1", options(3))))).toList();
            }
            public void set(String id, String field, String value) {
                calls.add(id + " " + field + " " + value);
                if (field.equals("pack")) group.put(id, "Zed");
            }
            public void remove(String id) { group.remove(id); }
            public void show(String name, boolean shown) { two = shown; }
        });
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        draw();
    }

    private static List<MarkList.Option> options(int n) {
        return java.util.stream.IntStream.range(0, n).mapToObj(i -> new MarkList.Option("k" + i, "K" + i)).toList();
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

    private Component row(int index) {
        return ((ScrollList) page.children().getFirst()).row(index);
    }

    @Test
    void headingsSwitchAGroupAndKeepTheChoice() {
        page.select(1);
        assertEquals(5, ((ScrollList) page.children().getFirst()).count(), "three marks and two headings");
        click(row(2));
        assertFalse(two);
        assertEquals("b", page.entry().id());
        assertEquals("off", row(2).valueText());
        click(row(4));
        assertEquals("c", page.entry().id());
    }

    @Test
    void controlsFitTheirFieldAndOpeningChangesNothing() {
        assertInstanceOf(Dropdown.class, page.control("kind"));
        assertInstanceOf(Segmented.class, page.control("pack"));
        assertTrue(calls.isEmpty());
        var hex = (TextField) page.control("color");
        hex.setText("ff00");
        assertTrue(calls.isEmpty());
        hex.setText("ff0000");
        hex.setText("");
        ((TextField) page.control("label")).setText("new");
        assertEquals(List.of("a color ff0000", "a color ", "a label new"), calls);
        var delete = page.children().getLast().bounds();
        for (var c : List.of("label", "color", "kind", "pack"))
            assertTrue(page.control(c).bounds().bottom() <= delete.y(), c);
    }

    @Test
    void aMovedMarkStaysChosen() {
        ((Segmented) page.control("pack")).choose(2);
        assertEquals("a", page.entry().id());
        assertEquals("Zed", page.entry().group());
        click(page.children().getLast());
        click(page.children().getLast());
        click(page.children().getLast());
        assertNull(page.entry());
        assertTrue(draw().stream().anyMatch(s -> s.contains("Add one")));
    }
}
