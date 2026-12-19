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
 * <li>{@code named}: rows of buttons with names under the menu, exactly as wide as it.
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
    static final int NAMED_H = 22;
    private static final int NAMED_W = 48;

    static MenuButtonsLayout fit(Rect frame, int width, int height, int count, List<Rect> blocked, String preferred) {
        if (count == 0) {
            return EMPTY;
        }
        for (String style : List.of(preferred, "top", "side", "named")) {
            MenuButtonsLayout found = switch (style) {
                case "top" -> tabs(frame, height, count);
                case "side" -> list(frame, width, count, blocked);
                case "named" -> named(frame, width, height, count);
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
        int step = (int) Math.min(LIST_MAX, room / count);
        if (step < LIST_MIN) {
            return null;
        }
        for (boolean right : new boolean[] {true, false}) {
            float x = right ? frame.right() + LIST_GAP : frame.x() - LIST_GAP - LIST_W;
            Rect area = new Rect(x, frame.y(), LIST_W, frame.height());
            if (x < 2 || x + LIST_W > width - 2 || blocked.stream().anyMatch(area::intersects)) {
                continue;
            }
            // The rows fill the list's height, the spare pixels going to the first ones.
            int spare = step == LIST_MAX ? 0 : (int) room - step * count;
            var out = new ArrayList<Rect>();
            float y = frame.y() + LIST_PAD;
            for (int i = 0; i < count; i++) {
                int h = step + (i < spare ? 1 : 0);
                out.add(new Rect(x + LIST_PAD, y, LIST_W - 2 * LIST_PAD, h - 1));
                y += h;
            }
            return new MenuButtonsLayout(right ? "right" : "left", area, List.copyOf(out));
        }
        return null;
    }

    private static MenuButtonsLayout named(Rect frame, int width, int height, int count) {
        for (int across = 4; across <= 6; across++) {
            int lines = Math.ceilDiv(count, across);
            float top = frame.bottom() + GAP + 1;
            if (top + lines * (NAMED_H + GAP) - GAP > height - 2) {
                continue;
            }
            float cell = (frame.width() + GAP) / across;
            var out = new ArrayList<Rect>();
            for (int i = 0; i < count; i++) {
                int column = i % across;
                float x = frame.x() + Math.round(column * cell);
                out.add(new Rect(x, top + i / across * (NAMED_H + GAP),
                        frame.x() + Math.round((column + 1) * cell) - GAP - x, NAMED_H));
            }
            return new MenuButtonsLayout("named", around(out), List.copyOf(out));
        }
        // No room for the rows under a tall menu: one row over it and one under it, wider than the menu.
        int first = (count + 1) / 2;
        float above = frame.y() - GAP - 1 - NAMED_H;
        float below = frame.bottom() + GAP + 1;
        float row = first * (NAMED_W + GAP) - GAP;
        if (above < 0 || below + NAMED_H > height || row > width - 4) {
            return null;
        }
        var out = new ArrayList<Rect>();
        for (int i = 0; i < count; i++) {
            int inRow = i < first ? first : count - first;
            float x = Math.round(frame.centerX() - (inRow * (NAMED_W + GAP) - GAP) / 2f);
            out.add(new Rect(x + (i < first ? i : i - first) * (NAMED_W + GAP), i < first ? above : below,
                    NAMED_W, NAMED_H));
        }
        return new MenuButtonsLayout("named", around(out), List.copyOf(out));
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
