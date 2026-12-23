package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.CameraGlides;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;

public final class CameraGlideRegistry implements CameraGlides {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private ObjIntConsumer<ItemUsed> listener;
    private boolean available;
    private long revision;

    public CameraGlideRegistry(ClientThread thread) {
        this.thread = thread;
    }

    public void listen(ObjIntConsumer<ItemUsed> sink) {
        thread.check("CameraGlides.listen");
        listener = sink;
    }

    @Override
    public Handle request(int millis) {
        Entry entry = new Entry();
        entry.set(millis);
        return entry;
    }

    public long revision() {
        thread.check("CameraGlides.revision");
        return revision;
    }

    public int duration() {
        thread.check("CameraGlides.duration");
        return entries.isEmpty() ? 0 : entries.getLast().millis;
    }

    public void report(boolean value) {
        thread.check("CameraGlides.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("CameraGlides.available");
        return available;
    }

    private final class Entry implements Handle {
        private int millis;
        private boolean closed;

        @Override
        public void set(int value) {
            thread.check("CameraGlides.set");
            if (closed) return;
            millis = Math.clamp(value, 40, 200);
            entries.remove(this);
            entries.add(this);
            revision++;
        }

        @Override
        public void used(ItemUsed use, int range) {
            thread.check("CameraGlides.used");
            if (!closed && entries.getLast() == this && listener != null) {
                listener.accept(use, Math.clamp(range, 0, 65));
            }
        }

        @Override
        public void close() {
            thread.check("CameraGlides.close");
            if (closed) return;
            closed = true;
            if (entries.getLast() == this) revision++;
            entries.remove(this);
        }
    }
}
