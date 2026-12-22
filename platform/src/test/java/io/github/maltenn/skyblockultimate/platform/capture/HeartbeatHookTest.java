package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.*;

class HeartbeatHookTest {
    private final FactQueue queue = new FactQueue();
    private boolean wanted = true;

    @BeforeEach
    void start() {
        NetworkHooks.reset();
        new NetworkCapture(queue, () -> wanted);
    }

    @AfterEach
    void stop() {
        NetworkHooks.reset();
        NetworkHooks.heartbeats(null);
    }

    private List<Long> counts() {
        List<Fact> facts = new ArrayList<>();
        queue.drain(facts::add);
        return facts.stream().map(f -> ((Facts.Heartbeat) f).count()).toList();
    }

    @Test
    void oneFactPerTickWithTheNetworkArrival() throws InterruptedException {
        long before = System.nanoTime() / 1_000_000;
        NetworkHooks.serverTick(-1);
        NetworkHooks.serverTick(-2);
        long arrived = System.nanoTime() / 1_000_000;
        Thread.sleep(30);
        NetworkHooks.heartbeat(-1);
        NetworkHooks.heartbeat(-2);
        List<Fact> facts = new ArrayList<>();
        queue.drain(facts::add);
        assertEquals(2, facts.size());
        for (Fact fact : facts) {
            long at = ((Facts.Heartbeat) fact).atMillis();
            assertTrue(at >= before && at <= arrived, "stamped on arrival, not when the client got to it");
        }
    }

    @Test
    void duplicatesAreOneTickAndTheCountRunsOnUnheard() {
        NetworkHooks.heartbeat(5);
        NetworkHooks.heartbeat(5);
        NetworkHooks.heartbeat(6);
        assertEquals(List.of(1L, 2L), counts());
        wanted = false;
        NetworkHooks.heartbeat(7);
        assertEquals(List.of(), counts());
        wanted = true;
        NetworkHooks.heartbeat(8);
        assertEquals(List.of(4L), counts());
        NetworkHooks.reset();
        NetworkHooks.heartbeat(8);
        assertEquals(List.of(1L), counts());
    }

    @Test
    void aFailingListenerNeverReachesThePacketHandler() {
        NetworkHooks.heartbeats((count, at) -> {
            throw new IllegalStateException("broken");
        });
        assertDoesNotThrow(() -> NetworkHooks.heartbeat(1));
        assertDoesNotThrow(() -> NetworkHooks.heartbeat(2));
    }
}
