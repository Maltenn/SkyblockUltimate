package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.UUID;

/** A visible real player other than you, with Mojang name and dashed lower-case UUID. */
@Experimental
public record PlayerProfile(int entityId, String name, String uuid) {
    /** Reject malformed profiles, including damaged recording rows. */
    public PlayerProfile {
        if (name == null || name.isEmpty() || name.length() > 16 || uuid == null
                || !UUID.fromString(uuid).toString().equals(uuid)) {
            throw new IllegalArgumentException("Invalid player profile");
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_')) {
                throw new IllegalArgumentException("Invalid profile name");
            }
        }
    }
}
