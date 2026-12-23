package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.HudFixes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;
import java.util.Objects;

public final class HudFixRegistry implements HudFixes {
    private final ClientThread thread;
    private final LinkedHashMap<Entry, View> entries = new LinkedHashMap<>();
    private View current;
    private boolean available;

    public HudFixRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(View view) {
        thread.check("HudFixes.show");
        var entry = new Entry();
        entries.put(entry, Objects.requireNonNull(view));
        current = view;
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(View view) {
            thread.check("HudFixes.set");
            if (!entries.containsKey(this)) return;
            entries.putLast(this, Objects.requireNonNull(view));
            current = view;
        }

        @Override
        public void close() {
            thread.check("HudFixes.close");
            if (entries.remove(this) != null) current = entries.isEmpty() ? null : entries.lastEntry().getValue();
        }
    }

    /** Null when no feature is active. */
    public View current() {
        thread.check("HudFixes.current");
        return current;
    }

    public int handles() {
        thread.check("HudFixes.handles");
        return entries.size();
    }

    public void report(boolean ready) {
        thread.check("HudFixes.report");
        available = ready;
    }

    @Override
    public boolean available() {
        thread.check("HudFixes.available");
        return available;
    }
}
