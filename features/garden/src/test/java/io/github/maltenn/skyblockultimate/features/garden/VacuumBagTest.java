package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.Map;
import java.util.Optional;

class VacuumBagTest {
    private final VacuumBag bag = new VacuumBag();

    @Test
    void prefersHeldThenItsUuidEvenWhenMovedOrEmptied() {
        var small = VacuumReadTest.bag("one", 12);
        var large = VacuumReadTest.bag("two", 47);
        bag.inventory(Map.of(1, small, 2, large));
        assertEquals(47, bag.pests().orElseThrow());
        bag.held(Optional.of(small));
        bag.inventory(Map.of(9, large, 3, small));
        assertEquals(12, bag.pests().orElseThrow());
        bag.held(Optional.empty());
        assertEquals(12, bag.pests().orElseThrow());
        bag.inventory(Map.of(9, large, 8, VacuumReadTest.bag("one", 0)));
        assertEquals(0, bag.pests().orElseThrow());
        bag.inventory(Map.of());
        assertTrue(bag.away());
        assertEquals(0, bag.pests().orElseThrow());
        bag.inventory(Map.of(1, large));
        assertFalse(bag.away());
        assertEquals(47, bag.pests().orElseThrow());
        bag.clear();
        assertTrue(bag.pests().isEmpty());
    }

    @Test
    void switchingToolsNeverRollsBackToAnOlderSnapshot() {
        bag.inventory(Map.of(1, VacuumReadTest.bag("a", 40)));
        bag.held(Optional.of(VacuumReadTest.bag("a", 0)));
        bag.held(Optional.empty());
        assertEquals(0, bag.pests().orElseThrow());
        bag.held(Optional.of(VacuumReadTest.item("SKYMART_VACUUM", "", "a")));
        assertTrue(bag.pests().isEmpty());
    }

    @Test
    void remembersByIdWithoutUuidButMissingLoreIsUnknown() {
        bag.held(Optional.of(VacuumReadTest.bag(null, 18)));
        bag.held(Optional.empty());
        assertEquals(18, bag.pests().orElseThrow());
        bag.inventory(Map.of(1, VacuumReadTest.bag(null, 9),
                2, VacuumReadTest.item("HOOVERIUS", "", null, "Vacuum Bag: 444 Pests")));
        assertEquals(9, bag.pests().orElseThrow());
        bag.inventory(Map.of(1, VacuumReadTest.item("SKYMART_VACUUM", "", null)));
        assertTrue(bag.pests().isEmpty());
    }
}
