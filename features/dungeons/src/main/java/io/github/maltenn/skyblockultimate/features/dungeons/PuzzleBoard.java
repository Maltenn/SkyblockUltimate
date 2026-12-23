package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

final class PuzzleBoard {
    private PuzzleBoard() {}

    static List<PuzzleEntry> read(List<String> lines) {
        var entries = new ArrayList<PuzzleEntry>();
        var occurrences = new HashMap<String, Integer>();
        var seen = new HashSet<String>();
        var section = new HashMap<String, Integer>();
        var counts = new LineMatcher(PuzzlePatterns.COUNT);
        var states = new LineMatcher(PuzzlePatterns.STATUS);
        for (String line : lines) {
            if (line == null) continue;
            if (!line.contains("[")) {
                if (counts.matches(line.strip())) section.clear();
                continue;
            }
            var row = states.of(line.strip());
            if (row == null) continue;
            String name = row.group("name").strip();
            // Identical unrevealed rooms are common. Named rows can be mirrored in two tab sections.
            int copy = name.equals("???") ? section.merge(line.strip(), 1, Integer::sum) : 1;
            if (!seen.add(line.strip() + "#" + copy)) continue;
            String base = PuzzleNaming.key(name);
            int index = occurrences.merge(base, 1, Integer::sum);
            var state = switch (row.group("glyph")) {
                case "✦" -> PuzzleEntry.State.OPEN;
                case "✔" -> PuzzleEntry.State.SOLVED;
                case "✖" -> PuzzleEntry.State.FAILED;
                default -> PuzzleEntry.State.UNKNOWN;
            };
            entries.add(new PuzzleEntry(name, index == 1 ? base : base + "#" + index,
                    state, Objects.requireNonNullElse(row.group("player"), ""), 0, 0));
        }
        return entries;
    }

    static OptionalInt declared(List<String> lines) {
        var counts = new LineMatcher(PuzzlePatterns.COUNT);
        for (String line : lines) {
            if (line == null) continue;
            var header = counts.of(line.strip());
            if (header != null) {
                try {
                    return OptionalInt.of(Integer.parseInt(header.group("count")));
                } catch (NumberFormatException ignored) {
                    // Malformed count. Keep looking for a usable header.
                }
            }
        }
        return OptionalInt.empty();
    }
}
