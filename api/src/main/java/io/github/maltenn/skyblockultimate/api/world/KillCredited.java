package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * A mob death that counts as the player's own, told once per mob. A mob the player hit is credited
 * with its {@link MobDied}. A bow or ability kill follows up to a second later, once the action bar
 * shows Combat XP, and only when no other visible player stood closer to the mob.
 */
@Experimental
public record KillCredited(MobDied death, Proof proof) implements Event {
    @Experimental
    public enum Proof { HIT, COMBAT_XP }

    public KillCredited {
        Objects.requireNonNull(death, "death");
        Objects.requireNonNull(proof, "proof");
    }
}
