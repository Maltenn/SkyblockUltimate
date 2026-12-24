package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;
import java.util.OptionalLong;

/** Last visible tags on a dying mob. Hit means a left click by the player within about ten seconds.
 * Bow and ability kills arrive as {@link KillCredited}.
 * Only an observed death is confirmed. Low-health disappearances are inferred. */
@Experimental
public record MobDied(int id, String name, OptionalLong maxHealth, List<String> lines,
        boolean hitByPlayerRecently, boolean confirmed) implements Event {
    public MobDied(int id, String name, OptionalLong maxHealth, List<String> lines, boolean hitByPlayerRecently) {
        this(id, name, maxHealth, lines, hitByPlayerRecently, false);
    }

    public MobDied {
        lines = List.copyOf(lines);
    }
}
