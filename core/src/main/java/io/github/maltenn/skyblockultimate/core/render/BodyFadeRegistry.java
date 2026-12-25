package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.BodyFades;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Merges in opening order and exposes one immutable snapshot of opacity by entity id. */
public final class BodyFadeRegistry implements BodyFades {
    private final ClientThread thread;
    private final Map<Entry, Map<Integer, Integer>> entries = new LinkedHashMap<>();
    private Map<Integer, Integer> current = Map.of();
    private boolean available;

    public BodyFadeRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle fade() {
        thread.check("BodyFades.fade");
        Entry entry = new Entry();
        entries.put(entry, Map.of());
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Set<Integer> ids, int opacity) {
            thread.check("BodyFades.set");
            int percent = Math.clamp(opacity, MIN, MAX);
            Map<Integer, Integer> next = new HashMap<>();
            if (percent < MAX) ids.forEach(id -> next.put(id, percent));
            Map<Integer, Integer> before = entries.get(this);
            if (before == null || before.equals(next)) return;
            entries.put(this, Map.copyOf(next));
            merge();
        }

        @Override
        public void close() {
            thread.check("BodyFades.close");
            if (entries.remove(this) != null) merge();
        }
    }

    private void merge() {
        if (entries.size() <= 1) {
            current = entries.isEmpty() ? Map.of() : entries.values().iterator().next();
            return;
        }
        Map<Integer, Integer> merged = new HashMap<>();
        entries.values().forEach(merged::putAll);
        current = Map.copyOf(merged);
    }

    /** Percent by entity id. */
    public Map<Integer, Integer> current() {
        thread.check("BodyFades.current");
        return current;
    }

    public void report(boolean value) {
        thread.check("BodyFades.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("BodyFades.available");
        return available;
    }
}
