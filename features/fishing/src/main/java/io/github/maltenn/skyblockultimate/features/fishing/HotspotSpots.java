package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One island per tracker label. Store integer sums so rounding never biases the running mean. */
final class HotspotSpots {
    private record Entry(long x, long y, long z, int count) {
        Vec3 centre() {
            return new Vec3((double) x / count, (double) y / count, (double) z / count);
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    int size() { return entries.size(); }

    List<Vec3> centres() {
        return entries.stream().map(Entry::centre).toList();
    }

    private Entry nearest(Vec3 point, double limit) {
        Entry best = null;
        for (var entry : entries) {
            double distance = point.distanceTo(entry.centre());
            if (distance <= limit) {
                limit = distance;
                best = entry;
            }
        }
        return best;
    }

    Vec3 nearby(Vec3 point) {
        Entry match = nearest(point, 15);
        return match == null ? null : match.centre();
    }

    void learn(Vec3 point) {
        long x = Math.round(point.x()), y = Math.round(point.y()), z = Math.round(point.z());
        Entry previous = nearest(new Vec3(x, y, z), 6);
        if (previous != null) {
            entries.remove(previous);
            entries.add(new Entry(previous.x + x, previous.y + y, previous.z + z, previous.count + 1));
        } else {
            if (size() == 64) entries.remove(entries.stream().min(Comparator.comparingInt(Entry::count)).orElseThrow());
            entries.add(new Entry(x, y, z, 1));
        }
    }

    String encode() {
        var text = new StringBuilder("v1");
        for (var e : entries) {
            text.append(';').append(e.x).append(',').append(e.y).append(',').append(e.z).append(',').append(e.count);
        }
        return text.toString();
    }

    static HotspotSpots decode(String text) {
        var spots = new HotspotSpots();
        if (text == null || !text.startsWith("v1;")) return spots;
        for (String row : text.substring(3).split(";")) {
            if (spots.size() == 64) break;
            String[] parts = row.split(",", -1);
            if (parts.length != 4) continue;
            try {
                int n = Integer.parseInt(parts[3]);
                if (n <= 0 || n == Integer.MAX_VALUE) continue;
                var entry = new Entry(Long.parseLong(parts[0]), Long.parseLong(parts[1]), Long.parseLong(parts[2]), n);
                Vec3 p = entry.centre();
                if (Math.max(Math.max(Math.abs(p.x()), Math.abs(p.z())), Math.abs(p.y())) <= 30_000_000)
                    spots.entries.add(entry);
            } catch (NumberFormatException ignored) {
                // Preserve other sightings when one entry is damaged.
            }
        }
        return spots;
    }
}
