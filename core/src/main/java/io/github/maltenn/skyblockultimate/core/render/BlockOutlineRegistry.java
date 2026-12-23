package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.BlockOutlines;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;

public final class BlockOutlineRegistry implements BlockOutlines {
    private final ClientThread thread;
    private final ValuePublisher<Boolean> status;
    private final LinkedHashMap<Entry, Look> entries = new LinkedHashMap<>();
    private volatile Look current;
    private boolean available;

    public BlockOutlineRegistry(ClientThread thread, ValuePublisher<Boolean> status) {
        this.thread = thread;
        this.status = status;
        status.set(false);
    }

    @Override
    public Handle show(Look look) {
        thread.check("BlockOutlines.show");
        Entry entry = new Entry();
        current = BlockOutlines.normalize(look);
        entries.put(entry, current);
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Look look) {
            thread.check("BlockOutlines.set");
            if (entries.replace(this, BlockOutlines.normalize(look)) != null) refresh();
        }

        @Override
        public void close() {
            thread.check("BlockOutlines.close");
            if (entries.remove(this) != null) refresh();
        }
    }

    private void refresh() {
        current = entries.isEmpty() ? null : entries.lastEntry().getValue();
    }

    /** Immutable render snapshot, null for vanilla. */
    public Look current() { return current; }

    public void report(boolean ready) {
        thread.check("BlockOutlines.report");
        if (available == ready) return;
        available = ready;
        status.set(ready);
    }

    @Override
    public boolean available() {
        thread.check("BlockOutlines.available");
        return available;
    }
}
