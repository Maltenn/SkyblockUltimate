package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;

/**
 * The rectangles of a {@link Shape.Bar}: a dark outline, a sunken track and a fill lit from above, as
 * the meters on our cards. They never overlap, so nothing flickers however far away the bar is.
 */
public final class BarMesh {
    /** Block size of the whole bar with its outline. The text beside it is as tall as the bar. */
    public static final double WIDTH = 1.15, HEIGHT = 0.15;
    private static final double EDGE = 0.02, LIT = 0.022, SHADE = 0.03;
    private static final double MARKED = 1.25;
    /** Up to here the bar has one size in the world, from here one size on screen, up to three times as large. */
    private static final double FAR = 9, LARGEST = 3;

    /** Takes one rectangle, in blocks from the middle of the bar, right and up positive. */
    @FunctionalInterface
    public interface Sink {
        void rect(double left, double bottom, double right, double top, int argb);
    }

    private BarMesh() {
    }

    public static double scale(boolean marked, double distance) {
        return (marked ? MARKED : 1) * Math.clamp(distance / FAR, 1, LARGEST);
    }

    public static void build(double fill, int argb, boolean marked, Theme theme, Sink out) {
        double x = WIDTH / 2, y = HEIGHT / 2, ix = x - EDGE, iy = y - EDGE;
        int edge = theme.color(marked ? ThemeTokens.ACCENT : ThemeTokens.PIXEL_OUTLINE) | 0xFF000000;
        out.rect(-x, iy, x, y, edge);
        out.rect(-x, -y, x, -iy, edge);
        out.rect(-x, -iy, -ix, iy, edge);
        out.rect(ix, -iy, x, iy, edge);
        // A mob that is alive always shows some of its bar.
        double full = fill <= 0 ? 0 : Math.max(0.03, fill);
        double end = -ix + 2 * ix * full;
        if (full > 0) {
            int color = argb | 0xFF000000;
            if (Surfaces.pixel(theme)) {
                out.rect(-ix, -iy, end, iy, color);
            } else {
                out.rect(-ix, iy - LIT, end, iy, Colors.mix(color, 0xFFFFFFFF, 0.4f));
                out.rect(-ix, -iy + SHADE, end, iy - LIT, color);
                out.rect(-ix, -iy, end, -iy + SHADE, Colors.mix(color, 0xFF000000, 0.28f));
            }
        }
        if (full < 1) {
            out.rect(end, -iy, ix, iy, theme.color(ThemeTokens.SURFACE_SUNKEN) & 0xFFFFFF | 0xD8000000);
        }
    }
}
