package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

final class StackingProgress {
    private StackingProgress() {}

    private record Counter(String id, String field, String unit) {}

    // Source: Skyblocker StackingEnchantProgressTooltip.java (fields, units), SkyHanni SkyBlockItemModifierUtils.kt (farmed_cultivating)
    private static final List<Counter> COUNTERS = List.of(
            new Counter("expertise", "expertise_kills", "kills"),
            new Counter("compact", "compact_blocks", "blocks"),
            new Counter("cultivating", "farmed_cultivating", "crops"),
            new Counter("champion", "champion_combat_xp", "Combat XP"),
            new Counter("hecatomb", "hecatomb_s_runs", "S runs"),
            new Counter("absorb", "absorb_logs_chopped", "logs"),
            new Counter("toxophilite", "toxophilite_combat_xp", "Combat XP"));

    record Reading(String enchant, int level, long count, boolean approximate, String unit,
                   OptionalInt nextLevel, OptionalLong nextTarget, long maxTarget) {
        OptionalLong left() {
            return nextTarget.isEmpty() ? OptionalLong.empty() : OptionalLong.of(nextTarget.getAsLong() - count);
        }
    }

    static Optional<Reading> read(SkyblockItem item) {
        if (item.enchantments().isEmpty()) return Optional.empty();
        for (Counter counter : COUNTERS) {
            int level = item.enchantments().getOrDefault(counter.id(), 0);
            if (level < 1) continue;
            var exact = item.number(counter.field());
            if (exact.isPresent()) return Optional.of(reading(counter, level, exact.get().longValue(), false));
            // EnchantBlock expects a blank terminator, even for a standalone enchant line.
            var lore = new java.util.ArrayList<>(item.lore());
            lore.add("");
            return EnchantBlock.find(lore, item.enchantments())
                    .flatMap(block -> block.entries().stream()
                            .filter(e -> e.id().equals(counter.id()) && !e.count().isEmpty())
                            .findFirst().flatMap(e -> fallback(counter, level, e.count())));
        }
        return Optional.empty();
    }

    private static Optional<Reading> fallback(Counter counter, int level, String count) {
        String number = count.replace(",", "");
        long scale = switch (Character.toUpperCase(number.charAt(number.length() - 1))) {
            case 'K' -> 1000;
            case 'M' -> 1000000;
            case 'B' -> 1000000000;
            default -> 1;
        };
        if (scale > 1) number = number.substring(0, number.length() - 1);
        try {
            return Optional.of(reading(counter, level, Math.round(Double.parseDouble(number) * scale), scale > 1));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    private static Reading reading(Counter counter, int level, long count, boolean approximate) {
        var ladder = EnchantTable.MILESTONES.get(counter.id());
        // Match EnchantLayout: skip satisfied thresholds but advance the displayed numeral by one.
        int index = level - 1;
        while (index < ladder.size() && ladder.get(index) <= count) index++;
        boolean done = index >= ladder.size();
        return new Reading(counter.id(), level, count, approximate, counter.unit(),
                done ? OptionalInt.empty() : OptionalInt.of(level + 1),
                done ? OptionalLong.empty() : OptionalLong.of(ladder.get(index)), ladder.getLast());
    }

    static String duration(long seconds) {
        if (seconds > 30 * 86400) return ">30d";
        if (seconds >= 86400) return seconds / 86400 + "d" + remainder(seconds / 3600 % 24, "h");
        if (seconds >= 3600) return seconds / 3600 + "h" + remainder(seconds / 60 % 60, "m");
        return seconds < 60 ? "<1m" : seconds / 60 + "m";
    }

    private static String remainder(long amount, String unit) {
        return amount == 0 ? "" : " " + amount + unit;
    }
}
