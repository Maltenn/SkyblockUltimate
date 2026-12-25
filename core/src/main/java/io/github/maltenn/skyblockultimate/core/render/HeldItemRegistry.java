package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;

public final class HeldItemRegistry implements HeldItems {
    private final ClientThread thread;
    private final LinkedHashMap<Entry, View> entries = new LinkedHashMap<>();
    private final Set<Object> still = new HashSet<>();
    private View current;
    private boolean available;

    public HeldItemRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(View view) {
        thread.check("HeldItems.show");
        var entry = new Entry();
        entries.put(entry, Objects.requireNonNull(view));
        current = view;
        return entry;
    }

    @Override
    public Subscription keepStill() {
        thread.check("HeldItems.keepStill");
        var entry = new Object();
        still.add(entry);
        return () -> {
            thread.check("HeldItems.keepStill.close");
            still.remove(entry);
        };
    }

    public boolean still() {
        thread.check("HeldItems.still");
        return !still.isEmpty();
    }

    private final class Entry implements Handle {
        @Override
        public void set(View view) {
            thread.check("HeldItems.set");
            if (entries.replace(this, Objects.requireNonNull(view)) != null) current = entries.lastEntry().getValue();
        }

        @Override
        public void close() {
            thread.check("HeldItems.close");
            if (entries.remove(this) != null) current = entries.isEmpty() ? null : entries.lastEntry().getValue();
        }
    }

    /** Null when no feature is active. */
    public View current() {
        thread.check("HeldItems.current");
        return current;
    }

    public int handles() {
        thread.check("HeldItems.handles");
        return entries.size();
    }

    public void report(boolean ready) {
        thread.check("HeldItems.report");
        available = ready;
    }

    @Override
    public boolean available() {
        thread.check("HeldItems.available");
        return available;
    }
}
