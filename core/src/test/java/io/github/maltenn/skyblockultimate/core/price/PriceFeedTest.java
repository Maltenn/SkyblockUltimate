package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceFeedTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

    @TempDir
    Path dir;

    @Test
    void scheduleTracksCacheDownloadFailureAndRecovery() throws IOException {
        var now = new AtomicReference<>(NOW);
        Clock clock = ((java.time.InstantSource) now::get).withZone(ZoneOffset.UTC);
        var jobs = new ArrayDeque<Runnable>();
        Path cache = Files.writeString(dir.resolve("cache"), "old");
        Files.setLastModifiedTime(cache, FileTime.from(NOW.minusSeconds(200)));
        DataFetcher fetcher = (uri, etag, max) -> {
            if (now.get().equals(NOW.plusSeconds(400))) throw new IOException("offline");
            return new DataFetcher.Response(200, new byte[]{1}, Optional.empty());
        };
        var feed = new PriceFeed<>("test", URI.create("https://example.com"), fetcher, bytes -> "ok",
                "", cache, jobs::add, clock, Duration.ofMinutes(5), Duration.ofMinutes(1), 1000);
        assertEquals(Optional.empty(), feed.schedule());
        feed.tick(true);
        assertEquals(Optional.empty(), feed.schedule());
        jobs.remove().run();
        assertEquals(Optional.of(new Refresh(NOW.plusSeconds(100), false, false)), feed.schedule());

        now.set(NOW.plusSeconds(100));
        feed.tick(false);
        assertEquals(0, jobs.size());
        feed.tick(true);
        assertEquals(Optional.of(new Refresh(now.get(), true, false)), feed.schedule());
        jobs.remove().run();
        assertEquals(Optional.of(new Refresh(NOW.plusSeconds(400), false, false)), feed.schedule());
        feed.takeChanged();

        now.set(NOW.plusSeconds(400));
        feed.tick(true);
        jobs.remove().run();
        assertEquals(Optional.of(new Refresh(NOW.plusSeconds(460), false, true)), feed.schedule());
        assertEquals(false, feed.takeChanged());
        now.set(NOW.plusSeconds(460));
        feed.tick(true);
        assertEquals(Optional.of(new Refresh(now.get(), true, true)), feed.schedule());
        jobs.remove().run();
        assertEquals(Optional.of(new Refresh(NOW.plusSeconds(760), false, false)), feed.schedule());
    }

    private PriceFeed<String> feed(Path cache) {
        DataFetcher fetcher = (uri, etag, max) ->
                new DataFetcher.Response(200, "fresh".getBytes(StandardCharsets.UTF_8), Optional.empty());
        return new PriceFeed<>("test", URI.create("https://example.com"), fetcher,
                body -> new String(body, StandardCharsets.UTF_8), "", cache, Runnable::run,
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofMinutes(5), Duration.ofMinutes(1), 1000);
    }

    @Test
    void pricesUpdateEvenWhenTheyCannotBeCached() throws IOException {
        var feed = feed(Files.writeString(dir.resolve("a-file"), "x").resolve("prices.json"));
        feed.tick(true);
        feed.tick(true);
        assertEquals("fresh", feed.table());
        assertEquals(Optional.of(NOW), feed.updated());
    }

    @Test
    void theAgeIsThatOfThePricesNotOfTheDownload() throws IOException {
        Path cache = Files.writeString(dir.resolve("prices.json"), "old");
        Files.setLastModifiedTime(cache, FileTime.from(NOW.minusSeconds(600)));
        var feed = feed(cache);
        feed.published(body -> Optional.of(NOW.minus(Duration.ofHours(body.length)))); // "old" 3 h, "fresh" 5 h
        feed.tick(true);
        assertEquals(Optional.of(NOW.minus(Duration.ofHours(3))), feed.updated());
        feed.tick(true);
        assertEquals("fresh", feed.table());
        assertEquals(Optional.of(NOW.minus(Duration.ofHours(5))), feed.updated());
        assertEquals(true, feed.status().endsWith("prices 5h old"));
        assertEquals(Optional.of(new Refresh(NOW.plusSeconds(300), false, false)), feed.schedule());
    }

    @Test
    void aStampFromTheFutureCountsAsNow() {
        var feed = feed(dir.resolve("prices.json"));
        feed.published(body -> Optional.of(NOW.plusSeconds(60)));
        feed.tick(true);
        feed.tick(true);
        assertEquals(Optional.of(NOW), feed.updated());
    }

    @Test
    void aCacheFromTheFutureIsRefreshedAtOnce() throws IOException {
        Path cache = Files.writeString(dir.resolve("prices.json"), "old");
        Files.setLastModifiedTime(cache, FileTime.from(NOW.plus(Duration.ofDays(400))));
        var feed = feed(cache);
        feed.tick(true);
        assertEquals("old", feed.table());
        feed.tick(true);
        assertEquals("fresh", feed.table());
    }
}
