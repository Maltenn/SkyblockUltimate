package io.github.maltenn.skyblockultimate.features.combat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.OptionalLong;

final class BestiaryTab {
    record TabFamily(String name, int tier, long kills, OptionalLong next, boolean exact, boolean complete) {
        String key() {
            return Family.key(name);
        }
    }

    private BestiaryTab() {}

    static List<TabFamily> read(List<String> lines) {
        var result = new LinkedHashMap<String, TabFamily>();
        var family = new LineMatcher(BestiaryPatterns.TAB);
        for (String line : lines) {
            var m = family.match(line.strip());
            if (m == null) continue;
            var tier = BestiaryNumber.tier(m.group("tier"));
            String name = m.group("name").strip();
            String key = Family.key(name);
            if (tier.isEmpty() || key.isEmpty()) continue;
            try {
                boolean max = m.group("max") != null;
                var kills = max ? null : BestiaryNumber.amount(m.group("kills"));
                var next = max ? null : BestiaryNumber.amount(m.group("next"));
                result.put(key, new TabFamily(name, tier.getAsInt(), max ? -1 : kills.value(),
                        max ? OptionalLong.empty() : OptionalLong.of(next.value()),
                        max || kills.exact() && next.exact(), max));
            } catch (ArithmeticException | NumberFormatException ignored) {
                // Ignore only this line.
            }
        }
        return List.copyOf(result.values());
    }
}
