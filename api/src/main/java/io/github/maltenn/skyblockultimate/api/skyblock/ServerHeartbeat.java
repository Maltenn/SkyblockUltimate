package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * One server tick, as the packet the server sends for it. Delivered on the client thread in the order
 * the packets arrived, so the ticks between two chat lines are the heartbeats received between them.
 * It is only captured while something listens, and never arrives when the hook is missing: keep a
 * fallback on {@link ConnectionSample}.
 *
 * @param count heartbeats since joining the server. It keeps running while nobody listens. Anything
 *              but one more than the last count means heartbeats were missed, or a new connection
 * @param atMillis arrival on the network thread, on the same monotonic clock as
 *              {@link ConnectionSample#atMillis()}
 */
@Experimental
public record ServerHeartbeat(long count, long atMillis) implements Event {
}
