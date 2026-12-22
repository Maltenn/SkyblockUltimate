package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.InventoryParts;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Only recompute the immutable screen snapshot when an owner changes its request. */
public final class InventoryPartRegistry implements InventoryParts {
    private final ClientThread thread;
    private final Map<Entry, Set<Part>> entries = new HashMap<>();
    private final Set<Part> ready = EnumSet.noneOf(Part.class);
    private Set<Part> current = Set.of();

    public InventoryPartRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Handle hide(Set<Part> parts) {
        thread.check("InventoryParts.hide");
        Entry entry = new Entry();
        entries.put(entry, Set.copyOf(parts));
        merge();
        return entry;
    }

    private final class Entry implements Handle {
        @Override
        public void set(Set<Part> parts) {
            thread.check("InventoryParts.set");
            var previous = entries.get(this);
            if (previous == null || previous.equals(parts)) return;
            entries.put(this, Set.copyOf(parts));
            merge();
        }

        @Override
        public void close() {
            thread.check("InventoryParts.close");
            if (entries.remove(this) != null) merge();
        }
    }

    private void merge() {
        var union = EnumSet.noneOf(Part.class);
        entries.values().forEach(union::addAll);
        if (!current.equals(union)) current = Set.copyOf(union);
    }

    public Set<Part> current() {
        thread.check("InventoryParts.current");
        return current;
    }

    public int handles() {
        thread.check("InventoryParts.handles");
        return entries.size();
    }

    public void report(Part part, boolean working) {
        thread.check("InventoryParts.report");
        if (working) ready.add(part);
        else ready.remove(part);
    }

    @Override
    public boolean available(Part part) {
        thread.check("InventoryParts.available");
        return ready.contains(part);
    }
}
