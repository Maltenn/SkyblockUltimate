package io.github.maltenn.skyblockultimate.core.setting;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * The player's styles by name, in {@code styles.json}: each is a {@link StyleCode} code, so a saved
 * style and a shared one are the same thing. The launcher reads the file to offer them too.
 */
public final class SavedStyles {
    public static final int MOST = 24;
    public static final int NAME_LENGTH = 20;
    /** The mix the player had before another style or look replaced it. */
    public static final String LAST = "Last mix";

    /** @param last whether the mod kept it by itself, before something replaced the player's mix */
    public record Entry(String name, String code, boolean last) {
    }

    private final Path file;
    private final Executor io;
    private final Consumer<String> problems;
    private final List<Entry> entries = new ArrayList<>();

    public SavedStyles(Path file, Executor io, Consumer<String> problems) {
        this.file = file;
        this.io = io;
        this.problems = problems;
        try {
            AtomicFiles.read(file, bytes -> decode(bytes).isPresent()).flatMap(SavedStyles::decode)
                    .ifPresent(entries::addAll);
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot read the saved styles: " + e);
        }
    }

    private static Optional<List<Entry>> decode(byte[] bytes) {
        try {
            JsonObject root = JsonParser.parseString(new String(bytes, UTF_8)).getAsJsonObject();
            if (root.get("version").getAsInt() != 1) {
                return Optional.empty();
            }
            List<Entry> read = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("styles")) {
                try {
                    JsonObject style = element.getAsJsonObject();
                    String name = clean(style.get("name").getAsString());
                    if (!name.isEmpty()) {
                        // No limit here: naming the last mix or putting a style back can go past MOST.
                        read.add(new Entry(name, style.get("code").getAsString(),
                                style.has("last") && style.get("last").getAsBoolean()));
                    }
                } catch (RuntimeException e) {
                    // one damaged style must not lose the others
                }
            }
            return Optional.of(read);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public boolean full() {
        return entries.stream().filter(entry -> !entry.last()).count() >= MOST - 1;
    }

    /** Adds a style, its name made unique with a number, and returns it; empty when the list is full. */
    public Optional<Entry> add(String name, String code) {
        if (full()) {
            return Optional.empty();
        }
        Entry entry = new Entry(free(clean(name), -1), code, false);
        entries.add(entry);
        save();
        return Optional.of(entry);
    }

    /** Keeps the mix that is about to be replaced, in place of the one kept before. */
    public void keepLast(String code) {
        if (entries.stream().anyMatch(entry -> entry.code().equals(code))) {
            return;
        }
        entries.removeIf(Entry::last);
        entries.addFirst(new Entry(LAST, code, true));
        save();
    }

    /** Renames a style; a kept mix becomes one of the player's own by it. An empty name changes nothing. */
    public Entry rename(Entry entry, String name) {
        int at = entries.indexOf(entry);
        String wanted = clean(name);
        if (at < 0 || wanted.isEmpty() || wanted.equals(entry.name())) {
            return entry;
        }
        Entry renamed = new Entry(free(wanted, at), entry.code(), false);
        entries.set(at, renamed);
        save();
        return renamed;
    }

    /** Gives a style another look and keeps its name. */
    public Entry replace(Entry entry, String code) {
        int at = entries.indexOf(entry);
        if (at < 0) {
            return entry;
        }
        Entry replaced = new Entry(entry.name(), code, false);
        entries.set(at, replaced);
        save();
        return replaced;
    }

    /** Takes a style out and returns where it was, or -1. */
    public int remove(Entry entry) {
        int at = entries.indexOf(entry);
        if (at >= 0) {
            entries.remove(at);
            save();
        }
        return at;
    }

    /** Puts a removed style back. */
    public void restore(Entry entry, int at) {
        entries.add(Math.clamp(at, 0, entries.size()), entry);
        save();
    }

    private String free(String name, int except) {
        String base = name.isEmpty() ? "My style" : name;
        String free = base;
        for (int i = 2; taken(free, except); i++) {
            String number = " " + i;
            free = cut(base, NAME_LENGTH - number.length()) + number;
        }
        return free;
    }

    private boolean taken(String name, int except) {
        for (int i = 0; i < entries.size(); i++) {
            if (i != except && entries.get(i).name().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /** One line without control or colour characters, cut to {@link #NAME_LENGTH}. */
    public static String clean(String name) {
        StringBuilder out = new StringBuilder();
        name.codePoints().filter(c -> c >= ' ' && c != 127 && c != '§' && !Character.isISOControl(c))
                .limit(NAME_LENGTH).forEach(out::appendCodePoint);
        String clean = out.toString().strip();
        return cut(clean, NAME_LENGTH);
    }

    /** Never cuts a character of two {@code char}s, such as an emoji, in half. */
    private static String cut(String text, int length) {
        if (text.length() <= length) {
            return text;
        }
        return text.substring(0, Character.isHighSurrogate(text.charAt(length - 1)) ? length - 1 : length).strip();
    }

    private void save() {
        JsonArray styles = new JsonArray();
        for (Entry entry : entries) {
            JsonObject style = new JsonObject();
            style.addProperty("name", entry.name());
            style.addProperty("code", entry.code());
            if (entry.last()) {
                style.addProperty("last", true);
            }
            styles.add(style);
        }
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.add("styles", styles);
        byte[] bytes = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root).getBytes(UTF_8);
        io.execute(() -> {
            try {
                AtomicFiles.write(file, bytes);
            } catch (IOException e) {
                problems.accept("Cannot save the styles: " + e);
            }
        });
    }
}
