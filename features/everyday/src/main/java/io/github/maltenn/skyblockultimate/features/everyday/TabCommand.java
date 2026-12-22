package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Map;
import java.util.function.Consumer;

final class TabCommand {
    private TabCommand() {}

    static void run(String args, Map<String, TabSections.Section> sections, Map<String, String> seen,
                    TabLinePicks picks, Consumer<String> save, Consumer<String> reply) {
        if (args.isBlank()) {
            if (sections.isEmpty()) reply.accept("No tab sections here.");
            for (var s : sections.values()) {
                reply.accept(s.key() + " - " + s.title() + (s.value().isEmpty() ? "" : ": " + s.value()));
                for (int i = 0; i < s.lines().size(); i++) reply.accept((i + 1) + ". " + s.lines().get(i));
            }
            return;
        }
        String[] words = args.strip().split("\\s+", 3);
        if (words.length == 3 && words[0].equals("lines")) {
            String key = words[1];
            if (!seen.containsKey(key) && !sections.containsKey(key)) {
                reply.accept("No tab section \"" + key + "\" seen yet.");
                return;
            }
            if (picks.set(key, words[2])) {
                save.accept(picks.save());
                reply.accept(key + " lines: " + (picks.choice(key).isEmpty() ? "default"
                        : String.join(",", picks.choice(key))));
                return;
            }
        }
        reply.accept("/sbu tab lines <key> <1,3 | label,label | all | default>");
    }
}
