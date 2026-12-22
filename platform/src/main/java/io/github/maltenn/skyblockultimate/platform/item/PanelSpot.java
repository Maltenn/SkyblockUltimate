package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.List;

/**
 * Where a card beside a menu goes so that it and the item tooltip can both be read, in the menu's GUI
 * pixels. It stays at its home whenever that is free. Otherwise it takes the nearest place on the
 * screen that hides least: beside, above or below whatever is in the way.
 *
 * @param home where the card stands when nothing is in the way
 * @param frame the menu
 * @param tooltip where the tooltip is, or {@link Rect#EMPTY}
 * @param keepOff what the card must leave alone: the buttons, the search box, another card
 * @param overMenu whether it may rather lie on the menu than under the tooltip; right for a card that
 *     belongs to the hovered item, wrong for one that stands there all the time
 */
public record PanelSpot(Rect home, Rect frame, Rect tooltip, List<Rect> keepOff, boolean overMenu, int screenW, int screenH) {
    static final int GAP = 4;
    /** Cards and buttons beside the menu keep this distance from it. */
    static final int FRAME_GAP = 6;
    static final int MARGIN = 2;

    public PanelSpot {
        keepOff = List.copyOf(keepOff);
    }

    /** @param last where the card stood in the last frame; kept while a tooltip shows, so it does not hop */
    Rect place(Rect last) {
        Rect best = inside(home.x(), home.y());
        double least = cost(best);
        if (least == 0 && tooltip.width() <= 0) {
            return best;
        }
        if (last != null && last.width() == home.width() && last.height() == home.height()) {
            Rect kept = inside(last.x(), last.y());
            if (cost(kept) == 0) {
                return kept;
            }
        }
        if (least == 0) {
            return best;
        }
        float[] xs = new float[2 * keepOff.size() + 5];
        float[] ys = new float[xs.length];
        int n = 0;
        xs[n] = home.x();
        ys[n++] = home.y();
        n = around(frame, FRAME_GAP, xs, ys, n);
        n = around(tooltip, GAP, xs, ys, n);
        for (Rect rect : keepOff) {
            n = around(rect, GAP, xs, ys, n);
        }
        double near = 0;
        for (float x : xs) {
            for (float y : ys) {
                Rect spot = inside(x, y);
                double cost = cost(spot);
                double far = Math.abs(spot.x() - home.x()) + Math.abs(spot.y() - home.y());
                if (cost < least || cost == least && far < near) {
                    best = spot;
                    least = cost;
                    near = far;
                }
            }
        }
        return best;
    }

    private int around(Rect rect, int gap, float[] xs, float[] ys, int n) {
        xs[n] = rect.x() - gap - home.width();
        ys[n++] = rect.y() - gap - home.height();
        xs[n] = rect.right() + gap;
        ys[n++] = rect.bottom() + gap;
        return n;
    }

    /** What the card would hide or be hidden by. */
    private double cost(Rect spot) {
        double cost = shared(spot, tooltip) * (overMenu ? 10 : 1) + shared(spot, frame) * (overMenu ? 1 : 10);
        for (Rect rect : keepOff) {
            cost += shared(spot, rect) * 100;
        }
        return cost;
    }

    /** Where the tooltip of a card's row goes: right of the card, else left, below or above it. */
    public static Rect beside(Rect card, float y, float width, float height, int screenW, int screenH, int margin) {
        float right = card.right() + GAP;
        float left = card.x() - GAP - width;
        float below = card.bottom() + GAP;
        float above = card.y() - GAP - height;
        if (right + width <= screenW - margin) return new Rect(right, y, width, height);
        if (left >= margin) return new Rect(left, y, width, height);
        float x = card.x();
        return new Rect(x, below + height <= screenH - margin || above < margin ? below : above, width, height);
    }

    static double shared(Rect a, Rect b) {
        double w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
        double h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
        return w > 0 && h > 0 ? w * h : 0;
    }

    private Rect inside(float x, float y) {
        return home.withPosition(Math.max(MARGIN, Math.min(x, screenW - MARGIN - home.width())),
                Math.max(MARGIN, Math.min(y, screenH - MARGIN - home.height())));
    }
}
