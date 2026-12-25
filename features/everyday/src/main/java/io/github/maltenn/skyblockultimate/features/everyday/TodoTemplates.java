package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Map;

final class TodoTemplates {
    private TodoTemplates() {}

    private static TodoTask chat(String id, String label, int hours, String text) {
        return new TodoTask(id, label, "hours", 0, hours, 1, "", "", "", text, List.of());
    }

    static final Map<String, List<TodoTask>> ALL = Map.of(
            "mining", List.of(new TodoTask("fetchur", "Fetchur", "daily", 0, 0, 1,
                    "mining.fetchur_done", "", "", "", List.of())),
            "dungeons", List.of(new TodoTask("runs", "Dungeon runs", "daily", 0, 0, 5,
                    "dungeon.run_finished", "", "", "", List.of())),
            // The chat lines are the ones players tick the same tasks by in SkyHanni's list (SkyHanni-REPO, MIT).
            "npcs", List.of(chat("puzzler", "Puzzler", 24, "Puzzler gave you"),
                    // Kaus is the same duel for Barbarians. That he says it too is not proven: the task is ticked by hand if not.
                    chat("rollim", "Daily duel (Rollim or Kaus)", 24, "En garde!"),
                    chat("experiments", "Experiments", 24, "You claimed the Superpairs rewards!")),
            "crimson", List.of(new TodoTask("faction", "Faction quests", "daily", 0, 0, 5, "", "", "",
                    "+* Mage Reputation | +* Barbarian Reputation", List.of())),
            "rift", List.of(chat("ubik", "Ubik's Cube", 2, "Your opponent earned * Motes in this match!")),
            "routine", List.of(
                    new TodoTask("minions", "Collect minions", "hours", 0, 12, 1, "", "", "", "", List.of()),
                    new TodoTask("bazaar", "Check Bazaar orders", "hours", 0, 4, 1, "", "", "", "", List.of())));
}
