package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import java.time.Duration;
import java.time.Instant;

/** Combine partial readings and measure gains only between live samples of the same pet. */
final class PetProgress {
    private PetReading sample;
    private Instant start;
    private Instant lastGain;
    private double gained;

    static PetReading merge(PetReading old, PetReading fresh) {
        boolean same = old != null && old.name().equals(fresh.name()) && !old.dismissed();
        int level = same && fresh.level() == 0 ? old.level() : fresh.level();
        Rarity rarity = same && fresh.rarity() == null ? old.rarity() : fresh.rarity();
        String item = same && fresh.item() == null ? old.item() : fresh.item();
        boolean retain = same && old.level() == level;
        boolean max = fresh.max() || level >= PetLevels.cap(fresh.name()) || retain && old.max();
        double xp = fresh.xp();
        double required = fresh.required();
        double percent = fresh.percent();
        if (retain && xp < 0 && percent < 0) {
            xp = old.xp();
            percent = old.percent();
        }
        if (required <= 0 && retain) {
            required = old.required();
        }
        if (required <= 0 && rarity != null) {
            required = PetLevels.cost(fresh.name(), rarity, level);
        }
        if (required > 0) {
            if (xp >= 0 && percent < 0) {
                percent = 100 * xp / required;
            } else if (xp < 0 && percent >= 0) {
                xp = required * percent / 100;
            }
        }
        return new PetReading(fresh.name(), level, rarity, max ? -1 : xp, max ? -1 : required,
                max ? 100 : Math.min(100, percent), item, max, false);
    }

    void reset() {
        sample = null;
        gained = 0;
    }

    void observe(PetReading next, Instant now) {
        if (next.max()) {
            reset();
            return;
        }
        if (next.xp() < 0) {
            return;
        }
        double delta = sample == null ? -1 : gain(sample, next);
        if (delta < 0 || expired(now)) {
            start = now;
            lastGain = now;
            gained = 0;
        } else if (delta > 0) {
            gained += delta;
            lastGain = now;
        }
        sample = next;
    }

    private static double gain(PetReading from, PetReading to) {
        if (to.level() < from.level() || !from.name().equals(to.name())) {
            return -1;
        }
        double delta = to.xp() - from.xp();
        if (to.level() > from.level()) {
            if (from.required() <= 0) {
                return -1;
            }
            delta += from.required();
            for (int level = from.level() + 1; level < to.level(); level++) {
                if (to.rarity() == null) {
                    return -1;
                }
                delta += PetLevels.cost(to.name(), to.rarity(), level);
            }
        }
        return delta;
    }

    private boolean expired(Instant now) {
        return now.isBefore(lastGain) || Duration.between(lastGain, now).compareTo(Trackers.IDLE_AFTER) > 0;
    }

    double perHour(Instant now) {
        if (sample == null || expired(now)) {
            return 0;
        }
        long millis = Duration.between(start, now).toMillis();
        return millis < 1_000 ? 0 : gained * 3_600_000 / millis;
    }
}
