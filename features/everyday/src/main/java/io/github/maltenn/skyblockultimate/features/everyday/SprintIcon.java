package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.util.ArrayList;
import java.util.List;

/** A figure that runs and one that stands: told apart by shape, not only by color, over any ground. */
final class SprintIcon {
    static final int WIDTH = 11, HEIGHT = 12;
    private static final ColorRef RIM = ColorRef.argb(0xE607061A);
    private static final List<String> RUNS = List.of(
            "......##.",
            "......##.",
            "..####...",
            ".#..###..",
            "#..##..##",
            "...##....",
            "..####...",
            "..#..##..",
            "##....#..",
            "......##.");
    private static final List<String> STANDING = List.of(
            "....##...",
            "....##...",
            "...####..",
            "..#.##.#.",
            "..#.##.#.",
            "....##...",
            "...#..#..",
            "...#..#..",
            "...#..#..",
            "..##..##.");
    static final Element STANDS = draw(STANDING, ThemeTokens.TEXT_MUTED);

    private SprintIcon() {}

    static Element runs(ColorRef color) {
        return draw(RUNS, color);
    }

    private static Element draw(List<String> shape, ColorRef color) {
        var runs = new ArrayList<Element.Pixels.Run>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH;) {
                int kind = kind(shape, x, y), from = x++;
                while (x < WIDTH && kind(shape, x, y) == kind) x++;
                if (kind > 0) runs.add(new Element.Pixels.Run(from, y, x - from, 1, kind == 2 ? color : RIM));
            }
        }
        return new Element.Pixels(WIDTH, HEIGHT, runs);
    }

    /** 2 for the figure, 1 for the dark edge around it, 0 for nothing. */
    private static int kind(List<String> shape, int x, int y) {
        if (set(shape, x, y)) return 2;
        for (int near = 0; near < 9; near++) {
            if (set(shape, x + near % 3 - 1, y + near / 3 - 1)) return 1;
        }
        return 0;
    }

    private static boolean set(List<String> shape, int x, int y) {
        return y > 0 && y <= shape.size() && x > 0 && x <= shape.getFirst().length()
                && shape.get(y - 1).charAt(x - 1) == '#';
    }
}
