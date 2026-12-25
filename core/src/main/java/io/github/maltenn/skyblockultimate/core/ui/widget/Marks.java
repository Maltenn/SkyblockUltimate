package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;

/**
 * Small marks every control shares, drawn as shapes rather than glyphs (a glyph may be missing
 * from the font, design-language.md 6.2): the focus ring, the dropdown chevron, the open chevron,
 * the search glass and the close cross.
 */
public final class Marks {
    private Marks() {
    }

    /** The surface of a list row: the chosen one raised with an accent bar, the one under the pointer only half lit. */
    public static void row(DrawList out, Theme theme, Rect b, boolean selected, boolean hovered) {
        if (!selected && !hovered) return;
        Surfaces.fill(out, theme, selected ? Surfaces.Kind.SELECTED : Surfaces.Kind.ROW_HOVER, b.x() + 1, b.y() + 1,
                b.width() - 2, b.height() - 2, 0, selected ? theme.color(ThemeTokens.SURFACE_RAISED)
                        : theme.color(ThemeTokens.SURFACE_HOVER) & 0x00FFFFFF | 0x66000000);
        if (selected) out.fillRect(b.x() + 1, b.y() + 1, 2, b.height() - 2, 0, theme.color(ThemeTokens.ACCENT));
    }

    /** The text, cut with an ellipsis when it is wider than {@code width}. */
    public static String fit(UiContext ctx, String text, float width, TextStyle style) {
        if (ctx.measurer().width(text, style) <= width) return text;
        String cut = text;
        while (!cut.isEmpty() && ctx.measurer().width(cut + "…", style) > width) cut = cut.substring(0, cut.length() - 1);
        return cut.isEmpty() ? "" : cut + "…";
    }

    /** A 1 gp {@code focus_gap} then a 1 gp {@code focus_ring} outside the box (6.2). */
    public static void focusRing(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, radius > 0 ? radius + 1 : 0, theme.color(ThemeTokens.FOCUS_GAP));
        out.strokeRect(x - 2, y - 2, w + 4, h + 4, 1, radius > 0 ? radius + 2 : 0, theme.color(ThemeTokens.FOCUS_RING));
    }

    /** The ring drawn inside a box, for full-width rows whose outside is clipped. */
    public static void focusRingInside(Painter out, Theme theme, float x, float y, float w, float h, float radius) {
        out.strokeRect(x, y, w, h, 1, radius, theme.color(ThemeTokens.FOCUS_RING));
        out.strokeRect(x + 1, y + 1, w - 2, h - 2, 1, Math.max(0, radius - 1), theme.color(ThemeTokens.FOCUS_GAP));
    }

    /**
     * A chevron of two strokes meeting at a point, built from half-pixel steps so it reads as a
     * line rather than a staircase. {@code down}: a 5 x 3 "v"; otherwise a 3 x 5 "›".
     */
    public static void chevron(Painter out, float x, float y, boolean down, int argb) {
        float step = 0.5f;
        for (float t = 0; t <= 2.0001f; t += step) {
            if (down) {
                out.fillRect(x + t, y + t, 1, 1, 0, argb);
                out.fillRect(x + 4 - t, y + t, 1, 1, 0, argb);
            } else {
                out.fillRect(x + t, y + t, 1, 1, 0, argb);
                out.fillRect(x + t, y + 4 - t, 1, 1, 0, argb);
            }
        }
    }

    /** A right-pointing chevron {@code height} tall ({@code height / 2 + 1} wide), for titles. */
    public static void chevron(Painter out, float x, float y, float height, int argb) {
        float half = (float) Math.floor((height - 1) / 2);
        for (float t = 0; t <= half + 0.0001f; t += 0.5f) {
            out.fillRect(x + t, y + t, 1, 1, 0, argb);
            out.fillRect(x + t, y + 2 * half - t, 1, 1, 0, argb);
        }
    }

    /** A 7 x 5 check: a short and a long stroke. */
    public static void check(Painter out, float x, float y, int argb) {
        for (float t = 0; t <= 2.0001f; t += 0.5f) {
            out.fillRect(x + t, y + 1 + t, 1, 1, 0, argb);
        }
        for (float t = 0; t <= 4.0001f; t += 0.5f) {
            out.fillRect(x + 2 + t, y + 3 - t, 1, 1, 0, argb);
        }
    }

    /** A 7 x 7 cross (the close button), from half-pixel steps. */
    public static void cross(Painter out, float x, float y, float size, int argb) {
        float step = 0.5f;
        for (float t = 0; t <= size - 1 + 0.0001f; t += step) {
            out.fillRect(x + t, y + t, 1, 1, 0, argb);
            out.fillRect(x + size - 1 - t, y + t, 1, 1, 0, argb);
        }
    }

    private static final String[] BACK = {
            "#..###...",
            "#.#...#..",
            "##.....#.",
            "###....#.",
            ".......#.",
            ".#.....#.",
            "..#...#..",
            "...###..."};

    /** An arrow turning back to the default, 8 x 8. The font's own is too small to see. */
    public static void back(Painter out, float x, float y, int argb) {
        for (int row = 0; row < BACK.length; row++) {
            String line = BACK[row];
            for (int from = line.indexOf('#'); from >= 0; from = line.indexOf('#', from)) {
                int to = from;
                while (to < line.length() && line.charAt(to) == '#') to++;
                out.fillRect(x + from, y + row, to - from, 1, 0, argb);
                from = to;
            }
        }
    }

    /** A small magnifying glass, 7 x 7: a ring and a short handle. */
    public static void glass(Painter out, float x, float y, int argb) {
        out.strokeRect(x, y, 5, 5, 1, 2.5f, argb);
        for (float t = 0; t <= 1.5001f; t += 0.5f) {
            out.fillRect(x + 4 + t, y + 4 + t, 1, 1, 0, argb);
        }
    }
}
