package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs the data repository client in the game: loads the data at startup, refreshes it on a
 * background worker at a fixed interval, and applies new data on the client thread.
 *
 * <p>The platform calls {@link #start} once and {@link #tick} every client tick. Network and disk
 * work never runs on the client thread; the result comes back through a hand-off that
 * {@code tick} picks up.
 */
public final class DataService {
    /** How often to look for new data. The index is a few hundred bytes, so this is cheap. */
    public static final Duration DEFAULT_INTERVAL = Duration.ofMinutes(10);

    private final DataRepoClient client;
    private final ClientThread clientThread;
    private final Executor background;
    private final Clock clock;
    private final ModVersion modVersion;
    private final Duration interval;
    private final Consumer<RemoteDirectives> apply;
    private final AtomicReference<DataRepoClient.Result> finished = new AtomicReference<>();
    private RemoteDirectives directives = RemoteDirectives.NONE;
    private Instant nextRefresh = Instant.MIN;
    private boolean inFlight;
    private String lastResult = "not checked yet";
    private Supplier<String> statusPart;

    /**
     * @param apply receives the directives for this mod version on the client thread, at start and
     *     after every update: switch killed features off, set pattern overrides, show notices
     */
    public DataService(DataRepoClient client, ClientThread clientThread, Executor background, Clock clock,
            ModVersion modVersion, Duration interval, Consumer<RemoteDirectives> apply) {
        this.client = Objects.requireNonNull(client);
        this.clientThread = Objects.requireNonNull(clientThread);
        this.background = Objects.requireNonNull(background);
        this.clock = Objects.requireNonNull(clock);
        this.modVersion = Objects.requireNonNull(modVersion);
        this.interval = Objects.requireNonNull(interval);
        this.apply = Objects.requireNonNull(apply);
    }

    /** Loads the bundled data and the cache and applies them. The first refresh runs on the next tick. */
    public void start(GameData bundled) {
        clientThread.check("DataService.start");
        applyData(client.start(bundled));
    }

    /** Call every client tick. Starts a refresh when one is due and applies a finished one. */
    public void tick() {
        clientThread.check("DataService.tick");
        DataRepoClient.Result result = finished.getAndSet(null);
        if (result != null) {
            inFlight = false;
            lastResult = describe(result);
            if (result instanceof DataRepoClient.Result.Updated updated) {
                applyData(updated.data());
            }
        }
        Instant now = clock.instant();
        // Further off than one interval: the PC's clock was set back meanwhile.
        if (!inFlight && (!now.isBefore(nextRefresh) || nextRefresh.isAfter(now.plus(interval)))) {
            inFlight = true;
            nextRefresh = now.plus(interval);
            try {
                background.execute(() -> {
                    // An error, such as a full memory, must not leave this waiting for an answer for good.
                    DataRepoClient.Result answer = new DataRepoClient.Result.Failed("stopped by an error");
                    try {
                        answer = client.refresh();
                    } finally {
                        finished.set(answer);
                    }
                });
            } catch (RejectedExecutionException e) {
                inFlight = false; // shutting down
            }
        }
    }

    public GameData data() {
        return client.current();
    }

    /** What applies now, for the settings screen and other readers on the client thread. */
    public RemoteDirectives directives() {
        return directives;
    }

    /** Optional client-side mod status for the data line. */
    public void statusPart(Supplier<String> part) {
        statusPart = part;
    }

    /** One line for {@code /sbu status}. */
    public String status() {
        GameData data = client.current();
        String line = "release " + data.sequence() + " (" + data.origin().name().toLowerCase(Locale.ROOT) + "), "
                + directives.featureKills().size() + " feature kill(s), " + directives.patternOverrides().size()
                + " pattern override(s), last check: " + lastResult
                + (data.problems().isEmpty() ? "" : ", problems: " + data.problems());
        try {
            return statusPart == null ? line : line + ", mod: " + statusPart.get();
        } catch (RuntimeException e) {
            return line + ", mod: unavailable";
        }
    }

    private void applyData(GameData data) {
        directives = data.directivesFor(modVersion, LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC));
        apply.accept(directives);
    }

    private static String describe(DataRepoClient.Result result) {
        return switch (result) {
            case DataRepoClient.Result.Unchanged u -> "up to date";
            case DataRepoClient.Result.Updated u -> "updated to release " + u.data().sequence();
            case DataRepoClient.Result.Failed f -> "failed: " + f.reason();
        };
    }
}
