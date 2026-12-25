package io.github.maltenn.skyblockultimate.api.setting;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * A list the player saved as rows, with a list of its own for some islands: {@code hide bits} counts everywhere,
 * {@code at garden hide bits} only on the Garden. An island that has rows of its own uses only those. Pure text, so the
 * scoreboard's lines and the player list's sections share it.
 */
@Experimental
public final class ScopedRows {
    private static final String AT = "at ";
    /** Says that an island has a list of its own, also when that list changes nothing. */
    private static final String MARK = "only";

    private ScopedRows() {
    }

    /** Whether {@code scope} is a name an island can be saved under. */
    public static boolean valid(String scope) {
        return scope.matches("[a-z0-9_]{1,40}");
    }

    /** Whether this island has a list of its own. */
    public static boolean has(String saved, String scope) {
        if (scope.isEmpty()) {
            return false;
        }
        String prefix = AT + scope + " ";
        for (String row : saved.split("\n")) {
            if (row.strip().startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** The rows that count on this island: its own, or else the ones for everywhere. */
    public static String rows(String saved, String scope) {
        return own(saved, has(saved, scope) ? scope : "");
    }

    /** The rows of exactly this island, or of everywhere for an empty {@code scope}. */
    public static String own(String saved, String scope) {
        StringJoiner out = new StringJoiner("\n");
        String prefix = AT + scope + " ";
        for (String raw : saved.split("\n")) {
            String row = raw.strip();
            if (scope.isEmpty()) {
                if (!row.isEmpty() && !row.startsWith(AT)) {
                    out.add(row);
                }
            } else if (row.startsWith(prefix)) {
                String rest = row.substring(prefix.length()).strip();
                if (!rest.equals(MARK) && !rest.isEmpty()) {
                    out.add(rest);
                }
            }
        }
        return out.toString();
    }

    /** {@code saved} with these rows for this island (it then has a list of its own), or for everywhere. */
    public static String with(String saved, String scope, String rows) {
        if (!scope.isEmpty() && !valid(scope)) {
            throw new IllegalArgumentException("Not an island: " + scope);
        }
        StringJoiner out = new StringJoiner("\n");
        if (scope.isEmpty()) {
            rows.lines().map(String::strip).filter(row -> !row.isEmpty() && !row.startsWith(AT)).forEach(out::add);
        }
        String prefix = AT + scope + " ";
        for (String raw : saved.split("\n")) {
            String row = raw.strip();
            if (row.startsWith(AT) && (scope.isEmpty() || !row.startsWith(prefix))) {
                out.add(row);
            } else if (!scope.isEmpty() && !row.isEmpty() && !row.startsWith(AT)) {
                out.add(row);
            }
        }
        if (!scope.isEmpty()) {
            out.add(prefix + MARK);
            rows.lines().map(String::strip).filter(row -> !row.isEmpty()).forEach(row -> out.add(prefix + row));
        }
        return out.toString();
    }

    /** {@code saved} without this island's own list: it follows the list for everywhere again. */
    public static String without(String saved, String scope) {
        StringJoiner out = new StringJoiner("\n");
        String prefix = AT + scope + " ";
        for (String raw : saved.split("\n")) {
            String row = raw.strip();
            if (!row.isEmpty() && !row.startsWith(prefix)) {
                out.add(row);
            }
        }
        return out.toString();
    }

    /** The islands that have a list of their own, in the order they were saved. */
    public static List<String> scopes(String saved) {
        List<String> out = new ArrayList<>();
        for (String raw : saved.split("\n")) {
            String row = raw.strip();
            int end = row.indexOf(' ', AT.length());
            if (row.startsWith(AT) && end > 0) {
                String scope = row.substring(AT.length(), end);
                if (valid(scope) && !out.contains(scope)) {
                    out.add(scope);
                }
            }
        }
        return out;
    }
}
