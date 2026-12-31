package io.github.maltenn.skyblockultimate.core.ui.page;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog.Area;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog.Mark;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MarksPageTest {
    private static final Setting<String> DROPS = MarkStyle.seen("foraging.floor_drops.mark", MarkStyle.OUTLINE);
    private static final Setting<String> VEINS = MarkStyle.place("mining.tunnel_gems.mark", MarkStyle.OUTLINE);
    private static final Setting<Boolean> ON = Setting.toggle("foraging.floor_drops.enabled", true);
    private static final List<Area> AREAS = List.of(
            new Area("galatea", "Galatea and Torrhus", List.of("foraging_3"), List.of(
                    new Mark(DROPS, ON, "Floor Drops", "minecraft:honeycomb_block", -1, "Drop"))),
            new Area("dwarven", "Dwarven Mines", List.of("mining_3"), List.of(
                    new Mark(VEINS, ON, "Glacite gem veins", "minecraft:purple_stained_glass", -1, "Amethyst"))));

    private SettingsStore settings;
    private MarksPage page;
    private UiRoot root;
    private int closed;

    @BeforeEach
    void thread() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
        open("", 640, 360);
    }

    private void open(String mode, float width, float height) {
        page = new MarksPage(settings, AREAS, mode);
        page.onDone(() -> closed++);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, width, height));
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

    private Component at(String label) {
        return root.focusOrder().stream().filter(c -> c.label().equals(label)).findFirst().orElseThrow();
    }

    private void click(String label) {
        Rect b = at(label).bounds();
        var event = new PointerEvent(b.centerX(), b.centerY(), PointerEvent.LEFT, 0);
        root.pointerDown(event);
        root.pointerUp(event);
        draw();
    }

    @Test
    void aClickPicksAndThePictureShowsIt() {
        assertEquals("chosen", at("Floor Drops: Outline").valueText());
        click("Floor Drops: With its name");
        assertEquals(MarkStyle.NAME, settings.get(DROPS));
        assertEquals("", at("Floor Drops: Outline").valueText());
        click("Outlines only");
        assertEquals(MarkStyle.OUTLINE, settings.get(DROPS));
    }

    @Test
    void whatMayNotShowThroughWallsSaysWhy() {
        assertTrue(says("Hypixel"));
        assertTrue(root.focusOrder().stream().noneMatch(c -> c.label().equals("Floor Drops: Through walls")));
        click("Next area");
        assertEquals("dwarven", page.shown());
        click("Glacite gem veins: Both");
        assertEquals(MarkStyle.BOTH, settings.get(VEINS));
        click("Back to usual");
        assertEquals(MarkStyle.OUTLINE, settings.get(VEINS));
        click("Done");
        assertEquals(1, closed);
    }

    @Test
    void itOpensWhereThePlayerIsAndFitsASmallWindow() {
        settings.set(ON, false);
        open("mining_3", 320, 180);
        assertEquals("dwarven", page.shown());
        assertTrue(says("Off in the settings"));
        for (Component c : root.focusOrder()) {
            assertTrue(c.bounds().x() >= 0 && c.bounds().right() <= 320, c.label());
        }
        click("Galatea and Torrhus");
        assertEquals("galatea", page.shown());
    }
}
