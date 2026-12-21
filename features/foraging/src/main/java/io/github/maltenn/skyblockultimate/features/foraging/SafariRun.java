package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Set;
import java.util.TreeSet;

final class SafariRun {
    private final Set<String> kinds = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private long captures;

    boolean capture(String name) {
        captures++;
        return kinds.add(name.strip());
    }

    boolean caught(String name) { return kinds.contains(name.strip()); }
    long kinds() { return kinds.size(); }
    long captures() { return captures; }

    static Long sidebar(Iterable<String> lines) {
        for (String line : lines) {
            var match = SafariPatterns.CAPTURED.compiled().matcher(line);
            if (match.matches()) {
                try {
                    return Long.valueOf(match.group("count").replace(",", ""));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }
}
