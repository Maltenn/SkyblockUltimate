package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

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

    /**
     * The entry for an id, the first in the list when several cover it. Looked up, not searched: every text pattern
     * asks each time it is used, and a long list would slow the whole game down.
     */
    static Function<Id, Optional<KillSwitchEntry>> index(List<KillSwitchEntry> entries) {
        if (entries.isEmpty()) {
            return id -> Optional.empty();
        }
        Map<String, Integer> byTarget = new HashMap<>();
        for (int i = 0; i < entries.size(); i++) {
            byTarget.putIfAbsent(entries.get(i).target(), i);
        }
        return id -> {
            String value = id.value();
            Integer first = byTarget.get(value);
            for (int dot = value.indexOf('.'); dot >= 0; dot = value.indexOf('.', dot + 1)) {
                Integer above = byTarget.get(value.substring(0, dot + 1) + "*");
                if (above != null && (first == null || above < first)) {
                    first = above;
                }
            }
            return first == null ? Optional.empty() : Optional.of(entries.get(first));
        };
    }

    public boolean covers(Id candidate) {
        if (target.endsWith(".*")) {
            String prefix = target.substring(0, target.length() - 1);
            return candidate.value().startsWith(prefix);
        }
        return candidate.value().equals(target);
    }
}
