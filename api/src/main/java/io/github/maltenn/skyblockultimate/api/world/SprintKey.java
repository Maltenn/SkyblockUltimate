package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/**
 * Minecraft's own sprint key and its own Hold or Toggle option (Options, Controls). Nothing here can press the key,
 * start a sprint or move the player: Hypixel names auto-sprint as not allowed. Client thread only.
 */
@Experimental
public interface SprintKey {
    /**
     * Whether the game counts the sprint key as pressed: held down, or switched on by a press. Keeps its last value
     * while a screen is open, because the game puts the key back when the screen closes. Absent outside a world.
     */
    ValueKey<Boolean> ON = ValueKey.of("pc.sprint_key_on", Boolean.class);

    /** Whether Minecraft's option is on Toggle: one press starts and the next one stops. */
    ValueKey<Boolean> TOGGLES = ValueKey.of("pc.sprint_key_toggles", Boolean.class);

    /** Sets Minecraft's option to Toggle, or to Hold. Counts from the next tick; the last call wins. */
    void toggles(boolean value);
}
