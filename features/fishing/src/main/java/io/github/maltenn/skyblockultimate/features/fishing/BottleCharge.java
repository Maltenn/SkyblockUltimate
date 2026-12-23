package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

final class BottleCharge {
    private BottleCharge() {}

    // Ids from SkyHanni ChargeBottleNotification.kt (OBSERVED).
    static final String THUNDER_EMPTY = "THUNDER_IN_A_BOTTLE_EMPTY";
    static final String STORM_EMPTY = "STORM_IN_A_BOTTLE_EMPTY";
    static final String HURRICANE_EMPTY = "HURRICANE_IN_A_BOTTLE_EMPTY";
    static final String THUNDER = "THUNDER_IN_A_BOTTLE";
    static final String STORM = "STORM_IN_A_BOTTLE";
    static final String HURRICANE = "HURRICANE_IN_A_BOTTLE";

    record Reading(BottleKind kind, boolean full, OptionalLong current, OptionalLong max, OptionalDouble percent) {}
    record Counts(int empty, int full, OptionalDouble bestPercent) {}

    static Optional<BottleKind> kind(String itemId) {
        return switch (itemId) {
            case THUNDER, THUNDER_EMPTY -> Optional.of(BottleKind.THUNDER);
            case STORM, STORM_EMPTY -> Optional.of(BottleKind.STORM);
            case HURRICANE, HURRICANE_EMPTY -> Optional.of(BottleKind.HURRICANE);
            default -> Optional.empty();
        };
    }

    static boolean full(String itemId) {
        return THUNDER.equals(itemId) || STORM.equals(itemId) || HURRICANE.equals(itemId);
    }

    static Optional<Reading> read(SkyblockItem item) {
        var kind = kind(item.id());
        if (kind.isEmpty()) return Optional.empty();
        if (full(item.id())) {
            return Optional.of(new Reading(kind.get(), true, OptionalLong.empty(), OptionalLong.empty(),
                    OptionalDouble.of(100)));
        }
        for (String line : item.lore()) {
            var match = BottlePatterns.CHARGE.compiled().matcher(line);
            if (!match.matches()) continue;
            try {
                long current = number(match.group("current"));
                var max = match.group("max") == null ? OptionalLong.empty() : OptionalLong.of(number(match.group("max")));
                var percent = OptionalDouble.empty();
                if (match.group("percent") != null) {
                    percent = OptionalDouble.of(Math.clamp(Double.parseDouble(match.group("percent")), 0, 100));
                } else if (max.orElse(0) > 0) {
                    percent = OptionalDouble.of(Math.clamp(100.0 * current / max.getAsLong(), 0, 100));
                }
                return Optional.of(new Reading(kind.get(), false, OptionalLong.of(current), max, percent));
            } catch (NumberFormatException | ArithmeticException ignored) {
                // Broken decimal or out-of-range count. Try another line.
            }
        }
        // Custom-data key and full charges from Feesh ThunderBottleProgress.kt (OBSERVED).
        var count = item.number("thunder_charge").filter(n -> n.doubleValue() >= 0)
                .map(n -> OptionalLong.of(n.longValue())).orElse(OptionalLong.empty());
        if (count.isEmpty()) {
            return Optional.of(new Reading(kind.get(), false, count, OptionalLong.empty(), OptionalDouble.empty()));
        }
        long max = kind.get().maxCharge();
        return Optional.of(new Reading(kind.get(), false, count, OptionalLong.of(max),
                OptionalDouble.of(Math.clamp(100.0 * count.getAsLong() / max, 0, 100))));
    }

    private static long number(String text) {
        int scale = switch (text.charAt(text.length() - 1)) {
            case 'k', 'K' -> 3;
            case 'm', 'M' -> 6;
            default -> 0;
        };
        String digits = scale == 0 ? text : text.substring(0, text.length() - 1);
        return new BigDecimal(digits.replace(",", "")).movePointRight(scale).longValueExact();
    }

    static String label(Reading reading) {
        if (reading.full()) return "MAX";
        if (reading.percent().isPresent()) {
            double percent = reading.percent().getAsDouble();
            int tenths = (int) (percent * 10);
            return tenths < 100 ? tenths / 10 + "." + tenths % 10 + "%" : tenths / 10 + "%";
        }
        if (reading.current().isEmpty()) return "";
        long count = reading.current().getAsLong();
        if (count < 1000) return Long.toString(count);
        boolean millions = count >= 1_000_000;
        return BigDecimal.valueOf(count, millions ? 6 : 3).setScale(1, RoundingMode.DOWN)
                .stripTrailingZeros().toPlainString() + (millions ? "M" : "k");
    }

    static Map<BottleKind, Counts> count(Map<Integer, SkyblockItem> slots) {
        Map<BottleKind, Counts> counts = Map.of();
        for (int slot = 0; slot < 36; slot++) {
            var item = slots.get(slot);
            var reading = item == null ? Optional.<Reading>empty() : read(item);
            if (reading.isEmpty()) continue;
            if (counts.isEmpty()) counts = new EnumMap<>(BottleKind.class);
            Reading bottle = reading.get();
            Counts old = counts.getOrDefault(bottle.kind(), new Counts(0, 0, OptionalDouble.empty()));
            var best = old.bestPercent();
            if (!bottle.full() && bottle.percent().orElse(-1) > best.orElse(-1)) best = bottle.percent();
            counts.put(bottle.kind(), new Counts(old.empty() + (bottle.full() ? 0 : item.count()),
                    old.full() + (bottle.full() ? item.count() : 0), best));
        }
        return counts;
    }
}
