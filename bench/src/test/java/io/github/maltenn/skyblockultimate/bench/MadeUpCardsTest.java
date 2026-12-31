package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A card may be opened while its subject is not there (the details key, the pointer): it must be empty then, not show
 * the numbers made up for the HUD editor. Seen live on 2026-12-30: "Fire pillar 4.2s left" for 35 s without a pillar.
 */
class MadeUpCardsTest {
    /** What these say is true at any time: the calendar, and what is not known yet. */
    private static final Set<String> TRUE = Set.of("everyday.bank_interest", "everyday.connection", "everyday.event_timers",
            "everyday.mayor");

    @Test void aCardWithoutItsSubjectShowsNoPreviewNumbers(@TempDir Path folder) {
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(Bench.START),
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(game, Presets.EVERYTHING);
        var made = new TreeMap<String, String>();
        int server = 0;
        for (String island : TourScenes.ISLANDS) {
            game.warp("mini" + ++server + "Q", island, "Apple", "00000000-0000-0000-0000-000000000001");
            game.ticks(2);
            game.hud().frame(Bench.nothing(), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
            for (var id : game.hud().widgets()) {
                var widget = game.hud().widget(id);
                if (TRUE.contains(id.value()) || widget.happening() == null || game.hud().happening(id)) continue;
                String text = game.hud().text(id);
                if (text.matches("(?s).*[1-9].*")) made.put(id.value(), island + ": " + text);
            }
        }
        assertEquals(Map.of(), made);
    }
}
