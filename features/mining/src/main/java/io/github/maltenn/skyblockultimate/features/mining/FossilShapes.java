package io.github.maltenn.skyblockultimate.features.mining;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Every way a fossil can lie in the excavator. The shapes are data from Skyblocker (LGPL-3.0-or-later), named in
 * fossil_shapes.csv. A board is a long: bit {@code row * 9 + column}, the menu's own slot number.
 */
final class FossilShapes {
    static final int COLUMNS = 9, ROWS = 6, TILES = COLUMNS * ROWS;
    static final int MOST_CHARGES = 18;

    /**
     * @param places each way it can lie, as a board
     * @param on per tile, which places cover it, as bits over {@code places}
     */
    record Fossil(String name, int tiles, long[] places, long[] on) {
        /** Each fossil is assumed equally likely, and so is each way it can lie. Nothing measured says otherwise. */
        double weight() { return 1.0 / places.length; }
    }

    static final List<Fossil> ALL = parse(rows("fossil_shapes.csv"));
    /** Digs before the first fossil tile, by charges at the start. */
    static final Map<Integer, int[]> OPENINGS = openings(rows("fossil_openings.csv"));

    private FossilShapes() {}

    private static List<String> rows(String file) {
        try (var input = FossilShapes.class.getResourceAsStream("/data/mining/" + file)) {
            if (input == null) throw new IllegalStateException("Missing " + file);
            return new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8)).lines()
                    .filter(s -> !s.isBlank() && !s.startsWith("# ")).toList();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<Fossil> parse(List<String> rows) {
        var names = new HashSet<String>();
        var result = new ArrayList<Fossil>();
        for (String row : rows.subList(1, rows.size())) {
            String[] f = row.split(";", -1);
            if (f.length != 4 || !names.add(f[0])) throw new IllegalArgumentException("Invalid fossil row " + row);
            boolean[][] shape = shape(f[2]);
            int tiles = Integer.parseInt(f[1]);
            var places = new HashSet<Long>();
            var ordered = new ArrayList<Long>();
            for (String turn : f[3].split(" ")) {
                for (long place : slide(turn(shape, turn))) {
                    if (Long.bitCount(place) != tiles) throw new IllegalArgumentException("Tile count of " + f[0]);
                    if (places.add(place)) ordered.add(place);
                }
            }
            if (ordered.isEmpty() || ordered.size() > 64) throw new IllegalArgumentException("Places of " + f[0]);
            long[] all = ordered.stream().mapToLong(p -> p).toArray();
            var on = new long[TILES];
            for (int i = 0; i < all.length; i++) {
                for (long left = all[i]; left != 0; left &= left - 1) on[Long.numberOfTrailingZeros(left)] |= 1L << i;
            }
            result.add(new Fossil(f[0], tiles, all, on));
        }
        return List.copyOf(result);
    }

    private static Map<Integer, int[]> openings(List<String> rows) {
        var result = new HashMap<Integer, int[]>();
        for (String row : rows.subList(1, rows.size())) {
            String[] f = row.split(";");
            int[] tiles = java.util.Arrays.stream(f[1].split(" ")).mapToInt(Integer::parseInt).toArray();
            if (java.util.Arrays.stream(tiles).distinct().filter(t -> t >= 0 && t < TILES).count() != tiles.length) {
                throw new IllegalArgumentException("Invalid opening " + row);
            }
            result.put(Integer.parseInt(f[0]), tiles);
        }
        return Map.copyOf(result);
    }

    static boolean[][] shape(String text) {
        String[] lines = text.split("/");
        var shape = new boolean[lines.length][lines[0].length()];
        for (int y = 0; y < lines.length; y++) {
            if (lines[y].length() != lines[0].length()) throw new IllegalArgumentException("Uneven shape " + text);
            for (int x = 0; x < lines[y].length(); x++) shape[y][x] = lines[y].charAt(x) == '#';
        }
        return shape;
    }

    /** {@code R90} turns clockwise, {@code F-R90} flips top to bottom first. */
    static boolean[][] turn(boolean[][] shape, String turn) {
        boolean flip = turn.startsWith("F-");
        int degrees = Integer.parseInt(turn.substring(flip ? 3 : 1));
        if (degrees % 90 != 0) throw new IllegalArgumentException("Turn " + turn);
        boolean[][] now = shape;
        if (flip) {
            now = new boolean[shape.length][];
            for (int y = 0; y < shape.length; y++) now[y] = shape[shape.length - 1 - y];
        }
        for (int i = 0; i < degrees / 90; i++) {
            var next = new boolean[now[0].length][now.length];
            for (int y = 0; y < now.length; y++) {
                for (int x = 0; x < now[0].length; x++) next[x][now.length - 1 - y] = now[y][x];
            }
            now = next;
        }
        return now;
    }

    private static List<Long> slide(boolean[][] shape) {
        var result = new ArrayList<Long>();
        for (int top = 0; top + shape.length <= ROWS; top++) {
            for (int left = 0; left + shape[0].length <= COLUMNS; left++) {
                long board = 0;
                for (int y = 0; y < shape.length; y++) {
                    for (int x = 0; x < shape[0].length; x++) {
                        if (shape[y][x]) board |= 1L << (top + y) * COLUMNS + left + x;
                    }
                }
                result.add(board);
            }
        }
        return result;
    }
}
