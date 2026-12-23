package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ChatDisplayRegistry implements ChatDisplay {
    private record Entry(Id owner, Decorator decorator) {}

    private final ClientThread thread;
    private final ErrorSink errors;
    private final CopyOnWriteArrayList<Entry> entries = new CopyOnWriteArrayList<>();
    private final Set<Id> reported = new HashSet<>();
    private Runnable refresh = () -> {};

    public ChatDisplayRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    public void onRefresh(Runnable action) { refresh = action; }
    public boolean isEmpty() { return entries.isEmpty(); }

    @Override
    public void invalidate() { refresh.run(); }

    @Override
    public Subscription add(Id owner, Decorator decorator) {
        thread.check("ChatDisplay.add");
        var entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(decorator));
        entries.add(entry);
        invalidate();
        return () -> {
            if (entries.remove(entry)) invalidate();
        };
    }

    public Decision decorate(Line line) {
        int length = line.text().length();
        if (line.start() < 0 || line.start() >= length || length > ChatFilterRegistry.MAX_LINE) return Decision.KEEP;
        ChatDecorations merged = null;
        for (Entry entry : entries) {
            try {
                Decision decision = entry.decorator.decorate(line);
                if (decision.keeps()) continue;
                if (!decision.decorates()) throw new IllegalArgumentException("Display cannot hide or replace chat");
                if (merged == null) merged = new ChatDecorations();
                merged.inline(decision.inline(), length);
                if (!decision.layout().isEmpty() && !merged.layout(decision.layout(), length)) {
                    throw new IllegalArgumentException("Invalid or second layout");
                }
                for (var insert : decision.inserts()) {
                    if (!merged.insert(insert, length)) throw new IllegalArgumentException("Invalid insert");
                }
            } catch (RuntimeException | LinkageError | AssertionError error) {
                if (reported.add(entry.owner)) errors.report(entry.owner, "chat display", error);
                return Decision.KEEP;
            }
        }
        return merged == null ? Decision.KEEP : merged.result();
    }
}
