package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/** A party answer arrived, including replies requested by other mods. */
@Experimental
public record PartyChanged(PartyInfo party) implements Event {
    public PartyChanged {
        Objects.requireNonNull(party);
    }
}
