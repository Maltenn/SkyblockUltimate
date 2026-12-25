package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * The shared motion kit (round 8, Marc: blocky shapes, menus that "feel juicy and smooth"): the
 * few times and curves every menu uses, so buttons, switches, lists and pages move as one family.
 * All of it is plain arithmetic on UI time: no state, no allocation, nothing counted in frames.
 *
 * <p>Motion never holds input back. Whatever moves is hit-tested where it will rest.
 */
public final class Motion {
    /** A pressed button springing back up. The press itself shows at once. */
    public static final double RELEASE_MS = 180;
    /** A button rising under the pointer, and a row lighting up. */
    public static final double HOVER_MS = 110;
    /** A switch's knob, and the chosen pill of tabs and segments. */
    public static final double SWITCH_MS = 220;
    /** A menu assembling, from the first part to the last at rest. */
    public static final double OPEN_MS = 240;
    /** One page leaving for the next. */
    public static final double PAGE_MS = 200;
    /** A popover unrolling. */
    public static final double POP_MS = 140;

    /** How far switches and buttons shoot past their rest. */
    public static final float SNAP = 0.12f;
    /** The quieter overshoot of large things: lists and panels. */
    public static final float SOFT = 0.03f;

    /**
     * How far a panel glides in from the left as it opens, in GUI pixels (round 9, Marc: "slide but
     * slightly less aggressive"): between Snap's 9 and Slide's 150 of the round 8 motion lab, with
     * no skew and no overshoot.
     */
    public static final float SLIDE_PANEL = 28;
    /** The same for the parts on a panel, which arrive one after the other. */
    public static final float SLIDE_PART = 20;
    /** The same for menus the server reopens on every click: barely a nudge. */
    public static final float SLIDE_MENU = 12;

    /** The same for a HUD card, which comes in from the side of the screen it stands on: calm, over the game. */
    public static final float SLIDE_CARD = 12;
    /** A card arriving at its place. Its fade is shorter, so it reads before it rests. */
    public static final double CARD_MS = 200;
    /** A new value rising into its place, and how far below it starts. */
    public static final double RISE_MS = 220;
    public static final float RISE = 3;

    /** How much of {@link #OPEN_MS} one part takes; the rest is spread over the parts as delays. */
    private static final double PART = 0.6;
    /** Parts after this one arrive together with it, so a long menu takes no longer than a short one. */
    private static final int LAST_DELAYED = 9;

    private Motion() {
    }

    /**
     * A spring's way from 0 to 1 in unit time: past 1 by {@code overshoot} once, at rest at 1.
     * Exactly 0 at 0 and exactly 1 from 1 on.
     */
    public static float spring(float t, float overshoot) {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        if (overshoot <= 0) {
            return Easing.EASE_OUT.apply(t);
        }
        double decay = 5;
        double log = -Math.log(Math.min(0.5, overshoot));
        double swing = decay * Math.PI / log;
        double left = Math.exp(-decay * t) * (Math.cos(swing * t) + decay / swing * Math.sin(swing * t));
        // What the spring still owes at the end is paid off evenly, so it lands without a step.
        double owed = Math.exp(-decay) * (Math.cos(swing) + decay / swing * Math.sin(swing));
        return (float) (1 - left + owed * t);
    }

    /**
     * How far part {@code index} of a menu has arrived {@code elapsedMs} after it opened, 0 to 1:
     * each part starts a little after the one before, and all rest by {@link #OPEN_MS}.
     */
    public static float assemble(double elapsedMs, int index) {
        double delay = OPEN_MS * (1 - PART) * Math.min(Math.max(0, index), LAST_DELAYED) / LAST_DELAYED;
        double t = (elapsedMs - delay) / (OPEN_MS * PART);
        return Easing.EASE_OUT.apply((float) Math.max(0, Math.min(1, t)));
    }

    /** Where something is that slides in from the left: {@code distance} short of its place, then at rest. */
    public static float slide(float arrived, float distance, boolean pixel) {
        return px((arrived - 1) * distance, pixel);
    }

    /**
     * An offset as the look moves it: whole GUI pixels in the pixel looks, like everything the
     * game draws; quarter pixels in the smooth one (whole screen pixels at GUI scale 4).
     */
    public static float px(float value, boolean pixel) {
        return pixel ? Math.round(value) : Math.round(value * 4) / 4f;
    }
}
