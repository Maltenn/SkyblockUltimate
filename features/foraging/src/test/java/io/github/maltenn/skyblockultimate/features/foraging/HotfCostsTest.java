package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HotfCostsTest {
    private HotfCosts.Plan plan(String name, String... lore) {
        return HotfCosts.plan(HotfPerk.read(name, List.of(lore)), Optional.empty());
    }

    @Test
    void tokenThenCubes() {
        // Level one costs a token. Sum cubes 3..51 using the squared triangular number.
        for (int level : List.of(0, 1, 25, 49, 50)) {
            long triangle = (level + 1) * (level + 2) / 2;
            long spent = level == 0 ? 0 : triangle * triangle - 9;
            var plan = plan("Sweep", "Level " + level + "/50");
            assertEquals(spent, plan.paid().orElseThrow());
            assertEquals(1326 * 1326 - 9 - spent, plan.toMax().orElseThrow());
            if (level == 0) assertEquals(HotfCosts.TOKEN, plan.next().orElseThrow().currency());
            if (level == 50) assertEquals("100%", plan.percent());
        }
    }

    @Test
    void observedStepOnceAndExactBalance() {
        var sweep = plan("Sweep", "Level 2/5", "Cost: 70 Forest Whispers");
        assertFalse(sweep.mismatch().isEmpty());
        assertEquals(195L, sweep.nextN(2).orElseThrow());
        assertEquals(411L, sweep.toMax().orElseThrow());
        assertEquals("2", sweep.affordable(195, 0));
        assertEquals("1", sweep.affordable(194, 0));
        var other = plan("Collector", "Level 3/50", "Cost: 70 Forest Whispers");
        assertTrue(other.toMax().isEmpty() && other.paid().isEmpty());
        assertEquals(List.of(other, sweep), HotfCosts.cheapest(List.of(sweep, other, plan("Sweep", "Level 0/50"))));
        assertEquals("unverified", HotfCosts.rule("Daily Wishes").confidence());
        assertEquals("linear", HotfCosts.rule("Daily Wishes").shape());
    }

    @Test
    void centerCostsForestWhispersUntilLevelThree() {
        var fresh = plan(HotfCosts.CENTER, "Level 0/5");
        assertEquals(0, fresh.next().orElseThrow().amount());
        assertEquals(Optional.of(150_000L), fresh.nextN(3));
        assertTrue(fresh.toMax().isEmpty());
        assertEquals(50_000, plan(HotfCosts.CENTER, "Level 1/5").next().orElseThrow().amount());
        assertEquals(100_000, plan(HotfCosts.CENTER, "Level 2/5").next().orElseThrow().amount());
        assertTrue(plan(HotfCosts.CENTER, "Level 3/5").next().isEmpty());
    }

    @Test
    void desertWhispersAreShownButNeverCountedAsForestOnes() {
        var perk = HotfPerk.read("Strength Boost", List.of("Level 3/50", "Cost", "2,772 Desert Whispers"));
        var plan = HotfCosts.plan(perk, Optional.empty());
        assertEquals(new HotfPerk.Cost(2772, HotfCosts.DESERT), plan.next().orElseThrow());
        assertEquals("?", plan.affordable(1_000_000, 9));
        assertTrue(plan.nextN(1).isEmpty() && plan.toMax().isEmpty());
        assertTrue(HotfCosts.cheapest(List.of(plan)).isEmpty());
        assertEquals(HotfLearn.EMPTY, HotfLearn.EMPTY.observe(perk));
        assertEquals(perk, HotfPerk.restore("Strength Boost", perk.saved()));
        assertTrue(Hotf.hover(plan, HotfLearn.EMPTY, 1_000_000, 9, 10).toString().contains("2,772 Desert Whispers"));
        assertEquals(100_000, plan(HotfCosts.CENTER, "Level 3/5", "Cost: 100,000 Desert Whispers").next().orElseThrow().amount());
    }

    @Test
    void fiftyLevelsForFortuneAndStrength() {
        assertEquals(50, HotfCosts.rule("Foraging Fortune").cap());
        assertEquals(50, HotfCosts.rule("Strength Boost").cap());
    }

    @Test
    void centerNeverContributesToRefund() {
        var plans = new java.util.HashMap<String, HotfCosts.Plan>();
        HotfCosts.RULES.keySet().forEach(name -> plans.put(name, plan(name, "Level 1/2")));
        plans.put("Sweep", plan("Sweep", "Level 2/50"));
        plans.put(HotfCosts.CENTER, plan(HotfCosts.CENTER));
        assertEquals(Optional.of(27L), HotfCosts.total(plans, false));
        assertTrue(HotfCosts.total(plans, true).isEmpty());
    }
}
