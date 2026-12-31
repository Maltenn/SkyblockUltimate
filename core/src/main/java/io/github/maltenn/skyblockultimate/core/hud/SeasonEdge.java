package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Snow, pumpkins and webs, or grass and eggs on the top edge of a card (round 17, "Card edges"). Our own pixels, made in
 * code: a strip of {@link #ABOVE} rows over the card and a few inside it, where no text stands. Each strip is made once
 * for its width and replayed; it takes no room and changes no card.
 */
public final class SeasonEdge {
    /** Rows of the strip over the card's top edge, and all of them. */
    static final int ABOVE = 9;
    static final int ROWS = 18;
    /** Rows inside a panel above its first line of text, and columns left and right of it. */
    static final int FREE_ROWS = 3;
    /** The same rows in a card: its text begins higher, and the letters have an outline. */
    static final int CARD_ROWS = 2;
    static final int FREE_COLUMNS = 5;
    /** How much of a card's left a badge takes. */
    private static final int BADGE = 13;
    private static final int KEPT = 96;
    private static final float AMOUNT = 0.55f;
    private static final int OUTLINE = 0xC007071A;
    private static final int INK = 0xFF07071A;

    private static final String[] PUMPKIN = {"..g...", ".oOoo.", "oOoOoo", "oyoOyo", "ooyyoo", ".oooo."};
    private static final String[] EGG = {".kkk.", "kwaak", "kbbbk", "kaaak", "kaaDk", ".kkk."};
    private static final int[][] SHELLS = {{0xFFFF9EC4, 0xFFFFF0A8, 0xFFC47A96}, {0xFF8FDCFF, 0xFFFFFFFF, 0xFF6EA9C4},
            {0xFFC79BFF, 0xFFFFD75E, 0xFF9977C4}, {0xFFFFB86B, 0xFFFFFFFF, 0xFFC48E52}};

    private record Key(Season season, int width, int room, boolean badge, int free, int variant) {
    }

    private final Map<Key, DrawList> made = new HashMap<>();

    /**
     * Draws the edge of a card whose top left corner is the origin, in the card's own pixels.
     *
     * @param room free pixels over the card: nothing is drawn further up
     * @param badge the card's picture stands out at its left, so nothing is drawn there
     * @param card a card, whose text begins higher than that of our scoreboard
     * @param variant so that two cards of one width do not look the same
     */
    public void paint(Painter out, Season season, float width, float room, boolean badge, boolean card, int variant) {
        var key = new Key(season, Math.round(width), Math.clamp((int) room, 0, ABOVE), badge, card ? CARD_ROWS : FREE_ROWS, variant & 3);
        DrawList list = made.get(key);
        if (list == null) {
            if (made.size() >= KEPT) {
                made.clear();
            }
            list = record(pixels(season, key.width, key.room, badge, key.free, key.variant));
            made.put(key, list);
        }
        list.replay(out);
    }

    /** The strip as colours, row by row; row {@link #ABOVE} is the first of the card itself. */
    static int[][] pixels(Season season, int width, int room, boolean badge, int free, int variant) {
        int[][] grid = new int[ROWS][Math.max(0, width)];
        int from = badge ? BADGE : 1;
        int to = width - 1;
        if (to - from < 12 || room < 1) {
            return grid;
        }
        // Spread wide: seeds next to each other begin with nearly the same number.
        Random random = new Random((91 + variant * 77L + season.ordinal() * 1009L) * 0x9E3779B97F4A7C15L);
        switch (season) {
            case CHRISTMAS -> snow(grid, from, to, room, free, random);
            case HALLOWEEN -> halloween(grid, from, to, room, badge, free, random);
            case EASTER -> easter(grid, from, to, room, free, random);
        }
        return grid;
    }

    private static void snow(int[][] grid, int from, int to, int room, int free, Random random) {
        double wave = random.nextDouble() * 9;
        for (int x = from; x < to; x++) {
            double end = Math.min(1, Math.min((x - from) / 4.0, (to - 1 - x) / 4.0));
            double high = (1 + AMOUNT * 2.6 + Math.sin(x / 6.0 + wave) * AMOUNT * 1.3 + Math.sin(x / 2.7 + wave * 2) * 0.6) * (0.35 + 0.65 * end);
            int top = ABOVE - Math.clamp(Math.round(high), 0, Math.max(1, room - 1));
            double roll = random.nextDouble();
            int foot = ABOVE + (roll < 0.16 * AMOUNT + 0.06 ? free : roll < 0.4 ? free - 1 : 1);
            for (int y = top; y < foot; y++) {
                grid[y][x] = y == top ? 0xFFFFFFFF : y == foot - 1 ? 0xFFA9C3EA : y >= ABOVE ? 0xFFD3E2F8 : 0xFFEEF5FF;
            }
        }
        // A dark line over it, so that it also stands out before a bright world.
        for (int x = from - 1; x <= to; x++) {
            for (int y = ABOVE - room; y < ABOVE; y++) {
                if (x >= 0 && x < grid[y].length && grid[y][x] == 0 && (snowy(grid, y + 1, x) || snowy(grid, y, x - 1) || snowy(grid, y, x + 1))) {
                    grid[y][x] = OUTLINE;
                }
            }
        }
    }

    private static boolean snowy(int[][] grid, int y, int x) {
        return x >= 0 && x < grid[y].length && grid[y][x] >>> 24 == 0xFF;
    }

    private static void halloween(int[][] grid, int from, int to, int room, boolean badge, int free, Random random) {
        if (!badge) {
            web(grid, 0, 1, free);
        }
        web(grid, grid[0].length - 1, -1, free);
        int left = badge ? from + 2 : 14;
        int span = to - left - 20;
        int many = Math.max(1, Math.round(AMOUNT * (to - from) / 60f));
        if (span < 0) {
            return;
        }
        for (int i = 0; i < many; i++) {
            stand(grid, PUMPKIN, left + Math.round(span * (i + 0.15f + random.nextFloat() * 0.7f) / many), room, free, c -> switch (c) {
                case 'g' -> 0xFF5E8C3A;
                case 'O' -> 0xFFF79A3C;
                case 'y' -> 0xFFFFE27A;
                default -> 0xFFE07A1F;
            });
        }
    }

    /** A web across a corner: along both edges, one thread through the middle and two between them. */
    private static void web(int[][] grid, int corner, int way, int free) {
        for (int k = 0; k < 9; k++) {
            thread(grid, corner, way, k, 0, free, 0xE0E6E8F4);
            thread(grid, corner, way, 0, k, free, 0xE0E6E8F4);
            thread(grid, corner, way, k, k, free, 0xC0E6E8F4);
        }
        for (int ring = 3; ring <= 6; ring += 3) {
            for (int k = 1; k < ring; k++) {
                thread(grid, corner, way, k, ring - k, free, 0xB0CFD2E6);
            }
        }
    }

    /** One pixel of a web, unless text may stand there. */
    private static void thread(int[][] grid, int corner, int way, int across, int down, int free, int argb) {
        int x = corner + way * across;
        if ((down < free || across < FREE_COLUMNS) && x >= 0 && x < grid[0].length) {
            grid[ABOVE + down][x] = argb;
        }
    }

    private static void easter(int[][] grid, int from, int to, int room, int free, Random random) {
        for (int x = from; x < to; x++) {
            int blade = random.nextFloat() < 0.35f + AMOUNT * 0.3f ? Math.min(room, (int) (1 + random.nextFloat() * (1 + AMOUNT * 2.4f))) : 0;
            for (int y = ABOVE - blade; y <= ABOVE; y++) {
                grid[y][x] = y == ABOVE ? 0xFF4D8A30 : y == ABOVE - blade ? 0xFF9AD45F : 0xFF68AB40;
            }
            if (random.nextFloat() < 0.3f) {
                grid[ABOVE + 1][x] = 0xFF3F7327;
            }
        }
        int many = Math.max(1, Math.round(AMOUNT * (to - from) / 42f));
        int span = to - from - 9;
        for (int i = 0; i < many && span > 0; i++) {
            int[] shell = SHELLS[random.nextInt(SHELLS.length)];
            stand(grid, EGG, from + 2 + Math.round(span * (i + 0.2f + random.nextFloat() * 0.5f) / many), room, free, c -> switch (c) {
                case 'k' -> INK;
                case 'w' -> 0xFFFFFFFF;
                case 'b' -> shell[1];
                case 'D' -> shell[2];
                default -> shell[0];
            });
        }
    }

    /** Stands a small picture on the edge; with little room over the card it sinks in as far as the text allows. */
    private static void stand(int[][] grid, String[] rows, int x, int room, int free, java.util.function.IntUnaryOperator color) {
        int sink = Math.max(0, rows.length - room);
        if (sink > free || x < 0 || x + rows[0].length() > grid[0].length) {
            return;
        }
        int top = ABOVE - rows.length + sink;
        for (int y = 0; y < rows.length; y++) {
            for (int i = 0; i < rows[y].length(); i++) {
                if (rows[y].charAt(i) != '.') {
                    grid[top + y][x + i] = color.applyAsInt(rows[y].charAt(i));
                }
            }
        }
    }

    private static DrawList record(int[][] grid) {
        var list = new DrawList();
        for (int y = 0; y < grid.length; y++) {
            int[] row = grid[y];
            for (int x = 0; x < row.length; x++) {
                int start = x;
                while (x + 1 < row.length && row[x + 1] == row[start]) {
                    x++;
                }
                list.fillRect(start, y - ABOVE, x - start + 1, 1, 0, row[start]); // a clear run is left out by the list
            }
        }
        return list;
    }
}
