package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * SkyBlock XP from the action bar, for example {@code +5 SkyBlock XP (Fairy Souls) (45/100)}.
 * The reason is stripped or empty if absent. Progress and needed are the two numbers
 * in the current level's fraction when shown.
 */
@Experimental
public record SkyblockXpGained(long gained, String reason, OptionalLong progress, OptionalLong needed) implements Event {
    public SkyblockXpGained {
        reason = Objects.requireNonNull(reason, "reason").strip();
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(needed, "needed");
    }
}
