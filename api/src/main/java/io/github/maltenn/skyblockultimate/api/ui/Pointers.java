package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.List;

/**
 * Small pictures that point somewhere, drawn in whole GUI pixels: where the player is on one of our maps and which way
 * they look, and an arrow to a place. Every direction is made once, one of {@link #TURNS}.
 */
@Experimental
public final class Pointers {
    /** Directions there are pictures for. */
    public static final int TURNS = 16;
    /** The edge of {@link #you}, dot, rim and view together. */
    public static final int YOU = 15;
    private static final String ARROWS = "\u2191\u2197\u2192\u2198\u2193\u2199\u2190\u2196";
    private static final ColorRef DOT = ColorRef.argb(0xFFFFFFFF), RIM = ColorRef.argb(0xE607061A), CLEAR = ColorRef.argb(0);
    /** The view gets weaker with distance. */
    private static final ColorRef[] VIEW = {ColorRef.argb(0xB3FFFFFF), ColorRef.argb(0x8CFFFFFF), ColorRef.argb(0x66FFFFFF),
            ColorRef.argb(0x40FFFFFF), ColorRef.argb(0x26FFFFFF)};
    private static final double WIDE = Math.toRadians(34);
    private static final int ARROW_SIZES = 25, FINE = 13;

    private static final Element.Pixels[] YOUS = new Element.Pixels[TURNS + 1];
    private static final java.util.Map<Arrow, Element.Pixels> MADE = new java.util.concurrent.ConcurrentHashMap<>();

    /** The last cut picture of each direction: along an edge it stays the same for as long as the player walks there. */
    private static final Cut[] CUTS = new Cut[TURNS + 1];

    private record Cut(int col, int row, int cols, int rows, Element.Pixels picture) {
    }

    private record Arrow(int size, int turn, ColorRef color) {
    }

    private Pointers() {
    }

    /** The direction one of the eight arrow signs shows, in degrees clockwise from up; -1 for any other text. */
    public static double degrees(String arrow) {
        int at = arrow.length() == 1 ? ARROWS.indexOf(arrow) : -1;
        return at < 0 ? -1 : at * 45;
    }

    /** The nearest picture for a direction. */
    public static int turn(double degrees) {
        return Math.floorMod((int) Math.round(degrees * TURNS / 360), TURNS);
    }

    /**
     * A map with the player on it: a white dot with a dark rim, and a fading view towards where they look. Near an edge
     * the view is cut off and the dot stays where it belongs.
     * @param width and {@code height} of the map
     * @param x and {@code y} the player's place on it, from its top left corner
     * @param degrees where they look, clockwise from the map's top, or below 0 when unknown: the dot alone
     */
    public static Element you(Element map, float width, float height, float x, float y, double degrees) {
        // Whole pixels, or its edges would be soft.
        int left = Math.round(Math.clamp(x, 0, width) - YOU / 2f), top = Math.round(Math.clamp(y, 0, height) - YOU / 2f);
        int col = Math.max(0, -left), row = Math.max(0, -top);
        int cols = Math.min(YOU, (int) Math.floor(width - left)) - col, rows = Math.min(YOU, (int) Math.floor(height - top)) - row;
        if (cols <= 0 || rows <= 0) return map;
        var dot = you(degrees);
        if (cols < YOU || rows < YOU) dot = cut(degrees < 0 ? TURNS : turn(degrees), dot, col, row, cols, rows);
        return new Element.Stack(List.of(map, new Element.Box(dot, BoxStyle.NONE.withPadding(new Insets(left + col, top + row, 0, 0)))),
                Anchor.TOP_LEFT);
    }

    /** The dot alone, its middle in the middle of {@link #YOU} pixels. */
    public static Element.Pixels you(double degrees) {
        int at = degrees < 0 ? TURNS : turn(degrees);
        if (YOUS[at] == null) YOUS[at] = picture(YOU, make(degrees < 0 ? -1 : at));
        return YOUS[at];
    }

    /**
     * An arrow in a square of {@code size} GUI pixels, 5 to 24. Below 13 it has eight directions: between them so few
     * pixels make no arrow.
     */
    public static Element.Pixels arrow(int size, double degrees, ColorRef color) {
        if (size < 5 || size >= ARROW_SIZES) throw new IllegalArgumentException("An arrow is 5 to 24 wide: " + size);
        // Only our own few colours and sizes: the pictures are kept.
        return MADE.computeIfAbsent(new Arrow(size, size < FINE ? turn(Math.round(degrees / 45) * 45) : turn(degrees), color), made -> {
            var shape = shape(size, made.turn);
            var colors = new ColorRef[size * size];
            for (int i = 0; i < colors.length; i++) colors[i] = shape[i] ? color : CLEAR;
            return picture(size, colors);
        });
    }

