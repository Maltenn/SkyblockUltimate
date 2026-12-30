package io.github.maltenn.skyblockultimate.core.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Small pieces cut out of an item's own picture, as the game cuts the bits of a block that breaks. Pure arithmetic. */
public final class Fragments {
    /** A piece is this many pixels wide and high. */
    public static final int SIDE = 4;
    /** The most pieces of one picture that are told apart. */
    static final int MOST = 10;
    public static final int[][] NONE = {};

    private Fragments() {
    }

    /**
     * The fullest pieces of a picture, each {@link #SIDE} rows of {@link #SIDE} pixels.
     *
     * @param argb the picture row by row; a taller one than wide is an animation, and only its first part counts
     */
    public static int[][] of(int[] argb, int width) {
        int height = width <= 0 ? 0 : Math.min(width, argb.length / width);
        if (width < SIDE || height < SIDE) {
            return NONE;
        }
        // A finer picture than the game's own gives pieces as large as those of the game's.
        int step = Math.max(1, width / 16);
        List<int[]> found = new ArrayList<>();
        for (int y = 0; y + SIDE * step <= height; y += 2 * step) {
            for (int x = 0; x + SIDE * step <= width; x += 2 * step) {
                int[] piece = new int[SIDE * SIDE];
                for (int i = 0; i < piece.length; i++) {
                    int pixel = argb[(y + i / SIDE * step) * width + x + i % SIDE * step];
                    piece[i] = pixel >>> 24 < 128 ? 0 : 0xFF000000 | pixel;
                }
                if (filled(piece) >= SIDE * SIDE / 2) {
                    found.add(piece);
                }
            }
        }
        found.sort((a, b) -> Integer.compare(filled(b), filled(a)));
        // Not only the top rows: as many from all over the picture.
        int count = Math.min(MOST, found.size());
        int full = (int) found.stream().filter(piece -> filled(piece) == SIDE * SIDE).count();
        int among = Math.max(count, full);
        int[][] out = new int[count][];
        for (int i = 0; i < count; i++) {
            out[i] = found.get(i * among / count);
        }
        return out;
    }

    private static int filled(int[] piece) {
        return (int) Arrays.stream(piece).filter(pixel -> pixel != 0).count();
    }

    /** Broken stone: lit from above, dark below, with a corner knocked off. */
    static int[][] stone(int face, int light, int dark) {
        int[][] out = new int[4][SIDE * SIDE];
        for (int n = 0; n < out.length; n++) {
            for (int i = 0; i < SIDE * SIDE; i++) {
                int x = i % SIDE;
                int y = i / SIDE;
                int color = y == 0 || x == 0 && y < 3 ? Colors.mix(face, 0xFF000000 | light, 0.35f)
                        : y == SIDE - 1 || x == SIDE - 1 ? Colors.mix(face, 0xFF000000 | dark, 0.45f) : face;
                out[n][i] = color;
            }
            out[n][new int[] {0, 3, 12, 15}[n]] = 0;
            if (n % 2 == 1) {
                out[n][new int[] {0, 7, 0, 14}[n]] = 0;
            }
        }
        return out;
    }
}
