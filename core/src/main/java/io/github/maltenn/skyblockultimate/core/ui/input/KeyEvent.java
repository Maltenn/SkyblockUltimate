package io.github.maltenn.skyblockultimate.core.ui.input;

/** A key press or repeat. Typed characters arrive separately as code points. */
public record KeyEvent(Key key, int modifiers) {
    public boolean shift() {
        return Modifiers.shift(modifiers);
    }

    public boolean ctrl() {
        return Modifiers.ctrl(modifiers);
    }
}
