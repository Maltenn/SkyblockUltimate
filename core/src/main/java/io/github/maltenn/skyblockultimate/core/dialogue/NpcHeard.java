package io.github.maltenn.skyblockultimate.core.dialogue;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * What NPCs have told the player before: the dialogue box is for news, so a line they have read stays in chat the next
 * time (Marc, 2026-12-30: the box is "an annoyance rather than a benefit"). Numbers do not count: "Come back in 3
 * minutes" and "in 2 minutes" are the same line. Kept as hashes in a local file; nothing is sent anywhere. Client
 * thread, except the write.
 */
public final class NpcHeard {
    /** More lines than SkyBlock's NPCs have; the oldest go first. */
    static final int LIMIT = 8000;
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[,.]\\d+)*");

    private final Set<Integer> heard = new LinkedHashSet<>();
    private final Path file;
    private final Executor io;
    private final Consumer<String> problems;
    private volatile long revision;

    public NpcHeard(Path file, Executor io, Consumer<String> problems) {
        this.file = file;
        this.io = io;
        this.problems = problems;
        try {
            AtomicFiles.readExpendable(file, NpcHeard::valid).ifPresent(bytes -> heard.addAll(decode(bytes)));
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot read what NPCs have said: " + e);
        }
    }

    private static Set<Integer> decode(byte[] bytes) {
        Set<Integer> out = new LinkedHashSet<>();
        JsonParser.parseString(new String(bytes, UTF_8)).getAsJsonObject().getAsJsonArray("lines")
                .forEach(line -> out.add(line.getAsInt()));
        return out;
    }

    private static boolean valid(byte[] bytes) {
        try {
            decode(bytes);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static int key(String who, String line) {
        return (who + ": " + NUMBER.matcher(line.strip()).replaceAll("#")).hashCode();
    }

    public boolean knows(String who, String line) {
        return heard.contains(key(who, line));
    }

    /** Keeps the lines the player has read; writes only when there is news. */
    public void remember(String who, List<String> lines) {
        boolean news = false;
        for (String line : lines) {
            news |= heard.add(key(who, line));
        }
        if (!news) {
            return;
        }
        while (heard.size() > LIMIT) {
            heard.remove(heard.iterator().next());
        }
        long next = ++revision;
        List<Integer> rows = List.copyOf(heard);
        io.execute(() -> write(next, rows));
    }

    private synchronized void write(long current, List<Integer> rows) {
        if (current != revision) {
            return; // a newer one follows
        }
        try {
            AtomicFiles.write(file, new Gson().toJson(Map.of("version", 1, "lines", rows)).getBytes(UTF_8));
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot save what NPCs have said: " + e);
        }
    }
}
