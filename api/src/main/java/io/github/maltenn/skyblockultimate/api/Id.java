package io.github.maltenn.skyblockultimate.api;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * A stable, explicit identifier such as {@code garden.visitor_timer}.
 *
 * <p>Ids are written by hand and never derived from class or field names, so renaming code never
 * breaks saved settings, packs or data files. Format: lower-case segments of {@code a-z 0-9 _}
 * separated by dots.
 */
@Experimental
public record Id(String value) implements Comparable<Id> {
    public Id {
        if (value == null || !valid(value)) {
            throw new IllegalArgumentException("Invalid id: '" + value + "'");
        }
    }

    /** {@code [a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)*}, by hand: an island change makes over a thousand ids. */
    private static boolean valid(String value) {
        boolean start = true;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= 'a' && c <= 'z') {
                start = false;
            } else if (start) {
                return false;
            } else if (c == '.') {
                start = true;
            } else if (c != '_' && (c < '0' || c > '9')) {
                return false;
            }
        }
        return !start;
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
