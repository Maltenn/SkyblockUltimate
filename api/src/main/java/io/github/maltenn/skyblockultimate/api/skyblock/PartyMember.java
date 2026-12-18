package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.UUID;

/** One member identified by a lowercase dashed UUID. Self identifies the local player. */
@Experimental
public record PartyMember(String uuid, PartyRole role, boolean self) {
    public PartyMember {
        uuid = UUID.fromString(uuid).toString();
        Objects.requireNonNull(role);
    }
}
