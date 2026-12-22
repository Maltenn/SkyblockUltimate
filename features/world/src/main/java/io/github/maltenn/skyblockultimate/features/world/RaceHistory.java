package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/** Profile-scoped labels. A route version guards the sparse stop-index/time pairs. */
record RaceHistory(Tracker tracker) {
    private static String key(String name) {
        return "best." + name.toLowerCase(Locale.ROOT);
    }

    RaceBook.Best read(String name, RouteBook.Route route) {
        String saved = tracker.label(key(name)).orElse("");
        if (saved.isEmpty()) return RaceBook.Best.NONE;
        String[] parts = saved.split(",");
        try {
            long time = Long.parseLong(parts[0]);
            int version = Integer.parseInt(parts[1]);
            var splits = new HashMap<Integer, Long>();
            for (int i = 2; i < parts.length; i += 2)
                splits.put(Integer.parseInt(parts[i]), Long.parseLong(parts[i + 1]));
            return new RaceBook.Best(time, version, Map.copyOf(splits)).forRoute(route);
        } catch (NumberFormatException | IndexOutOfBoundsException ignored) {
            return RaceBook.Best.NONE;
        }
    }

    void save(String name, RaceBook.Best best) {
        String key = key(name);
        var keys = new ArrayList<>(List.of(tracker.label("index").orElse("").split(",")));
        keys.remove("");
        keys.remove(key);
        keys.add(key);
        while (keys.size() > 32) tracker.removeLabel(keys.removeFirst());
        tracker.setLabel("index", String.join(",", keys));
        var data = new StringJoiner(",").add(Long.toString(best.millis())).add(Integer.toString(best.version()));
        best.splits().forEach((index, time) -> data.add(index.toString()).add(time.toString()));
        tracker.setLabel(key, data.toString());
    }
}
