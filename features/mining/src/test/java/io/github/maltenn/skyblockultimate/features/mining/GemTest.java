package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.mining.Gem.Tier;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Type;
import java.util.List;
import org.junit.jupiter.api.Test;

class GemTest {
    @Test
    void namesAndIds() {
        assertEquals(12, Type.values().length);
        for (Type type : Type.values()) {
            long units = 1;
            for (Tier tier : Tier.values()) {
                var hit = new Gem.Hit(type, tier);
                String name = tier.label() + " " + type.label() + " Gemstone";
                for (String prefix : List.of("", "❤ ", "☘", "❈ ")) {
                    assertEquals(hit, Gem.parse(prefix + name).orElseThrow());
                }
                assertEquals(hit, Gem.byId(Gem.id(tier, type)).orElseThrow());
                if (tier == Tier.PERFECT) assertTrue(tier.rough().isEmpty());
                else assertEquals(3 * units, hit.rough(3));
                units *= 80;
            }
        }
        assertEquals("FLAWED_JADE_GEM", Gem.id(Tier.FLAWED, Type.JADE));
    }

    @Test
    void rejectsOtherProductsAndQuotedProcs() {
        for (String text : List.of("Gemstone Powder", "Gemstone Mixture", "Rough Ruby", "Fine Blue Gemstone"))
            assertTrue(Gem.parse(text).isEmpty());
        String proc = "PRISTINE! You found Flawed Jade Gemstone x1,234!";
        assertTrue(GemProfit.PROC.compiled().matcher(proc).matches());
        assertFalse(GemProfit.PROC.compiled().matcher("[MVP+] Someone: " + proc).matches());
    }
}
