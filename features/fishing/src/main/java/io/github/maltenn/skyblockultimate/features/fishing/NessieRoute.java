package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.LinkedHashMap;
import java.util.Map;

final class NessieRoute {
    record Mouth(String key, String name, Vec3 point) {}
    // Approximate entrances only, from Feesh NessieDestinationAlert.kt (Apache-2.0).
    static final Mouth DELVE = new Mouth("delve", "Driptoad Delve", new Vec3(-663, 71, 12));
    static final Mouth DRAGON = new Mouth("dragon", "Dragon's Lair", new Vec3(-660, 71, 0));
    private static final String NAME = SeaCreatureCatalog.byKey("nessie").orElseThrow().name();

    record Change(int id, Mouth mouth, boolean ready) {}

    private static final class Track {
        final long first;
        long last;
        double widest;
        boolean fleeing;
        Mouth mouth;
        long arrived;
        boolean ready;

        Track(long now) {
            first = now;
        }
    }

    private final Map<Integer, Track> tracks = new LinkedHashMap<>();

    Change read(Mob mob, long now) {
        if (!NAME.equalsIgnoreCase(mob.name())) return null;
        expire(now);
        Track t = tracks.get(mob.id());
        boolean baseline = t == null;
        if (baseline) {
            if (tracks.size() == 4) return null;
            t = new Track(now);
            tracks.put(mob.id(), t);
        }
        t.last = now;
        if (t.ready) return null;
        var box = mob.box().orElse(null);
        double width = box == null ? 0 : box.max().x() - box.min().x();
        long max = mob.maxHealth().orElse(0);
        double percent = max > 0 && mob.health().isPresent() ? 100.0 * mob.health().getAsLong() / max : Double.NaN;
        if (t.mouth != null) {
            if (percent < 49 || (t.widest > 0 && width >= .95 * t.widest)) {
                t.ready = true;
                return new Change(mob.id(), t.mouth, true);
            }
            return null;
        }
        boolean half = percent >= 49 && percent <= 51;
        boolean large = t.widest > 0 && width >= .95 * t.widest;
        if (!half || large) {
            // An unreadable health line mid-flight must not promote a small body to full size.
            if (!Double.isNaN(percent)) t.fleeing = false;
            if (!t.fleeing) t.widest = Math.max(t.widest, width);
            return null;
        }
        t.fleeing = true;
        double delve = mob.position().distanceTo(DELVE.point());
        double dragon = mob.position().distanceTo(DRAGON.point());
        if (Math.min(delve, dragon) > 5) return null;
        t.mouth = delve <= dragon ? DELVE : DRAGON;
        t.arrived = now;
        return baseline ? null : new Change(mob.id(), t.mouth, false);
    }

    void expire(long now) {
        if (!tracks.isEmpty()) tracks.values().removeIf(t -> now - t.first >= 360_000 || now - t.last >= 60_000);
    }

    boolean active(Mouth mouth, long now, boolean marker) {
        for (Track t : tracks.values()) {
            if (t.mouth == mouth && !t.ready && (!marker || now - t.arrived < 90_000)) return true;
        }
        return false;
    }

    void died(int id) {
        tracks.remove(id);
    }

    void clear() {
        tracks.clear();
    }
}
