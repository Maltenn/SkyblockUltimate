package io.github.maltenn.skyblockultimate.features.world;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.TreeMap;

final class MirrorCatalog {
    record Result(MirrorBook book, int skipped) {}
    static final Result BUNDLED = load();

    private MirrorCatalog() {}

    private static Result load() {
        try (var input = MirrorCatalog.class.getResourceAsStream("/data/world/mirrorverse_routes.csv")) {
            if (input != null) return parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Personal routes still work if the resource is unavailable.
        }
        return new Result(new MirrorBook(), 1);
    }

    static Result parse(String csv) {
        var rooms = new EnumMap<MirrorRoom, TreeMap<Integer, MirrorPoint>>(MirrorRoom.class);
        int skipped = 0;
        for (String row : csv.lines().toList()) {
            if (row.isBlank() || row.startsWith("#") || row.equals("room,stop,x,y,z,source,note")) continue;
            String[] fields = row.split(",", 7);
            try {
                if (fields.length != 7 || !fields[5].equals("RECORDED")) throw new IllegalArgumentException();
                var room = MirrorRoom.of(fields[0]).orElseThrow(IllegalArgumentException::new);
                int number = Integer.parseInt(fields[1]);
                var point = MirrorPoint.parse(fields[2] + "," + fields[3] + "," + fields[4]);
                var stops = rooms.computeIfAbsent(room, ignored -> new TreeMap<>());
                if (number < 1 || stops.size() >= MirrorRun.LIMIT || stops.putIfAbsent(number, point) != null)
                    skipped++;
            } catch (IllegalArgumentException invalid) {
                skipped++;
            }
        }
        var book = new MirrorBook();
        rooms.forEach((room, stops) -> book.record(room, List.copyOf(stops.values())));
        return new Result(book, skipped);
    }
}
