package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import java.time.LocalDate;

/**
 * Switches off a feature or a text pattern for a range of mod versions.
 *
 * @param target an id, or a prefix ending in {@code .*} that covers every id below it
 * @param reason plain text shown in the settings screen next to the switched-off feature
 */
public record KillSwitchEntry(Id id, Kind kind, String target, VersionRange versions, String reason,
        LocalDate issued) {
    public enum Kind {
        FEATURE,
        PATTERN
    }

    public boolean covers(Id candidate) {
        if (target.endsWith(".*")) {
            String prefix = target.substring(0, target.length() - 1);
            return candidate.value().startsWith(prefix);
        }
        return candidate.value().equals(target);
    }
}
