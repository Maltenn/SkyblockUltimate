package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;

/**
 * Draws through another painter with every colour faded by one opacity, for fading whole cached
 * draw lists in and out without recording them again. Reused: set it up with {@link #wrap} each
 * time; it allocates nothing. Item icons cannot be faded, so they appear once the fade is past
 * {@link #ITEM_THRESHOLD}.
 */
public final class AlphaPainter implements Painter {
    public static final float ITEM_THRESHOLD = 0.6f;

    private Painter target;
    private float alpha = 1;

    public AlphaPainter wrap(Painter painter, float opacity) {
        target = painter;
        alpha = Math.max(0, Math.min(1, opacity));
        return this;
    }

    /** {@code argb} with its alpha multiplied by {@code opacity}. */
    public static int fade(int argb, float opacity) {
        int a = Math.round((argb >>> 24) * opacity);
        return a << 24 | argb & 0x00FFFFFF;
    }

    @Override
    public void fillRect(float x, float y, float width, float height, float radius, int argb) {
        target.fillRect(x, y, width, height, radius, fade(argb, alpha));
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
        target.strokeRect(x, y, width, height, lineWidth, radius, fade(argb, alpha));
    }

    @Override
    public void text(String text, float x, float y, float scale, int argb, boolean bold, TextShadow shadow) {
        // The game skips text whose alpha is very low (it treats it as opaque), so stop drawing it there.
        int faded = fade(argb, alpha);
        if (faded >>> 24 >= 8) {
            target.text(text, x, y, scale, faded, bold, shadow);
        }
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        if (alpha >= ITEM_THRESHOLD) {
            target.item(itemId, x, y, size);
        }
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        target.pushClip(x, y, width, height);
    }

    @Override
    public void popClip() {
        target.popClip();
    }

    @Override
    public void pushTransform(float translateX, float translateY, float scale) {
        target.pushTransform(translateX, translateY, scale);
    }

    @Override
    public void popTransform() {
        target.popTransform();
    }
}
