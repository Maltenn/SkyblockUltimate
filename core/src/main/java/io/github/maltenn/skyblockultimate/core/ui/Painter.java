package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;

/**
 * The drawing back end. The platform implements it with the game's GUI renderer; tests use
 * {@link TextCanvas} or a recording painter. Coordinates are in the current transform's space.
 * Every call must be cheap: the HUD replays cached draw lists into it every frame.
 */
public interface Painter {
    /** Fills a rectangle; {@code radius} rounds the corners (0 for square). */
    void fillRect(float x, float y, float width, float height, float radius, int argb);

    /** Draws the outline of a rectangle, {@code lineWidth} thick, inside its bounds. */
    void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb);

    /** Draws one line of text with its top-left corner at x, y. */
    void text(String text, float x, float y, float scale, int argb, boolean bold, TextShadow shadow);

    /** Draws an item icon of the given size. Unknown ids draw a placeholder. */
    void item(String itemId, float x, float y, float size);

    /** Limits drawing to a rectangle until the matching {@link #popClip()}. Clips nest by intersection. */
    void pushClip(float x, float y, float width, float height);

    void popClip();

    /** Moves and scales everything drawn until the matching {@link #popTransform()}. */
    void pushTransform(float translateX, float translateY, float scale);

    void popTransform();
}
