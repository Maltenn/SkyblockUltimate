package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

final class MirrorBook {
    private final EnumMap<MirrorRoom, List<MirrorPoint>> rooms = new EnumMap<>(MirrorRoom.class);
    private int skipped;

    static MirrorBook parse(String text) {
        var book = new MirrorBook();
        if (text.isBlank()) return book;
        for (String entry : text.split("\\|", -1)) {
            String[] parts = entry.split(":", 2);
            var room = MirrorRoom.of(parts[0]);
            if (room.isEmpty() || parts.length != 2) {
                book.skipped++;
                continue;
            }
            var points = new ArrayList<MirrorPoint>();
            for (String item : parts[1].split(";", -1)) {
                try {
                    if (points.size() < MirrorRun.LIMIT) points.add(MirrorPoint.parse(item));
                    else book.skipped++;
                } catch (IllegalArgumentException invalid) {
                    book.skipped++;
                }
            }
            book.record(room.get(), points);
        }
        return book;
    }

    int skipped() { return skipped; }
    int size(MirrorRoom room) { return rooms.getOrDefault(room, List.of()).size(); }

    String encode() {
        var result = new StringJoiner("|");
        rooms.forEach((room, points) -> result.add(room.id() + ":" + encode(points)));
        return result.toString();
    }

    private static String encode(List<MirrorPoint> points) {
        var encoded = new StringJoiner(";");
        points.forEach(point -> encoded.add(point.encode()));
        return encoded.toString();
    }

    /** The same for the same platforms only, so a time belongs to the way it was run on. */
    String key(MirrorRoom room) {
        return Integer.toHexString(encode(rooms.getOrDefault(room, List.of())).hashCode());
    }

    void put(MirrorRoom room, List<MirrorPoint> points) {
        if (points.size() >= MirrorRun.MIN) record(room, points);
    }

    void record(MirrorRoom room, List<MirrorPoint> points) {
        if (points.size() >= 2)
            rooms.put(room, List.copyOf(points.subList(0, Math.min(points.size(), MirrorRun.LIMIT))));
    }

    MirrorBook merge(MirrorBook bundled) {
        var result = new MirrorBook();
        result.rooms.putAll(bundled.rooms);
        result.rooms.putAll(rooms);
        result.skipped = skipped + bundled.skipped;
        return result;
    }

    Optional<RouteBook.Route> route(MirrorRoom room) {
        return route(room, 0xFF5B8CFF);
    }

    Optional<RouteBook.Route> route(MirrorRoom room, int color) {
        if (!rooms.containsKey(room)) return Optional.empty();
        var stops = new ArrayList<RouteBook.Stop>();
        for (var point : rooms.get(room)) {
            int n = stops.size() + 1;
            stops.add(new RouteBook.Stop(n, new Waypoint(room.label() + " " + n,
                    point.x(), point.y(), point.z(), color)));
        }
        return Optional.of(new RouteBook.Route(room.id(), room.label(), List.copyOf(stops)));
    }
}
