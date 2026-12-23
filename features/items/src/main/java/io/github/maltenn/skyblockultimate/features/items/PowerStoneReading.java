package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStonePatterns.*;
import static io.github.maltenn.skyblockultimate.features.items.TuningReading.find;
import static io.github.maltenn.skyblockultimate.features.items.TuningReading.matches;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;

final class PowerStoneReading {
    private static final TitleMatch GUIDE_TITLE = new TitleMatch(SlotLabelPatterns.GUIDE);

    private PowerStoneReading() {}

    record Stat(String key, String name, String icon, double amount) {}
    record Power(String name, Optional<String> tier, Map<String, Stat> stats, Map<String, Stat> unique,
                 boolean selectable, boolean locked, int slot) {
        boolean hasStats() {
            return !stats.isEmpty() || !unique.isEmpty();
        }

        boolean lockedFor(Power selected) {
            return locked && this != selected;
        }
    }
    record GuideEntry(String power, Optional<String> stone, boolean learned, Optional<String> combat, int slot) {}
    record Reading(List<Power> powers, OptionalLong readMp, List<GuideEntry> entries, boolean guide) {}

    static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    static Optional<Reading> read(Menu menu) {
        boolean guide = false;
        if (GUIDE_TITLE.test(menu.title().strip())) {
            var title = SlotLabelPatterns.GUIDE.compiled().matcher(menu.title().strip());
            guide = title.matches() && title.group("stones") != null;
        }
        if (!guide && !menu.type().equals("thaumaturgy")) return Optional.empty();
        var entries = new ArrayList<GuideEntry>();
        var powers = new ArrayList<Power>();
        var mp = OptionalLong.empty();
        for (var item : menu.items()) {
            if (item.name().isBlank()) continue;
            if (guide) {
                find(item, SlotLabelPatterns.STONE_LEARNED).ifPresent(line -> entries.add(new GuideEntry(
                        item.name().strip(), stone(item.lore()), line.group("yes") != null,
                        find(item, COMBAT_REQUIRED).map(m -> m.group("level")), item.slot())));
            } else {
                if (mp.isEmpty()) {
                    var line = find(item, READ_MP);
                    if (line.isPresent()) {
                        try {
                            mp = OptionalLong.of(Long.parseLong(line.get().group("mp").replace(",", "")));
                        } catch (NumberFormatException ignored) {
                            // Use the published MP if the number overflowed.
                        }
                    }
                }
                power(item).ifPresent(powers::add);
            }
        }
        return Optional.of(new Reading(powers, mp, entries, guide));
    }

    private static Optional<String> stone(List<String> lore) {
        boolean next = false;
        for (String raw : lore) {
            String line = raw.strip();
            if (line.isEmpty()) continue;
            if (next) {
                if (matches(COMBAT_REQUIRED, line) || matches(SlotLabelPatterns.STONE_LEARNED, line))
                    return Optional.empty();
                if (line.startsWith("9x") || line.startsWith("x9")) line = line.substring(2).strip();
                return line.isEmpty() ? Optional.empty() : Optional.of(line);
            }
            next = matches(STONE_HEADER, line);
        }
        return Optional.empty();
    }

    private static Optional<Power> power(MenuItem item) {
        var tier = find(item, TIER).map(m -> m.group("tier"));
        boolean selectable = find(item, SELECT_HINT).isPresent();
        Map<String, Stat> stats = new TreeMap<>();
        Map<String, Stat> unique = new TreeMap<>();
        Map<String, Stat> block = null;
        for (String raw : item.lore()) {
            String line = raw.strip();
            if (matches(STATS_HEADER, line)) block = stats;
            else if (matches(UNIQUE_HEADER, line)) block = unique;
            else if (block != null) {
                var match = STAT_LINE.compiled().matcher(line);
                if (!match.matches()) {
                    block = null;
                    continue;
                }
                String name = match.group("name").strip();
                String key = TuningReading.key(name);
                double amount = Double.parseDouble(match.group("amount").replace(",", ""));
                if (Double.isFinite(amount)) block.put(key, new Stat(key, name,
                        Objects.requireNonNullElse(match.group("icon"), ""), amount));
            }
        }
        // A tier distinguishes a locked power from navigation buttons. The card resolves selection from accessory.power.
        boolean locked = !selectable && stats.isEmpty() && unique.isEmpty();
        if (locked && tier.isEmpty()) return Optional.empty();
        return Optional.of(new Power(item.name().strip(), tier, stats, unique, selectable, locked, item.slot()));
    }
}
