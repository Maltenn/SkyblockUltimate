package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ContestPace.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ContestPaceTest {
    @Test void robustAndRounded() {
        assertEquals(101, median(new long[]{100000, 100, 101}));
        assertEquals(105, median(new long[]{110, 100}));
        assertEquals(61, needed(111, 10, 100));
        assertEquals(0, needed(10, 10, 100));
        assertEquals(0, needed(11, 10, 0));
        assertEquals(130, project(100, 20, 90));
    }

    @Test void ranksAndGoals() {
        assertEquals(GOLD, placement(8, false));
        assertEquals(PLATINUM, placement(8, true));
        assertEquals(SILVER, placement(15, false));
        assertEquals(GOLD, placement(15, true));
        assertEquals(DIAMOND, placement(1.5, false));
        assertEquals(DIAMOND, placement(5, true));
        assertNull(placement(61, false));
        assertEquals(BRONZE, placement(70, true));
        assertEquals(BRONZE, target("next", null));
        assertEquals(PLATINUM, target("next", GOLD));
        assertNull(target("next", DIAMOND));
        assertEquals(SILVER, target("silver", DIAMOND));
    }

    @Test void missingFortune() {
        assertEquals(0, ContestPace.fortune(1, 500));
        assertEquals(0, ContestPace.fortune(1.5, -1), "fortune not read");
        assertEquals(300, ContestPace.fortune(1.5, 500), "600 percent to 900 percent");
        assertEquals(0, ContestPace.fortune(Double.POSITIVE_INFINITY, 500));
        // The preview: 980 a minute at 1,480 fortune.
        assertEquals(1129, ContestPaceCards.PREVIEW.missing(1680));
        assertEquals(0, ContestPaceCards.PREVIEW.missing(980));
    }
}
