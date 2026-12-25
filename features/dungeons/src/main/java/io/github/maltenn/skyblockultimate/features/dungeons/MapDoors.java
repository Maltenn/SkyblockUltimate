package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Locked doors drawn on the held Magical Map, placed on the 32 block room grid. They count only while the player's own
 * arrow on the map stands in the same room as the player, and only until the block scan has looked at the place.
 */
final class MapDoors {
    /** Where Skyblocker's DungeonManager and Odin's DoorHighlight draw every door. UNVERIFIED. */
    private static final int FLOOR = 69, HEIGHT = 4, SIDE = 3;
    /** Blocks from a room's edge where the arrow, a moment old, can still be in the room before. */
    private static final int EDGE = 4;

    private MapPicture picture;
    private String level = "";
    private MapLayout layout;
    private List<Door> doors = List.of();
    private List<Door> opened = List.of();
    private final Set<Door> gone = new HashSet<>();
    private boolean agrees;

    void update(MapPicture next, String floor, Vec3 feet) {
        if (next == null) {
            picture = null;
            layout = null;
            doors = opened = List.of();
            agrees = false;
            return;
        }
        if (next.equals(picture) && floor.equals(level)) return;
        if (picture != null && picture.mapId() != next.mapId()) {
            gone.clear();
            agrees = false;
            layout = null;
        }
        if (!floor.equals(level)) layout = null;
        picture = next;
        level = floor;
        // No layout while the arrow is between two squares, in a doorway or inside a big room. One map keeps its grid.
        layout = MapLayout.find(next, floor).orElse(layout);
        if (layout == null || !MapLayout.showsRooms(next)) {
            doors = opened = List.of();
            return;
        }
        var grid = MapDecoder.decode(next, layout);
        doors = read(grid);
        opened = opened(grid);
        gone.retainAll(doors);
        int here = MapMarks.feet(feet);
        if (here < 0 || !inner(feet.x()) || !inner(feet.z())) return;
        for (var mark : next.markers()) {
            if (mark.type().equals("frame")) agrees = layout.tile(mark.x(), mark.y()) == here;
        }
    }

    private static boolean inner(double at) {
        double in = (at + 200) % 32;
        return in >= EDGE && in <= 31 - EDGE;
    }

    static List<Door> read(MapDecoder grid) {
        var found = new ArrayList<Door>();
        grid.edges().forEach((edge, type) -> {
            Kind kind = switch (type) {
                case WITHER -> Kind.WITHER;
                case BLOOD -> Kind.BLOOD;
                default -> null;
            };
            if (kind != null && !passed(grid, edge)) found.add(door(kind, edge));
        });
        return List.copyOf(found);
    }

    /** Doors the map shows without a lock. Their kind says nothing. */
    private static List<Door> opened(MapDecoder grid) {
        var found = new ArrayList<Door>();
        grid.edges().forEach((edge, type) -> {
            if (type != MapColors.Edge.JOIN && passed(grid, edge)) found.add(door(Kind.WITHER, edge));
        });
        return found;
    }

    /**
     * Somebody has been on both sides of a Wither door, so it is open whatever colour the map still has there. Not said
     * of Blood, which may be red on the map before anyone went in. UNVERIFIED.
     */
    private static boolean passed(MapDecoder grid, int edge) {
        if (grid.edges().get(edge) == MapColors.Edge.BLOOD) return false;
        var a = grid.tiles().get(edge / 2);
        var b = grid.tiles().get(edge / 2 + (edge % 2 == 1 ? 6 : 1));
        return a != null && b != null && a.discovered() && b.discovered();
    }

    private static Door door(Kind kind, int edge) {
        boolean down = edge % 2 == 1;
        Vec3 room = RoomGrid.centre(edge / 2, FLOOR);
        Vec3 min = room.add(down ? -1 : 15, 0, down ? 15 : -1);
        return new Door(kind, new Box(min, min.add(SIDE, HEIGHT, SIDE)));
    }

    /** Scanned doors without those that teammates opened while the player was away from them. */
    List<Door> locked(List<Door> known) {
        if (!agrees || opened.isEmpty() || known.isEmpty()) return known;
        return known.stream().filter(seen -> opened.stream().noneMatch(door -> same(new Door(seen.kind(), door.box()), seen))).toList();
    }

    /** The blocks win: a place in reach without any door block has no door, whatever the map still shows. */
    void scanned(List<BlockSeen> blocks, Vec3 feet) {
        for (Door door : doors) {
            if (!DoorBook.covered(door, feet)) continue;
            if (blocks.stream().anyMatch(block -> within(door, block))) gone.remove(door);
            else gone.add(door);
        }
    }

    private static boolean within(Door door, BlockSeen block) {
        if (block.holder() != BlockSeen.Holder.PLACED
                || !block.block().equals(door.kind() == Kind.BLOOD ? DoorScan.RED : DoorScan.COAL)) return false;
        Vec3 p = block.position(), min = door.box().min(), max = door.box().max();
        return p.x() >= min.x() && p.x() < max.x() && p.y() >= min.y() && p.y() < max.y()
                && p.z() >= min.z() && p.z() < max.z();
    }

    /** Doors the map shows and the scan has not found. */
    List<Door> beyond(List<Door> known) {
        if (!agrees || doors.isEmpty()) return List.of();
        return doors.stream().filter(door -> !gone.contains(door) && known.stream().noneMatch(seen -> same(door, seen))).toList();
    }

    /** By place alone, since the height of a door from the map is a guess. */
    private static boolean same(Door door, Door seen) {
        Vec3 a = door.box().min(), b = seen.box().min();
        return door.overlaps(new Door(seen.kind(), new Box(new Vec3(b.x(), a.y(), b.z()),
                new Vec3(seen.box().max().x(), a.y() + HEIGHT, seen.box().max().z()))));
    }
}
