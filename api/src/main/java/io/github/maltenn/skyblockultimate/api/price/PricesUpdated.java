package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Posted on the client thread after a price source refreshed. */
@Experimental
public record PricesUpdated(Source source) implements Event {
    @Experimental
    public enum Source { BAZAAR, LOWEST_BIN, NPC, VALUATION }
}
