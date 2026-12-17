package io.github.maltenn.skyblockultimate.core.world;

import java.util.List;
import java.util.Optional;

/** Decoded clipboard data, before choosing a destination or resolving name collisions. */
public final class WaypointSet {
    private WaypointSet() {}

    static String cut(String name, int limit) {
        if (name.length() <= limit) return name;
        int end = Character.isHighSurrogate(name.charAt(limit - 1)) ? limit - 1 : limit;
        return name.substring(0, end).stripTrailing();
    }

    public record Group(String name, Optional<String> island, boolean ordered, List<Point> points) {
        public Group {
            points = List.copyOf(points);
        }
    }

    public record Point(String name, int x, int y, int z, int argb) {}
}
