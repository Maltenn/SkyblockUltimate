package io.github.maltenn.skyblockultimate.core.diagnostics;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RecentProblemsTest {
    @Test
    void repeatsMoveToFrontAndSnapshotsStayStable() {
        var history = new RecentProblems(new AtomicLong()::incrementAndGet);
        for (int i = 0; i < 25; i++) history.add("core", "tick", "issue " + i);
        var before = history.snapshot();
        history.add("core", "tick", "issue 0");
        history.add("settings", "load", new IllegalStateException());
        assertEquals(25, history.snapshot().size());
        assertEquals(1, before.getLast().count());
        assertEquals(2, history.snapshot().get(1).count());
        assertEquals(26, history.snapshot().get(1).atMillis());
        assertEquals("issue 2", history.snapshot().getLast().message());
    }

    @Test
    void concurrentWriters() throws Exception {
        var history = new RecentProblems();
        Runnable writer = () -> {
            for (int i = 0; i < 500; i++) history.add("core", "tick", "same");
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(writer);
            pool.submit(writer).get();
            first.get();
        }
        assertEquals(1000, history.snapshot().getFirst().count());
    }
}
