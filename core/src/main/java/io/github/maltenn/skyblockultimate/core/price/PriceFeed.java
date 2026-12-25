package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * One price file that is downloaded on a background executor at a fixed interval, kept in a disk
 * cache, and offered as an immutable table. Downloads happen only while {@link #tick} is told the
 * player is on SkyBlock, so a player elsewhere costs nothing.
 *
 * @param <T> the parsed table
 */
final class PriceFeed<T> {
    interface Parser<T> {
        T parse(byte[] body) throws DataFormatException;
    }

    private final String name;
    private final URI uri;
    private final DataFetcher fetcher;
    private final Parser<T> parser;
    private final Path cacheFile;
    private final Executor background;
    private final Clock clock;
    private final Duration interval;
    private final Duration retry;
    private final int maxBytes;
    private final AtomicBoolean inFlight = new AtomicBoolean();
    private final AtomicBoolean changed = new AtomicBoolean();
    record Snapshot<T>(T table, Instant updated) {}
    private volatile Snapshot<T> snapshot;
    private volatile Refresh schedule;
    private volatile String lastResult = "not loaded yet";
    private boolean cacheLoaded;
    private Runnable beforeCache = () -> {};
    private BiConsumer<T, Instant> onDownload = (data, when) -> {};
    private Function<byte[], Optional<Instant>> published = body -> Optional.empty();

    /** Reads when the source made the file, so {@link #updated} is the age of the prices, not of the download. */
    void published(Function<byte[], Optional<Instant>> reader) {
        published = reader;
    }

    private Instant made(byte[] body, Instant received) {
        return published.apply(body).filter(when -> when.isBefore(received)).orElse(received);
    }

    /** Both hooks run in the feed's serialized background jobs, before notifying client listeners. */
    void sampling(Runnable load, BiConsumer<T, Instant> sample) {
        beforeCache = load;
        onDownload = sample;
    }

    PriceFeed(String name, URI uri, DataFetcher fetcher, Parser<T> parser, T empty, Path cacheFile, Executor background,
              Clock clock, Duration interval, Duration retry, int maxBytes) {
        this.name = name;
        this.uri = Objects.requireNonNull(uri);
        this.fetcher = Objects.requireNonNull(fetcher);
        this.parser = Objects.requireNonNull(parser);
        snapshot = new Snapshot<>(Objects.requireNonNull(empty), null);
        this.cacheFile = Objects.requireNonNull(cacheFile);
        this.background = Objects.requireNonNull(background);
        this.clock = Objects.requireNonNull(clock);
        this.interval = interval;
        this.retry = retry;
        this.maxBytes = maxBytes;
    }

    /** Call every client tick: loads the cache once, then downloads when due and {@code active}. */
    void tick(boolean active) {
        if (!cacheLoaded) {
            cacheLoaded = true;
            run(this::loadCache, null);
            return;
        }
        Refresh current = schedule;
        if (active && current != null && !current.downloading() && !clock.instant().isBefore(current.next())) {
            run(this::refresh, current);
        }
    }

    /** True once after each new table, so the owner can post one event on the client thread. */
    boolean takeChanged() {
        return changed.getAndSet(false);
    }

    T table() {
        return snapshot.table();
    }

    Snapshot<T> snapshot() {
        return snapshot;
    }

    Optional<Instant> updated() {
        return Optional.ofNullable(snapshot.updated());
    }

    Optional<Refresh> schedule() {
        return Optional.ofNullable(schedule);
    }

    String status() {
        Instant made = snapshot.updated();
        long minutes = made == null ? 0 : Duration.between(made, clock.instant()).toMinutes();
        return name + ": " + lastResult + (minutes < 60 ? "" : ", prices " + minutes / 60 + "h old");
    }

    private void run(Runnable task, Refresh due) {
        if (!inFlight.compareAndSet(false, true)) {
            return;
        }
        if (due != null) schedule = new Refresh(due.next(), true, due.failed());
        try {
            background.execute(() -> {
                try {
                    task.run();
                } finally {
                    inFlight.set(false);
                }
            });
        } catch (RejectedExecutionException e) {
            schedule = due;
            if (due == null) cacheLoaded = false;
            inFlight.set(false);
        }
    }

    void loadCache() {
        try {
            beforeCache.run();
            var parsed = new AtomicReference<T>();
            Optional<byte[]> cached = AtomicFiles.readExpendable(cacheFile, content -> {
                try {
                    parsed.set(parser.parse(content));
                    return true;
                } catch (DataFormatException | RuntimeException e) {
                    return false;
                }
            });
            if (cached.isPresent()) {
                Instant now = clock.instant();
                Instant written = Files.getLastModifiedTime(cacheFile).toInstant();
                if (written.isAfter(now)) {
                    written = Instant.EPOCH; // the PC's clock was set back: the real age is unknown
                }
                lastResult = "cached copy from " + written;
                Instant due = written.plus(interval);
                schedule = new Refresh(due.isAfter(now) ? due : now, false, false);
                install(parsed.get(), made(cached.get(), written));
                return;
            }
            lastResult = "no cached copy";
        } catch (IOException | RuntimeException e) {
            lastResult = "cache unreadable: " + e.getMessage();
        }
        schedule = new Refresh(clock.instant(), false, false);
    }

    void refresh() {
        Instant now = clock.instant();
        try {
            DataFetcher.Response response = fetcher.fetch(uri, Optional.empty(), maxBytes);
            T fresh = parser.parse(response.body());
            onDownload.accept(fresh, now);
            schedule = new Refresh(now.plus(interval), false, false);
            install(fresh, made(response.body(), now));
            lastResult = "updated at " + now;
            try {
                AtomicFiles.write(cacheFile, response.body());
            } catch (IOException e) {
                lastResult += ", not cached: " + e.getMessage(); // the prices still count without a copy on disk
            }
        } catch (IOException | DataFormatException | RuntimeException e) {
            lastResult = "download failed at " + now + ": " + e.getMessage();
            schedule = new Refresh(now.plus(retry), false, true);
        }
    }

    private void install(T fresh, Instant when) {
        snapshot = new Snapshot<>(fresh, when);
        changed.set(true);
    }
}
