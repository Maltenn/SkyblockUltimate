package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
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
        @Override public Optional<String> read() { return read(65536); }

        @Override public Optional<String> read(int mostBytes) {
            int most = Math.min(mostBytes, 2 * 1024 * 1024);
            if (commandThread != Thread.currentThread() || reader == null) return Optional.empty();
            try {
                return Optional.ofNullable(reader.get()).filter(s -> s.length() <= most
                        && s.getBytes(StandardCharsets.UTF_8).length <= most);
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
    public record Reply(boolean done, String text, String fill) {
        /** @param fill what a click puts into the chat box, empty for nothing */
        public Reply {}

        public Reply(boolean done, String text) {
            this(done, text, "");
        }

        Reply(CommandHelp.Answer answer) {
            this(false, answer.text(), answer.fill());
        }
    }

    /** A chat line whose button runs {@code command}, one of the mod's own. */
    public record Offer(Id owner, String line, String button, String command) {}

    private Consumer<Offer> chat = offer -> { };

    public void installOffers(Consumer<Offer> write) {
        chat = write;
    }

    @Override
    public void offer(Id owner, String line, String button, String word, String input) {
        thread.check("ModCommands.offer");
        var entry = running.get(word);
        if (entry == null || !entry.owner.equals(owner)) {
            throw new IllegalArgumentException("/sbu " + word + " is not a command of " + owner);
        }
        chat.accept(new Offer(owner, line, button, ("/sbu " + word + " " + input).strip()));
    }

    private record Entry(Id owner, Command command) {}

    private static final Pattern WORD = Pattern.compile("[a-z0-9]{2,16}");
    private final ClientThread thread;
    private final ErrorSink errors;
    private final TreeMap<String, Entry> running = new TreeMap<>();
    /** Words seen this session, so a switched off feature can be named. */
    private final TreeMap<String, Id> known = new TreeMap<>();

    private final CommandHelp help;

    public ModCommandRegistry(ClientThread thread, ErrorSink errors) {
        this(thread, errors, ignored -> FeatureState.DISABLED, () -> false);
    }

    /** @param states the state of a feature, to say why its command does not work now */
    public ModCommandRegistry(ClientThread thread, ErrorSink errors, Function<Id, FeatureState> states,
                              BooleanSupplier paused) {
        this.thread = thread;
        this.errors = errors;
        help = new CommandHelp(states, paused, () -> {
            var words = new TreeMap<String, Id>();
            running.forEach((word, entry) -> words.put(word, entry.owner));
            return words;
        });
    }

    /** {@code /sbu help}, and why a command does not work now. */
    public CommandHelp help() {
        return help;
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
            // An add-on's command that ran before: the table does not know it.
            if (owner != null && CommandTable.of(word).isEmpty()) {
                var why = help.unavailable(word, owner, "");
                if (why.isPresent()) return new Reply(why.get());
            }
            return new Reply(help.unknown(text));
        }
        Thread previous = commandThread;
        commandThread = Thread.currentThread();
        try {
            return new Reply(true, entry.command.run(
                    space < 0 ? "" : CommandTable.translate(word, text.substring(space + 1).strip())));
        } catch (IllegalArgumentException e) {
            return new Reply(false, e.getMessage() == null 
                    ? "Cannot use that. See /sbu help " + word : e.getMessage());
        } catch (RuntimeException | LinkageError | AssertionError e) {
            commandThread = previous;
            errors.report(entry.owner, "command /sbu " + word, e);
            return new Reply(false, "/sbu " + word + " stopped with an error. See /sbu diagnostics", "/sbu diagnostics");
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
            String own = CommandTable.translate(word, rest);
            int verb = rest.indexOf(' ');
            // After a usual verb comes what the command offers after its own.
            if (lines.isEmpty() && verb > 0 && !own.isEmpty() && !own.equals(rest.strip())) {
                String after = rest.substring(verb + 1);
                String start = after.isBlank() ? own + " " : own.substring(0, own.length() - after.strip().length());
                for (String option : entry.command.suggest(start + after)) {
                    if (option.toLowerCase(Locale.ROOT).startsWith(start + after)) {
                        lines.add(word + " " + rest.substring(0, verb + 1) + option.substring(start.length()));
                    }
                }
            }
            if (lines.isEmpty()) CommandTable.suggest(word, rest).forEach(fixed -> lines.add(word + " " + fixed));
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(entry.owner, "command suggestions", e);
        } finally {
            commandThread = previous;
        }
        return List.copyOf(lines);
    }
}
