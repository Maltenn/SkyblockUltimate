package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SprintKey;
import io.github.maltenn.skyblockultimate.core.world.SprintKeyState;
import net.minecraft.client.Minecraft;

/**
 * Sets the game's own Sprint: Hold/Toggle option and reads the key. It never presses the key: only the player's own
 * press turns sprinting on, also after the game has forgotten it (docs/everyday.md, "Sprint key").
 */
final class SprintKeyHost {
    private final SprintKeyState state;
    private final ValuePublisher<Boolean> on;
    private final ValuePublisher<Boolean> toggles;

    SprintKeyHost(SprintKeyState state, Values values) {
        this.state = state;
        on = values.publish(SprintKey.ON);
        toggles = values.publish(SprintKey.TOGGLES);
    }

    void tick(Minecraft client) {
        var option = client.options.toggleSprint();
        state.take().filter(value -> !value.equals(option.get())).ifPresent(value -> {
            option.set(value);
            // On Hold a key that a press had switched on would stay on until it is pressed again.
            if (!value) client.options.keySprint.setDown(false);
        });
        toggles.set(option.get());
        if (client.player == null) {
            on.clear();
        } else if (client.gui.screen() == null) {
            on.set(client.options.keySprint.isDown());
        }
    }
}
