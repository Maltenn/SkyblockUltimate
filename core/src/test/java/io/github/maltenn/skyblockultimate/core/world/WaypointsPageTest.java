package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointsPageTest {
    private final ClientThread thread = new ClientThread();
    private WaypointStore store;
    private WaypointsPage page;
    private UiRoot root;

    @BeforeEach
    void open(@TempDir Path dir) {
        thread.bindToCurrentThread();
        store = new WaypointStore(thread, dir.resolve("w.json"), Runnable::run, problem -> { });
        store.put("hub", new Waypoint("Bank", 1, 70, -3, 0xFF55FFFF));
        store.put("hub", new Waypoint("Forge", 5, 60, 8, 0x80FF0000, Waypoint.Mark.OUTLINE));
        store.put("garden", new Waypoint("Desk", 0, 72, 0, -1));
        page = new WaypointsPage(store, "hub");
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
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
        click(named("Colour 55FF55"));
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

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        WithoutMouse.check(root);
    }
}
