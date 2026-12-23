package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.features.everyday.CustomProfit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Replays the live recordings through every feature; no feature may cost more than its {@link Budget}. */
class BudgetTest {
    @TempDir
    Path folder;

    @Test
    void tenFullProfitLists() throws IOException {
        var items = new java.util.StringJoiner(",", "{", "}");
        items.add("\"COAL\":\"inherit\"");
        for (int i = 1; i < 60; i++) items.add("\"ORE_" + i + "\":\"inherit\"");
        var lists = new java.util.StringJoiner(",", "[", "]");
        for (int i = 0; i < 10; i++) lists.add("""
                {"id":"mine%d","name":"Mine %d","price":"sell","places":{},"items":%s}
                """.formatted(i, i, items));
        var shares = Bench.shares(Bench.recordings(Path.of(System.getProperty("sbu.recordings"))), folder, 2,
                game -> game.kernel().services().get(Settings.class).set(CustomProfit.TRACKERS, lists.toString()));
        assertEquals(List.of(), Budget.over(shares));
    }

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
