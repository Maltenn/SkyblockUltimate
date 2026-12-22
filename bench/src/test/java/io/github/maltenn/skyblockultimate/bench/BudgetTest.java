package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Replays the live recordings through every feature; no feature may cost more than its {@link Budget}. */
class BudgetTest {
    @TempDir
    Path folder;

    @Test
    void noFeatureCostsMoreThanItsBudget() throws IOException {
        Bench.Shares shares = Bench.shares(Bench.recordings(Path.of(System.getProperty("sbu.recordings"))), folder, 2);
        for (String work : Budget.LIMITS.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the recordings no longer hold any \"" + work + "\"");
        }
        assertEquals(List.of(), Budget.over(shares), "Over budget. Do the cheap checks first (island, setting, "
                + "distance), read text once with TextMemo, publish only what changed: docs/own-cost.md");
    }
}
