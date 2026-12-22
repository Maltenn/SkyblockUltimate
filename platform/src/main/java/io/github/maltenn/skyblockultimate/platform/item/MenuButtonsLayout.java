package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import java.util.ArrayList;
import java.util.List;

/**
 * Where the menu buttons go, in scaled GUI pixels around the menu's own frame (round 10). The menu
 * never moves: the buttons line up with it.
 *
 * <ul>
 * <li>{@code top} (default): tabs standing on the menu's top edge; what does not fit hangs from its
 * bottom edge, as the creative inventory's tabs do;
 * <li>{@code side}: a list with names beside the menu, exactly as tall as it;
 * </ul>
 *
 * A style that has no room on this screen falls back to the next one.
 */
record MenuButtonsLayout(String side, Rect occupied, List<Rect> tabs) {
    static final MenuButtonsLayout EMPTY = new MenuButtonsLayout("", Rect.EMPTY, List.of());
    static final int TAB = 20;
    static final int GAP = 2;
    /** The side list's width and its distance from the menu. */
    static final int LIST_W = 82;
    static final int LIST_GAP = 4;
    static final int LIST_PAD = 4;
    private static final int LIST_MIN = 11;
    private static final int LIST_MAX = 22;

    static MenuButtonsLayout fit(Rect frame, int width, int height, int count, List<Rect> blocked, String preferred) {
        if (count == 0) {
            return EMPTY;
        }
        // Keep side controls off the top rail even when both providers are active.
        for (String style : preferred.equals("side") ? List.of("side") : List.of("top", "side")) {
            MenuButtonsLayout found = switch (style) {
                case "top" -> tabs(frame, height, count);
                case "side" -> list(frame, width, count, blocked);
                default -> null;
            };
            if (found != null && blocked.stream().noneMatch(b -> found.tabs().stream().anyMatch(b::intersects))) {
                return found;
            }
        }
        return EMPTY;
    }

    private static MenuButtonsLayout tabs(Rect frame, int height, int count) {
        int across = Math.max(1, (int) (frame.width() + GAP) / (TAB + GAP));
        boolean above = frame.y() >= TAB;
        boolean below = frame.bottom() + TAB <= height;
        if (count > across * ((above ? 1 : 0) + (below ? 1 : 0))) {
            return null;
        }
        // Two edges share the buttons evenly, so neither row is left with a lone tab.
        int first = !above ? 0 : count <= across ? count : (count + 1) / 2;
        var out = new ArrayList<Rect>();
        edge(out, frame, first, frame.y() - TAB);
        edge(out, frame, count - first, frame.bottom());
        return new MenuButtonsLayout("top", around(out), List.copyOf(out));
    }

    private static void edge(List<Rect> out, Rect frame, int count, float y) {
        float x = Math.round(frame.centerX() - (count * (TAB + GAP) - GAP) / 2f);
        for (int i = 0; i < count; i++) {
            out.add(new Rect(x + i * (TAB + GAP), y, TAB, TAB));
        }
    }

    private static MenuButtonsLayout list(Rect frame, int width, int count, List<Rect> blocked) {
        float room = frame.height() - 2 * LIST_PAD;
        int columns = Math.ceilDiv(count, Math.max(1, (int) room / LIST_MIN));
        int rows = Math.ceilDiv(count, columns);
        int columnWidth = Math.min(LIST_W, (int) (Math.max(frame.x(), width - frame.right()) - LIST_GAP - 2) / columns);
        if (columnWidth < 60) return null;
        int listWidth = columnWidth * columns;
        int step = (int) Math.min(LIST_MAX, room / rows);
        if (step < LIST_MIN) {
            return null;
        }
        for (boolean right : new boolean[] {true, false}) {
            float x = right ? frame.right() + LIST_GAP : frame.x() - LIST_GAP - listWidth;
            Rect area = new Rect(x, frame.y(), listWidth, frame.height());
            if (x < 2 || x + listWidth > width - 2 || blocked.stream().anyMatch(area::intersects)) {
                continue;
            }
            // The rows fill the list's height, the spare pixels going to the first ones.
            int spare = step == LIST_MAX ? 0 : (int) room - step * rows;
            var out = new ArrayList<Rect>();
            float y = frame.y() + LIST_PAD;
            for (int i = 0; i < count; i++) {
                if (i % rows == 0) y = frame.y() + LIST_PAD;
                int h = step + (i % rows < spare ? 1 : 0);
                out.add(new Rect(x + i / rows * columnWidth + LIST_PAD, y, columnWidth - 2 * LIST_PAD, h - 1));
                y += h;
            }
            return new MenuButtonsLayout(right ? "right" : "left", area, List.copyOf(out));
        }
        return null;
    }

    static Rect leftCard(float right, float top, int height, Size size) {
        if (size.width() <= 0 || size.height() <= 0) return Rect.EMPTY;
        float scale = Math.min(1, Math.min((right - 2) / size.width(), (height - 2 - top) / size.height()));
        if (scale < 0.65f) return Rect.EMPTY;
        float width = size.width() * scale;
        return new Rect(right - width, top, width, size.height() * scale);
    }

    private static Rect around(List<Rect> rects) {
        float x = Float.MAX_VALUE;
        float y = Float.MAX_VALUE;
        float right = 0;
        float bottom = 0;
        for (Rect r : rects) {
            x = Math.min(x, r.x());
            y = Math.min(y, r.y());
            right = Math.max(right, r.right());
            bottom = Math.max(bottom, r.bottom());
        }
        return Rect.between(x, y, right, bottom);
    }
}
