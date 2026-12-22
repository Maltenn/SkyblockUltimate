package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;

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
        filters.add(entry);
        return () -> filters.remove(entry);
    }

    /** What to do with one line. Call on the client thread. */
    public Decision decide(String line) {
        return decide(line, null);
    }

    public Decision decide(String line, List<String> hover) {
        if (filters.isEmpty() || line.length() > MAX_LINE) {
            return Decision.KEEP;
        }
        List<Insert> merged = null;
        List<Range> layout = List.of();
        for (Entry entry : List.copyOf(filters)) {
            try {
                Decision decision = hover == null ? entry.filter().decide(line) : entry.filter().decide(line, hover);
                if (decision == null || decision.keeps()) continue;
                if (decision.decorates()) {
                    if (!decision.layout().isEmpty()) {
                        if (layout.isEmpty() && valid(decision.layout(), line.length())) {
                            layout = decision.layout();
                        } else if (layoutErrors.add(entry.owner())) {
                            errors.report(entry.owner(), "chat filter", new IllegalArgumentException(
                                    layout.isEmpty() ? "Invalid layout" : "Second layout"));
                        }
                    }
                    for (Insert insert : decision.inserts()) {
                        if (insert.at() < 0 || insert.at() > line.length()
                                || insert.spans().stream().mapToLong(span -> span.text().length()).sum() > 32) {
                            if (reported.add(entry.owner())) {
                                errors.report(entry.owner(), "chat filter", new IllegalArgumentException("Invalid insert"));
                            }
                            continue;
                        }
                        if (merged == null) merged = new ArrayList<>();
                        merged.add(insert);
                    }
                } else {
                    if (decision.hide()) {
                        hidden++;
                    } else {
                        replaced++;
                    }
                    return decision;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "chat filter", e);
            }
        }
        if (merged == null && layout.isEmpty()) return Decision.KEEP;
        if (merged != null) merged.sort(Comparator.comparingInt(Insert::at));
        decorated++;
        return new Decision(false, java.util.Optional.empty(), List.of(), java.util.Optional.empty(),
                merged == null ? List.of() : merged, layout);
    }

    private static boolean valid(List<Range> ranges, int length) {
        if (ranges.size() > 24) return false;
        for (int i = 0; i < ranges.size(); i++) {
            Range range = ranges.get(i);
            if (range.end() > length || range.colourOf() >= length) return false;
            for (int j = 0; j < i; j++) {
                Range other = ranges.get(j);
                if (range.start() < other.end() && other.start() < range.end()) return false;
            }
        }
        return true;
    }

    public boolean isEmpty() {
        return filters.isEmpty();
    }

    /** Lines hidden and replaced since start, for {@code /sbu status}. */
    public String status() {
        return "Chat filter: " + filters.size() + " filters, " + hidden + " lines hidden, " + replaced + " replaced, " + decorated + " decorated";
    }
}
