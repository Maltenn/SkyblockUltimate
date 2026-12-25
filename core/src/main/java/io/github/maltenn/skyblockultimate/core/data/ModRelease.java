package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.core.update.SemVer;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Published mod version from the signed data bundle, with one short plain line per change. Link destinations stay in the client. */
public record ModRelease(SemVer version, Channel channel, List<String> minecraft, LocalDate date,
        Optional<String> summary, boolean important, List<String> changes) {
    /** Publication streams shared with the launcher. */
    public enum Channel { STABLE, BETA }

    public ModRelease {
        minecraft = List.copyOf(minecraft);
        changes = List.copyOf(changes);
    }

    /** Without a list of changes. */
    public ModRelease(SemVer version, Channel channel, List<String> minecraft, LocalDate date,
            Optional<String> summary, boolean important) {
        this(version, channel, minecraft, date, summary, important, List.of());
    }

    /** What to read about it: the summary, then each change. */
    public List<String> lines() {
        return Stream.concat(summary.stream(), changes.stream()).toList();
    }
}
