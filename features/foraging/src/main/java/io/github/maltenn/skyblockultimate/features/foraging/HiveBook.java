package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class HiveBook {
    record Hive(int x, int y, int z, long lastLoot, boolean fastAtLoot, boolean confirmed,
                boolean skipLearn, long lastSeen, boolean full) {
        Hive(int x, int y, int z, long lastLoot, boolean fastAtLoot, boolean confirmed, boolean skipLearn, long lastSeen) {
            this(x, y, z, lastLoot, fastAtLoot, confirmed, skipLearn, lastSeen, false);
        }

        Vec3 position() { return new Vec3(x, y, z); }
        double distanceTo(Vec3 other) {
            double dx = x - other.x(), dy = y - other.y(), dz = z - other.z();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        int flags() { return (fastAtLoot ? 1 : 0) | (confirmed ? 2 : 0) | (skipLearn ? 4 : 0) | (full ? 8 : 0); }
    }

    private final List<Hive> rows = new ArrayList<>();
    // Keep the actual rate with each accelerated loot across buff rotations.
    private final Map<Vec3, Integer> rates = new HashMap<>();
    // Hives whose block has shown honey. Some never do on some lobbies, so their zero means nothing.
    private final Set<Vec3> shows = new HashSet<>();
    // When the text over the hive said it refills. Better than any timer of ours.
    private final Map<Vec3, Long> until = new HashMap<>();

    List<Hive> hives() { return Collections.unmodifiableList(rows); }
    int percent(Hive hive) { return rates.isEmpty() ? 20 : rates.getOrDefault(hive.position(), 20); }

    void clear() {
        rows.clear();
        rates.clear();
        shows.clear();
        until.clear();
    }

    boolean shows(Hive hive) { return shows.contains(hive.position()); }

    boolean shows(Hive hive, boolean honey) {
        return honey ? shows.add(hive.position()) : shows.remove(hive.position());
    }

    /** Until the hive is full: as the text over it said, else by our timer. */
    long remaining(Hive hive, long base, long now) {
        Long said = hive.full() ? null : until.get(hive.position());
        return said == null ? new HiveTimer(base, percent(hive)).remaining(hive, now) : Math.max(0, said - now);
    }

    /** The text over the hive tells when it refills. Not a loot, so it starts no round. */
    boolean seenRefilling(Hive hive, long at, long now) {
        Long said = until.get(hive.position());
        if (said != null && Math.abs(said - at) < 2000 && hive.confirmed && !hive.full) return false;
        until.put(hive.position(), at);
        rows.set(rows.indexOf(hive), new Hive(hive.x, hive.y, hive.z, hive.lastLoot, hive.fastAtLoot, true,
                hive.skipLearn, now, false));
        return true;
    }

    /** The hive under a floating text: in its column, from two blocks above the text to four below it. */
    static boolean under(Vec3 corner, Vec3 text) {
        double x = corner.x() + .5 - text.x(), z = corner.z() + .5 - text.z(), up = text.y() - corner.y();
        return x * x + z * z <= 1.5 && up >= -2 && up <= 4;
    }

    Optional<Hive> nearest(Vec3 feet, double within) {
        int index = nearestIndex(feet, within);
        return index < 0 ? Optional.empty() : Optional.of(rows.get(index));
    }

    /** Asked for every nest of every read, so it makes no positions. */
    private int nearestIndex(Vec3 feet, double within) {
        int best = -1;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < rows.size(); i++) {
            double distance = rows.get(i).distanceTo(feet);
            if (distance <= within && (best < 0 || distance < nearest)) {
                best = i;
                nearest = distance;
            }
        }
        return best;
    }

    void learn(Vec3 corner, long now) {
        int index = nearestIndex(corner, 1);
        if (index < 0) {
            insert(new Hive((int) Math.floor(corner.x()), (int) Math.floor(corner.y()),
                    (int) Math.floor(corner.z()), -1, false, false, false, now), 20);
        } else {
            Hive old = rows.get(index);
            rows.set(index, new Hive(old.x, old.y, old.z, old.lastLoot, old.fastAtLoot,
                    old.confirmed, old.skipLearn, now, old.full));
        }
    }

    /** Seen full of honey, so ready whatever the timer says. */
    boolean seenFull(Hive hive, long now) {
        if (hive.full) return false;
        until.remove(hive.position());
        rows.set(rows.indexOf(hive), new Hive(hive.x, hive.y, hive.z, hive.lastLoot, hive.fastAtLoot, true,
                hive.skipLearn, now, true));
        return true;
    }

    /** Seen empty. After it was full that means emptied without a loot line, so its timer starts now. */
    boolean seenEmpty(Hive hive, long now) {
        if (!hive.full) return false;
        until.remove(hive.position());
        rates.remove(hive.position());
        rows.set(rows.indexOf(hive), new Hive(hive.x, hive.y, hive.z, now, false, true, true, now));
        return true;
    }

    private void insert(Hive hive, int rate) {
        rows.add(hive);
        if (hive.fastAtLoot) rates.put(hive.position(), rate);
        if (rows.size() > 64) {
            Hive oldest = Collections.min(rows, Comparator.comparing(Hive::confirmed).thenComparingLong(Hive::lastSeen));
            remove(oldest);
            shows.remove(oldest.position());
        }
    }

    private void remove(Hive hive) {
        rows.remove(hive);
        rates.remove(hive.position());
        until.remove(hive.position());
    }

    long loot(Vec3 corner, boolean fast, long now) {
        return loot(corner, fast ? 20 : 0, now);
    }

    long loot(Vec3 corner, int rate, long now) {
        Hive old = nearest(corner, 1).orElse(null);
        if (old != null) remove(old);
        insert(new Hive((int) Math.floor(corner.x()), (int) Math.floor(corner.y()),
                (int) Math.floor(corner.z()), now, rate > 0, true, false, now), rate);
        return old == null ? -1 : old.lastLoot;
    }

    Optional<Hive> queenBee(long now) {
        Hive latest = null;
        for (Hive h : rows) {
            if (h.lastLoot >= 0 && h.lastLoot <= now && now - h.lastLoot <= 5000
                    && (latest == null || h.lastLoot >= latest.lastLoot)) latest = h;
        }
        if (latest == null) return Optional.empty();
        remove(latest);
        Hive ready = new Hive(latest.x, latest.y, latest.z, -1, false, true, true, now);
        insert(ready, 20);
        return Optional.of(ready);
    }

    String encode() {
        var result = new StringJoiner(";");
        for (Hive h : rows) {
            result.add(h.x + "," + h.y + "," + h.z + "," + h.lastLoot + ","
                    + (h.flags() | (shows(h) ? 16 : 0)) + "," + h.lastSeen + "," + percent(h)
                    + (until.containsKey(h.position()) ? "," + until.get(h.position()) : ""));
        }
        return result.toString();
    }

    void decode(String data) {
        clear();
        for (String row : data.split(";")) {
            String[] f = row.split(",");
            if (f.length < 5 || f.length > 8) continue;
            try {
                long loot = Long.parseLong(f[3]);
                int flags = Integer.parseInt(f[4]);
                long seen = f.length > 5 ? Long.parseLong(f[5]) : Math.max(0, loot);
                int rate = f.length > 6 ? Integer.parseInt(f[6]) : 20;
                long said = f.length > 7 ? Long.parseLong(f[7]) : -1;
                if (loot < -1 || flags < 0 || flags > 31 || seen < 0 || rate < 1 || rate > 99) continue;
                Hive h = new Hive(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        loot, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, seen, (flags & 8) != 0);
                if (nearest(h.position(), 1).isPresent()) continue;
                insert(h, rate);
                if ((flags & 16) != 0) shows.add(h.position());
                if (said >= 0) until.put(h.position(), said);
            } catch (NumberFormatException ignored) {
                // Preserve other hives when a single entry is damaged.
            }
        }
    }
}
