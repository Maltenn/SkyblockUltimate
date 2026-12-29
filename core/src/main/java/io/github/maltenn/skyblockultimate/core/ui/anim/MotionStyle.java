package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * How everything of ours moves (round 18, Marc: "add back a few of the other motions we liked as options"): one
 * character for menus, their parts, HUD cards, pages, switches and buttons. A caller says how long the calm motion
 * takes and where it comes from; the style answers where the thing is now. Plain arithmetic: no state, no allocation.
 *
 * <p>Every style is at its start at 0 and exactly at rest from 1 on, passes its rest by no more than {@link #MOST},
 * and takes {@link #LEAST_MS} to {@link #MOST_MS}. Nothing here holds input back, and reduced motion
 * ({@link AnimationClock#reducedMotion()}) is asked before any of it.
 */
public enum MotionStyle {
    /** Glides in from the side and settles: the default, and what the mod always did. */
    SLIDE("slide", 1, 1),
    /** Cuts open from the middle line and stops hard. No fade, no give. */
    SNAP("snap", 0.7, 0.4f),
    /** Jumps up from below, past its place, and swings back. */
    SPRING("spring", 1.45, 0.8f),
    /** Falls from above, faster and faster, and bounces once where it lands. */
    DROP("drop", 1.35, 1.4f),
    /** Turned over like a page: uncovered from its edge, with the light on the fold. */
    PAGE("page", 1.35, 0.8f);

    public static final double LEAST_MS = 80;
    public static final double MOST_MS = 350;
    /** The furthest anything passes its rest, as a part of its way. */
    public static final float MOST = 0.2f;

    /** The part of a fall that is in the air; the rest is the bounce. */
    private static final float FALL = 0.62f;
    private static final float BOUNCE = 0.13f;
    private static final float SWING = 0.16f;
    /** How much of the opening time one part takes, and after how many the rest come together: see {@link Motion}. */
    private static final double PART = 0.6;
    private static final int LAST_DELAYED = 9;

    private final String id;
    private final double pace;
    private final float reach;
    private final Easing curve = this::way;

    MotionStyle(String id, double pace, float reach) {
        this.id = id;
        this.pace = pace;
        this.reach = reach;
    }

    /** The setting's value for it. */
    public String id() {
        return id;
    }

    /** The style with this id, {@link #SLIDE} for one this version does not know. */
    public static MotionStyle of(String id) {
        for (MotionStyle style : values()) {
            if (style.id.equals(id)) {
                return style;
            }
        }
        return SLIDE;
    }

    // ---- time -----------------------------------------------------------------------------------

    /** How long this style takes for what the calm one does in {@code calmMs}; 0 stays 0. */
    public double ms(double calmMs) {
        return this == SLIDE || calmMs <= 0 ? calmMs : Math.clamp(calmMs * pace, LEAST_MS, MOST_MS);
    }

    /**
     * How far part {@code index} of a menu is through its own arrival {@code elapsedMs} after the menu opened, 0 to 1,
     * not eased yet. Part 0 is the ground the others stand on; dropped parts land from the bottom up.
     */
    public float part(double elapsedMs, int index) {
        double whole = ms(Motion.OPEN_MS);
        int place = Math.clamp(index, 0, LAST_DELAYED);
        if (this == DROP && place > 0) {
            place = LAST_DELAYED + 1 - place;
        }
        double delay = whole * (1 - PART) * place / LAST_DELAYED;
        return (float) Math.clamp((elapsedMs - delay) / (whole * PART), 0, 1);
    }

    // ---- the way --------------------------------------------------------------------------------

    /** How far something is on its way at {@code t} (0 to 1) of its time: 0 at its start, 1 at rest, a little more past it. */
    public float way(float t) {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        float left = 1 - t;
        return switch (this) {
            case SLIDE -> Easing.EASE_OUT.apply(t);
            case SNAP -> 1 - left * left * left * left;
            case SPRING -> Motion.spring(t, SWING);
            case DROP -> {
                if (t < FALL) {
                    yield t * t / (FALL * FALL);
                }
                float up = (t - FALL) / (1 - FALL);
                yield 1 - BOUNCE * 4 * up * (1 - up);
            }
            case PAGE -> (t * t * (3 - 2 * t) + 1 - left * left * left) / 2;
        };
    }

    /** As {@link #way(float)}, for a place whose calm motion has a curve of its own. */
    public float way(float t, Easing calm) {
        return this == SLIDE ? calm.apply(Math.clamp(t, 0, 1)) : way(t);
    }

    /** The curve itself, for a {@link Tween}; {@code calm} in the calm style. */
    public Easing curve(Easing calm) {
        return this == SLIDE ? calm : curve;
    }

    /** How solid something is at {@code t}: only the slide comes out of thin air, the others are things that are there. */
    public float solid(float t, Easing calm) {
        return switch (this) {
            case SLIDE -> calm.apply(Math.clamp(t, 0, 1));
            case SPRING, DROP -> Math.clamp(t * 5, 0, 1);
            case SNAP, PAGE -> t > 0 ? 1 : 0;
        };
    }

    // ---- the place ------------------------------------------------------------------------------

    /**
     * How far beside its place something is that is {@code way} there.
     *
     * @param distance how far the calm motion goes
     * @param side where the calm motion comes from: -1 the left, 1 the right, 0 neither
     */
    public float x(float way, float distance, float side) {
        float away = (1 - way) * distance * reach * side;
        return switch (this) {
            case SLIDE, SNAP, PAGE -> away;
            case SPRING, DROP -> 0;
        };
    }

    /** How far below its place; {@code side} is -1 for a calm motion from above, 1 from below, 0 for one from a side. */
    public float y(float way, float distance, float side) {
        float away = (1 - way) * distance * reach;
        return switch (this) {
            case SLIDE, SNAP, PAGE -> away * side;
            case SPRING -> away;
            case DROP -> -away;
        };
    }

    /** Whether a surface is uncovered instead of moved: {@link io.github.maltenn.skyblockultimate.core.ui.Entrance}. */
    public boolean uncovers() {
        return this == SNAP || this == PAGE;
    }

    /**
     * How far beside its place a HUD card is that still has {@code away} (1 to 0, a little less past its rest) to go.
     *
     * @param side the side of the screen it stands on: -1 the left, 1 the right, 0 the middle, where it comes from below
     */
    public float cardX(float away, int side) {
        return switch (this) {
            case SLIDE, SNAP, SPRING -> away * side * card();
            case DROP, PAGE -> 0;
        };
    }

    /** How far below its place that card is; one that is {@code leaving} falls on instead of flying up again. */
    public float cardY(float away, int side, boolean leaving) {
        return switch (this) {
            case SLIDE, SNAP, SPRING -> side == 0 ? away * card() : 0;
            case DROP -> (leaving ? away : -away) * card();
            case PAGE -> 0;
        };
    }

    /** The calm slide is the shortest that shows; the others need room for their character. */
    private float card() {
        return switch (this) {
            case SLIDE -> Motion.SLIDE_CARD;
            case SNAP -> 8;
            case SPRING -> 22;
            case DROP, PAGE -> 26;
        };
    }

    /**
     * How far right of its place a chest menu is. The server opens one again on every click, so it is a nudge in every
     * style, and never uncovered.
     */
    public float menuX(float way) {
        return switch (this) {
            case SLIDE -> (way - 1) * Motion.SLIDE_MENU;
            case SNAP -> (way - 1) * 5;
            case SPRING, DROP -> 0;
            case PAGE -> (1 - way) * 10; // the way a page is turned
        };
    }

    /** How far below its place that chest menu is. */
    public float menuY(float way) {
        return switch (this) {
            case SLIDE, SNAP, PAGE -> 0;
            case SPRING -> (1 - way) * 8;
            case DROP -> (way - 1) * 10;
        };
    }

    // ---- controls -------------------------------------------------------------------------------

    /** How far a switch or a button passes its rest where the calm one passes it by {@code calm}; 0 stays 0. */
    public float overshoot(float calm) {
        return calm <= 0 ? 0 : switch (this) {
            case SLIDE -> calm;
            case SPRING -> Math.min(MOST, calm * 3);
            case DROP -> calm / 2;
            case SNAP, PAGE -> 0;
        };
    }

    /** How far a list has unrolled at {@code t}. */
    public float unroll(float t) {
        return this == SLIDE ? Motion.spring(t, Motion.SOFT) : this == SPRING ? Motion.spring(t, 3 * Motion.SOFT)
                : this == SNAP ? way(Math.min(1, t * 2)) : way(t);
    }
}
