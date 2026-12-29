package io.github.maltenn.skyblockultimate.platform.chat;

/** Tells a short press of a key from a long one. */
public final class TapOrHold {
    /** Half a second. */
    static final int HOLD_TICKS = 10;

    /** What a press turned out to be. */
    public enum Press { NONE, TAP, HOLD }

    private boolean on;
    private int ticks;

    /**
     * Once per tick.
     *
     * @param fresh whether a press began since the last tick ({@link PressOnce})
     * @param down whether the key is down now
     * @param screenOpen whether a screen takes the keyboard: that ends a press without a word
     */
    public Press tick(boolean fresh, boolean down, boolean screenOpen) {
        if (fresh) {
            on = true;
            ticks = 0;
        }
        if (!on) return Press.NONE;
        if (screenOpen) {
            on = false;
            return Press.NONE;
        }
        if (!down) {
            on = false;
            return Press.TAP;
        }
        if (++ticks < HOLD_TICKS) return Press.NONE;
        on = false;
        return Press.HOLD;
    }
}
