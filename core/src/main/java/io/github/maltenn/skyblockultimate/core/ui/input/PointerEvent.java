package io.github.maltenn.skyblockultimate.core.ui.input;

/**
 * A mouse event in UI space (GUI pixels). The platform converts from window pixels in exactly one
 * place, so editor maths never mixes coordinate spaces.
 *
 * @param button 0 left, 1 right, 2 middle; -1 for a move with no button
 */
public record PointerEvent(float x, float y, int button, int modifiers) {
    public static final int LEFT = 0;
    public static final int RIGHT = 1;

    public boolean shift() {
        return Modifiers.shift(modifiers);
    }

    public boolean ctrl() {
        return Modifiers.ctrl(modifiers);
    }

    public boolean alt() {
        return Modifiers.alt(modifiers);
    }
}
