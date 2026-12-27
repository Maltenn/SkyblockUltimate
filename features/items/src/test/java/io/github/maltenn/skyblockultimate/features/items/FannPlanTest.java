package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class FannPlanTest {
    private final FixedPrices prices = new FixedPrices();

    private FannPlan turbo(String type, double exp) {
        var pet = new PetInfo(type, Rarity.LEGENDARY, OptionalInt.empty(), exp, Optional.empty(), Optional.empty());
        return FannPlan.calculate(new FannOffer("Turbo!", Optional.of(new FannOffer.Pet(pet, Optional.empty())),
                2.5e6, 2.5e6, 3e6, 500), prices, .01);
    }

    @Test
    void ratesWithUnknownPetOrPrice() {
        var light = FannPlan.calculate(new FannOffer("Light", Optional.empty(), 250000, 250000, 200000, 0), prices, .01);
        assertEquals(0.8, light.coinsPerXp());
        assertEquals(0, light.level());
        assertTrue(light.net().isEmpty());
        var turbo = turbo("BEE", 0);
        assertEquals(1.2, turbo.coinsPerXp());
        assertEquals(5000, turbo.xpPerBit());
        assertTrue(turbo.net().isEmpty());
        assertEquals(new PetLeveling("BEE", Rarity.LEGENDARY).levelAt(2.5e6).level(), turbo.level());
    }

    @Test
    void capsLimitBothRatiosAndResale() {
        for (String type : List.of("BEE", "GOLDEN_DRAGON")) {
            int cap = type.equals("BEE") ? 100 : 200;
            int max = new PetLeveling(type, Rarity.LEGENDARY).totalFor(cap);
            prices.lowestBin(type + ";4", 1e6).lowestBin(type + ";4+" + cap, 45e6);
            var plan = turbo(type, max - 500000);
            assertEquals(cap, plan.level());
            assertEquals(500000, plan.useful());
            assertEquals(2e6, plan.wasted());
            assertEquals(6, plan.coinsPerXp());
            assertEquals(1000, plan.xpPerBit());
            assertEquals(42.65e6 * 500000 / max - 3e6, plan.net().orElseThrow(), 1e-6);
            assertTrue(plan.rough());
            var maxed = turbo(type, max);
            assertEquals(0, maxed.useful());
            assertEquals(0, maxed.coinsPerXp());
            assertEquals(0, maxed.xpPerBit());
            assertTrue(maxed.net().isEmpty());
        }
    }

    @Test
    void negativeMarketRateIncreasesTheLoss() {
        prices.lowestBin("BEE;4", 50e6).averageBin("BEE;4+100", 45e6, 0);
        var plan = turbo("BEE", 0);
        assertFalse(plan.rough());
        assertTrue(plan.net().orElseThrow() < -3e6);
    }
}
