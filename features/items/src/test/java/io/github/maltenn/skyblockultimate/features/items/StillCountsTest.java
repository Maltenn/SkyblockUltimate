package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Settings the screen must not call idle ("Needs ..."): something else reads them while the switch beside them is off. */
class StillCountsTest {
    @Test
    void theyNeedNoOtherSetting() {
        assertEquals(List.of(), AuctionUndercut.FEES.needs(), "what you keep is also said in the price sign");
        assertEquals(List.of(), ChocolateFactory.TOWER_HOURS.needs(), "own rules read the gain of a bought Time Tower");
    }
}
