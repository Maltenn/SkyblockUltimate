package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * A watched body flashed red: it lost health to any player, or to a wall or fire. Posted right after {@link MobsUpdated},
 * once per flash, only while {@link Mobs#watchHurts()} is held.
 *
 * @param source vanilla id of the kind of damage as the server names it, such as {@code generic}; empty when unknown
 */
@Experimental
public record BodyHurt(int id, String type, String source) implements Event {}
