package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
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
     * @param every seconds until it comes again, 0 for once; with a time of day it is a day
     */
    record Reminder(long id, Instant due, boolean told, boolean length, String text, long every) {
        Reminder(long id, Instant due, boolean told, boolean length, String text) {
            this(id, due, told, length, text, 0);
        }

        /** The first time after now that a repeating one is due. */
        Instant after(Instant now, ZoneId zone) {
            if (length) {
                long gone = Math.max(0, now.getEpochSecond() - due.getEpochSecond()) / every;
                return due.plusSeconds((gone + 1) * every);
            }
            // By the calendar, so that it keeps its hour when the clocks change.
            var next = due.atZone(zone).plusDays(Math.max(0, java.time.Duration.between(due, now).toDays() - 1));
            while (!next.toInstant().isAfter(now)) next = next.plusDays(1);
            return next.toInstant().equals(due) ? next.plusDays(1).toInstant() : next.toInstant();
        }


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
                String[] marks = parts[2].split("r", 2);
                int flags = Integer.parseInt(marks[0]);
                long every = marks.length < 2 ? 0 : Math.clamp(Long.parseLong(marks[1]), 0, ReminderTime.MOST.toSeconds());
                all.add(new Reminder(id, Instant.ofEpochSecond(Long.parseLong(parts[1])), (flags & 1) != 0,
                        (flags & 2) != 0, cut(parts[3]), every));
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
                    .append(r.every == 0 ? "" : "r" + r.every)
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
        return add(when, text, 0);
    }

    Reminder add(ReminderTime when, String text, long every) {
        if (all.size() >= MOST) throw new IllegalArgumentException("At most " + MOST + " reminders. Remove one first");
        long id = all.stream().mapToLong(Reminder::id).max().orElse(0) + 1;
        var added = new Reminder(id, when.due(), false, when.length(), clean(text), every);
        all.add(added);
        sort();
        return added;
    }

    void remove(long id) {
        all.removeIf(r -> r.id == id);
    }

    void told(long id) {
        change(id, r -> new Reminder(id, r.due, true, r.length, r.text, r.every));
    }

    /** Done for now: a repeating one waits for its next time, any other goes. */
    void done(long id, Instant now, ZoneId zone) {
        if (find(id).filter(r -> r.every > 0).isEmpty()) remove(id);
        else change(id, r -> new Reminder(id, r.after(now, zone), false, r.length, r.text, r.every));
    }

    /** Repeating ones that were told and whose next time has come as well are due anew, once for all they missed. */
    boolean again(Instant now, ZoneId zone) {
        boolean any = false;
        for (Reminder r : List.copyOf(all)) {
            if (r.every == 0 || !r.told) continue;
            Instant last = r.due, next = r.after(r.due, zone);
            if (next.isAfter(now)) continue;
            if (r.length) last = r.after(now, zone).minusSeconds(r.every);
            else for (; !next.isAfter(now); next = next.atZone(zone).plusDays(1).toInstant()) last = next;
            Instant due = last;
            change(r.id, old -> new Reminder(old.id, due, false, old.length, old.text, old.every));
            any = true;
        }
        return any;
    }

    void move(long id, ReminderTime when) {
        move(id, when, 0);
    }

    void move(long id, ReminderTime when, long every) {
        change(id, r -> new Reminder(id, when.due(), false, when.length(), r.text, every));
    }

    /** The PC clock was set: a length still lasts as long, a time of day keeps its hour. */
    void shift(Duration by) {
        all.replaceAll(r -> r.length ? new Reminder(r.id, r.due.plus(by), r.told, true, r.text, r.every) : r);
        sort();
    }

    void rename(long id, String text) {
        String clean = clean(text);
        change(id, r -> new Reminder(id, r.due, r.told, r.length, clean, r.every));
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
