package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/** @param spots every teammate on the map, also between two rooms */
record MapMarks(List<Player> players, boolean unsure, List<Spot> spots) {
    record Roster(List<TeamBook.Mate> mates) {}
    record Player(int tile, String name, DungeonClass cls) {}
    /** In pixels of the Magical Map. The name is empty and the class null while nobody knows who it is. */
    record Spot(double x, double y, String name, DungeonClass cls) {}
    static final ValueKey<Roster> ROSTER = ValueKey.of("dungeon.map_roster", Roster.class);

    MapMarks(List<Player> players, boolean unsure) { this(players, unsure, List.of()); }

    /** As far as somebody gets between two readings, and how much farther the next one must be to tell them apart. */
    private static final double STEP = 6, APART = 6;

    static MapMarks place(MapPicture p, MapLayout layout, MapDecoder grid, Roster roster) {
        return place(p, layout, grid, roster, List.of());
    }

    /**
     * The marks stand in the order of the party. While their number does not fit, as after a death, each one is still
     * whoever stood there a moment ago.
     *
     * @param before the spots of the reading before
     */
    static MapMarks place(MapPicture p, MapLayout layout, MapDecoder grid, Roster roster, List<Spot> before) {
        var mates = roster.mates().stream().filter(m -> !m.self() && m.living()).toList();
        var marks = p.markers().stream().filter(m -> !m.type().equals("frame")).toList();
        boolean counted = marks.size() == mates.size(), unsure = false;
        var players = new ArrayList<Player>();
        var spots = new ArrayList<Spot>();
        for (int i = 0; i < marks.size(); i++) {
            var mark = marks.get(i);
            int tile = layout.tile(mark.x(), mark.y());
            if (tile < 0) continue;
            String name = counted ? mates.get(i).name() : last(mark, marks, before);
            if (name.isEmpty()) unsure = true;
            var cls = mates.stream().filter(m -> m.name().equals(name)).findFirst().flatMap(TeamBook.Mate::cls).orElse(null);
            spots.add(new Spot(mark.x(), mark.y(), name, cls));
            var room = grid.tiles().get(tile);
            if (room != null && room.discovered()) players.add(new Player(tile, name, cls));
        }
        return new MapMarks(List.copyOf(players), unsure, List.copyOf(spots));
    }

    /** Who stood here, empty when two could be meant. */
    private static String last(MapMarker mark, List<MapMarker> marks, List<Spot> before) {
        Spot near = null;
        double least = STEP, second = Double.MAX_VALUE;
        for (var spot : before) {
            double far = Math.hypot(spot.x() - mark.x(), spot.y() - mark.y());
            if (far < least) {
                if (near != null) second = least;
                least = far;
                near = spot;
            } else second = Math.min(second, far);
        }
        if (near == null || second < least + APART) return "";
        for (var other : marks) {
            if (other != mark && Math.hypot(near.x() - other.x(), near.y() - other.y()) < least + APART) return "";
        }
        return near.name();
    }

    /** UNVERIFIED Skyblocker Mort snap vs Odin WorldScan, one block apart. Never creates tiles. */
    static int feet(Vec3 feet) {
        int x = (int) Math.floor((feet.x() + 200) / 32), z = (int) Math.floor((feet.z() + 200) / 32);
        return x >= 0 && x < 6 && z >= 0 && z < 6 ? z * 6 + x : -1;
    }

    /**
     * Where the player is, to the block instead of the last reading, once both agree on the room.
     *
     * @param frame the player's own arrow on the map, null without one
     */
    static Spot self(Vec3 feet, MapMarker frame, MapLayout layout) {
        int tile = feet == null ? -1 : feet(feet);
        if (tile >= 0 && (frame == null || near(feet, frame, layout))) {
            return new Spot(layout.x() + (feet.x() + 200) / 32 * layout.pitch(),
                    layout.y() + (feet.z() + 200) / 32 * layout.pitch(), "", null);
        }
        return frame == null ? null : new Spot(frame.x(), frame.y(), "", null);
    }

    private static boolean near(Vec3 feet, MapMarker frame, MapLayout layout) {
        double dx = layout.x() + (feet.x() + 200) / 32 * layout.pitch() - frame.x();
        double dy = layout.y() + (feet.z() + 200) / 32 * layout.pitch() - frame.y();
        return Math.abs(dx) + Math.abs(dy) < layout.size() / 2.0;
    }

    static String arrow(double yaw) {
        return switch (Math.floorMod(Math.round(yaw / 45), 8)) {
            case 0 -> "↓";
            case 1 -> "↙";
            case 2 -> "←";
            case 3 -> "↖";
            case 4 -> "↑";
            case 5 -> "↗";
            case 6 -> "→";
            default -> "↘";
        };
    }
}
