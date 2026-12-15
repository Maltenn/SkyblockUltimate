package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * What a colour means. Components take a tone instead of a colour, so meaning stays consistent
 * across every widget and every theme: accent for "this is the thing", success for done or good,
 * warning for "soon" or "check this", danger for lost or failed. Neutral is plain text.
 */
@Experimental
public enum Tone {
    NEUTRAL(ThemeTokens.TEXT, ThemeTokens.SURFACE_RAISED),
    ACCENT(ThemeTokens.ACCENT, ThemeTokens.ACCENT_SOFT),
    SUCCESS(ThemeTokens.SUCCESS, ThemeTokens.SUCCESS_SOFT),
    WARNING(ThemeTokens.WARNING, ThemeTokens.WARNING_SOFT),
    DANGER(ThemeTokens.DANGER, ThemeTokens.DANGER_SOFT),
    /** Neutral information: a hint worth noticing that is neither good nor bad. */
    INFO(ThemeTokens.INFO, ThemeTokens.INFO_SOFT);

    private final ColorRef color;
    private final ColorRef soft;

    Tone(ColorRef color, ColorRef soft) {
        this.color = color;
        this.soft = soft;
    }

    /** The strong colour: text, meter fills, icons. */
    public ColorRef color() {
        return color;
    }

    /**
     * The colour for text in this tone. The same as {@link #color()} except for {@link #ACCENT},
     * whose text uses the lighter accent_text (the accent itself is for shapes only).
     */
    public ColorRef text() {
        return this == ACCENT ? ThemeTokens.ACCENT_TEXT : color;
    }

    /** The dark tinted fill behind a chip or a selected row. */
    public ColorRef soft() {
        return soft;
    }
}
