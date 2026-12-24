package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.FarTerrain;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Holds the requests; the platform reads the current one each tick and reports back. */
public final class FarTerrainRegistry implements FarTerrain {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private Status status = Status.OFF;
    private Runnable forget = () -> { };

    public FarTerrainRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle request(Request request) {
        thread.check("FarTerrain.request");
        var entry = new Entry(Objects.requireNonNull(request));
        entries.add(entry);
        return entry;
    }

    public Optional<Request> current() {
        thread.check("FarTerrain.current");
        return entries.isEmpty() ? Optional.empty() : Optional.of(entries.getLast().request);
    }

    @Override
    public Status status() {
        thread.check("FarTerrain.status");
        return entries.isEmpty() ? Status.OFF : status;
    }

    public void report(Status status) {
        thread.check("FarTerrain.report");
        this.status = Objects.requireNonNull(status);
    }

    @Override
    public void forget() {
        thread.check("FarTerrain.forget");
        forget.run();
    }

    public void onForget(Runnable action) {
        forget = Objects.requireNonNull(action);
    }

    private final class Entry implements Handle {
        private Request request;

        private Entry(Request request) {
            this.request = request;
        }

        @Override
        public void set(Request next) {
            thread.check("FarTerrain.set");
            request = Objects.requireNonNull(next);
        }

        @Override
        public void close() {
            thread.check("FarTerrain.close");
            entries.remove(this);
        }
    }
}