    private static Element.Pixels cut(int at, Element.Pixels from, int col, int row, int cols, int rows) {
        var last = CUTS[at];
        if (last == null || last.col != col || last.row != row || last.cols != cols || last.rows != rows) {
            CUTS[at] = last = new Cut(col, row, cols, rows, cut(from, col, row, cols, rows));
        }
        return last.picture;
    }

    private static Element.Pixels cut(Element.Pixels from, int col, int row, int cols, int rows) {
        var runs = new ArrayList<Element.Pixels.Run>();
        for (var run : from.runs()) {
            int x0 = Math.max(run.x(), col), x1 = Math.min(run.x() + run.width(), col + cols);
            if (x0 < x1 && run.y() >= row && run.y() < row + rows) {
                runs.add(new Element.Pixels.Run(x0 - col, run.y() - row, x1 - x0, 1, run.color()));
            }
        }
        return new Element.Pixels(cols, rows, runs);
    }

    private static Element.Pixels picture(int wide, ColorRef[] colors) {
        var runs = new ArrayList<Element.Pixels.Run>();
        for (int y = 0; y < wide; y++) {
            for (int x = 0; x < wide;) {
                var color = colors[y * wide + x];
                int from = x++;
                while (x < wide && colors[y * wide + x] == color) x++;
                if (color != CLEAR) runs.add(new Element.Pixels.Run(from, y, x - from, 1, color));
            }
        }
        return new Element.Pixels(wide, wide, runs);
    }

    private static ColorRef[] make(int turn) {
        var out = new ColorRef[YOU * YOU];
        int middle = YOU / 2;
        for (int i = 0; i < out.length; i++) {
            int x = i % YOU - middle, y = i / YOU - middle;
            double far = Math.hypot(x, y);
            if (Math.max(Math.abs(x), Math.abs(y)) <= 1) out[i] = DOT;
            else if (Math.max(Math.abs(x), Math.abs(y)) == 2 && Math.abs(x) + Math.abs(y) < 4) out[i] = RIM;
            else if (turn >= 0 && far < middle + .6 && Math.abs(off(Math.atan2(x, -y), turn)) < WIDE) {
                out[i] = VIEW[Math.clamp((int) (far - 2.2), 0, VIEW.length - 1)];
            } else out[i] = CLEAR;
        }
        return out;
    }

    private static double off(double angle, int turn) {
        double d = angle - turn * 2 * Math.PI / TURNS;
        return d - 2 * Math.PI * Math.rint(d / (2 * Math.PI));
    }

    private static boolean[] shape(int size, int turn) {
        var out = new boolean[size * size];
        if (size < FINE) {
            small(out, size, turn / 2);
            return out;
        }
        double angle = turn * 2 * Math.PI / TURNS, sin = Math.sin(angle), cos = Math.cos(angle);
        for (int i = 0; i < out.length; i++) {
            double px = (i % size + .5) / size * 2 - 1, py = (i / size + .5) / size * 2 - 1;
            // Turned back, so that it always points up here.
            double x = Math.abs(px * cos + py * sin), y = -px * sin + py * cos;
            out[i] = y >= -.95 && y <= .05 && x <= (y + .95) * .86 || y > .05 && y <= .9 && x <= .29;
        }
        return out;
    }

    /** Set pixel by pixel, the same on both sides of its shaft: up, or up and right, and turned by quarters. */
    private static void small(boolean[] out, int size, int eighth) {
        int last = size - 1;
        for (int i = 0; i < out.length; i++) {
            int x = i % size, y = i / size;
            boolean on = eighth % 2 == 0
                    ? y <= last / 2 ? Math.abs(2 * x - last) <= 2 * y : Math.abs(2 * x - last) <= 2
                    : x - y >= size / 3 || Math.abs(x + y - last) <= 1;
            for (int quarter = eighth / 2; quarter > 0; quarter--) {
                int turned = last - y;
                y = x;
                x = turned;
            }
            if (on) out[y * size + x] = true;
        }
    }
}
