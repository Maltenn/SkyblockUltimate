package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DyingLinksTest {
    @Test
    void onlyNearbyFollowingIdsLabelTheBody() {
        var links = new DyingLinks();
        assertTrue(links.isEmpty());
        assertTrue(links.dying(500, 1, 64, 2, 0));
        for (int gap = 1; gap <= 4; gap++) assertTrue(links.labels(500 + gap, 2.5, 68, 2));
        assertFalse(links.labels(505, 1, 64, 2));
        assertFalse(links.labels(499, 1, 64, 2));
        assertFalse(links.labels(500, 1, 64, 2));
        assertFalse(links.labels(501, 1, 64, 4));
        assertFalse(links.labels(501, 2.2, 64, 3.2));
        assertFalse(links.labels(501, 1, 69, 2));
        assertFalse(links.labels(501, 1, 59, 2));
    }

    @Test
    void refreshesWithoutRecountingAndExpiresAfterFortyTicks() {
        var links = new DyingLinks();
        assertTrue(links.dying(500, 0, 0, 0, 1));
        assertFalse(links.dying(500, 10, 0, 0, 2));
        links.prune(42);
        assertTrue(links.labels(501, 10, 0, 0));
        assertFalse(links.labels(501, 0, 0, 0));
        links.prune(43);
        assertTrue(links.isEmpty());
        assertTrue(links.dying(500, 0, 0, 0, 44));
        links.clear();
        assertTrue(links.isEmpty());
    }
}
