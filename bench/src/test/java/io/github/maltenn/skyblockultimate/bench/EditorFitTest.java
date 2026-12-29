package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An activity with all its cards on, in the HUD editor at the size most players have (480 x 270): keeping clear of the
 * scoreboard, the bars and the chat never puts a card on another. The text here is wider than the game's, so a few
 * overlap either way; the client game test checks with the real fonts that none does.
 */
class EditorFitTest {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 270;

    @Test
    void keepingClearOfTheGamePutsNoCardOnAnother(@TempDir Path folder) {
        ReplayHarness harness = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T18:00:00Z"),
                Bench.modules().toArray(ModuleDescriptor[]::new));
        harness.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000");
        harness.kernel().features().setEverywhere(true);
        harness.ticks(2);
        harness.hud().setCardLook(CardLook.BADGE);
        // What a player who likes cards has added to the few that are there.
        for (String card : List.of("garden.contest_medals", "garden.visitor_stock", "mining.hud", "mining.tunnels_map",
                "combat.health", "combat.kuudra_supplies", "combat.kuudra_health", "everyday.pet", "everyday.event_timers")) {
            harness.hud().layout().put(null, Id.of(card), harness.hud().defaultLayout(Id.of(card)).withHidden(false));
        }
        HudEditor editor = new HudEditor(harness.hud().layout(), harness.hud(), id -> { });
        Rect board = new Rect(357, 80, 123, 80);
        editor.setScreen(WIDTH, HEIGHT, 4, Map.of(VanillaElement.SIDEBAR, board,
                VanillaElement.BOSS_BAR, new Rect(149, 3, 182, 14)));
        editor.setKeepClear(Set.of(VanillaElement.BOSS_BAR));
        List<String> without = covered(editor);
        editor.setReserved(List.of(VanillaLayout.bottomZone(WIDTH, HEIGHT), board, new Rect(0, 200, 240, 30)));
        List<String> with = covered(editor);
        assertEquals(without, with);
    }

    private static List<String> covered(HudEditor editor) {
        List<String> covered = new ArrayList<>();
        for (String activity : List.of("farming", "mining", "combat", "kuudra", "dungeons")) {
            editor.setActivity(activity);
            Map<Id, Rect> rects = editor.rects();
            List<Id> on = editor.widgets().stream().filter(editor::onCanvas).toList();
            assertTrue(on.size() > 2, activity + " has cards");
            for (int i = 0; i < on.size(); i++) {
                for (int j = i + 1; j < on.size(); j++) {
                    if (rects.get(on.get(i)).intersects(rects.get(on.get(j)))) {
                        covered.add(activity + ": " + on.get(i) + " / " + on.get(j));
                    }
                }
            }
        }
        return covered;
    }
}
