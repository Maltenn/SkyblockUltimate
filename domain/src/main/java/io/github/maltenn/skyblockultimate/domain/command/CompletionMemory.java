package io.github.maltenn.skyblockultimate.domain.command;

import com.google.gson.Gson;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Client-thread counts, copied before IO. Only argument values, never message bodies. */
public final class CompletionMemory {
    private static final Gson JSON = new Gson();
    private record Entry(String profile, String command, String text, double count, long time) {
        double score(long now) {
            return count * Math.pow(0.5, Math.max(0, now - time) / 604800000.0);
        }
    }

    private final Map<String, Map<String, LinkedHashMap<String, Entry>>> profiles = new HashMap<>();
    private final Clock clock;
    private final Path file;
    private final Executor io;
    private final Consumer<Exception> errors;
    private volatile long generation;
    private String cachedProfile;
    private String cachedCommand;
    private Map<String, Double> cachedScores;
    private int quietTicks;
    private boolean dirty;
    private CompletableFuture<Void> saving = CompletableFuture.completedFuture(null);
    private volatile boolean enabled = true;

    public CompletionMemory(Path file, Executor io, Clock clock, Consumer<Exception> errors) {
        this.file = file;
        this.io = io;
        this.clock = clock;
        this.errors = errors;
    }

    public void load(Executor client) {
        io.execute(() -> {
            try {
                var bytes = AtomicFiles.readExpendable(file, data -> decode(data) != null);
                if (bytes.isEmpty()) return;
                Entry[] entries = decode(bytes.get());
                client.execute(() -> {
                    for (Entry entry : entries) {
                        if (!bucket(entry.profile, entry.command).containsKey(lower(entry.text))) put(entry);
                    }
                });
            } catch (IOException | RuntimeException e) {
                errors.accept(e);
            }
        });
    }

    private static Entry[] decode(byte[] data) {
        try {
            Entry[] entries = JSON.fromJson(new String(data, StandardCharsets.UTF_8), Entry[].class);
            if (entries == null) return null;
            for (Entry e : entries) {
                if (e == null || e.profile == null || e.command == null || e.text == null
                        || !Double.isFinite(e.count)) return null;
            }
            return entries;
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    public void enabled(boolean value) {
        enabled = value;
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    private LinkedHashMap<String, Entry> bucket(String profile, String command) {
        return profiles.computeIfAbsent(profile, _ -> new HashMap<>())
                .computeIfAbsent(command, _ -> new LinkedHashMap<>());
    }

    private void put(Entry entry) {
        cachedScores = null;
        var values = bucket(entry.profile, entry.command);
        values.putLast(lower(entry.text), entry);
        if (values.size() > 500) values.pollFirstEntry();
    }

    Map<String, Double> scores(String profile, String command) {
        if (!enabled || profile.isBlank()) return Map.of();
        // A common half-life factor does not change the order between writes.
        if (cachedScores != null && profile.equals(cachedProfile) && command.equals(cachedCommand)) {
            return cachedScores;
        }
        long now = clock.millis();
        Map<String, Double> scores = new HashMap<>();
        bucket(profile, command).forEach((key, entry) -> scores.put(key, entry.score(now)));
        cachedCommand = command;
        cachedProfile = profile;
        cachedScores = scores;
        return scores;
    }

    List<String> names(String profile, String command) {
        if (!enabled || profile.isBlank()) return List.of();
        return bucket(profile, command).values().stream().map(Entry::text).toList();
    }

    void record(String profile, String command, String text) {
        if (!enabled || profile.isBlank() || text.isBlank()) return;
        long now = clock.millis();
        Entry old = bucket(profile, command).get(lower(text));
        put(new Entry(profile, command, text, old == null ? 1 : old.score(now) + 1, now));
        generation++;
        dirty = true;
        quietTicks = 0;
    }

    void forget(String profile, String command, String text) {
        if (bucket(profile, command).remove(lower(text)) == null) return;
        cachedScores = null;
        generation++;
        dirty = true;
        quietTicks = 0;
    }

    public void tick() {
        if (dirty && enabled && ++quietTicks >= 40) schedule();
    }

    private void schedule() {
        dirty = false;
        List<Entry> copy = new ArrayList<>();
        profiles.values().forEach(commands -> commands.values().forEach(values -> copy.addAll(values.values())));
        long token = generation;
        saving = CompletableFuture.runAsync(() -> save(token, copy), io);
    }

    private void save(long token, List<Entry> snapshot) {
        try {
            if (enabled && token == generation) AtomicFiles.write(file, JSON.toJson(snapshot).getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            errors.accept(e);
        }
    }

    public void flush() {
        if (dirty && enabled) schedule();
        saving.join();
    }
}
