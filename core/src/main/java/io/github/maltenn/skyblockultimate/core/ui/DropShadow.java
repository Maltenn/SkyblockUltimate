package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import java.util.List;

/**
 * The drop shadow of whatever is painted into it, and nothing else: for cards without a panel (round 18). Text casts
 * its own letters, a pixel down and to the right and soft around that; pictures cast a soft patch. Paint a card into
 * this first and then as usual, so that no shadow lies on a neighbour's letters.
 */
public final class DropShadow implements Painter {
    /** Where the copies of a text stand and how dark each is of the whole. */
    private static final float[][] COPIES = {{2, 2, 0.22f}, {0, 1, 0.3f}, {1, 0, 0.3f}, {2, 1, 0.34f}, {1, 2, 0.34f}, {1, 1, 0.8f}};
    /** What is fainter than this casts nothing. */
    private static final int LEAST_ALPHA = 0x60;

    private final Painter target;
    private final float strength;

    /** @param percent 0 for none to 100 */
    public DropShadow(Painter target, int percent) {
        this.target = target;
        this.strength = Math.clamp(percent, 0, 100) / 100f;
    }

    /** Paints what {@code node} casts at this place into {@code out}; paint the node itself after it. */
    public static void cast(ElementLayout layout, LayoutNode node, float x, float y, Theme theme, DrawList out, int percent) {
        if (percent > 0) {
            DrawList own = new DrawList();
            layout.paintContent(node, x, y, theme, own, true);
            own.replay(new DropShadow(out, percent));
        }
    }

    private static int black(float opacity) {
        return Math.round(255 * Math.clamp(opacity, 0, 1)) << 24;
    }

    private void patch(float x, float y, float width, float height, float radius) {
        target.shadow(x, y, width, height, radius, 3, 1, black(0.55f * strength));
    }

    @Override
    public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
        if (argb >>> 24 < LEAST_ALPHA) {
            return;
        }
        for (float[] copy : COPIES) {
            int color = black(copy[2] * strength);
            if (color >>> 24 >= 8) { // the game draws a fainter text solid
                target.text(text, x + copy[0], y + copy[1], style, color, TextShadow.NONE);
            }
        }
    }

    @Override
    public void fillRect(float x, float y, float width, float height, float radius, int argb) {
        if (argb >>> 24 >= LEAST_ALPHA) {
            patch(x, y, width, height, radius);
        }
    }

    @Override
    public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        patch(x + size * 0.2f, y + size * 0.2f, size * 0.6f, size * 0.6f, size * 0.3f);
    }

    @Override
    public void item(String itemId, float x, float y, float size, float opacity) {
        if (opacity > 0.4f) {
            item(itemId, x, y, size);
        }
    }

    @Override
    public void shadow(float x, float y, float width, float height, float radius, float spread, float offsetY, int argb) {
    }

    @Override
    public void worn(List<WornPiece> pieces, float x, float y, float width, float height) {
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
    public void pushTransform(float x, float y, float scale) {
        target.pushTransform(x, y, scale);
    }

    @Override
    public void popTransform() {
        target.popTransform();
    }
}
