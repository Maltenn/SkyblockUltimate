package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** A mayor change in the middle of a stretch: two rates, one reading. */
class ExpShareRebaseTest {
    private static List<PetInfo> pet(double exp) {
        return List.of(new PetInfo("LION", Rarity.LEGENDARY, OptionalInt.empty(), exp, Optional.empty(),
                Optional.empty()));
    }

    @Test void theOldRateStaysWithTheXpItWasMeasuredFor() {
        var meter = new ExpShareMeter();
        String key = ExpShareMeter.key(pet(0).getFirst());
        meter.look(pet(1_000), 0);
        meter.expect(key, 4_000);
        assertEquals(3_000, meter.now(key, 0.5).orElseThrow(), 1e-6);
        meter.rebase(0.5);
        assertEquals(3_000, meter.now(key, 1).orElseThrow(), 1e-6, "nothing jumps at the change");
        meter.expect(key, 1_000);
        assertEquals(4_000, meter.now(key, 1).orElseThrow(), 1e-6);
        assertTrue(meter.look(pet(9_000), 10).isEmpty(), "a mixed stretch teaches nothing");
        meter.expect(key, 4_000);
        assertEquals(List.of(0.5), meter.look(pet(11_000), 20));
    }
}
