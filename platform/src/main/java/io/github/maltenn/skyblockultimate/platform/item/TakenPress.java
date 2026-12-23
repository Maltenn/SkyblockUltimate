package io.github.maltenn.skyblockultimate.platform.item;

/**
 * A mouse press our own buttons took over a menu. Minecraft 26.4 puts down, or throws, a carried stack when the
 * button is let go, not when it is pressed, so the release that belongs to such a press must be taken too.
 */
final class TakenPress {
    private static final int NONE = Integer.MIN_VALUE;
    private int button = NONE;

    /** @return {@code allowed} */
    boolean press(int button, boolean allowed) {
        if (!allowed) this.button = button;
        else if (this.button == button) this.button = NONE;
        return allowed;
    }

    /** Whether the menu may see this release. */
    boolean release(int button) {
        if (this.button != button) return true;
        this.button = NONE;
        return false;
    }
}
