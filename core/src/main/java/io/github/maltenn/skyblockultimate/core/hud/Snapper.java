package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.ArrayList;
import java.util.List;

/**
 * Snaps a moving rectangle to the edges and centres of other rectangles (the screen, visible
 * widgets, vanilla HUD elements) and reports guide lines to draw. Edges snap to edges (left to
 * left or to right, docking or aligning) and centres to centres. Each axis snaps on its own.
 */
public final class Snapper {
    private static final float[][] PAIRS = {{0, 0}, {0, 1}, {1, 0}, {1, 1}, {0.5f, 0.5f}};

    private Snapper() {
    }

    /** Something to snap to. */
    public record Candidate(Placement.Target target, Rect rect) {
    }

    /** A guide line: vertical at x = position, or horizontal at y = position, from..to along it. */
    public record Guide(boolean vertical, float position, float from, float to) {
    }

    /** One axis' match: which candidate, and which point fractions met (self on the moving rect). */
    public record Match(Candidate candidate, float selfFraction, float targetFraction) {
    }

    /**
     * @param dx movement to add on x so the matched lines meet
     * @param x the x match, or {@code null}
     */
    public record Result(float dx, float dy, Match x, Match y, List<Guide> guides) {
        /**
         * A placement attaching the widget to the candidate both axes matched, or {@code null}
         * when the axes matched different things or the screen.
         */
        public Placement attachment(float scale) {
            if (x == null || y == null || x.candidate() != y.candidate()
                    || x.candidate().target() instanceof Placement.Target.Screen) {
                return null;
            }
            return new Placement(x.candidate().target(), Anchor.of(x.targetFraction(), y.targetFraction()),
                    Anchor.of(x.selfFraction(), y.selfFraction()), 0, 0, scale);
        }
    }

    /** How another candidate meets the moving rectangle after the same movement, or {@code null}. */
    private static Match same(Rect moving, Candidate c, float by, boolean onX) {
        if (c.target() instanceof Placement.Target.Screen) {
            return null;
        }
        for (float[] pair : PAIRS) {
            float d = onX ? c.rect().x() + pair[1] * c.rect().width() - (moving.x() + pair[0] * moving.width())
                    : c.rect().y() + pair[1] * c.rect().height() - (moving.y() + pair[0] * moving.height());
            if (Math.abs(d - by) < 0.01f) {
                return new Match(c, pair[0], pair[1]);
            }
        }
        return null;
    }

    public static Result snap(Rect moving, List<Candidate> candidates, float threshold) {
        Match bestX = null;
        float bestDx = 0;
        Match bestY = null;
        float bestDy = 0;
        for (Candidate c : candidates) {
            for (float[] pair : PAIRS) {
                float dx = c.rect().x() + pair[1] * c.rect().width() - (moving.x() + pair[0] * moving.width());
                if (Math.abs(dx) <= threshold && (bestX == null || Math.abs(dx) < Math.abs(bestDx))) {
                    bestX = new Match(c, pair[0], pair[1]);
                    bestDx = dx;
                }
                float dy = c.rect().y() + pair[1] * c.rect().height() - (moving.y() + pair[0] * moving.height());
                if (Math.abs(dy) <= threshold && (bestY == null || Math.abs(dy) < Math.abs(bestDy))) {
                    bestY = new Match(c, pair[0], pair[1]);
                    bestDy = dy;
                }
            }
        }
        if (bestX != null && bestY != null && bestX.candidate() != bestY.candidate()) {
            // Cards of one column share their edges: the one the card lands under counts, not the first of them.
            Match x = same(moving, bestY.candidate(), bestDx, true);
            Match y = x == null ? same(moving, bestX.candidate(), bestDy, false) : null;
            bestX = x != null ? x : bestX;
            bestY = y != null ? y : bestY;
        }
        Rect moved = moving.translate(bestDx, bestDy);
        List<Guide> guides = new ArrayList<>(2);
        if (bestX != null) {
            Rect t = bestX.candidate().rect();
            float at = t.x() + bestX.targetFraction() * t.width();
            guides.add(new Guide(true, at, Math.min(t.y(), moved.y()), Math.max(t.bottom(), moved.bottom())));
        }
        if (bestY != null) {
            Rect t = bestY.candidate().rect();
            float at = t.y() + bestY.targetFraction() * t.height();
            guides.add(new Guide(false, at, Math.min(t.x(), moved.x()), Math.max(t.right(), moved.right())));
        }
        return new Result(bestDx, bestDy, bestX, bestY, guides);
    }
}
