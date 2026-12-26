package io.github.maltenn.skyblockultimate.core.ui.page;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ListPageTest {
    private final List<String> calls = new ArrayList<>();
    private final Map<String, String> group = new TreeMap<>(Map.of("a", "One", "b", "Two", "c", "Two"));
    private boolean two = true;
    private ListPage page;
    private UiRoot root;

    @BeforeEach
    void open() {
        page = new ListPage(new EditList() {
            public String title() { return "Altar"; }
            public String hint() { return "Add one"; }
            public List<Entry> entries() {
                return group.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(e -> new Entry(e.getKey(), e.getKey(), "1 2 3",
                        e.getValue(), two || e.getValue().equals("One"), 0xFF7AA2F7, List.of(
                                new Field("label", "Name", Type.TEXT, e.getKey()),
                                new Field("color", "Color", Type.COLOR, ""),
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

    private static List<EditList.Option> options(int n) {
        return java.util.stream.IntStream.range(0, n).mapToObj(i -> new EditList.Option("k" + i, "K" + i)).toList();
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

    /** The page's last button before the cross that closes it, Delete for most lists. */
    private io.github.maltenn.skyblockultimate.core.ui.widget.Component last() {
        var all = page.children();
        assertEquals(page.closeButton(), all.getLast());
        return all.get(all.size() - 2);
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
        var delete = last().bounds();
        for (var c : List.of("label", "color", "kind", "pack"))
            assertTrue(page.control(c).bounds().bottom() <= delete.y(), c);
    }

    @Test
    void aMovedMarkStaysChosen() {
        ((Segmented) page.control("pack")).choose(2);
        assertEquals("a", page.entry().id());
        assertEquals("Zed", page.entry().group());
        click(last());
        assertEquals(3, group.size(), "the first press asks");
        click(last());
        assertEquals(2, group.size());
        for (int i = 0; i < 4; i++) click(last());
        assertNull(page.entry());
        assertTrue(draw().stream().anyMatch(s -> s.contains("Add one")));
    }

    @Test
    void typingAfterAnotherMarkIsChosenGoesToThatMark() {
        ((TextField) page.control("label")).requestFocus();
        root.typed('x');
        click(row(3));
        assertEquals("b", page.entry().id());
        root.typed('y');
        assertEquals(List.of("a label ax", "b label by"), calls);
        root.key(new KeyEvent(Key.DOWN, 0));
        root.typed('z');
        assertEquals("c label cz", calls.getLast());
    }

    @Test
    void aChangeThatMovesAnotherFieldShowsThere() {
        var now = new String[] {"k0", "k0"};
        var linked = new ListPage(new EditList() {
            public String title() { return "Altar"; }
            public String hint() { return ""; }
            public List<Entry> entries() {
                return List.of(new Entry("a", "a", "", "", true, -1, List.of(
                        new Field("kind", "Kind", Type.CHOICE, now[0], options(2)),
                        new Field("shape", "Marker", Type.CHOICE, now[1], options(3)))));
            }
            public void set(String id, String field, String value) {
                if (field.equals("kind")) now[0] = value;
                now[1] = field.equals("kind") ? "k2" : value;
            }
            public void remove(String id) { }
        });
        var kind = linked.control("kind");
        ((Segmented) kind).choose(1);
        assertSame(kind, linked.control("kind"), "the control in use stays");
        assertEquals("k2", ((Segmented) linked.control("shape")).value());
        ((Segmented) linked.control("shape")).choose(0);
        assertEquals("k0", now[1]);
    }

    /** Numbers with a name, as a feature would keep them. */
    private static final class Numbers implements EditList {
        final List<String> names = new ArrayList<>(List.of("one", "two", "three"));
        final Set<String> off = new HashSet<>();
        final Map<String, String> count = new HashMap<>();
        boolean fixed;

        public String title() { return "Numbers"; }
        public String hint() { return "Name a number"; }
        public boolean ordered() { return true; }
        public boolean removable(String id) { return !fixed; }
        public List<Entry> entries() {
            var all = new ArrayList<Entry>();
            for (String n : names) all.add(new Entry("" + all.size(), n, "", !off.contains(n), List.of(
                    new Field("name", "Name", Type.TEXT, n), new Field("count", "Count", Type.LINE, count.getOrDefault(n, "1")),
                    Field.onOff("on", "In use", !off.contains(n)))));
            return all;
        }
        public void set(String id, String field, String value) {
            int at = Integer.parseInt(id);
            if (value.isBlank()) throw new IllegalArgumentException("it needs a value");
            switch (field) {
                case "name" -> names.set(at, value);
                case "count" -> count.put(names.get(at), "" + Integer.parseInt(value));
                default -> {
                    if (fixed) throw new IllegalArgumentException("always on");
                    if (value.equals("true")) off.remove(names.get(at));
                    else off.add(names.get(at));
                }
            }
        }
        public void remove(String id) { names.remove(Integer.parseInt(id)); }
        public List<Field> blank() { return List.of(new Field("name", "Name", Type.TEXT, "")); }
        public String add(Map<String, String> values) {
            if (values.get("name").isBlank()) throw new IllegalArgumentException("a number needs a name");
            names.add(values.get("name"));
            return "" + (names.size() - 1);
        }
        public String move(String id, int by) {
            int at = Integer.parseInt(id);
            names.add(at + by, names.remove(at));
            return "" + (at + by);
        }
    }

    private Numbers numbers() {
        var list = new Numbers();
        show(list);
        return list;
    }

    private void show(EditList list) {
        page = new ListPage(list);
        root = new UiRoot(page, root.context());
        root.resize(new Rect(0, 0, 480, 270));
        draw();
    }

    private void key(Key key, int modifiers) {
        draw();
        root.key(new KeyEvent(key, modifiers));
        draw();
    }

    private void type(String text) {
        root.key(new KeyEvent(Key.END, 0));
        text.codePoints().forEach(root::typed);
    }

    /** Tab until the control with this name has the focus. */
    private void tabTo(String label) {
        for (int i = 0; i < 20; i++) {
            if (root.focused() != null && root.focused().label().equals(label)) return;
            key(Key.TAB, 0);
        }
        fail("No way to " + label + " with Tab");
    }

    @Test
    void theKeyboardAloneAddsMovesSwitchesAndDeletes() {
        var list = numbers();
        tabTo("New");
        key(Key.ENTER, 0);
        assertTrue(page.adding());
        key(Key.ENTER, 0);
        assertEquals("Not added: a number needs a name", page.message());
        key(Key.DOWN, 0);
        assertTrue(page.adding(), "a stray arrow keeps what is typed");
        type("four");
        key(Key.ENTER, 0);
        assertEquals(List.of("one", "two", "three", "four"), list.names);
        assertEquals("four", page.entry().name());

        key(Key.UP, io.github.maltenn.skyblockultimate.core.ui.input.Modifiers.CTRL);
        assertEquals(List.of("one", "two", "four", "three"), list.names);
        assertEquals("four", page.entry().name());
        tabTo("Up");
        for (int i = 0; i < 5; i++) key(Key.ENTER, 0);
        assertEquals("four", list.names.getFirst());

        tabTo("In use");
        key(Key.SPACE, 0);
        assertEquals(Set.of("four"), list.off);

        tabTo("Delete");
        key(Key.ENTER, 0);
        assertEquals(4, list.names.size());
        key(Key.TAB, 0);
        tabTo("Delete");
        key(Key.ENTER, 0);
        assertEquals(4, list.names.size(), "leaving the button starts over");
        key(Key.ENTER, 0);
        assertEquals(List.of("one", "two", "three"), list.names);
    }

    @Test
    void escapeLeavesANewEntryFirst() {
        var list = numbers();
        click(page.children().get(1));
        type("x");
        draw();
        assertTrue(root.key(new KeyEvent(Key.ESCAPE, 0)));
        assertFalse(page.adding());
        assertEquals(3, list.names.size());
        assertFalse(root.key(new KeyEvent(Key.ESCAPE, 0)), "the next one closes the screen");
    }

    @Test
    void finishedTextCountsOnlyWhenItIsDone() {
        var list = numbers();
        var count = (TextField) page.control("count");
        click(count);
        type("2");
        assertTrue(list.count.isEmpty());
        root.key(new KeyEvent(Key.ENTER, 0));
        assertEquals("12", list.count.get("one"));
        type("3");
        key(Key.TAB, 0);
        assertEquals("123", list.count.get("one"), "leaving the field");
        click(count);
        type("4");
        click(row(1));
        assertEquals("1234", list.count.get("one"), "another entry");
        assertEquals("two", page.entry().name());
        assertNull(list.count.get("two"));
        click(page.control("count"));
        type("5");
        page.finish();
        assertEquals("15", list.count.get("two"), "closing the screen");
    }

    @Test
    void refusedInputSaysWhyAndChangesNothing() {
        var list = numbers();
        var name = (TextField) page.control("name");
        name.setText("");
        assertEquals("one", list.names.getFirst());
        assertEquals("Not saved: it needs a value", page.message());
        assertTrue(draw().stream().anyMatch(s -> s.contains("it needs a value")));
        name.setText("uno");
        assertEquals("", page.message());
        assertEquals("uno", list.names.getFirst());
        list.fixed = true;
        ((Toggle) page.control("on")).flip();
        assertTrue(((Toggle) page.control("on")).isOn(), "the switch goes back");
        assertEquals("Not saved: always on", page.message());
    }

    @Test
    void anEmptyListAsksForItsFirstEntry() {
        var list = new Numbers();
        list.names.clear();
        show(list);
        assertTrue(page.adding());
        assertSame(page.control("name"), page.first());
        assertFalse(root.key(new KeyEvent(Key.ESCAPE, 0)));
        list.fixed = true;
        list.names.add("kept");
        show(list);
        assertFalse(last().enabled());
    }

    @Test
    void sevenFieldsAndTheButtonsFitTheSmallestScreen() {
        show(new EditList() {
            public String title() { return "Seven"; }
            public String hint() { return ""; }
            public boolean ordered() { return true; }
            public List<Entry> entries() {
                return List.of(new Entry("a", "a", "", true, java.util.stream.IntStream.range(0, 7)
                        .mapToObj(i -> new Field("f" + i, "Field", i == 3 ? Type.ICON : Type.TEXT, "")).toList()));
            }
            public void set(String id, String field, String value) { }
            public void remove(String id) { }
        });
        float bottom = 0;
        for (int i = 0; i < 7; i++) {
            var b = page.control("f" + i).bounds();
            assertTrue(b.y() >= bottom, "field " + i);
            bottom = b.bottom();
        }
        assertTrue(bottom < last().bounds().y());
        assertEquals("minecraft:map", ListPage.item("map"));
        assertEquals("ASPECT_OF_THE_END", ListPage.item("ASPECT_OF_THE_END"));
    }

    /** Two finished fields, and an entry that hides another by taking its name. */
    private static final class Pairs implements EditList {
        final Map<String, String> first = new TreeMap<>(Map.of("a", "1", "b", "1", "c", "1", "d", "1"));
        final Map<String, String> second = new HashMap<>();
        String hidden = "";

        public String title() { return "Pairs"; }
        public String hint() { return ""; }
        public List<Entry> entries() {
            return first.keySet().stream().filter(n -> !n.equals(hidden)).map(n -> new Entry(n, n, "", true, List.of(
                    new Field("first", "First", Type.LINE, first.get(n)),
                    new Field("second", "Second", Type.LINE, second.getOrDefault(n, ""))))).toList();
        }
        public void set(String id, String field, String value) {
            if (value.contains("x")) throw new IllegalArgumentException("no x");
            if (value.equals("hide b")) hidden = "b";
            (field.equals("first") ? first : second).put(id, value);
        }
        public void remove(String id) { first.remove(id); }
        public List<Field> blank() { return List.of(new Field("name", "Name", Type.LINE, "")); }
    }

    @Test
    void aRefusedFieldDoesNotKeepTheOthersFromBeingSaved() {
        var list = new Pairs();
        show(list);
        click(page.control("first"));
        type("x");
        click(page.control("second"));
        assertEquals("Not saved: no x", page.message());
        type("kept");
        page.finish();
        assertEquals("kept", list.second.get("a"));
        assertEquals("1", list.first.get("a"));
        assertEquals("Not saved: no x", page.message());
    }

    @Test
    void refusedTextIsNotLostWithoutAWord() {
        var list = new Pairs();
        show(list);
        page.select(3);
        click(page.control("first"));
        type("x");
        key(Key.DOWN, 0);
        assertEquals("1x", ((TextField) page.control("first")).state().text(), "no entry below: still here");
        assertEquals("Not saved: no x", page.message());
        type("y");
        assertTrue(root.key(new KeyEvent(Key.ESCAPE, 0)), "the reason shows first");
        assertEquals("Not saved: no x", page.message());
        assertFalse(root.key(new KeyEvent(Key.ESCAPE, 0)), "and the next one closes");
        assertFalse(page.leaves(), "the cross says it once too");
        assertTrue(page.leaves());
        click(page.children().get(1));
        assertTrue(page.adding());
        assertEquals("Not saved: no x", page.message());
    }

    @Test
    void theEntryClickedIsTheOneShownWhenFinishingHidesAnother() {
        var list = new Pairs();
        show(list);
        click(page.control("first"));
        ((TextField) page.control("first")).setText("hide b");
        click(row(2));
        assertEquals("b", list.hidden);
        assertEquals("c", page.entry().id());
    }

    @Test
    void newPressedAgainKeepsWhatIsTyped() {
        numbers();
        click(page.children().get(1));
        type("four");
        click(page.children().get(1));
        assertEquals("four", ((TextField) page.control("name")).state().text());
        assertSame(page.control("name"), root.focused());
    }

    @Test
    void theKeyboardStaysOnAHeading() {
        tabTo("Two");
        key(Key.SPACE, 0);
        assertFalse(two);
        assertSame(row(2), root.focused());
        key(Key.TAB, 0);
        assertNotSame(row(0), root.focused(), "Tab goes on from here");
        assertInstanceOf(TextField.class, root.focused());
    }

    @Test
    void aHeldSpaceTurnsAHeadingOnce() {
        tabTo("Two");
        key(Key.SPACE, 0);
        assertFalse(two);
        assertTrue(root.heldPress(Key.SPACE));
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        WithoutMouse.check(root);
    }

    /** One mark whose colour is kept as the page saves it. */
    private static final class Marks implements EditList {
        final Map<String, String> kept = new HashMap<>(Map.of("color", "7AA2F7", "size", "5000", "icon", "STONE"));

        public String title() { return "Marks"; }
        public String hint() { return ""; }
        public List<Entry> entries() {
            return List.of(new Entry("a", "a", "", "", true, 0xFF7AA2F7, List.of(
                    new Field("color", "Color", Type.COLOR, kept.get("color")), new Field("size", "Size", Type.PERCENT, kept.get("size")),
                    new Field("icon", "Icon", Type.ICON, kept.get("icon")))));
        }
        public void set(String id, String field, String value) { kept.put(field, value); }
        public void remove(String id) { throw new IllegalArgumentException("this one stays"); }
    }

    @Test
    void aColourIsPickedWithPointerAndKeys() {
        var marks = new Marks();
        show(marks);
        var dots = page.children().stream().filter(c -> c.label().startsWith("Color ")).toList();
        assertTrue(dots.size() > 1);
        click(dots.getLast());
        String last = dots.getLast().label().substring("Color ".length());
        assertEquals(last, marks.kept.get("color"));
        assertEquals(last, ((TextField) page.control("color")).state().text(), "and stands in the field");
        root.focus(dots.getFirst());
        key(Key.SPACE, 0);
        assertEquals(dots.getFirst().label().substring("Color ".length()), marks.kept.get("color"));
    }

    @Test
    void damagedSizesAreHeldInRangeAndNotRewritten() {
        for (String damaged : List.of("5000", "abc", "")) {
            var marks = new Marks();
            marks.kept.put("size", damaged);
            show(marks);
            assertEquals("100", page.control("size").valueText().replaceAll("\\D", ""), damaged);
            assertEquals(damaged, marks.kept.get("size"), "opening it saves nothing");
        }
        assertEquals("minecraft:stone", ListPage.item(" stone "));
        assertEquals("HYPERION", ListPage.item("HYPERION"));
    }

    @Test
    void whatCannotBeDeletedSaysWhy() {
        show(new Marks());
        Component delete = last();
        click(delete);
        click(delete);
        assertEquals("this one stays", page.message());
        assertEquals("a", page.entry().id());
        assertTrue(draw().stream().anyMatch(c -> c.startsWith("text this one stays ")));
    }

    @Test
    void aLongReasonIsShownInTwoLinesWithoutLosingAWord() {
        String why = "a name has to be one that nobody else has used before in any of the lists";
        var refusing = new EditList() {
            public String title() { return "Names"; }
            public String hint() { return ""; }
            public List<Entry> entries() {
                return List.of(new Entry("a", "Old name", "", true, List.of(new Field("name", "Name", Type.TEXT, "a"))));
            }
            public void set(String id, String field, String value) { throw new IllegalArgumentException(why); }
            public void remove(String id) { }
        };
        show(refusing);
        ((TextField) page.control("name")).setText("b");
        String all = String.join(" ", draw().stream().filter(c -> c.startsWith("text ")).map(c -> c.replaceAll("^text (.*) \\S+ #\\w+$", "$1")).toList());
        assertTrue(all.contains("Not saved: " + why), all);
    }
}
