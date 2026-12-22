package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
class FortuneAdviceTest {
    @Test void rankOnlyKnownPrices() {
        var tier = new FortuneSnapshot.Anita(12, 4, "2 Gold", 100);
        var plot = OptionalDouble.of(1_200_000);
        var tickets = OptionalDouble.of(20_000);
        var options = FortuneAdvice.rank(3, 12, plot, tier, tickets);
        assertEquals("Plot +3", options.getFirst().step());
        assertEquals(400_000, options.getFirst().per());
        assertEquals(500_000, options.getLast().per());
        assertEquals("2 Gold, 100 tickets", options.getLast().cost());
        assertEquals("Plot", FortuneAdvice.rank(3, 12, OptionalDouble.empty(), tier, tickets).getLast().label());
        assertTrue(FortuneAdvice.rank(3, 12, plot, tier, OptionalDouble.empty()).getLast().coins().isEmpty());
        assertTrue(FortuneAdvice.rank(3, 0, OptionalDouble.empty(), null, tickets).isEmpty());
    }
}
