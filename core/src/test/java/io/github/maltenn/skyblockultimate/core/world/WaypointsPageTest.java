package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.page.TickPanel;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointsPageTest {
    private final ClientThread thread = new ClientThread();
    private WaypointStore store;
    private WaypointsPage page;
    private UiRoot root;
    private final Clipboard clipboard = new Clipboard.Memory();
    private String here = "hub";
    private final List<String> done = new ArrayList<>();
    private final WaypointsPage.Host host = new WaypointsPage.Host() {
        @Override public String here() { return here; }
        @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(1.5, 70.2, -9.5)); }
        @Override public String area() { return "Village"; }
        @Override public String name(String island) { return island.isEmpty() ? "" : island.substring(0, 1).toUpperCase(Locale.ROOT) + island.substring(1); }
        @Override public IslandNames islands() { return IslandNames.none(); }
        @Override public void chat(String text) { done.add("chat " + text); }
        @Override public void lead(Waypoint to) { done.add("lead " + to.name()); }
    };

    @BeforeEach
    void open(@TempDir Path dir) {
        thread.bindToCurrentThread();
        store = new WaypointStore(thread, dir.resolve("w.json"), Runnable::run, problem -> { });
        store.put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        store.put("hub", new Waypoint("Forge", 5, 60, 8, 0x80FF0000, Waypoint.Mark.OUTLINE));
        store.put("garden", new Waypoint("Desk", 0, 72, 0, -1));
        page = new WaypointsPage(store, "hub", host);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, clipboard));
        root.resize(new Rect(0, 0, 640, 360));
        draw();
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

    private Component named(String label) {
        return page.children().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    @Test
    void placingASavedNameMovesItAndKeepsItsLook() {
        store.place("hub", "forge", 9, 61, 9, 0xFF7AA2F7);
        store.place("hub", "New", 2, 3, 4, 0xFF7AA2F7);
        assertEquals(List.of(new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF),
                new Waypoint("forge", 9, 61, 9, 0x80FF0000, Waypoint.Mark.OUTLINE),
                new Waypoint("New", 2, 3, 4, 0xFF7AA2F7)), store.savedOn("hub"));
    }

    @Test
    void openingAndLookingChangesNothing() {
        int[] changes = {0};
        store.onChange(() -> changes[0]++);
        page.select(1);
        assertEquals("outline", page.marks().value());
        assertEquals("FF0000", named("Colour").valueText());
        page.select(0);
        draw();
        assertEquals(0, changes[0]);
        assertEquals("Bank", page.chosen().name());
    }

    @Test
    void eachPartIsKeptWhileAnotherChanges() {
        page.select(1);
        draw();
        page.marks().choose(3);
        assertEquals(new Waypoint("Forge", 5, 60, 8, 0x80FF0000, Waypoint.Mark.BEAM), store.on("hub").get(1));
        click(named("Color 55FF55"));
        assertEquals(0x8055FF55, store.on("hub").get(1).argb());
        ((io.github.maltenn.skyblockultimate.core.ui.widget.Slider) named("Opacity")).setValue(0);
        assertEquals(10, Math.round((store.on("hub").get(1).argb() >>> 24) / 2.55), "never invisible");
        assertEquals("Bank", store.on("hub").getFirst().name(), "the order stays");
        assertEquals(1, store.on("garden").size());
    }

    @Test
    void deletingTheLastOneLeavesAHint() {
        click(named("Delete"));
        assertEquals(2, store.on("hub").size(), "the first press asks");
        assertEquals("Bank", page.chosen().name());
        draw();
        click(named("Sure?"));
        assertEquals("Forge", page.chosen().name());
        click(named("Delete"));
        draw();
        click(named("Sure?"));
        assertNull(page.chosen());
        assertTrue(draw().stream().anyMatch(call -> call.contains("None here")));
        assertTrue(store.on("hub").isEmpty());
    }

    private void type(String label, String text) {
        var field = (TextField) named(label);
        root.focus(field);
        field.setText(text);
        root.key(new KeyEvent(Key.ENTER, 0));
    }

    @Test
    void renamingAndMovingKeepThePlaceInTheList() {
        type("Name", "Vault");
        type("Place", "2, 71 -4");
        assertEquals(new Waypoint("Vault", 2, 71, -4, 0xFF55FFFF), store.savedOn("hub").getFirst());
        assertEquals("Vault", page.chosen().name());
        type("Name", "forge");
        assertEquals("Not saved: there is a forge already", page.message());
        assertEquals("Vault", page.chosen().name());
        type("Name", "VAULT");
        assertEquals("VAULT", store.savedOn("hub").getFirst().name(), "only its letters");
        type("Place", "2 71");
        assertTrue(page.message().startsWith("Not saved: the place is x y z"));
        assertEquals(71, page.chosen().y());
    }

    @Test
    void hiddenOnesStayInTheListAndInTheFile() {
        click(named("Shown"));
        assertFalse(store.savedOn("hub").getFirst().shown());
        store.loadJson(store.toJson());
        assertFalse(store.savedOn("hub").getFirst().shown());
        assertTrue(store.savedOn("hub").get(1).shown());
        assertEquals(0x80FF0000, store.savedOn("hub").get(1).argb());
    }

    @Test
    void aRouteStandsTogetherAndHidesTogether() {
        for (int stop : new int[] {2, 1, 3}) store.put("hub", new Waypoint("Vein " + stop, stop, 60, 0, -1));
        page = new WaypointsPage(store, "hub", host);
        page.select(2);
        assertEquals("Vein 1", page.entry().name());
        assertEquals("Vein", page.entry().group());
        root = new UiRoot(page, root.context());
        root.resize(new Rect(0, 0, 640, 360));
        draw();
        var heading = root.focusOrder().stream().filter(c -> c.label().equals("Vein")).findFirst().orElseThrow();
        root.focus(heading);
        root.key(new KeyEvent(Key.SPACE, 0));
        assertEquals(List.of(true, true, false, false, false), store.savedOn("hub").stream().map(Waypoint::shown).toList());
        assertEquals("Vein 1", page.chosen().name());
    }

    @Test
    void newStartsFromWhereThePlayerStands() {
        click(named("New"));
        assertEquals("Village", ((TextField) named("Name")).state().text());
        assertEquals("1 70 -10", ((TextField) named("Place")).state().text());
        root.key(new KeyEvent(Key.ENTER, 0));
        assertEquals(new Waypoint("Village", 1, 70, -10, 0xFF7AA2F7), store.savedOn("hub").getLast());
        click(named("New"));
        assertEquals("Village (2)", ((TextField) named("Name")).state().text(), "never a stop of a route");
        assertTrue(RouteNames.groupsOf(List.of(new Waypoint("Village", 0, 0, 0, -1), new Waypoint("Village (2)", 0, 0, 0, -1),
                new Waypoint("Village (3)", 0, 0, 0, -1)), "hub").stream().noneMatch(WaypointSet.Group::ordered));
    }

    @Test
    void shareWritesTheLineEveryModReads() {
        click(named("Share"));
        click(named("Lead"));
        assertEquals(List.of("chat x: 1, y: 70, z: -3 | Bank", "lead Bank"), done);
        here = "garden";
        assertTrue(page.children().stream().noneMatch(c -> c.label().equals("Lead")), "no line to another island");
    }

    private TickPanel panel() {
        return (TickPanel) page.children().getLast();
    }

    private void press(String label) {
        draw();
        var all = new ArrayList<>(panel().children());
        all.addAll(rows());
        click(all.stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow(
                () -> new AssertionError(label + " not in " + all.stream().map(Component::label).toList())));
    }

    private List<Component> rows() {
        draw();
        return panel().children().getFirst().children();
    }

    @Test
    void whatWasCopiedComesBackOnAnyIsland() {
        for (int stop = 1; stop <= 3; stop++) store.put("hub", new Waypoint("Vein " + stop, stop, 60, 0, 0xFF112233));
        click(named("Export"));
        assertEquals("Export from Hub, Keeps names, colours and islands", panel().label());
        press("Waypoints, 2 points");
        press("Copy");
        assertEquals("Copied 3 waypoints for SBU", panel().line());
        press("Back");
        ((Dropdown) named("Island")).choose(1);
        assertEquals("garden", page.island());
        assertEquals("Desk", page.chosen().name());
        click(named("Import"));
        assertEquals("3 waypoints", panel().line());
        assertTrue(page.label().contains("Import from SBU"));
        assertTrue(rows().getFirst().label().endsWith("3 stops · Hub · replaces 3"));
        press("All to Garden");
        assertTrue(rows().getFirst().label().endsWith("3 stops · Garden"));
        assertEquals(1, store.savedOn("garden").size(), "nothing before the button");
        press("Import");
        assertEquals(4, store.savedOn("garden").size());
        assertEquals("Vein 1", page.chosen().name());
        assertEquals("Imported 3 waypoints into 1 route on garden", page.message());
        assertEquals(5, store.savedOn("hub").size());
    }

    @Test
    void leftOutGroupsStayOut() {
        clipboard.set("1 2 3 A");
        click(named("Import"));
        press(rows().getFirst().label());
        assertEquals("Nothing to import", panel().line());
        press("Import");
        assertEquals(2, store.savedOn("hub").size());
        root.key(new KeyEvent(Key.ESCAPE, 0));
        assertEquals("Bank", page.chosen().name());
        assertTrue(page.label().startsWith("Waypoints, Bank"));
    }

    /** Enter on Import opens the question with its own Import in use: only a new press may answer it. */
    @Test
    void aHeldKeyAnswersNoQuestion() {
        clipboard.set("9 9 9 Bank");
        root.focus(named("Import"));
        root.key(new KeyEvent(Key.ENTER, 0));
        assertEquals("Import", root.focused().label());
        assertTrue(root.heldPress(Key.ENTER));
        assertTrue(root.heldPress(Key.SPACE));
        root.key(new KeyEvent(Key.ESCAPE, 0));
        root.focus(named("Name"));
        assertFalse(root.heldPress(Key.SPACE), "typing repeats");
        assertFalse(root.heldPress(Key.LEFT));
    }

    /** The rows to import flip with Space: held down it would end on whatever the last repeat left. */
    @Test
    void aHeldSpaceTurnsARowOnce() {
        clipboard.set("1 2 3 A");
        click(named("Import"));
        var row = rows().getFirst();
        String before = row.valueText();
        root.focus(row);
        root.key(new KeyEvent(Key.SPACE, 0));
        assertNotEquals(before, row.valueText());
        assertTrue(root.heldPress(Key.SPACE));
    }

    @Test
    void aWrongPasteSaysWhy() {
        click(named("Import"));
        assertTrue(panel().line().startsWith("Copy waypoints from"));
        clipboard.set("hello");
        click(named("Import"));
        assertTrue(panel().line().startsWith("Not a waypoint export"));
        press("Cancel");
        assertEquals("Bank", page.chosen().name());
    }

    @Test
    void aWholeRouteGoesWithTwoPresses() {
        for (int stop = 1; stop <= 3; stop++) store.put("hub", new Waypoint("Vein " + stop, stop, 60, 0, -1));
        click(named("Export"));
        press("Waypoints, 2 points");
        press("Delete");
        assertEquals("Deletes 3 waypoints", panel().line());
        assertEquals(5, store.savedOn("hub").size());
        press("Sure?");
        assertEquals(List.of("Bank", "Forge"), store.savedOn("hub").stream().map(Waypoint::name).toList());
        assertEquals("Deleted 3 waypoints", page.message());
    }

    @Test
    void fitsASmallScreenByKeyboardToo() {
        root.resize(new Rect(0, 0, 320, 240));
        draw();
        var sheet = new Rect(8, 6, 304, 228);
        for (var c : page.children()) {
            var b = c.bounds();
            assertTrue(b.x() >= sheet.x() && b.right() <= sheet.right() && b.bottom() <= sheet.bottom(), c.label() + " " + b);
        }
        for (String each : List.of("Island", "Import", "Export", "Share", "Lead", "Name", "Shown", "Delete"))
            assertTrue(root.focusOrder().stream().anyMatch(c -> c.label().equals(each)), each);
        var tools = List.of(named("New"), named("Share"), named("Lead"), named("Import"), named("Export"), named("Delete"));
        for (int i = 1; i < tools.size(); i++) assertTrue(tools.get(i - 1).bounds().right() < tools.get(i).bounds().x());
        assertTrue(named("Search").bounds().right() < page.closeButton().bounds().x());
        assertTrue(named("Island").bounds().right() < named("Search").bounds().x());
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        WithoutMouse.check(root);
    }
}
