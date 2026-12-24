package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Places in the Glacite Tunnels where a gem vein should be, from the table the commission route uses. Each is where
 * the mapper stood, so it says where to go and nothing about the vein's bounds. A {@link GemVein} without blocks:
 * the player's list neither saves nor loads those.
 */
final class TunnelSpots {
    /** How far from the vein the mapper may have stood. The nearest two places of one gem are 16.8 blocks apart. */
    static final int NEAR = 8;
    static final List<GemVein> ALL = load();

    private TunnelSpots() {}

    private static List<GemVein> load() {
        List<GemVein> all = new ArrayList<>();
        for (Gem.Type gem : Gem.Type.values()) {
            for (var spot : CommissionPlaces.bundled(MiningTab.DWARVEN_MINES, "Glacite " + gem.label())) {
                Vec3 p = spot.pos();
                int x = (int) Math.floor(p.x()), y = (int) Math.floor(p.y()), z = (int) Math.floor(p.z());
                all.add(new GemVein(gem, x, y, z, x, y, z, new Vec3(x + .5, y, z + .5), 0));
            }
        }
        return List.copyOf(all);
    }

    /** The places without a vein of the player's own. One vein stands for the nearest place only. */
    static List<GemVein> unseen(List<GemVein> own) {
        Set<GemVein> found = new HashSet<>();
        for (GemVein vein : own) {
            GemVein nearest = nearest(vein);
            if (nearest != null) found.add(nearest);
        }
        return found.isEmpty() ? ALL : ALL.stream().filter(p -> !found.contains(p)).toList();
    }

    /** The place a vein stands for, or null. */
    static GemVein nearest(GemVein vein) {
        GemVein best = null;
        double least = NEAR;
        for (GemVein place : ALL) {
            if (place.gem() != vein.gem()) continue;
            Vec3 p = place.anchor();
            double away = p.distanceTo(new Vec3(Math.clamp(p.x(), vein.minX(), vein.maxX() + 1.),
                    Math.clamp(p.y(), vein.minY(), vein.maxY() + 1.), Math.clamp(p.z(), vein.minZ(), vein.maxZ() + 1.)));
            if (away <= least) {
                least = away;
                best = place;
            }
        }
        return best;
    }
}
