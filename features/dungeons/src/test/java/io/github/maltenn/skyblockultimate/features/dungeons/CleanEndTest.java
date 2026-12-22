package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CleanEndTest {
    @Test
    void defeatUntilTransferAndMuteUntilScore() {
        var end = new CleanEnd();
        for (String floor : List.of("F3", "M3", "F7")) {
            assertFalse(end.mute());
            assertEquals(EndScene.NONE, end.scene(true, true, true));
            end.defeat(floor);
            assertTrue(end.mute());
            assertEquals(EndScene.NONE, end.scene(false, true, true));
            var scene = end.scene(true, true, true);
            assertTrue(scene.hide());
            assertTrue(scene.keepPlayers());
            assertEquals(floor.equals("F7") ? Set.of() : Set.of("minecraft:guardian"), scene.keepTypes());
            assertTrue(end.scene(true, false, false).keepTypes().isEmpty());
            assertFalse(end.scene(true, false, false).keepPlayers());
            end.score();
            end.defeat(floor);
            assertFalse(end.mute());
            assertEquals(scene, end.scene(true, true, true));
            end.reset();
        }
    }
}
