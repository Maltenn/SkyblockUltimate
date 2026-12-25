package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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
        // One find is one secret: a second lever next to it stays.
        for (var m : found) if (m.known()) out.remove(taken(out, m.kind(), m.position(), Set.of()));
        return out;
    }

    /** Chests of a room that are secrets of their own, in the world. */
    static Set<Vec3> chests(String room, RoomFrame frame) {
        return ROOMS.getOrDefault(room, List.of()).stream().filter(p -> p.kind.equals("chest"))
                .map(p -> frame.toWorld(new Vec3(p.x, p.y - frame.top(), p.z))).collect(Collectors.toUnmodifiableSet());
    }

    /** A key is a head too, and would pass for Wither Essence. */
    static boolean isKey(String room, RoomFrame frame, String kind, Vec3 local) {
        return kind.equals("essence") && open(room, frame, List.of()).stream()
                .anyMatch(m -> m.kind().equals(RoomMark.KEY) && m.position().distanceTo(local) <= 2);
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
}
