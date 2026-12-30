package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.ShopPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

class ShopPatternsTest {
    @Test void examplesAndDisjointCosts() {
        var costs = List.of(BRASS, PESTS, COINS, MEDAL, ITEM);
        for (var pattern : ALL) for (String line : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(line).matches(), line);
            if (costs.contains(pattern)) for (var other : costs) {
                assertEquals(pattern == other, other.compiled().matcher(line).matches(), line);
            }
        }
        assertFalse(ITEM.compiled().matcher("2x Pork x3").matches());
        assertFalse(CLICK.compiled().matcher("Right Click to preview!").matches());
        for (String line : List.of("Bronze medal", "Gold medals x2", "Silver medal x1,500")) {
            assertTrue(MEDAL.compiled().matcher(line).matches());
            assertFalse(ITEM.compiled().matcher(line).matches());
        }
        assertFalse(TOTAL.compiled().matcher("Gold medal x2").matches());
        for (String gap : List.of("  ", " \uE018 ")) {
            assertTrue(BRASS.compiled().matcher("250" + gap + "Brass").matches());
            assertTrue(PESTS.compiled().matcher("40" + gap + "Pests").matches());
            assertTrue(COINS.compiled().matcher("1" + gap + "Coin").matches());
        }
        // A category of two pages says so in front (SkyHanni 901c2b2).
        assertEquals("Farming Essentials", ShopRead.kind("(1/2) SkyMart Farming Essentials").orElseThrow().page());
        assertEquals("Farming Essentials 2", ShopRead.kind("(2/2) SkyMart Farming Essentials").orElseThrow().page());
        assertEquals("Pests", ShopRead.kind("SkyMart Pests").orElseThrow().page());
        for (String s : List.of("SkyMart", "Anita's Shop", "Pesthunter")) assertTrue(ShopRead.kind(s).isEmpty());
    }
}
