package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

/** The saved reminders, soonest first. Saved as one line each: id, due second, flags, text. */
final class ReminderBook {
    static final int MOST = 30;
    static final int LONGEST = 80;

    /**
     * @param told once told it stays due, also when the PC clock is set back
     * @param length typed as a length, not as a time of day
     */
    record Reminder(long id, Instant due, boolean told, boolean length, String text) {
        boolean isDue(Instant now) {
            return told || !due.isAfter(now);
        }

        private int flags() {
            return (told ? 1 : 0) + (length ? 2 : 0);
        }
    }

    private final List<Reminder> all = new ArrayList<>();

    ReminderBook(String saved) {
        for (String line : saved.split("\n")) {
            String[] parts = line.split(" ", 4);
            if (parts.length < 4 || parts[3].isBlank() || all.size() >= MOST) continue;
            try {
                long id = Long.parseLong(parts[0]);
                if (find(id).isPresent()) continue;
                int flags = Integer.parseInt(parts[2]);
                all.add(new Reminder(id, Instant.ofEpochSecond(Long.parseLong(parts[1])), (flags & 1) != 0,
                        (flags & 2) != 0, cut(parts[3])));
            } catch (NumberFormatException | java.time.DateTimeException damaged) {
                // A damaged line is dropped, the rest stays.
            }
        }
        sort();
    }

    String save() {
        var text = new StringBuilder();
        for (Reminder r : all) {
            if (!text.isEmpty()) text.append('\n');
            text.append(r.id).append(' ').append(r.due.getEpochSecond()).append(' ').append(r.flags())
                    .append(' ').append(r.text);
        }
        return text.toString();
    }

    List<Reminder> all() {
        return List.copyOf(all);
    }

    List<Reminder> due(Instant now) {
        return all.stream().filter(r -> r.isDue(now)).toList();
    }

    Optional<Reminder> next(Instant now) {
        return all.stream().filter(r -> !r.isDue(now)).findFirst();
    }

    Optional<Reminder> find(long id) {
        return all.stream().filter(r -> r.id == id).findFirst();
    }

    Reminder add(ReminderTime when, String text) {
        if (all.size() >= MOST) throw new IllegalArgumentException("At most " + MOST + " reminders. Remove one first");
        long id = all.stream().mapToLong(Reminder::id).max().orElse(0) + 1;
        var added = new Reminder(id, when.due(), false, when.length(), clean(text));
        all.add(added);
        sort();
        return added;
    }

    void remove(long id) {
        all.removeIf(r -> r.id == id);
    }

    void told(long id) {
        change(id, r -> new Reminder(id, r.due, true, r.length, r.text));
    }

    void move(long id, ReminderTime when) {
        change(id, r -> new Reminder(id, when.due(), false, when.length(), r.text));
    }

    /** The PC clock was set: a length still lasts as long, a time of day keeps its hour. */
    void shift(Duration by) {
        all.replaceAll(r -> r.length ? new Reminder(r.id, r.due.plus(by), r.told, true, r.text) : r);
        sort();
    }

    void rename(long id, String text) {
        String clean = clean(text);
        change(id, r -> new Reminder(id, r.due, r.told, r.length, clean));
    }

    private void change(long id, UnaryOperator<Reminder> how) {
        all.replaceAll(r -> r.id == id ? how.apply(r) : r);
        sort();
    }

    private static String clean(String text) {
        String clean = text.replaceAll("[\\s\\p{Cntrl}]+", " ").strip();
        if (clean.isEmpty()) throw new IllegalArgumentException("What should I remind you of?");
        return cut(clean);
    }

    private static String cut(String text) {
        return text.length() > LONGEST ? text.substring(0, LONGEST).strip() : text;
    }

    private void sort() {
        all.sort(Comparator.comparing(Reminder::due).thenComparing(Reminder::id));
    }
}
