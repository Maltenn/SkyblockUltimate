package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Issue #959: every combat card at once in the HUD editor, none on another. */
class CombatLayoutTest {
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void noCardsOverlap(int scale, @TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().getFirst());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.kernel().features().setEverywhere(true); // as the open editor does
        game.hud().setTheme(Themes.MODERN);
        var editor = new HudEditor(game.hud().layout(), game.hud(), ignored -> { });
        int width = 1920 / scale;
        int height = 1080 / scale;
        editor.setScreen(width, height, scale, VanillaLayout.compute(width, height, VanillaLayout.State.DEFAULT));
        editor.setActivity("combat");
        assertEquals(List.of(), editor.overlaps());
    }

    /** The game test's window: 480 x 270 at GUI scale 4, with the bars, the scoreboard and the chat in the way. */
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    void noCardsOverlapBesideTheGame(int scale, @TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().getFirst());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.kernel().features().setEverywhere(true);
        game.hud().setTheme(Themes.MODERN);
        var editor = new HudEditor(game.hud().layout(), game.hud(), ignored -> { });
        int width = 1920 / scale;
        int height = 1080 / scale;
        editor.setScreen(width, height, scale, VanillaLayout.compute(width, height, VanillaLayout.State.DEFAULT));
        editor.setReserved(List.of(VanillaLayout.bottomZone(width, height),
                new Rect(width - 118, height / 2f - 60, 114, 104), new Rect(0, height - 80, 230, 43)));
        editor.setActivity("combat");
        var rects = editor.rects();
        var on = editor.widgets().stream().filter(editor::onCanvas).toList();
        double area = on.stream().mapToDouble(id -> rects.get(id).width() * rects.get(id).height()).sum();
        List<String> pairs = new java.util.ArrayList<>();
        for (int i = 0; i < on.size(); i++) {
            for (int j = i + 1; j < on.size(); j++) {
                if (rects.get(on.get(i)).intersects(rects.get(on.get(j)))) {
                    pairs.add(on.get(i) + " " + rects.get(on.get(i)) + " / " + on.get(j) + " " + rects.get(on.get(j)));
                }
            }
        }
        assertEquals(List.of(), pairs, on.size() + " cards, " + Math.round(area) + " of " + width * height);
    }
}
