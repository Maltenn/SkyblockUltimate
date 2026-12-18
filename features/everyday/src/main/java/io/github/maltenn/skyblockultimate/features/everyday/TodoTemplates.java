package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Map;

final class TodoTemplates {
    private TodoTemplates() {}

    static final Map<String, List<TodoTask>> ALL = Map.of(
            "mining", List.of(new TodoTask("fetchur", "Fetchur", "daily", 0, 0, 1,
                    "mining.fetchur_done", "", "", "", List.of())),
            "dungeons", List.of(new TodoTask("runs", "Dungeon runs", "daily", 0, 0, 5,
                    "dungeon.run_finished", "", "", "", List.of())),
            "routine", List.of(
                    new TodoTask("minions", "Collect minions", "hours", 0, 12, 1, "", "", "", "", List.of()),
                    new TodoTask("bazaar", "Check Bazaar orders", "hours", 0, 4, 1, "", "", "", "", List.of())));
}
