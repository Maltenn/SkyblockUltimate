package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

final class BlessingFooter {
    private BlessingFooter() {}

    record Reading(boolean section, Map<String, Integer> levels) {}

    static Reading read(List<String> footer) {
        boolean section = false;
        var levels = new HashMap<String, Integer>();
        for (String raw : footer) {
            String line = raw.strip();
            var match = BlessingPatterns.LEVEL.compiled().matcher(line);
            if (match.matches()) {
                section = true;
                Roman.parse(match.group("level")).ifPresent(n -> levels.merge(match.group("type"), n, Math::max));
            } else if (BlessingPatterns.NONE.compiled().matcher(line).matches()
                    || BlessingPatterns.HEADER.compiled().matcher(line).matches()) {
                section = true;
            }
        }
        return new Reading(section, Map.copyOf(levels));
    }
}
