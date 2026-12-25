package io.github.maltenn.skyblockultimate.platform.item;

import static io.github.maltenn.skyblockultimate.platform.item.PanelSpot.FRAME_GAP;
import static io.github.maltenn.skyblockultimate.platform.item.PanelSpot.GAP;
import static io.github.maltenn.skyblockultimate.platform.item.PanelSpot.MARGIN;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import java.util.List;

/** Side columns available to standing panels, independent of the moving item tooltip. */
record PanelRoom(Rect frame, int width, int height, Rect left, Rect right) implements MenuPanelRegistry.Room {
    static final int MIN_WIDTH = 60;
    /** A strip lower than this, under the hovered slot's card, holds no panel. */
    static final int MIN_HEIGHT = 60;

    static PanelRoom measure(Rect frame, int width, int height, MenuButtonsLayout rail, Rect search, Rect hover) {
        // Keep the old home, including its extra gap outside a side list.
        float offset = rail.occupied().width() + FRAME_GAP;
        float end = frame.x() - FRAME_GAP - (rail.side().equals("left") ? offset : 0);
        float start = frame.right() + FRAME_GAP + (rail.side().equals("right") ? offset : 0);
        return new PanelRoom(frame, width, height,
                side(MARGIN, end, height, search, hover), side(start, width - MARGIN, height, search, hover));
    }

    private static Rect side(float start, float end, int height, Rect search, Rect hover) {
        float top = MARGIN;
        if (search.x() < end && search.right() > start) top = search.bottom() + GAP;
        float bottom = height - MARGIN;
        if (hover != null && hover.x() < end && hover.right() > start && hover.bottom() > top) {
            // Keep the full width below a preview, or use the larger strip beside it
            // when it reaches the foot of the screen.
            if (hover.bottom() + GAP < bottom) {
                top = hover.bottom() + GAP;
            } else if (hover.x() - start > end - hover.right()) {
                end = hover.x() - GAP;
            } else {
                start = hover.right() + GAP;
            }
        }
        return top >= bottom ? Rect.EMPTY : new Rect(start, top, Math.max(0, end - start), bottom - top);
    }

    @Override
    public float maxWidth() {
        return Math.max(left.width(), right.width());
    }

    @Override
    public float maxHeight(float naturalWidth) {
        return side(naturalWidth).height();
    }

    /** The side panels of that width take: the right one when they fit there or it is the wider one. */
    Rect side(float naturalWidth) {
        return naturalWidth <= right.width() || right.width() >= left.width() ? right : left;
    }

    /** The side the hovered slot's card takes: the left one when it fits there or it is the wider one. */
    Rect hoverSide(float naturalWidth) {
        return naturalWidth <= left.width() || left.width() >= right.width() ? left : right;
    }

    /** Keep the old tooltip solver and pointer hold, but only accept safe results. */
    Rect place(Size size, float naturalWidth, float homeY, Rect tooltip, List<Rect> taken, Rect last,
               float mouseX, float mouseY) {
        float w = size.width();
        float h = size.height();
        if (maxWidth() < MIN_WIDTH || w <= 0 || w > maxWidth()) return null;
        Rect side = side(naturalWidth);
        if (h > side.height() && side.height() < MIN_HEIGHT) return null;
        boolean useRight = side == right;
        float x = useRight ? side.x() : side.right() - w;
        Rect home = new Rect(x, Math.max(MARGIN, homeY), w, h);
        if (last != null && last.width() == w && last.height() == h && last.contains(mouseX, mouseY)
                && clear(last, taken)) return last;
        Rect at = new PanelSpot(home, frame, tooltip, taken, false, width, height).place(last);
        if (clear(at, taken)) return at;
        // A tall column may run off the bottom. Clamping it back up would cover the search box.
        Rect other = useRight ? left : right;
        if (w <= other.width() && other.height() > side.height()) {
            Rect alternate = home.withPosition(useRight ? other.right() - w : other.x(), other.y());
            if (clear(alternate, taken)) return alternate;
        }
        Rect fallback = home.withPosition(x, side.y());
        return clear(fallback, taken) ? fallback : null;
    }

    private boolean clear(Rect at, List<Rect> taken) {
        return at.x() >= MARGIN && at.right() <= width - MARGIN && at.y() >= MARGIN && at.y() < height - MARGIN
                && !frame.intersects(at) && taken.stream().noneMatch(at::intersects);
    }
}
