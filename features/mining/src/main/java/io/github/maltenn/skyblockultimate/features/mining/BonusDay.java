package io.github.maltenn.skyblockultimate.features.mining;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Commissions finished on one day, Hypixel time.
 *
 * @param partial counting began during this day, so there may have been more
 */
record BonusDay(LocalDate date, int count, boolean partial) {
    /** Source: docs/game/guides/commissions.md, first 4 a day on any island. */
    static final int BONUS = 4;

    BonusDay plusOne() {
        return new BonusDay(date, Math.min(count + 1, 1_000), partial);
    }

    int counted() {
        return Math.min(count, BONUS);
    }

    int left() {
        return BONUS - counted();
    }

    String save() {
        return date + "|" + count + "|" + partial;
    }

    static Optional<BonusDay> restore(String saved) {
        String[] f = saved.split("\\|", -1);
        if (f.length != 3) return Optional.empty();
        try {
            var day = new BonusDay(LocalDate.parse(f[0]), Integer.parseInt(f[1]), Boolean.parseBoolean(f[2]));
            return day.count >= 0 && day.save().equals(saved) ? Optional.of(day) : Optional.empty();
        } catch (DateTimeException | NumberFormatException damaged) {
            return Optional.empty();
        }
    }
}
