package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.data.HttpStatusException;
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
import java.util.function.ToIntFunction;

/**
 * One price file that is downloaded on a background executor at a fixed interval, kept in a disk
 * cache, and offered as an immutable table. Downloads happen only while {@link #tick} is told the
 * player is on SkyBlock, so a player elsewhere costs nothing. Whatever goes wrong, the last good
 * table stays and {@link #updated} goes on telling its real age.
 *
 * @param <T> the parsed table
 */
final class PriceFeed<T> {
    interface Parser<T> {
        T parse(byte[] body) throws DataFormatException;
    }

    /** After failures in a row the wait doubles up to this. */
    static final Duration LONGEST_WAIT = Duration.ofMinutes(30);
    /** The server may ask for more than our own waits, within reason. */
    static final Duration LONGEST_ASKED = Duration.ofHours(1);
    /** A file that is older or far smaller than ours is taken for damaged until ours is this old. */
    static final Duration GOOD_FOR = Duration.ofDays(1);
    /** Below this many entries nothing can be said about a shrinking table. */
    static final int ENOUGH_TO_COMPARE = 200;
    /** A source that rebuilds its data all the time may lag this much and still count as current. */
    static final Duration NORMAL_LAG = Duration.ofMinutes(15);
    /** The PC's clock and the server's may differ by this much without it meaning anything. */
    private static final Duration SAME_TIME = Duration.ofMinutes(2);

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
    private Function<T, Optional<Instant>> rebuilt = data -> Optional.empty();
    private ToIntFunction<T> size;
    private Duration whenMissing;
    /** Of the table in use, as the file says. These and the count are touched only by the background jobs, one at a time. */
    private Instant stamp;
    private Optional<String> etag = Optional.empty();
    private int failures;

    /** Reads when the source made the file, so {@link #updated} is the age of the prices, not of the download. */
    void published(Function<byte[], Optional<Instant>> reader) {
        published = reader;
    }

    /** The same for a source that rebuilds its data all the time: only one that stands still is called old. */
    void rebuilt(Function<T, Optional<Instant>> reader) {
        rebuilt = reader;
    }

    /**
     * Keeps out files that are older than ours or lost most of their entries.
     *
     * @param counter how many entries a table has; 0 where it may well shrink to nothing
     */
    void guarded(ToIntFunction<T> counter) {
        size = counter;
    }

    /** For a file that may not exist yet: how long to wait after a 404 while we never had one. */
    void whenMissing(Duration wait) {
        whenMissing = wait;
    }

    /**
     * When the prices were made, by this PC's clock, so that their age is right even where that clock is hours off.
     *
     * @param ahead how far the server's clock is ahead of this PC's
     */
    private Instant made(T data, Instant fileStamp, Instant received, Duration ahead) {
        if (believed(fileStamp, received, ahead)) return fileStamp.minus(ahead);
        return rebuilt.apply(data).map(when -> when.minus(ahead))
                .filter(when -> when.isBefore(received.minus(NORMAL_LAG))).orElse(received);
    }

    /** A stamp from the future says nothing, yet: either the file or this PC's clock is wrong. */
    private static boolean believed(Instant fileStamp, Instant now, Duration ahead) {
        return fileStamp != null && !fileStamp.isAfter(now.plus(ahead));
    }

    private Instant stampOf(byte[] body) {
        return published.apply(body).orElse(null);
    }

    /** In whole minutes: the seconds an answer takes must not make every one of them look like new prices. */
    private static Duration ahead(DataFetcher.Response response, Instant now) {
        return response.served().map(theirs -> Duration.between(now, theirs))
                .filter(gap -> gap.abs().compareTo(SAME_TIME) > 0)
                .map(gap -> Duration.ofMinutes(gap.toMinutes())).orElse(Duration.ZERO);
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
        if (active && current != null && !current.downloading()) {
            Instant now = clock.instant();
            // Further off than any wait of ours: the PC's clock was set back meanwhile.
            if (!now.isBefore(current.next()) || current.next().isAfter(now.plus(longestWait()))) {
                run(this::refresh, current);
            }
        }
    }

