package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * When a reminder is due and what it says, as typed: {@code 1h30m check the forge}, {@code tomorrow 8am dailies}.
 *
 * @param length typed as a length, not as a time of day
 */
record ReminderTime(Instant due, boolean length, String text) {
    static final Duration MOST = Duration.ofDays(30);
    private static final String USE = "Start with 30m, 1h30m, 20:00 or tomorrow 8am";
    private static final Pattern LENGTH = Pattern.compile(
            "(?=\\d)(?:(\\d{1,3})d(?:ays?)?)?(?:(\\d{1,3})h(?:rs?|ours?)?)?(?:(\\d{1,5})m(?:in(?:ute)?s?)?)?"
                    + "(?:(\\d{1,6})s(?:ec(?:ond)?s?)?)?");
    private static final Pattern CLOCK = Pattern.compile("(\\d{1,2}):(\\d{2})(am|pm)?|(\\d{1,2})(am|pm)");

    /** @throws IllegalArgumentException with a line for the player when the input does not start with a time */
    static ReminderTime parse(String input, Instant now, ZoneId zone) {
        List<String> words = Arrays.asList(input.strip().split("\\s+"));
        int at = 0;
        if (word(words, at).equals("me")) at++;
        if (word(words, at).equals("in")) at++;
        var length = lead(words, at);
        if (length.words > 0) return in(length.sum, now, rest(words, at + length.words));

        boolean tomorrow = word(words, at).equals("tomorrow");
        if (tomorrow) at++;
        if (word(words, at).equals("at")) at++;
        String half = word(words, at + 1);
        boolean apart = half.equals("am") || half.equals("pm");
        var clock = clock(word(words, at) + (apart ? half : ""));
        if (clock.isEmpty()) throw new IllegalArgumentException(USE);
        at += apart ? 2 : 1;
        if (!tomorrow && word(words, at).equals("tomorrow")) {
            tomorrow = true;
            at++;
        }
        var today = now.atZone(zone).toLocalDate();
        var first = today.plusDays(tomorrow ? 1 : 0).atTime(clock.get()).atZone(zone);
        var due = first.toInstant();
        // The night the clock goes back has this hour twice.
        if (!due.isAfter(now)) due = first.withLaterOffsetAtOverlap().toInstant();
        if (!due.isAfter(now)) due = today.plusDays(1).atTime(clock.get()).atZone(zone).toInstant();
        return new ReminderTime(due, false, rest(words, at));
    }

    private record Lead(Duration sum, int words) {}

    /** What was typed after {@code every}, or null when it does not repeat. */
    static String repeated(String input) {
        String[] words = input.strip().split("\\s+", 2);
        return words.length == 2 && words[0].equalsIgnoreCase("every") ? words[1] : null;
    }

    /** Seconds from one time to the next for something typed with {@code every}. A time of day comes daily. */
    long every(Instant now) {
        long every = length ? Duration.between(now, due).toSeconds() : 86_400;
        if (every < 60) throw new IllegalArgumentException("At most once a minute");
        return every;
    }

    /** The lengths that stand at a place, such as {@code 1h 30 minutes}. */
    private static Lead lead(List<String> words, int from) {
        var sum = Duration.ZERO;
        int at = from;
        while (true) {
            boolean apart = word(words, at).matches("\\d+"); // "30 minutes"
            var part = length(word(words, at) + (apart ? word(words, at + 1) : ""));
            if (part.isEmpty()) return new Lead(sum, at - from);
            sum = sum.plus(part.get());
            at += apart ? 2 : 1;
        }
    }

    static ReminderTime in(Duration length, Instant now, String text) {
        if (length.compareTo(MOST) > 0) throw new IllegalArgumentException("At most 30 days ahead");
        return new ReminderTime(now.plus(length), true, text);
    }

    /** {@code 90s}, {@code 30min}, {@code 1d12h}; empty when the word is no length. */
    static Optional<Duration> length(String word) {
        var match = LENGTH.matcher(word.toLowerCase(Locale.ROOT));
        if (!match.matches()) return Optional.empty();
        long seconds = part(match.group(1)) * 86400 + part(match.group(2)) * 3600 + part(match.group(3)) * 60
                + part(match.group(4));
        return seconds == 0 ? Optional.empty() : Optional.of(Duration.ofSeconds(seconds));
    }

    private static Optional<LocalTime> clock(String word) {
        var match = CLOCK.matcher(word);
        if (!match.matches()) return Optional.empty();
        boolean minutes = match.group(1) != null;
        int hour = Integer.parseInt(minutes ? match.group(1) : match.group(4));
        int minute = minutes ? Integer.parseInt(match.group(2)) : 0;
        String half = minutes ? match.group(3) : match.group(5);
        if (half != null) {
            if (hour < 1 || hour > 12) return Optional.empty();
            hour = hour % 12 + (half.equals("pm") ? 12 : 0);
        }
        return hour > 23 || minute > 59 ? Optional.empty() : Optional.of(LocalTime.of(hour, minute));
    }

    private static long part(String digits) {
        return digits == null ? 0 : Long.parseLong(digits);
    }

    private static String word(List<String> words, int at) {
        return at < words.size() ? words.get(at).toLowerCase(Locale.ROOT) : "";
    }

    private static String rest(List<String> words, int at) {
        return String.join(" ", words.subList(Math.min(at, words.size()), words.size()));
    }
}
