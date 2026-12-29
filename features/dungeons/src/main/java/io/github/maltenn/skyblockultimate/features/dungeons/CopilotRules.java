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
            String detail = switch (id) {
                case "your_role" -> s.job().job;
                case "boss_step" -> s.bossStep().detail();
                // Where the others are is unknown, only that they are not here.
                case "leaped" -> s.leaped().all() ? "" : "Not here: " + String.join(", ", s.leaped().missing());
                default -> "";
            };
            return new CopilotStep(id, text.apply(s), detail, Tone.NEUTRAL);
        }
    }

    private static boolean clearing(CopilotState s) {
        return s.started() && s.stage().isEmpty();
    }

    private static boolean key(CopilotState s, String step) {
        return clearing(s) && s.options().keys() && s.key().equals(step);
    }

    /** Doors are for whoever rushes. Without a role they are for everyone. */
    private static boolean door(CopilotState s, String step) {
        return key(s, step) && (s.job() == null || s.job().rushes);
    }

    /** Puzzles wait until the rush is over, and for whoever holds Blood until it is done. */
    private static boolean rushing(CopilotState s) {
        return s.job() != null && s.job().rushes && !s.bloodDone()
                && (s.job() == SpeedrunRole.CAMP || s.phase().isEmpty());
    }

    private static boolean role(CopilotState s, String step) {
        return clearing(s) && s.step() != null && s.step().id().equals(step);
    }

    /** More than this many missing secrets are no last errand before the boss. */
    private static final int FEW = 8;

    private static Rule role(String step, int priority) {
        return new Rule(step, priority, s -> role(s, step), s -> s.step().text());
    }

    /** Whoever holds Blood, and anyone whose own job is done. Without a role that is the Mage. */
    private static boolean camps(CopilotState s) {
        if (s.options().everyone()) return true;
        return s.job() == null ? s.role().equals("mage") : s.step() == null;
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

    /** The first puzzle with a name: {@code ???} is a room nobody has entered, and nothing to solve yet. */
    static String named(CopilotState s) {
        for (String name : s.names().split(",")) {
            if (!name.isBlank() && !name.strip().startsWith("?")) return name.strip();
        }
        return "";
    }

    private static String puzzle(CopilotState s) {
        String first = named(s);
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
        new Rule("your_role", 2, s -> !s.started() && s.stage().isEmpty() && s.countdown() && s.job() != null,
                s -> s.job().title),
        new Rule("class_ability", 3, s -> s.started() && !s.stage().equals("done") && !s.ability().isEmpty(), CopilotState::ability),
        // DoorKeys does not expose the stand kind. A nearby door can be a different kind.
        new Rule("pick_up_key", 4, s -> key(s, "pick_up_key"), s -> "Pick up the key"),
        role("role_leap", 5),
        role("role_door", 6),
        new Rule("open_blood_door", 7, s -> door(s, "open_blood_door"),
                s -> "Open the Blood door" + meters(s, s.door().equals("blood") ? s.distance() : null)),
        new Rule("open_wither_door", 8, s -> door(s, "open_wither_door"),
                s -> "Open the Wither door" + meters(s, s.door().equals("wither") ? s.distance() : null)),
        new Rule("kill_blood", 9, s -> clearing(s) && !s.bloodDone() && s.phase().equals("spawned")
                && s.left() != null && s.left() > 0 && camps(s),
                s -> "Clear Blood · " + s.left() + " left"),
        new Rule("back_to_blood", 10, s -> clearing(s) && !s.bloodDone() && s.phase().equals("spawned") && s.left() == null
                && (s.alone() || camps(s)) && !role(s, "role_blood"), s -> "Back to Blood, the mobs are out"),
        role("role_rush", 10),
        role("role_camp", 11),
        // The Watcher talks while the first four are alive (ADG Mage guide).
        new Rule("camp_wait", 12, s -> clearing(s) && !s.bloodDone() && s.job() == SpeedrunRole.CAMP && s.step() == null
                && s.phase().equals("spawning") && s.summons() < 4, s -> "Let 4 spawn first · " + s.summons() + "/4"),
        role("role_clear", 13),
        role("role_secrets", 14),
        role("role_blood", 15),
        new Rule("solve_puzzle", 16, s -> clearing(s) && s.options().puzzles() && !rushing(s)
                && s.puzzles() != null && s.puzzles() > 0 && !named(s).isEmpty(), CopilotRules::puzzle),
        new Rule("find_secrets", 17, s -> prepare(s) && s.secrets() != null && s.secrets() > 0 && s.secrets() <= FEW,
                s -> more("Find", s.secrets(), "secret")),
        new Rule("kill_crypts", 18, s -> prepare(s) && s.crypts() != null && s.crypts() < 5,
                s -> more("Kill", 5 - s.crypts(), "crypt")),
        new Rule("kill_mimic", 19, s -> prepare(s) && Set.of("F6", "F7", "M6", "M7").contains(s.floor())
                && s.mimic().equals("open"), s -> "Find the Mimic"),
        new Rule("enter_boss", 20, CopilotRules::beforeBoss, s -> "Enter the boss"),
        new Rule("find_key", 21, s -> door(s, "find_key") && !s.bloodDone(), s -> "Find the Wither key"),
        new Rule("leaped", 22, s -> boss(s) && s.leaped() != null, s -> "Leaped to you " + s.leaped().here().size() + "/"
                + (s.leaped().here().size() + s.leaped().missing().size())),
        new Rule("your_terminal", 23, s -> boss(s) && s.p3().equals("working") && s.mine() != null,
                s -> "Yours: " + s.mine().name() + meters(s, s.mine().distance())),
        new Rule("f7_terminal", 24, s -> boss(s) && (s.p3().equals("working") && !s.task().isEmpty()
                || s.p3().equals("waiting_gate") && s.gate().equals("closed")),
                s -> s.p3().equals("waiting_gate") ? "Gate opening" : label(s.task()) + meters(s, s.taskDistance())),
        new Rule("m7_dragon", 25, s -> boss(s) && !s.dragon().isEmpty(), s -> "Kill the " + label(s.dragon()) + " dragon"),
        new Rule("relic", 26, s -> boss(s) && !s.relic().isEmpty(), s -> "Place the " + label(s.relic()) + " relic"),
        new Rule("livid", 27, s -> boss(s) && !s.livid().isEmpty(), s -> "Hit " + label(s.livid()) + " Livid"),
        new Rule("boss_job", 28, s -> boss(s) && !s.bossJob().isEmpty(), CopilotState::bossJob),
        new Rule("boss_step", 29, s -> boss(s) && s.bossStep() != null, s -> s.bossStep().text()),
        new Rule("open_chest", 30, s -> s.stage().equals("done") && s.options().chests() && !s.chest().isEmpty(),
                s -> "Open the " + s.chest() + " chest" + (s.profit() == null || s.profit() == 0 ? ""
                        : " · " + ChestProfitCard.number(s.profit()) + " profit")));

    static Rule choose(CopilotState s) {
        for (var rule : rules(s)) if (rule.applies().test(s)) return rule;
        return null;
    }

    /** A dead player only hears how to come back. */
    private static List<Rule> rules(CopilotState s) {
        return !s.dungeon() ? List.of() : !s.ghost() ? RULES : s.back() != null ? WayBack.RULES : List.of();
    }

    static boolean holds(Rule rule, CopilotState s) {
        return rules(s).contains(rule) && rule.applies().test(s);
    }
}
