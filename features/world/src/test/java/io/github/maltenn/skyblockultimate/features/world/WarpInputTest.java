package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WarpInputTest {
    @Test
    void recognisesOnlyCompleteCommands() {
        Map.of("/warp castle", "castle", "/WARP Castle ", "castle", "/travel wiz", "wizard_tower",
                "/hub", "hub", "/is", "home", "/warpforge", "forge", "/savethejerrys", "jerry",
                "/warp island", "home", "/warp home", "home").forEach((text, id) ->
                assertEquals(id, WarpInput.parse(text).id().orElseThrow()));
        for (String text : List.of("/warp", "/warp nowhere", "/warp castle extra", "hello", "/pc /warp castle"))
            assertTrue(WarpInput.parse(text).id().isEmpty());
    }

    @Test
    void hintsOnlyForWarpArguments() {
        for (String text : List.of("/warp", "/warp ", "/travel"))
            assertEquals("", WarpInput.parse(text).prefix().orElseThrow());
        assertEquals("ca", WarpInput.parse("/WARP ca").prefix().orElseThrow());
        for (String text : List.of("/warpforge", "/war", "!vq", "/warp ca stle"))
            assertFalse(WarpInput.parse(text).prefix().isPresent());
    }
}
