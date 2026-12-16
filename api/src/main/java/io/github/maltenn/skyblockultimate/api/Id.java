package io.github.maltenn.skyblockultimate.api;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.regex.Pattern;

/**
 * A stable, explicit identifier such as {@code garden.visitor_timer}.
 *
 * <p>Ids are written by hand and never derived from class or field names, so renaming code never
 * breaks saved settings, packs or data files. Lower-case segments separated by dots. The final
 * field of a dotted id may also use lower camel case (for example {@code slayer.rng.bossesLeft}).
 */
@Experimental
public record Id(String value) implements Comparable<Id> {
    private static final Pattern FORMAT = Pattern.compile("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*(?:\\.[a-z][a-zA-Z0-9_]*)?");

    public Id {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid id: '" + value + "'");
        }
    }

    public static Id of(String value) {
        return new Id(value);
    }

    @Override
    public int compareTo(Id other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
