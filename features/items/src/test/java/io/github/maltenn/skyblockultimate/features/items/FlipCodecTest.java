package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class FlipCodecTest {
    @Test
    void roundTrip() {
        var ledger = new FlipLedger();
        String item = "Coal\t+\n%";
        ledger.lots.add(new FlipLedger.Lot(item, 2, 3.5, 100, true));
        ledger.orders.add(new FlipLedger.Open(false, item, 2, 0, 1, 5, 80));
        ledger.totals.put(item, new FlipLedger.ItemResult(item, 3, 15, 12, .25));
        ledger.readRate = .011;
        ledger.unsure = true;
        String encoded = FlipCodec.encode(ledger);
        var next = FlipCodec.decode(encoded);
        assertEquals(ledger.lots, next.lots);
        assertEquals(ledger.orders, next.orders);
        assertEquals(ledger.totals, next.totals);
        assertEquals(encoded, FlipCodec.encode(next));
        assertTrue(next.session.isEmpty());
    }

    @Test
    void damage() {
        String good = "\nlot\tClay\t5\t30\t100\tfalse\textra";
        for (var input : List.of("", "wrong" + good)) assertTrue(FlipCodec.decode(input).lots.isEmpty());
        for (var row : List.of("lot", "lot\tA\t-1\t4\t0\ttrue", "lot\tA\t1\tNaN\t0\tfalse",
                "lot\tA\t1\tInfinity\t0\ttrue", "open\t%")) {
            var ledger = FlipCodec.decode("flip1\n" + row + good);
            assertEquals(List.of(new FlipLedger.Lot("Clay", 5, 30, 100, false)), ledger.lots);
        }
    }
}
