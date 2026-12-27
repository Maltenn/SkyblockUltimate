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
        assertEquals(1, state.claim(start).eggsNow());
        assertEquals(state.secondsToAllSlots(start) + 1200, state.claim(start).secondsToAllSlots(start));
        assertEquals(1200, state.claim(start.plusSeconds(5000)).secondsToAllSlots(start.plusSeconds(5000)));
        assertEquals(0, state.claim(start).claim(start).claim(start).eggsNow());
    }

    /** Two slots open now, one more after 8 seconds, the last after 1,208. */
    @Test
    void missedEggsFillOpenSlotsOnly() {
        assertEquals(HitmanState.Fill.NONE, state.fill(eggs(-5, 0)), "seen by the reading already");
        assertEquals(new HitmanState.Fill(2, Optional.empty(), false), state.fill(eggs(1, 2, 3)), "the third is lost");
        assertEquals(new HitmanState.Fill(4, Optional.of(start.plusSeconds(1300)), false),
                state.fill(eggs(1, 2, 3, 9, 1300, 1400)));
        var unsure = new ArrayList<>(eggs(1));
        unsure.add(new MissedEggs.Egg(start.plusSeconds(2), false));
        assertTrue(state.fill(unsure).about());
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
        assertEquals(state.claim(start), HitmanState.decode(state.claim(start).encode()).orElseThrow());
        for (String bad : List.of("", "x", state.encode() + "|", state.encode().replace("6|8", "9|8"),
                state.encode().replace("100,200", "100,-1"))) assertTrue(HitmanState.decode(bad).isEmpty());
    }
}
