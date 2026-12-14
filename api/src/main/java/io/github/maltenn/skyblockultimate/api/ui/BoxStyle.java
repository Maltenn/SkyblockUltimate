package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * Look of a {@link Element.Box}.
 *
 * @param background fill colour, or {@code null} for none
 * @param border border colour, or {@code null} for none
 * @param borderWidth border width in GUI pixels
 * @param radius corner radius in GUI pixels; the painter may round it to whole pixels
 */
@Experimental
public record BoxStyle(ColorRef background, ColorRef border, float borderWidth, float radius,
                       Insets padding, float minWidth, float minHeight) {
    public static final BoxStyle NONE = new BoxStyle(null, null, 0, 0, Insets.NONE, 0, 0);
    /** The theme's standard HUD panel: background token and padding. */
    public static final BoxStyle HUD_PANEL = new BoxStyle(ThemeTokens.HUD_BACKGROUND, null, 0, 0, Insets.all(3), 0, 0);

    public BoxStyle {
        Objects.requireNonNull(padding);
    }

    public BoxStyle withPadding(Insets value) {
        return new BoxStyle(background, border, borderWidth, radius, value, minWidth, minHeight);
    }

    public BoxStyle withBackground(ColorRef value) {
        return new BoxStyle(value, border, borderWidth, radius, padding, minWidth, minHeight);
    }

    public BoxStyle withBorder(ColorRef value, float width) {
        return new BoxStyle(background, value, width, radius, padding, minWidth, minHeight);
    }

    public BoxStyle withRadius(float value) {
        return new BoxStyle(background, border, borderWidth, value, padding, minWidth, minHeight);
    }

    public BoxStyle withMinSize(float width, float height) {
        return new BoxStyle(background, border, borderWidth, radius, padding, width, height);
    }
}
