package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import java.util.List;

/**
 * Draws a recorded card at a size on the way to its own: what reaches the card's right or bottom edge
 * (its fill, bevel and outline) moves with that edge, everything else stays where it was recorded, and
 * what the card has no room for yet is cut at the inside of its edge. So a card that gains a line unrolls and one that loses it
 * closes, from the one list it already has, without laying anything out again. Reused; allocates nothing.
 */
public final class SizePainter implements Painter {
    /** How close to the edge a side must be to belong to it: the bevel and the edge line. */
    private static final float EDGE = 2.01f;

    private Painter target;
    private float fullWidth;
    private float fullHeight;
    private float moveX;
    private float moveY;
    /** Inside a nested transform the card's edges are elsewhere, so nothing is moved there. */
    private int depth;

    /**
     * Starts a card recorded at {@code fullWidth} by {@code fullHeight}, shown at {@code width} by {@code height};
     * finish with {@link #end}.
     */
    public SizePainter begin(Painter painter, float fullWidth, float fullHeight, float width, float height) {
        target = painter;
        this.fullWidth = fullWidth;
        this.fullHeight = fullHeight;
        moveX = width - fullWidth;
        moveY = height - fullHeight;
        depth = 0;
        // The outline of a blocky card lies one pixel outside it.
        painter.pushClip(-1, -1, width + 2, height + 2);
        return this;
    }

    public void end() {
        target.popClip();
        target = null;
    }

    private float x(float x) {
        return depth == 0 && x >= fullWidth - EDGE ? x + moveX : x;
    }

    private float y(float y) {
        return depth == 0 && y >= fullHeight - EDGE ? y + moveY : y;
    }

    private float width(float x, float width) {
        return Math.max(0, inside(x + width, x(x + width), fullWidth, moveX) - x(x));
    }

    private float height(float y, float height) {
        return Math.max(0, inside(y + height, y(y + height), fullHeight, moveY) - y(y));
    }

    /** Where a side ends: one that does not belong to the card's edge stops short of it, so a bar never lies over it. */
    private float inside(float recorded, float moved, float full, float move) {
        return depth > 0 || recorded >= full - EDGE ? moved : Math.min(moved, full + move - EDGE);
    }

    /** Cuts text and icons at the inside of the edge where they reach it; true when {@link Painter#popClip} is due. */
    private boolean cut(float bottom) {
        if (depth > 0 || moveY >= 0 || bottom <= fullHeight + moveY - EDGE) {
            return false;
        }
        target.pushClip(-1, -1, fullWidth + moveX + 2, Math.max(0, fullHeight + moveY - EDGE + 1));
        return true;
    }

    @Override
    public void fillRect(float x, float y, float width, float height, float radius, int argb) {
        target.fillRect(x(x), y(y), width(x, width), height(y, height), radius, argb);
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
        target.strokeRect(x(x), y(y), width(x, width), height(y, height), lineWidth, radius, argb);
    }

    @Override
    public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
        boolean cut = cut(y + style.size() + 1);
        target.text(text, x, y, style, argb, shadow);
        if (cut) {
            target.popClip();
        }
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        boolean cut = cut(y + size);
        target.item(itemId, x, y, size);
        if (cut) {
            target.popClip();
        }
    }

    @Override
    public void item(String itemId, float x, float y, float size, float opacity) {
        boolean cut = cut(y + size);
        target.item(itemId, x, y, size, opacity);
        if (cut) {
            target.popClip();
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
        target.worn(pieces, x, y, width, height);
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        target.pushClip(x(x), y(y), width(x, width), height(y, height));
    }

    @Override
    public void popClip() {
        target.popClip();
    }

    @Override
    public void pushTransform(float translateX, float translateY, float scale) {
        depth++;
        target.pushTransform(translateX, translateY, scale);
    }

    @Override
    public void popTransform() {
        depth--;
        target.popTransform();
    }

    @Override
    public void layer() {
        target.layer();
    }

    @Override
    public void fillGradient(float x, float y, float width, float height, float radius, int top, int mid,
            float midStop, int bottom) {
        target.fillGradient(x(x), y(y), width(x, width), height(y, height), radius, top, mid, midStop, bottom);
    }

    @Override
    public void fillHorizontalGradient(float x, float y, float width, float height, float radius, int left, int mid,
            float midStop, int right) {
        target.fillHorizontalGradient(x(x), y(y), width(x, width), height(y, height), radius, left, mid, midStop, right);
    }

    @Override
    public void strokeGradient(float x, float y, float width, float height, float lineWidth, float radius, int top,
            int bottom, float stop) {
        target.strokeGradient(x(x), y(y), width(x, width), height(y, height), lineWidth, radius, top, bottom, stop);
    }

    @Override
    public void grain(float x, float y, float width, float height, float radius, float peakAlpha) {
        target.grain(x(x), y(y), width(x, width), height(y, height), radius, peakAlpha);
    }

    @Override
    public void shadow(float x, float y, float width, float height, float radius, float spread, float offsetY,
            int argb) {
        target.shadow(x(x), y(y), width(x, width), height(y, height), radius, spread, offsetY, argb);
    }

    @Override
    public void radialLight(float centerX, float centerY, float radiusX, float radiusY, int argb) {
        target.radialLight(centerX, centerY, radiusX, radiusY, argb);
    }

    @Override
    public float ambientDrift() {
        return target.ambientDrift();
    }

    @Override
    public void driftGradient(float x, float y, float width, float height, float radius, int start, int end,
            float amplitude) {
        target.driftGradient(x(x), y(y), width(x, width), height(y, height), radius, start, end, amplitude);
    }
}
