package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.BlockLooks;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BlockLookRegistry implements BlockLooks {
    private final ClientThread thread;
    private final Map<Entry, Map<String, String>> rules = new LinkedHashMap<>();
    private Map<String, String> current = Map.of();
    private boolean available;

    public BlockLookRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(Map<String, String> looks) {
        thread.check("BlockLooks.show");
        Entry entry = new Entry();
        rules.put(entry, BlockLooks.normalize(looks));
        merge();
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Map<String, String> looks) {
            thread.check("BlockLooks.set");
            if (rules.containsKey(this)) {
                rules.put(this, BlockLooks.normalize(looks));
                merge();
            }
        }

        @Override
        public void close() {
            thread.check("BlockLooks.close");
            if (rules.remove(this) != null) merge();
        }
    }

    private void merge() {
        var merged = new HashMap<String, String>();
        rules.values().forEach(merged::putAll);
        current = Map.copyOf(merged);
    }

    public Map<String, String> current() {
        thread.check("BlockLooks.current");
        return current;
    }

    public int handles() {
        thread.check("BlockLooks.handles");
        return rules.size();
    }

    public void report(boolean value) {
        thread.check("BlockLooks.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("BlockLooks.available");
        return available;
    }
}
