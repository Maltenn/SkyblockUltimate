package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.HitmanState.SLOT_SECONDS;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;

class HitmanStateTest {
    private final Instant start = Instant.EPOCH;
    private final HitmanState state = new HitmanState(2, 6, 8, start, Optional.of(start.plusSeconds(8)),
            Optional.of(start.plusSeconds(1208)), List.of(200L, 100L), 0);

    @Test
    void timersAndClaims() {
        assertEquals(2, state.openSlots(start, SLOT_SECONDS));
        assertEquals(1, state.secondsToNextSlot(start.plusMillis(7999), SLOT_SECONDS));
        assertEquals(1200, state.secondsToNextSlot(start.plusSeconds(8), SLOT_SECONDS));
        assertEquals(3, state.openSlots(start.plusSeconds(8), SLOT_SECONDS));
        assertEquals(4, state.openSlots(start.plusSeconds(1208), SLOT_SECONDS));
        assertEquals(0, state.secondsToAllSlots(start.plusSeconds(1300)));
        assertEquals(1, state.claim(start, SLOT_SECONDS).eggsNow());
        assertEquals(state.secondsToAllSlots(start) + 1200, state.claim(start, SLOT_SECONDS).secondsToAllSlots(start));
        assertEquals(1200, state.claim(start.plusSeconds(5000), SLOT_SECONDS).secondsToAllSlots(start.plusSeconds(5000)));
        assertEquals(0, state.claim(start, SLOT_SECONDS).claim(start, SLOT_SECONDS).claim(start, SLOT_SECONDS).eggsNow());
    }

    /** An hour until all are back means four resting slots at level X, and three without the attribute. */
    @Test
    void theAttributeShortensTheRest() {
        assertEquals(1200, HitmanState.slotSeconds(0));
        assertEquals(1050, HitmanState.slotSeconds(5));
        assertEquals(900, HitmanState.slotSeconds(10));
        var resting = new HitmanState(2, 8, 8, start, Optional.empty(), Optional.of(start.plusSeconds(3600)), List.of(), 0);
        assertEquals(3, resting.openSlots(start, SLOT_SECONDS));
        assertEquals(2, resting.openSlots(start, 900));
        assertEquals(900, resting.secondsToNextSlot(start, 900));
        assertEquals(900, state.claim(start.plusSeconds(5000), 900).secondsToAllSlots(start.plusSeconds(5000)));
    }

    /** Two slots open now, one more after 8 seconds, the last after 1,208. */
    @Test
    void missedEggsFillOpenSlotsOnly() {
        assertEquals(HitmanState.Fill.NONE, state.fill(eggs(-5, 0), SLOT_SECONDS), "seen by the reading already");
        assertEquals(new HitmanState.Fill(2, Optional.empty(), false), state.fill(eggs(1, 2, 3), SLOT_SECONDS), "the third is lost");
        assertEquals(new HitmanState.Fill(4, Optional.of(start.plusSeconds(1300)), false),
                state.fill(eggs(1, 2, 3, 9, 1300, 1400), SLOT_SECONDS));
        var unsure = new ArrayList<>(eggs(1));
        unsure.add(new MissedEggs.Egg(start.plusSeconds(2), false));
        assertTrue(state.fill(unsure, SLOT_SECONDS).about());
        assertTrue(state.before(start.plusSeconds(1)));
        assertFalse(state.before(start));
    }

    private List<MissedEggs.Egg> eggs(int... seconds) {
        return Arrays.stream(seconds).mapToObj(s -> new MissedEggs.Egg(start.plusSeconds(s), true)).toList();
    }

    @Test
    void labelsAndCosts() {
        assertEquals(100, state.nextCost());
        assertEquals(300, state.costLeft());
        assertEquals(state.claim(start, SLOT_SECONDS), HitmanState.decode(state.claim(start, SLOT_SECONDS).encode()).orElseThrow());
        for (String bad : List.of("", "x", state.encode() + "|", state.encode().replace("6|8", "9|8"),
                state.encode().replace("100,200", "100,-1"))) assertTrue(HitmanState.decode(bad).isEmpty());
    }
}
