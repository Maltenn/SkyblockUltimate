package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SafariSpots {
    record Spot(Vec3 position, long seen, long last) {}

    /** Finds this close are the same place. */
    static final double MERGE = 4;
    /** A listed place is where somebody stood, up to five blocks beside him, and his tag is above his head. */
    private static final double BESIDE = 6;

    private final List<Spot> places = new ArrayList<>();

    List<Spot> places() { return List.copyOf(places); }
    long size() { return places.size(); }

    /** Own finds, and the places that come with the mod where there is none. Only own finds are counted and saved. */
    List<Vec3> toSearch() {
        var search = new ArrayList<Vec3>();
        for (var spot : places) search.add(spot.position);
        for (var place : HuntPlaces.without(HuntPlaces.of("hideyho"), List.copyOf(search), BESIDE)) {
            search.add(place.add(.5, 0, .5));
        }
        return search;
    }

    void learn(Vec3 position, long now) {
        var previous = places.stream().filter(s -> s.position.distanceTo(position) <= MERGE)
                .min(Comparator.comparingDouble(s -> s.position.distanceTo(position)));
        previous.ifPresent(places::remove);
        places.add(new Spot(position, previous.map(s -> s.seen + 1).orElse(1L), now));
        if (places.size() > 40) places.removeFirst();
    }

    String encode() {
        var data = new StringJoiner(";");
        for (var spot : places) {
            var p = spot.position;
            data.add(p.x() + "," + p.y() + "," + p.z() + "," + spot.seen + "," + spot.last);
        }
        return data.toString();
    }

    void decode(String data) {
        places.clear();
        if (data == null) return;
        var entries = new StringTokenizer(data, ";");
        while (entries.hasMoreTokens() && places.size() < 40) {
            var fields = new StringTokenizer(entries.nextToken(), ",");
            if (fields.countTokens() != 5) continue;
            try {
                double x = Double.parseDouble(fields.nextToken());
                double y = Double.parseDouble(fields.nextToken());
                double z = Double.parseDouble(fields.nextToken());
                long seen = Long.parseLong(fields.nextToken());
                long last = Long.parseLong(fields.nextToken());
                if (Double.isFinite(x + y + z) && seen > 0 && last >= 0) {
                    places.add(new Spot(new Vec3(x, y, z), seen, last));
                }
            } catch (NumberFormatException ignored) {
                // A damaged entry does not invalidate other finds.
            }
        }
    }
}
