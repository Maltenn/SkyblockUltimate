package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import java.util.*;

final class ForceGuide {
    /** Skyblocker ForceTestHelper lifetime, UNVERIFIED. */
    static final int LIFE_TENTHS = 101;
    private record Zombie(Vec3 position, long since) {}
    private final Map<Integer, Zombie> timers = new HashMap<>();
    private final TextMemo<Boolean> penalties = new TextMemo<>(line -> {
        var tag = DojoPatterns.TAG.compiled().matcher(line);
        return tag.matches() ? tag.group("points").startsWith("-") : null;
    });

    List<Shape> shapes(List<Mob> mobs, long now, long life) {
        var out = new ArrayList<Shape>();
        var seen = new HashSet<Integer>();
        penalties.begin(DojoPatterns.TAG.compiled());
        for (Mob mob : mobs) {
            if (out.size() >= 24) break;
            for (String line : mob.lines()) {
                Boolean negative = penalties.get(line);
                if (negative == null) continue;
                seen.add(mob.id());
                var old = timers.get(mob.id());
                long start = old == null || old.position.distanceTo(mob.position()) > 1.5 ? now : old.since;
                timers.put(mob.id(), new Zombie(mob.position(), start));
                Box box = mob.box().orElseGet(() -> Box.around(mob.position(), .6, 1.9));
                if (negative) out.add(new Shape.Outline(box, 0xffff4646, false, false));
                long left = Math.max(0, life - (now - start) / 100);
                if (out.size() < 24) out.add(new Shape.Label(box.center().add(0, 1.6, 0),
                        left / 10 + "." + left % 10 + "s", 0xffffffff, false, false));
                break;
            }
        }
        timers.keySet().retainAll(seen);
        return out;
    }
}
