package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Skill XP shown in the action bar, for example {@code +12.5 Farming (1,234/50,000)}.
 *
 * @param skill the skill's name as shown, such as {@code Farming}
 * @param gained the XP just gained
 * @param progress XP into the current level, when shown as a fraction
 * @param needed XP the current level needs in total, when shown as a fraction
 * @param percent progress through the current level (0 to 100), when shown as a percentage
 */
@Experimental
public record SkillXpGained(String skill, double gained, OptionalDouble progress, OptionalDouble needed,
                            OptionalDouble percent) implements Event {
    public SkillXpGained {
        Objects.requireNonNull(skill, "skill");
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(needed, "needed");
        Objects.requireNonNull(percent, "percent");
    }

    /** XP still needed for the next level, when the action bar showed it. */
    public OptionalDouble remaining() {
        if (progress.isPresent() && needed.isPresent()) {
            return OptionalDouble.of(Math.max(0, needed.getAsDouble() - progress.getAsDouble()));
        }
        return OptionalDouble.empty();
    }
}
