package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceFeedTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

    @TempDir
    Path dir;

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
