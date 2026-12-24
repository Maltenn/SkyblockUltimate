package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

class CollectWatchTest {
    private final XpRates rates = new XpRates();
    private final CollectWatch watch = new CollectWatch(rates, 2500);

    private MinionStorageReading reading(String name, int tier, long a, long b) {
        return new MinionStorageReading(name, tier, Map.of("A", a, "B", b), a + b,
                OptionalLong.empty(), OptionalDouble.empty());
    }

    private void collect(long a, long b) {
        watch.onReading(reading("Clay Minion", 1, 64, 64), 0);
        watch.onReading(reading("Clay Minion", 1, a, b), 100);
    }

    @Test
    void sumsMatchingGainsOnce() {
        collect(32, 64);
        watch.onXp("Mining", 100, 120);
        watch.onXp("Fishing", 2, 200);
        watch.onXp("Fishing", 4, 2600);
        assertTrue(watch.settle(2600).isEmpty());
        assertEquals(new CollectWatch.Sample("A", "Fishing", 32, 6), watch.settle(2601).orElseThrow());
        assertTrue(watch.settle(3000).isEmpty());
    }

    @Test
    void lateXpAndProductionAreIgnored() {
        collect(0, 64);
        watch.onXp("Fishing", 1, 2601);
        assertTrue(watch.settle(3000).isEmpty());
        collect(70, 64);
        watch.onXp("Fishing", 1, 200);
        assertTrue(watch.settle(3000).isEmpty());
    }

    @Test
    void subtractsOnlyKnownContribution() {
        collect(60, 62);
        watch.onXp("Fishing", 10, 200);
        assertTrue(watch.settle(3000).isEmpty());
        rates.learn("A", "Fishing", 1, 2);
        collect(60, 64);
        watch.onReading(reading("Clay Minion", 1, 60, 62), 150);
        watch.onXp("Fishing", 10, 200);
        assertEquals(new CollectWatch.Sample("B", "Fishing", 2, 2), watch.settle(3000).orElseThrow());
    }

    @Test
    void itemsOfAnotherSkillOrWithoutXpLeaveTheGainToTheRest() {
        watch.onReading(new MinionStorageReading("Sugar Cane Minion", 1, Map.of("SUGAR_CANE", 50L, "ENCHANTED_SUGAR", 2L,
                "GLASS", 1L), 53, OptionalLong.empty(), OptionalDouble.empty()), 0);
        watch.onReading(new MinionStorageReading("Sugar Cane Minion", 1, Map.of(), 0,
                OptionalLong.empty(), OptionalDouble.empty()), 100);
        watch.onXp("Alchemy", 40, 150);
        watch.onXp("Farming", 10, 200);
        assertEquals(new CollectWatch.Sample("SUGAR_CANE", "Farming", 50, 10), watch.settle(3000).orElseThrow());
    }

    @Test
    void changingNameTierOrClosingDropsPending() {
        for (var next : new MinionStorageReading[]{null, reading("Fishing Minion", 1, 0, 0),
                reading("Clay Minion", 2, 0, 0)}) {
            collect(0, 64);
            watch.onXp("Fishing", 5, 120);
            watch.onReading(next, 200);
            assertTrue(watch.settle(3000).isEmpty());
        }
    }

    @Test
    void unknownCategoryRequiresASingleSkill() {
        watch.onReading(reading("New Minion", 1, 2, 0), 0);
        watch.onReading(reading("New Minion", 1, 1, 0), 10);
        watch.onXp("Mining", 3, 100);
        watch.onXp("Combat", 1, 200);
        assertTrue(watch.settle(3000).isEmpty());
        watch.onReading(reading("New Minion", 1, 0, 0), 3100);
        watch.onXp("Combat", 1, 3200);
        assertEquals("Combat", watch.settle(6000).orElseThrow().skill());
    }
}
