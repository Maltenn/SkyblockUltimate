package io.github.maltenn.skyblockultimate.core.text;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** One Minecraft account per client. Warps only detach the display, never reload the file. */
public final class TextRewriteStore implements TextRewrites {
    private final EnumMap<Place, RewriteIndex> indexes = new EnumMap<>(Place.class);
    private final Gson gson = new Gson();
    private final Path directory;
    private final SaveSlot saves;
    private final Consumer<String> problems;
    private Path file;
    private List<Rule> rules = List.of();
    private Runnable refresh = () -> {};
    private boolean active;

    public TextRewriteStore(Path directory, Executor io, Consumer<String> problems) {
        this.directory = directory;
        this.problems = problems;
        saves = new SaveSlot(io, e -> problems.accept("Cannot save text replacements: " + e));
    }

    public void account(UUID id) {
        if (active) throw new IllegalStateException("Select account before activation");
        file = directory.resolve(id + ".json");
        rules = List.of();
        if (!Files.exists(file)) return;
        try {
            if (Files.size(file) > 262144) throw new IllegalArgumentException();
            var array = JsonParser.parseString(Files.readString(file)).getAsJsonArray();
            if (array.size() > LIMIT) throw new IllegalArgumentException();
            for (var entry : array) {
                var object = entry.getAsJsonObject();
                for (String flag : List.of("enabled", "whole", "matchCase")) {
                    if (!object.getAsJsonPrimitive(flag).isBoolean()) throw new IllegalArgumentException();
                }
                if (!object.getAsJsonPrimitive("find").isString()
                        || !object.getAsJsonPrimitive("replace").isString()) throw new IllegalArgumentException();
            }
            rules = List.of(gson.fromJson(array, Rule[].class));
        } catch (IOException | RuntimeException damaged) {
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".damaged-" + UUID.randomUUID()));
                problems.accept("Damaged text replacements set aside. Starting empty.");
            } catch (IOException failure) {
                file = null;
                problems.accept("Cannot set aside text replacements: " + failure);
            }
        }
    }

    public void onRefresh(Runnable action) { refresh = action; }
    public void flush() { saves.flush(); }

    @Override
    public Subscription activate() {
        active = true;
        rebuild();
        return () -> {
            active = false;
            rebuild();
        };
    }

    @Override
    public List<Rule> rules() { return rules; }

    @Override
    public void save(List<Rule> updated) {
        if (updated.size() > LIMIT) throw new IllegalArgumentException("Maximum 100 rules");
        if (file == null) throw new IllegalArgumentException("Text replacement file unavailable");
        rules = List.copyOf(updated);
        saves.later(file, gson.toJson(rules).getBytes(UTF_8));
        rebuild();
    }

    private void rebuild() {
        boolean chat = enabled(Place.CHAT);
        indexes.clear();
        if (active) {
            for (Rule rule : rules) {
                if (!rule.enabled()) continue;
                for (Place place : rule.places()) {
                    indexes.computeIfAbsent(place, ignored -> new RewriteIndex()).add(rule);
                }
            }
        }
        if (chat || enabled(Place.CHAT)) refresh.run();
    }

    public boolean enabled(Place place) { return indexes.containsKey(place); }

    public List<RewriteIndex.Edit> edits(Place place, String line) {
        var index = indexes.get(place);
        return index == null ? List.of() : index.edits(line);
    }

    @Override
    public String preview(Place place, String text) {
        var result = new StringBuilder();
        int from = 0;
        for (var edit : edits(place, text)) {
            result.append(text, from, edit.start()).append(edit.replacement());
            from = edit.end();
        }
        return result.append(text, from, text.length()).toString();
    }
}
