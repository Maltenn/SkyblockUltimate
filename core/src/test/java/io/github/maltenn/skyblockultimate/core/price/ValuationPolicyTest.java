package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ValuationPolicyTest {
    @Test
    void followsProfilesAcrossTransfersAndOverrides() {
        for (String mode : new String[]{"Ironman", "Stranded", "Bingo"}) {
            var policy = new ValuationPolicy();
            var first = Optional.of("first");
            Optional<String> absent = Optional.empty();
            assertTrue(policy.update("auto", first, absent, false).isEmpty());
            assertEquals(Valuation.MARKET, policy.current());
            assertEquals("profile", policy.update("auto", first, Optional.of(mode), true).orElseThrow());
            assertTrue(policy.update("auto", absent, absent, false).isEmpty());
            assertTrue(policy.update("auto", first, absent, false).isEmpty());
            assertEquals(Valuation.NPC, policy.current());
            assertEquals("setting", policy.update("market", first, absent, false).orElseThrow());
            assertEquals(Valuation.MARKET, policy.current());
            assertEquals("setting", policy.update("auto", first, absent, false).orElseThrow());
            assertEquals("profile", policy.update("auto", Optional.of("second"), absent, false).orElseThrow());
            assertEquals(Valuation.MARKET, policy.current());
            assertEquals("profile", policy.update("auto", first, Optional.of(mode), true).orElseThrow());
            assertTrue(policy.update("npc", first, absent, true).isEmpty());
            assertEquals(Valuation.NPC, policy.current());
            policy.update("auto", first, absent, true);
            assertEquals(Valuation.MARKET, policy.current());
        }
    }
}
