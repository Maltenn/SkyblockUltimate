package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Merges in opening order and exposes one immutable snapshot for the client tick. */
public final class DropOutlineRegistry implements DropOutlines {
    private final ClientThread thread;
    private final LinkedHashMap<Entry, Rules> entries = new LinkedHashMap<>();
    private static final Rules EMPTY = new Rules(Map.of(), 24, 40);
    private Rules current = EMPTY;
    private boolean available;

    public DropOutlineRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(Rules rules) {
        thread.check("DropOutlines.show");
        Entry entry = new Entry();
        entries.put(entry, java.util.Objects.requireNonNull(rules));
        merge();
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Rules rules) {
            thread.check("DropOutlines.set");
            if (entries.replace(this, java.util.Objects.requireNonNull(rules)) != null) merge();
        }

        @Override
        public void close() {
            thread.check("DropOutlines.close");
            if (entries.remove(this) != null) merge();
        }
    }

    private void merge() {
        // The usual single owner already supplied an immutable snapshot.
        if (entries.size() <= 1) {
            current = entries.isEmpty() ? EMPTY : entries.values().iterator().next();
            return;
        }
        var merged = new HashMap<Rarity, Integer>();
        entries.values().forEach(rule -> merged.putAll(rule.colors()));
        Rules last = entries.lastEntry().getValue();
        var next = new Rules(merged, last.range(), last.maxItems());
        if (!current.equals(next)) current = next;
    }

    public Rules current() {
        thread.check("DropOutlines.current");
        return current;
    }

    public int handles() {
        thread.check("DropOutlines.handles");
        return entries.size();
    }

    public void report(boolean value) {
        thread.check("DropOutlines.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("DropOutlines.available");
        return available;
    }
}
