package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Keeps the {@link ItemCatalog} current: the cached copy at start, then Hypixel's keyless item
 * list once a day (with an ETag, so an unchanged list costs one small answer). All network and
 * disk work runs on the background executor; {@link #catalog} may be read from any thread.
 *
 * <p>This is a keyless public endpoint (docs/research/hypixel-rules.md): no API key, no player
 * data, and a request at most once a day per player, or once an hour after a failure.
 */
public final class ItemCatalogService {
    public static final URI ITEMS = URI.create("https://api.hypixel.net/v2/resources/skyblock/items");
    /** The only host this service may reach. */
    public static final Set<String> HOSTS = Set.of("api.hypixel.net");
    public static final Duration DEFAULT_INTERVAL = Duration.ofHours(24);
    public static final Duration RETRY_AFTER_FAILURE = Duration.ofHours(1);
    /** The list is a few megabytes; refuse anything far larger. */
    public static final int MAX_BYTES = 32 * 1024 * 1024;
    static final String CACHE = "skyblock_items.json";
    static final String ETAG = "skyblock_items.etag";

    private final DataFetcher fetcher;
    private final Path cacheDir;
    private final Executor background;
    private final Clock clock;
    private final Duration interval;
    private final AtomicBoolean inFlight = new AtomicBoolean();
    private volatile ItemCatalog catalog = ItemCatalog.EMPTY;
    private volatile int revision;
    private volatile Instant nextRefresh = Instant.MAX;
    private volatile String lastResult = "not loaded yet";

    public ItemCatalogService(DataFetcher fetcher, Path cacheDir, Executor background, Clock clock, Duration interval) {
        this.fetcher = Objects.requireNonNull(fetcher);
        this.cacheDir = Objects.requireNonNull(cacheDir);
        this.background = Objects.requireNonNull(background);
        this.clock = Objects.requireNonNull(clock);
        this.interval = Objects.requireNonNull(interval);
    }

    /** Loads the cache on the background executor; the first download follows if it is stale or missing. */
    public void start() {
        run(this::loadCache);
    }

    /** Call regularly (every client tick is fine): starts a download when one is due. */
    public void tick() {
        if (!clock.instant().isBefore(nextRefresh)) {
            run(this::refresh);
        }
    }

    /** The current catalog; empty until the cache or the first download is in. */
    public ItemCatalog catalog() {
        return catalog;
    }

    /** Goes up each time the catalog is replaced, so drawers can drop what they built from the old one. */
    public int revision() {
        return revision;
    }

    /** One line for {@code /sbu status}. */
    public String status() {
        return catalog.size() + " item(s), " + lastResult;
    }

    private void run(Runnable task) {
        if (!inFlight.compareAndSet(false, true)) {
            return;
        }
        nextRefresh = Instant.MAX;
        try {
            background.execute(() -> {
                try {
                    task.run();
                } finally {
                    inFlight.set(false);
                }
            });
        } catch (RejectedExecutionException e) {
            inFlight.set(false); // shutting down
        }
    }

    void loadCache() {
        Path file = cacheDir.resolve(CACHE);
        try {
            var parsed = new AtomicReference<ItemCatalog>();
            if (AtomicFiles.read(file, content -> parses(content, parsed)).isPresent()) {
                install(parsed.get());
                Instant written = Files.getLastModifiedTime(file).toInstant();
                Instant now = clock.instant();
                Instant due = written.isAfter(now) ? now : written.plus(interval); // a clock set back: age unknown
                lastResult = "cached copy from " + written;
                nextRefresh = due.isAfter(now) ? due : now;
                return;
            }
            lastResult = "no cached copy";
        } catch (IOException e) {
            lastResult = "cache unreadable: " + e.getMessage();
        }
        nextRefresh = clock.instant();
    }

    void refresh() {
        Instant now = clock.instant();
        try {
            Optional<String> etag = catalog.size() > 0 ? readEtag() : Optional.empty();
            DataFetcher.Response response = fetcher.fetch(ITEMS, etag, MAX_BYTES);
            if (response.status() == 304) {
                touchCache();
                lastResult = "up to date at " + now;
            } else {
                ItemCatalog fresh = ItemCatalog.parse(response.body());
                if (fresh.size() == 0) {
                    throw new DataFormatException("item list is empty");
                }
                install(fresh);
                lastResult = "downloaded " + fresh.size() + " item(s) at " + now;
                try {
                    AtomicFiles.write(cacheDir.resolve(CACHE), response.body());
                    writeEtag(response.etag());
                } catch (IOException e) {
                    lastResult += ", not cached: " + e.getMessage(); // the list still counts without a copy on disk
                }
            }
            nextRefresh = now.plus(interval);
        } catch (IOException | DataFormatException | RuntimeException e) {
            lastResult = "download failed at " + now + ": " + e.getMessage();
            nextRefresh = now.plus(RETRY_AFTER_FAILURE);
        }
    }

    private void install(ItemCatalog fresh) {
        catalog = fresh;
        revision++;
    }

    private static boolean parses(byte[] content, AtomicReference<ItemCatalog> parsed) {
        try {
            parsed.set(ItemCatalog.parse(content));
            return parsed.get().size() > 0;
        } catch (DataFormatException e) {
            return false;
        }
    }

    private Optional<String> readEtag() {
        try {
            String tag = Files.readString(cacheDir.resolve(ETAG), StandardCharsets.UTF_8).trim();
            return tag.isEmpty() ? Optional.empty() : Optional.of(tag);
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private void writeEtag(Optional<String> etag) throws IOException {
        Path file = cacheDir.resolve(ETAG);
        if (etag.isPresent()) {
            AtomicFiles.write(file, etag.get().getBytes(StandardCharsets.UTF_8));
        } else {
            Files.deleteIfExists(file);
        }
    }

    private void touchCache() throws IOException {
        Path file = cacheDir.resolve(CACHE);
        if (Files.exists(file)) {
            Files.setLastModifiedTime(file, java.nio.file.attribute.FileTime.from(clock.instant()));
        }
    }
}
