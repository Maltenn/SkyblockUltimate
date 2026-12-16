package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;
import java.util.OptionalLong;

/** Last visible tags on a dying mob. False includes unknown hit attribution. */
@Experimental
public record MobDied(int id, String name, OptionalLong maxHealth, List<String> lines,
        boolean hitByPlayerRecently) implements Event {
    public MobDied {
        lines = List.copyOf(lines);
    }
}
