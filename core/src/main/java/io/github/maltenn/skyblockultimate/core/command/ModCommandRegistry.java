package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** The feature words behind {@code /sbu}, looked up when typed because features come and go. */
public final class ModCommandRegistry implements ModCommands {
    private Thread commandThread;
    private Supplier<String> reader;
    private Consumer<String> writer;

    public void installClipboard(Supplier<String> read, Consumer<String> write) {
        reader = read;
        writer = write;
    }

    private final ClipboardText clipboard = new ClipboardText() {
        @Override public Optional<String> read() {
            if (commandThread != Thread.currentThread() || reader == null) return Optional.empty();
            try {
                return Optional.ofNullable(reader.get()).filter(s -> s.length() <= 65536
                        && s.getBytes(StandardCharsets.UTF_8).length <= 65536);
            } catch (RuntimeException unavailable) {
                return Optional.empty();
            }
        }

        @Override public boolean write(String text) {
            if (commandThread != Thread.currentThread() || writer == null) return false;
            try {
                writer.accept(text);
                return true;
            } catch (RuntimeException unavailable) {
                return false;
            }
        }
    };

    public ClipboardText clipboard() { return clipboard; }

    /** What to tell the player, and whether the command did its work. An empty text says nothing. */
    public record Reply(boolean done, String text) {}

    private record Entry(Id owner, Command command) {}

    private static final Pattern WORD = Pattern.compile("[a-z0-9]{2,16}");
    private final ClientThread thread;
    private final ErrorSink errors;
    private final TreeMap<String, Entry> running = new TreeMap<>();
    /** Words seen this session, so a switched off feature can be named. */
    private final TreeMap<String, Id> known = new TreeMap<>();

    public ModCommandRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    @Override
    public Subscription add(Id owner, String word, Command command) {
        thread.check("ModCommands.add");
        if (!WORD.matcher(word).matches()) throw new IllegalArgumentException("Not a command word: " + word);
        var entry = new Entry(owner, command);
        var other = running.putIfAbsent(word, entry);
        if (other != null) throw new IllegalArgumentException("/sbu " + word + " belongs to " + other.owner);
        known.put(word, owner);
        return () -> {
            thread.check("ModCommands.close");
            running.remove(word, entry);
        };
    }

    /** @param line everything typed after {@code /sbu} */
    public Reply run(String line) {
        thread.check("ModCommands.run");
        String text = line.strip();
        int space = text.indexOf(' ');
        String word = (space < 0 ? text : text.substring(0, space)).toLowerCase(Locale.ROOT);
        var entry = running.get(word);
        if (entry == null) {
            Id owner = known.get(word);
            return new Reply(false, owner == null ? "No command /sbu " + word
                    : "/sbu " + word + " is not on here. See /sbu settings " + owner);
        }
        Thread previous = commandThread;
        commandThread = Thread.currentThread();
        try {
            return new Reply(true, entry.command.run(space < 0 ? "" : text.substring(space + 1).strip()));
        } catch (IllegalArgumentException e) {
            return new Reply(false, e.getMessage() == null ? "Cannot read that" : e.getMessage());
        } catch (RuntimeException | LinkageError | AssertionError e) {
            commandThread = previous;
            errors.report(entry.owner, "command /sbu " + word, e);
            return new Reply(false, "/sbu " + word + " failed");
        } finally {
            commandThread = previous;
        }
    }

    /** Whole lines after {@code /sbu} that continue what is typed. */
    public List<String> suggest(String typed) {
        thread.check("ModCommands.suggest");
        String lower = typed.toLowerCase(Locale.ROOT);
        int space = lower.indexOf(' ');
        if (space < 0) return running.keySet().stream().filter(word -> word.startsWith(lower)).toList();
        String word = lower.substring(0, space);
        var entry = running.get(word);
        if (entry == null) return List.of();
        String rest = lower.substring(space + 1);
        var lines = new ArrayList<String>();
        Thread previous = commandThread;
        commandThread = null;
        try {
            for (String option : entry.command.suggest(typed.substring(space + 1))) {
                if (option.toLowerCase(Locale.ROOT).startsWith(rest)) lines.add(word + " " + option);
            }
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(entry.owner, "command suggestions", e);
        } finally {
            commandThread = previous;
        }
        return List.copyOf(lines);
    }
}
