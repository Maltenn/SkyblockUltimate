package io.github.maltenn.skyblockultimate.features.world;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

record TreasureHints(Map<String, Hint> hints) {
    record Hint(String text, String place, Optional<SoulCatalog.Pos> position) {}

    private static final Set<String> SOURCES = Set.of("WIKI", "RECORDED", "SKYBLOCKER");
    static final TreasureHints BUNDLED = load();

    private static TreasureHints load() {
        try (var input = TreasureHints.class.getResourceAsStream("/data/world/treasure_hunter.csv")) {
            if (input == null) throw new IOException("Missing resource");
            return csv(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException failure) {
            return broken(failure);
        }
    }

    private static TreasureHints broken(Exception failure) {
        System.getLogger(TreasureHints.class.getName()).log(System.Logger.Level.WARNING,
                "Cannot load treasure_hunter.csv", failure);
        return new TreasureHints(Map.of());
    }

    Optional<Hint> find(String text) {
        return Optional.ofNullable(hints.get(normalize(text)));
    }

    private static String normalize(String text) {
        String key = text.strip();
        while (key.contains("  ")) key = key.replace("  ", " ");
        return key;
    }

    // Only the first field is quoted. The free-form final note can itself contain commas.
    static TreasureHints csv(String data) {
        try {
            var rows = data.lines().map(String::strip).filter(s -> !s.isEmpty() && !s.startsWith("#")).iterator();
            if (!rows.hasNext() || !rows.next().equals("hint,place,x,y,z,source,note"))
                throw new IllegalArgumentException("Missing header");
            var result = new HashMap<String, Hint>();
            while (rows.hasNext()) {
                String row = rows.next();
                int end = row.indexOf('"', 1);
                if (!row.startsWith("\"") || end < 2 || !row.startsWith(",", end + 1))
                    throw new IllegalArgumentException("Expected quoted hint");
                String text = normalize(row.substring(1, end));
                String[] fields = row.substring(end + 2).split(",", 6);
                if (fields.length != 6 || text.isBlank() || fields[0].isBlank() || result.containsKey(text))
                    throw new IllegalArgumentException("Invalid or duplicate hint: " + text);
                Optional<SoulCatalog.Pos> position = Optional.empty();
                if (!fields[4].isEmpty() || !fields[1].isEmpty() || !fields[2].isEmpty() || !fields[3].isEmpty()) {
                    if (!SOURCES.contains(fields[4]))
                        throw new IllegalArgumentException("Missing provenance: " + text);
                    position = Optional.of(new SoulCatalog.Pos(Integer.parseInt(fields[1]),
                            Integer.parseInt(fields[2]), Integer.parseInt(fields[3])));
                }
                result.put(text, new Hint(text, fields[0].strip(), position));
            }
            if (result.size() != 23) throw new IllegalArgumentException("Expected 23 hints");
            return new TreasureHints(Map.copyOf(result));
        } catch (IllegalArgumentException failure) {
            return broken(failure);
        }
    }
}
