package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Fire Freeze circles by the sounds Hypixel plays at their middle, so also those of other players. Sound names,
 * volumes and the pitch that falls towards the impact: SkyHanni FireFreezeFeatures.kt, OBSERVED there, not yet by us.
 */
final class FreezeSounds {
    static final String CHARGE = "minecraft:entity.elder_guardian.ambient";
    static final String LAND = "minecraft:block.anvil.land";
    static final Set<String> IDS = Set.of(CHARGE, LAND);
    private static final float CHARGE_VOLUME = .2f, LAND_VOLUME = .6f, LAND_PITCH = .492f;
    private static final int MAX = 6;
    /** A sound this near sideways belongs to the player's own circle. The server may place it a step behind. */
    static final double OWN = 2.5;

    /** A circle someone else cast, until its last frozen mob thaws. */
    static final class Other {
        final Vec3 centre;
        final FreezeCircle circle = new FreezeCircle();
        private float pitch;
        /** Whether it is surely a circle: heard from its first sound, or falling in pitch as only a charge does. */
        boolean sure;

        Other(Vec3 centre) {
            this.centre = centre;
        }
    }

    interface Setup {
        void configure(FreezeCircle circle);
    }

    private final List<Other> others = new ArrayList<>();

    static boolean charge(SoundHeard sound) {
        return CHARGE.equals(sound.id()) && near(sound.volume(), CHARGE_VOLUME)
                && sound.pitch() >= 0 && sound.pitch() <= 2;
    }

    static boolean landing(SoundHeard sound) {
        return LAND.equals(sound.id()) && near(sound.volume(), LAND_VOLUME) && near(sound.pitch(), LAND_PITCH);
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < .005f;
    }

    /** Milliseconds from this charge sound to the impact: 5 s at pitch 2, one second at pitch 0. */
    static long left(float pitch) {
        return Math.round((2 * pitch + 1) * 1000);
    }

    /** One charge sound that is not the player's own. */
    void charge(SoundHeard sound, long delay, Setup setup) {
        long now = sound.atMillis();
        Other known = at(sound.position());
        if (known == null) {
            if (others.size() >= MAX) return;
            known = new Other(sound.position());
            known.sure = near(sound.pitch(), 2);
            known.pitch = sound.pitch();
            setup.configure(known.circle);
            known.circle.click(known.centre, now, 0);
            known.circle.impactAt(now + left(sound.pitch()));
            others.add(known);
        } else if (known.circle.pending() && !near(sound.pitch(), known.pitch)) {
            known.sure |= sound.pitch() < known.pitch;
            known.pitch = sound.pitch();
            known.circle.impactAt(now + left(sound.pitch()));
        }
    }

    /** The sound of an impact: the circle there lands now. */
    boolean land(SoundHeard sound) {
        Other known = at(sound.position());
        if (known == null || !known.circle.pending()) return false;
        known.sure = true;
        known.circle.impactAt(sound.atMillis());
        return true;
    }

    private Other at(Vec3 place) {
        for (var other : others) {
            if (other.circle.pending() && other.centre.distanceTo(place) < 1) return other;
        }
        return null;
    }

    void observe(List<FreezeCircle.Candidate> mobs, long now) {
        for (Iterator<Other> all = others.iterator(); all.hasNext(); ) {
            var other = all.next();
            if (!other.sure && other.circle.impactIn(now) == 0) {
                all.remove();
                continue;
            }
            other.circle.observe(mobs, now);
            other.circle.landed();
            if (!other.circle.busy()) all.remove();
        }
    }

    void setup(Setup setup) {
        for (var other : others) setup.configure(other.circle);
    }

    /** Circles to draw. */
    List<Other> charging() {
        if (others.isEmpty()) return List.of();
        return others.stream().filter(o -> o.sure && o.circle.pending()).toList();
    }

    /** The longest time this mob stays frozen by someone else. */
    long frozenLeft(int id, long now) {
        long left = 0;
        for (var other : others) left = Math.max(left, other.circle.frozenLeft(id, now));
        return left;
    }

    /** The time to the first impact around this mob, if it stands in a circle of someone else. */
    OptionalLong inside(int id, long now) {
        return others.stream().filter(o -> o.sure && o.circle.pending() && o.circle.insideNow().contains(id))
                .mapToLong(o -> o.circle.impactIn(now)).min();
    }

    boolean busy() {
        return !others.isEmpty();
    }

    void clear() {
        others.clear();
    }
}
