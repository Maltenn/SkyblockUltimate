package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.stream.Collectors;

/** Client-thread book. Index by centre, with a maximum extent of four blocks either side. */
final class NaturalVeins {
    static final int LIMIT = 1000; // A whole book fits one waypoint import.
    static final Set<Gem.Type> GEMS = Set.of(Gem.Type.RUBY, Gem.Type.AMETHYST, Gem.Type.JADE,
            Gem.Type.SAPPHIRE, Gem.Type.AMBER, Gem.Type.TOPAZ, Gem.Type.JASPER);
    private final Set<Spot> entries = new LinkedHashSet<>();
    private final Map<Integer, List<Spot>> cells = new HashMap<>();
    boolean dirty;

    static final class Spot {
        /** Null for a place from the list, never in the book. */
        final Gem.Type gem;
        final SequencedSet<String> servers = new LinkedHashSet<>();
        final Set<Vec3> blocks = new LinkedHashSet<>();
        long last;
        Vec3 min, max;

        Spot(Gem.Type gem) { this.gem = gem; }

        boolean known() { return servers.size() >= 2; }

        Vec3 center() {
            return new Vec3((min.x()+max.x()+1)/2, (min.y()+max.y()+1)/2, (min.z()+max.z()+1)/2);
        }

        void add(Vec3 p) {
            blocks.add(p);
            if (min == null) min = max = p;
            min = new Vec3(Math.min(min.x(), p.x()), Math.min(min.y(), p.y()), Math.min(min.z(), p.z()));
            max = new Vec3(Math.max(max.x(), p.x()), Math.max(max.y(), p.y()), Math.max(max.z(), p.z()));
        }

        boolean joins(Spot other) {
            if (gem != other.gem || !fits(min.x(), max.x(), other.min.x(), other.max.x())
                    || !fits(min.y(), max.y(), other.min.y(), other.max.y())
                    || !fits(min.z(), max.z(), other.min.z(), other.max.z())) return false;
            for (Vec3 a : blocks) for (Vec3 b : other.blocks) if (a.distanceTo(b) <= 3) return true;
            return false;
        }

        private static boolean fits(double low, double high, double a, double b) {
            return Math.max(high, b) - Math.min(low, a) <= 8;
        }

        String waypoint() {
            Vec3 p = center();
            return (int) p.x() + " " + (int) p.y() + " " + (int) p.z() + " " + gem.label();
        }
    }

    private static int cell(Vec3 p) { return ((int) p.x() >> 5) * 64 + ((int) p.z() >> 5); }

    private void index(Spot spot) {
        entries.add(spot);
        cells.computeIfAbsent(cell(spot.center()), ignored -> new ArrayList<>()).add(spot);
    }

    void remove(Spot spot) {
        entries.remove(spot);
        int key = cell(spot.center());
        List<Spot> bucket = cells.get(key);
        bucket.remove(spot);
        if (bucket.isEmpty()) cells.remove(key);
        dirty = true;
    }

    void clear() {
        entries.clear();
        cells.clear();
        dirty = true;
    }

    List<Spot> near(Vec3 p, int range) {
        if (entries.isEmpty()) return List.of();
        List<Spot> result = new ArrayList<>();
        for (int x = (int) (p.x()-range) >> 5; x <= (int) (p.x()+range) >> 5; x++) {
            for (int z = (int) (p.z()-range) >> 5; z <= (int) (p.z()+range) >> 5; z++) {
                var bucket = cells.get(x * 64 + z);
                if (bucket != null) for (Spot s : bucket) if (s.center().distanceTo(p) <= range) result.add(s);
            }
        }
        result.sort(Comparator.comparingDouble(s -> s.center().distanceTo(p)));
        return result;
    }

    void learn(Gem.Type gem, Vec3 p, String server, long now) {
        if (!GEMS.contains(gem) || server.isBlank() || !StructureLocations.inside(p)) return;
        Spot merged = new Spot(gem);
        merged.add(p);
        merged.last = now;
        merged.servers.add(server);
        // A bridge can join two previously separate groups, even across cell boundaries.
        var candidates = near(p.add(.5, .5, .5), 15);
        boolean changed;
        do {
            changed = false;
            for (var it = candidates.iterator(); it.hasNext();) {
                Spot old = it.next();
                if (!merged.joins(old)) continue;
                remove(old);
                it.remove();
                old.blocks.forEach(merged::add);
                merged.servers.addAll(old.servers);
                merged.last = Math.max(merged.last, old.last);
                changed = true;
            }
        } while (changed);
        // Two lobbies prove a vein. Keep a few more so the save stays small.
        while (merged.servers.size() > 8) merged.servers.removeLast();
        if (entries.size() == LIMIT) {
            Spot oldest = Collections.min(entries, Comparator.comparing(Spot::known).thenComparingLong(s -> s.last));
            if (oldest.known() && !merged.known()) return;
            remove(oldest);
        }
        index(merged);
        dirty = true;
    }

    int size() { return entries.size(); }
    long known() { return entries.stream().filter(Spot::known).count(); }
    String share() { return entries.stream().map(Spot::waypoint).collect(Collectors.joining("\n")); }

    String save() {
        StringJoiner rows = new StringJoiner(";");
        for (Spot s : entries) {
            // Hollows corners use ten bits each for X and Z and eight for Y.
            StringJoiner points = new StringJoiner(",");
            for (Vec3 p : s.blocks) points.add(Integer.toString(((int) p.x() << 18) | ((int) p.z() << 8) | (int) p.y(), 36));
            rows.add(s.gem.name() + "|" + s.last + "|" + String.join(",", s.servers) + "|" + points);
        }
        return rows.toString();
    }

    static NaturalVeins load(String text) {
        NaturalVeins book = new NaturalVeins();
        if (text.isBlank()) return book;
        try {
            for (String row : text.split(";", -1)) {
                String[] fields = row.split("\\|", -1);
                if (fields.length != 4 || book.size() == LIMIT) return new NaturalVeins();
                Spot s = new Spot(Gem.Type.valueOf(fields[0]));
                if (!GEMS.contains(s.gem)) return new NaturalVeins();
                s.last = Long.parseLong(fields[1]);
                if (s.last < 0) return new NaturalVeins();
                for (String id : fields[2].split(",", -1)) {
                    if (id.isBlank() || id.length() > 24) return new NaturalVeins();
                    s.servers.add(id);
                }
                for (String point : fields[3].split(",", -1)) {
                    int n = Integer.parseInt(point, 36);
                    Vec3 p = new Vec3(n >>> 18, n & 255, (n >>> 8) & 1023);
                    if (!StructureLocations.inside(p)) return new NaturalVeins();
                    s.add(p);
                }
                if (s.max.x() - s.min.x() > 8 || s.max.y() - s.min.y() > 8 || s.max.z() - s.min.z() > 8)
                    return new NaturalVeins();
                book.index(s);
            }
        } catch (IllegalArgumentException damaged) {
            return new NaturalVeins();
        }
        return book;
    }
}
