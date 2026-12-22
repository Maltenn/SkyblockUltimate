package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.HudLayer;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;
import java.util.Objects;

/** Client-thread state shared by the key, command and HUD. */
public final class HeldLayerState implements HudLayer {
    private final ClientThread thread;
    private final LinkedHashMap<Entry, Config> handles = new LinkedHashMap<>();
    private Config current;
    private long version;
    private boolean latched;
    private boolean lastDown;
    private boolean shown;
    private boolean available;

    public HeldLayerState(ClientThread thread) {
        this.thread = thread;
    }

    public int handles() { return handles.size(); }
    public Config config() { return current; }
    public long version() { return version; }

    @Override
    public Handle apply(Config config) {
        Entry entry = new Entry();
        entry.set(config);
        return entry;
    }

    private final class Entry implements Handle {
        private boolean closed;

        @Override
        public void set(Config config) {
            thread.check("HudLayer.set");
            if (closed) throw new IllegalStateException("Closed HUD layer handle");
            handles.putLast(this, Objects.requireNonNull(config));
            current = config;
            version++;
        }

        @Override
        public void close() {
            thread.check("HudLayer.close");
            if (closed) return;
            closed = true;
            handles.remove(this);
            version++;
            current = handles.isEmpty() ? null : handles.lastEntry().getValue();
            if (current == null) cancel();
        }
    }

    public void key(boolean down, boolean noScreen, boolean chatOpen) {
        key(down, false, noScreen, chatOpen);
    }

    /**
     * {@code tapped} is true when the key was pressed since the last tick, even if it is already up
     * again (a tap shorter than one tick never shows as {@code down}).
     */
    public void key(boolean down, boolean tapped, boolean noScreen, boolean chatOpen) {
        thread.check("HudLayer.key");
        if (current == null) return;
        boolean toggle = current.key().equals("toggle");
        if ((down && !lastDown) || (tapped && !lastDown)) latched = toggle && !latched;
        lastDown = down;
        shown = toggle ? latched && (noScreen || chatOpen) : (down || latched) && noScreen;
    }

    public void command() {
        thread.check("HudLayer.command");
        if (current != null) latched = !latched;
    }

    public void cancel() {
        thread.check("HudLayer.cancel");
        latched = lastDown = shown = false;
    }

    public void report(boolean registered) {
        thread.check("HudLayer.report");
        available = registered;
    }

    @Override
    public boolean available() { return available; }

    @Override
    public boolean shown() { return shown; }

    public boolean replace() { return current != null && current.replace(); }
}
