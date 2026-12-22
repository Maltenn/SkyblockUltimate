package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import java.util.*;

final class WardrobeStats {
    private static final List<String> MAIN = List.of("Health", "Defense", "Strength", "Crit Damage", "Intelligence");

    private WardrobeStats() {}

    static Map<String, Double> parse(List<String> lore) {
        Map<String, Double> result = new TreeMap<>();
        for (String line : lore) {
            var match = StatPatterns.STAT.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            String raw = match.group("value");
            String unit = raw.endsWith("%") || raw.endsWith("s") ? raw.substring(raw.length() - 1) : "";
            double value = Double.parseDouble(raw.substring(0, raw.length() - unit.length()).replace(",", ""));
            if (Double.isFinite(value)) result.merge(match.group("name") + (unit.equals("s") ? " s" : unit), value, Double::sum);
        }
        return Map.copyOf(result);
    }

    static Map<String, Double> sum(List<WardrobeBook.Piece> pieces) {
        Map<String, Double> result = new TreeMap<>();
        for (var piece : pieces) piece.stats().forEach((key, value) -> result.merge(key, value, Double::sum));
        return result;
    }

    static double delta(String key, Map<String, Double> stats, Map<String, Double> base) {
        return stats.getOrDefault(key, 0d) - base.getOrDefault(key, 0d);
    }

    static List<String> keys(Map<String, Double> stats, Map<String, Double> base, boolean all) {
        var rest = new TreeSet<>(stats.keySet());
        rest.addAll(base.keySet());
        List<String> keys = new ArrayList<>();
        for (String name : MAIN) {
            if (rest.remove(name)) keys.add(name);
            if (rest.remove(name + "%")) keys.add(name + "%");
        }
        rest.stream().sorted(Comparator.comparingDouble((String key) ->
                Math.max(Math.abs(stats.getOrDefault(key, 0d)), Math.abs(base.getOrDefault(key, 0d)))).reversed())
                .limit(all ? rest.size() : 2).forEach(keys::add);
        return keys;
    }
}
