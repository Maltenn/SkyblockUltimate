package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class VeinBook {
    static final int LIMIT = 150;
    private final List<Entry> entries = new ArrayList<>();
    private boolean dirty;

    // Imported bounds stand in for individual observations omitted by the compact text format.
    private static final class Entry {
        GemVein vein;
        boolean known;
        final Set<Vec3> seen = new HashSet<>();
        final List<GemVein> imported = new ArrayList<>();

        Entry(GemVein vein) { this.vein = vein; }

        boolean contains(GemVein point, Vec3 block) {
            return seen.contains(block) || imported.stream().anyMatch(v -> v.near(point, 0));
        }
    }

    record Observation(GemVein vein, boolean learned, List<Vec3> merged) {}

    boolean changed() { return dirty; }

    List<GemVein> known() {
        return entries.stream().filter(e -> e.known).map(e -> e.vein).toList();
    }

    Observation see(Gem.Type gem, Vec3 block, Vec3 eye, boolean broken) {
        Vec3 c = block.add(.5, .5, .5);
        double length = eye.distanceTo(c);
        double k = length == 0 ? 0 : 1.1 / length;
        Vec3 anchor = length == 0 ? c.add(0, 1.1, 0)
                : c.add((eye.x() - c.x()) * k, (eye.y() - c.y()) * k, (eye.z() - c.z()) * k);
        int x = (int) block.x(), y = (int) block.y(), z = (int) block.z();
        GemVein point = new GemVein(gem, x, y, z, x, y, z, anchor, 1);
        Entry match = null;
        for (Entry e : entries) {
            if (!e.vein.near(point, 5)) continue;
            if (e.contains(point, block)) {
                boolean learned = broken && !e.known;
                e.known |= learned;
                dirty |= learned;
                return new Observation(e.vein, learned, List.of());
            }
            if (match == null && e.vein.union(point, false).fits()) match = e;
        }
        if (match == null) {
            if (entries.size() >= LIMIT) {
                Entry oldest = entries.stream().filter(e -> !e.known).findFirst().orElse(null);
                if (oldest == null) return null;
                entries.remove(oldest);
            }
            match = new Entry(point);
            entries.add(match);
        } else {
            match.vein = match.vein.union(point, false);
        }
        match.seen.add(block);
        List<Vec3> merged = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry other = entries.get(i);
            if (other == match || !match.vein.near(other.vein, 5)) continue;
            GemVein combined = match.vein.union(other.vein, true);
            if (!combined.fits()) continue;
            merged.add(match.vein.anchor());
            merged.add(other.vein.anchor());
            match.vein = combined;
            match.known |= other.known;
            match.seen.addAll(other.seen);
            match.imported.addAll(other.imported);
            entries.remove(i);
            i = -1; // The larger bounds may now reach an earlier entry.
        }
        boolean learned = !match.known && (broken || match.vein.blocks() >= 3);
        match.known |= learned;
        dirty |= match.known;
        return new Observation(match.vein, learned, merged);
    }

    String save() {
        dirty = false;
        return known().stream().map(v -> String.format(Locale.ROOT, "%s|%d|%d|%d|%d|%d|%d|%.1f|%.1f|%.1f|%d",
                v.gem().id(), v.minX(), v.minY(), v.minZ(), v.maxX(), v.maxY(), v.maxZ(),
                v.anchor().x(), v.anchor().y(), v.anchor().z(), v.blocks())).collect(Collectors.joining(";"));
    }

    void load(String text) {
        entries.clear();
        dirty = false;
        for (String row : text.split(";")) {
            if (entries.size() == LIMIT) break;
            String[] f = row.split("\\|", -1);
            if (f.length != 11) continue;
            try {
                Gem.Type gem = Gem.Type.valueOf(f[0].toUpperCase(Locale.ROOT));
                GemVein v = new GemVein(gem, Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]),
                        Integer.parseInt(f[4]), Integer.parseInt(f[5]), Integer.parseInt(f[6]),
                        new Vec3(Double.parseDouble(f[7]), Double.parseDouble(f[8]), Double.parseDouble(f[9])),
                        Integer.parseInt(f[10]));
                if (!v.valid() || v.blocks() > 24 * 24 * 24) continue;
                Entry entry = new Entry(v);
                entry.known = true;
                entry.imported.add(v);
                entries.add(entry);
            } catch (IllegalArgumentException ignored) {
                // Keep good rows on either side of a malformed entry.
            }
        }
    }
}
