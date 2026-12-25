package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SimpleEventBusTest {
    private static final Id OWNER = Id.of("test.feature");

    private record Ping() implements Event {
    }

    private final List<String> log = new ArrayList<>();
    private SimpleEventBus bus;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        bus = new SimpleEventBus(thread, (owner, during, error) -> log.add("error " + owner));
    }

    private Subscription on(EventPriority priority, String name) {
        return bus.subscribe(OWNER, Ping.class, priority, e -> log.add(name));
    }

    @Test
    void priorityFirstThenTheOrderTheyCame() {
        EventPriority[] order = EventPriority.values();
        for (int round = 0; round < 2; round++) {
            for (int i = order.length - 1; i >= 0; i--) {
                on(order[i], i + "." + round);
            }
        }
        List<String> expected = new ArrayList<>();
        for (int i = 0; i < order.length; i++) {
            expected.add(i + ".0");
            expected.add(i + ".1");
        }
        bus.post(new Ping());
        assertEquals(expected, log);
    }

    @Test
    void closingAndSubscribingDuringAnEventIsSafe() {
        List<Subscription> later = new ArrayList<>();
        bus.subscribe(OWNER, Ping.class, EventPriority.values()[0], e -> {
            log.add("first");
            later.forEach(Subscription::close);
            later.clear();
            later.add(on(EventPriority.values()[0], "added"));
        });
        later.add(on(EventPriority.values()[0], "closed"));
        bus.post(new Ping());
        assertEquals(List.of("first"), log);
        later.getFirst().close();
        later.getFirst().close();
        assertEquals(List.of("first"), log);
    }

    @Test
    void nobodyLeftMeansNobodyIsAsked() {
        Subscription only = on(EventPriority.values()[0], "only");
        only.close();
        bus.post(new Ping());
        assertFalse(bus.hasSubscribers(Ping.class));
        assertEquals(0, bus.subscribers(Ping.class));
        on(EventPriority.values()[0], "again");
        assertEquals(1, bus.subscribers(Ping.class));
        bus.post(new Ping());
        assertEquals(List.of("again"), log);
    }
}
