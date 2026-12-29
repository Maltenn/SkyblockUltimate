package io.github.maltenn.skyblockultimate.core.ui;

import java.util.Objects;

/**
 * How a run of text is set: its weight and its size in GUI pixels. Drawing and measuring both take
 * the same style, so the platform draws and measures with the same font (design-language.md
 * section 3.2): the UI font (Oxanium) at that weight and size, rasterised at the screen's
 * exact pixel size, or the game font at {@link #scale()} when the player chose it or the UI font
 * is unavailable.
 *
 * @param weight Regular, Medium or SemiBold; the game font draws Medium and SemiBold bold
 * @param size the em size in GUI pixels; 9 is body text, the game font's own size
 * @param game always in the game's font, whatever the player picked (what stands under Hypixel's own scoreboard)
 */
public record TextStyle(Weight weight, float size, boolean game) {
    public TextStyle(Weight weight, float size) {
        this(weight, size, false);
    }

    /** The three UI font weights (section 3.1; Oxanium draws each one step heavier, round 5). */
    public enum Weight {
        REGULAR("r"), MEDIUM("m"), /** The same cut as Medium in Oxanium, so it shares its font. */
        SEMIBOLD("m");

        private final String code;

        Weight(String code) {
            this.code = code;
        }

        /** The short code in the generated font ids ({@code ui_<code><size>_x<scale>}). */
        public String code() {
            return code;
        }
    }

    /** The size the game font is drawn at scale 1. */
    public static final float GAME_SIZE = 9;

    /** Body and labels: Regular 9. */
    public static final TextStyle BODY = new TextStyle(Weight.REGULAR, 9);
    /** Values and numbers, section labels, a selected option: Medium 9. */
    public static final TextStyle MEDIUM = new TextStyle(Weight.MEDIUM, 9);
    /** Captions: Regular 8. Never on the HUD. */
    public static final TextStyle CAPTION = new TextStyle(Weight.REGULAR, 8);
    /** Chips and keycaps: Medium 8. */
    public static final TextStyle CHIP = new TextStyle(Weight.MEDIUM, 8);
    /** The title line of a screen card or popover: SemiBold 10. */
    public static final TextStyle CARD_TITLE = new TextStyle(Weight.SEMIBOLD, 10);
    /** One per screen: SemiBold 12. */
    public static final TextStyle TITLE = new TextStyle(Weight.SEMIBOLD, 12);
    /** The screen title on wide screens: SemiBold 14. */
    public static final TextStyle TITLE_LARGE = new TextStyle(Weight.SEMIBOLD, 14);
    /** Rare display numbers: SemiBold 20. */
    public static final TextStyle DISPLAY = new TextStyle(Weight.SEMIBOLD, 20);

    public TextStyle {
        Objects.requireNonNull(weight);
        if (!(size > 0)) {
            throw new IllegalArgumentException("size must be positive");
        }
    }

    /**
     * The style for the older (scale, bold) form: body text at {@code scale} times the game size,
     * Medium when bold (server bold draws in Medium, section 3.1).
     */
    public static TextStyle of(float scale, boolean bold) {
        if (scale == 1) {
            return bold ? MEDIUM : BODY;
        }
        return new TextStyle(bold ? Weight.MEDIUM : Weight.REGULAR, GAME_SIZE * scale);
    }

    /** The scale the game font is drawn at for this size. */
    public float scale() {
        return size / GAME_SIZE;
    }

    /** Whether the game font draws this style bold. */
    public boolean gameBold() {
        return weight != Weight.REGULAR;
    }

    /** The same weight at another size. */
    public TextStyle withSize(float value) {
        return new TextStyle(weight, value, game);
    }

    /** The same size in another weight. */
    public TextStyle withWeight(Weight value) {
        return new TextStyle(value, size, game);
    }

    /** The same in the game's font. */
    public TextStyle inGameFont() {
        return game ? this : new TextStyle(weight, size, true);
    }
}
