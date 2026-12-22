package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.features.mining.MuncherBook.Fossil;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Keep the last actual observation across calendar days, even while predictions are suspended. */
record MuncherDay(LocalDate date, LocalDate observed, Fossil anchor, Trust trust, boolean unknown, boolean done) {
    // UNVERIFIED: the wiki only promises "tomorrow". Follow Fetchur until recorded.
    static final ZoneId RESET = ZoneId.of("America/New_York");

    enum Trust {
        NORMAL, ONE_MISS, PAUSED, ONE_FIT;

        Trust check(boolean fits) {
            return switch (this) {
                case NORMAL -> fits ? NORMAL : ONE_MISS;
                case ONE_MISS -> fits ? NORMAL : PAUSED;
                case PAUSED -> fits ? ONE_FIT : PAUSED;
                case ONE_FIT -> fits ? NORMAL : PAUSED;
            };
        }
    }

    static MuncherDay empty(LocalDate today) {
        return new MuncherDay(today, null, null, Trust.NORMAL, false, false);
    }

    static LocalDate today(Instant now) {
        return LocalDate.ofInstant(now, RESET);
    }

    long secondsLeft(Instant now) {
        return date.plusDays(1).atStartOfDay(RESET).toEpochSecond() - now.getEpochSecond();
    }

    MuncherDay roll(LocalDate today) {
        if (today.equals(date)) return this;
        if (today.isBefore(date)) return empty(today);
        return new MuncherDay(today, observed, anchor, trust, false, false);
    }

    boolean asked() {
        return !unknown && date.equals(observed);
    }

    Fossil forecast(int offset) {
        if (unknown || anchor == null || trust == Trust.PAUSED || trust == Trust.ONE_FIT) return null;
        return MuncherBook.advance(anchor, date.toEpochDay() - observed.toEpochDay() + offset);
    }

    MuncherDay ask(Fossil answer) {
        if (answer == null) return new MuncherDay(date, observed, anchor, trust, true, false);
        Trust next = trust;
        // Repeating today's conversation cannot repair a broken cycle.
        if (anchor != null && !date.equals(observed)) {
            next = trust.check(answer.equals(MuncherBook.advance(anchor, date.toEpochDay() - observed.toEpochDay())));
        }
        return new MuncherDay(date, date, answer, next, false, false);
    }

    MuncherDay finish() {
        return new MuncherDay(date, observed, anchor, trust, unknown, true);
    }

    String save() {
        return date + "|" + (anchor == null ? "" : observed + ":" + anchor.key())
                + "|" + trust + "|" + unknown + "|" + done;
    }

    static MuncherDay restore(String saved, LocalDate today) {
        if (saved == null || saved.isEmpty()) return empty(today);
        String[] parts = saved.split("\\|", -1);
        if (parts.length != 5) return empty(today);
        try {
            LocalDate date = LocalDate.parse(parts[0]);
            String[] key = parts[1].split(":", -1);
            LocalDate observed = parts[1].isEmpty() ? null : LocalDate.parse(key[0]);
            Fossil fossil = key.length == 2 ? MuncherBook.ALL.stream()
                    .filter(f -> f.key().equals(key[1])).findFirst().orElse(null) : null;
            var state = new MuncherDay(date, observed, fossil, Trust.valueOf(parts[2]),
                    Boolean.parseBoolean(parts[3]), Boolean.parseBoolean(parts[4]));
            if (!state.save().equals(saved) || (observed != null && observed.isAfter(date))
                    || (fossil == null && state.trust != Trust.NORMAL)) return empty(today);
            return state.roll(today);
        } catch (IllegalArgumentException | DateTimeException invalid) {
            return empty(today);
        }
    }
}
