package io.github.maltenn.skyblockultimate.core.ui;

/**
 * A measurer where every character is the same width, for layout tests without the game. Defaults
 * match the vanilla font's typical glyph: 6 pixels wide (7 bold) and a 9 pixel line.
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
    public float width(String text, boolean bold) {
        int count = text.codePointCount(0, text.length());
        return count * (charWidth + (bold ? 1 : 0));
    }

    @Override
    public float lineHeight() {
        return lineHeight;
    }
}
