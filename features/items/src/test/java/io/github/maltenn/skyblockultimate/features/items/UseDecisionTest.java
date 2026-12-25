package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.UseDecision.Limits;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UseDecisionTest {
    private static final Limits DEFAULT = new Limits(1_000_000, true, "legendary");
    private static final Set<String> LOCKS = Set.of("DRAUGHT", "BLADE");
    private static final SkyblockItem BLADE = ItemReader.read(Map.of("id", "BLADE"), "Silver Blade",
            List.of("LEGENDARY SWORD"), 1).orElseThrow();
    private static final SkyblockItem STACK = drink("LEGENDARY");

    private static SkyblockItem drink(String rarity) {
        return ItemReader.read(Map.of("id", "DRAUGHT"), "Strong Drink",
                List.of("Right-click to drink!", rarity), 10).orElseThrow();
    }

    private static Optional<String> check(SkyblockItem item, double value, Limits limits) {
        return UseDecision.reason(item, value, limits, Set.of(), Set.of(), Set.of());
    }

    @Test
    void allowOverridesLockPriceAndProtect() {
        for (String entry : List.of("Draught", "Other, STRONG Drink")) {
            assertTrue(UseDecision.reason(STACK, 2_000_000, DEFAULT, LOCKS, NameList.parse(entry),
                    Set.of("draught")).isEmpty());
        }
    }

    @Test
    void lockAppliesOnlyToConsumablesAndListedItems() {
        assertEquals(Optional.of("locked"), UseDecision.reason(STACK, 1, DEFAULT, LOCKS, Set.of(), Set.of()));
        assertTrue(UseDecision.reason(BLADE, 5_000_000, DEFAULT, LOCKS, Set.of(), Set.of()).isEmpty());
        assertEquals(Optional.of("locked"), UseDecision.reason(BLADE, -1, DEFAULT, LOCKS, Set.of(), Set.of("blade")));
    }

    @Test
    void thresholdIsInclusivePerUnitEvenForTen() {
        assertEquals(10, STACK.count());
        assertEquals(Optional.of("worth about 1M coins"), check(STACK, 1_000_000, DEFAULT));
        assertTrue(check(STACK, 999_999, DEFAULT).isEmpty());
        assertTrue(check(STACK, 0, new Limits(0, false, "off")).isPresent());
    }

    @Test
    void protectOverridesHintThresholdAndUnknownSwitch() {
        var limits = new Limits(1_000_000, false, "legendary");
        var protect = NameList.parse("OTHER, Silver BLADE");
        assertEquals(Optional.of("worth about 10 coins"),
                UseDecision.reason(BLADE, 10, limits, Set.of(), Set.of(), protect));
        assertEquals(Optional.of("price unknown"),
                UseDecision.reason(BLADE, -1, limits, Set.of(), Set.of(), protect));
    }

    @Test
    void growingItemsAskWhateverTheirPrice() {
        var truffle = ItemReader.read(Map.of("id", "DARK_CACAO_TRUFFLE"), "Dark Cacao Truffle",
                List.of("RARE"), 1).orElseThrow();
        assertEquals(Optional.of("still growing"), check(truffle, 50_000, DEFAULT));
        assertEquals(Optional.of("still growing"), check(truffle, -1, DEFAULT));
        assertTrue(check(truffle, 50_000, new Limits(1_000_000, true, "legendary", false)).isEmpty());
        assertTrue(UseDecision.reason(truffle, 50_000, DEFAULT, Set.of(), NameList.parse("dark_cacao_truffle"),
                Set.of()).isEmpty());
        var refined = ItemReader.read(Map.of("id", "REFINED_DARK_CACAO_TRUFFLE"), "Refined Dark Cacao Truffle",
                List.of("EPIC"), 1).orElseThrow();
        assertTrue(check(refined, 50_000, DEFAULT).isEmpty());
    }

    @Test
    void rarityFallbackOnlyForUnknownPrices() {
        for (String rarity : List.of("MYTHIC", "LEGENDARY", "")) {
            assertEquals(Optional.of("price unknown"), check(drink(rarity), -1, DEFAULT));
        }
        assertTrue(check(drink("EPIC"), -1, DEFAULT).isEmpty());
        assertTrue(check(drink("EPIC"), -1, new Limits(1, true, "off")).isPresent());
        assertTrue(check(STACK, -1, new Limits(1, false, "legendary")).isEmpty());
    }
}
