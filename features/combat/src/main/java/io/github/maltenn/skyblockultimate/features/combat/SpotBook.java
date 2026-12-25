package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SpotBook {
    private final TagMemo<KuudraPatterns.Drop> drops = KuudraPatterns.drops();
    private static final int CAP = 12;
    private final Map<Vec3, Integer> misses = new LinkedHashMap<>();
    private final Set<Vec3> filled = new HashSet<>(), confirmed = new HashSet<>(), visited = new HashSet<>();
    /** Whether {@link #encode} may answer something else than last time. */
    private boolean changed = true;

    int size() { return misses.size(); }

    /** True once after a change, so an unchanged book is not written out with every mob update. */
    boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    List<Vec3> all() { return List.copyOf(misses.keySet()); }
    /** The open places, with those of the six known ones no tag was seen at. Every place once all are filled. */
    List<Vec3> targets() {
        var result = new ArrayList<>(open());
        for (var place : CrateSpot.drops()) if (!misses.containsKey(place)) result.add(place);
        return result.isEmpty() ? all() : result;
    }
    List<Vec3> open() { return misses.keySet().stream().filter(p -> !filled.contains(p)).toList(); }

    void visit(Vec3 player) {
        for (var point : misses.keySet()) if (point.distanceTo(player) <= 40 && visited.add(point)) changed = true;
    }

    void learn(List<NameTag> tags) {
        drops.begin(KuudraPatterns.DONE.compiled(), KuudraPatterns.OPEN.compiled());
        for (int i = 0; i < tags.size(); i++) {
            var tag = tags.get(i);
            var drop = drops.get(tag.text());
            if (drop == KuudraPatterns.Drop.OTHER) continue;
            var pos = tag.position();
            var rounded = new Vec3(Math.round(pos.x()), Math.round(pos.y()), Math.round(pos.z()));
            var point = known(CrateSpot.drop(rounded));
            if (misses.size() == CAP && !misses.containsKey(point)) continue;
            Integer missed = misses.put(point, 0);
            if (missed == null || missed != 0) changed = true;
            if (confirmed.add(point)) changed = true;
            if (drop == KuudraPatterns.Drop.FILLED) filled.add(point);
            else filled.remove(point);
        }
    }

    /** The nearest known spot within two blocks, or the place itself. */
    private Vec3 known(Vec3 place) {
        Vec3 nearest = place;
        double least = Double.POSITIVE_INFINITY;
        for (var point : misses.keySet()) {
            double distance = point.distanceTo(place);
            if (distance <= 2 && distance < least) {
                nearest = point;
                least = distance;
            }
        }
        return nearest;
    }

    void newRun() {
        changed = true;
        for (var point : visited) {
            if (!confirmed.contains(point) && misses.merge(point, 1, Integer::sum) >= 3) misses.remove(point);
        }
        visited.clear();
        confirmed.clear();
        filled.clear();
    }

    // Save pending visits too, since island deactivation can precede the next server notification.
    String encode() {
        var rows = new StringJoiner(";");
        misses.forEach((p, n) -> rows.add((int) p.x() + "," + (int) p.y() + "," + (int) p.z() + "," + n
                + "," + (visited.contains(p) && !confirmed.contains(p) ? 1 : 0)));
        return rows.toString();
    }

    static SpotBook decode(String text) {
        var book = new SpotBook();
        if (text == null || text.isBlank()) return book;
        try {
            var rows = new HashSet<Vec3>();
            for (String row : text.split(";", -1)) {
                var fields = row.split(",", -1);
                if (fields.length != 5 || rows.size() == CAP) return new SpotBook();
                var saved = new Vec3(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
                int count = Integer.parseInt(fields[3]);
                if (count < 0 || count > 2 || !rows.add(saved)) return new SpotBook();
                // Older books can hold two spots of one known place.
                var p = CrateSpot.drop(saved);
                book.misses.merge(p, count, Math::min);
                if (fields[4].equals("1")) book.visited.add(p);
                else if (!fields[4].equals("0")) return new SpotBook();
            }
            return book;
        } catch (NumberFormatException bad) {
            return new SpotBook();
        }
    }
}
