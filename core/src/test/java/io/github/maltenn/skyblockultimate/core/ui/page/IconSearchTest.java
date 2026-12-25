package io.github.maltenn.skyblockultimate.core.ui.page;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class IconSearchTest {
    private final IconSearch search = new IconSearch(() -> Map.of("minecraft:compass", "Compass",
            "minecraft:recovery_compass", "Recovery Compass", "ASPECT_OF_THE_END", "Aspect of the End",
            "WISHING_COMPASS", "Wishing Compass", "minecraft:end_stone", "End Stone", "BEND", "Bend"));

    private List<String> find(String typed) {
        return search.find(typed).stream().map(IconSearch.Icon::id).toList();
    }

    @Test
    void findsByWordsOfTheNameOrTheId() {
        assertEquals(List.of("minecraft:compass", "WISHING_COMPASS", "minecraft:recovery_compass"), find("compass"));
        assertEquals(find("compass"), find("minecraft:compass"));
        assertEquals(List.of("ASPECT_OF_THE_END"), find("aspect end"));
        assertEquals("minecraft:end_stone", find("end").getFirst());
        assertEquals("BEND", find("end").getLast());
        assertEquals(List.of(), find(" "));
        assertEquals(List.of(), find("nothing"));
    }

    @Test
    void aLetterThatFitsEverythingDoesNotFreezeTheGame() {
        var many = new HashMap<String, String>();
        for (int i = 0; i < 7000; i++) many.put("ENCHANTED_DRAGON_HELMET_" + i, "Enchanted Dragon Helmet " + i);
        var all = new IconSearch(() -> many);
        assertEquals(12, all.find("helmet").size());
        long start = System.nanoTime();
        for (int i = 0; i < 30; i++) all.find("e");
        // It took 150 ms for each letter on the client thread.
        assertTrue(System.nanoTime() - start < 1_500_000_000L);
    }

    @Test
    void onASmallWindowTheResultsStayOnTheSheet() {
        var names = new HashMap<String, String>();
        for (int i = 10; i < 30; i++) names.put("GEM_" + i, "Gem " + i);
        var page = new ListPage(new EditList() {
            public String title() { return "Shortcuts"; }
            public String hint() { return ""; }
            public List<Entry> entries() {
                return List.of(new Entry("a", "Forge", "", "", true, 0, "", true,
                        List.of(new Field("icon", "Icon", Type.ICON, "minecraft:stone"))));
            }
            public void set(String id, String field, String value) {}
            public void remove(String id) {}
        }).icons(new IconSearch(() -> names));
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        var root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 320, 240));
        root.render(new RecordingPainter());
        var field = (TextField) page.control("icon");
        root.focus(field);
        field.setText("gem");
        root.render(new RecordingPainter());
        int at = page.children().indexOf(field);
        int shown = 0;
        for (var child : page.children().subList(at + 1, page.children().size())) {
            if (!child.label().startsWith("Gem")) continue;
            shown++;
            assertTrue(child.bounds().right() <= 312, () -> child.label() + " at " + child.bounds());
        }
        assertTrue(shown >= 6, "shown " + shown);
    }

    @Test
    void resultsShowOnlyWhileTheFieldIsInUseAndOneClickTakesOne() {
        var saved = new ArrayList<String>();
        var page = new ListPage(new EditList() {
            public String title() { return "Shortcuts"; }
            public String hint() { return ""; }
            public List<Entry> entries() {
                String icon = saved.isEmpty() ? "minecraft:stone" : saved.getLast();
                return List.of(new Entry("a", "Forge", "Sends /warp forge", "", true, 0, icon, true,
                        List.of(new Field("icon", "Icon", Type.ICON, icon), new Field("label", "Name", Type.TEXT, "Forge"))));
            }
            public void set(String id, String field, String value) { saved.add(value); }
            public void remove(String id) {}
        }).icons(search);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        var root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        root.render(new RecordingPainter());
        int quiet = page.children().size();
        var field = (TextField) page.control("icon");
        root.focus(field);
        field.setText("wishing");
        root.render(new RecordingPainter());
        assertEquals(quiet + 1, page.children().size());
        var pick = page.children().get(page.children().indexOf(field) + 1);
        assertEquals("Wishing Compass", pick.label());
        assertTrue(pick.bounds().bottom() <= field.bounds().y(), "never over the fields");
        var at = new PointerEvent(pick.bounds().x() + 5, pick.bounds().y() + 5, PointerEvent.LEFT, 0);
        root.pointerDown(at);
        root.pointerUp(at);
        assertEquals("WISHING_COMPASS", saved.getLast());
        assertSame(field, root.focused());
        root.focus(page.control("label"));
        assertEquals(quiet, page.children().size());
    }
}
