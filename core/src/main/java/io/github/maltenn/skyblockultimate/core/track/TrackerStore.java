package io.github.maltenn.skyblockultimate.core.track;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * The {@link Trackers} service: counters per profile, totals saved to
 * {@code trackers/<profile>.json} a short while after the last change, crash-safe, off the client
 * thread. Sessions live in memory and start over when the profile changes.
 *
 * <p>Until a profile is known, counters go to the profile {@code unknown}.
 */
public final class TrackerStore implements Trackers {
    /** Ticks without further changes before a save starts (ten seconds). */
    public static final int SAVE_DELAY_TICKS = 200;
    /** Farming or fishing never settles: save after a minute of changes at the latest, so a crash costs no more. */
    static final int LONGEST_UNSAVED_TICKS = 1200;
    static final String UNKNOWN = "unknown";
    static final String ACCOUNT = "account";
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Gson GSON = new Gson();

    private final ClientThread thread;
    private final InstantSource clock;
    private final Path folder;
    private final Consumer<String> problems;
    private final Map<Id, Handle> handles = new LinkedHashMap<>();
    private String profile;
    private String lastMain = UNKNOWN;
    private boolean alpha;
    private UUID accountId;
    private Map<String, Map<String, Double>> totals = new TreeMap<>();
    private JsonObject labels = new JsonObject();
    private final Map<Id, Session> sessions = new HashMap<>();
    private final PeriodTotals periods;
    private final SaveSlot saves;
    /** What belongs to the account, in a file of its own. Null in that store itself. */
    private final TrackerStore account;
    private boolean dirty;
    private int quietTicks;
    private int dirtyTicks;
    private boolean paused;
    private final List<Runnable> pauseListeners = new ArrayList<>();

    /**
     * @param folder where the per-profile files go
     * @param io runs file writes, one at a time and in order
     */
    public TrackerStore(ClientThread thread, InstantSource clock, Path folder, Executor io, Consumer<String> problems) {
        this(thread, clock, folder, io, problems, UNKNOWN, true);
    }

    private TrackerStore(ClientThread thread, InstantSource clock, Path folder, Executor io, Consumer<String> problems,
            String profile, boolean accounts) {
        this.profile = profile;
        this.thread = Objects.requireNonNull(thread);
        this.clock = Objects.requireNonNull(clock);
        this.folder = Objects.requireNonNull(folder);
        Objects.requireNonNull(io);
        this.problems = Objects.requireNonNull(problems);
        periods = new PeriodTotals(clock);
        saves = new SaveSlot(io, e -> problems.accept("Trackers could not be saved: " + e));
        totals = load(profile);
        account = accounts ? new TrackerStore(thread, clock, folder, io, problems, ACCOUNT, false) : null;
    }

    @Override
    public Tracker tracker(Id id) {
        Objects.requireNonNull(id);
        return handles.computeIfAbsent(id, Handle::new);
    }

    @Override
    public Tracker account(Id id) {
        return account.tracker(id);
    }

    @Override
    public boolean paused() {
        return paused;
    }

