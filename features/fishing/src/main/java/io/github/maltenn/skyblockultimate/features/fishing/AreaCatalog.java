package io.github.maltenn.skyblockultimate.features.fishing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Stable counter keys are independent of display names and drop wording. */
final class AreaCatalog {
    record Area(String key, String name, List<String> islands, String liquid, boolean hotspot,
                List<String> rares, List<String> seasonal) {
        List<String> tracked() {
            return Stream.concat(rares.stream(), seasonal.stream()).toList();
        }

        List<Drop> drops() {
            return DROPS.getOrDefault(key, List.of());
        }
    }

    record Drop(String key, String area, String item, String source, double chance) {
        boolean eligible(String species) {
            return source.equals("*") || source.equals(species);
        }
    }

    private static final String KEY = "[a-z][a-z0-9]*(_[a-z0-9]+)*";
    private static final Map<String, Area> INDEX = load("fishing_areas", "key,name,islands,liquid,hotspot,rares,seasonal",
            AreaCatalog::area);
    static final List<Area> ALL = List.copyOf(INDEX.values());
    private static final Map<String, List<Drop>> DROPS = dropsByArea();

    private static Map<String, List<Drop>> dropsByArea() {
        var items = new HashSet<String>();
        var drops = load("fishing_drops", "key,area,item,source,chance", AreaCatalog::drop);
        for (Drop drop : drops.values()) {
            if (!items.add(drop.area() + "." + drop.item().toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("Duplicate item in fishing_drops.csv: " + drop.item());
            }
        }
        return drops.values().stream().collect(Collectors.groupingBy(Drop::area, Collectors.toUnmodifiableList()));
    }

    private AreaCatalog() {}

    static Area byKey(String key) {
        return INDEX.get(key);
    }

    private static List<String> keys(String field) {
        return field.isEmpty() ? List.of() : List.of(field.split("\\|", -1));
    }

    private static Area area(String[] f) {
        var area = new Area(f[0], f[1], keys(f[2]), f[3], Boolean.parseBoolean(f[4]), keys(f[5]), keys(f[6]));
        var species = area.tracked();
        if (area.islands().isEmpty() || area.islands().stream().anyMatch(s -> !s.matches(KEY))
                || new HashSet<>(area.islands()).size() != area.islands().size()
                || !f[3].matches("water|lava|any") || !f[4].matches("true|false")
                || new HashSet<>(species).size() != species.size()
                || species.stream().anyMatch(s -> SeaCreatureCatalog.byKey(s).isEmpty())) {
            throw new IllegalStateException("Invalid fishing area " + String.join(",", f));
        }
        return area;
    }

    private static Drop drop(String[] f) {
        Area area = byKey(f[1]);
        if (area == null || f[2].isBlank() || !(f[3].equals("*") || area.tracked().contains(f[3]))
                || !f[4].matches("(?:[0-9]+(?:\\.[0-9]+)?)?") || !f[4].isEmpty() && Double.parseDouble(f[4]) > 100) {
            throw new IllegalStateException("Invalid fishing drop " + String.join(",", f));
        }
        return new Drop(f[0], f[1], f[2], f[3], f[4].isEmpty() ? -1 : Double.parseDouble(f[4]));
    }

    private static <T> Map<String, T> load(String file, String header, Function<String[], T> parse) {
        String path = "/data/fishing/" + file + ".csv";
        var input = AreaCatalog.class.getResourceAsStream(path);
        if (input == null) throw new IllegalStateException("Missing " + path);
        Map<String, T> index = new LinkedHashMap<>();
        int columns = header.split(",").length;
        try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            if (!header.equals(reader.readLine())) throw new IllegalStateException("Bad header in " + path);
            for (String line; (line = reader.readLine()) != null;) {
                String[] fields = line.split(",", -1);
                if (fields.length != columns || !fields[0].matches(KEY) || fields[1].isBlank()
                        || index.containsKey(fields[0])) {
                    throw new IllegalStateException("Bad or duplicate row in " + path + ": " + line);
                }
                index.put(fields[0], parse.apply(fields));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + path, e);
        }
        if (index.isEmpty()) throw new IllegalStateException("Empty " + path);
        return index;
    }
}
