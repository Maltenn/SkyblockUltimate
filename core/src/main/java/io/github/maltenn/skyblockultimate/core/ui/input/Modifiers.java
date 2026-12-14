package io.github.maltenn.skyblockultimate.core.ui.input;

/** Bit flags for held modifier keys. {@link #CTRL} also stands for Command on macOS. */
public final class Modifiers {
    public static final int NONE = 0;
    public static final int SHIFT = 1;
    public static final int CTRL = 2;
    public static final int ALT = 4;

    private Modifiers() {
    }

    public static boolean shift(int mods) {
        return (mods & SHIFT) != 0;
    }

    public static boolean ctrl(int mods) {
        return (mods & CTRL) != 0;
    }

    public static boolean alt(int mods) {
        return (mods & ALT) != 0;
    }
}
