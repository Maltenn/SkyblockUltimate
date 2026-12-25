package io.github.maltenn.skyblockultimate.api.time;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/** How far the PC clock, which every timer counts from, is from the time the mod's download servers give. */
@Experimental
public final class PcClock {
    /** Whole seconds, at least this much; above zero when the PC is ahead. Absent until several answers agree. */
    public static final ValueKey<Long> OFF_SECONDS = ValueKey.of("pc.clock_off_seconds", Long.class);

    private PcClock() {}
}
