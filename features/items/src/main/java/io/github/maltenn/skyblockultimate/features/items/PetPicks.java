package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

record PetPicks(List<Pick> picks, int skipped) {
    record Pick(String type, Rarity tier, double multiplier) {}

    static PetPicks load() {
        try (var input = PetPicks.class.getResourceAsStream("/skyblockultimate/pet-leveling.txt")) {
            if (input != null) return parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The page and tooltips work independently of the optional suggestions.
        }
        return new PetPicks(List.of(), 1);
    }

    static PetPicks parse(String text) {
        var picks = new ArrayList<Pick>();
        int skipped = 0;
        for (String line : text.lines().toList()) {
            String entry = line.split("#", 2)[0].strip();
            if (entry.isEmpty()) continue;
            String[] parts = entry.split("\\s+");
            try {
                if (parts.length < 2 || parts.length > 3 || !parts[0].matches("[A-Z]+(?:_[A-Z]+)*")) {
                    skipped++;
                    continue;
                }
                double factor = parts.length == 3 ? Double.parseDouble(parts[2]) : 1;
                if (factor > 0 && Double.isFinite(factor)) {
                    picks.add(new Pick(parts[0], Rarity.valueOf(parts[1]), factor));
                } else skipped++;
            } catch (IllegalArgumentException ignored) {
                skipped++;
            }
        }
        return new PetPicks(List.copyOf(picks), skipped);
    }
}
