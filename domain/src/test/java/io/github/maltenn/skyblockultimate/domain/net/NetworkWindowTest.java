package io.github.maltenn.skyblockultimate.domain.net;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.domain.fact.*;

class NetworkWindowTest {
    @Test void boundariesAndCodec() {
        var w = new NetworkWindow();
        w.clientTick(0);
        w.serverTick(2, 0);
        w.serverTick(2, 10_000_000);
        w.serverTick(3, 50_000_000);
        w.gameTime(80, 60_000_000);
        w.clientTick(100_000_000);
        var n = w.close(100_000_000, 45, true, 288_000L);
        assertEquals(new Facts.Network(100, 100, 2, 50L, 50L, 2, 3, 80L, 60L, List.of(), 45, 100, 288_000L), n);
        var line = new TimedFact(1, n);
        assertEquals(line, FactCodec.decode(FactCodec.encode(line)));
        w.serverTick(3, 200_000_000);
        w.serverTick(4, 300_000_000);
        for (int i = 0; i < 50; i++) w.pong(i, 300_000_000);
        n = w.close(400_000_000, null, true);
        assertEquals(250L, n.tickGapMillis());
        assertEquals(40, n.pings().size());
        assertEquals(700L, w.close(1_000_000_000, null, true).sinceTickMillis());
        var missing = w.close(2_000_000_000L, null, false);
        assertNull(missing.defaultClockTicks());
        assertNull(missing.serverTicks());
        assertNull(missing.tickGapMillis());
        assertNull(missing.sinceTickMillis());
        w.reset();
        assertNull(w.close(0, null, true).sinceTickMillis());
    }

    @Test void sparseRecording() {
        assertEquals(new Facts.Network(42, 10, null, null, null, null, null, null, null, List.of(), null, 5),
                FactCodec.decode("""
                {"tick":1,"type":"network","fact":{"atMillis":42,"windowMillis":10,"clientGapMillis":5}}
                """).fact());
        assertEquals(new Facts.Connection(true), FactCodec.decode("""
                {"tick":1,"type":"connection","fact":{"connected":true}}
                """).fact());
    }
}
