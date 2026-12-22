package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SpotBook {
    private final TextMemo<KuudraPatterns.Drop> drops = new TextMemo<>(KuudraPatterns::drop);
    private static final int CAP = 12;
    private final Map<Vec3, Integer> misses = new LinkedHashMap<>();
    private final Set<Vec3> filled = new HashSet<>(), confirmed = new HashSet<>(), visited = new HashSet<>();

    List<Vec3> all() { return List.copyOf(misses.keySet()); }
    List<Vec3> open() { return misses.keySet().stream().filter(p -> !filled.contains(p)).toList(); }

    void visit(Vec3 player) {
        for (var point : misses.keySet()) if (point.distanceTo(player) <= 40) visited.add(point);
    }

    void learn(List<NameTag> tags) {
        drops.begin(KuudraPatterns.DONE.compiled(), KuudraPatterns.OPEN.compiled());
        for (var tag : tags) {
            var drop = drops.get(tag.text());
            if (drop == KuudraPatterns.Drop.OTHER) continue;
            var pos = tag.position();
            var rounded = new Vec3(Math.round(pos.x()), Math.round(pos.y()), Math.round(pos.z()));
            var point = misses.keySet().stream().filter(p -> p.distanceTo(rounded) <= 2)
                    .min(Comparator.comparingDouble(rounded::distanceTo)).orElse(rounded);
            if (misses.size() == CAP && !misses.containsKey(point)) continue;
            misses.put(point, 0);
            confirmed.add(point);
            if (drop == KuudraPatterns.Drop.FILLED) filled.add(point);
            else filled.remove(point);
        }
    }

    void newRun() {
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
            for (String row : text.split(";", -1)) {
                var fields = row.split(",", -1);
                if (fields.length != 5 || book.misses.size() == CAP) return new SpotBook();
                var p = new Vec3(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
                int count = Integer.parseInt(fields[3]);
                if (count < 0 || count > 2 || book.misses.put(p, count) != null) return new SpotBook();
                if (fields[4].equals("1")) book.visited.add(p);
                else if (!fields[4].equals("0")) return new SpotBook();
            }
            return book;
        } catch (NumberFormatException bad) {
            return new SpotBook();
        }
    }
}
