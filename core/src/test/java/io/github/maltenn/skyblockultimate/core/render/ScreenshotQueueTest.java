package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
class ScreenshotQueueTest {
    private static final Path FILE = Path.of("picture.png");

    @Test void busyThenFreeOffClient() throws Exception {
        var client = Thread.currentThread();
        var calls = new AtomicInteger();
        try (var queue = new ScreenshotQueue(file -> {
            assertNotSame(client, Thread.currentThread());
            return calls.incrementAndGet() == 3;
        })) {
            assertTrue(queue.saved(queue.begin(), FILE).get());
            assertEquals(3, calls.get());
        }
    }

    @Test void busyGivesUp() throws Exception {
        var calls = new AtomicInteger();
        try (var queue = new ScreenshotQueue(file -> calls.incrementAndGet() > 4)) {
            assertFalse(queue.saved(queue.begin(), FILE).get());
            assertEquals(4, calls.get());
        }
    }

    @Test void newestPressWinsEvenWhenSavesFinishOutOfOrder() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var files = new ArrayList<Path>();
        try (var queue = new ScreenshotQueue(file -> {
            files.add(file);
            started.countDown();
            release.await();
            return !file.equals(FILE);
        })) {
            var first = queue.saved(queue.begin(), FILE);
            assertTrue(started.await(2, TimeUnit.SECONDS));
            long late = queue.begin();
            var skipped = queue.saved(queue.begin(), Path.of("skip"));
            var last = queue.saved(queue.begin(), Path.of("last"));
            assertFalse(queue.saved(late, FILE).get());
            release.countDown();
            assertFalse(first.get());
            assertFalse(skipped.get());
            assertTrue(last.get());
            assertEquals(java.util.List.of(FILE, Path.of("last")), files);
        }
    }

    @Test void closeInterruptsWorkerAndRejectsPendingAndFutureWork() throws Exception {
        var started = new CountDownLatch(1);
        var queue = new ScreenshotQueue(file -> {
            started.countDown();
            new CountDownLatch(1).await();
            return true;
        });
        var first = queue.saved(queue.begin(), FILE);
        assertTrue(started.await(2, TimeUnit.SECONDS));
        var pending = queue.saved(queue.begin(), FILE);
        queue.close();
        assertFalse(first.get());
        assertFalse(pending.get());
        assertFalse(queue.saved(queue.begin(), FILE).get());
    }

    @Test void hugePictureOutOfMemoryAnswersAndKeepsTheWorker() throws Exception {
        try (var queue = new ScreenshotQueue(file -> {
            if (file.equals(FILE)) throw new OutOfMemoryError("test");
            return true;
        })) {
            assertFalse(queue.saved(queue.begin(), FILE).get());
            assertTrue(queue.saved(queue.begin(), Path.of("next")).get());
        }
    }
}
