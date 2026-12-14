package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * One of nine points on a rectangle: its corners, edge centres and centre. HUD placement joins a
 * point on the widget to a point on its target (docs/ui-toolkit.md, "Placement").
 */
@Experimental
public enum Anchor {
    TOP_LEFT(0f, 0f), TOP_CENTER(0.5f, 0f), TOP_RIGHT(1f, 0f),
    CENTER_LEFT(0f, 0.5f), CENTER(0.5f, 0.5f), CENTER_RIGHT(1f, 0.5f),
    BOTTOM_LEFT(0f, 1f), BOTTOM_CENTER(0.5f, 1f), BOTTOM_RIGHT(1f, 1f);

    private final float fx;
    private final float fy;

    Anchor(float fx, float fy) {
        this.fx = fx;
        this.fy = fy;
    }

    /** Horizontal position as a fraction of the width: 0 left, 0.5 centre, 1 right. */
    public float fx() {
        return fx;
    }

    /** Vertical position as a fraction of the height: 0 top, 0.5 centre, 1 bottom. */
    public float fy() {
        return fy;
    }

    public float xIn(Rect rect) {
        return rect.x() + fx * rect.width();
    }

    public float yIn(Rect rect) {
        return rect.y() + fy * rect.height();
    }

    /** The anchor with the given fractions, each 0, 0.5 or 1. */
    public static Anchor of(float fx, float fy) {
        int col = fx < 0.25f ? 0 : fx > 0.75f ? 2 : 1;
        int row = fy < 0.25f ? 0 : fy > 0.75f ? 2 : 1;
        return values()[row * 3 + col];
    }
}
