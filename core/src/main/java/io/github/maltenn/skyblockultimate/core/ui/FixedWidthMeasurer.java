package io.github.maltenn.skyblockultimate.core.ui;

/**
 * A measurer where every character is the same width, for layout tests without the game. Defaults
 * match the vanilla font's typical glyph: 6 pixels wide (7 bold) and a 9 pixel line, scaled with
 * the style's size.
 */
public final class FixedWidthMeasurer implements TextMeasurer {
    private final float charWidth;
    private final float lineHeight;

    public FixedWidthMeasurer(float charWidth, float lineHeight) {
        this.charWidth = charWidth;
        this.lineHeight = lineHeight;
    }

    public FixedWidthMeasurer() {
        this(6, 9);
    }

    @Override
    public float width(String text, TextStyle style) {
        int count = text.codePointCount(0, text.length());
        return count * (charWidth + (style.gameBold() ? 1 : 0)) * style.scale();
    }

    @Override
    public float lineHeight() {
        return lineHeight;
    }
}
