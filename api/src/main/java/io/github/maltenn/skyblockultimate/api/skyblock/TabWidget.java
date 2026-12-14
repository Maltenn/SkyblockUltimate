package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One widget of the SkyBlock tab list: a header line, for example {@code Skills: 55.3} or
 * {@code Commissions:}, and the indented lines under it.
 *
 * @param name the header's name, the part before the first colon, for example {@code Skills}.
 *     Widgets the mod does not know keep their name too.
 * @param header the whole header line
 * @param lines the lines under the header, stripped of their indentation
 * @param known whether a built-in reader recognised this widget
 */
@Experimental
public record TabWidget(String name, String header, List<String> lines, boolean known) {
    public TabWidget {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(header, "header");
        lines = List.copyOf(lines);
    }

    /** The text after the header's colon, stripped; empty when there is none. */
    public String headerValue() {
        int colon = header.indexOf(':');
        return colon < 0 ? "" : header.substring(colon + 1).strip();
    }

    /**
     * The value of a {@code Key: value} line under the header, for example {@code value("Bank")}.
     */
    public Optional<String> value(String key) {
        String prefix = key + ":";
        for (String line : lines) {
            if (line.startsWith(prefix)) {
                return Optional.of(line.substring(prefix.length()).strip());
            }
        }
        return Optional.empty();
    }
}
