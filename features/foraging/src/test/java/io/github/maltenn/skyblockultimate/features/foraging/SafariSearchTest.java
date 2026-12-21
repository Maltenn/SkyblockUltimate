package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class SafariSearchTest {
    @Test void excludeAndCheckOnlyEmptyPlaces() {
        var spots = new SafariSpots();
        var origin = new Vec3(0, 0, 0);
        spots.learn(origin, 0);
        spots.learn(origin.add(30, 0, 0), 1);
        spots.learn(origin.add(12, 0, 0), 2);
        var search = new SafariSearch(500, spots, origin.add(4, 0, 0));
        assertEquals(2, search.left());
        assertEquals(12, search.visit(origin, List.of()).getFirst().x());
        var here = origin.add(6, 0, 0);
        var tag = new SafariSight.Tag(1, "Hideyho", false, origin.add(22, 0, 0));
        assertEquals(2, search.visit(here, List.of(tag)).size());
        assertEquals(1, search.visit(here, List.of()).size());
        for (String reason : List.of("found", "shared", "left", "timeout")) {
            assertEquals(new SafariSearch.Result(5, 1, reason), search.finish(5500, reason));
        }
    }
}
