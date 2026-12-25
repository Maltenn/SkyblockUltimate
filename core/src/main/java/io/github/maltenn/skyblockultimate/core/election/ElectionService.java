package io.github.maltenn.skyblockultimate.core.election;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/** Only the worker reads files or HTTP. The client owns deadlines, publication and events. */
public final class ElectionService implements Election {
    private static final URI URL = URI.create("https://api.hypixel.net/v2/resources/skyblock/election");
    private static final int REFRESH = 20 * 60;
    private final DataFetcher fetcher;
    private final Path cache;
    private final Executor io;
    private final InstantSource clock;
    private final Consumer<ElectionUpdated> events;
    private CompletableFuture<Copy> pending;
    private Copy copy;
    private Optional<Snapshot> visible = Optional.empty();
    private Instant due = Instant.MIN;
    private Term term;
    private boolean open;
    private boolean loading = true;
    private int retry = 60;

    private record Copy(Snapshot data, Optional<String> etag) {}

    public ElectionService(DataFetcher fetcher, Path cache, Executor io, InstantSource clock,
                           Consumer<ElectionUpdated> events) {
        this.fetcher = fetcher;
        this.cache = cache;
        this.io = io;
        this.clock = clock;
        this.events = events;
    }

    @Override
    public Optional<Snapshot> snapshot() {
        return visible;
    }

    public void tick(boolean active) {
        Instant now = clock.instant();
        boolean changed = false;
        if (term == null || !now.isBefore(term.end()) || now.isBefore(term.start()) || open != term.open(now)) {
            term = Term.at(now);
            open = term.open(now);
            due = now;
            retry = 60;
            changed = true;
        }
        if (pending != null && pending.isDone()) {
            try {
                copy = pending.join();
                retry = 60;
                due = loading ? now : now.plusSeconds(current() && copy.data.open() == open ? REFRESH : 60);
                changed = true;
            } catch (CompletionException failed) {
                backoff(now);
            }
            loading = false;
            pending = null;
        }
        if (changed) {
            publish();
        }
        // Further off than any wait of ours: the PC's clock was set back meanwhile.
        if (active && pending == null && (!now.isBefore(due) || due.isAfter(now.plusSeconds(REFRESH)))) {
            Copy previous = copy;
            try {
                pending = loading ? CompletableFuture.supplyAsync(this::load, io)
                        : CompletableFuture.supplyAsync(() -> refresh(previous), io);
            } catch (RejectedExecutionException stopped) {
                backoff(now);
            }
        }
    }

    private void backoff(Instant now) {
        due = now.plusSeconds(retry);
        retry = Math.min(REFRESH, retry * 2);
    }

    private boolean current() {
        return copy != null && copy.data.lastUpdated().isAfter(term.start())
                && copy.data.lastUpdated().isBefore(term.end());
    }

    private void publish() {
        Optional<Snapshot> next = Optional.empty();
        if (current()) {
            Snapshot data = copy.data;
            next = Optional.of(open == data.open() ? data : new Snapshot(data.name(), data.key(), data.perks(),
                    data.minister(), term.year(), data.lastUpdated(), List.of(), open));
        }
        if (!visible.equals(next)) {
            visible = next;
            events.accept(new ElectionUpdated(next));
        }
    }

    private Copy load() {
        try {
            return AtomicFiles.readExpendable(cache, bytes -> {
                try {
                    ElectionJson.parse(bytes);
                    return true;
                } catch (RuntimeException invalid) {
                    return false;
                }
            }).map(bytes -> new Copy(ElectionJson.parse(bytes), Optional.empty())).orElse(null);
        } catch (IOException unreadable) {
            return null;
        }
    }

    private Copy refresh(Copy previous) {
        try {
            var response = fetcher.fetch(URL, previous == null ? Optional.empty() : previous.etag, 256 * 1024);
            if (response.status() == 304 && previous != null) {
                return previous;
            }
            if (response.status() != 200) {
                throw new IOException("Election HTTP " + response.status());
            }
            Snapshot data = ElectionJson.parse(response.body());
            if (previous != null && data.lastUpdated().isBefore(previous.data.lastUpdated())) {
                return previous;
            }
            try {
                AtomicFiles.write(cache, response.body());
            } catch (IOException unavailable) {
                // The fresh result remains usable in memory even with a read-only cache.
            }
            return new Copy(data, response.etag());
        } catch (IOException failed) {
            throw new CompletionException(failed);
        }
    }
}
