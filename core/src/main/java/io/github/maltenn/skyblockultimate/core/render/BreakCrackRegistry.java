package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.BreakCracks;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The one pace the client tick reads. */
public final class BreakCrackRegistry implements BreakCracks {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private Pace current = Pace.NONE;
    private boolean available;

    public BreakCrackRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show() {
        thread.check("BreakCracks.show");
        var entry = new Entry();
        entries.add(entry);
        return entry;
    }

    private final class Entry implements Handle {
        private Pace pace = Pace.NONE;

        @Override
        public void set(Pace next) {
            thread.check("BreakCracks.set");
            pace = Objects.requireNonNull(next);
            choose();
        }

        @Override
        public void close() {
            thread.check("BreakCracks.close");
            if (entries.remove(this)) choose();
        }
    }

    private void choose() {
        current = Pace.NONE;
        for (Entry entry : entries) if (entry.pace.ticks() > 0) current = entry.pace;
    }

    public Pace current() {
        thread.check("BreakCracks.current");
        return current;
    }

    public void report(boolean value) {
        thread.check("BreakCracks.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("BreakCracks.available");
        return available;
    }
}
