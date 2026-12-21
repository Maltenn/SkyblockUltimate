package io.github.maltenn.skyblockultimate.features.items;

import java.time.Instant;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChocolateWalletTest {
    @Test
    void productionCapsAndPurchasesReset() {
        var start = Instant.EPOCH;
        var initial = new ChocolateWallet(new ChocolateRead.Factory(100, OptionalDouble.of(2.5)), start, 0);
        var wallet = initial.buy(20, 3);
        assertEquals(65, wallet.estimate(start.plusSeconds(10), 1).balance());
        assertTrue(wallet.estimate(start.plusSeconds(10), 1).extrapolated());
        assertEquals(190, wallet.estimate(start.plusSeconds(200), 1).balance());
        assertFalse(wallet.estimate(start.plusSeconds(200), 1).extrapolated());
        assertEquals(0, wallet.buy(500, 1).estimate(start, 1).balance());
        assertEquals(100, initial.estimate(start.plusSeconds(1), 0).balance());
        var flat = new ChocolateWallet(new ChocolateRead.Factory(80, OptionalDouble.empty()), start, 0);
        assertEquals(80, flat.estimate(start.plusSeconds(55), 10).balance());
        for (var reading : java.util.List.of(wallet, flat))
            assertEquals(reading, ChocolateWallet.decode(reading.encode()).orElseThrow());
        assertTrue(ChocolateWallet.decode("garbage").isEmpty());
        assertTrue(ChocolateWallet.decode(null).isEmpty());
    }
}
