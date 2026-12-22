package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;

/** Epoch seconds. Zero means no such spawn in the current Hunt. */
record EggClock(long start, long end, long now) {
    static final long DAY = SkyblockCalendar.DAY_SECONDS;
    static final long PERIOD = 2 * DAY;

    static EggClock at(Instant time) {
        var hunt = SkyblockEvent.HOPPITYS_HUNT.current(time);
        return hunt.isActive(time) ? new EggClock(hunt.start().getEpochSecond(),
                hunt.end().getEpochSecond(), time.getEpochSecond()) : null;
    }

    private long first(EggMeal meal) {
        return start + (meal.alternate ? DAY : 0) + meal.hour * SkyblockCalendar.HOUR_SECONDS;
    }

    long lastSpawn(EggMeal meal) {
        long elapsed = now - first(meal);
        return elapsed < 0 ? 0 : now - elapsed % PERIOD;
    }

    long nextSpawn(EggMeal meal) {
        long last = lastSpawn(meal);
        long next = last == 0 ? first(meal) : last + PERIOD;
        return next < end ? next : 0;
    }

    // Attribute a slightly early announcement to the upcoming cycle.
    long announced(EggMeal meal) {
        long next = nextSpawn(meal);
        return next > now && next - now <= 60 ? next : lastSpawn(meal);
    }
}
