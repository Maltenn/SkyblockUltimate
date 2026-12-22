package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

final class CopilotRules {
    private CopilotRules() {}

    record Rule(String id, int priority, Predicate<CopilotState> applies, Function<CopilotState, String> text) {
        CopilotStep step(CopilotState s) {
            return new CopilotStep(id, text.apply(s), "", Tone.NEUTRAL);
        }
    }

    private static boolean clearing(CopilotState s) {
        return s.started() && s.stage().isEmpty();
    }

    private static boolean key(CopilotState s, String step) {
        return clearing(s) && s.options().keys() && s.key().equals(step);
    }

    private static boolean beforeBoss(CopilotState s) {
        return clearing(s) && s.bloodDone() && !s.floor().isEmpty() && !s.floor().equals("E");
    }

    private static boolean prepare(CopilotState s) {
        return beforeBoss(s) && s.options().scoreCheck() && s.score() != null && s.score() < s.options().target();
    }

    private static boolean boss(CopilotState s) {
        return s.options().boss() && s.stage().equals("boss");
    }

    private static String meters(CopilotState s, Double distance) {
        return s.options().distances() && distance != null && Math.round(distance) > 0
                ? " · " + Math.round(distance) + " m" : "";
    }

    private static String label(String id) {
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
    }

    private static String puzzle(CopilotState s) {
        String first = s.names().split(",", 2)[0].strip();
        String suffix = s.puzzles() > 1 ? " +" + (s.puzzles() - 1) : "";
        int limit = 26 - suffix.length();
        return "Solve " + (first.length() > limit ? first.substring(0, limit - 1) + "…" : first) + suffix;
    }

    private static String more(String action, long n, String noun) {
        return action + " " + n + " more " + noun + (n == 1 ? "" : "s");
    }

    static final List<Rule> RULES = List.of(
        new Rule("ready_up", 1, s -> s.options().readyUp() && !s.started() && s.stage().isEmpty()
                && s.countdown() && !s.ready(), s -> "Ready up"),
        // DoorKeys does not expose the stand kind. A nearby door can be a different kind.
        new Rule("pick_up_key", 2, s -> key(s, "pick_up_key"), s -> "Pick up the key"),
        new Rule("open_blood_door", 3, s -> key(s, "open_blood_door"),
                s -> "Open the Blood door" + meters(s, s.door().equals("blood") ? s.distance() : null)),
        new Rule("open_wither_door", 4, s -> key(s, "open_wither_door"),
                s -> "Open the Wither door" + meters(s, s.door().equals("wither") ? s.distance() : null)),
        new Rule("kill_blood", 5, s -> clearing(s) && !s.bloodDone() && s.phase().equals("spawned")
                && s.left() != null && s.left() > 0 && (s.options().everyone() || s.role().equals("mage")),
                s -> "Clear Blood · " + s.left() + " left"),
        new Rule("solve_puzzle", 6, s -> clearing(s) && s.options().puzzles()
                && s.puzzles() != null && s.puzzles() > 0 && !s.names().isBlank(), CopilotRules::puzzle),
        new Rule("find_secrets", 7, s -> prepare(s) && s.secrets() != null && s.secrets() > 0,
                s -> more("Find", s.secrets(), "secret")),
        new Rule("kill_crypts", 8, s -> prepare(s) && s.crypts() != null && s.crypts() < 5,
                s -> more("Kill", 5 - s.crypts(), "crypt")),
        new Rule("kill_mimic", 9, s -> prepare(s) && Set.of("F6", "F7", "M6", "M7").contains(s.floor())
                && s.mimic().equals("open"), s -> "Find the Mimic"),
        new Rule("enter_boss", 10, CopilotRules::beforeBoss, s -> "Enter the boss"),
        new Rule("find_key", 11, s -> key(s, "find_key") && !s.bloodDone(), s -> "Find the Wither key"),
        new Rule("f7_terminal", 12, s -> boss(s) && (s.p3().equals("working") && !s.task().isEmpty()
                || s.p3().equals("waiting_gate") && s.gate().equals("closed")),
                s -> s.p3().equals("waiting_gate") ? "Gate: " + s.gate() : label(s.task()) + meters(s, s.taskDistance())),
        new Rule("m7_dragon", 13, s -> boss(s) && !s.dragon().isEmpty(), s -> "Kill the " + label(s.dragon()) + " dragon"),
        new Rule("relic", 14, s -> boss(s) && !s.relic().isEmpty(), s -> "Place the " + label(s.relic()) + " relic"),
        new Rule("livid", 15, s -> boss(s) && !s.livid().isEmpty(), s -> "Hit " + label(s.livid()) + " Livid"),
        new Rule("open_chest", 16, s -> s.stage().equals("done") && s.options().chests() && !s.chest().isEmpty(),
                s -> "Open the " + s.chest() + " chest" + (s.profit() == null || s.profit() == 0 ? ""
                        : " · " + ChestProfitCard.number(s.profit()))));

    static Rule choose(CopilotState s) {
        if (s.dungeon() && !s.ghost()) {
            for (var rule : RULES) if (rule.applies().test(s)) return rule;
        }
        return null;
    }
}
