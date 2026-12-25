package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Validate edits locally. The platform handles settings, clipboard and manual marks. */
public final class TodoCommand {
    public record Result(String message, String saved, String share, String mark, boolean done) {}

    private static final String EXAMPLE = "/sbu todo add pets Feed the pets";

    private static final Pattern HOUR = Pattern.compile("(?i)(\\d{1,2})(?::00)?\\s*(am|pm)?");

    private TodoCommand() {}

    private static Result message(String text) { return new Result(text, null, null, null, false); }

    public static Result run(String saved, String input) {
        return run(saved, input, "24h");
    }

    /** @param clock the {@link io.github.maltenn.skyblockultimate.api.time.ClockFormat#STYLE} of the player */
    public static Result run(String saved, String input, String clock) {
        var book = new TodoBook(saved);
        String[] args = input.strip().split("\\s+", 3);
        String op = args[0].toLowerCase(Locale.ROOT);
        String id = args.length > 1 ? args[1] : "";
        String text = args.length > 2 ? args[2] : "";
        if (!text.isEmpty() && List.of("clear", "done", "undo", "remove", "off", "template", "import").contains(op)
                || op.equals("clear") && !id.isEmpty() && !id.equalsIgnoreCase("confirm")) throw new IllegalArgumentException("Too many words after " + op + ". See /sbu todo list");
        String reply;
        switch (op) {
            case "", "list" -> {
                String lines = book.tasks().stream().map(t -> t.description(clock)).collect(Collectors.joining("\n"));
                String head = book.tasks().isEmpty()
                        ? "No tasks yet. Try " + EXAMPLE + " or /sbu todo template" : "To-do list, change it with /sbu todo edit";
                return message((head + "\n" + lines + "\n" + String.join("\n", book.problems())).strip());
            }
            case "done", "undo" -> {
                String mark = book.find(id).id();
                boolean done = op.equals("done");
                return new Result((done ? "Marked " : "Unmarked ") + mark, null, null, mark, done);
            }
            case "template", "import" -> {
                if (op.equals("template") && id.isEmpty())
                    return message("Ready-made lists: " + TodoTemplates.ALL.keySet().stream().sorted()
                            .map(k -> k + " (" + TodoTemplates.ALL.get(k).size() + ")").collect(Collectors.joining(", "))
                            + ". Try /sbu todo template mining");
                var tasks = op.equals("template") ? TodoTemplates.ALL.get(id) : TodoBook.importShare(id).tasks();
                if (tasks == null) throw new IllegalArgumentException("No ready-made list called \"" + id + "\". See /sbu todo template");
                if (op.equals("import") && TodoImport.is(id)) tasks = tasks.stream().map(book::beside).toList();
                var result = book.appendAll(tasks);
                reply = "Added " + result.added() + (result.skipped() == 0 ? "" : ", already there or no room: " + result.skipped());
                if (op.equals("import") && TodoImport.is(id) && result.added() == 1)
                    reply = "Added " + tasks.getFirst().label() + ". /sbu todo edit changes it";
            }
            case "share" -> { return new Result("Click to copy your to-do list", null, book.share(), null, false); }
            case "clear" -> {
                int tasks = book.tasks().size() + book.problems().size();
                if (tasks > 0 && id.isEmpty()) return message("This deletes " + (tasks == 1 ? "your 1 task"
                        : "all " + tasks + " tasks") + " for good. To do it: /sbu todo clear confirm");
                book = new TodoBook("");
                reply = "To-do list is empty now";
            }
            case "remove" -> {
                book.remove(id);
                reply = "Removed " + id;
            }
            case "move" -> {
                book.move(id, number(text));
                reply = "Moved " + id + " to " + text;
            }
            case "add" -> {
                if (text.isEmpty()) throw new IllegalArgumentException("Give a short name, then the text: " + EXAMPLE);
                book.add(new TodoTask(id, text, "daily", 0, 0, 1, "", "", "", "", List.of()));
                reply = "Added " + text + ". Tick it off with /sbu todo done " + id;
            }
            case "label", "reset", "count", "on", "chat", "off", "only", "icon" -> {
                var task = edit(book.find(id), op, text);
                book.replace(task);
                reply = "Saved " + task.description(clock);
            }
            default -> throw new IllegalArgumentException("Change your tasks with /sbu todo edit, or try " + EXAMPLE);
        }
        return new Result(reply, book.save(), null, null, false);
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("End with a whole number");
        }
    }

    /** An hour of the day as it is typed or shown: {@code 17}, {@code 17:00}, {@code 5 PM}. */
    private static int hour(String text) {
        var match = HOUR.matcher(text.strip());
        if (!match.matches()) throw new IllegalArgumentException("End with a full hour, such as 17 or 5 PM");
        int hour = Integer.parseInt(match.group(1));
        if (match.group(2) == null) return hour;
        if (hour < 1 || hour > 12) throw new IllegalArgumentException("End with a full hour, such as 17 or 5 PM");
        return hour % 12 + (match.group(2).equalsIgnoreCase("pm") ? 12 : 0);
    }

    static TodoTask edit(TodoTask task, String op, String text) {
        String reset = task.reset(), trigger = task.trigger(), field = task.field(), value = task.value(), chat = task.chat(), icon = task.icon();
        int hour = task.hour(), hours = task.hours(), minutes = task.minutes();
        if (text.isEmpty() && !op.equals("only") && !op.equals("off") && !op.equals("icon"))
            throw new IllegalArgumentException(switch (op) {
                case "label" -> "Add the new text: /sbu todo label " + task.id() + " Feed the pets";
                case "reset" -> "Say when it comes back: daily, daily 5, mon,fri 5, 1,15 5, hours 12 or once";
                case "count" -> "Say how many times: /sbu todo count " + task.id() + " 5";
                case "on" -> "Say which event ticks it off: /sbu todo on " + task.id() + " dungeon.run_finished";
                default -> "Add words from the chat message that ticks it off";
            });
        if (op.equals("reset")) text = text.replaceAll("\\s*,\\s*", ",");
        String[] parts = text.split("\\s+", 2);
        if (op.equals("reset")) {
            // Days can stand apart: mon, fri 5
            if (text.matches("(?i)[a-z]{3,}(?:[,\\s]+[a-z]{3,})+(?:\\s+\\d.*)?")) {
                int hourAt = text.replaceFirst("\\d.*$", "").length();
                parts = hourAt == text.length() ? new String[] {text} : new String[] {text.substring(0, hourAt).strip(), text.substring(hourAt)};
            }
            reset = parts[0];
            boolean clock = !List.of("hours", "minutes", "once").contains(reset);
            if (reset.equals("once") && parts.length > 1) throw new IllegalArgumentException("Write only once, without a number");
            hour = clock && parts.length == 2 ? hour(parts[1]) : 0;
            hours = reset.equals("hours") && parts.length == 2 ? number(parts[1]) : 0;
            minutes = reset.equals("minutes") && parts.length == 2 ? number(parts[1]) : 0;
        }
        if (op.equals("on") || op.equals("off") || op.equals("chat")) {
            trigger = op.equals("on") ? parts[0] : "";
            chat = op.equals("chat") ? text : "";
            field = value = "";
            if (!trigger.isEmpty() && parts.length == 2) {
                int split = parts[1].indexOf('=');
                if (split < 1) throw new IllegalArgumentException("After the event, write field=value, such as floor=F7");
                field = parts[1].substring(0, split);
                value = parts[1].substring(split + 1);
            }
        }
        var islands = op.equals("only") ? (text.isEmpty() ? List.<String>of() : List.of(text.split("\\s+"))) : task.islands();
        return new TodoTask(task.id(), op.equals("label") ? text : task.label(), reset, hour, hours,
                op.equals("count") ? number(text) : task.count(), trigger, field, value, chat, islands, minutes, op.equals("icon") ? text : icon);
    }
}
