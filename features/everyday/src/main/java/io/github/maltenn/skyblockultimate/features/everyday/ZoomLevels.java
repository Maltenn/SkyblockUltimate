package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/** Oldest first. Keep full precision in memory and tenths on disk. */
final class ZoomLevels {
    private ZoomLevels() {}

    static Map<String, Double> parse(String text) {
        var levels = new LinkedHashMap<String, Double>();
        if (text == null) return levels;
        for (String entry : text.split(";")) {
            int separator = entry.indexOf('=');
            if (separator < 1) continue;
            try {
                put(levels, entry.substring(0, separator), Double.parseDouble(entry.substring(separator + 1)));
            } catch (NumberFormatException ignored) {
                // Recover the other islands independently.
            }
        }
        return levels;
    }

    static void put(Map<String, Double> levels, String island, double level) {
        String id = Islands.id(island);
        if (id.isEmpty() || !(level >= 2 && level <= 16)) return;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (c != '_' && (c < 'a' || c > 'z') && (c < '0' || c > '9')) return;
        }
        levels.remove(id);
        levels.put(id, level);
        if (levels.size() > 64) levels.remove(levels.keySet().iterator().next());
    }

    static String format(Map<String, Double> levels) {
        var bounded = new LinkedHashMap<String, Double>();
        levels.forEach((id, value) -> put(bounded, id, value));
        var text = new StringJoiner(";");
        bounded.forEach((id, value) -> {
            long tenths = Math.round(value * 10);
            text.add(id + "=" + tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10));
        });
        return text.toString();
    }

    static double level(Map<String, Double> levels, String islandId, double fallback) {
        return levels.getOrDefault(Islands.id(islandId), fallback);
    }
}
