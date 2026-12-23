package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * Live Etherwarp prediction. Only LANDS and NO_ROOM carry a corner, world-space outline
 * and label anchor just outside the hit face. On a miss, an unknown chunk
 * or an invisible barrier (also UNKNOWN) these are null and distance is zero.
 */
@Experimental
public record EtherwarpHit(Outcome outcome, boolean sneaking, Vec3 corner, Box outline, Vec3 labelAnchor, double distance) {
    @Experimental
    public enum Outcome { LANDS, NO_ROOM, TOO_FAR, UNKNOWN }
}
