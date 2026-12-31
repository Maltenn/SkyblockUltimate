package io.github.maltenn.skyblockultimate.core.text;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.GameLanguage;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import io.github.maltenn.skyblockultimate.core.text.Glossary.Piece;
import io.github.maltenn.skyblockultimate.core.text.Glossary.Place;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** The glossary of Minecraft's language: ours from the jar, with the player's own file before it. Client thread only. */
public final class GlossaryStore implements GameLanguage {
    private static final long LARGEST = 1 << 20;
    private static final int KEPT = 512;
    private static final Glossary NONE = Glossary.read("", problem -> { });

    private record Line(Place place, String text) {}

    private final Path directory;
    private final SaveSlot saves;
    private final Consumer<String> problems;
    private final Map<Line, List<Piece>> memo = new LinkedHashMap<>(128, .75f, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<Line, List<Piece>> eldest) {
            return size() > KEPT;
        }
    };
    private String code = "en";
    private String ownText = "";
    /** The player's file is there and could not be read: it is not written over. */
    private boolean unread;
    private Glossary own = NONE;
    private Glossary glossary = NONE;
    private int bundled;
    private Runnable refresh = () -> { };
    private boolean active;

    public GlossaryStore(Path directory, Executor io, Consumer<String> problems) {
        this.directory = directory;
        this.problems = problems;
        saves = new SaveSlot(io, e -> problems.accept("Cannot save your language file: " + e));
    }

    /** What is drawn from kept text has to be made again. */
    public void onRefresh(Runnable action) {
        refresh = action;
    }

    public void flush() {
        saves.flush();
    }

    /** Minecraft's language, such as {@code de_at}. Cheap to call again with the same one. */
    public void language(String minecraft) {
        int cut = minecraft.indexOf('_');
        String next = (cut < 0 ? minecraft : minecraft.substring(0, cut)).toLowerCase(Locale.ROOT);
        if (next.equals(code)) return;
        code = next.chars().allMatch(c -> c >= 'a' && c <= 'z') ? next : "en"; // it becomes a file name
        if (active) load();
    }

    private void load() {
        Glossary ours = NONE;
        try (InputStream in = GlossaryStore.class.getResourceAsStream("/skyblockultimate/languages/" + code + ".txt")) {
            if (in != null) ours = Glossary.read(new String(in.readAllBytes(), UTF_8), problems);
        } catch (IOException e) {
            problems.accept("Cannot read the words for " + code + ": " + e);
        }
        bundled = ours.size();
        ownText = "";
        unread = false;
        saves.flush();
        try {
            Path file = file();
            if (Files.exists(file)) {
                if (Files.size(file) > LARGEST) throw new IOException("larger than 1 MB");
                ownText = new String(Files.readAllBytes(file), UTF_8);
            }
        } catch (IOException e) {
            unread = true;
            problems.accept("Cannot read your language file: " + e);
        }
        use(ours, Glossary.read(ownText, problem -> problems.accept(file().getFileName() + ": " + problem)));
    }

    private void use(Glossary ours, Glossary mine) {
        own = mine;
        glossary = mine.size() == 0 ? ours : mine.over(ours);
        memo.clear();
        refresh.run();
    }

    private Path file() {
        return directory.resolve(code + ".txt");
    }

    public boolean enabled() {
        return active && glossary.size() > 0;
    }

    /** The line in the player's language, or an empty list when it stays as it is. */
    public List<Piece> line(Place place, String text) {
        if (!enabled()) return List.of();
        var key = new Line(place, text);
        List<Piece> known = memo.get(key);
        if (known == null) {
            known = glossary.line(place, text);
            memo.put(key, known);
        }
        return known;
    }

    /** The same as plain text; the line itself when it stays as it is. */
    public String plain(Place place, String text) {
        var pieces = line(place, text);
        if (pieces.isEmpty()) return text;
        var out = new StringBuilder();
        for (Piece piece : pieces) {
            if (piece.own() != null) out.append(piece.own());
            else out.append(text, piece.from(), piece.to());
        }
        return out.toString();
    }

    /** One word, or itself. */
    public String word(String list, String english) {
        return enabled() ? glossary.word(list, english).orElse(english) : english;
    }

    @Override
    public Subscription activate() {
        active = true;
        load();
        return () -> {
            active = false;
            use(NONE, NONE);
        };
    }

    @Override
    public Status status() {
        return new Status(code, bundled, own.size(), file().toString());
    }

    @Override
    public void reload() {
        load();
    }

    @Override
    public void add(String english, String words) {
        String line = english.strip() + " = " + words.strip();
        if (!Glossary.usable(english.strip()) || !Glossary.usable(words.strip()) || english.contains(" = ")
                || Glossary.read("[any]\n" + line, problem -> {
                    throw new IllegalArgumentException(problem);
                }).size() != 1) {
            throw new IllegalArgumentException("Up to 200 letters on each side, without color codes");
        }
        var lines = without(english.strip());
        int at = lines.indexOf("[any]");
        if (at < 0) {
            if (lines.isEmpty()) lines.add("# English = your words. After a change: /sbu language reload");
            lines.add("[any]");
            at = lines.size() - 1;
        }
        lines.add(at + 1, line);
        write(lines);
    }

    @Override
    public boolean remove(String english) {
        var lines = without(english.strip());
        if (lines.size() == lines().size()) return false;
        write(lines);
        return true;
    }

    private List<String> lines() {
        return ownText.isBlank() ? new ArrayList<>() : new ArrayList<>(ownText.lines().toList());
    }

    private List<String> without(String english) {
        var lines = lines();
        lines.removeIf(line -> line.strip().startsWith(english + " = "));
        return lines;
    }

    private void write(List<String> lines) {
        if (unread) throw new IllegalArgumentException("Your file cannot be read right now: " + file());
        saves.later(file(), (String.join("\n", lines) + "\n").getBytes(UTF_8));
        load(); // flushes first
    }
}
