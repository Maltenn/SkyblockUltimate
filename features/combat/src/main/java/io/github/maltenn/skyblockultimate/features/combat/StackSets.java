package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

final class StackSets {
    record SetInfo(String name, String symbol, int max, double decaySeconds, int worn, boolean fromLore) {}

    private static final Map<String, String> NAMES = Map.of(
            "ᝐ", "Dominus", "⁑", "Hydra Strike", "Ѫ", "Arcane Vision",
            // Wiki only for Fervor and Hollow. Confirm names and glyphs in armor_stacks.
            "҉", "Fervor", "⚶", "Hollow");

    private StackSets() {}

    static SetInfo fallback(String symbol) {
        return new SetInfo(NAMES.getOrDefault(symbol, "Unknown"), symbol, 10, 4, 0, false);
    }

    static Optional<SetInfo> fromLore(List<List<String>> armorLore, String symbol) {
        SetInfo best = null;
        for (var piece : armorLore) {
            String name = null;
            String bonus = null;
            int worn = 0;
            int max = 0;
            double seconds = 0;
            for (String line : piece) {
                var header = StackPatterns.BONUS.compiled().matcher(line);
                var stack = StackPatterns.SYMBOL.compiled().matcher(line);
                var first = StackPatterns.SYMBOL_FIRST.compiled().matcher(line);
                var limit = StackPatterns.MAX.compiled().matcher(line);
                var decay = StackPatterns.DECAY.compiled().matcher(line);
                // Current lore puts "ᝐ Dominus." and the decay on one wrapped line, so decay is read on its own.
                if (decay.matches()) seconds = Double.parseDouble(decay.group("seconds"));
                if (header.matches()) {
                    bonus = header.group("name");
                    worn = Integer.parseInt(header.group("worn"));
                } else if (stack.matches()) {
                    if (!symbol.equals(stack.group("symbol"))) break;
                    name = stack.group("name");
                } else if (first.matches()) {
                    if (!symbol.equals(first.group("symbol"))) break;
                    name = first.group("name");
                } else if (limit.matches()) {
                    max = Integer.parseInt(limit.group("max"));
                }
            }
            if (name == null) continue;
            if (!name.equals(bonus)) worn = 0;
            if (max > 0 && seconds > 0) return Optional.of(new SetInfo(name, symbol, max, seconds, worn, true));
            SetInfo defaults = fallback(symbol);
            best = new SetInfo(name, symbol, max > 0 ? max : defaults.max(),
                    seconds > 0 ? seconds : defaults.decaySeconds(), worn, false);
        }
        return Optional.ofNullable(best);
    }
}
