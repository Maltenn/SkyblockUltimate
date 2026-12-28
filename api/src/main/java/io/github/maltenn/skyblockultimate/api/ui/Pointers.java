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
    private static final int ARROW_SIZES = 25;

    private static final ColorRef[][] YOUS = new ColorRef[TURNS][];
    private static final boolean[][][] SHAPES = new boolean[ARROW_SIZES][TURNS][];

    private Pointers() {
    }

    /** Takes one piece of a picture. */
    @FunctionalInterface
    public interface Pixels {
        void fill(int x, int y, int width, int height, ColorRef color);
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
        float left = Math.clamp(x, 0, width) - YOU / 2f, top = Math.clamp(y, 0, height) - YOU / 2f;
        int col = (int) Math.ceil(Math.max(0, -left)), row = (int) Math.ceil(Math.max(0, -top));
        int cols = Math.min(YOU, (int) Math.floor(width - left)) - col, rows = Math.min(YOU, (int) Math.floor(height - top)) - row;
        if (cols <= 0 || rows <= 0) return map;
        var colors = colors(degrees);
        var dot = picture(row, rows, col, cols, i -> colors[i], YOU);
        return new Element.Stack(List.of(map, new Element.Box(dot, BoxStyle.NONE.withPadding(new Insets(left + col, top + row, 0, 0)))),
                Anchor.TOP_LEFT);
    }

    /** The same picture for a screen that draws itself, with its middle at 0. */
    public static void you(double degrees, Pixels out) {
        var colors = colors(degrees);
        for (int y = 0; y < YOU; y++) {
            for (int x = 0; x < YOU;) {
                var color = colors[y * YOU + x];
                int from = x++;
                while (x < YOU && colors[y * YOU + x] == color) x++;
                if (color != CLEAR) out.fill(from - YOU / 2, y - YOU / 2, x - from, 1, color);
            }
        }
    }

    /** An arrow in a square of {@code size} GUI pixels, 5 to 24. */
    public static Element arrow(int size, double degrees, ColorRef color) {
        var shape = shape(size, turn(degrees));
        return picture(0, size, 0, size, i -> shape[i] ? color : CLEAR, size);
    }

    private static Element picture(int row, int rows, int col, int cols, java.util.function.IntFunction<ColorRef> at, int wide) {
        var lines = new ArrayList<Element>(rows);
        for (int y = row; y < row + rows; y++) {
            var runs = new ArrayList<Element>();
            for (int x = col; x < col + cols;) {
                var color = at.apply(y * wide + x);
                int from = x++;
                while (x < col + cols && at.apply(y * wide + x) == color) x++;
                runs.add(color == CLEAR ? new Element.Spacer(x - from, 1) : new Element.Bar(1, x - from, 1, color, color));
            }
            lines.add(Element.row(0, runs.toArray(Element[]::new)));
        }
        return Element.column(0, lines);
    }

    private static ColorRef[] colors(double degrees) {
        if (degrees < 0) return make(-1);
        int turn = turn(degrees);
        if (YOUS[turn] == null) YOUS[turn] = make(turn);
        return YOUS[turn];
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
        if (size < 5 || size >= ARROW_SIZES) throw new IllegalArgumentException("An arrow is 5 to 24 wide: " + size);
        if (SHAPES[size][turn] == null) {
            var out = new boolean[size * size];
            double angle = turn * 2 * Math.PI / TURNS, sin = Math.sin(angle), cos = Math.cos(angle);
            for (int i = 0; i < out.length; i++) {
                double px = (i % size + .5) / size * 2 - 1, py = (i / size + .5) / size * 2 - 1;
                // Turned back, so that it always points up here.
                double x = Math.abs(px * cos + py * sin), y = -px * sin + py * cos;
                out[i] = y >= -.95 && y <= .05 && x <= (y + .95) * .86 || y > .05 && y <= .9 && x <= .29;
            }
            SHAPES[size][turn] = out;
        }
        return SHAPES[size][turn];
    }
}
