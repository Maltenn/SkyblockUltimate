package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * Look of a {@link Element.Box}.
 *
 * @param background fill colour, or {@code null} for none
 * @param border border colour, or {@code null} for none
 * @param borderWidth border width in GUI pixels
 * @param radius corner radius in GUI pixels, or one of {@link #RADIUS_THEME},
 *     {@link #RADIUS_THEME_SMALL} and {@link #RADIUS_THEME_LARGE} to take it from the theme
 * @param elevation 0 for flat, 1 for a soft shadow under the box (the theme's {@code shadow}
 *     colour; themes without shadows set it fully transparent)
 */
@Experimental
public record BoxStyle(ColorRef background, ColorRef border, float borderWidth, float radius,
                       Insets padding, float minWidth, float minHeight, int elevation) {
    /** The theme's {@code radius} token. */
    public static final float RADIUS_THEME = -1;
    /** The theme's {@code radius_small} token. */
    public static final float RADIUS_THEME_SMALL = -2;
    /** The theme's {@code radius_large} token. */
    public static final float RADIUS_THEME_LARGE = -3;

    public static final BoxStyle NONE = new BoxStyle(null, null, 0, 0, Insets.NONE, 0, 0, 0);
    /**
     * The theme's standard HUD card: HUD background, a hairline edge, the theme's corner radius and
     * a soft shadow. Every widget built with {@link Element#panel} or {@link Ui#card} uses it, so a
     * theme restyles the whole HUD at once.
     */
    public static final BoxStyle HUD_PANEL = new BoxStyle(ThemeTokens.HUD_BACKGROUND, ThemeTokens.HUD_BORDER, 1,
            RADIUS_THEME, Insets.symmetric(5, 4), 0, 0, 1);

    public BoxStyle {
        Objects.requireNonNull(padding);
        if (elevation < 0) {
            throw new IllegalArgumentException("elevation must not be negative");
        }
    }

    /** The old seven-part form, flat. */
    public BoxStyle(ColorRef background, ColorRef border, float borderWidth, float radius, Insets padding,
                    float minWidth, float minHeight) {
        this(background, border, borderWidth, radius, padding, minWidth, minHeight, 0);
    }

    public BoxStyle withPadding(Insets value) {
        return new BoxStyle(background, border, borderWidth, radius, value, minWidth, minHeight, elevation);
    }

    public BoxStyle withBackground(ColorRef value) {
        return new BoxStyle(value, border, borderWidth, radius, padding, minWidth, minHeight, elevation);
    }

    public BoxStyle withBorder(ColorRef value, float width) {
        return new BoxStyle(background, value, width, radius, padding, minWidth, minHeight, elevation);
    }

    public BoxStyle withRadius(float value) {
        return new BoxStyle(background, border, borderWidth, value, padding, minWidth, minHeight, elevation);
    }

    public BoxStyle withMinSize(float width, float height) {
        return new BoxStyle(background, border, borderWidth, radius, padding, width, height, elevation);
    }

    public BoxStyle withElevation(int value) {
        return new BoxStyle(background, border, borderWidth, radius, padding, minWidth, minHeight, value);
    }
}
