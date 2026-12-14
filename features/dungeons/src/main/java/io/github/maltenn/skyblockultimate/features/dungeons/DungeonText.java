package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a dungeon run from the sidebar and the tab list. The dungeon tab list is not recorded yet,
 * so every line is searched rather than trusting how it splits into widgets. Wording from the wiki
 * and the reference mods, unverified (docs/dungeons.md).
 */
final class DungeonText {
    static final Pattern FLOOR = Pattern.compile("The Catacombs \\((?<floor>E|F[1-7]|M[1-7])\\)");
    static final Pattern TIME = Pattern.compile(
            "Time Elapsed: ?(?:(?<h>\\d+)h ?)?(?:(?<m>\\d+)m ?)?(?:(?<s>\\d+)s)?");
    static final Pattern CLEARED = Pattern.compile("Cleared: ?(?<pct>\\d+)%(?: ?\\((?<score>\\d+)\\))?");
    static final Pattern SECRETS_PCT = Pattern.compile("Secrets Found: ?(?<pct>[\\d.]+)%");
    static final Pattern SECRETS = Pattern.compile("Secrets Found: ?(?<n>\\d+)$");
    static final Pattern CRYPTS = Pattern.compile("Crypts: ?(?<n>\\d+)");
    static final Pattern DEATHS = Pattern.compile("(?:Team )?Deaths: ?\\(?(?<n>\\d+)\\)?");
    static final Pattern ROOMS = Pattern.compile("Completed Rooms: ?(?<n>\\d+)");
    static final Pattern PUZZLE = Pattern.compile("^(?<name>[A-Za-z?][A-Za-z ?']*?): ?\\[(?<state>[✔✖✦])\\]");

    private DungeonText() {
    }

    /** Every tab line, widget headers included, stripped. */
    static List<String> lines(TabList tab) {
        List<String> out = new ArrayList<>();
        tab.players().forEach(p -> out.add(p.strip()));
        for (TabWidget w : tab.widgets()) {
            out.add(w.header().strip());
            w.lines().forEach(l -> out.add(l.strip()));
        }
        tab.footer().forEach(l -> out.add(l.strip()));
        return out;
    }

    static List<String> lines(Sidebar sidebar) {
        return sidebar.lines().stream().map(String::strip).toList();
    }

    static Optional<Matcher> find(List<String> lines, Pattern pattern) {
        for (String line : lines) {
            Matcher m = pattern.matcher(line);
            if (m.find()) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    static Optional<String> floor(List<String> sidebar) {
        return find(sidebar, FLOOR).map(m -> m.group("floor"));
    }

    static OptionalLong seconds(List<String> sidebar) {
        Optional<Matcher> m = find(sidebar, TIME);
        if (m.isEmpty() || (m.get().group("h") == null && m.get().group("m") == null && m.get().group("s") == null)) {
            return OptionalLong.empty();
        }
        Matcher t = m.get();
        return OptionalLong.of(part(t, "h") * 3600 + part(t, "m") * 60 + part(t, "s"));
    }

    private static long part(Matcher m, String group) {
        return m.group(group) == null ? 0 : Long.parseLong(m.group(group));
    }

    static OptionalInt integer(List<String> lines, Pattern pattern) {
        return find(lines, pattern).map(m -> OptionalInt.of(Integer.parseInt(m.group("n")))).orElse(OptionalInt.empty());
    }

    static OptionalDouble percent(List<String> lines, Pattern pattern) {
        return find(lines, pattern).map(m -> OptionalDouble.of(Double.parseDouble(m.group("pct"))))
                .orElse(OptionalDouble.empty());
    }

    /** Puzzle lines such as {@code Water Board: [✔]}: solved, failed, or not done yet. */
    record Puzzles(int solved, int failed, int open) {
        static final Puzzles NONE = new Puzzles(0, 0, 0);
    }

    static Puzzles puzzles(List<String> tab) {
        int solved = 0;
        int failed = 0;
        int open = 0;
        for (String line : tab) {
            Matcher m = PUZZLE.matcher(line);
            if (m.find()) {
                switch (m.group("state")) {
                    case "✔" -> solved++;
                    case "✖" -> failed++;
                    default -> open++;
                }
            }
        }
        return new Puzzles(solved, failed, open);
    }
}
