package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import java.util.TreeSet;

record KeepName(String name, boolean already) {
    static KeepName resolve(IncomingShares.Entry entry, List<Waypoint> saved) {
        var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Waypoint w : saved) {
            if (w.x() == entry.x() && w.y() == entry.y() && w.z() == entry.z()) return new KeepName(w.name(), true);
            names.add(w.name());
        }
        String base = ShareFill.plain(entry.sender() + " " + entry.note());
        String name = ShareFill.clip(base, 32);
        for (int n = 2; names.contains(name); n++) {
            String suffix = " " + n;
            name = ShareFill.clip(base, 32 - suffix.length()) + suffix;
        }
        return new KeepName(name, false);
    }
}
