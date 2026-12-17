package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class SprayAdviceTest {
    @Test
    void choosesTargetAndChecksCurrentPlot() {
        var prices = new FixedPrices().bazaar("COMPOST", 420, 400);
        var advice = SprayAdvice.advise("farming", "Melon", "Wheat, Carrot", prices).orElseThrow();
        assertEquals("Compost", advice.material());
        assertEquals("Earthworm", advice.pest());
        assertEquals("Mosquito, Earthworm", advice.pests());
        assertEquals(420, advice.price().orElseThrow());
        assertEquals("ok", advice.state("Compost"));
        assertEquals("wrong", advice.state("Dung"));
        assertEquals("none", advice.state(""));
        assertEquals("Dung", SprayAdvice.advise("farming", "", "Wheat, Carrot", prices).orElseThrow().material());
        assertEquals("Fly", SprayAdvice.advise("contest", "Melon", "Wheat, Carrot", prices).orElseThrow().pest());
        assertEquals("Tasty Cheese", SprayAdvice.advise("Mite", "", "", prices).orElseThrow().material());
    }
}
