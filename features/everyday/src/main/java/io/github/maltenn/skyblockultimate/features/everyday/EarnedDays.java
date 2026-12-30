package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.TreeMap;

/** What each of the last days earned and what earned the most, saved as one line per day. Days without coins are not kept. */
final class EarnedDays {
    static final int KEPT = 60;
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private record Day(long coins, String most) {}

    private final TreeMap<LocalDate, Day> days = new TreeMap<>();
    private String text;

    private EarnedDays(String text) {
        this.text = text;
        for (String line : text.split("\n")) {
            String[] parts = line.split(" ", 3);
            if (parts.length < 2) continue;
            try {
                days.put(LocalDate.parse(parts[0]), new Day(Long.parseLong(parts[1]), parts.length > 2 ? parts[2] : ""));
            } catch (DateTimeException | NumberFormatException damaged) {
                // A damaged line is dropped, the rest stays.
            }
        }
    }

    static EarnedDays read(EarnedDays before, String text) {
        return before != null && before.text.equals(text) ? before : new EarnedDays(text);
    }

    /** @return whether there is something new to save */
    boolean today(LocalDate day, long coins, String most) {
        // The clock or the time zone went back: the counters start again, what the day had already earned stays.
        Day kept = days.get(day);
        if (kept != null && kept.coins >= coins && days.higherKey(day) != null) return false;
        var now = new Day(coins, most);
        if (coins == 0 ? days.remove(day) == null : now.equals(days.put(day, now))) return false;
        while (days.size() > KEPT) days.pollFirstEntry();
        return true;
    }

    String save() {
        var lines = new ArrayList<String>();
        days.forEach((day, earned) -> lines.add((day + " " + earned.coins + " " + earned.most).strip()));
        return text = String.join("\n", lines);
    }

    Optional<Long> on(LocalDate day) {
        return Optional.ofNullable(days.get(day)).map(Day::coins);
    }

    /** Per day with earnings, today left out as it is not over. */
    Optional<Long> average(LocalDate today) {
        var sum = days.headMap(today).values().stream().mapToLong(Day::coins).average();
        return sum.isPresent() ? Optional.of(Math.round(sum.getAsDouble())) : Optional.empty();
    }

    Optional<Long> best(LocalDate today) {
        OptionalLong best = days.headMap(today, true).values().stream().mapToLong(Day::coins).max();
        return best.isPresent() ? Optional.of(best.getAsLong()) : Optional.empty();
    }

    /** The last days before today that earned something, newest first. */
    List<Earnings.Row> past(LocalDate today, int most) {
        return days.headMap(today, false).descendingMap().entrySet().stream().limit(most)
                .map(e -> new Earnings.Row(name(e.getKey(), today), e.getValue().coins)).toList();
    }

    private static String name(LocalDate day, LocalDate today) {
        return day.equals(today) ? "Today" : day.plusDays(1).equals(today) ? "Yesterday" : NAME.format(day);
    }

    /** {@code Dec 30} */
    static String name(LocalDate day) {
        return NAME.format(day);
    }

    String say(LocalDate today) {
        if (days.isEmpty()) return "No days kept yet";
        var out = new StringBuilder("Earned by day:");
        days.descendingMap().entrySet().stream().limit(14).forEach(e -> out.append('\n').append(name(e.getKey(), today))
                .append(" · ").append(Format.shortNumber(e.getValue().coins))
                .append(e.getValue().most.isEmpty() ? "" : " · most from " + e.getValue().most));
        average(today).ifPresent(coins -> out.append("\nAverage ").append(Format.shortNumber(coins)));
        return out.toString();
    }
}
