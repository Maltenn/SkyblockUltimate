package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Classified;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Kind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fels that still lie on the floor as a head, until the same Fel is drawn standing.
 *
 * <p>The skin is from Skyblocker (https://github.com/SkyblockerMod/Skyblocker), HeadTextures.java FEL, commit
 * a82a6ab47ce2d773e2fc79404b54d01f7ffc2804, LGPL-3.0-or-later; see data/dungeons/fel_head.LICENSE.txt.
 * Not checked live by us.
 */
final class SleepingFels {
    static final String SKIN = "c286dacb0f2144d7a4187be36bbabe8a98828f7c79dff5ce01368b6300155663";
    /** How long a mark outlives its head while the woken Fel and its name are still on their way. */
    static final long HOLD_MILLIS = 1000;
    /** A Fel that shows up this close to a head came out of it. */
    private static final double BESIDE = 2;
    /** The same once the head is gone: the Fel may have walked by then. */
    private static final double NEAR = 6;

    /** @param waking its head is gone and the Fel is not drawn yet */
    record Sleeper(int id, Vec3 feet, boolean waking) {
        /**
         * Around the head. The stand has no size and does not say whether it is a small one, so this spans the head
         * of both (0.6 to 2 blocks above its feet). What lies under the floor is hidden by the floor.
         */
        Box box() {
            return Box.around(new Vec3(feet.x(), feet.y() + 0.6, feet.z()), 0.6, 1.4);
        }
    }

    /** @param present whether the latest read still had it */
    private record Head(Vec3 feet, long seen, boolean present) {
        boolean shown(long now) {
            return present || now - seen < HOLD_MILLIS;
        }
    }

    private final Map<Integer, Head> asleep = new HashMap<>();
    /** Heads whose Fel is up, for as long as the head still shows. */
    private final Set<Integer> woken = new HashSet<>();
    private final Set<Integer> standing = new HashSet<>();

    void reset() {
        asleep.clear();
        woken.clear();
        standing.clear();
    }

    /** One read of the world. */
    void read(List<HeadStand> heads, List<Classified> mobs, long now) {
        asleep.replaceAll((id, head) -> head.present ? new Head(head.feet, head.seen, false) : head);
        Set<Integer> stillThere = Set.of();
        for (var head : heads) {
            if (!SKIN.equals(head.texture())) continue;
            if (woken.contains(head.id())) {
                if (stillThere.isEmpty()) stillThere = new HashSet<>();
                stillThere.add(head.id());
            } else {
                asleep.put(head.id(), new Head(head.position(), now, true));
            }
        }
        woken.retainAll(stillThere);
        asleep.values().removeIf(head -> !head.shown(now));
        for (var entry : mobs) {
            var mob = entry.mob();
            // Without a body there is no standing mark to hand over to.
            if (entry.kind() == Kind.FEL && mob.box().isPresent() && standing.add(mob.id())) wake(mob.position());
        }
    }

    private void wake(Vec3 at) {
        Integer own = null;
        boolean gone = false;
        double best = Double.POSITIVE_INFINITY;
        for (var entry : asleep.entrySet()) {
            var head = entry.getValue();
            // The stand is sunk into the floor, so only a rough look at the height.
            if (Math.abs(head.feet.y() - at.y()) > 4) continue;
            double distance = Math.hypot(head.feet.x() - at.x(), head.feet.z() - at.z());
            if (distance > (head.present ? BESIDE : NEAR)) continue;
            // A head that just went explains a new Fel better than one still lying there.
            if (gone && head.present || gone != head.present && distance >= best) continue;
            own = entry.getKey();
            gone = !head.present;
            best = distance;
        }
        if (own != null && asleep.remove(own).present) woken.add(own);
    }

    List<Sleeper> within(Vec3 player, double range, long now) {
        if (asleep.isEmpty()) return List.of();
        var result = new ArrayList<Sleeper>();
        asleep.forEach((id, head) -> {
            if (head.shown(now) && head.feet.distanceTo(player) <= range) {
                result.add(new Sleeper(id, head.feet, !head.present));
            }
        });
        return result;
    }
}
