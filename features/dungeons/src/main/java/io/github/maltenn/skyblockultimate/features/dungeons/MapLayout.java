package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** OBSERVED Skyblocker DungeonMapUtils and Odin DungeonScan / MapScan. */
record MapLayout(int x, int y, int size) {
    static final int SIDE = 6;
    int pitch() { return size + 4; }
    /** The grid sits in the middle of the map: 4x4 on the Entrance up to 6x6 on F5 and above. */
    int columns() { return Math.clamp((132 - 2 * x) / pitch(), 1, SIDE); }
    int rows() { return Math.clamp((132 - 2 * y) / pitch(), 1, SIDE); }
    int left(int tile) { return x + tile % SIDE * pitch(); }
    int top(int tile) { return y + tile / SIDE * pitch(); }

    int tile(double px, double py) {
        int col = (int) Math.floor((px - x + 2) / pitch());
        int row = (int) Math.floor((py - y + 2) / pitch());
        return col < 0 || row < 0 || col >= SIDE || row >= SIDE ? -1 : row * SIDE + col;
    }

    static int pixel(MapPicture p, int x, int y) {
        return x >= 0 && y >= 0 && x < 128 && y < 128 ? p.color(x, y) : 0;
    }

    /** The score after the run is drawn on the same map, over its whole surface (OBSERVED Odin MapScan). */
    static boolean showsRooms(MapPicture p) { return p.color(0, 0) == 0; }

    static Optional<MapLayout> find(MapPicture p, String floor) {
        if (!showsRooms(p)) return Optional.empty();
        var layout = entrance(p);
        if (layout == null) layout = guess(floor);
        if (layout == null) return Optional.empty();
        for (var mark : p.markers()) {
            if (!mark.type().equals("frame")) continue;
            int tile = layout.tile(mark.x(), mark.y());
            if (tile < 0 || !layout.contains(p, tile)) return Optional.empty();
            double dx = mark.x() - layout.left(tile), dy = mark.y() - layout.top(tile);
            if (dx < 0 || dy < 0 || dx >= layout.size || dy >= layout.size) return Optional.empty();
            var kind = kind(p.color(layout.left(tile), layout.top(tile)));
            if (kind == null || kind == Kind.UNOPENED || layout.center(p, tile) == BLACK) return Optional.empty();
        }
        return Optional.of(layout);
    }

    boolean contains(MapPicture p, int tile) {
        int right = left(tile) + size - 1, bottom = top(tile) + size - 1;
        return right < 128 && bottom < 128 && p.color(left(tile), top(tile)) != 0
                && p.color(right, bottom) == p.color(left(tile), top(tile));
    }

    int center(MapPicture p, int tile) {
        return p.color(left(tile) + size / 2, top(tile) + size / 2);
    }

    private static MapLayout entrance(MapPicture p) {
        // A 16 px square always intersects this lattice. Validate its corners to reject green ticks.
        for (int j = 8; j < 128; j += 16) {
            for (int i = 8; i < 128; i += 16) {
                if (p.color(i, j) != GREEN) continue;
                int left = i, top = j;
                while (pixel(p, left - 1, j) == GREEN) left--;
                while (pixel(p, i, top - 1) == GREEN) top--;
                int end = left;
                while (pixel(p, end, top) == GREEN) end++;
                int size = end - left;
                if ((size == 16 || size == 18) && pixel(p, left, top + size - 1) == GREEN
                        && pixel(p, end - 1, top + size - 1) == GREEN) {
                    return new MapLayout(first(left, size + 4), first(top, size + 4), size);
                }
            }
        }
        return null;
    }

    /** No floor starts at the very edge: the Entrance and F1 leave one full tile free, as in {@link #guess}. */
    private static int first(int edge, int pitch) {
        int rest = edge % pitch;
        return rest == 0 ? pitch : rest;
    }

    /** UNVERIFIED Odin DungeonScan.initClient, only when the entrance is missing. */
    private static MapLayout guess(String floor) {
        if (floor.isEmpty()) return null;
        int f = floor.equals("E") || floor.equals("Entrance") ? 0 : Character.digit(floor.charAt(floor.length() - 1), 10);
        if (f < 0 || f > 7) return null;
        return new MapLayout(f <= 1 ? 22 : f <= 3 ? 11 : 5, f == 0 ? 22 : f <= 3 ? 11 : f == 4 ? 16 : 5,
                f <= 3 ? 18 : 16);
    }
}
