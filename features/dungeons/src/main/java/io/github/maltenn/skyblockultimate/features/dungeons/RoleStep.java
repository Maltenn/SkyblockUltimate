package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;

/**
 * What the player's role asks for now.
 *
 * @param tile a square of the room it is about, -1 for none
 * @param route the doors to go through from here, as edges of {@link MapDecoder}
 */
record RoleStep(String id, String text, int tile, List<Integer> route) {
    static final ValueKey<RoleStep> KEY = ValueKey.of("dungeons.role_next", RoleStep.class);

    static RoleStep here(String id, String text) {
        return new RoleStep(id, text, -1, List.of());
    }
}
