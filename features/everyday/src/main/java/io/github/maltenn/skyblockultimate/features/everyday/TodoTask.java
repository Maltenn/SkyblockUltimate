package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

record TodoTask(String id, String label, String reset, int hour, int hours, int count,
                String trigger, String field, String value, String chat, List<String> islands, int minutes, String icon) {
    /** In the order of {@link java.time.DayOfWeek}. */
    static final List<String> DAYS = List.of("mon", "tue", "wed", "thu", "fri", "sat", "sun");
    private static final Pattern MONTH = Pattern.compile("(?:\\d{1,2}|last)(?:[,\\s]+(?:\\d{1,2}|last))*");
    private static final Pattern ICON = Pattern.compile("[A-Z0-9_:;]{1,64}|minecraft:[a-z0-9_.-]{1,64}");
    private static final int LAST = 31;
    private static final String RESETS = "Say when it comes back: daily, daily 5, mon,fri 5, 1,15 5, hours 12, minutes 30 or once";

    TodoTask {
        id = lower(id);
        if (!id.matches("[a-z0-9_]{1,24}")) throw new IllegalArgumentException("The short name takes 1 to 24 letters, digits or _");
        label = clean(label).replaceAll("§.?","").strip();
        if (label.isEmpty() || label.length() > 40 || label.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("The text takes 1 to 40 characters");
        reset = lower(reset);
        if (reset.isEmpty()) reset = "daily";
        if (!List.of("daily", "hours", "minutes", "once").contains(reset))
            reset = MONTH.matcher(reset).matches() ? monthDays(reset) : days(reset);
        if (hour < 0 || hour > 23) throw new IllegalArgumentException("The hour goes from 0 to 23");
        if (hours < 0 || hours > 168 || reset.equals("hours") && hours == 0)
            throw new IllegalArgumentException("The hours go from 1 to 168");
        if (minutes < 0 || minutes > 1440 || reset.equals("minutes") && minutes == 0)
            throw new IllegalArgumentException("The minutes go from 1 to 1440");
        if (count < 1 || count > 100) throw new IllegalArgumentException("The count goes from 1 to 100");
        trigger = lower(trigger);
        field = clean(field);
        value = clean(value);
        chat = clean(chat);
        if (!trigger.isEmpty()) {
            Id.of(trigger);
            if (trigger.startsWith("todos.") || trigger.startsWith("everyday.todo_mark"))
                throw new IllegalArgumentException("A task cannot be ticked off by the to-do list itself");
            if (!chat.isEmpty()) throw new IllegalArgumentException("Choose an event or a chat message, not both");
        }
        if (field.isEmpty() != value.isEmpty() || !field.isEmpty() &&
                (trigger.isEmpty() || !field.matches("[a-zA-Z0-9_]+") || value.contains("=")))
            throw new IllegalArgumentException("After the event, write one field=value, such as floor=F7");
        if (!chat.isEmpty() && !TodoWords.usable(chat)) throw new IllegalArgumentException("The chat words need at least 3 characters");
        islands = islands == null ? List.of() : islands.stream().map(TodoTask::lower).distinct().toList();
        if (islands.stream().anyMatch(i -> !i.matches("[a-z0-9_]+")))
            throw new IllegalArgumentException("Island names are like hub or crystal_hollows");
        icon = clean(icon);
        if (icon.matches("[a-z0-9_.-]+")) icon = "minecraft:" + icon;
        if (!icon.isEmpty() && !ICON.matcher(icon).matches())
            throw new IllegalArgumentException("The picture is an item, such as cake or ENCHANTED_COAL");
    }

    TodoTask(String id, String label, String reset, int hour, int hours, int count,
            String trigger, String field, String value, String chat, List<String> islands, int minutes) {
        this(id, label, reset, hour, hours, count, trigger, field, value, chat, islands, minutes, "");
    }

    TodoTask(String id, String label, String reset, int hour, int hours, int count,
            String trigger, String field, String value, String chat, List<String> islands) {
        this(id, label, reset, hour, hours, count, trigger, field, value, chat, islands, 0, "");
    }

    /** Weekdays in one spelling: {@code Friday, mon} becomes {@code mon,fri}. */
    private static String days(String text) {
        var days = new java.util.TreeSet<Integer>();
        for (String word : text.split("[,\\s]+")) {
            int day = word.length() < 3 ? -1 : DAYS.indexOf(word.substring(0, 3));
            if (day < 0 || !java.time.DayOfWeek.of(day + 1).name().toLowerCase(Locale.ROOT).startsWith(word))
                throw new IllegalArgumentException(RESETS);
            days.add(day);
        }
        if (days.isEmpty()) throw new IllegalArgumentException(RESETS);
        return String.join(",", days.stream().map(DAYS::get).toList());
    }

    /** Days of the month in order: {@code 15, 1} becomes {@code 1,15}. Day 31 is the last one of any month. */
    private static String monthDays(String text) {
        var days = new java.util.TreeSet<Integer>();
        for (String word : text.split("[,\\s]+")) {
            int day = word.equals("last") ? LAST : Integer.parseInt(word);
            if (day < 1 || day > LAST) throw new IllegalArgumentException("Days of the month go from 1 to 31");
            days.add(day);
        }
        return String.join(",", days.stream().map(String::valueOf).toList());
    }

    /** Whether it comes back on some days of the month. */
    boolean monthly() { return Character.isDigit(reset.charAt(0)); }

    /** Whether it comes back on chosen days, of the week or of the month. */
    boolean dated() { return weekly() || monthly(); }

    /** Whether it comes back on this date. A day the month does not have falls on its last one. */
    boolean on(LocalDate date) {
        if (weekly()) return reset.contains(DAYS.get(date.getDayOfWeek().ordinal()));
        for (String day : reset.split(",")) {
            if (Math.min(Integer.parseInt(day), date.lengthOfMonth()) == date.getDayOfMonth()) return true;
        }
        return false;
    }

    /** {@code day 1, 15 and last}. */
    String monthWords() {
        return "day " + reset.replaceFirst("(^|,)31$", "$1last").replace(",", ", ");
    }

    /** Whether it comes back on some days of the week. */
    boolean weekly() { return DAYS.contains(reset.substring(0, Math.min(3, reset.length()))); }

    /** Whether it comes back some time after it is done. */
    boolean timed() { return reset.equals("hours") || reset.equals("minutes"); }

    /** How long after it is done it comes back. */
    long pause() { return reset.equals("minutes") ? minutes * 60L : hours * 3600L; }

    private static String clean(String text) { return text == null ? "" : text.strip(); }
    private static String lower(String text) { return clean(text).toLowerCase(Locale.ROOT); }

    String description() { return description("24h"); }

    /** @param clock the {@link ClockFormat#STYLE} of the player */
    String description(String clock) {
        String at = hour == 0 ? "" : " at " + ClockFormat.hour(hour, clock);
        String schedule = switch (reset) {
            case "daily" -> "daily" + at;
            case "hours" -> "every " + hours + "h";
            case "minutes" -> "every " + minutes + "m";
            default -> monthly() ? "every month, " + monthWords() + at : !weekly() ? reset
                    : "every " + reset.replace(",", ", ") + at;
        };
        String auto = trigger.isEmpty() ? chat.isEmpty() ? "ticked off by you" : "chat: " + chat
                : trigger + (field.isEmpty() ? "" : " " + field + "=" + value);
        return String.join(" · ", id, label, schedule, count + (count == 1 ? " time" : " times"), auto);
    }
}
