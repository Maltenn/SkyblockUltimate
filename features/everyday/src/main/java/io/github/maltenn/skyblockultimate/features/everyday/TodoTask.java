package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;
import java.util.Locale;

record TodoTask(String id, String label, String reset, int hour, int hours, int count,
                String trigger, String field, String value, String chat, List<String> islands, int minutes) {
    TodoTask {
        id = lower(id);
        if (!id.matches("[a-z0-9_]{1,24}")) throw new IllegalArgumentException("Use 1-24 letters, digits or _");
        label = clean(label).replaceAll("§.?","").strip();
        if (label.isEmpty() || label.length() > 40 || label.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Use a label of 1-40 characters");
        reset = lower(reset);
        if (reset.isEmpty()) reset = "daily";
        if (!List.of("daily", "hours", "minutes", "once").contains(reset))
            throw new IllegalArgumentException("Use once, daily [hour], hours <n> or minutes <n>");
        if (hour < 0 || hour > 23) throw new IllegalArgumentException("Use hour 0-23");
        if (hours < 0 || hours > 168 || reset.equals("hours") && hours == 0)
            throw new IllegalArgumentException("Use 1-168 hours");
        if (minutes < 0 || minutes > 1440 || reset.equals("minutes") && minutes == 0)
            throw new IllegalArgumentException("Use 1-1440 minutes");
        if (count < 1 || count > 100) throw new IllegalArgumentException("Use count 1-100");
        trigger = lower(trigger);
        field = clean(field);
        value = clean(value);
        chat = clean(chat);
        if (!trigger.isEmpty()) {
            Id.of(trigger);
            if (trigger.startsWith("todos.") || trigger.startsWith("everyday.todo_mark"))
                throw new IllegalArgumentException("Cannot trigger a task from to-do events");
            if (!chat.isEmpty()) throw new IllegalArgumentException("Choose trigger or chat");
        }
        if (field.isEmpty() != value.isEmpty() || !field.isEmpty() &&
                (trigger.isEmpty() || !field.matches("[a-zA-Z0-9_]+") || value.contains("=")))
            throw new IllegalArgumentException("Use one field=value");
        if (!chat.isEmpty() && !TodoWords.usable(chat)) throw new IllegalArgumentException("Use at least 3 characters");
        islands = islands == null ? List.of() : islands.stream().map(TodoTask::lower).distinct().toList();
        if (islands.stream().anyMatch(i -> !i.matches("[a-z0-9_]+")))
            throw new IllegalArgumentException("Invalid island id");
    }

    TodoTask(String id, String label, String reset, int hour, int hours, int count,
            String trigger, String field, String value, String chat, List<String> islands) {
        this(id, label, reset, hour, hours, count, trigger, field, value, chat, islands, 0);
    }

    /** Whether it comes back some time after it is done. */
    boolean timed() { return reset.equals("hours") || reset.equals("minutes"); }

    /** How long after it is done it comes back. */
    long pause() { return reset.equals("minutes") ? minutes * 60L : hours * 3600L; }

    private static String clean(String text) { return text == null ? "" : text.strip(); }
    private static String lower(String text) { return clean(text).toLowerCase(Locale.ROOT); }

    String description() {
        String schedule = switch (reset) {
            case "daily" -> "daily " + hour;
            case "hours" -> "hours " + hours;
            case "minutes" -> "minutes " + minutes;
            default -> reset;
        };
        String auto = trigger.isEmpty() ? chat.isEmpty() ? "manual" : "chat " + chat
                : trigger + (field.isEmpty() ? "" : " " + field + "=" + value);
        return String.join(" · ", id, label, schedule, Integer.toString(count), auto);
    }
}
