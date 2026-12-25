package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Settings the screen must not call idle ("Needs ..."): something else reads them while the switch beside them is off. */
class StillCountsTest {
    @Test
    void theyNeedNoOtherSetting() {
        assertEquals(List.of(), WoodRate.GUARD_SECONDS.needs(), "after Foraging XP logs count this long, most of all without the axe rule");
    }
}
