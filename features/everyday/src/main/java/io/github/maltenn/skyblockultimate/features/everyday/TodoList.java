package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

/** The to-do list for the editor ({@code /sbu todo edit}). */
public final class TodoList implements EditList {
    private static final List<Option> RESETS = List.of(new Option("daily", "Daily"), new Option("days", "Weekly"),
            new Option("month", "Monthly"), new Option("hours", "Timed"), new Option("once", "Never"));
    private static final String EVENT = "event:";
    private final Settings settings;

    public TodoList(Settings settings) { this.settings = settings; }

    @Override public String title() { return "To-do list"; }
    @Override public String hint() { return "What do you want to remember?"; }
    @Override public boolean ordered() { return true; }

    private TodoBook book() { return new TodoBook(settings.get(Todos.TASKS)); }
    private void save(TodoBook book) { settings.set(Todos.TASKS, book.save()); }

    @Override public List<Entry> entries() { return book().tasks().stream().map(this::entry).toList(); }

    private Entry entry(TodoTask t) {
        var fields = new ArrayList<Field>();
        fields.add(new Field("label", "Task", Type.TEXT, t.label()));
        String clock = settings.get(ClockFormat.STYLE);
        String at = ClockFormat.hour(t.hour(), clock);
        fields.add(new Field("reset", "Resets", Type.CHOICE, t.timed() ? "hours" : t.weekly() ? "days" : t.monthly() ? "month" : t.reset(), RESETS));
        String when = "Stays done";
        if (t.reset().equals("daily")) {
            when = "Every day at " + at;
            fields.add(new Field("hour", "At", Type.CHOICE, "" + t.hour(), hours(clock)));
        } else if (t.dated()) {
            when = t.weekly() ? "On " + t.reset().replace(",", ", ") + " at " + at
                    : "Every month, " + t.monthWords() + ", at " + at;
            String days = t.reset().replaceFirst("(^|,)31$", "$1last").replace(",", ", ");
            fields.add(new Field("days", "Days", Type.LINE, days + (t.hour() == 0 ? "" : " at " + (clock.equals("12h") ? at : t.hour())),
                    t.weekly() ? "mon, fri at 5" : "1, 15, last at 5"));
        } else if (t.timed()) {
            boolean hours = t.reset().equals("hours");
            int n = hours ? t.hours() : t.minutes();
            when = n + (hours ? " hour" : " minute") + (n == 1 ? "" : "s") + " after it is done";
            fields.add(new Field("hours", "After", Type.LINE, n + (hours ? "h" : "m"), "12h or 30m"));
        }
        fields.add(new Field("count", "Times", Type.LINE, "" + t.count()));
        // One field for both: a task counts on a text or on an event, and seven fields fit every screen.
        fields.add(new Field("counts", "Counts on", Type.LINE, t.trigger().isEmpty() ? t.chat()
                : EVENT + " " + t.trigger() + (t.field().isEmpty() ? "" : " " + t.field() + "=" + t.value()),
                "Words in chat. Or sidebar: tab: bar: event:"));
        fields.add(new Field("only", "Only on", Type.LINE, String.join(" ", t.islands()), "Every island"));
        fields.add(new Field("icon", "Picture", Type.ICON, t.icon()));
        return new Entry(t.id(), t.label(), when, "", true, 0, t.icon(), true, fields);
    }

    private static List<Option> hours(String clock) {
        return IntStream.range(0, 24).mapToObj(h -> new Option("" + h, ClockFormat.hour(h, clock))).toList();
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        if (book.tasks().stream().noneMatch(t -> t.id().equals(id))) return;
        var task = book.find(id);
        String text = value.strip();
        String op = field;
        switch (field) {
            case "reset" -> { if (text.equals("hours")) text = "hours 24";
                else if (text.equals("days")) text = "mon " + task.hour();
                else if (text.equals("month")) text = "1 " + task.hour(); }
            case "days" -> { op = "reset"; text = text.replaceFirst("(?i)\\s+at\\s+", " "); }
            case "hour" -> { op = "reset"; text = "daily " + text; }
            case "hours" -> {
                op = "reset";
                text = text.replace(" ", "").toLowerCase(Locale.ROOT);
                text = (text.endsWith("m") ? "minutes " : "hours ") + text.replaceFirst("[hm]$", "");
            }
            case "counts" -> {
                if (text.isEmpty()) op = "off";
                else if (!text.toLowerCase(Locale.ROOT).startsWith(EVENT)) op = "chat";
                else {
                    op = "on";
                    text = text.substring(EVENT.length()).strip();
                }
            }
            default -> { }
        }
        if (field.equals("label") && text.isEmpty()) throw new IllegalArgumentException("a task needs a name");
        book.replace(TodoCommand.edit(task, op, text));
        save(book);
    }

    @Override public void remove(String id) {
        var book = book();
        book.remove(id);
        save(book);
    }

    @Override public List<Field> blank() { return List.of(new Field("label", "Task", Type.TEXT, "", "Collect minions")); }

    @Override public String add(Map<String, String> values) {
        var book = book();
        String label = values.get("label").strip();
        if (label.isEmpty()) throw new IllegalArgumentException("a task needs a name");
        String id = ListIds.free(label, "task", 24, taken -> book.tasks().stream().anyMatch(t -> t.id().equals(taken)));
        book.add(new TodoTask(id, label, "daily", 0, 0, 1, "", "", "", "", List.of()));
        save(book);
        return id;
    }

    @Override public String move(String id, int by) {
        var book = book();
        book.move(id, book.tasks().indexOf(book.find(id)) + 1 + by);
        save(book);
        return id;
    }
}
