package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import java.util.Set;

/** A pattern override from the data repository, before it is checked against the declared pattern. */
public record PatternOverrideEntry(Id key, PatternOverride override, Set<String> groups, VersionRange versions,
        String reason) {
    public PatternOverrideEntry {
        groups = Set.copyOf(groups);
    }
}
