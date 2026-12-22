package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuScale;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/** Small, ordered settings table. Invalid entries do not discard their neighbours. */
public final class MenuScaleTable {
    private MenuScaleTable() {}

    public static Map<String, Double> parse(String text) {
        var result = new LinkedHashMap<String, Double>();
        for (String entry : text.split(";")) {
            int equals = entry.indexOf('=');
            if (equals <= 0) continue;
            try {
                put(result, entry.substring(0, equals), Double.parseDouble(entry.substring(equals + 1)));
            } catch (NumberFormatException ignored) {
                // A partially edited number.
            }
        }
        return result;
    }

    private static void put(Map<String, Double> map, String key, double value) {
        String id = key.strip().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_]+") || !(value >= 0.5 && value <= 2)) return;
        if (map.size() < 64 || map.containsKey(id)) map.put(id, MenuScale.Config.factor(value));
    }

    public static String format(Map<String, Double> map) {
        var clean = new LinkedHashMap<String, Double>();
        map.forEach((key, value) -> put(clean, key, value));
        var entries = new StringJoiner(";");
        clean.forEach((key, value) -> entries.add(key + "=" + size(value)));
        return entries.toString();
    }

    static String size(double f) { return String.format(Locale.ROOT, "%.2f", f); }

    public static Map<String, Double> with(Map<String, Double> map, String key, double value) {
        var copy = new LinkedHashMap<>(map);
        put(copy, key, value);
        return copy;
    }

    public static Map<String, Double> without(Map<String, Double> map, String key) {
        var copy = new LinkedHashMap<>(map);
        copy.remove(key.strip().toLowerCase(Locale.ROOT));
        return copy;
    }
}
