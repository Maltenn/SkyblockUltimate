package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.SprintKey;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Optional;

/** Holds what the option should be until the platform takes it. */
public final class SprintKeyState implements SprintKey {
    private final ClientThread thread;
    private Boolean wanted;

    public SprintKeyState(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public void toggles(boolean value) {
        thread.check("SprintKey.toggles");
        wanted = value;
    }

    /** The last wish not carried out yet; empty from then on, so the player's own change in Controls stays. */
    public Optional<Boolean> take() {
        thread.check("SprintKey.take");
        var out = Optional.ofNullable(wanted);
        wanted = null;
        return out;
    }
}
