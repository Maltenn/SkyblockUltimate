package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class SafariSearchTest {
    @Test void excludeAndCheckOnlyEmptyPlaces() {
        var spots = new SafariSpots();
        var origin = new Vec3(0, 0, 0);
        spots.learn(origin, 0);
        spots.learn(origin.add(30, 0, 0), 1);
        spots.learn(origin.add(12, 0, 0), 2);
        var search = new SafariSearch(500, spots, origin.add(4, 0, 0));
        assertEquals(22, search.left());
        assertEquals(origin.add(12, 0, 0), search.visit(origin, List.of()).getFirst());
        var here = origin.add(6, 0, 0);
        var tag = new SafariSight.Tag(1, "Hideyho", false, origin.add(22, 0, 0));
        assertEquals(22, search.visit(here, List.of(tag)).size());
        assertEquals(21, search.visit(here, List.of()).size());
        for (String reason : List.of("found", "shared", "left", "timeout")) {
            assertEquals(new SafariSearch.Result(5, 1, reason), search.finish(5500, reason));
        }
    }

    @Test void anOwnFindStandsForThePlaceBesideIt() {
        var spots = new SafariSpots();
        var place = HuntPlaces.of("hideyho").getFirst();
        var find = place.add(3, 2, 1);
        spots.learn(find, 0);
        assertTrue(spots.toSearch().contains(find));
        assertEquals(20, spots.toSearch().size());
        assertEquals(19, new SafariSearch(0, spots, find).left());
        assertEquals(1, spots.size());
        assertEquals(1, spots.encode().split(";").length);
    }

    @Test void theRoundIsShorterThanAlwaysTheNearest() {
        var spots = new SafariSpots();
        for (var from : List.of(new Vec3(0, 70, -20), new Vec3(30, 70, -20), new Vec3(-25, 70, -85), new Vec3(0, 70, -65))) {
            double nearest = 0;
            var open = new ArrayList<>(spots.toSearch());
            for (Vec3 at = from; !open.isEmpty(); ) {
                Vec3 here = at, next = Collections.min(open, Comparator.comparingDouble(here::distanceTo));
                nearest += SafariSearch.cost(at, next);
                open.remove(next);
                at = next;
            }
            var search = new SafariSearch(0, spots, null);
            var round = search.visit(from, List.of());
            double length = 0;
            Vec3 at = from;
            for (var next : round) {
                length += SafariSearch.cost(at, next);
                at = next;
            }
            assertTrue(length <= nearest, from + ": " + length + " against " + nearest);
        }
    }

    @Test void theOrderStaysUntilThePlayerGoesElsewhere() {
        var search = new SafariSearch(0, new SafariSpots(), null);
        var from = new Vec3(0, 70, -20);
        var round = search.visit(from, List.of());
        assertEquals(round.subList(1, 20), search.visit(round.getFirst(), List.of()));
        assertEquals(round.subList(2, 20), search.visit(round.get(1), List.of()));
        // The far end of the round, out of turn.
        var last = search.visit(round.getLast(), List.of());
        assertEquals(last.stream().min(Comparator.comparingDouble(round.getLast()::distanceTo)).orElseThrow(), last.getFirst());
        var away = last.getFirst().add(0, 100, 0);
        search.visit(last.getFirst().add(0, 7, 0), List.of());
        var again = search.visit(away, List.of());
        assertEquals(again.stream().min(Comparator.comparingDouble(away::distanceTo)).orElseThrow(), again.getFirst());
    }
}
