package io.github.maltenn.skyblockultimate.core.party;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PartyRequestGateTest {
    private long now;
    private final PartyRequestGate gate = new PartyRequestGate(() -> Instant.ofEpochMilli(now));

    private void send() {
        assertTrue(gate.due());
        assertFalse(gate.due());
        gate.sent();
    }

    @Test void burst() {
        gate.request();
        send();
        for (int i = 0; i < 10; i++) {
            gate.request();
            assertFalse(gate.due());
            now += 500;
        }
        send();
        now += 5000;
        assertFalse(gate.due());
    }

    @Test void retryOnce() {
        gate.request();
        send();
        gate.error("RATE_LIMITED");
        assertFalse(gate.due());
        now = 5000;
        send();
        gate.error("RATE_LIMITED");
        now += 5000;
        assertFalse(gate.due());
    }

    @Test void disabled() {
        gate.error("DISABLED");
        assertFalse(gate.available());
        assertFalse(gate.request());
        gate.reset();
        assertTrue(gate.request());
        send();
    }

    @Test void rollingLimit() {
        for (int i = 0; i < 6; i++) {
            gate.request();
            send();
            now += 5000;
        }
        gate.request();
        now = 59999;
        assertFalse(gate.due());
        now++;
        send();
    }
}
