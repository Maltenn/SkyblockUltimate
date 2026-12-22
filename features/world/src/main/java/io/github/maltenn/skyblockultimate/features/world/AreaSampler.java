package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;
import java.util.Set;

/** Reject teleports while the slower sidebar catches up to position updates. Times in milliseconds. */
final class AreaSampler {
    private static final Set<String> SKIP = Set.of("private_island", "garden", "crystal_hollows",
            "glacite_mineshafts", "dungeon", "kuudras_hollow");
    private Vec3 last;
    private long safeAt, stableAt;
    private String area = "";
    private boolean baseline;

    static boolean allowed(String island, String name) {
        if (island.isEmpty() || SKIP.contains(island) || name.length() < 2 || name.length() > 32
                || name.equalsIgnoreCase("None")) return false;
        boolean letter = false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetter(c)) letter = true;
            else if (!Character.isDigit(c) && " '.-".indexOf(c) < 0) return false;
        }
        return letter && !name.toLowerCase(Locale.ROOT).replace("'", "").replace(' ', '_').equals(island);
    }

    void reset(long now) {
        last = null;
        safeAt = now + 3000;
        baseline = false;
        area = "";
    }

    private boolean safe(Vec3 feet, long now, boolean sample) {
        boolean jump = feet == null || last != null && last.distanceTo(feet) > 40;
        if (jump) safeAt = now + 3000;
        if (jump || sample || last == null) last = feet;
        return feet != null && now >= safeAt;
    }

    AreaAtlas.Point change(String island, String previous, String current, Vec3 feet, long now) {
        boolean first = !baseline;
        baseline = true;
        area = current;
        stableAt = now + 3000;
        if (!safe(feet, now, false) || first || previous == null || !allowed(island, current)) return null;
        return point(feet, allowed(island, previous) ? previous : "", true);
    }

    AreaAtlas.Point sample(String island, String current, Vec3 feet, long now, boolean known) {
        if (!area.equals(current)) {
            area = current;
            stableAt = now + 3000;
            baseline = !current.isEmpty();
        }
        if (!safe(feet, now, true) || known || now < stableAt || !allowed(island, area)) return null;
        return point(feet, "", false);
    }

    private static AreaAtlas.Point point(Vec3 feet, String from, boolean entrance) {
        return new AreaAtlas.Point((int) Math.floor(feet.x()), (int) Math.floor(feet.y()),
                (int) Math.floor(feet.z()), from, entrance);
    }
}
