package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.MarkerLooks;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MarkerLookRegistry implements MarkerLooks {
    private final ClientThread thread;
    private final LinkedHashMap<Handle, Map<String, MarkerLook>> entries = new LinkedHashMap<>();
    private volatile Map<String, MarkerLook> current = Map.of();

    public MarkerLookRegistry(ClientThread thread) {
        this.thread = thread;
    }

    /** Render reads need no thread check because one volatile reference publishes an immutable map. */
    @Override
    public MarkerLook look(String category) {
        return category == null ? MarkerLook.KEEP : current.getOrDefault(category, MarkerLook.KEEP);
    }

    @Override
    public Handle apply(Map<String, MarkerLook> looks) {
        thread.check("MarkerLooks.apply");
        Entry entry = new Entry();
        entry.set(looks);
        return entry;
    }

    private final class Entry implements Handle {
        private boolean closed;

        @Override
        public void set(Map<String, MarkerLook> looks) {
            thread.check("MarkerLooks.set");
            if (closed) return;
            for (String key : looks.keySet()) {
                if (!MarkerLook.category(key)) throw new IllegalArgumentException(key);
            }
            var snapshot = Map.copyOf(looks);
            entries.putLast(this, snapshot);
            current = snapshot;
        }

        @Override
        public void close() {
            thread.check("MarkerLooks.close");
            closed = true;
            entries.remove(this);
            current = entries.isEmpty() ? Map.of() : entries.lastEntry().getValue();
        }
    }
}
