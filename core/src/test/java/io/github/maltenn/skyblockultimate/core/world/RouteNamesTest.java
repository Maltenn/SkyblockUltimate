package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class RouteNamesTest {
    @Test
    void documentedNamesAndGaps() {
        var saved = Stream.of("gem#2", "gem 1", "Gem: 3", "gem 0", "12", "2", "mine 4", "gem:2", "gem 1000",
                "blue rock 21", "Blue   rock#5").map(n -> new Waypoint(n, 1, 2, 3, -1)).toList();
        var groups = RouteNames.groupsOf(saved, "hub");
        assertEquals(4, groups.size());
        assertEquals("Route", groups.getFirst().name());
        assertEquals(List.of("2", "12"), groups.getFirst().points().stream().map(Point::name).toList());
        assertEquals(groups.getFirst(), RouteNames.groupsOf(saved, "hub", Optional.of("route")).getFirst());
        assertEquals(List.of("Blue   rock#5", "blue rock 21"), RouteNames.groupsOf(saved, "hub", Optional.of("BLUE  rock"))
                .getFirst().points().stream().map(Point::name).toList());
        assertEquals(List.of("gem 1", "gem#2", "Gem: 3"), groups.get(2).points().stream().map(Point::name).toList());
        assertFalse(groups.getLast().ordered());
        assertEquals(List.of("gem 0", "mine 4", "gem:2", "gem 1000"),
                groups.getLast().points().stream().map(Point::name).toList());
        assertTrue(RouteNames.groupsOf(saved, "hub", Optional.of("mine")).isEmpty());
    }
}
