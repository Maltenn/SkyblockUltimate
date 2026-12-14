package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;

/**
 * Picks the screen anchor for a widget dropped without snapping, from the third of the screen its
 * centre is in, and keeps it exactly where it was dropped. Players never have to think about
 * anchors, and a widget placed at the right edge stays at the right edge on every screen.
 */
public final class AutoAnchor {
    private AutoAnchor() {
    }

    public static Anchor nearest(Rect rect, Rect screen) {
        float fx = fraction(rect.centerX() - screen.x(), screen.width());
        float fy = fraction(rect.centerY() - screen.y(), screen.height());
        return Anchor.of(fx, fy);
    }

    /** A screen placement that puts a widget of the given scale exactly at {@code rect}. */
    public static Placement placementFor(Rect rect, Rect screen, float scale) {
        Anchor anchor = nearest(rect, screen);
        Placement base = new Placement(Placement.Target.SCREEN, anchor, anchor, 0, 0, scale);
        return PlacementResolver.offsetFor(base, rect, screen);
    }

    private static float fraction(float position, float length) {
        if (length <= 0) {
            return 0;
        }
        float t = position / length;
        return t < 1f / 3 ? 0 : t > 2f / 3 ? 1 : 0.5f;
    }
}
