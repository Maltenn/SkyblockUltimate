package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;

/** Passive connection timing. Millisecond stamps are monotonic, with arbitrary origin.
 * A fresh sample starts a new server session. Nullable measurements are unavailable. */
@Experimental
public record ConnectionSample(long atMillis, long windowMillis, Integer serverTicks, Long tickGapMillis,
            Long sinceTickMillis, Integer firstTickId, Integer lastTickId, Long gameTime,
            Long gameTimeAtMillis, List<Long> pings, Integer listedLatency, long clientGapMillis, boolean fresh) implements Event {
    public ConnectionSample {
        pings = pings == null ? List.of() : List.copyOf(pings);
    }
}
