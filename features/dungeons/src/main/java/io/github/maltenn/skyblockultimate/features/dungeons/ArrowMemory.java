package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/** One fixed-width key and answer per entry. Ignore individual damaged entries. */
final class ArrowMemory {
    /**
     * The one layout in the game whose paths do not decide every arrow. Its middle arrow points up
     * in Odin (BSD-3, 925f0863) and Skyblocker (LGPL-3.0, a82a6ab4).
     */
    static final String TWO_WAYS = "SAA....AAESAA....AAESAA..";

    private final LinkedHashMap<String, String> entries = new LinkedHashMap<>();

    ArrowMemory(String text) {
        for (String entry : text.split(";")) {
            if (entry.length() == 51 && entry.charAt(25) == '=') {
                put(entry.substring(0, 25), entry.substring(26));
            }
        }
    }

    private boolean put(String layout, String answer) {
        if (!layout.contains("S") || !layout.contains("A") || !layout.contains("E")) return false;
        for (int i = 0; i < 25; i++) {
            char kind = layout.charAt(i);
            char value = answer.charAt(i);
            if (kind == 'A') {
                if (!ArrowSolver.cardinal(value - '0')) return false;
            } else if (".SE".indexOf(kind) < 0 || value != '.') return false;
        }
        if (answer.equals(entries.get(layout))) return false;
        entries.putLast(layout, answer);
        if (entries.size() > 32) entries.pollFirstEntry();
        return true;
    }

    boolean remember(ArrowBoard board) {
        char[] answer = ".".repeat(25).toCharArray();
        board.arrows().forEach((i, frame) -> answer[i] = (char) ('0' + frame.rotation()));
        return put(board.layout(), new String(answer));
    }

    ArrowSolver.Result solve(ArrowBoard board) {
        String answer = entries.get(board.layout());
        if (answer == null) {
            var result = ArrowSolver.solve(board);
            if (!board.layout().equals(TWO_WAYS) || !result.targets().containsKey(12)) return result;
            var targets = new TreeMap<>(result.targets());
            targets.put(12, Set.of(7));
            return new ArrowSolver.Result(Collections.unmodifiableMap(targets), true);
        }
        var targets = new TreeMap<Integer, Set<Integer>>();
        board.arrows().keySet().forEach(i -> targets.put(i, Set.of(answer.charAt(i) - '0')));
        return new ArrowSolver.Result(Collections.unmodifiableMap(targets), true);
    }

    String text() {
        var output = new StringJoiner(";");
        entries.forEach((layout, answer) -> output.add(layout + "=" + answer));
        return output.toString();
    }
}
