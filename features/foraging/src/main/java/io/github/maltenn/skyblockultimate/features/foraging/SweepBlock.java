package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class SweepBlock {
    static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?";
    /** Source: SkyHanni CompactSweepDetails.kt, Skyblocker SweepDetailsListener.java; OBSERVED */
    static final TextPattern HEADER = TextPattern.anchored("chat.foraging.sweep_details", "Sweep Details",
            "^\\s*Sweep Details:\\s*[∮\uE023]?\\s*(?<sweep>" + NUMBER + ")\\s*[∮\uE023]?\\s*Sweep\\s*$",
            "Sweep Details: 142.5∮ Sweep", "Sweep Details: 1,204∮ Sweep", "Sweep Details: 88 Sweep",
            "Sweep Details: 442∮ Sweep",
            "Sweep Details: 442.76∮ Sweep",
            "Sweep Details: 451.65∮ Sweep",
            "Sweep Details: 430.65∮ Sweep",
            "Sweep Details: 34,442.2∮ Sweep",
            "Sweep Details: 442\uE023 Sweep",
            // Live recording 2026-12-14 (Galatea), the private-use Sweep glyph U+E023.
            "Sweep Details: 652.1\uE023 Sweep", "Sweep Details: 573.97\uE023 Sweep");
    /** Source: SkyHanni CompactSweepDetails.kt; OBSERVED */
    static final TextPattern TREE = TextPattern.anchored("chat.foraging.sweep_tree", "Toughness",
            "^\\s*(?<tree>[A-Za-z][A-Za-z0-9 _\u2019'-]*?) +Tree +Toughness:\\s*(?<hard>" + NUMBER
                    + ")\\s+(?<logs>" + NUMBER + ")\\s+Logs?\\s*$",
            "  Fig Tree Toughness: 7 12.84 Logs", "  Mangrove Tree Toughness: 50 6.95 Logs",
            "  Oak Tree Toughness: 0 35 Logs",
            "  Fig Tree Toughness: 3.5 18.13 Logs",
            "  Fig Tree Toughness: 3.5 18.19 Logs",
            "  Fig Tree Toughness: 3.5 18.04 Logs",
            "  Fig Tree Toughness: 3.5 18 Logs",
            "  Dark Oak Tree Toughness: 0 35 Logs");
    /** Source: SkyHanni CompactSweepDetails.kt; OBSERVED */
    static final TextPattern PENALTY = TextPattern.anchored("chat.foraging.sweep_penalty", "% Sweep",
            "^\\s*(?<reason>[A-Za-z][^:]{0,59}):\\s*[-−](?<percent>" + NUMBER
                    + ")% Sweep\\s+(?<logs>" + NUMBER + ")\\s+Logs?(?:\\s+(?<tip>.*))?$",
            "  Axe throw: -50% Sweep 6.42 Logs", "  Wrong Style: -50% Sweep 3.47 Logs Cut the trunk first!",
            "  Wrong Style: -50% Sweep 1.2 Logs Cut the branches and the trunk first!",
            "  Axe throw: -50% Sweep 9.02 Logs",
            "  Wrong Style: -50% Sweep 9.1 Logs Cut the trunk first!!",
            "  Wrong Style: -50% Sweep 4.51 Logs Cut the trunk first!!",
            "  Wrong Style: -50% Sweep 2.38 Logs Cut branches and trunk first!!");
    static final List<TextPattern> CHAT = List.of(HEADER, TREE, PENALTY);

    private double sweep;
    private long at;
    private long last;
    private boolean open;
    private String tree;
    private String tip;
    private Double hard;
    private Double base;
    private Double logs;
    private final List<SweepSwing.Penalty> penalties = new ArrayList<>();

    static double number(String text) {
        double value = Double.parseDouble(text.replace(",", ""));
        if (!Double.isFinite(value)) throw new NumberFormatException();
        return value;
    }

    Optional<SweepSwing> accept(String line, long now) {
        for (var pattern : CHAT) {
            var match = pattern.compiled().matcher(line);
            if (match.matches()) return accept(new TextMatch(pattern, line, match), now);
        }
        return unrelated(now);
    }

    Optional<SweepSwing> accept(TextMatch match, long now) {
        if (match.pattern() == HEADER) {
            double reading;
            try {
                reading = number(match.group("sweep"));
            } catch (NumberFormatException ignored) {
                return unrelated(now);
            }
            var previous = close();
            open = true;
            sweep = reading;
            at = last = now;
            tree = "unknown";
            tip = "";
            base = hard = logs = null;
            penalties.clear();
            return previous;
        }
        if (!open || now - last >= 1000) return close();
        try {
            double result = number(match.group("logs"));
            if (match.pattern() == TREE) {
                hard = number(match.group("hard"));
                tree = match.group("tree").strip().toLowerCase(Locale.ROOT).replaceAll(" +", "_");
                base = result;
            } else {
                String reason = switch (match.group("reason").strip().toLowerCase(Locale.ROOT)) {
                    case "axe throw" -> "throw";
                    case "wrong style" -> "style";
                    default -> match.group("reason").strip().toLowerCase(Locale.ROOT);
                };
                penalties.add(new SweepSwing.Penalty(reason, -number(match.group("percent")), result));
                if (match.group("tip") != null) tip = match.group("tip").strip();
            }
            logs = result;
            last = now;
            return Optional.empty();
        } catch (NumberFormatException ignored) {
            return unrelated(now);
        }
    }

    Optional<SweepSwing> unrelated(long now) {
        return logs != null ? close() : expire(now);
    }

    Optional<SweepSwing> expire(long now) {
        return open && now - last >= 1000 ? close() : Optional.empty();
    }

    private Optional<SweepSwing> close() {
        if (!open) return Optional.empty();
        open = false;
        return Optional.of(new SweepSwing(sweep, tree, hard, base, logs, penalties, tip, at));
    }
}
