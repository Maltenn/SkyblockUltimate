package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import org.junit.jupiter.api.Test;

class RouteBookTest {
    private static Waypoint point(String name) {
        return new Waypoint(name, 0, 70, 0, -1);
    }

    @Test
    void reservedRoutes() {
        var race = RouteBook.from(List.of(point("Race Precursor Ruins 1"), point("Race Precursor Ruins 2")));
        assertEquals("race precursor ruins", race.getFirst().key());
        assertTrue(RouteBook.reserved(race.getFirst().key()));
        assertTrue(RouteBook.reserved("deep caverns descent"));
        assertFalse(RouteBook.reserved("raceway"));
    }

    @Test
    void groupsByFoldedKeyAndKeepsTypedName() {
        var book = RouteBook.from(List.of(point("gem 1"), point("gem#2"), point("Gem: 3"),
                point("2"), point("1"), point("mithril 1")));
        assertEquals(List.of("", "gem"), book.stream().map(RouteBook.Route::key).toList());
        assertEquals("Route", RouteBook.find(book, "").orElseThrow().name());
        assertEquals(book.getFirst(), RouteBook.find(book, "route").orElseThrow());
        assertEquals("gem", RouteBook.find(book, "GEM").orElseThrow().name());
        assertEquals(java.util.Set.of("gem 1", "gem#2", "gem: 3", "1", "2"), RouteBook.stopNames(book));
    }

    @Test
    void requiresSeparatedPositiveNumbersAndDistinctStops() {
        for (String name : List.of("Spot", "gem", "gem 1000", "gem 0", "gem42"))
            assertFalse(RouteBook.parse(name).isPresent());
        assertTrue(RouteBook.from(List.of(point("gem 1"), point("gem#1"))).isEmpty());
    }

    @Test
    void sortsGapsAndKeepsFirstDuplicate() {
        var book = RouteBook.from(List.of(point("Red  Gem 10"), point("red gem 1"),
                point("red gem#1"), point("RED GEM:2")));
        var stops = RouteBook.find(book, "Red Gem").orElseThrow().stops();
        assertEquals(List.of(1, 2, 10), stops.stream().map(RouteBook.Stop::number).toList());
        assertEquals("red gem 1", stops.getFirst().waypoint().name());
    }
}
