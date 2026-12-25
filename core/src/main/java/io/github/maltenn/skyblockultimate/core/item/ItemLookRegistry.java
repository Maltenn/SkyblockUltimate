package io.github.maltenn.skyblockultimate.core.item;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** One account per client. Access order changes only in memory until an edit or shutdown. */
public final class ItemLookRegistry implements ItemLooks {
    private record Data(int version, Map<String, Look> looks) {}

    private final Map<String, Look> entries = new LinkedHashMap<>(LIMIT, .75f, true);
    private final Path folder;
    private final SaveSlot saves;
    private final Consumer<String> problems;
    private final Gson gson = new Gson();
    private Path file;
    private Entry active;
    private Predicate<String> drawable;
    private Function<String, List<String>> suggestions;
    private boolean touched;
    private Armor armor;
    private boolean hasArmor;

    public void installArmor(Armor options) { armor = options; }
    @Override public Armor armor() { return armor; }

    public ItemLookRegistry(Path folder, Executor io, Consumer<String> problems) {
        this.folder = folder;
        this.problems = problems;
        saves = new SaveSlot(io, e -> problems.accept("Cannot save item looks: " + e));
    }

    public void install(UUID account, Predicate<String> models, Function<String, List<String>> complete) {
        flush();
        entries.clear();
        hasArmor = false;
        file = folder.resolve(account + ".json");
        drawable = models;
        suggestions = complete;
        try {
            var saved = AtomicFiles.read(file, bytes -> decode(bytes) != null);
            saved.ifPresent(bytes -> replace(decode(bytes)));
            if (saved.isEmpty() && Files.exists(file)) {
                problems.accept("Item looks could not be read; none loaded");
            }
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot read item looks: " + e.getClass().getSimpleName());
        }
    }

    /** Null when damaged, so the previous save is read instead. */
    private Map<String, Look> decode(byte[] bytes) {
        try {
            Data data = gson.fromJson(new String(bytes, UTF_8), Data.class);
            return (data.version == 1 || data.version == 2) && valid(data.looks) ? data.looks : null;
        } catch (RuntimeException damaged) {
            return null;
        }
    }

    private static boolean valid(Map<String, Look> map) {
        return map.size() <= LIMIT && map.entrySet().stream().allMatch(e ->
                !e.getKey().isBlank() && e.getKey().length() <= 64 && e.getValue() != null
                        && !e.getValue().equals(Look.ORIGINAL));
    }

    @Override public boolean available() { return drawable != null; }
    @Override public boolean drawable(String model) { return available() && drawable.test(model); }
    @Override public List<String> suggestModels(String prefix) {
        return available() ? suggestions.apply(prefix) : List.of();
    }

    @Override public Map<String, Look> saved() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    public boolean empty() { return active == null || entries.isEmpty(); }

    public boolean armorActive() { return active != null && hasArmor; }

    private void replace(Map<String, Look> looks) {
        entries.clear();
        entries.putAll(looks);
        hasArmor = looks.values().stream().anyMatch(Look::hasArmor);
    }

    public Look find(String uuid) {
        if (empty()) return null;
        Look look = entries.get(uuid);
        if (look != null) touched = true;
        return look;
    }

    @Override public Handle show() {
        active = new Entry();
        return active;
    }

    private final class Entry implements Handle {
        @Override public void set(Map<String, Look> looks) {
            if (active != this || !available()) return;
            if (!valid(looks)) throw new IllegalArgumentException("Invalid item looks");
            replace(looks);
            save();
        }

        @Override public void close() {
            if (active == this) active = null;
        }
    }

    private void save() {
        saves.later(file, gson.toJson(new Data(2, entries)).getBytes(UTF_8));
        touched = false;
    }

    public void flush() {
        if (touched) save();
        saves.flush();
    }
}
