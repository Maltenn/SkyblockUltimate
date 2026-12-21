package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;

/** Reads the sidebar and all tab lines, including widget headers. */
final class DungeonText {
    /** Source: SkyHanni DungeonApi.kt, Odin DungeonListener.kt; OBSERVED */
    static final TextPattern FLOOR = TextPattern.of("sidebar.dungeon.floor",
            "[ ⏣\uE067]*The Catacombs \\((?<floor>E|F[1-7]|M[1-7])\\)",
            " ⏣ The Catacombs (F7)", " \uE067 The Catacombs (F7)", "The Catacombs (E)",
            " ⏣ The Catacombs (M7)");
    /** Source: SkyHanni DungeonApi.kt; OBSERVED */
    static final TextPattern TIME = TextPattern.of("sidebar.dungeon.time",
            "Time Elapsed: ?(?:(?<d>\\d+)d ?)?(?:(?<h>\\d+)h ?)?(?:(?<m>\\d+)m ?)?(?:(?<s>\\d+)s)?",
            "Time Elapsed: 01m 17s", "Time Elapsed: 14s", "Time Elapsed: 48s");
    /** Source: SkyHanni ScoreboardPattern.kt, Odin DungeonListener.kt; OBSERVED */
    static final TextPattern CLEARED = TextPattern.of("sidebar.dungeon.cleared",
            "Cleared: ?(?<pct>\\d+(?:[.,]\\d+)?)%(?: ?\\((?<score>\\d[\\d,.]*)\\))?",
            "Cleared: 90% (275)", "Cleared: 99.5%");
    /** Source: Skyblocker DungeonScore.java, Odin DungeonListener.kt; OBSERVED */
    static final TextPattern SECRETS_PCT = TextPattern.of("tab.dungeon.secrets_pct",
            "Secrets Found: ?(?<pct>\\d+(?:[.,]\\d+)?)%",
            "Secrets Found: 0%", "Secrets Found: 12.5%");
    /** Source: Skyblocker DungeonsTabPlaceholder.java, Odin DungeonListener.kt; OBSERVED */
    static final TextPattern SECRETS = TextPattern.of("tab.dungeon.secrets",
            "Secrets Found: ?(?<n>\\d+)$",
            "Secrets Found: 0");
    /** Source: Skyblocker DungeonScore.java; OBSERVED */
    static final TextPattern CRYPTS = TextPattern.of("tab.dungeon.crypts",
            "Crypts: ?(?<n>\\d+)",
            "Crypts: 0");
    /** Source: Skyblocker DungeonDeathWidget.java and DungeonsTabPlaceholder.java, Odin DungeonListener.kt; OBSERVED */
    static final TextPattern DEATHS = TextPattern.of("tab.dungeon.deaths",
            "(?:Team )?Deaths: ?\\(?(?<n>\\d+)\\)?",
            "Team Deaths: 0", "Team Deaths: 2");
    /** Source: Skyblocker DungeonScore.java; OBSERVED */
    static final TextPattern ROOMS = TextPattern.of("tab.dungeon.rooms",
            "Completed Rooms: ?(?<n>\\d+)",
            "Completed Rooms: 0");
    /** Source: Skyblocker DungeonScore.java, Odin DungeonListener.kt and DungeonEnums.kt; OBSERVED */
    static final TextPattern PUZZLE = TextPattern.of("tab.dungeon.puzzle",
            "^(?<name>[A-Za-z?][A-Za-z ?'-]*?): ?\\[(?<state>[✔✖✦])\\](?: \\(\\w*\\))?",
            "Tic Tac Toe: [✦]", "Water Board: [✔] (Alex)", "???: [✖]", "???: [✦]",
            "Higher Or Lower: [✔] (Player_1)", "Ice Path: [✖]");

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

    static Optional<Matcher> find(List<String> lines, TextPattern pattern) {
        for (String line : lines) {
            Matcher m = pattern.compiled().matcher(line);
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
        if (m.isEmpty() || (m.get().group("d") == null && m.get().group("h") == null && m.get().group("m") == null && m.get().group("s") == null)) {
            return OptionalLong.empty();
        }
        Matcher t = m.get();
        return OptionalLong.of(part(t, "d") * 86400 + part(t, "h") * 3600 + part(t, "m") * 60 + part(t, "s"));
    }

    private static long part(Matcher m, String group) {
        return m.group(group) == null ? 0 : Long.parseLong(m.group(group));
    }

    static OptionalInt integer(List<String> lines, TextPattern pattern) {
        return find(lines, pattern).map(m -> OptionalInt.of(Integer.parseInt(m.group("n")))).orElse(OptionalInt.empty());
    }

    static OptionalDouble percent(List<String> lines, TextPattern pattern) {
        return find(lines, pattern).map(m -> OptionalDouble.of(Double.parseDouble(m.group("pct").replace(',', '.'))))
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
            Matcher m = PUZZLE.compiled().matcher(line);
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
