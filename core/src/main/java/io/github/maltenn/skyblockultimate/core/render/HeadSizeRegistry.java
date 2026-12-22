package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.HeadSizes;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;

public final class HeadSizeRegistry implements HeadSizes {
    public record Sizes(int menus, int hotbar) {
        public Sizes {
            menus = HeadSizes.clamp(menus);
            hotbar = HeadSizes.clamp(hotbar);
        }
    }

    private static final Sizes VANILLA = new Sizes(100, 100);
    private final ClientThread thread;
    private final LinkedHashMap<Entry, Sizes> entries = new LinkedHashMap<>();
    private boolean available;

    public HeadSizeRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle show(int menus, int hotbar) {
        thread.check("HeadSizes.show");
        Entry entry = new Entry();
        entries.put(entry, new Sizes(menus, hotbar));
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(int menus, int hotbar) {
            thread.check("HeadSizes.set");
            entries.replace(this, new Sizes(menus, hotbar));
        }

        @Override
        public void close() {
            thread.check("HeadSizes.close");
            entries.remove(this);
        }
    }

    public Sizes current() {
        thread.check("HeadSizes.current");
        return entries.isEmpty() ? VANILLA : entries.sequencedValues().getLast();
    }

    public int handles() {
        thread.check("HeadSizes.handles");
        return entries.size();
    }

    public void report(boolean ready) {
        thread.check("HeadSizes.report");
        available = ready;
    }

    @Override
    public boolean available() {
        thread.check("HeadSizes.available");
        return available;
    }
}
