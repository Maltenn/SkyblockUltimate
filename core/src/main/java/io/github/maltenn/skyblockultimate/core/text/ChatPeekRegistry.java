package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.text.ChatPeek;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Transient input state. Losing the last owner drops a toggle across a warp. */
public final class ChatPeekRegistry implements ChatPeek {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private boolean available;
    private boolean open;

    public ChatPeekRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle apply(Config config) {
        thread.check("ChatPeek.apply");
        Entry entry = new Entry();
        entry.set(config);
        return entry;
    }

    private final class Entry implements Handle {
        private Config config;
        private boolean closed;

        @Override
        public void set(Config value) {
            thread.check("ChatPeek.set");
            if (closed) return;
            config = Objects.requireNonNull(value);
            entries.remove(this);
            entries.add(this);
        }

        @Override
        public void close() {
            thread.check("ChatPeek.close");
            if (closed) return;
            closed = true;
            entries.remove(this);
            if (entries.isEmpty()) open = false;
        }
    }

    public Config config() {
        thread.check("ChatPeek.config");
        return entries.isEmpty() ? null : entries.getLast().config;
    }

    public int handles() { thread.check("ChatPeek.handles"); return entries.size(); }

    @Override
    public boolean available() { thread.check("ChatPeek.available"); return available; }

    @Override
    public boolean open() { thread.check("ChatPeek.open"); return open; }

    public void report(boolean ready) {
        thread.check("ChatPeek.report");
        available = ready;
        if (!ready) open = false;
    }

    public void input(boolean fresh, boolean down, boolean blocked) {
        Config active = config();
        if (blocked || !available || active == null) open = false;
        else if (active.mode().equals("toggle")) open ^= fresh;
        else open = down && (fresh || open);
    }
}
