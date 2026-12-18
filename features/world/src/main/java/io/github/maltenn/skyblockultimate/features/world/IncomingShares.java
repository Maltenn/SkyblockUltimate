package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class IncomingShares {
    private static final List<String> COMPASS = List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();
    private long lifetime;

    record Pending(String kind, String channel, int x, int y, int z, long atMillis) {
        boolean active(long now) { return now - atMillis < 15_000; }
        boolean matches(int x, int y, int z, long now) {
            return active(now) && this.x == x && this.y == y && this.z == z;
        }
    }

    record Entry(String island, String sender, Channel channel, int x, int y, int z, String note,
                 long received, long expires, boolean kept) {
        Entry update(long until, boolean saved) {
            return new Entry(island, sender, channel, x, y, z, note, received, until, saved);
        }

        Row row(Optional<Vec3> feet, long now) {
            Vec3 block = new Vec3(x, y, z);
            return new Row(sender, note, feet.map(p -> Math.round(p.distanceTo(block))),
                    feet.map(p -> compass(x - p.x(), z - p.z())).orElse(""), (expires - now + 999) / 1000, kept);
        }
    }

    record Row(String sender, String note, Optional<Long> distance, String direction, long seconds, boolean kept) {
        String bearing() {
            return distance.map(m -> " · " + m + " m " + direction).orElse("");
        }

    }

    static String compass(double dx, double dz) {
        return COMPASS.get(Math.floorMod(Math.round(Math.atan2(dx, -dz) * 4 / Math.PI), 8));
    }

    IncomingShares(long seconds) {
        configure(seconds);
    }

    void configure(long seconds) {
        lifetime = seconds * 1000;
        entries.replaceAll((key, e) -> e.update(e.received + lifetime, e.kept));
    }

    void add(String island, String sender, Channel channel, int x, int y, int z, String note, long now,
             Pending pending, boolean diana) {
        if (pending != null && pending.matches(x, y, z, now)) return;
        if (diana && DianaSharePatterns.NOTE.compiled().matcher(note).matches()) return;
        entries.putFirst(sender.toLowerCase(Locale.ROOT),
                new Entry(island, sender, channel, x, y, z, note, now, now + lifetime, false));
    }

    void reached(String sender, int x, int y, int z) {
        // ChatCoords reports just the first sender for a merged marker.
        entries.values().removeIf(e -> e.x == x && e.y == y && e.z == z);
    }

    void kept(Entry entry) {
        entries.replace(entry.sender.toLowerCase(Locale.ROOT), entry, entry.update(entry.expires, true));
    }

    void expire(long now) { entries.values().removeIf(e -> e.expires <= now); }
    void clearIsland() { entries.clear(); }
    int size() { return entries.size(); }

    Optional<Entry> newest(String island) {
        return entries.values().stream().filter(e -> e.island.equals(island) && !e.kept).findFirst();
    }

    List<Row> rows(String island, Optional<Vec3> feet, long now, int limit) {
        return entries.values().stream().filter(e -> e.island.equals(island) && e.expires > now)
                .limit(limit).map(e -> e.row(feet, now)).toList();
    }
}
