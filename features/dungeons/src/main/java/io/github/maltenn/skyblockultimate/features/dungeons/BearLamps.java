package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.Set;

/** Only server changes are visible. The final lamp synchronizes rounds even after a late arrival. */
final class BearLamps {
    static final String COAL = "minecraft:coal_block", LIGHT = "minecraft:sea_lantern";
    static final Set<String> IDS = Set.of(COAL, LIGHT);
    private static final Vec3 LAST = new Vec3(7, 77, 34);
    private final Set<Vec3> lit = new HashSet<>();
    private boolean partial = true;
    private int needed;
    private long count;

    void floor(String floor) {
        needed = "M4".equals(floor) ? 30 : "F4".equals(floor) ? 25 : 0;
        if (called() && kills() < needed) partial = true;
    }

    void greeting() {
        if (lit.isEmpty() && count == 0) partial = false;
    }

    boolean change(BlockChanged event) {
        var p = event.position();
        if (p.y() != 77) return false;
        double dx = p.x() - 5, dz = p.z() - 5;
        double radiusSquared = dx * dx + dz * dz;
        if (radiusSquared < 28.5 * 28.5 || radiusSquared > 29.8 * 29.8) return false;
        if (COAL.equals(event.from()) && LIGHT.equals(event.to())) {
            if (!lit.add(p)) return false;
            if (LAST.equals(p)) {
                count++;
                if (kills() < needed) partial = true;
            }
            return true;
        }
        if (!LIGHT.equals(event.from()) || !COAL.equals(event.to())) return false;
        if (LAST.equals(p)) partial = false;
        return lit.remove(p);
    }

    int kills() { return lit.size(); }
    int needed() { return needed; }
    long count() { return count; }
    /** Zero while it is not known. */
    int rest() { return partial || called() ? 0 : Math.max(0, needed - kills()); }
    boolean called() { return lit.contains(LAST); }

    String progress() {
        String suffix = partial ? "+" : needed == 0 ? "" : "/" + needed;
        return kills() + suffix + " kills";
    }
}
