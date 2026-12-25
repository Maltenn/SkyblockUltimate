package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/** Drawn dungeons of every floor size with every room shape, read back in every state a run goes through. */
class MapFuzzTest {
    private static final int[][] FLOORS = {{22, 22, 18}, {22, 11, 18}, {11, 11, 18}, {5, 16, 16}, {5, 5, 16}};
    /** Squares as column and row: 1x1 to 1x4 both ways, 2x2 and the four L rooms. */
    private static final int[][][] SHAPES = {
            {{0, 0}}, {{0, 0}, {1, 0}}, {{0, 0}, {0, 1}}, {{0, 0}, {1, 0}, {2, 0}}, {{0, 0}, {0, 1}, {0, 2}},
            {{0, 0}, {1, 0}, {2, 0}, {3, 0}}, {{0, 0}, {0, 1}, {0, 2}, {0, 3}}, {{0, 0}, {1, 0}, {0, 1}, {1, 1}},
            {{0, 0}, {1, 0}, {0, 1}}, {{0, 0}, {1, 0}, {1, 1}}, {{0, 0}, {0, 1}, {1, 1}}, {{0, 0}, {-1, 1}, {0, 1}}};

    private record Room(TreeSet<Integer> tiles, Kind kind, State state) {}

    @Test void everyFloorReadsBack() {
        for (int seed = 0; seed < 400; seed++) {
            var random = new Random(seed);
            int[] floor = FLOORS[seed % FLOORS.length];
            var layout = new MapLayout(floor[0], floor[1], floor[2]);
            var map = new MapFixtures(layout);
            var owner = new Room[36];
            var rooms = rooms(random, layout, owner);
            for (var room : rooms) draw(map, room);
            var edges = doors(random, map, owner);
            var entrance = rooms.stream().filter(r -> r.kind == Kind.ENTRANCE).findFirst().orElseThrow();
            map.mark(entrance.tiles.first(), "frame");
            assertEquals(Optional.of(layout), MapLayout.find(map.picture(1), "F" + seed % 8), "seed " + seed);

            var grid = MapDecoder.decode(map.picture(1), layout);
            assertEquals(rooms.size(), grid.rooms().size(), "seed " + seed);
            for (var room : rooms) {
                var read = grid.tiles().get(room.tiles.first());
                assertEquals(room.tiles, new TreeSet<>(read.tiles()), "seed " + seed);
                assertEquals(room.tiles.first(), read.first());
                assertEquals(room.kind, read.kind(), "seed " + seed);
                assertEquals(room.state, read.state(), "seed " + seed + " " + room);
            }
            var found = new HashMap<>(grid.edges());
            found.values().removeIf(edge -> edge == Edge.JOIN);
            assertEquals(edges, found, "seed " + seed);
        }
    }

    private static List<Room> rooms(Random random, MapLayout layout, Room[] owner) {
        var rooms = new ArrayList<Room>();
        for (int tile = 0; tile < 36; tile++) {
            if (owner[tile] != null || tile % 6 >= layout.columns() || tile / 6 >= layout.rows()) continue;
            var kind = rooms.isEmpty() ? Kind.ENTRANCE : Kind.values()[random.nextInt(1, Kind.values().length)];
            var tiles = kind == Kind.NORMAL ? shape(random, tile, layout, owner) : new TreeSet<>(Set.of(tile));
            State state = switch (kind) {
                case ENTRANCE -> State.DISCOVERED;
                case UNOPENED -> State.UNOPENED;
                case BLOOD -> State.values()[random.nextInt(1, 4)];
                default -> State.values()[random.nextInt(1, 5)];
            };
            // Now and then nobody has seen this part of the floor yet.
            if (kind != Kind.ENTRANCE && random.nextInt(8) == 0) continue;
            var room = new Room(tiles, kind, state);
            for (int t : tiles) owner[t] = room;
            rooms.add(room);
        }
        return rooms;
    }

    private static TreeSet<Integer> shape(Random random, int tile, MapLayout layout, Room[] owner) {
        for (int tries = 0; tries < 8; tries++) {
            var tiles = new TreeSet<Integer>();
            for (int[] part : SHAPES[random.nextInt(SHAPES.length)]) {
                int x = tile % 6 + part[0], y = tile / 6 + part[1];
                if (x >= 0 && x < layout.columns() && y < layout.rows() && owner[y * 6 + x] == null) tiles.add(y * 6 + x);
                else tiles.add(-1);
            }
            if (!tiles.contains(-1)) return tiles;
        }
        return new TreeSet<>(Set.of(tile));
    }

    private static void draw(MapFixtures map, Room room) {
        var l = map.layout;
        for (int t : room.tiles) {
            map.tile(t, room.kind.pixel);
            boolean right = t % 6 < 5 && room.tiles.contains(t + 1), down = room.tiles.contains(t + 6);
            if (right) map.fill(l.left(t) + l.size(), l.top(t), 4, l.size(), room.kind.pixel);
            if (down) map.fill(l.left(t), l.top(t) + l.size(), l.size(), 4, room.kind.pixel);
            if (right && down && room.tiles.contains(t + 7)) map.fill(l.left(t) + l.size(), l.top(t) + l.size(), 4, 4, room.kind.pixel);
        }
        int first = room.tiles.first();
        switch (room.state) {
            case UNOPENED -> map.check(first, BLACK);
            case WHITE -> map.check(first, WHITE);
            case GREEN -> map.check(first, GREEN);
            case FAILED -> map.check(first, RED);
            default -> { }
        }
    }

    private static Map<Integer, Edge> doors(Random random, MapFixtures map, Room[] owner) {
        var edges = new HashMap<Integer, Edge>();
        var l = map.layout;
        int middle = l.size() / 2 - 2;
        for (int t = 0; t < 36; t++) {
            for (int down = 0; down < 2; down++) {
                if (down == 0 && t % 6 == 5 || down == 1 && t >= 30 || owner[t] == null || random.nextInt(3) == 0) continue;
                var next = owner[t + (down == 1 ? 6 : 1)];
                if (next == null || next == owner[t]) continue;
                var edge = List.of(Edge.NORMAL, Edge.WITHER, Edge.BLOOD, Edge.FAIRY).get(random.nextInt(4));
                int color = switch (edge) {
                    case WITHER -> BLACK;
                    case BLOOD -> RED;
                    case FAIRY -> 82;
                    default -> next.kind == Kind.BLOOD || next.kind == Kind.FAIRY ? 63 : next.kind.pixel;
                };
                if (down == 1) map.fill(l.left(t) + middle, l.top(t) + l.size(), 5, 4, color);
                else map.fill(l.left(t) + l.size(), l.top(t) + middle, 4, 5, color);
                edges.put(t * 2 + down, edge);
            }
        }
        return edges;
    }
}
