package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.TooltipScroll;
import io.github.maltenn.skyblockultimate.api.item.TooltipScroll.Rules;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TooltipScrollingTest {
    @Test
    void ownsOnlyCurrentRulesEvenOutsideSkyblock(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var settings = game.kernel().settings();
        var enabled = Setting.toggle("items.tooltip_scroll.enabled", true);
        assertTrue(settings.get(enabled));
        // The harness activates ALWAYS features before we can install a platform source.
        settings.set(enabled, false);
        game.kernel().features().refresh();
        var open = new ArrayList<Rules>();
        game.services().setTooltipScroll(new TooltipScroll() {
            public boolean available() { return true; }
            public Subscription allow(Rules rules) {
                open.add(rules);
                return () -> open.remove(rules);
            }
        });
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(List.of(new Rules(20, true)), open);
        assertThrows(IllegalArgumentException.class, () -> settings.set(TooltipScrolling.STEP, 90L));
        assertEquals(60, new Rules(90, true).step());
        settings.set(TooltipScrolling.STEP, 60L);
        assertEquals(List.of(new Rules(60, true)), open);
        settings.set(TooltipScrolling.IN_CHAT, false);
        assertEquals(List.of(new Rules(60, false)), open);
        settings.set(TooltipScrolling.REVERSED, true);
        assertEquals(List.of(new Rules(60, false, true)), open);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(open.isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors()::toString);
    }
}
