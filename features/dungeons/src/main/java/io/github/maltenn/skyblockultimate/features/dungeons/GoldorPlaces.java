package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Which task of which section stands where. Only gives a name to a task whose own tag we read. */
final class GoldorPlaces {
    /** How far a tag may float from its task. The two closest of a kind are 8.5 blocks apart. */
    private static final double NEAR = 5;

    /** @param number the terminal's usual number in its section, 0 for levers and devices */
    record Place(int section, Kind kind, int number, Vec3 middle) {
        /** The section only where it is not the one being worked on. */
        String name(int current) {
            String name = number == 0 ? kind.label : kind.label + " " + number;
            return current == 0 || current == section ? name : "S" + section + " " + name;
        }
    }

    static final List<Place> ALL = load();

    private GoldorPlaces() {}

    /** Null when nothing of this kind is known there. */
    static Place at(Vec3 tag, Kind kind) {
        Place best = null;
        double least = NEAR;
        for (Place place : ALL) {
            double away = place.kind == kind ? place.middle.distanceTo(tag) : Double.MAX_VALUE;
            if (away > least) continue;
            least = away;
            best = place;
        }
        return best;
    }

    private static List<Place> load() {
        List<Place> all = new ArrayList<>();
        try (var in = GoldorPlaces.class.getResourceAsStream("/data/dungeons/goldor_tasks.csv")) {
            if (in == null) return List.of();
            var rows = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String row; (row = rows.readLine()) != null;) {
                if (row.startsWith("#") || row.startsWith("section,")) continue;
                String[] f = row.split(",", -1);
                all.add(new Place(Integer.parseInt(f[0]), Kind.valueOf(f[1].toUpperCase(Locale.ROOT)),
                        f[2].isEmpty() ? 0 : Integer.parseInt(f[2]), new Vec3(Integer.parseInt(f[3]) + .5,
                                Integer.parseInt(f[4]) + .5, Integer.parseInt(f[5]) + .5)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(all);
    }
}
