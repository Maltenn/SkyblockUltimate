package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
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

    @Test
    void aVisitDoesNotChangeWhatThePlayersOwnProfileCounts() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var values = new ValueRegistry(thread);
        values.publish(SkyblockValues.PROFILE_ID).set("mine");
        var mode = values.publish(SkyblockValues.PROFILE_MODE);
        var guest = values.publish(SkyblockValues.GUEST);
        var policy = new ValuationPolicy();
        mode.set("Ironman");
        guest.set(false);
        policy.update("auto", values);
        assertEquals(Valuation.NPC, policy.current());
        // The sidebar of a visit does not show the visitor's mode.
        mode.clear();
        guest.set(true);
        assertTrue(policy.update("auto", values).isEmpty());
        assertEquals(Valuation.NPC, policy.current());

        // Back home, and on to a profile of the usual kind.
        guest.set(false);
        policy.update("auto", values);
        assertEquals(Valuation.MARKET, policy.current());
        // What a visit shows is the host's.
        mode.set("Ironman");
        guest.set(true);
        assertTrue(policy.update("auto", values).isEmpty());
        assertEquals(Valuation.MARKET, policy.current());
    }
}
