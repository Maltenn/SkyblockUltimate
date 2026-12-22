package io.github.maltenn.skyblockultimate.platform.chat;

import java.util.function.BooleanSupplier;

/** Tells a new press of a key from the keyboard repeating one that is still down. */
final class PressOnce {
    private boolean held;

    /**
     * Once per tick.
     *
     * @param clicked whether the game counted a press since the last tick
     * @param screenOpen whether a screen takes the keyboard: a key held from there is typing, not a press
     * @param down whether the key is down on the keyboard now; asked only when it matters
     */
    boolean fresh(boolean clicked, boolean screenOpen, BooleanSupplier down) {
        boolean fresh = clicked && !held && !screenOpen;
        held = (held || clicked || screenOpen) && down.getAsBoolean();
        return fresh;
    }
}
