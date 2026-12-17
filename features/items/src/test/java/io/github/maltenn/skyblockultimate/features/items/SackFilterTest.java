package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SackFilterTest {
    @Test
    void combinedTerms() {
        var e = new SackBook.Entry("ORE_1", "Rich Coal", Optional.of("ORE_1"), "mining_sack", 99,
                OptionalLong.of(99), false, SackBook.Certainty.EXACT, 1);
        for (String yes : List.of("", "Rich ore", "-gold", ">1m", "full", "sack:mining",
                "COAL -iron >=1200k <1b full sack:mining")) assertTrue(new SackFilter(yes).matches(e, 1.2e6), yes);
        for (String no : List.of("-rich", "gold", "sack:fishing", "<=500k", ">1.2m")) {
            assertFalse(new SackFilter(no).matches(e, 1.2e6), no);
        }
        assertTrue(new SackFilter("<=500k").matches(e, 500000));
        assertFalse(new SackFilter("<500k").matches(e, Double.NaN));
    }
}
