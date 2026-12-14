package io.github.maltenn.skyblockultimate.core.data;

import java.util.Optional;

/** Mod versions an entry applies to: {@code since} inclusive, {@code until} exclusive. */
public record VersionRange(Optional<ModVersion> since, Optional<ModVersion> until) {
    public static final VersionRange ALL = new VersionRange(Optional.empty(), Optional.empty());

    public VersionRange {
        if (since.isPresent() && until.isPresent() && since.get().compareTo(until.get()) >= 0) {
            throw new IllegalArgumentException("until must be above since");
        }
    }

    public boolean contains(ModVersion version) {
        return since.map(s -> version.compareTo(s) >= 0).orElse(true)
                && until.map(u -> version.compareTo(u) < 0).orElse(true);
    }
}
