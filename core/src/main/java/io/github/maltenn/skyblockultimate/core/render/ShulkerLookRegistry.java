package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.ShulkerLooks;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Merges in opening order and exposes one immutable snapshot for the client tick. */
public final class ShulkerLookRegistry implements ShulkerLooks {
    private final ClientThread thread;
    private final Map<Entry, Map<String, String>> entries = new LinkedHashMap<>();
    private Map<String, String> current = Map.of();
    private boolean available;

    public ShulkerLookRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(Map<String, String> dyes) {
        thread.check("ShulkerLooks.show");
        Entry entry = new Entry();
        entries.put(entry, ShulkerLooks.normalize(dyes));
        merge();
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Map<String, String> dyes) {
            thread.check("ShulkerLooks.set");
            if (entries.replace(this, ShulkerLooks.normalize(dyes)) != null) merge();
        }

        @Override
        public void close() {
            thread.check("ShulkerLooks.close");
            if (entries.remove(this) != null) merge();
        }
    }

    private void merge() {
        // The usual single owner already supplied an immutable snapshot.
        if (entries.size() <= 1) {
            current = entries.isEmpty() ? Map.of() : entries.values().iterator().next();
            return;
        }
        Map<String, String> merged = new HashMap<>();
        entries.values().forEach(merged::putAll);
        if (!current.equals(merged)) current = Map.copyOf(merged);
    }

    public Map<String, String> current() {
        thread.check("ShulkerLooks.current");
        return current;
    }

    public int handles() {
        thread.check("ShulkerLooks.handles");
        return entries.size();
    }

    public void report(boolean value) {
        thread.check("ShulkerLooks.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("ShulkerLooks.available");
        return available;
    }
}
