package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.CameraViews;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class CameraViewRegistry implements CameraViews {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private boolean available;

    public CameraViewRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle skip(View view) {
        thread.check("CameraViews.skip");
        Entry entry = new Entry();
        entry.set(view);
        return entry;
    }

    private final class Entry implements Handle {
        private View view;
        private boolean closed;

        @Override
        public void set(View value) {
            thread.check("CameraViews.set");
            if (closed) return;
            view = Objects.requireNonNull(value);
            entries.remove(this);
            entries.add(this);
        }

        @Override
        public void close() {
            thread.check("CameraViews.close");
            if (closed) return;
            closed = true;
            entries.remove(this);
        }
    }

    public Optional<View> skipped() {
        thread.check("CameraViews.skipped");
        return entries.isEmpty() ? Optional.empty() : Optional.of(entries.getLast().view);
    }

    public int handles() {
        thread.check("CameraViews.handles");
        return entries.size();
    }

    @Override
    public boolean available() {
        thread.check("CameraViews.available");
        return available;
    }

    public void report(boolean value) {
        thread.check("CameraViews.report");
        available = value;
    }
}
