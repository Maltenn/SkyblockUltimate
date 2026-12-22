package io.github.maltenn.skyblockultimate.core.presence;

import static io.github.maltenn.skyblockultimate.core.presence.PresenceMachine.Kind.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PresenceMachineTest {
    private static final long S = 1_000_000_000L;
    private final PresenceMachine machine = new PresenceMachine();

    private void start() {
        machine.want("a", 0);
        assertEquals(CONNECT, machine.next(0).kind());
        machine.connected(0);
        assertEquals("a", machine.next(0).json());
    }

    @Test void newestWinsAndReversionCostsNothing() {
        start();
        for (int i = 1; i <= 4; i++) {
            machine.want("v" + i, i*S);
            assertEquals(NONE, machine.next(i*S).kind());
        }
        assertEquals("v4", machine.next(15*S).json());
        machine.want("changed", 16*S);
        machine.want("v4", 17*S);
        assertEquals(NONE, machine.next(30*S).kind());
        machine.want("v4", 31*S);
        assertEquals(NONE, machine.next(90*S).kind());
    }

    @Test void cappedAndReset() {
        machine.want("a", 0);
        for (int t : new int[]{0,5,15,35,75,155,275,395}) {
            if (t > 0) assertEquals(NONE, machine.next(t*S-1).kind());
            assertEquals(CONNECT, machine.next(t*S).kind());
            machine.connectFailed(t*S);
        }
        machine.connected(515*S);
        machine.lost(516*S);
        assertEquals(NONE, machine.next(520*S).kind());
        assertEquals(CONNECT, machine.next(521*S).kind());
    }

    @Test void graceAndExpiry() {
        start();
        machine.release(S);
        machine.want("a", 7*S);
        assertEquals(NONE, machine.next(20*S).kind());
        machine.release(20*S);
        assertEquals(NONE, machine.next(30*S-1).kind());
        assertEquals(CLEAR, machine.next(30*S).kind());
        assertEquals(NONE, machine.next(79*S).kind());
        assertEquals(DISCONNECT, machine.next(80*S).kind());
        machine.want("a", 81*S);
        assertEquals(CONNECT, machine.next(81*S).kind());
    }

    @Test void clearRespectsGate() {
        start();
        machine.release(S);
        assertEquals(NONE, machine.next(11*S).kind());
        assertEquals(CLEAR, machine.next(15*S).kind());
        machine.want("b", 16*S);
        assertEquals(NONE, machine.next(16*S).kind());
        assertEquals(SEND, machine.next(30*S).kind());
    }
}
