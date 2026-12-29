package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CopilotLayoutTest {
    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    void leavesOtherCardsInPlace(int scale, @TempDir Path folder) {
        for (Id card : List.of(Id.of("dungeons.copilot"), Id.of("dungeons.rooms"))) {
            leavesOtherCardsInPlace(card, scale, folder.resolve(card.value()));
        }
    }

    private static void leavesOtherCardsInPlace(Id card, int scale, Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var without = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> !f.id().equals(card)).toList());
        var before = layout(folder.resolve("before"), without, scale);
        var after = layout(folder.resolve("after"), module, scale);
        Rect own = after.remove(card);
        assertNotNull(own);
        // The arrow under the crosshair belongs to the next step and is there whatever stands around it.
        if (card.equals(Id.of("dungeons.copilot"))) assertNotNull(after.remove(Id.of("dungeons.copilot_aim")));
        if (scale == 3 && card.equals(Id.of("dungeons.copilot"))) {
            // With the HUD's 8 px margin the right column alone fills this height, so one more wide card at the top
            // re-seats it. It keeps its own place, and layout() has checked that nothing overlaps.
            assertEquals(8, own.y());
            assertEquals(before.keySet(), after.keySet());
            return;
        }
        assertEquals(before, after);
    }

    private static Map<Id, Rect> layout(Path folder, ModuleDescriptor module, int scale) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, module);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
        game.hud().setTheme(Themes.MODERN);
        Id rooms = Id.of("dungeons.rooms");
        if (game.hud().widgets().contains(rooms)) {
            game.hud().layout().put(null, rooms, game.hud().defaultLayout(rooms).withHidden(false)); // the player added it
        }
        var editor = new HudEditor(game.hud().layout(), game.hud(), ignored -> {});
        int width = 1920 / scale;
        int height = 1080 / scale;
        editor.setScreen(width, height, scale, VanillaLayout.compute(width, height, VanillaLayout.State.DEFAULT));
        editor.setActivity("dungeons");
        assertEquals(List.of(), editor.overlaps());
        var rects = new LinkedHashMap<>(editor.rects());
        rects.keySet().removeIf(id -> !editor.onCanvas(id));
        return rects;
    }
}
