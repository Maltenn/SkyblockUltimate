package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.core.update.SemVer;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Published mod version from the signed data bundle. Link destinations stay in the client. */
public record ModRelease(SemVer version, Channel channel, List<String> minecraft, LocalDate date,
        Optional<String> summary, boolean important) {
    /** Publication streams shared with the launcher. */
    public enum Channel { STABLE, BETA }

    public ModRelease {
        minecraft = List.copyOf(minecraft);
    }
}
