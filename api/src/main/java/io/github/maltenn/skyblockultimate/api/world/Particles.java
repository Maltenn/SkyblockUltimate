package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Set;

/** Client-thread observations before rendering limits. Close the watch to release its types. */
@Experimental
public interface Particles {
    Subscription watch(Set<String> types);

    /** Types some feature is watching now. */
    default Set<String> watched() {
        return Set.of();
    }

    boolean available();

    /** One ParticleSent per server packet of a watched vanilla type. Client-made effects are
     * excluded. Close the watch to release its types. */
    @Experimental
    default Subscription watchSent(Set<String> types) { return () -> {}; }

    /** Whether particle packets are observed. False for an unavailable or failed hook. */
    @Experimental
    default boolean sentAvailable() { return false; }
}
