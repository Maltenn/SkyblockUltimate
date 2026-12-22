package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    @ValueSource(ints = {1, 2, 3})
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
}
