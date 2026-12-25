package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ClutterLimitsTest {
    @Test
    void independentFiltersAndNormalizedIds() {
        var limits = ClutterLimits.from(true, false, false, true, 9, " A, ,b,A ", true, 350, " X,y ");
        assertTrue(limits.hideOtherBobbers());
        assertFalse(limits.hideChum());
        assertEquals(new FishingFocus(Set.of("a", "b"), 9, Set.of("x", "y"), 350), limits.fishingFocus());
        var soundOnly = ClutterLimits.from(false, true, false, false, 4, "a", true, 0, "x");
        assertFalse(soundOnly.hideOtherBobbers());
        assertTrue(soundOnly.hideChum());
        assertEquals(new FishingFocus(Set.of(), 4, Set.of("x"), 0), soundOnly.fishingFocus());
        assertTrue(ClutterLimits.from(false, false, false, false, 4, "a", false, 750, "x").none());
        var own = ClutterLimits.from(false, false, true, false, 4, "a", false, 750, "x");
        assertFalse(own.hideChum());
        assertTrue(own.fishingFocus().hideOwnChum());
    }
}
