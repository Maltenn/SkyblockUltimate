package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Kind;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * The lines our filters kept out of the chat, for the chat search. In memory only: they are never
 * written to disk, and only the newest {@link #LIMIT} are kept. Client thread only.
 */
public final class HiddenLines {
    static final int LIMIT = 300;

    /** @param owner the feature that hid it */
    public record Entry(String text, Id owner, Optional<Kind> kind, long atMillis) {}

    private final LongSupplier clock;
    private final ArrayDeque<Entry> entries = new ArrayDeque<>();

    HiddenLines(LongSupplier clock) {
        this.clock = clock;
    }

    void add(String text, Id owner, Optional<Kind> kind) {
        if (text.isBlank()) return;
        entries.addFirst(new Entry(text, owner, kind, clock.getAsLong()));
        if (entries.size() > LIMIT) entries.removeLast();
    }

    /** Newest first. */
    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public void clear() {
        entries.clear();
    }
}
