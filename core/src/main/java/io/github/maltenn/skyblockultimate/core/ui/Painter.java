package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import java.util.List;

/**
 * The drawing back end. The platform implements it with the game's GUI renderer; tests use
 * {@link TextCanvas} or a recording painter. Coordinates are in the current transform's space.
 * Every call must be cheap: the HUD replays cached draw lists into it every frame.
 *
 * <p>The shading primitives of the round 2 look (gradients, grain, soft shadows; design-language.md
 * sections 4.5 and 11) have default implementations that draw the flat round 1 look, so a painter
 * that lacks one still draws something sensible. {@link Surfaces} composes them into the surface
 * recipes.
 */
public interface Painter {
    /** Fills a rectangle; {@code radius} rounds the corners (0 for square). */
    void fillRect(float x, float y, float width, float height, float radius, int argb);

    /** Draws the outline of a rectangle, {@code lineWidth} thick, inside its bounds. */
    void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb);

    /** Draws one line of text in a style, with its top-left corner at x, y. */
    void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow);

    /** The older form: body text at a scale, Medium when bold ({@link TextStyle#of}). */
    default void text(String text, float x, float y, float scale, int argb, boolean bold, TextShadow shadow) {
        text(text, x, y, TextStyle.of(scale, bold), argb, shadow);
    }

    /**
     * Draws an item icon of the given size. Unknown ids draw a placeholder, unless another id follows after
     * a bar: {@code SOME_NEW_SWORD|minecraft:iron_sword}.
     */
    void item(String itemId, float x, float y, float size);

    /** {@link #item(String, float, float, float)} see-through; painters that cannot do that draw it solid. */
    default void item(String itemId, float x, float y, float size, float opacity) {
        if (opacity > 0) {
            item(itemId, x, y, size);
        }
    }

    /**
     * The few colours that stand out in an item's picture ({@link Palette}), the most common first; empty while they are
     * not known, and for painters that have no pictures.
     */
    default int[] colors(String itemId) {
        return Palette.NONE;
    }

    /** Pieces of an item's own picture ({@link Fragments}); empty while it is not known, and without pictures. */
    default int[][] fragments(String itemId) {
        return Fragments.NONE;
    }

    /** Draws four pieces of armor on the player's model; painters that cannot draw their icons, top to bottom. */
    default void worn(List<WornPiece> pieces, float x, float y, float width, float height) {
        float size = Math.min(16, Math.min(width, height / pieces.size()));
        float step = height / pieces.size();
        for (int i = 0; i < pieces.size(); i++) {
            if (!pieces.get(i).empty()) {
                item(pieces.get(i).itemId(), x + (width - size) / 2, y + i * step + (step - size) / 2, size);
            }
        }
    }

    /** Limits drawing to a rectangle until the matching {@link #popClip()}. Clips nest by intersection. */
    void pushClip(float x, float y, float width, float height);

    void popClip();

    /**
     * Everything after this lies over everything before it. Drawing is the same without it, but the game
     * compares each icon and text with all of its layer, so a screen with hundreds of them starts a new
     * layer every hundred or so.
     */
    default void layer() {
    }

    /** Moves and scales everything drawn until the matching {@link #popTransform()}. */
    void pushTransform(float translateX, float translateY, float scale);

    void popTransform();

    /**
     * Fills a rectangle with a vertical gradient of three stops: {@code top} at the top edge,
     * {@code mid} at {@code midStop} (0 to 1) of the height, {@code bottom} at the bottom edge. The
     * colours interpolate in ARGB, so a stop may differ in alpha. Rounded corners take the colour of
     * their row.
     */
    default void fillGradient(float x, float y, float width, float height, float radius, int top, int mid,
            float midStop, int bottom) {
        fillRect(x, y, width, height, radius, mid);
    }

    /** Like {@link #fillGradient} but left to right: {@code left}, {@code mid} at {@code midStop}, {@code right}. */
    default void fillHorizontalGradient(float x, float y, float width, float height, float radius, int left, int mid,
            float midStop, int right) {
        fillRect(x, y, width, height, radius, mid);
    }

    /**
     * An outline whose colour runs from {@code top} at the top edge to {@code bottom} at
     * {@code stop} (0 to 1) of the height, then stays {@code bottom}: the glass edge (section 4.5.3).
     */
    default void strokeGradient(float x, float y, float width, float height, float lineWidth, float radius, int top,
            int bottom, float stop) {
        strokeRect(x, y, width, height, lineWidth, radius, bottom);
    }

    /**
     * Static two-sided grain over a rectangle, one texel per screen pixel, never scaled (section
     * 4.5.4). {@code peakAlpha} is the strongest texel's alpha, 0 to 1. Painters without a grain
     * texture draw nothing: grain has a mean of zero, so leaving it out changes no colour.
     */
    default void grain(float x, float y, float width, float height, float radius, float peakAlpha) {
    }

    /**
     * A soft drop shadow under a box: {@code argb} at the box's edge, fading out {@code spread}
     * past it, moved down by {@code offsetY} (section 4.5.5). The default grows four rounded layers.
     */
    default void shadow(float x, float y, float width, float height, float radius, float spread, float offsetY,
            int argb) {
        int alpha = argb >>> 24;
        if (alpha == 0 || spread <= 0) {
            return;
        }
        int rgb = argb & 0x00FFFFFF;
        float[] share = {0.34f, 0.2f, 0.13f, 0.07f};
        for (int i = 0; i < share.length; i++) {
            float grow = spread * (i + 1) / share.length;
            int a = Math.round(alpha * share[i]);
            if (a > 0) {
                fillRect(x - grow, y - grow + offsetY, width + 2 * grow, height + 2 * grow, radius + grow, a << 24 | rgb);
            }
        }
    }

    /**
     * A soft radial light: {@code argb} at the centre, fading smoothly to nothing at the edge of the
     * ellipse with these radii (the key light, section 4.5.6). Callers clip it to their surface.
     * Painters without a light texture draw nothing: the surface keeps its plain lighting.
     */
    default void radialLight(float centerX, float centerY, float radiusX, float radiusY, int argb) {
    }

    /**
     * The drift of the ambient colour loops at this moment, -1 to 1 (a sine on one shared clock,
     * design-language.md section 7.1); 0 when ambient motion is off or reduced. Painters without a
     * clock stay at 0, the static look.
     */
    default float ambientDrift() {
        return 0;
    }

    /**
     * The signature gradient, {@code start} to {@code end} left to right, with its midpoint moved
     * by {@link #ambientDrift()} times {@code amplitude} (a fraction of the width). Recorded as one
     * operation, so a cached draw list drifts without being rebuilt.
     */
    default void driftGradient(float x, float y, float width, float height, float radius, int start, int end,
            float amplitude) {
        float stop = 0.5f + amplitude * ambientDrift();
        fillHorizontalGradient(x, y, width, height, radius, start, Colors.mix(start, end, 0.5f), stop, end);
    }
}
