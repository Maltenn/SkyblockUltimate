package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;

class StallJudgeTest {
    private final StallJudge judge = new StallJudge();

    private List<StallJudge.Stall> sample(int second, Long time, int count, long gap, long age, long client, long pong) {
        long at = second * 1000L;
        return judge.accept(new ConnectionSample(at, 1000, count, gap, age, null, null, time,
                time == null ? null : at, List.of(pong), null, client, second == 0), 600, 50L);
    }

    private String recover(long progress, long pong) {
        sample(0, 0L, 20, 50, 0, 50, 50);
        sample(5, 100L, 20, 50, 0, 50, 50);
        sample(6, null, 0, 0, 1000, 50, 50);
        assertEquals(1000, judge.waiting());
        assertTrue(sample(7, 100 + progress * 2, 40, 1300, 0, 50, pong).isEmpty());
        assertNull(judge.waiting());
        return sample(8, 100 + progress * 3, 20, 50, 0, 50, 50).getFirst().cause();
    }

    @Test void evidence() {
        assertEquals("network", recover(20, 50));
        assertEquals(1, judge.network());
        assertEquals(1300, judge.last().millis());
        assertEquals("server", recover(10, 400));
        assertEquals(1, judge.server());
        assertEquals(0, judge.network());
        assertEquals("unclear", recover(14, 349));
        assertEquals("network", recover(14, 350));
    }

    @Test void graceClientAndBurst() {
        sample(0, null, 0, 0, 0, 900, 50);
        sample(2, null, 20, 50, 0, 900, 50);
        assertNull(judge.last());
        sample(5, null, 20, 50, 0, 900, 50);
        assertEquals("client", judge.last().cause());
        assertEquals(1, judge.client());
        sample(6, null, 0, 0, 1000, 50, 50);
        sample(7, null, 40, 1300, 0, 50, 50);
        sample(8, null, 20, 50, 0, 50, 50);
        assertEquals("network", judge.last().cause());
    }
}
