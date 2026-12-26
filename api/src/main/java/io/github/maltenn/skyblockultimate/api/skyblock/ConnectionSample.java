package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.List;

/** Passive connection timing. Millisecond stamps are monotonic, with arbitrary origin.
 * A fresh sample starts a new server session. defaultClockTicks is the dimension clock at window close, independent of gameTime.
 * Nullable measurements are unavailable. */
@Experimental
public record ConnectionSample(long atMillis, long windowMillis, Integer serverTicks, Long tickGapMillis,
            Long sinceTickMillis, Integer firstTickId, Integer lastTickId, Long gameTime,
            Long gameTimeAtMillis, List<Long> pings, Integer listedLatency, long clientGapMillis, boolean fresh, Long defaultClockTicks) implements Event {
    public ConnectionSample(long atMillis, long windowMillis, Integer serverTicks, Long tickGapMillis,
            Long sinceTickMillis, Integer firstTickId, Integer lastTickId, Long gameTime,
            Long gameTimeAtMillis, List<Long> pings, Integer listedLatency, long clientGapMillis, boolean fresh) {
        this(atMillis, windowMillis, serverTicks, tickGapMillis, sinceTickMillis, firstTickId, lastTickId,
                gameTime, gameTimeAtMillis, pings, listedLatency, clientGapMillis, fresh, null);
    }

    public ConnectionSample {
        pings = pings == null ? List.of() : List.copyOf(pings);
    }
}