    private Duration longestWait() {
        Duration longest = LONGEST_ASKED;
        for (Duration wait : new Duration[] {interval, retry, whenMissing}) {
            if (wait != null && wait.compareTo(longest) > 0) longest = wait;
        }
        return longest;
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
                    Refresh after = schedule;
                    if (after == null || after.downloading()) {
                        // An error such as a full memory skipped the job's own ending; try again later.
                        schedule = new Refresh(clock.instant().plus(retry), false, true);
                    }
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
            boolean[] backup = {!Files.exists(cacheFile)};
            Optional<byte[]> cached = AtomicFiles.readExpendable(cacheFile, content -> {
                try {
                    parsed.set(parser.parse(content));
                    return true;
                } catch (DataFormatException | RuntimeException e) {
                    backup[0] = true;
                    return false;
                }
            });
            if (cached.isPresent()) {
                Instant now = clock.instant();
                Instant written = Files.getLastModifiedTime(backup[0] ? AtomicFiles.backupOf(cacheFile) : cacheFile)
                        .toInstant();
                if (written.isAfter(now)) {
                    written = Instant.EPOCH; // the PC's clock was set back: the real age is unknown
                }
                lastResult = "cached copy from " + written;
                Instant due = written.plus(interval);
                schedule = new Refresh(due.isAfter(now) ? due : now, false, false);
                stamp = stampOf(cached.get());
                install(parsed.get(), believed(stamp, now, Duration.ZERO) ? stamp
                        : made(parsed.get(), null, written, Duration.ZERO));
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
            DataFetcher.Response response = fetcher.fetch(uri, etag, maxBytes);
            if (response.status() == 304) {
                if (etag.isEmpty()) throw new IOException("HTTP 304 without asking for it");
                unchanged(now, ahead(response, now));
                return;
            }
            T fresh = parser.parse(response.body());
            Instant freshStamp = stampOf(response.body());
            Duration ahead = ahead(response, now);
            compare(fresh, freshStamp, now, ahead);
            onDownload.accept(fresh, now);
            succeeded(now);
            stamp = freshStamp;
            etag = response.etag();
            install(fresh, made(fresh, stamp, now, ahead));
            lastResult = "updated at " + now;
            try {
                AtomicFiles.write(cacheFile, response.body());
            } catch (IOException e) {
                lastResult += ", not cached: " + e.getMessage(); // the prices still count without a copy on disk
            }
        } catch (IOException | DataFormatException | RuntimeException e) {
            lastResult = "download failed at " + now + ": " + e.getMessage();
            schedule = new Refresh(now.plus(waitAfter(e)), false, true);
        }
    }

    /** The server says the table in use is still the current one. */
    private void unchanged(Instant now, Duration ahead) {
        T data = snapshot.table();
        onDownload.accept(data, now);
        succeeded(now);
        Instant when = made(data, stamp, now, ahead);
        if (!when.equals(snapshot.updated())) install(data, when);
        lastResult = "unchanged at " + now;
    }

    private void succeeded(Instant now) {
        failures = 0;
        schedule = new Refresh(now.plus(interval), false, false);
    }

    private Duration waitAfter(Exception problem) {
        if (problem instanceof HttpStatusException answer) {
            if (whenMissing != null && answer.status() == 404 && snapshot.updated() == null) return whenMissing;
            Duration asked = answer.retryAfter();
            Duration own = nextWait();
            if (asked.compareTo(own) > 0) return asked.compareTo(LONGEST_ASKED) > 0 ? LONGEST_ASKED : asked;
            return own;
        }
        return nextWait();
    }

    private Duration nextWait() {
        Duration wait = retry.multipliedBy(1L << Math.min(failures++, 10));
        if (wait.compareTo(LONGEST_WAIT) <= 0) return wait;
        return retry.compareTo(LONGEST_WAIT) > 0 ? retry : LONGEST_WAIT;
    }

    /** Keeps a file out that is worse than ours. Once ours is old too, whatever the source has wins. */
    private void compare(T fresh, Instant freshStamp, Instant now, Duration ahead) throws DataFormatException {
        Instant updated = snapshot.updated();
        if (size == null || updated == null || updated.isAfter(now) || !now.isBefore(updated.plus(GOOD_FOR))) return;
        if (believed(stamp, now, ahead) && freshStamp != null && freshStamp.isBefore(stamp)) {
            throw new DataFormatException("the file is from " + freshStamp + ", older than ours");
        }
        int before = size.applyAsInt(snapshot.table());
        int after = size.applyAsInt(fresh);
        if (before >= ENOUGH_TO_COMPARE && after < before / 2) {
            throw new DataFormatException("the file has only " + after + " entries, ours " + before);
        }
    }

    private void install(T fresh, Instant when) {
        snapshot = new Snapshot<>(fresh, when);
        changed.set(true);
    }
}
