package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tells which new dropped items came off the player's own hook. The server drops a catch where the hook was
 * and removes the hook in the same moment, but the two can arrive a few ticks apart and in either order.
 */
public final class ReelMatch {
    /** Blocks between the hook and the item. */
    static final double REACH = 3;
    static final int BEFORE = 5;
    static final int AFTER = 20;
    static final int SHOWN = 100;
    /** Slower than this an item has no direction worth reading. */
    private static final double MOVING = 0.05;

    private record Fresh(int id, Vec3 at, Vec3 motion, long tick) {}

    private final List<Fresh> fresh = new ArrayList<>();
    private final Map<Integer, Long> caught = new LinkedHashMap<>();
    private long tick;
    private int hook = -1;
    private Vec3 hookAt;
    private Vec3 reeledAt;
    private long reeled;

    /** A dropped item appeared. */
    public void appeared(int id, Vec3 at, Vec3 motion) {
        fresh.add(new Fresh(id, at, motion, tick));
    }

    /**
     * Once per tick.
     * @param hookId the player's own hook, or -1
     * @param at where that hook is, or null
     * @return the caught items in the order they came
     */
    public Set<Integer> tick(int hookId, Vec3 at, Vec3 player) {
        tick++;
        if (hook != -1 && hookId != hook) {
            reeledAt = hookAt;
            reeled = tick;
        }
        hook = hookId;
        hookAt = at;
        if (reeledAt != null && tick - reeled > AFTER) reeledAt = null;
        if (reeledAt != null) {
            for (var it = fresh.iterator(); it.hasNext();) {
                Fresh item = it.next();
                if (item.at.distanceTo(reeledAt) > REACH || away(item, player)) continue;
                caught.put(item.id, tick);
                it.remove();
            }
        }
        if (!fresh.isEmpty()) fresh.removeIf(item -> tick - item.tick >= BEFORE);
        if (!caught.isEmpty()) caught.values().removeIf(since -> tick - since >= SHOWN);
        return caught.keySet();
    }

    /** A catch flies to whoever caught it, so one that leaves the player is somebody else's. */
    private static boolean away(Fresh item, Vec3 player) {
        double mx = item.motion.x(), mz = item.motion.z();
        double dx = player.x() - item.at.x(), dz = player.z() - item.at.z();
        return Math.hypot(mx, mz) > MOVING && Math.hypot(dx, dz) > 1 && mx * dx + mz * dz <= 0;
    }

    public void gone(int id) {
        caught.remove(id);
    }

    public void clear() {
        fresh.clear();
        caught.clear();
        hook = -1;
        hookAt = null;
        reeledAt = null;
    }
}
