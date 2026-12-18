package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class DailyStateTest {
    @Test
    void restore() {
        var state = new DailyState(Set.of("Emkam"), false, 31, 123);
        assertEquals(state, DailyState.restore(state.save()));
        assertEquals(state, DailyState.restore(state.save() + ",Unknown"));
        assertEquals(DailyState.EMPTY, DailyState.restore("broken"));
        assertEquals(DailyState.EMPTY, DailyState.restore("false:bad:123:Emkam"));
    }
}
