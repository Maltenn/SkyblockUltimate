package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Settings the screen must not call idle ("Needs ..."): something else reads them while the switch beside them is off. */
class StillCountsTest {
    @Test
    void theyNeedNoOtherSetting() {
        assertEquals(List.of(), EventTimers.REMIND_SECONDS.needs(), "own rules hear of the event this long before");
        assertEquals(List.of(), FrozenTreasure.RARE_ITEMS.needs(), "these are marked and named in the ice, and own rules hear of them");
        assertEquals(List.of(), BankInterest.MIN_LOSS.needs(), "the value for own widgets starts here");
    }
}
