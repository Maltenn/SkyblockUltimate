package io.github.maltenn.skyblockultimate.features.performance;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class StatusIconList {
    private StatusIconList() {}

    static Set<String> parse(String input) {
        if (input == null || input.isBlank()) return Set.of();
        var ids = new HashSet<String>();
        for (String entry : input.split(",")) {
            String id = entry.strip().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
            if (id.matches("([a-z0-9_.]+:)?[a-z0-9_./]+")) ids.add(id);
        }
        return Set.copyOf(ids);
    }
}
