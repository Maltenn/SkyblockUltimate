package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays.Guide;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HarpTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789abc";
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        var selected = module.features().stream().filter(f -> f.id().value().equals("items.harp")).toList();
        game = ReplayHarness.withServices(dir, Instant::now,
                new ModuleDescriptor(module.id(), module.dependsOn(), selected));
        game.warp("mini1A", "foraging_1", "Apple", PROFILE);
    }

    private Menu open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        return current().orElseThrow();
    }

    private Optional<Menu> current() {
        return game.kernel().services().get(SkyblockState.class).menu();
    }

    @Test void columnsSurviveRedrawsAndLeaveOtherGuidesAlone() {
        var marks = game.services().slotOverlays();
        var menu = open("Harp - Amazing Grace");
        assertEquals(Optional.of("Amazing Grace"), menu.titleDetail());
        for (int i = 0; i < 90; i++) {
            var mark = marks.guide(i, menu);
            if (i >= 37 && i <= 43) {
                assertEquals(Integer.toString(i - 36), mark.orElseThrow().mark().text().orElseThrow());
            } else assertTrue(mark.isEmpty());
        }
        game.accept(new Facts.MenuContents(1, List.of()));
        assertSame(marks.guide(42, menu), marks.guide(42, current().orElseThrow()));
        var other = Optional.of(new Guide("", SlotDecoration.text("X", 0xffffff)));
        var registration = marks.addGuides(Id.of("other"), (slot, m) -> other);
        try {
            assertSame(other, marks.guide(32, menu));
            for (String title : List.of("Melody", "Melody \u266b", "Harpy \u279c Instant Buy", "Chest")) {
                var unrelated = open(title);
                assertNotEquals("harp", unrelated.type());
                assertSame(other, marks.guide(42, unrelated));
            }
        } finally {
            registration.close();
        }
    }

    @Test void onlyPlayableStacksAreQuietAndChangesApplyImmediately() {
        var menu = open("Harp - Hymn to the Joy");
        var tips = game.services().tooltips();
        assertFalse(tips.hideMenuTooltip(menu, 42, "blue_terracotta"));
        game.kernel().settings().set(Harp.QUIET, true);
        for (int i = 37; i <= 43; i++) assertTrue(tips.hideMenuTooltip(menu, i, "blue_terracotta"));
        assertTrue(tips.hideMenuTooltip(menu, 33, "blue_wool"));
        assertTrue(tips.hideMenuTooltip(menu, 42, "quartz_block"));
        assertFalse(tips.hideMenuTooltip(menu, 42, "paper"));
        assertFalse(tips.hideMenuTooltip(menu, 33, "blue_terracotta"));
        for (int slot : List.of(0, 9, 35, 36, 44, 49, 55)) assertFalse(tips.hideMenuTooltip(menu, slot, "blue_wool"));
        assertFalse(tips.hideMenuTooltip(open("Melody"), 42, "blue_terracotta"));
        game.kernel().settings().set(Harp.QUIET, false);
        assertFalse(tips.hideMenuTooltip(menu, 33, "blue_wool"));
    }

    @Test void closeDisableAndWarp() {
        var menu = open("Harp - Amazing Grace");
        var marks = game.services().slotOverlays();
        game.kernel().settings().set(Harp.QUIET, true);
        var enabled = Setting.toggle("items.harp.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(marks.guide(37, menu).isEmpty());
        assertFalse(game.services().tooltips().hideMenuTooltip(menu, 37, "red_wool"));
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(marks.guide(37, menu).isPresent());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(current().isEmpty());
        open("Harp - Amazing Grace");
        game.warp("mini2A", "hub", "Apple", PROFILE);
        assertTrue(current().isEmpty());
        assertTrue(marks.guide(37, open("Melody")).isEmpty());
        assertTrue(marks.guide(37, open("Harp - Amazing Grace")).isPresent());
    }
}
