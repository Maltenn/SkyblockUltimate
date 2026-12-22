package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;

class HitmanStateTest {
    private final Instant start = Instant.EPOCH;
    private final HitmanState state = new HitmanState(2, 6, 8, start, Optional.of(start.plusSeconds(8)),
            Optional.of(start.plusSeconds(1208)), List.of(200L, 100L), 0);

    @Test
    void timersAndClaims() {
        assertEquals(2, state.openSlots(start));
        assertEquals(1, state.secondsToNextSlot(start.plusMillis(7999)));
        assertEquals(1200, state.secondsToNextSlot(start.plusSeconds(8)));
        assertEquals(3, state.openSlots(start.plusSeconds(8)));
        assertEquals(4, state.openSlots(start.plusSeconds(1208)));
        assertEquals(0, state.secondsToAllSlots(start.plusSeconds(1300)));
        assertEquals(1, state.claim().eggsNow());
        assertEquals(0, state.claim().claim().claim().eggsNow());
    }

    @Test
    void labelsAndCosts() {
        assertEquals(100, state.nextCost());
        assertEquals(300, state.costLeft());
        assertEquals(state.claim(), HitmanState.decode(state.claim().encode()).orElseThrow());
        for (String bad : List.of("", "x", state.encode() + "|", state.encode().replace("6|8", "9|8"),
                state.encode().replace("100,200", "100,-1"))) assertTrue(HitmanState.decode(bad).isEmpty());
    }
}
