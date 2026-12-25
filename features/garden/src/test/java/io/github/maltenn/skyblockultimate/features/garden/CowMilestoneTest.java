package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CowMilestoneTest {
    @Test
    void countsOnFromTheLastKnownNumber() {
        var cow = new CowMilestone();
        assertNull(cow.read(-1, 5_000, 0), "the menu was never read");
        assertNull(cow.read(0, 0, 1_000), "no pet, no row");
        var first = cow.read(0, 3_600, 2_000);
        assertEquals(1, first.tier());
        var later = first;
        for (int second = 3; second <= 12; second++) later = cow.read(0, 3_600, second * 1000);
        assertEquals(first.seconds() - 10, later.seconds());
        assertNull(cow.read(-1, 0, 12_500), "a warp: the profile is not known yet");
        assertEquals(later.seconds(), cow.read(0, 3_600, 12_900).seconds());
        assertTrue(cow.read(1_000_000, 3_600, 13_000).tier() > 1, "a fresh count replaces the estimate");
    }
}
