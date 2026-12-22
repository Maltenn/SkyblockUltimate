package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.ScreenEffects;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Client-thread snapshots for the HUD layer. */
public final class ScreenEffectRegistry implements ScreenEffects {
    private final ClientThread thread;
    private final List<Entry> entries = new ArrayList<>();
    private Glow current = Glow.NONE;
    private Drift pending;
    private long clears;
    private boolean available;

    public ScreenEffectRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle glow() {
        thread.check("ScreenEffects.glow");
        Entry entry = new Entry();
        entries.add(entry);
        return entry;
    }

    private final class Entry implements Handle {
        private Glow glow = Glow.NONE;

        @Override
        public void set(Glow value) {
            thread.check("ScreenEffects.set");
            if (glow == null) return;
            glow = Objects.requireNonNull(value);
            refresh();
        }

        @Override
        public void close() {
            thread.check("ScreenEffects.close");
            if (entries.remove(this)) {
                glow = null;
                refresh();
            }
        }
    }

    private void refresh() {
        for (int i = entries.size() - 1; i >= 0; i--) {
            Glow glow = entries.get(i).glow;
            if (glow.percent() > 0) {
                current = glow;
                return;
            }
        }
        current = Glow.NONE;
    }

    public Glow current() {
        thread.check("ScreenEffects.current");
        return current;
    }

    public int handles() {
        thread.check("ScreenEffects.handles");
        return entries.size();
    }

    @Override
    public void drift(Drift drift) {
        thread.check("ScreenEffects.drift");
        pending = Objects.requireNonNull(drift);
    }

    public Drift takeDrift() {
        thread.check("ScreenEffects.takeDrift");
        Drift result = pending;
        pending = null;
        return result;
    }

    @Override
    public void clear() {
        thread.check("ScreenEffects.clear");
        pending = null;
        clears++;
    }

    public long clears() {
        thread.check("ScreenEffects.clears");
        return clears;
    }

    public void report(boolean value) {
        thread.check("ScreenEffects.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("ScreenEffects.available");
        return available;
    }
}
