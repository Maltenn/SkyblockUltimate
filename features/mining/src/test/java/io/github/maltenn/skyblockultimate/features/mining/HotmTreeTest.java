package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.mining.HotmTree.Job;
import java.util.*;
import org.junit.jupiter.api.Test;

class HotmTreeTest {
    private static final int[] TOKENS = {1, 3, 5, 7, 10, 13, 17, 19, 21, 25};

    @Test
    void theTreeHoldsEveryPerkWeKnowThePriceOf() {
        assertEquals(46, HotmTree.all().size(), "45 perks and the Core");
        for (String perk : HotmCosts.RULES.keySet()) assertTrue(HotmTree.row(perk) > 0, perk);
        for (Job job : Job.values()) {
            assertEquals(job.perks.size(), Set.copyOf(job.perks).size(), job.title);
            for (String perk : job.perks) assertTrue(HotmTree.row(perk) > 0, job.title + ": " + perk);
        }
    }

    @Test
    void tokensTellTheTier() {
        assertEquals(OptionalInt.of(1), HotmTree.tier(1, 0));
        assertEquals(OptionalInt.of(7), HotmTree.tier(14, 0));
        assertEquals(OptionalInt.of(7), HotmTree.tier(17, 7));
        assertEquals(OptionalInt.of(10), HotmTree.tier(25, 10));
        assertEquals(OptionalInt.empty(), HotmTree.tier(25, 7));
        assertEquals(OptionalInt.empty(), HotmTree.tier(0, 0));
    }

    /** Plays every plan click by click: a token for each, and only beside what is open. */
    @Test
    void everyPlanCanBeClickedWithTheTokensOfItsTier() {
        for (Job job : Job.values()) {
            List<String> before = List.of();
            for (int tier = 1; tier <= 10; tier++) {
                int tokens = TOKENS[tier - 1];
                var plan = HotmTree.plan(job, tier, tokens);
                String where = job.title + " " + tier + ": " + plan;
                assertTrue(HotmTree.tokens(plan) <= tokens, where);
                assertEquals(tier >= 5, plan.contains(HotmCosts.CORE), where);
                assertEquals("Mining Speed", plan.getFirst(), where);
                for (String perk : plan) assertTrue(HotmTree.row(perk) <= tier, where);
                var fresh = HotmTree.advise(job, tier, tokens, tokens, Set.of());
                assertEquals(plan, fresh.unlock(), where);
                assertEquals(List.of(), fresh.missing(), where);
                assertTrue(plan.stream().filter(job.perks::contains).count() >= before.stream().filter(job.perks::contains).count(), where);
                before = plan;
            }
            assertTrue(HotmTree.plan(job, 10, 25).containsAll(job.perks.subList(0, 5)), job.title);
        }
    }

    @Test
    void spentTokensAreNamedOnlyWhenTheyAreInTheWay() {
        var tree = Set.of("Mining Speed", "Mining Fortune", "Titanium Insanium", "Pickobulus");
        // HotM 3 with one token left: Hollows chests want Efficient Miner next, not Pickobulus.
        var advice = HotmTree.advise(Job.CHESTS, 3, 1, 5, tree);
        assertEquals(List.of("Efficient Miner"), advice.unlock());
        assertEquals(List.of(), advice.missing());
        advice = HotmTree.advise(Job.CHESTS, 4, 0, 4, tree);
        assertEquals(List.of(), advice.unlock());
        assertTrue(advice.missing().contains("Mole"), advice.toString());
    }
}
