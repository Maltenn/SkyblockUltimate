package io.github.maltenn.skyblockultimate.core.ui;

/** Small symbols of the item card, drawn in whole GUI pixels so they sit with the game's textures. */
public final class PixelArt {
    public static final int STAR = 7;
    public static final int COIN = 9;
    private static final String[] STAR_ROWS = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."};
    /** 1 outline, 2 rim light, 3 face, 4 face light, 5 stamp, 6 rim shade. */
    private static final String[] COIN_ROWS = {
        "..11111..",
        ".1222231.",
        "124443361",
        "124355361",
        "123453361",
        "123453361",
        "123355361",
        ".1336661.",
        "..11111.."};
    private static final int[] COIN_COLORS = {0, 0xFF6B3A0C, 0xFFFFF0A0, 0xFFF7B82E, 0xFFFFDC5C, 0xFFC47A14, 0xFFD68F1B};

    private PixelArt() {
    }

    /** A star lit from above, {@link #STAR} pixels square. */
    public static void star(Painter out, float x, float y, int rgb) {
        int light = Colors.mix(0xFF000000 | rgb, 0xFFFFFFFF, 0.35f);
        int dark = Colors.mix(0xFF000000 | rgb, 0xFF2A0A20, 0.28f);
        for (int row = 0; row < STAR_ROWS.length; row++) {
            int color = row < 3 ? light : row < 5 ? 0xFF000000 | rgb : dark;
            runs(out, STAR_ROWS[row], x, y + row, '#', color);
        }
    }

    public static void coin(Painter out, float x, float y) {
        for (int row = 0; row < COIN_ROWS.length; row++) {
            for (char c = '1'; c <= '6'; c++) {
                runs(out, COIN_ROWS[row], x, y + row, c, COIN_COLORS[c - '0']);
            }
        }
    }

    /**
     * How large one pixel of the coin is drawn in a square of {@code size}: the most whole device
     * pixels that fit, {@code device} of them per unit. In a square too small for that it just fits.
     */
    public static float coinPixel(float size, float device) {
        float fits = size * device / COIN;
        return (fits < 1 ? fits : (float) Math.floor(fits + 0.001f)) / device;
    }

    /** A diamond of five pixels centred on {@code x}. */
    public static void gem(Painter out, float x, float y, int argb) {
        int light = Colors.mix(argb, 0xFFFFFFFF, 0.45f);
        out.fillRect(x - 0.5f, y - 2.5f, 1, 1, 0, light);
        out.fillRect(x - 1.5f, y - 1.5f, 3, 1, 0, light);
        out.fillRect(x - 2.5f, y - 0.5f, 5, 1, 0, argb);
        out.fillRect(x - 1.5f, y + 0.5f, 3, 1, 0, Colors.mix(argb, 0xFF000000, 0.25f));
        out.fillRect(x - 0.5f, y + 1.5f, 1, 1, 0, Colors.mix(argb, 0xFF000000, 0.35f));
    }

    private static void runs(Painter out, String row, float x, float y, char wanted, int argb) {
        for (int i = 0; i < row.length(); i++) {
            if (row.charAt(i) != wanted) {
                continue;
            }
            int from = i;
            while (i + 1 < row.length() && row.charAt(i + 1) == wanted) {
                i++;
            }
            out.fillRect(x + from, y, i - from + 1, 1, 0, argb);
        }
    }
}
