package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

record DanceStep(List<String> actions) {
    DanceStep {
        actions = List.copyOf(actions);
    }

    String label() {
        return actions.stream().map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                .collect(Collectors.joining(" + "));
    }

    static Optional<DanceStep> parse(String title, Pattern step) {
        var actions = new ArrayList<String>();
        String rest = title;
        while (rest != null) {
            var match = step.matcher(rest);
            if (!match.matches()) return Optional.empty();
            String action = match.group("action");
            if (action == null || action.isBlank()) return Optional.empty();
            action = action.toLowerCase(Locale.ROOT);
            if (action.startsWith("dont") || action.startsWith("don't")) {
                action = "don't " + action.substring(action.indexOf('t') + 1).strip();
            }
            actions.add(action);
            String tail = match.group("tail");
            if (tail != null && tail.length() >= rest.length()) return Optional.empty();
            rest = tail;
        }
        return Optional.of(new DanceStep(actions));
    }
}
