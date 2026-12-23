package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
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
    /** The side list's width, how far long names may widen it, and its distance from the menu. */
    static final int LIST_W = 82;
    static final int LIST_WIDEST = 106;
    static final int LIST_GAP = 4;
    static final int LIST_PAD = 4;
    private static final int LIST_MIN = 11;
    private static final int LIST_MAX = 22;

    static MenuButtonsLayout fit(Rect frame, int width, int height, int count, List<Rect> blocked, String preferred) {
        return fit(frame, width, height, count, blocked, preferred, LIST_W);
    }

    /** @param wanted the side list's width for its names; it stays at {@link #LIST_W} where that has no room */
    static MenuButtonsLayout fit(Rect frame, int width, int height, int count, List<Rect> blocked, String preferred,
            int wanted) {
        if (count == 0) {
            return EMPTY;
        }
        for (String style : List.of(preferred, "top", "side")) {
            MenuButtonsLayout found = switch (style) {
                case "top" -> tabs(frame, height, count);
                case "side" -> sideList(frame, width, count, blocked, Math.clamp(wanted, LIST_W, LIST_WIDEST));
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

    private static MenuButtonsLayout sideList(Rect frame, int width, int count, List<Rect> blocked, int wide) {
        // A longer name never moves the list to the other side: an open recipe book stands there.
        for (boolean right : new boolean[] {true, false}) {
            MenuButtonsLayout found = list(frame, width, count, blocked, wide, right);
            if (found == null && wide != LIST_W) found = list(frame, width, count, blocked, LIST_W, right);
            if (found != null) return found;
        }
        return null;
    }

    private static MenuButtonsLayout list(Rect frame, int width, int count, List<Rect> blocked, int listW,
            boolean right) {
        float room = frame.height() - 2 * LIST_PAD;
        int step = (int) Math.min(LIST_MAX, room / count);
        if (step < LIST_MIN) {
            return null;
        }
        float x = right ? frame.right() + LIST_GAP : frame.x() - LIST_GAP - listW;
        Rect area = new Rect(x, frame.y(), listW, frame.height());
        if (x < 2 || x + listW > width - 2 || blocked.stream().anyMatch(area::intersects)) {
            return null;
        }
        // The rows fill the list's height, the spare pixels going to the first ones.
        int spare = step == LIST_MAX ? 0 : (int) room - step * count;
        var out = new ArrayList<Rect>();
        float y = frame.y() + LIST_PAD;
        for (int i = 0; i < count; i++) {
            int h = step + (i < spare ? 1 : 0);
            out.add(new Rect(x + LIST_PAD, y, listW - 2 * LIST_PAD, h - 1));
            y += h;
        }
        return new MenuButtonsLayout(right ? "right" : "left", area, List.copyOf(out));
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
