package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HotfPerkTest {
    @Test
    void ranksPricesAndStates() {
        var sweep = HotfPerk.read("Sweep", List.of("Level 3/50 (+1)", "Cost", " 1,331 Forest Whispers"));
        assertEquals(3, sweep.level());
        assertEquals(50, sweep.max());
        assertEquals(HotfPerk.State.UNKNOWN, sweep.state());
        assertEquals(new HotfPerk.Cost(1331, HotfCosts.WHISPERS), sweep.cost());
        assertTrue(HotfPerk.read("Sweep", List.of("Level 50")).maxed());
        var locked = HotfPerk.read("Sweep", List.of("Requires Tier 2", "Cost: 1 Token of the Forest"));
        assertEquals(HotfPerk.State.LOCKED, locked.state());
        assertEquals(new HotfPerk.Cost(1, HotfCosts.TOKEN), locked.cost());
        var ability = HotfPerk.read("Axe Toss", List.of("SELECTED!"));
        assertTrue(ability.toggle() && ability.selected());
        assertEquals(HotfPerk.State.ENABLED, ability.state());
        for (String line : List.of("Click to select!", "DISABLED")) {
            assertEquals(HotfPerk.State.DISABLED, HotfPerk.read("Axe Toss", List.of(line)).state());
        }
        for (var perk : List.of(sweep, locked, ability)) {
            assertEquals(perk, HotfPerk.restore(perk.name(), perk.saved()));
        }
        assertEquals(HotfPerk.State.UNKNOWN, HotfPerk.restore("Sweep", "junk").state());
    }
}
