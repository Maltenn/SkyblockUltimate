package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Where secrets are from the first visit on. A place the player found is more exact, so it takes the place of ours. */
final class RoomSecrets {
    /** @param y as in the world, the same in every run */
    record Place(String kind, int x, int y, int z) {}

    static final Map<String, List<Place>> ROOMS = load();

    private static Map<String, List<Place>> load() {
        var result = new HashMap<String, List<Place>>();
        var stream = RoomSecrets.class.getResourceAsStream("/data/dungeons/secrets.csv");
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.startsWith("room,")) continue;
                var f = line.split(",");
                result.computeIfAbsent(f[0], _ -> new ArrayList<>())
                        .add(new Place(f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4])));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        result.replaceAll((_, places) -> List.copyOf(places));
        return Map.copyOf(result);
    }

    /** Those of a room that the player has not found, as marks that are never saved. */
    static List<RoomMark> open(String room, RoomFrame frame, List<RoomMark> found) {
        var out = new ArrayList<RoomMark>();
        for (var place : ROOMS.getOrDefault(room, List.of())) {
            int y = place.y - frame.top();
            if (!RoomMark.inBounds(place.x, y, place.z)) continue;
            out.add(new RoomMark(room, place.kind, place.x, y, place.z, "", 2, "learned"));
        }
        // One find stands for one place: two chests may be side by side.
        for (var m : found) {
            if (m.known()) out.remove(taken(out, m.kind(), m.position(), Set.of()));
        }
        return out;
    }

    /** Chests of a room that are secrets of their own, in the world. */
    static Set<Vec3> chests(String room, RoomFrame frame) {
        return ROOMS.getOrDefault(room, List.of()).stream().filter(p -> p.kind.equals("chest"))
                .map(p -> frame.toWorld(new Vec3(p.x, p.y - frame.top(), p.z))).collect(Collectors.toUnmodifiableSet());
    }

    /** Looser than for finds: the list may be a block off. */
    static boolean same(RoomMark mark, String kind, Vec3 local) {
        return mark.kind().equals(kind) && mark.position().distanceTo(local) <= Math.max(2, RoomMarkBook.reach(kind));
    }

    /** The one taken with a find, null for none. */
    static RoomMark taken(List<RoomMark> places, String kind, Vec3 local, Set<RoomMark.Spot> taken) {
        RoomMark best = null;
        for (var place : places) {
            if (taken.contains(place.spot()) || !same(place, kind, local)) continue;
            if (best == null || place.position().distanceTo(local) < best.position().distanceTo(local)) best = place;
        }
        return best;
    }

    /**
     * A short round over these places from where the player is: always the nearest one next, then improved by turning
     * stretches around and by moving single places. Straight distances, because the walls are not known.
     */
    static List<RoomMark> round(List<RoomMark> places, Vec3 from) {
        var left = new ArrayList<>(places);
        var order = new ArrayList<RoomMark>();
        for (Vec3 at = from; !left.isEmpty(); at = order.getLast().position()) {
            Vec3 here = at;
            var next = left.stream().min(Comparator.comparingDouble(m -> m.position().distanceTo(here))).orElseThrow();
            left.remove(next);
            order.add(next);
        }
        double best = length(order, from);
        for (boolean better = true; better;) {
            better = false;
            for (int i = 0; i < order.size(); i++) {
                for (int j = 0; j < order.size(); j++) {
                    if (i == j) continue;
                    var turned = new ArrayList<>(order);
                    if (i < j) Collections.reverse(turned.subList(i, j + 1));
                    var moved = new ArrayList<>(order);
                    moved.add(j, moved.remove(i));
                    for (var other : List.of(turned, moved)) {
                        double length = length(other, from);
                        if (length >= best - .01) continue;
                        best = length;
                        order = other;
                        better = true;
                    }
                }
            }
        }
        return order;
    }

    private static double length(List<RoomMark> order, Vec3 from) {
        double length = 0;
        for (var mark : order) {
            length += from.distanceTo(mark.position());
            from = mark.position();
        }
        return length;
    }
}
