package io.github.maltenn.skyblockultimate.features.garden;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlotCounts {
    record Count(String plot, int pests, boolean exact) {}
    record Reading(int pests, long at) {}

    private PlotCounts() {}

    static Set<String> parse(String raw) {
        Set<String> names = new LinkedHashSet<>();
        for (String name : raw.split(",")) if (!name.isBlank()) names.add(name.strip());
        return names;
    }

    static List<Count> resolve(Set<String> plots, int alive, String current, int sidebar,
            Map<String, Integer> visible, Set<String> covered, Map<String, Reading> menu, long now) {
        if (plots.isEmpty() || alive <= 0) return List.of();
        // Reserve one per infested plot. Spend the remaining budget in order of reliability.
        Map<String, Count> counts = new LinkedHashMap<>();
        for (String plot : plots) {
            if (counts.size() == alive) break; // Inconsistent tab update.
            counts.put(plot, new Count(plot, 1, false));
        }
        int spare = alive - counts.size();
        boolean conflict = false;
        for (int source = 0; source < 4; source++) {
            for (Count count : counts.values()) {
                if (count.exact) continue;
                String plot = count.plot;
                Reading reading = menu.get(plot);
                int seen = visible.getOrDefault(plot, 0);
                int requested = switch (source) {
                    case 0 -> plot.equals(current) ? sidebar : 0;
                    case 1 -> covered.contains(plot) ? seen : 0;
                    case 2 -> reading != null && now - reading.at < 60_000 ? reading.pests : 0;
                    default -> seen;
                };
                if (requested <= 0) continue;
                int extra = Math.min(spare, requested - 1);
                if (extra + 1 < requested) conflict = true;
                spare -= extra;
                counts.put(plot, new Count(plot, 1 + extra, source < 3 && extra + 1 == requested));
            }
        }
        List<Count> unknown = counts.values().stream().filter(c -> !c.exact).toList();
        if (unknown.size() == 1 && !conflict) {
            Count last = unknown.getFirst();
            counts.put(last.plot, new Count(last.plot, last.pests + spare, true));
        }
        return List.copyOf(counts.values());
    }
}
