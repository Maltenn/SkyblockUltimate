package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TickSchedulerTest {
    private final List<String> log = new ArrayList<>();
    private final TickScheduler ticks = scheduler();
    private final Scheduler schedule = ticks.scopedTo(Id.of("test"));

    private TickScheduler scheduler() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        return new TickScheduler(thread, (owner, during, error) -> log.add(owner + " " + error.getMessage()));
    }

    private void run(int count) {
        for (int i = 0; i < count; i++) {
            ticks.tick();
        }
    }

    @Test
    void aTaskThatFailsIsReportedAndTheOthersAndItsNextTurnStillCome() {
        schedule.every(2, () -> {
            throw new IllegalStateException("broken");
        });
        schedule.after(2, () -> log.add("once"));
        run(4);
        assertEquals(List.of("test broken", "once", "test broken"), log);
        assertEquals(1, ticks.pending());
    }

    @Test
    void aTaskMayCancelItselfOrTheNextOneAndStartOthers() {
        Subscription[] tasks = new Subscription[2];
        tasks[0] = schedule.every(1, () -> {
            log.add("first");
            tasks[0].close();
            tasks[1].close();
            schedule.after(1, () -> log.add("started"));
        });
        tasks[1] = schedule.every(1, () -> log.add("cancelled"));
        run(1);
        assertEquals(List.of("first"), log);
        run(3);
        assertEquals(List.of("first", "started"), log);
        assertEquals(0, ticks.pending());
        assertThrows(IllegalArgumentException.class, () -> schedule.after(0, () -> { }));
        assertThrows(IllegalArgumentException.class, () -> schedule.every(-1, () -> { }));
    }
}
