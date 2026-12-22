package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Merges in opening order and exposes one immutable snapshot for the client tick. */
public final class DropSizeRegistry implements DropSizes {
    private final ClientThread thread;
    private final Map<Entry, Map<Rarity, Integer>> entries = new LinkedHashMap<>();
    private Map<Rarity, Integer> current = Map.of();
    private boolean available;

    public DropSizeRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(Map<Rarity, Integer> percents) {
        thread.check("DropSizes.show");
        Entry entry = new Entry();
        entries.put(entry, DropSizes.normalize(percents));
        merge();
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Map<Rarity, Integer> percents) {
            thread.check("DropSizes.set");
            if (entries.replace(this, DropSizes.normalize(percents)) != null) merge();
        }

        @Override
        public void close() {
            thread.check("DropSizes.close");
            if (entries.remove(this) != null) merge();
        }
    }

    private void merge() {
        // The usual single owner already supplied an immutable snapshot.
        if (entries.size() <= 1) {
            current = entries.isEmpty() ? Map.of() : entries.values().iterator().next();
            return;
        }
        Map<Rarity, Integer> merged = new HashMap<>();
        entries.values().forEach(merged::putAll);
        if (!current.equals(merged)) current = Map.copyOf(merged);
    }

    public Map<Rarity, Integer> current() {
        thread.check("DropSizes.current");
        return current;
    }

    public int handles() {
        thread.check("DropSizes.handles");
        return entries.size();
    }

    public void report(boolean value) {
        thread.check("DropSizes.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("DropSizes.available");
        return available;
    }
}
