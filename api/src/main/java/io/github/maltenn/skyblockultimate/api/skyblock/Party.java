package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/** Official party requests and local player lookups, on the client thread. */
@Experimental
public interface Party {
    /** Whether this Hypixel connection supports party requests. */
    boolean available();

    /** Stable local account id, also while solo. No party request. */
    @Experimental
    default Optional<String> localId() { return Optional.empty(); }

    /** Returns true if sent or queued. Calls during cooldown share one deferred request.
     * Never sends chat or a command. */
    boolean refresh();

    /** Local profile name, even when browsing alone without a party request. */
    @Experimental
    default Optional<String> localName() {
        return Optional.empty();
    }

    /** Name in the current lobby or instance. */
    Optional<String> name(String uuid);

    /** Case-insensitive player list lookup. */
    Optional<String> uuid(String name);

    /** Feet of a visible, loaded player other than yourself. */
    Optional<Vec3> position(String uuid);
}
