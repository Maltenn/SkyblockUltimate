package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Pointers;
import java.util.function.IntFunction;
import java.util.ArrayList;
import java.util.List;

final class MapGrid {
    static final ColorRef CLEAR = ColorRef.argb(0);

    private MapGrid() {}

    static Element.Flow render(int cols, int rows, int size, IntFunction<ColorRef> colorAt) {
        List<Element> lines = new ArrayList<>();
        for (int start = 0; start < cols * rows; start += cols) {
            var runs = new ArrayList<Element>();
            int end = start + cols;
            for (int i = start; i < end;) {
                var color = colorAt.apply(i);
                int first = i++;
                while (i < end && color.equals(colorAt.apply(i))) i++;
                // A bar draws its own shade, which beside a turned map would show as stripes.
                runs.add(color.equals(CLEAR) ? new Element.Spacer((i - first) * size, size)
                        : new Element.Bar(1f, (i - first) * size, size, color, color));
            }
            lines.add(Element.row(0, runs.toArray(Element[]::new)));
        }
        return Element.column(0, lines);
    }

    /** A picture as a card's row, in the middle when the words above it are wider. */
    static Element.Flow row(Element.Flow picture) {
        return Element.row(0, new Element.Flex(new Element.Spacer(0, 0), 1), picture,
                new Element.Flex(new Element.Spacer(0, 0), 1));
    }

    /** A map with the player on it, at the middle of one of its squares. */
    static Element.Flow row(Element.Flow picture, int cols, int rows, int size, int you, double degrees) {
        if (you < 0) return row(picture);
        return row(Element.row(0, Pointers.you(picture, cols * size, rows * size, (you % cols + .5f) * size, (you / cols + .5f) * size,
                degrees)));
    }

    /** A square picture of {@code side} squares drawn {@code width} gp wide, each square whole gp and some a step larger. */
    static Element.Flow scaled(int side, int width, IntFunction<ColorRef> colorAt) {
        List<Element> lines = new ArrayList<>();
        for (int row = 0; row < side; row++) {
            int height = edge(row + 1, side, width) - edge(row, side, width);
            if (height == 0) continue;
            var runs = new ArrayList<Element>();
            for (int col = 0; col < side;) {
                var color = colorAt.apply(row * side + col);
                int first = col++;
                // A square without room would be a run of nothing.
                while (col < side && (edge(col + 1, side, width) == edge(col, side, width)
                        || color.equals(colorAt.apply(row * side + col)))) col++;
                int length = edge(col, side, width) - edge(first, side, width);
                if (length > 0) runs.add(new Element.Bar(1f, length, height, color, color));
            }
            lines.add(Element.row(0, runs.toArray(Element[]::new)));
        }
        return Element.column(0, lines);
    }

    private static int edge(int i, int side, int width) { return i * width / side; }
}
