package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.Map;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class MotesPricerTest {
    private final FixedPrices prices = new FixedPrices();
    private final MotesPricer pricer = new MotesPricer(prices);
    private final OptionalDouble listed = OptionalDouble.of(100);

    @Test
    void confirmsOnlyAgreeingInRangeObservations() {
        for (double price : new double[]{90, 90, 201, 201, 150, 115})
            assertFalse(pricer.observe("A", 1, price, listed));
        assertEquals(0, pricer.bonus());
        assertTrue(pricer.observe("A", 2, 230.5, listed));
        assertEquals(0.1525, pricer.bonus(), 1e-9);
        assertFalse(pricer.observe("A", 2, 230.5, listed));
    }

    @Test
    void unlistedBaseUsesCurrentBonusAndListWinsLater() {
        pricer.configure(false, 25);
        for (int i = 0; i < 2; i++) pricer.observe("A", 1, 115, listed);
        assertEquals(.25, pricer.bonus());
        pricer.observe("B", 2, 50, OptionalDouble.empty());
        assertEquals(25, pricer.unit("B"));
        pricer.configure(true, 0);
        assertEquals(20, pricer.unit("B"));
        prices.motes("b", 5);
        assertEquals(5, pricer.unit("B"));
        assertEquals(0, pricer.stack(RiftMotesTest.stack("B", 3, Map.of(MotesPricer.TRANSFERRED, 1))));
    }

    @Test
    void malformedInputCannotPoisonTheCache() {
        pricer.restore("bonus", "NaN");
        pricer.restore("base.B", "damaged");
        pricer.observe(null, 1, 10, null);
        pricer.observe("B", 0, 30, OptionalDouble.empty());
        pricer.observe("B", 1, Double.POSITIVE_INFINITY, OptionalDouble.empty());
        pricer.observe("", -1, -5, listed);
        pricer.configure(true, Double.NaN);
        assertEquals(0, pricer.stack(null));
        assertEquals(0, pricer.unit(null));
        assertEquals(0, pricer.unit("B"));
        assertEquals(0, pricer.bonus());
    }
}
