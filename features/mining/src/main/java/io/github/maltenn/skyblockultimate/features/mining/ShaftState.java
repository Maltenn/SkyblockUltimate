package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.ShaftCorpses.Saved;
import io.github.maltenn.skyblockultimate.features.mining.ShaftCorpses.Spot;
import io.github.maltenn.skyblockultimate.features.mining.ShaftEntrance.Exit;
import io.github.maltenn.skyblockultimate.features.mining.ShaftEntrance.Facing;
import io.github.maltenn.skyblockultimate.features.mining.ShaftEntrance.Ladder;
import java.util.*;

record ShaftState(String server, Exit exit, Ladder ladder, List<Saved> corpses, boolean complete) {
    ShaftState {
        corpses = List.copyOf(corpses.subList(0, Math.min(corpses.size(), ShaftCorpses.LIMIT)));
    }

    String encode() {
        var rows = new StringJoiner("|");
        for (var row : corpses) {
            rows.add(row.spot().type() + "@" + xyz(row.spot().feet()) + "," + row.seen() + "," + row.looted());
        }
        return "server=" + server + ";exit=" + (exit == null ? "" : xyz(exit.position()) + "," + exit.facing())
                + ";ladder=" + (ladder == null ? "" : xyz(ladder.position()) + "," + ladder.confirmed())
                + ";corpses=" + rows + ";complete=" + complete;
    }

    static Optional<ShaftState> restore(String text, String server) {
        if (server.isBlank() || text == null || text.length() > 4096) return Optional.empty();
        try {
            String[] fields = text.split(";", -1);
            if (fields.length != 5 || !fields[0].equals("server=" + server)) return Optional.empty();
            String[] e = field(fields[1], "exit").split(",");
            String[] l = field(fields[2], "ladder").split(",");
            Exit exit = e[0].isEmpty() ? null : new Exit(point(e, 4), Facing.valueOf(e[3]));
            Ladder ladder = l[0].isEmpty() ? null : new Ladder(point(l, 4), flag(l[3]));
            if ((exit == null) != (ladder == null)) return Optional.empty();
            List<Saved> rows = new ArrayList<>();
            String corpses = field(fields[3], "corpses");
            if (!corpses.isEmpty()) {
                for (String token : corpses.split("\\|", -1)) {
                    String[] parts = token.split("@", 2);
                    var type = CorpseType.of(parts[0]).orElseThrow();
                    String[] data = parts[1].split(",", -1);
                    var spot = new Spot(type, point(data, 5));
                    boolean seen = flag(data[3]), looted = flag(data[4]);
                    if (looted && !seen) return Optional.empty();
                    rows.add(new Saved(spot, seen, looted));
                }
            }
            return Optional.of(new ShaftState(server, exit, ladder, rows, flag(field(fields[4], "complete"))));
        } catch (IllegalArgumentException | IndexOutOfBoundsException | NoSuchElementException invalid) {
            return Optional.empty();
        }
    }

    private static String field(String token, String name) {
        if (!token.startsWith(name + "=")) throw new IllegalArgumentException();
        return token.substring(name.length() + 1);
    }

    private static boolean flag(String value) {
        return switch (value) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }

    private static String xyz(Vec3 p) {
        return p.x() + "," + p.y() + "," + p.z();
    }

    private static Vec3 point(String[] fields, int size) {
        if (fields.length != size) throw new IllegalArgumentException();
        var p = new Vec3(Double.parseDouble(fields[0]), Double.parseDouble(fields[1]), Double.parseDouble(fields[2]));
        if (!Double.isFinite(p.x()) || !Double.isFinite(p.y()) || !Double.isFinite(p.z())) {
            throw new IllegalArgumentException();
        }
        return p;
    }
}
