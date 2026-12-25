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

    static MapMarks place(MapPicture p, MapLayout layout, MapDecoder grid, Roster roster) {
        var mates = roster.mates().stream().filter(m -> !m.self() && m.living()).toList();
        var marks = p.markers().stream().filter(m -> !m.type().equals("frame")).toList();
        boolean unsure = marks.size() != mates.size();
        var players = new ArrayList<Player>();
        var spots = new ArrayList<Spot>();
        for (int i = 0; i < marks.size(); i++) {
            var mark = marks.get(i);
            int tile = layout.tile(mark.x(), mark.y());
            if (tile < 0) continue;
            var mate = unsure ? null : mates.get(i);
            String name = unsure ? "" : mate.name();
            var cls = unsure ? null : mate.cls().orElse(null);
            spots.add(new Spot(mark.x(), mark.y(), name, cls));
            var room = grid.tiles().get(tile);
            if (room != null && room.discovered()) players.add(new Player(tile, name, cls));
        }
        return new MapMarks(List.copyOf(players), unsure, List.copyOf(spots));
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
