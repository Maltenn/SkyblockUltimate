package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradePatterns.*;

record ComposterUpgradeSheet(Map<Upgrade, Entry> entries) {
    enum Upgrade {
        SPEED("Composter Speed"), MULTI("Multi Drop"), FUEL("Fuel Cap"),
        MATTER("Organic Matter Cap"), REDUCTION("Cost Reduction");

        final String title;
        Upgrade(String title) { this.title = title; }
    }

    record Part(String name, long amount) {}
    record Cost(long brass, List<Part> parts) {
        Cost { parts = List.copyOf(parts); }
    }
    record Entry(int slot, List<String> lore, int level, Optional<Cost> cost, boolean ready) {
        boolean maxed() { return level == 25; }
    }

    ComposterUpgradeSheet { entries = Map.copyOf(entries); }

    static ComposterUpgradeSheet read(Menu menu) {
        var entries = new EnumMap<Upgrade, Entry>(Upgrade.class);
        for (var item : menu.items()) {
            var match = ComposterLevels.UPGRADE.compiled().matcher(item.name().strip());
            if (!match.matches()) continue;
            int level = ComposterLevels.roman(match.group("tier"));
            if (level < 0) continue;
            for (var upgrade : Upgrade.values()) {
                if (!upgrade.title.equals(match.group("name"))) continue;
                boolean ready = level < 25 && item.lore().stream()
                        .anyMatch(line -> READY.compiled().matcher(line.strip()).matches());
                entries.put(upgrade, new Entry(item.slot(), item.lore(), level,
                        level == 25 ? Optional.empty() : cost(item.lore()), ready));
            }
        }
        return new ComposterUpgradeSheet(entries);
    }

    private static long amount(String text) {
        long n = Long.parseLong(text.replace(",", ""));
        if (n <= 0) throw new NumberFormatException();
        return n;
    }

    private static Optional<Cost> cost(List<String> lore) {
        boolean reading = false;
        long brass = 0;
        var parts = new ArrayList<Part>();
        try {
            for (String raw : lore) {
                String line = raw.strip();
                if (!reading) {
                    reading = COST.compiled().matcher(line).matches();
                    continue;
                }
                if (line.isEmpty()) break;
                var currency = CURRENCY.compiled().matcher(line);
                if (currency.matches()) {
                    if (brass != 0) return Optional.empty();
                    brass = amount(currency.group("amount"));
                    continue;
                }
                var item = ITEM.compiled().matcher(line);
                if (!item.matches()) return Optional.empty();
                String count = item.group("before") == null ? item.group("after") : item.group("before");
                parts.add(new Part(item.group("item"), count == null ? 1 : amount(count)));
            }
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
        return brass == 0 && parts.isEmpty() ? Optional.empty() : Optional.of(new Cost(brass, parts));
    }

    ComposterUpgradeSheet merge(ComposterUpgradeSheet saved) {
        var merged = new EnumMap<Upgrade, Entry>(Upgrade.class);
        merged.putAll(saved.entries);
        merged.putAll(entries);
        return new ComposterUpgradeSheet(merged);
    }

    boolean complete() { return entries.size() == Upgrade.values().length; }

    ComposterMath math() { return math(null); }

    ComposterMath math(Upgrade next) {
        var levels = new int[Upgrade.values().length];
        entries.forEach((key, entry) -> levels[key.ordinal()] =
                entry.level + (key == next && !entry.maxed() ? 1 : 0));
        return new ComposterMath(levels[0], levels[1], levels[2], levels[3], levels[4]);
    }
}
