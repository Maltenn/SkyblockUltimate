package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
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

    /**
     * @param mark how it is drawn, or null when the text does not say
     * @param shown false for a place that was switched off where it comes from
     */
    public record Point(String name, int x, int y, int z, int argb, Waypoint.Mark mark, boolean shown) {
        public Point(String name, int x, int y, int z, int argb) {
            this(name, x, y, z, argb, null, true);
        }
    }
}
