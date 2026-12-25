package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.OptionalInt;

/** A null drop means unknown, an empty one means explicitly unset. Negative scores are unknown. */
record MeterReading(String drop, long score, long goal) {
    static final MeterReading UNKNOWN = new MeterReading(null, -1, -1);

    boolean missing() {
        return "".equals(drop);
    }

    boolean chosen() {
        return drop != null && !missing();
    }

    boolean progress() {
        return !missing() && score >= 0 && goal > 0;
    }

    double percent() {
        return Math.min(100, 100.0 * score / goal);
    }

    String encode() {
        return score + "|" + goal + "|" + (drop == null ? "?" : "!" + drop);
    }

    static MeterReading decode(String label) {
        String[] parts = label.split("\\|", 3);
        if (parts.length != 3 || !(parts[2].equals("?") || parts[2].startsWith("!"))) return UNKNOWN;
        long score = SavedNumbers.whole(parts[0]).orElse(-2L);
        long goal = SavedNumbers.whole(parts[1]).orElse(-2L);
        if (score < -1 || goal < -1 || goal == 0 || goal > 0 && score < 0) return UNKNOWN;
        return new MeterReading(parts[2].equals("?") ? null : parts[2].substring(1), score, goal);
    }

    static MeterReading read(MenuItem item) {
        String drop = null;
        long score = -1;
        long goal = -1;
        boolean named = false;
        for (String line : item.lore()) {
            if (named && !line.isBlank()) {
                drop = line.strip();
                named = false;
            } else if (MeterPatterns.HEADER.compiled().matcher(line).matches()) {
                // Only a floor icon. The menu has a "Reset RNG Drop" button with the same header.
                named = MeterPatterns.ICON.compiled().matcher(item.name()).matches();
            }
            if (MeterPatterns.EMPTY.compiled().matcher(line).matches()) drop = "";
            if (MeterPatterns.SELECTED.compiled().matcher(line).matches() && !item.name().isBlank()) drop = item.name();
            var pair = MeterPatterns.SCORE.compiled().matcher(line);
            if (!pair.matches()) pair = MeterPatterns.PROGRESS.compiled().matcher(line);
            if (pair.matches()) {
                score = number(pair.group("score"));
                goal = number(pair.group("goal"));
            } else if (score < 0) {
                var stored = MeterPatterns.STORED.compiled().matcher(line);
                if (stored.matches()) score = number(stored.group("score"));
            }
        }
        return new MeterReading(drop, score, goal > 0 && score >= 0 && !"".equals(drop) ? goal : -1);
    }

    private static long number(String token) {
        int scale = switch (Character.toLowerCase(token.charAt(token.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            default -> 0;
        };
        String digits = scale == 0 ? token : token.substring(0, token.length() - 1);
        try {
            return new BigDecimal(digits.replace(",", "")).movePointRight(scale).longValueExact();
        } catch (ArithmeticException | NumberFormatException invalid) {
            return -1;
        }
    }

    SlotDecoration mark(String floor) {
        OptionalInt tint = missing() ? OptionalInt.of(0x40ff5555)
                : chosen() ? OptionalInt.of(0x50ffcf55) : OptionalInt.empty();
        String pct = progress() && percent() >= 1 ? (int) percent() + "%" : null;
        var mark = new SlotDecoration(Optional.ofNullable(floor == null ? pct : floor), 0xffffff, tint);
        return floor != null && pct != null ? mark.withCorner(pct, 0xffdf80) : mark;
    }
}
