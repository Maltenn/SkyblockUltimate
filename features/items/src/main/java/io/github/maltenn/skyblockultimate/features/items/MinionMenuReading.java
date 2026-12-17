package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

record MinionMenuReading(String name, int tier, Stats current, Stats next, Optional<Need> need) {
    record Need(String item, long amount) {}
    record Stats(OptionalDouble time, OptionalLong storage) {
        static final Stats EMPTY = new Stats(OptionalDouble.empty(), OptionalLong.empty());

        Stats plus(Stats other) {
            return new Stats(time.isPresent() ? time : other.time, storage.isPresent() ? storage : other.storage);
        }
    }

    boolean ready() {
        return tier < 11 && need.isEmpty() && !next.equals(Stats.EMPTY);
    }

    boolean hasData() {
        return need.isPresent() || !current.equals(Stats.EMPTY) || !next.equals(Stats.EMPTY);
    }

    static Optional<MinionMenuReading> read(Menu menu) {
        if (!menu.type().equals("minion") || menu.titleDetail().isEmpty()) return Optional.empty();
        String name = menu.titleDetail().get();
        int tier = MinionPatterns.tier(menu.title().substring(menu.title().lastIndexOf(' ') + 1));
        if (tier == 0 || name.isBlank()) return Optional.empty();
        Stats current = Stats.EMPTY;
        Stats next = Stats.EMPTY;
        Optional<Need> need = Optional.empty();
        for (var slot : menu.items()) {
            var requirement = requirement(slot.lore());
            if (requirement.isPresent()) need = requirement;
            var time = OptionalDouble.empty();
            var storage = OptionalLong.empty();
            for (String line : slot.lore()) {
                var action = MinionPatterns.ACTION_TIME.compiled().matcher(line);
                var capacity = MinionPatterns.MAX_STORAGE.compiled().matcher(line);
                if (action.matches()) {
                    double seconds = Double.parseDouble(action.group("seconds"));
                    if (seconds > 0 && Double.isFinite(seconds)) time = OptionalDouble.of(seconds);
                }
                if (capacity.matches()) {
                    long amount = MinionPatterns.number(capacity.group("storage"));
                    if (amount > 0) storage = OptionalLong.of(amount);
                }
            }
            var stats = new Stats(time, storage);
            String label = slot.name().toLowerCase(Locale.ROOT);
            if (requirement.isPresent() || label.contains("upgrade") || label.startsWith("next")
                    || label.contains("quick craft")
                    || slot.name().endsWith(" " + Format.roman(tier + 1))) {
                next = next.plus(stats);
            } else {
                current = current.plus(stats);
            }
        }
        return Optional.of(new MinionMenuReading(name, tier, current, next, need));
    }

    private static Optional<Need> requirement(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (!line.startsWith("You ")) continue;
            for (int j = i; j < Math.min(lines.size(), i + 3); j++) {
                if (j > i) line += " " + lines.get(j).strip();
                var match = MinionPatterns.NEED_MORE.compiled().matcher(line);
                if (match.matches()) {
                    long amount = MinionPatterns.number(match.group("amount"));
                    if (amount <= 0) break;
                    // A wrap can fall inside the material name, even immediately after "of".
                    if (!line.endsWith(".") && !line.endsWith("!") && j + 1 < lines.size()) {
                        String tail = lines.get(j + 1);
                        if (!tail.equals(tail.stripLeading()) && !tail.contains(":") && !tail.isBlank()
                                && (tail.endsWith(".") || tail.endsWith("!") || match.group("item").equals("of"))) {
                            continue;
                        }
                    }
                    if (!match.group("item").equals("of")) return Optional.of(new Need(match.group("item"), amount));
                    break;
                }
            }
        }
        return Optional.empty();
    }
}
