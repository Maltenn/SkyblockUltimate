package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Optional;

/** Official roster at the session time of receipt, empty outside a party. */
@Experimental
public record PartyInfo(boolean inParty, List<PartyMember> members, long atMillis) {
    public PartyInfo {
        members = List.copyOf(members);
        if (!inParty && !members.isEmpty()) throw new IllegalArgumentException("Unexpected members");
    }

    /** The leader when identified by the server. */
    public Optional<PartyMember> leader() {
        return members.stream().filter(m -> m.role() == PartyRole.LEADER).findFirst();
    }

    /** Everyone except the local player. */
    public List<PartyMember> others() {
        return members.stream().filter(m -> !m.self()).toList();
    }
}
