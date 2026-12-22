package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class MasteryGuide {
    /** Skyblocker MasteryTestHelper, UNVERIFIED. The whole-tenths setting rounds 6.55 to 6.6. */
    static final long LIFE_MS = 6550, SPEED = 60;
    private final Map<Vec3, Long> targets = new LinkedHashMap<>();

    void update(Vec3 pos, String block, long now) {
        if (block.equals(DojoTest.LIME)) targets.putIfAbsent(pos, now);
        else if (!block.equals("minecraft:yellow_wool") && !block.equals("minecraft:red_wool")) targets.remove(pos);
    }

    static long remaining(long life, long elapsed, long ping, double distance, long speed) {
        return Math.max(0, life - elapsed - ping - Math.round(1000 * distance / speed));
    }

    List<Shape> shapes(Vec3 feet, long now, long ping, long tenths, long speed) {
        long life = tenths == 66 ? LIFE_MS : tenths * 100;
        targets.values().removeIf(start -> now - start > life + 500);
        var out = new ArrayList<Shape>();
        for (var target : targets.entrySet()) {
            Vec3 centre = target.getKey().add(.5, .5, .5);
            long t = remaining(life, now - target.getValue(), ping, feet.distanceTo(centre), speed) / 100;
            boolean first = out.isEmpty();
            String label = t / 10 + "." + t % 10 + "s";
            out.add(new Shape.Label(centre.add(0, .8, 0), first ? "▶ " + label + " ◀" : label,
                    t == 0 ? 0xffff4545 : first ? 0xffffdb55 : 0xffffffff, false, false));
            if (out.size() == 24) break;
        }
        return out;
    }
}
