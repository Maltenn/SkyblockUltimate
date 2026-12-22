package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

record MapMarks(List<Player> players, boolean unsure) {
    record Roster(List<TeamBook.Mate> mates) {}
    record Player(int tile, String name, DungeonClass cls) {}
    static final ValueKey<Roster> ROSTER = ValueKey.of("dungeon.map_roster", Roster.class);

    static MapMarks place(MapPicture p, MapLayout layout, MapDecoder grid, Roster roster) {
        var mates = roster.mates().stream().filter(m -> !m.self() && m.living()).toList();
        var marks = p.markers().stream().filter(m -> !m.type().equals("frame")).toList();
        boolean unsure = marks.size() != mates.size();
        var players = new ArrayList<Player>();
        for (int i = 0; i < marks.size(); i++) {
            var mark = marks.get(i);
            int tile = layout.tile(mark.x(), mark.y());
            var room = grid.tiles().get(tile);
            if (room == null || !room.discovered()) continue;
            var mate = unsure ? null : mates.get(i);
            players.add(new Player(tile, unsure ? "" : mate.name(), unsure ? null : mate.cls().orElse(null)));
        }
        return new MapMarks(List.copyOf(players), unsure);
    }

    /** UNVERIFIED Skyblocker Mort snap vs Odin WorldScan, one block apart. Never creates tiles. */
    static int feet(Vec3 feet) {
        int x = (int) Math.floor((feet.x() + 200) / 32), z = (int) Math.floor((feet.z() + 200) / 32);
        return x >= 0 && x < 6 && z >= 0 && z < 6 ? z * 6 + x : -1;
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
