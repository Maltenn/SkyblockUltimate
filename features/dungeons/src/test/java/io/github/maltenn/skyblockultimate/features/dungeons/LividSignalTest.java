package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.*;

class LividSignalTest {
    private final LividSignal signal = new LividSignal();
    private final Vec3 a = new Vec3(0, 100, 2), b = a.add(3, 0, 0);

    private BlockChanged change(Vec3 pos, String dye) {
        return new BlockChanged("minecraft:stone", "minecraft:" + dye + "_wool", pos, 0);
    }

    @Test
    void agreementLocksAndFilters() {
        signal.offer(change(b, "green"), Set.of(LividColors.RED), 0);
        assertNull(signal.colour());
        signal.offer(change(a, "red"), Set.of(LividColors.RED), 10);
        signal.offer(change(b, "blue"), Set.of(LividColors.BLUE), 20);
        assertEquals(a, signal.position());
        assertEquals("red", signal.colour().dye());
        assertEquals(10, signal.changedAt());
        signal.reset();
        assertNull(signal.position());
        assertEquals(0, signal.changes());
    }

    @Test
    void repeatNeedsDifferentDyeAndOneRecentPosition() {
        signal.offer(change(b, "green"), Set.of(), 0);
        signal.offer(change(a, "red"), Set.of(), 10);
        signal.offer(change(a, "yellow"), Set.of(), 20);
        assertNull(signal.position());
        signal.offer(change(a, "yellow"), Set.of(), 5010);
        assertNull(signal.position());
        signal.offer(change(a, "blue"), Set.of(), 5020);
        assertEquals(a, signal.position());
        assertEquals(2, signal.changes());
        assertEquals("blue", signal.colour().dye());
    }

    @Test
    void delayedTagsCanConfirmRecentChange() {
        signal.offer(change(a, "red"), Set.of(), 10);
        signal.observe(Set.of(LividColors.RED), 100);
        assertEquals(10, signal.changedAt());
        assertEquals(a, signal.position());
    }
}
