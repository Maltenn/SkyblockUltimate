package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;

/** A new read of the nearby mobs (see {@link Mobs}), nearest first. */
@Experimental
public record MobsUpdated(List<Mob> mobs) implements Event {
    public MobsUpdated {
        mobs = List.copyOf(mobs);
    }
}
