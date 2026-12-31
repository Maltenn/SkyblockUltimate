package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Where to mine, chop, farm or fish what no table of drops names: {@code data/items/gather.tsv} says the source of each row. */
final class GatherPlaces {
    /**
     * @param how what to do there
     * @param where shown to the player
     * @param island our id, empty for anywhere
     * @param place what {@code /sbu area} finds, empty when the whole island is meant
     * @param rate the counter that holds the player's own rate, empty when nothing counts it
     */
    record Place(String how, String where, String island, String place, String rate) {}

    private static final Map<String, List<Place>> PLACES = new HashMap<>();

    static {
        try (var in = GatherPlaces.class.getResourceAsStream("/data/items/gather.tsv");
             var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t", -1);
                if (f.length != 7 || f[6].isBlank()) throw new IOException("Row of " + f[0]);
                PLACES.computeIfAbsent(f[0], key -> new ArrayList<>(1)).add(new Place(f[1], f[2], f[3], f[4], f[5]));
            }
        } catch (IOException broken) {
            throw new IllegalStateException("gather.tsv", broken);
        }
    }

    private GatherPlaces() {}

    static List<Place> of(String item) { return PLACES.getOrDefault(item, List.of()); }
    static Map<String, List<Place>> all() { return PLACES; }
}
