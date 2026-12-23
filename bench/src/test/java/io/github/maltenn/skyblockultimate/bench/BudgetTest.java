package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import java.util.ArrayList;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.CostMeter;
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
    void mixedCritterBodiesStayWithinBudget() {
        var facts = new ArrayList<TimedFact>();
        facts.add(new TimedFact(0, new Facts.HypixelHello("PRODUCTION")));
        var bodies = List.of(
                new SeenEntity(1, SeenEntity.BODY, "minecraft:tadpole", 2, 64, 0, .5, .3),
                new SeenEntity(2, SeenEntity.BODY, "minecraft:shulker", 4, 64, 0, 1, 1, "green", 1L),
                new SeenEntity(3, SeenEntity.BODY, "minecraft:shulker", 6, 64, 0, 1, 1, "orange", 1L),
                new SeenEntity(4, SeenEntity.BODY, "minecraft:turtle", 8, 64, 0, 1, .5),
                new SeenEntity(5, SeenEntity.BODY, "minecraft:axolotl", 10, 64, 0, .5, .3),
                new SeenEntity(6, SeenEntity.BODY, "minecraft:parrot", 12, 64, 0, .5, .9, "blue", 1L),
                new SeenEntity(7, SeenEntity.BODY, "minecraft:frog", 14, 64, 0, .5, .5),
                new SeenEntity(8, SeenEntity.NAME_TAG, "Lotum", 14, 66, 0, 0, 0));
        long tick = 1;
        for (String mode : List.of("foraging_2", "foraging_3", "lotus_atoll")) {
            facts.add(new TimedFact(tick++, new Facts.Location("mini1", "SKYBLOCK", null, mode, null)));
            for (int i = 0; i < 50; i++) {
                facts.add(new TimedFact(tick, new Facts.Entities("Me", i % 2, 64, 0, bodies)));
                tick += 4;
            }
        }
        var shares = Bench.shares(List.of(new Recording(facts)), folder, 2);
        assertTrue(shares.owners().get("fact entities").stream()
                .anyMatch(cost -> cost.owner().toString().contains("foraging.critters")));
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

    /** One pause of the machine is nobody's fault; what is slow in every round, or wasteful, still counts. */
    @Test
    void aPauseInOneRoundIsNotOverBudgetButSlowWorkIs() {
        var ok = round(100_000, 100_000);
        var paused = round(100_000, 9_000_000);
        assertEquals(List.of(), Budget.over(Bench.fastest(List.of(ok, ok, paused))));
        assertEquals(List.of(), Budget.over(Bench.fastest(List.of(paused, ok, ok))));
        assertEquals(List.of("test.b, each \"fact scoreboard\": 3000.0 us of 200, 1,000 bytes of 8,000"),
                Budget.over(Bench.fastest(List.of(paused, paused, paused))));
    }

    private static Bench.Shares round(long a, long b) {
        return new Bench.Shares(Map.of("fact scoreboard", 3L), Map.of("fact scoreboard", List.of(
                new CostMeter.Cost(Id.of("test.a"), 3, a, 3_000), new CostMeter.Cost(Id.of("test.b"), 3, b, 3_000))));
    }
}
