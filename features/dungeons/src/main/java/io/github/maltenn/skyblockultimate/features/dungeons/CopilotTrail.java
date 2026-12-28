package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Map;
import java.util.function.Predicate;

/** The step before this one, once it is certain that it is done, and the one that comes after. */
final class CopilotTrail {
    /** What proves a step done. One that only stopped to fit, such as a key out of sight, is not in here. */
    private static final Map<String, Predicate<CopilotState>> PROOF = Map.ofEntries(
            Map.entry("ready_up", s -> s.ready() || s.started()),
            Map.entry("your_role", CopilotState::started),
            Map.entry("pick_up_key", s -> s.witherKeys() != null && s.witherKeys() > 0 || Boolean.TRUE.equals(s.bloodKey())),
            Map.entry("open_wither_door", s -> s.witherKeys() != null && s.witherKeys() == 0),
            Map.entry("open_blood_door", s -> !s.phase().isEmpty() || Boolean.TRUE.equals(s.mapBlood())),
            Map.entry("kill_blood", CopilotState::bloodDone),
            Map.entry("role_camp", CopilotState::bloodDone),
            Map.entry("role_blood", CopilotState::bloodDone),
            Map.entry("find_secrets", s -> s.secrets() != null && s.secrets() == 0),
            Map.entry("kill_crypts", s -> s.crypts() != null && s.crypts() >= 5),
            Map.entry("kill_mimic", s -> s.mimic().equals("killed") || s.mimic().equals("dead")),
            Map.entry("enter_boss", s -> s.stage().equals("boss")),
            Map.entry("relic", s -> s.relic().isEmpty()));

    private CopilotRules.Rule last;
    private String text = "", puzzle = "", done = "";
    private Long failed;

    /** @param failed puzzles lost so far, null while unknown */
    void update(CopilotRules.Rule now, CopilotState s, Long failed) {
        if (s.ghost()) {
            clear();
            return;
        }
        String next = now == null ? "" : CopilotView.words(now.text().apply(s));
        String named = now != null && now.id().equals("solve_puzzle") ? CopilotRules.named(s) : "";
        if (last != null && (now != last || !named.equals(puzzle))) {
            boolean solved = !puzzle.isEmpty() && !s.names().contains(puzzle) && failed != null && failed.equals(this.failed);
            var proof = PROOF.get(last.id());
            done = solved ? "Solve " + puzzle : proof != null && proof.test(s) ? past(text) : "";
        }
        last = now;
        text = next;
        puzzle = named;
        this.failed = failed;
    }

    /** "Kill 2 more crypts" is over: "Kill crypts". */
    static String past(String text) {
        return text.replaceFirst("\\d+ more (\\w+?)s?$", "$1s");
    }

    void clear() {
        last = null;
        text = puzzle = done = "";
        failed = null;
    }

    String done() { return done; }

    /** What follows for certain, or the next thing that already applies; empty while nobody can say. */
    static String coming(CopilotRules.Rule now, CopilotState s) {
        if (s.ghost()) return "";
        String fixed = switch (now.id()) {
            case "pick_up_key" -> "Open the door";
            case "find_key" -> "Open the Wither door";
            case "open_blood_door" -> "Clear Blood";
            default -> "";
        };
        if (!fixed.isEmpty()) return fixed;
        for (var rule : CopilotRules.RULES) {
            if (rule.priority() > now.priority() && rule.applies().test(s)) return CopilotView.words(rule.text().apply(s));
        }
        return "";
    }
}
