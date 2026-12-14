package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import java.time.LocalDate;
import java.util.Optional;

/** A short plain-text message for players, for example "please update". No links, no formatting. */
public record Notice(Id id, Severity severity, String title, String text, VersionRange versions,
        Optional<LocalDate> expires) {
    public enum Severity {
        INFO,
        WARNING,
        CRITICAL
    }
}
