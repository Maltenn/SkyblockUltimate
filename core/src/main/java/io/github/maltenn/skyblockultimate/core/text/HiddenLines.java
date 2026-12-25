package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * The lines our filters kept out of the chat ({@code /sbu chat hidden}). In memory only: they are never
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

    /**
     * The lines of one kind.
     *
     * @param kind empty when the feature does not say what it hid
     * @param last its newest line
     */
    public record Group(Id owner, Optional<Kind> kind, String last, int count) {
        boolean holds(Entry entry) {
            return owner.equals(entry.owner()) && name(kind).equals(name(entry.kind()));
        }

        private static String name(Optional<Kind> kind) {
            return kind.map(Kind::name).orElse("");
        }
    }

    /** Every kind once, the one that hid something last first. */
    public List<Group> groups() {
        var groups = new ArrayList<Group>();
        for (Entry entry : entries) {
            int at = 0;
            while (at < groups.size() && !groups.get(at).holds(entry)) at++;
            if (at == groups.size()) {
                groups.add(new Group(entry.owner(), entry.kind(), entry.text(), 1));
            } else {
                Group group = groups.get(at);
                groups.set(at, new Group(group.owner(), group.kind(), group.last(), group.count() + 1));
            }
        }
        return groups;
    }

    /** Shows this kind from now on and drops its lines here. False when only the feature's settings can. */
    public boolean showAgain(Group group) {
        if (group.kind().isEmpty()) return false;
        group.kind().get().showAgain().run();
        entries.removeIf(group::holds);
        return true;
    }

    public void clear() {
        entries.clear();
    }
}
