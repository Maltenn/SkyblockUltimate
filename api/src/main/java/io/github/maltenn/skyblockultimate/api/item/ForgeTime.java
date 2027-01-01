package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;

/** The player's speedups for jobs started now. Read once for a whole list of recipes. */
@Experimental
public record ForgeTime(long level, boolean molten) {
    public static final ValueKey<Long> QUICK = ValueKey.of("mining.quick_forge_level", Long.class);
    public static final ValueKey<Boolean> MOLTEN = ValueKey.of("mayor.perk.molten_forge.active", Boolean.class);
    public static final ForgeTime NORMAL = new ForgeTime(0, false);

    public static ForgeTime of(ValueReader values) {
        return new ForgeTime(values.get(QUICK).orElse(0L), values.get(MOLTEN).orElse(false));
    }

    /** Fraction of the catalogue time left after Quick Forge and Cole's Molten Forge. */
    public double speed() {
        double left = level <= 0 ? 1 : level >= 20 ? 0.7 : 1 - (10 + 0.5 * level) / 100;
        return molten ? left * 0.75 : left;
    }

    public Duration duration(Duration normal) {
        return Duration.ofSeconds(seconds(normal.toSeconds(), speed()));
    }

    public static long seconds(long normal, double speed) {
        return normal <= 0 ? 0 : Math.max(1, Math.round(normal * speed));
    }
}
