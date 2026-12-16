package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** Last active pet (or explicit dismissal) for each known profile. Client thread only. */
@Experimental
public interface PetHistory {
    Optional<PetReading> last(String profile);

    void remember(String profile, PetReading reading);
}
