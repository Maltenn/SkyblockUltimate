package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Cost;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.HashMap;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class PlotPricingTest {
    @Test void quotes() {
        var prices = new FixedPrices();
        var cost = Cost.of("Compost Bundle", 2);
        var missing = PlotPricing.read(prices, "buy", OptionalDouble.empty()).quote(cost);
        assertTrue(missing.coins().isEmpty());
        assertTrue(missing.made().isEmpty());
        prices.bazaar("COMPOST", 10, 8);
        var buy = PlotPricing.read(prices, "buy", OptionalDouble.of(5)).quote(cost);
        assertEquals(3200, buy.coins().orElseThrow());
        assertEquals(1600, buy.made().orElseThrow());
        assertTrue(buy.fallback());
        assertEquals(2560, PlotPricing.read(prices, "order", OptionalDouble.empty()).quote(cost).coins().orElseThrow());
        prices.lowestBin("ENCHANTED_COMPOST", 900);
        assertEquals("BIN", PlotPricing.read(prices, "buy", OptionalDouble.empty()).quote(cost).source());
        prices.bazaar("ENCHANTED_COMPOST", 1000, 750);
        var direct = PlotPricing.read(prices, "order", OptionalDouble.empty()).quote(cost);
        assertFalse(direct.fallback());
        assertEquals(1500, direct.coins().orElseThrow());
    }

    @Test void noCoinsWhereCompostCannotBeBought() {
        var prices = new FixedPrices().bazaar("COMPOST", 10, 8).lowestBin("ENCHANTED_COMPOST", 900)
                .valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        assertTrue(PlotPricing.read(prices, "buy", OptionalDouble.empty()).quote(Cost.of("Compost Bundle", 2)).coins().isEmpty());
    }

    @Test void changedPriceReplacesOnlyFirstPurchase() {
        var map = new HashMap<>(PlotSheetTest.capture().entries());
        var e = map.get("17");
        map.put("17", new PlotSheet.Entry(e.cell(), e.number(), e.name(), e.status(), e.group(),
                Optional.of(Cost.of("Compost", 100)), e.level(), e.levelMet()));
        var prices = new FixedPrices().bazaar("COMPOST", 10, 8).bazaar("ENCHANTED_COMPOST", 1000, 800);
        var plan = PlotPricing.read(prices, "buy", OptionalDouble.of(2)).plan(new PlotSheet(map));
        assertTrue(plan.estimated());
        assertEquals(7300, plan.remaining().orElseThrow());
        assertEquals(46000, plan.coins().orElseThrow());
        assertEquals(14600, plan.made().orElseThrow());
    }
}
