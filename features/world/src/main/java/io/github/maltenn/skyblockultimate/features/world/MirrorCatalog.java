package io.github.maltenn.skyblockultimate.features.world;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class MirrorCatalog {
    /** How wide a room's platforms are, and the stops a shortcut leads to, by the stop it leaves from. */
    record Layout(int size, Map<Integer, Integer> shortcuts) {
        static final Layout PLAIN = new Layout(1, Map.of());
        Layout { shortcuts = Map.copyOf(shortcuts); }
    }
    record Result(MirrorBook book, Map<MirrorRoom, Layout> layouts, int skipped) {
        Layout layout(MirrorRoom room) { return layouts.getOrDefault(room, Layout.PLAIN); }
    }
    private static final String HEADER = "room,stop,x,y,z,size,shortcut,source,note";
    private static final Set<String> SOURCES = Set.of("RECORDED", "SKYHANNI_REPO");
    static final Result BUNDLED = load();

    private MirrorCatalog() {}

    private static Result load() {
        try (var input = MirrorCatalog.class.getResourceAsStream("/data/world/mirrorverse_routes.csv")) {
            if (input != null) return parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Personal routes still work if the resource is unavailable.
        }
        return new Result(new MirrorBook(), Map.of(), 1);
    }

    /** A room with one bad row is left out whole: its other rows would lead past a platform. */
    static Result parse(String csv) {
        var rooms = new EnumMap<MirrorRoom, List<MirrorPoint>>(MirrorRoom.class);
        var layouts = new EnumMap<MirrorRoom, Layout>(MirrorRoom.class);
        var broken = EnumSet.noneOf(MirrorRoom.class);
        int skipped = 0;
        for (String row : csv.lines().toList()) {
            if (row.isBlank() || row.startsWith("#") || row.equals(HEADER)) continue;
            String[] fields = row.split(",", 9);
            var room = MirrorRoom.of(fields[0]).orElse(null);
            try {
                if (room == null || fields.length != 9 || !SOURCES.contains(fields[7])) throw new IllegalArgumentException();
                var stops = rooms.computeIfAbsent(room, ignored -> new ArrayList<>());
                int number = Integer.parseInt(fields[1]);
                int size = Integer.parseInt(fields[5]);
                int shortcut = fields[6].isEmpty() ? 0 : Integer.parseInt(fields[6]);
                if (number != stops.size() + 1 || number > MirrorRun.LIMIT || size < 1 || size > 3
                        || shortcut != 0 && shortcut <= number + 1) throw new IllegalArgumentException();
                stops.add(MirrorPoint.parse(fields[2] + "," + fields[3] + "," + fields[4]));
                var before = layouts.getOrDefault(room, Layout.PLAIN);
                var shortcuts = new HashMap<>(before.shortcuts());
                if (shortcut != 0) shortcuts.put(number, shortcut);
                layouts.put(room, new Layout(size, shortcuts));
            } catch (IllegalArgumentException invalid) {
                skipped++;
                if (room != null) broken.add(room);
            }
        }
        rooms.forEach((room, stops) -> {
            if (layouts.getOrDefault(room, Layout.PLAIN).shortcuts().values().stream().anyMatch(to -> to > stops.size()))
                broken.add(room);
        });
        var book = new MirrorBook();
        rooms.forEach((room, stops) -> {
            if (!broken.contains(room)) book.record(room, stops);
        });
        broken.forEach(layouts::remove);
        return new Result(book, Map.copyOf(layouts), skipped);
    }
}