    @Override
    public void setPaused(boolean pause) {
        thread.check("TrackerStore.setPaused");
        if (pause == paused) return;
        // Time up to the pause counts, and the time in between belongs to nobody.
        if (pause) handles.values().forEach(Handle::stopClock);
        paused = pause;
        for (Runnable listener : List.copyOf(pauseListeners)) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                problems.accept("A tracker could not show the pause: " + e);
            }
        }
    }

    @Override
    public Subscription onPause(Runnable listener) {
        thread.check("TrackerStore.onPause");
        Runnable own = Objects.requireNonNull(listener)::run;
        pauseListeners.add(own);
        return () -> pauseListeners.remove(own);
    }

    /**
     * Whose {@link #account} trackers these are: before features start, and again when the player changed the account
     * without closing the game. What is counted until the new account's profile is known goes to no profile then.
     */
    public void setAccount(UUID id) {
        thread.check("TrackerStore.setAccount");
        if (accountId != null && !accountId.equals(id)) {
            lastMain = UNKNOWN;
            setProfile(Optional.empty());
        }
        accountId = id;
        account.setProfile(Optional.of(ACCOUNT + "-" + id));
    }

    /** Whether a feature uses this tracker or it holds something. */
    public boolean has(String name) {
        return totals.containsKey(name) || handles.keySet().stream().anyMatch(id -> id.value().equals(name));
    }

    /** Resets the session of a tracker that exists; false for a name nothing counts under. */
    public boolean resetSession(Id id) {
        thread.check("TrackerStore.resetSession");
        if (!handles.containsKey(id) && !sessions.containsKey(id) && !totals.containsKey(id.value())) return false;
        tracker(id).resetSession();
        return true;
    }

    /** Keep early counters apart until chat identifies the copied profile. */
    public void setNetwork(boolean onAlpha) {
        thread.check("TrackerStore.setNetwork");
        alpha = onAlpha;
        if (alpha && !Profiles.alpha(profile)) {
            lastMain = profile;
            setProfile(Optional.empty());
        } else if (!alpha && Profiles.alpha(profile)) {
            setProfile(Optional.of(lastMain));
        }
    }

    /**
     * Switches to another profile (its id, or empty when unknown): saves the current one, loads the
     * other and starts new sessions.
     */
    public void setProfile(Optional<String> profileId) {
        thread.check("TrackerStore.setProfile");
        String next = profileId.orElse(UNKNOWN);
        if (alpha && !Profiles.alpha(next)) next = Profiles.ALPHA_PREFIX + next;
        if (!SAFE_NAME.matcher(next).matches()) next = alpha ? Profiles.ALPHA_PREFIX + UNKNOWN : UNKNOWN;
        if (next.equals(profile)) {
            return;
        }
        flush();
        profile = next;
        if (Profiles.isMember(next)) takeCopy(next);
        totals = load(next);
        sessions.clear();
        // From the first moment on this account has a file, which says that it keeps its own numbers.
        if (Profiles.isMember(next) && !Files.exists(fileOf(next))) dirty = true;
    }

    /**
     * For tests: every saved label holds text no feature wrote, as in a file damaged or edited by hand. Run the result
     * to have the labels of before back.
     */
    public Runnable damageLabels() {
        Runnable shared = account == null ? () -> {} : account.damageLabels();
        JsonObject sound = labels.deepCopy();
        for (var tracker : labels.entrySet()) {
            JsonObject group = tracker.getValue().getAsJsonObject();
            for (String key : Set.copyOf(group.keySet())) {
                group.addProperty(key, "damaged");
            }
        }
        return () -> {
            labels = sound;
            shared.run();
        };
    }

    /** The trackers with something counted this session. */
    public List<Id> counting() {
        return sessions.entrySet().stream().filter(e -> !e.getValue().amounts.isEmpty()).map(Map.Entry::getKey)
                .sorted(Comparator.comparing(Id::value)).toList();
    }

    /** For tests: what the save of this profile holds now, one entry per counter ({@code #}) and label ({@code @}). */
    public Map<String, String> dump() {
        Map<String, String> all = new TreeMap<>();
        totals.forEach((id, counters) -> counters.forEach((key, total) -> all.put(id + "#" + key, total.toString())));
        labels.entrySet().forEach(group -> group.getValue().getAsJsonObject().entrySet()
                .forEach(label -> all.put(group.getKey() + "@" + label.getKey(), label.getValue().toString())));
        return all;
    }

    /**
     * A second account in a co-op starts with nothing. On its wish it takes over what the first account has saved, the
     * next time its file is loaded, which is the next start of the game: features have read the present one already.
     *
     * @return false for an account whose numbers are the profile's first ones
     */
    public boolean copyOther(boolean wanted) throws IOException {
        thread.check("TrackerStore.copyOther");
        if (!Profiles.isMember(profile)) return false;
        if (wanted) AtomicFiles.write(wish(profile), new byte[0]);
        else Files.deleteIfExists(wish(profile));
        return true;
    }

    /** Whether this profile key has a save. */
    public boolean saved(String key) {
        return Files.exists(fileOf(key));
    }

    private Path wish(String name) {
        return folder.resolve(name + ".copy");
    }

    /** Whatever goes wrong here, this account's own numbers stay on disk. */
    private void takeCopy(String name) {
        if (!Files.exists(wish(name))) return;
        Path own = fileOf(name);
        try {
            var other = AtomicFiles.read(fileOf(Profiles.first(name)), TrackerStore::isReadable);
            if (other.isEmpty()) {
                problems.accept("The other account's numbers could not be read, so nothing was copied");
                return;
            }
            // First, so that it never happens a second time.
            Files.delete(wish(name));
            if (Files.exists(own)) Files.copy(own, folder.resolve(name + ".before-" + clock.millis() + ".json"));
            AtomicFiles.write(own, other.get());
        } catch (IOException e) {
            problems.accept("The other account's numbers could not be copied: " + e.getClass().getSimpleName());
        }
    }

    /** The profile counters currently go to. */
    public String profile() {
        return profile;
    }

    /** Call once per client tick. Starts a save when changes have settled. */
    public void tick() {
        if (account != null) account.tick();
        if (dirty && (++dirtyTicks >= LONGEST_UNSAVED_TICKS | ++quietTicks >= SAVE_DELAY_TICKS)) {
            saves.later(fileOf(profile), snapshot());
        }
    }

    /** Saves pending changes now, on the calling thread. For shutdown and profile switches. */
    public void flush() {
        try {
            if (dirty) {
                saves.now(fileOf(profile), snapshot());
            } else {
                saves.flush();
            }
        } finally {
            if (account != null) account.flush();
        }
    }

    private byte[] snapshot() {
        dirty = false;
        quietTicks = 0;
        dirtyTicks = 0;
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.add("totals", GSON.toJsonTree(totals));
        root.add("labels", labels);
        root.add("periods", periods.save());
        return GSON.toJson(root).getBytes(UTF_8);
    }

    private Map<String, Map<String, Double>> load(String name) {
        labels = new JsonObject();
        periods.clear();
        Map<String, Map<String, Double>> result = new TreeMap<>();
        Path file = fileOf(name);
        try {
            Optional<byte[]> bytes = saves.read(file, TrackerStore::isReadable);
            if (bytes.isEmpty()) {
                if (Files.exists(file)) {
                    problems.accept("Tracker file " + file.getFileName() + " could not be read; starting from zero");
                }
                return result;
            }
            JsonObject root = JsonParser.parseString(new String(bytes.get(), UTF_8)).getAsJsonObject();
            JsonObject all = root.getAsJsonObject("totals");
            if (root.has("labels") && root.get("labels").isJsonObject()) {
                labels = root.getAsJsonObject("labels");
            }
            periods.load(root.get("periods"));
            for (var tracker : all.entrySet()) {
                if (!tracker.getValue().isJsonObject()) {
                    continue; // one damaged entry must not lose the ones after it
                }
                Map<String, Double> counters = new TreeMap<>();
                for (var counter : tracker.getValue().getAsJsonObject().entrySet()) {
                    double value = number(counter.getValue());
                    if (Double.isFinite(value)) {
                        counters.put(counter.getKey(), value);
                    }
                }
                result.put(tracker.getKey(), counters);
            }
        } catch (IOException | RuntimeException e) {
            problems.accept("Tracker file " + file.getFileName() + " could not be read: " + e);
        }
        return result;
    }

    static double number(JsonElement value) {
        try {
            return value.isJsonPrimitive() ? value.getAsDouble() : Double.NaN;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    static boolean isReadable(byte[] bytes) {
        try {
            JsonObject root = JsonParser.parseString(new String(bytes, UTF_8)).getAsJsonObject();
            return root.has("totals") && root.get("totals").isJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            return false;
        }
    }

    private Path fileOf(String name) {
        return folder.resolve(name + ".json");
    }

    /**
     * Active time before a rate shows. A minute left every card at "0/h" through a whole two-minute
     * playtest step (2026-12-17); twenty seconds of activity already give a usable rate.
     */
    static final Duration RATE_AFTER = Duration.ofSeconds(20);

    /** Session state of one tracker. */
    private static final class Session {
        final Map<String, Double> amounts = new HashMap<>();
        Duration active = Duration.ZERO;
        Instant lastActivity;
    }

    private final class Handle implements Tracker {
        private final Id id;
        private final List<Runnable> resets = new ArrayList<>();
        /** Whether this one counts through {@link #count}, so that a pause also stops its clock. */
        private boolean pausable;

        Handle(Id id) {
            this.id = id;
        }

        @Override
        public Optional<String> label(String key) {
            var group = labels.get(id.value());
            if (group == null || !group.isJsonObject()) {
                return Optional.empty();
            }
            var entry = group.getAsJsonObject().get(key);
            return entry != null && entry.isJsonPrimitive() ? Optional.of(entry.getAsString()) : Optional.empty();
        }

        @Override
        public void removeLabel(String key) {
            thread.check("Tracker.removeLabel");
            if (label(key).isPresent()) {
                labels.getAsJsonObject(id.value()).remove(key);
                dirty = true;
                quietTicks = 0;
            }
        }

        @Override
        public void erase() {
            thread.check("Tracker.erase");
            // Each save keeps the file before it as the backup, so the second one replaces that too.
            for (int i = 0; i < 2; i++) {
                dirty = true;
                flush();
            }
        }

        @Override
        public void setLabel(String key, String value) {
            thread.check("Tracker.setLabel");
            if (label(key).equals(Optional.of(value))) {
                return;
            }
            if (!labels.has(id.value()) || !labels.get(id.value()).isJsonObject()) {
                labels.add(id.value(), new JsonObject());
            }
            labels.getAsJsonObject(id.value()).addProperty(key, value);
            dirty = true;
            quietTicks = 0;
        }

        private Session session() {
            return sessions.computeIfAbsent(id, i -> new Session());
        }

        @Override
        public void replace(String counter, double total) {
            thread.check("Tracker.replace");
            Objects.requireNonNull(counter);
            if (!Double.isFinite(total)) {
                return;
            }
            Session current = sessions.get(id);
            if (current != null) {
                current.amounts.remove(counter);
            }
            if (periods.remove(id.value(), counter)) {
                dirty = true;
                quietTicks = 0;
            }
            if (total(counter) != total) {
                totals.computeIfAbsent(id.value(), k -> new TreeMap<>()).put(counter, total);
                dirty = true;
                quietTicks = 0;
            }
        }

        @Override
        public boolean count(String counter, double amount) {
            pausable = true;
            if (paused) return false;
            add(counter, amount);
            return true;
        }

        private void stopClock() {
            Session session = sessions.get(id);
            if (!pausable || session == null || session.lastActivity == null) return;
            Duration since = activeTime().minus(session.active);
            session.active = session.active.plus(since);
            session.lastActivity = null;
            if (since.isZero()) return;
            periods.active(id.value(), since);
            dirty = true;
            quietTicks = 0;
        }

        @Override
        public void add(String counter, double amount) {
            thread.check("Tracker.add");
            Objects.requireNonNull(counter);
            if (!Double.isFinite(amount) || amount == 0) {
                return;
            }
            Session session = session();
            Instant now = clock.instant();
            Duration active = Duration.ZERO;
            if (session.lastActivity != null) {
                Duration gap = Duration.between(session.lastActivity, now);
                if (!gap.isNegative() && gap.compareTo(IDLE_AFTER) <= 0) {
                    active = gap;
                    session.active = session.active.plus(gap);
                }
            }
            periods.add(id.value(), counter, amount, active);
            if (!paused || !pausable) session.lastActivity = now;
            session.amounts.merge(counter, amount, Double::sum);
            totals.computeIfAbsent(id.value(), k -> new TreeMap<>()).merge(counter, amount, Double::sum);
            dirty = true;
            quietTicks = 0;
        }

        @Override
        public double session(String counter) {
            Session session = sessions.get(id);
            return session == null ? 0 : session.amounts.getOrDefault(counter, 0.0);
        }

        @Override
        public Set<String> sessionCounters() {
            Session session = sessions.get(id);
            return session == null ? Set.of() : Set.copyOf(session.amounts.keySet());
        }

        @Override
        public double total(String counter) {
            Map<String, Double> counters = totals.get(id.value());
            return counters == null ? 0 : counters.getOrDefault(counter, 0.0);
        }

        @Override
        public double perHour(String counter) {
            Duration active = activeTime();
            if (active.compareTo(RATE_AFTER) < 0) {
                return 0;
            }
            return session(counter) * 3_600_000.0 / active.toMillis();
        }

        @Override
        public Duration activeTime() {
            Session session = sessions.get(id);
            if (session == null) {
                return Duration.ZERO;
            }
            // Time since the last addition counts while it is not yet a break.
            Duration since = session.lastActivity == null ? Duration.ZERO
                    : Duration.between(session.lastActivity, clock.instant());
            return since.isNegative() || since.compareTo(IDLE_AFTER) > 0 ? session.active : session.active.plus(since);
        }

        @Override
        public double amount(TrackPeriod period, String counter) {
            return switch (period) {
                case SESSION -> session(counter);
                case TOTAL -> total(counter);
                default -> periods.amount(period, id.value(), counter);
            };
        }

        @Override
        public Duration activeTime(TrackPeriod period) {
            return switch (period) {
                case SESSION -> activeTime();
                case TOTAL -> Duration.ZERO;
                default -> periods.active(period, id.value());
            };
        }

        @Override
        public void resetSession() {
            thread.check("Tracker.resetSession");
            sessions.remove(id);
            for (Runnable listener : List.copyOf(resets)) {
                try {
                    listener.run();
                } catch (RuntimeException e) {
                    problems.accept("Tracker " + id + " could not show its reset: " + e);
                }
            }
        }

        @Override
        public Subscription onReset(Runnable listener) {
            thread.check("Tracker.onReset");
            Runnable own = Objects.requireNonNull(listener)::run; // so that closing never removes an equal one
            resets.add(own);
            return () -> resets.remove(own);
        }
    }
}
