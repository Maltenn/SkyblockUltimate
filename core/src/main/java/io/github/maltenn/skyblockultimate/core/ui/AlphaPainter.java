package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import java.util.List;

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
    public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
        // The game skips text whose alpha is very low (it treats it as opaque), so stop drawing it there.
        int faded = fade(argb, alpha);
        if (faded >>> 24 >= 8) {
            target.text(text, x, y, style, faded, shadow);
        }
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        if (alpha >= ITEM_THRESHOLD) {
            target.item(itemId, x, y, size);
        }
    }

    @Override
    public void item(String itemId, float x, float y, float size, float opacity) {
        if (alpha >= ITEM_THRESHOLD) {
            target.item(itemId, x, y, size, opacity * alpha);
        }
    }

    @Override
    public int[] colors(String itemId) {
        return target.colors(itemId);
    }

    @Override
    public int[][] fragments(String itemId) {
        return target.fragments(itemId);
    }

    @Override
    public void worn(List<WornPiece> pieces, float x, float y, float width, float height) {
        if (alpha >= ITEM_THRESHOLD) {
            target.worn(pieces, x, y, width, height);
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

    @Override
    public void fillGradient(float x, float y, float width, float height, float radius, int top, int mid,
            float midStop, int bottom) {
        target.fillGradient(x, y, width, height, radius, fade(top, alpha), fade(mid, alpha), midStop,
                fade(bottom, alpha));
    }

    @Override
    public void fillHorizontalGradient(float x, float y, float width, float height, float radius, int left, int mid,
            float midStop, int right) {
        target.fillHorizontalGradient(x, y, width, height, radius, fade(left, alpha), fade(mid, alpha), midStop,
                fade(right, alpha));
    }

    @Override
    public void strokeGradient(float x, float y, float width, float height, float lineWidth, float radius, int top,
            int bottom, float stop) {
        target.strokeGradient(x, y, width, height, lineWidth, radius, fade(top, alpha), fade(bottom, alpha), stop);
    }

    @Override
    public void grain(float x, float y, float width, float height, float radius, float peakAlpha) {
        target.grain(x, y, width, height, radius, peakAlpha * alpha);
    }

    @Override
    public void shadow(float x, float y, float width, float height, float radius, float spread, float offsetY,
            int argb) {
        target.shadow(x, y, width, height, radius, spread, offsetY, fade(argb, alpha));
    }

    @Override
    public void radialLight(float centerX, float centerY, float radiusX, float radiusY, int argb) {
        // Forwarded since round 7: without it every light drawn through a fade was silently lost
        // (the NPC portrait's glow behind the head never showed).
        target.radialLight(centerX, centerY, radiusX, radiusY, fade(argb, alpha));
    }

    @Override
    public void layer() {
        target.layer();
    }

    @Override
    public float ambientDrift() {
        return target.ambientDrift();
    }

    @Override
    public void driftGradient(float x, float y, float width, float height, float radius, int start, int end,
            float amplitude) {
        target.driftGradient(x, y, width, height, radius, fade(start, alpha), fade(end, alpha), amplitude);
    }
}
