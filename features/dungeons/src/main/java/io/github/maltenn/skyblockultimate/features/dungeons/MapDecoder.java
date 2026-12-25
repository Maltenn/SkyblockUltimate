package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

record MapDecoder(List<MapRoom> rooms, Map<Integer, MapRoom> tiles, Map<Integer, Edge> edges) {
    MapDecoder labelled(MapPuzzleLinks links) {
        var named = new ArrayList<MapRoom>();
        var byTile = new HashMap<Integer, MapRoom>();
        for (var room : rooms) {
            var name = room.kind() == Kind.PUZZLE ? links.name(room.first()) : "";
            var entry = name.isEmpty() ? room : room.label(name);
            named.add(entry);
            for (int tile : entry.tiles()) byTile.put(tile, entry);
        }
        return new MapDecoder(List.copyOf(named), Map.copyOf(byTile), edges);
    }

    // Two outgoing edges per tile, east then south.
    static MapDecoder decode(MapPicture p, MapLayout layout) {
        Kind[] types = new Kind[36];
        var edges = new HashMap<Integer, Edge>();
        for (int i = 0; i < 36; i++) {
            if (!layout.contains(p, i)) continue;
            var type = kind(p.color(layout.left(i), layout.top(i)));
            if (type != null) types[i] = layout.center(p, i) == BLACK ? Kind.UNOPENED : type;
        }
        for (int i = 0; i < 36; i++) {
            if (types[i] == null) continue;
            if (i % 6 < 5) connect(p, layout, types, edges, i, false);
            if (i < 30) connect(p, layout, types, edges, i, true);
        }
        var rooms = new ArrayList<MapRoom>();
        var tiles = new HashMap<Integer, MapRoom>();
        for (int i = 0; i < 36; i++) {
            if (types[i] == null || tiles.containsKey(i)) continue;
            var group = new ArrayList<Integer>();
            group.add(i);
            State state = State.DISCOVERED;
            for (int n = 0; n < group.size(); n++) {
                int t = group.get(n);
                var mark = check(p, layout, t, types[t]);
                if (mark.ordinal() > state.ordinal()) state = mark;
                visit(edges, group, t * 2, t + 1);
                visit(edges, group, t * 2 + 1, t + 6);
                visit(edges, group, t * 2 - 2, t - 1);
                visit(edges, group, t * 2 - 11, t - 6);
            }
            var room = new MapRoom(List.copyOf(group), types[i], types[i] == Kind.UNOPENED ? State.UNOPENED : state, "");
            rooms.add(room);
            for (int t : group) tiles.put(t, room);
        }
        return new MapDecoder(List.copyOf(rooms), Map.copyOf(tiles), Map.copyOf(edges));
    }

    private static void visit(Map<Integer, Edge> edges, List<Integer> group, int edge, int next) {
        if (edges.get(edge) == Edge.JOIN && !group.contains(next)) group.add(next);
    }

    private static void connect(MapPicture p, MapLayout l, Kind[] types, Map<Integer, Edge> edges, int i, boolean down) {
        var next = types[i + (down ? 6 : 1)];
        if (next == null) return;
        int x = l.left(i) + (down ? l.size() / 2 : l.size() + 2);
        int y = l.top(i) + (down ? l.size() + 2 : l.size() / 2);
        int color = p.color(x, y);
        if (color == 0) return;
        int side = p.color(x + (down ? 4 : 0), y + (down ? 0 : 4));
        int key = i * 2 + (down ? 1 : 0);
        if (side == 0) edges.put(key, door(color));
        else if (next == types[i] && next != Kind.UNOPENED && side == next.pixel && color == side)
            edges.put(key, Edge.JOIN);
    }

    private static State check(MapPicture p, MapLayout l, int tile, Kind kind) {
        if (kind == Kind.ENTRANCE || kind == Kind.UNOPENED) return State.DISCOVERED;
        int x = l.left(tile) + l.size() / 2, y = l.top(tile) + l.size() / 2;
        int white = 0, green = 0, red = 0;
        // Opposite arms at y ±2, x ±2, and the centre.
        for (int n = -2; n <= 2; n++) {
            switch (p.color(x + n % 2 * 2, y + n / 2 * 2)) {
                case WHITE -> white++;
                case GREEN -> green++;
                // The room itself is red.
                case RED -> { if (kind != Kind.BLOOD) red++; }
                default -> { }
            }
        }
        if (white > green + red) return State.WHITE;
        if (green > white + red) return State.GREEN;
        return red > green + white ? State.FAILED : State.DISCOVERED;
    }
}
