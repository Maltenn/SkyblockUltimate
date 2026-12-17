package io.github.maltenn.skyblockultimate.platform.ui;

import net.minecraft.client.input.KeyEvent;

/**
 * Typing taken from key presses, for our own text boxes.
 *
 * <p>Minecraft 26.4 runs on SDL3. SDL only sends text (the character events behind
 * {@code charTyped}) while a vanilla text box has asked for text input, so a box we draw ourselves
 * (the menu search, the settings search) never receives a character: in the 2026-12-17 playtest
 * nothing could be typed into either. Key presses always arrive, and {@link KeyEvent#keycode()} is
 * the character the key makes in the player's keyboard layout (SDL keycode), so the boxes type
 * from that instead. Key positions ({@link KeyEvent#key()}) are SDL scancodes, the values of
 * {@code InputConstants.KEY_*}; modifiers are SDL bits, so always use the event's
 * {@code hasShiftDown()}-style methods rather than comparing numbers.
 */
public final class KeyText {
    /** SDL marks keycodes of keys without a character (arrows, F keys) with this bit. */
    private static final int SCANCODE_MASK = 1 << 30;
    private static final String PLAIN = "1234567890-=[]\\;',./`";
    private static final String SHIFTED = "!@#$%^&*()_+{}|:\"<>?~";

    private KeyText() {
    }

    /** The character this press types, or 0 when it types nothing (control keys, shortcuts). */
    public static int typed(KeyEvent event) {
        if (event.hasControlDown() || event.hasControlDownWithQuirk() || event.hasAltDown()) {
            return 0;
        }
        return typed(event.keycode(), event.hasShiftDown());
    }

    /** {@link #typed(KeyEvent)} on its parts, for tests. */
    static int typed(int keycode, boolean shift) {
        if (keycode < 32 || keycode == 127 || (keycode & SCANCODE_MASK) != 0
                || !Character.isValidCodePoint(keycode) || Character.isISOControl(keycode)) {
            return 0;
        }
        if (!shift) {
            return keycode;
        }
        if (Character.isLetter(keycode)) {
            return Character.toUpperCase(keycode);
        }
        int at = PLAIN.indexOf(keycode);
        return at >= 0 ? SHIFTED.charAt(at) : keycode;
    }
}
