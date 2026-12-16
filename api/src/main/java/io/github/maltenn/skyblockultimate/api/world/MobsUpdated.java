package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;

/** A new read of the nearby mobs (see {@link Mobs}), nearest first. Self is the player name from that read, empty on reset. */
@Experimental
public record MobsUpdated(List<Mob> mobs, String self) implements Event {
    public MobsUpdated(List<Mob> mobs) {
        this(mobs, "");
    }

    public MobsUpdated {
        mobs = List.copyOf(mobs);
    }
}
