package io.github.maltenn.skyblockultimate.platform;

/**
 * The key whose press the mod kept from the game. While it is held the operating system repeats it, and the game
 * counts each repeat as a new press, so the repeats have to be kept back too, also in a menu that opened meanwhile.
 */
public final class SwallowedKey {
    private static final int RELEASE = 0, PRESS = 1;

    /** What the game's keyboard hook asks. */
    public static final SwallowedKey GAME = new SwallowedKey();

    private boolean held;
    private int key;

    /** The press of this key was kept from the game. */
    public void swallow(int key) {
        held = true;
        this.key = key;
    }

    /** Call first for every key event. True for a repeat that belongs to the kept press. */
    public boolean repeat(int action, int key) {
        if (!held || this.key != key) return false;
        if (action == PRESS || action == RELEASE) {
            held = false;
            return false;
        }
        return true;
    }
}
