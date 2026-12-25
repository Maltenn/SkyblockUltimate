package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ContestEndTest {
    private final ContestEnd end = new ContestEnd();

    private void farm(int from, int to, double speed) {
        for (int now = from; now < to; now++) {
            end.note(new ContestPaceState.Live("Wheat", 1200 - now, now * 1000L, ContestRead.Bracket.GOLD, 0, 1, false),
                    now, speed);
        }
    }

    @Test
    void onceRightAfterTheEnd() {
        farm(1000, 1100, 20);
        farm(1100, 1200, 0);
        assertNull(end.over(1199));
        assertEquals(new ContestEnd.Result("Wheat", 1_199_000, "Gold", 20), end.over(1201));
        assertNull(end.over(1202));
    }

    @Test
    void nothingForAGlanceOrOldNews() {
        farm(1000, 1010, 20);
        assertNull(end.over(1201));
        farm(1000, 1100, 20);
        assertNull(end.over(1300));
        assertNull(end.over(1201));
    }

    @Test
    void whatAPersonalBestAdded() {
        assertEquals(7.48, new ContestBook.Best(1_400_694, 1_176_372, 46.69).gained(), 0.01);
        assertEquals(0, new ContestBook.Best(1_400_694, 1_176_372, 100).gained());
    }
}
