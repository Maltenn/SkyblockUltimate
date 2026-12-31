package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The {@link ChatFilter} service. The platform asks {@link #decide} for every chat line it is
 * about to show. A filter that throws is reported against its feature and the line is kept, so a
 * broken filter can only ever show too much, never hide chat.
 */
public final class ChatFilterRegistry implements ChatFilter {
    /** Longer lines are always shown as they are. */
    public static final int MAX_LINE = 2_000;

    private record Entry(Id owner, Filter filter) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> filters = new ArrayList<>();
    /** How many entries at the end of {@link #filters} came through {@link #addLast}. */
    private int last;
    private final Set<Id> reported = new HashSet<>();
    private final Set<Id> layoutErrors = new HashSet<>();
    private long decorated;
    private long hidden;
    private long replaced;

    public ChatFilterRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription add(Id owner, Filter filter) {
        thread.check("ChatFilter.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(filter));
        filters.add(filters.size() - last, entry);
        return () -> filters.remove(entry);
    }

    private record Listener(Id owner, Consumer<String> listener) {}
    private final List<Listener> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final HiddenLines hiddenLines = new HiddenLines(System::currentTimeMillis);

    @Override
    public Subscription onShown(Id owner, Consumer<String> listener) {
        thread.check("ChatFilter.onShown");
        var entry = new Listener(Objects.requireNonNull(owner), Objects.requireNonNull(listener));
        listeners.add(entry);
        return () -> listeners.remove(entry);
    }

    @Override
    public Subscription addLast(Id owner, Filter filter) {
        thread.check("ChatFilter.addLast");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(filter));
        filters.add(entry);
        last++;
        return () -> {
            if (filters.remove(entry)) last--;
        };
    }

    private java.util.function.Consumer<String> ear = line -> { };
    private java.util.function.BooleanSupplier listening = () -> false;

    /** The mod itself listens to the lines that show, for what it would say too; nothing at all while it does not. */
    public void hear(java.util.function.Consumer<String> ear, java.util.function.BooleanSupplier listening) {
        this.ear = Objects.requireNonNull(ear);
        this.listening = Objects.requireNonNull(listening);
    }

    private Predicate<List<String>> chat = lines -> false;

    /** @param chat takes these lines out of the shown chat, all or none, and says whether it did */
    public void onTakeBack(Predicate<List<String>> chat) {
        this.chat = Objects.requireNonNull(chat);
    }

    @Override
    public boolean takeBack(Id owner, List<String> lines, Kind kind) {
        thread.check("ChatFilter.takeBack");
        if (lines.stream().allMatch(String::isBlank) || !chat.test(List.copyOf(lines))) return false;
        for (String line : lines) if (!line.isBlank()) hiddenLines.add(line, owner, Optional.of(kind));
        return true;
    }

    private record Group(Id owner, Folder folder) {}
    private final List<Group> groups = new java.util.concurrent.CopyOnWriteArrayList<>();

    @Override
    public Subscription addFold(Id owner, Folder folder) {
        thread.check("ChatFilter.addFold");
        var group = new Group(Objects.requireNonNull(owner), Objects.requireNonNull(folder));
        groups.add(group);
        return () -> groups.remove(group);
    }

    public void fold(String line, FoldSink sink) {
        for (Group entry : groups) {
            Id before = CostMeter.enter(entry.owner());
            try {
                entry.folder().fold(line, (preceding, clickable, label) -> {
                    if (!sink.apply(preceding, clickable, label)) return false;
                    // Without a label the whole group is gone from the chat, not only this line.
                    if (label.isEmpty()) {
                        preceding.forEach(earlier -> hiddenLines.add(earlier, entry.owner(), Optional.empty()));
                        hiddenLines.add(line, entry.owner(), Optional.empty());
                    }
                    return true;
                });
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "chat fold", e);
            } finally {
                CostMeter.leave(before);
            }
        }
    }

    /** What to do with one line. Call on the client thread. */
    public Decision decide(String line) {
        return decide(line, null);
    }

    public Decision decide(String line, List<String> hover) {
        Decision decision = choose(line, hover);
        // A line in our own shorter words told the player just as well.
        if (!decision.hide() && listening.getAsBoolean()) {
            ear.accept(decision.replacement().orElse(line));
        }
        if (!decision.hide() && decision.replacement().isEmpty()) {
            for (Listener entry : listeners) {
                try {
                    entry.listener().accept(line);
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    errors.report(entry.owner(), "chat shown", e);
                }
            }
        }
        return decision;
    }

    private Decision choose(String line, List<String> hover) {
        if (filters.isEmpty() || line.length() > MAX_LINE) {
            return Decision.KEEP;
        }
        ChatDecorations merged = null;
        for (Entry entry : List.copyOf(filters)) {
            Id before = CostMeter.enter(entry.owner());
            try {
                Decision decision = hover == null ? entry.filter().decide(line) : entry.filter().decide(line, hover);
                if (decision == null || decision.keeps()) continue;
                if (decision.decorates()) {
                    if (merged == null) merged = new ChatDecorations();
                    merged.inline(decision.inline(), line.length());
                    if (!decision.layout().isEmpty() && !merged.layout(decision.layout(), line.length())
                            && layoutErrors.add(entry.owner())) {
                        errors.report(entry.owner(), "chat filter", new IllegalArgumentException("Invalid or second layout"));
                    }
                    for (Insert insert : decision.inserts()) {
                        if (!merged.insert(insert, line.length()) && reported.add(entry.owner())) {
                            errors.report(entry.owner(), "chat filter", new IllegalArgumentException("Invalid insert"));
                        }
                    }
                } else {
                    if (decision.hide()) {
                        hidden++;
                        hiddenLines.add(line, entry.owner(), kind(entry, line));
                    } else {
                        replaced++;
                    }
                    return decision;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "chat filter", e);
            } finally {
                CostMeter.leave(before);
            }
        }
        if (merged == null) return Decision.KEEP;
        Decision result = merged.result();
        if (result.decorates()) decorated++;
        return result;
    }

    private Optional<Kind> kind(Entry entry, String line) {
        try {
            return entry.filter().kind(line);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(entry.owner(), "chat filter kind", e);
            return Optional.empty();
        }
    }

    /** What the filters hid lately. */
    public HiddenLines hiddenLines() {
        return hiddenLines;
    }

    public boolean isEmpty() {
        return filters.isEmpty() && groups.isEmpty() && listeners.isEmpty() && !listening.getAsBoolean();
    }

    /** Lines hidden and replaced since start, for {@code /sbu status}. */
    public String status() {
        return "Chat filter: " + filters.size() + " filters, " + hidden + " lines hidden, " + replaced + " replaced, " + decorated + " decorated";
    }
}
