package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataServiceTest {
    @TempDir
    Path cache;

    @Test
    void optionalModStatusCannotBreakTheDataLine() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        DataRepoClient client = new DataRepoClient(
                new DataRepoClient.Config(URI.create("https://github.com/test/data/releases"), cache, true),
                (uri, etag, max) -> { throw new AssertionError("unexpected fetch"); },
                new SignatureVerifier(List.of()));
        DataService service = new DataService(client, thread, Runnable::run, new TestClock(),
                ModVersion.parse("0.1.0"), DataService.DEFAULT_INTERVAL, ignored -> {});
        String base = service.status();
        service.statusPart(() -> "current");
        assertEquals(base + ", mod: current", service.status());
        service.statusPart(() -> { throw new IllegalStateException(); });
        assertEquals(base + ", mod: unavailable", service.status());
    }

    /** A clock the test moves by hand. */
    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-14T12:00:00Z");

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void refreshesOnTheWorkerAtTheIntervalAndAppliesOnTheClientThread() throws IOException {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        List<Runnable> worker = new ArrayList<>();
        List<URI> fetched = new ArrayList<>();
        DataRepoClient client = new DataRepoClient(
                new DataRepoClient.Config(URI.create("https://github.com/test/data/releases"), cache, true),
                (uri, etag, max) -> {
                    fetched.add(uri);
                    throw new IOException("offline");
                },
                new SignatureVerifier(List.of()));
        TestClock clock = new TestClock();
        List<RemoteDirectives> applied = new ArrayList<>();
        DataService service = new DataService(client, thread, worker::add, clock, ModVersion.parse("0.1.0"),
                Duration.ofMinutes(10), applied::add);

        service.start(BundledData.load());
        assertEquals(1, applied.size());

        service.tick();
        assertEquals(1, worker.size(), "first refresh is due at once");
        service.tick();
        assertEquals(1, worker.size(), "no second refresh while one runs");
        worker.get(0).run();
        assertEquals(1, fetched.size());
        service.tick();
        assertTrue(service.status().contains("failed: IOException: offline"), service.status());
        assertEquals(GameData.Origin.BUNDLED, service.data().origin(), "offline keeps the bundled data");

        clock.now = clock.now.plus(Duration.ofMinutes(9));
        service.tick();
        assertEquals(1, worker.size());
        clock.now = clock.now.plus(Duration.ofMinutes(1));
        service.tick();
        assertEquals(2, worker.size());
    }
}
