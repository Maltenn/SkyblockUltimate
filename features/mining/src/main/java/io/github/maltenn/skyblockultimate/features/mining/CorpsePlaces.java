package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Where a corpse can lie, per mineshaft layout: the bundled places and the ones the player came upon themselves.
 * A place is where the feet of the armor stand are, one block below the corpse the player sees.
 */
final class CorpsePlaces {
    static final String PATH = "/data/mining/corpse_places.csv";
    static final String HEADER = "layout,x,y,z";
    /** A corpse this close to a place lies in it. */
    static final double SAME = 3;
    private static final int LEARNED_LIMIT = 60;
    private static final Map<String, List<Vec3>> BUNDLED = bundled();

    private final Map<String, List<Vec3>> learned = new LinkedHashMap<>();

    CorpsePlaces(String saved) {
        for (String row : saved.split(";")) {
            String[] fields = row.split(",");
            if (fields.length == 4 && count() < LEARNED_LIMIT) {
                read(fields).ifPresent(p -> learned.computeIfAbsent(fields[0], k -> new ArrayList<>()).add(p));
            }
        }
    }

    private static Map<String, List<Vec3>> bundled() {
        try (var input = CorpsePlaces.class.getResourceAsStream(PATH)) {
            if (input == null) return Map.of();
            return load(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return Map.of();
        }
    }

    static Map<String, List<Vec3>> load(String csv) {
        var rows = csv.lines().filter(line -> !line.startsWith("#") && !line.isBlank()).iterator();
        if (!rows.hasNext() || !HEADER.equals(rows.next())) return Map.of();
        var result = new HashMap<String, List<Vec3>>();
        while (rows.hasNext()) {
            String[] fields = rows.next().split(",");
            if (fields.length != 4) continue;
            read(fields).ifPresent(p -> result.computeIfAbsent(fields[0], k -> new ArrayList<>()).add(p));
        }
        return result;
    }

    /** A row names the block the corpse is seen in. */
    private static Optional<Vec3> read(String[] fields) {
        try {
            return Optional.of(new Vec3(Integer.parseInt(fields[1]) + .5, Integer.parseInt(fields[2]) - 1,
                    Integer.parseInt(fields[3]) + .5));
        } catch (NumberFormatException broken) {
            return Optional.empty();
        }
    }

    private int count() {
        return learned.values().stream().mapToInt(List::size).sum();
    }

    List<Vec3> of(String layout) {
        var all = new ArrayList<>(BUNDLED.getOrDefault(layout, List.of()));
        all.addAll(learned.getOrDefault(layout, List.of()));
        return all;
    }

    /** Remembers where a corpse lay when the layout has no place there yet. True when that was new. */
    boolean learn(String layout, Vec3 feet) {
        if (layout.isEmpty() || layout.contains(",") || layout.contains(";") || count() >= LEARNED_LIMIT) return false;
        if (of(layout).stream().anyMatch(p -> p.distanceTo(feet) <= SAME)) return false;
        learned.computeIfAbsent(layout, k -> new ArrayList<>())
                .add(new Vec3(Math.floor(feet.x()) + .5, Math.floor(feet.y()), Math.floor(feet.z()) + .5));
        return true;
    }

    String save() {
        var rows = new StringJoiner(";");
        learned.forEach((layout, places) -> places.forEach(p -> rows.add(layout + "," + (int) Math.floor(p.x()) + ","
                + (int) (p.y() + 1) + "," + (int) Math.floor(p.z()))));
        return rows.toString();
    }
}
