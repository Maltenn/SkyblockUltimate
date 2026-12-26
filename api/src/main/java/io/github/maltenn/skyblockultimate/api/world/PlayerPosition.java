package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Client-thread position and movement reads. A working hook may have no player during world changes. */
@Experimental
public interface PlayerPosition {
    boolean available();

    Optional<Vec3> feet();

    @Experimental
    record Arrival(Vec3 feet, Look look) {}

    /**
     * The first fully absolute server position in this client level, if captured.
     * The same instance survives movement and in-level warps. A new level or connection
     * starts empty and gets a fresh instance even when the coordinates match.
     */
    @Experimental
    default Optional<Arrival> arrival() {
        return Optional.empty();
    }

    /** Empty for air, entities, out-of-reach blocks or an unavailable crosshair read. */
    @Experimental
    default Optional<TargetBlock> target() {
        return Optional.empty();
    }

    /** The block the player is breaking right now, empty while the mining key is up. A look at the game's own state. */
    @Experimental
    default Optional<Digging> digging() {
        return Optional.empty();
    }

    /** Whether the crosshair read works independently of movement reads. */
    @Experimental
    default boolean targetAvailable() {
        return false;
    }

    /** First block hit along the view ray, reach clamped to 1..48. Empty on a miss or unavailable read. */
    @Experimental
    default Optional<Vec3> aim(double reach) {
        return Optional.empty();
    }

    /** Independent of movement reads. */
    @Experimental
    default boolean aimAvailable() {
        return false;
    }

    /** Client yaw in [-180, 180) and pitch in [-90, 90], positive down. */
    @Experimental
    default Optional<Look> look() {
        return Optional.empty();
    }

    /** Client-thread vanilla health and air, empty without a player. */
    @Experimental
    default Optional<PlayerVitals> vitals() {
        return Optional.empty();
    }

    /** The vanilla experience level (the green number). In the Rift it holds the Rift time instead. */
    @Experimental
    default OptionalInt experienceLevel() {
        return OptionalInt.empty();
    }

    /** Whether blindness or darkness closes the player's view, so that far things are not drawn. */
    @Experimental
    default boolean blinded() {
        return false;
    }

    /** Whether any part of the player's body is in water, swimming or standing. False in a boat and without a player. */
    @Experimental
    default boolean inWater() {
        return false;
    }

    /** Id of the biome at the player's feet, such as {@code hypixel:forest}, as the game shows it on F3.
     * Empty without a player or when it cannot be read. */
    @Experimental
    default Optional<String> biome() {
        return Optional.empty();
    }

    /** Your own fishing bobber, in the air too. Empty without one or without this read. */
    @Experimental
    default Optional<Vec3> bobber() {
        return Optional.empty();
    }

    /** Whether the player sneaks right now. */
    @Experimental
    default boolean sneaking() {
        return false;
    }

    /** Whether the player stands on something right now. */
    @Experimental
    default boolean onGround() {
        return false;
    }

    /** Movement speed without sprint times 1000, the estimated Speed stat (unverified on Hypixel). */
    @Experimental
    default OptionalDouble walkSpeed() {
        return OptionalDouble.empty();
    }
}
