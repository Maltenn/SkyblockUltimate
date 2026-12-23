package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Check only remembered blocks on approach. Missing samples never imply air. */
final class ChestChecks {
    private final Mobs mobs;
    private final Set<Vec3> checked = new HashSet<>();
    private final Map<Vec3, Subscription> pending = new HashMap<>();
    private Subscription need;

    ChestChecks(Mobs mobs) {
        this.mobs = mobs;
    }

    void reset() {
        checked.clear();
        pending.values().forEach(Subscription::close);
        pending.clear();
        release();
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    boolean check(Vec3 feet, List<Chest> chests, ChestBook book) {
        if (feet == null || !mobs.areasAvailable()) {
            reset();
            return false;
        }
        for (var chest : chests) {
            approach(chest.min(), feet);
            if (chest.size() == 54) approach(chest.max(), feet);
        }
        boolean changed = false;
        if (!pending.isEmpty()) {
            for (var area : mobs.areas()) {
                if (area.ids().size() != 1) continue;
                var watch = pending.remove(area.min());
                if (watch == null) continue;
                watch.close();
                checked.add(area.min());
                if (!IslandChests.BLOCKS.contains(area.ids().getFirst())) changed |= book.forget(area.min());
            }
        }
        if (pending.isEmpty()) release();
        else if (need == null) need = mobs.need();
        return changed;
    }

    private void approach(Vec3 pos, Vec3 feet) {
        double x = pos.x() + .5 - feet.x(), y = pos.y() + .5 - feet.y(), z = pos.z() + .5 - feet.z();
        if (x * x + y * y + z * z > 1600) {
            checked.remove(pos);
            var watch = pending.remove(pos);
            if (watch != null) watch.close();
        } else if (!checked.contains(pos)) {
            pending.computeIfAbsent(pos, p -> mobs.watchArea(p, p));
        }
    }
}
