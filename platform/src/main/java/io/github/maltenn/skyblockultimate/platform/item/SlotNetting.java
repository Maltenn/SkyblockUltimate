package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** Retain the last unobstructed view for move detection and separate storage and worn snapshots. */
final class SlotNetting {
    static final int SIZE = 41;
    private final SkyblockItem[] previous = new SkyblockItem[SIZE];
    private final Map<String, Integer> net = new HashMap<>();
    private final Map<String, SkyblockItem> added = new HashMap<>();
    private final Map<String, SkyblockItem> removed = new HashMap<>();
    private Object player;
    private boolean paused;
    private boolean watching;
    private boolean watchingWorn;
    private int wornListeners;

    void reset() {
        if (player != null) Arrays.fill(previous, null);
        player = null;
        paused = false;
    }

    void pause() {
        paused = true;
    }

    void refreshSnapshot() {
        watching = false;
        watchingWorn = false;
    }

    /** One that starts beside another needs its first reading too: only changes follow. */
    void wornListeners(int now) {
        if (now > wornListeners) watchingWorn = false;
        wornListeners = now;
    }

    void update(Object owner, SkyblockItem[] slots, Function<SkyblockItem, String> priceKey,
                boolean snapshots, Consumer<Event> post) {
        update(owner, slots, priceKey, snapshots, false, post);
    }

    void update(Object owner, SkyblockItem[] slots, Function<SkyblockItem, String> priceKey,
                boolean snapshots, boolean worn, Consumer<Event> post) {
        // Enabling a worn listener mid-session also gives its storage card a baseline.
        boolean changed = !watching || player != owner || paused || worn && !watchingWorn;
        boolean wornChanged = !watchingWorn || player != owner;
        boolean loaded = false;
        watchingWorn = worn;
        watching = snapshots;
        for (int i = 0; i < SIZE; i++) {
            SkyblockItem old = previous[i];
            SkyblockItem item = slots[i];
            if (i < 36 && item != null) loaded = true;
            if (old == item) continue;
            if (i >= 36 && worn && !java.util.Objects.equals(old, item)) wornChanged = true;
            previous[i] = item;
            if (i < 36) changed = true;
            if (player != owner) continue;
            if (old != null) {
                String key = priceKey.apply(old);
                net.merge(key, -old.count(), Integer::sum);
                removed.put(key, old);
            }
            if (item != null) {
                String key = priceKey.apply(item);
                net.merge(key, item.count(), Integer::sum);
                added.put(key, item);
            }
        }
        player = owner;
        if (snapshots && changed) {
            Map<Integer, SkyblockItem> items = new HashMap<>();
            for (int i = 0; i < 36; i++) {
                if (slots[i] != null) items.put(i, slots[i]);
            }
            // Right after a server switch the slots are still empty; the menu star means a real inventory never is.
            if (!items.isEmpty()) post.accept(new InventorySnapshot(items));
        }
        if (worn && wornChanged) {
            // Wait for the player's inventory before accepting an empty baseline on a new server.
            watchingWorn = loaded;
            if (loaded) {
                Map<Integer, SkyblockItem> items = new HashMap<>();
                for (int i = 36; i < SIZE; i++) {
                    if (slots[i] != null) items.put(i, slots[i]);
                }
                post.accept(new WornSnapshot(items));
            }
        }
        if (paused) {
            paused = false;
            net.values().removeIf(count -> count == 0);
            if (!net.isEmpty()) post.accept(new InventoryShifted(net));
        } else if (!net.isEmpty()) {
            net.forEach((key, count) -> {
                if (count > 0) {
                    SkyblockItem item = added.get(key);
                    post.accept(new ItemGained(item.id(), key, item.name(), count));
                } else if (count < 0) {
                    SkyblockItem item = removed.get(key);
                    post.accept(new ItemLost(item.id(), key, item.name(), -count));
                }
            });
        }
        if (!added.isEmpty() || !removed.isEmpty()) {
            net.clear();
            added.clear();
            removed.clear();
        }
    }
}
