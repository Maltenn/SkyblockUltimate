package io.github.maltenn.skyblockultimate.core.data;

import java.util.Optional;

/**
 * Mod versions an entry applies to: {@code since} inclusive, {@code until} exclusive.
 *
 * <p>An end without suffix stands before all pre-releases of its number: {@code since 0.1.0} starts with the first
 * {@code 0.1.0-alpha}, and {@code until 0.2.0} leaves out {@code 0.2.0-alpha.1} too. An end with suffix is compared
 * in SemVer order, so {@code since 0.1.0-alpha.3 until 0.1.0-alpha.5} is alpha 3 and 4 only.
 */
public record VersionRange(Optional<ModVersion> since, Optional<ModVersion> until) {
    public static final VersionRange ALL = new VersionRange(Optional.empty(), Optional.empty());

    public VersionRange {
        if (since.isPresent() && until.isPresent() && !startsBelow(since.get(), until.get())) {
            throw new IllegalArgumentException("until must be above since");
        }
    }

    public boolean contains(ModVersion version) {
        return since.map(s -> reached(version, s)).orElse(true) && until.map(u -> !reached(version, u)).orElse(true);
    }

    private static boolean reached(ModVersion version, ModVersion end) {
        return (end.prerelease().isEmpty() ? version.compareNumbers(end) : version.compareTo(end)) >= 0;
    }

    private static boolean startsBelow(ModVersion since, ModVersion until) {
        int numbers = since.compareNumbers(until);
        if (numbers != 0 || since.prerelease().isEmpty() || until.prerelease().isEmpty()) {
            return numbers < 0 || numbers == 0 && since.prerelease().isEmpty() && !until.prerelease().isEmpty();
        }
        return since.compareTo(until) < 0;
    }
}
