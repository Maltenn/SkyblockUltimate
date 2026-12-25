package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Settings the screen must not call idle ("Needs ..."): something else reads them while the switch beside them is off. */
class StillCountsTest {
    @Test
    void theyNeedNoOtherSetting() {
        assertEquals(List.of(), Mineshafts.CAVE_IN_SECONDS.needs(), "a found shaft is offered to the party this long");
        assertEquals(List.of(), ShaftSupplies.NO_KEY.needs(), "own rules read the same text");
    }
}
