package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.features.performance.IslandRules.Rule;
import java.util.List;
import org.junit.jupiter.api.Test;

class IslandRulesTest {
    @Test
    void scopeRequiresKnownIsland() {
        Rule all = new Rule(true, true, true, true, true);
        for (String island : PerformanceLimits.BUSY) {
            assertEquals(all, IslandRules.forIsland(island, "busy"));
        }
        assertEquals(all, IslandRules.forIsland("mining_3", "busy"));
        assertEquals(IslandRules.OFF, IslandRules.forIsland("the_end", "busy"));
        assertEquals(all, IslandRules.forIsland("the_end", "everywhere"));
        for (String island : List.of("", "unknown", "new_island")) {
            assertEquals(IslandRules.OFF, IslandRules.forIsland(island, "everywhere"));
        }
        assertEquals(IslandRules.OFF, IslandRules.forIsland(null, "everywhere"));
    }

    @Test
    void protectPartyPuzzlesAndPests() {
        assertEquals(new Rule(false, false, true, false, true), IslandRules.forIsland("dungeon", "everywhere"));
        for (String mode : List.of("kuudras_hollow", "kuudra")) {
            assertEquals(new Rule(false, false, true, true, true), IslandRules.forIsland(mode, "everywhere"));
        }
        assertEquals(new Rule(true, false, true, true, true), IslandRules.forIsland("garden", "everywhere"));
    }
}
