package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class BestiaryPlanTest {
    private final Map<String, Family> known = new HashMap<>();

    private void family(String name, String area, int tier, long kills, long next) {
        known.put(Family.key(name), new Family(Family.key(name), name, area, OptionalInt.of(tier), kills, true,
                next < 0 ? OptionalLong.empty() : OptionalLong.of(next), OptionalLong.empty(), OptionalInt.empty(),
                OptionalLong.empty(), false, false, 1));
    }

    private void locked(String name, String area) {
        known.put(Family.key(name), new Family(Family.key(name), name, area, OptionalInt.empty(), -1, true,
                OptionalLong.empty(), OptionalLong.empty(), OptionalInt.empty(), OptionalLong.empty(), false, true, 1));
    }

    private BestiaryPlan plan(int milestone, int tiers) {
        return BestiaryPlan.of(milestone, tiers < 0 ? OptionalInt.empty() : OptionalInt.of(tiers), known::get);
    }

    @Test
    void theListIsWhole() {
        assertEquals(360, BestiaryPlan.rows().size());
        assertEquals(5135, BestiaryPlan.rows().stream().mapToInt(BestiaryPlan.Row::tiers).sum());
        var places = new HashSet<String>();
        for (var row : BestiaryPlan.rows()) {
            assertTrue(row.tiers() <= row.goals().length && row.tiers() % 5 == 0, row.name());
            for (int i = 1; i < row.goals().length; i++) assertTrue(row.goals()[i] > row.goals()[i - 1]);
            assertTrue(places.add(row.place() + "/" + row.key()), row.name());
        }
        // Creeper II with 14 kills needs 5 for the next step and ends at 50 (live recording of 2026-12-14).
        var creeper = BestiaryPlan.rows().stream().filter(r -> r.name().equals("Creeper")).findFirst().orElseThrow();
        assertEquals(15, creeper.goals()[2]);
        assertEquals(50, creeper.goals()[creeper.tiers() - 1]);
    }

    @Test
    void goals() {
        assertEquals("Uncommon Grandma Wolf", BestiaryPlan.reward(BestiaryPlan.goal(0)));
        assertEquals("Rare Grandma Wolf, +10 SkyBlock XP", BestiaryPlan.reward(BestiaryPlan.goal(5)));
        assertEquals("Epic Grandma Wolf", BestiaryPlan.reward(BestiaryPlan.goal(10)));
        assertEquals(20, BestiaryPlan.goal(19));
        assertEquals("Legendary Grandma Wolf, +10 SkyBlock XP", BestiaryPlan.reward(20));
        // Every tenth milestone gives SkyBlock XP, so the Codex at 50 is not the next thing after 20.
        assertEquals(30, BestiaryPlan.goal(20));
        assertEquals("+10 SkyBlock XP", BestiaryPlan.reward(30));
        assertEquals(40, BestiaryPlan.goal(39));
        assertEquals("Common Codex, +10 SkyBlock XP", BestiaryPlan.reward(BestiaryPlan.goal(40)));
        assertEquals("Uncommon Codex, +10 SkyBlock XP", BestiaryPlan.reward(BestiaryPlan.goal(99)));
        assertEquals(200, BestiaryPlan.goal(190));
        assertEquals("+10 SkyBlock XP", BestiaryPlan.reward(BestiaryPlan.goal(200)));
        assertEquals(300, BestiaryPlan.goal(293));
        assertEquals("Mythic Codex, +10 SkyBlock XP", BestiaryPlan.reward(300));
        assertEquals("+10 SkyBlock XP", BestiaryPlan.reward(BestiaryPlan.goal(300)));
        assertEquals("+10 SkyBlock XP", BestiaryPlan.reward(350), "the Codex ends at Mythic");
        for (int at = 0; at < 510; at++) assertFalse(BestiaryPlan.reward(BestiaryPlan.goal(at)).isEmpty(), "milestone " + at);
        assertNull(plan(510, -1));
    }

    @Test
    void cheapestFirstWithMobsNotMetYet() {
        locked("Broodmother", "Spider's Den");
        family("Silverfish", "Spider's Den", 0, 3, 5);
        family("Goblin", "Dwarven Mines", 14, 800, 1000);
        // 8 tiers to milestone 5: Broodmother at 1, 2, 3, 5, 7, 9 and 11 kills, then two more of Silverfish (3 of 5) instead of three.
        var plan = plan(4, 42);
        assertEquals(8, plan.tiers());
        assertEquals(13, plan.kills());
        assertEquals("8 tiers · ~13 kills", plan.left());
        assertEquals("Spider's Den", plan.stops().getFirst().place());
        assertEquals(new BestiaryPlan.Mob("Broodmother", 7, 11), plan.stops().getFirst().mobs().getFirst());
        assertTrue(plan.text().startsWith("Milestone 5 (Uncommon Grandma Wolf): 8 tiers · ~13 kills\nSpider's Den: 8 tiers · 13 kills"),
                plan.text());
        assertTrue(plan.text().contains("(Broodmother 11, Silverfish 2)"), plan.text());
    }

    @Test
    void saysWhatItDoesNotKnow() {
        locked("Broodmother", "Spider's Den");
        var plan = plan(293, -1);
        assertEquals("~70 tiers", plan.left());
        assertEquals(15, plan.stops().getFirst().tiers(), "all of Broodmother");
        assertTrue(plan.text().endsWith("Open more Bestiary areas to plan the rest"));
        assertEquals(63, plan(293, 2937).tiers());
        assertEquals("~70 tiers", plan(293, 2901 - 30).left(), "an older total says less than the milestone");
    }

    @Test
    void leavesOutEventsRareFindsAndFamiliesThatChanged() {
        locked("Wraith", "Spooky Festival");
        locked("Lord Jawbus", "Lava");
        locked("Shiny Pig", "Hub");
        family("Goblin", "Dwarven Mines", 5, 16, 21);
        family("Ghost", "Dwarven Mines", 20, 25_000, -1);
        assertTrue(plan(4, -1).stops().isEmpty());
    }

    /** Bat is on the Private Island and in the Catacombs, and memory holds one. */
    @Test
    void batBelongsToThePageItWasReadOn() {
        locked("Bat", "The Catacombs");
        var plan = plan(4, -1);
        assertEquals(1, plan.stops().size());
        assertEquals("The Catacombs", plan.stops().getFirst().place());
        locked("Bat", "");
        assertTrue(plan(4, -1).stops().isEmpty());
    }
}
