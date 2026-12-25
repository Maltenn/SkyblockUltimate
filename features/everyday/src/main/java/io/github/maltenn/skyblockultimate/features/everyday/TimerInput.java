package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** One typed timer command: an action, a slot name and a length, each of them optional. */
record TimerInput(Action action, String slot, long seconds) {
    enum Action { LIST, START, TOGGLE, FINISH, RESET, LAP }

    static final long NONE = 0;
    private static final long MOST = 86400;
    private static final Pattern CLOCK = Pattern.compile("(?:(\\d{1,2}):)?(\\d{1,3}):([0-5]\\d)");
    private static final Pattern UNITS = Pattern.compile("(?=\\d)(?:(\\d{1,2})h)?(?:(\\d{1,4})m)?(?:(\\d{1,5})s)?");
    private static final String USE = "Use /sbu timer start, pause, lap, finish or reset, then a, b, c or a name, then 4m";

    /** @param names what the player calls the slots, so a name may contain spaces or look like a length */
    static TimerInput parse(String text, List<String> names) {
        if (text.isEmpty() || text.equalsIgnoreCase("list")) return new TimerInput(Action.LIST, "", NONE);
        String[] words = text.strip().split("\\s+", 2);
        Action action = switch (words[0].toLowerCase(Locale.ROOT)) {
            case "start" -> Action.START;
            case "pause", "resume", "toggle" -> Action.TOGGLE;
            case "finish", "stop" -> Action.FINISH;
            case "reset" -> Action.RESET;
            case "lap", "split" -> Action.LAP;
            default -> null;
        };
        String rest = action == null ? text.strip() : words.length == 1 ? "" : words[1];
        if (action == null) action = Action.START;
        if (names.stream().anyMatch(rest::equalsIgnoreCase)) return new TimerInput(action, rest, NONE);
        int split = rest.lastIndexOf(' ');
        long seconds = seconds(rest.substring(split + 1));
        String slot = seconds == NONE ? rest : rest.substring(0, Math.max(0, split)).strip();
        if (seconds != NONE && action != Action.START) throw new IllegalArgumentException(USE);
        if (!slot.isEmpty() && names.stream().noneMatch(slot::equalsIgnoreCase)) {
            throw new IllegalArgumentException("No timer called \"" + slot + "\". " + USE);
        }
        return new TimerInput(action, slot, seconds);
    }

    /** {@code 90s}, {@code 4m}, {@code 1h30m}, {@code 4:00} or {@code 1:02:03}; {@link #NONE} when it is none. */
    static long seconds(String text) {
        String word = text.toLowerCase(Locale.ROOT);
        var match = CLOCK.matcher(word);
        if (!match.matches() && !(match = UNITS.matcher(word)).matches()) return NONE;
        long seconds = part(match.group(1)) * 3600 + part(match.group(2)) * 60 + part(match.group(3));
        if (seconds < 1 || seconds > MOST) throw new IllegalArgumentException("A timer runs from 1s to 24h");
        return seconds;
    }

    private static long part(String digits) {
        return digits == null ? 0 : Long.parseLong(digits);
    }
}
