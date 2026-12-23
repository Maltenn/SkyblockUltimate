package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.SmoothSwaps;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;

public final class SmoothSwapRegistry implements SmoothSwaps {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private boolean available;
    private long revision;

    public SmoothSwapRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(int millis) {
        thread.check("SmoothSwaps.show");
        var entry = new Entry();
        entries.add(entry);
        entry.set(millis);
        return entry;
    }

    private final class Entry implements Handle {
        private int duration;

        @Override
        public void set(int millis) {
            thread.check("SmoothSwaps.set");
            duration = SmoothSwaps.normalize(millis);
            if (!entries.isEmpty() && entries.getLast() == this) revision++;
        }

        @Override
        public void close() {
            thread.check("SmoothSwaps.close");
            if (entries.remove(this)) revision++;
        }
    }

    public int duration() {
        thread.check("SmoothSwaps.duration");
        return entries.isEmpty() ? 0 : entries.getLast().duration;
    }

    /** A warp may replace a handle between two draws with the same duration. */
    public long revision() { return revision; }

    public void report(boolean ready) {
        thread.check("SmoothSwaps.report");
        available = ready;
    }

    @Override
    public boolean available() {
        thread.check("SmoothSwaps.available");
        return available;
    }
}
