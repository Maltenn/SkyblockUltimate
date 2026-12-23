package io.github.maltenn.skyblockultimate.api.online;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Map;
import java.util.UUID;

/**
 * What players who use the mod wear, from the online backend (docs/backend.md section 6). On the client
 * thread. Reading never waits: an answer that is not there yet, or a backend that is off, is an empty map.
 */
@Experimental
public interface Cosmetics {
    /** Slot to cosmetic id, such as {@code hat} to {@code hat.party_hat}; empty for unknown and for nothing worn. */
    Map<String, String> equipped(UUID player);

    /**
     * Asks for the players in view until closed. Nobody is looked up while no feature watches, so other
     * players' ids leave the game only when something is drawn with the answer.
     */
    Subscription watch();
}
