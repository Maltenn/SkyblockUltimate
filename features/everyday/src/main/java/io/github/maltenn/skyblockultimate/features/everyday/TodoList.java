package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** The to-do list for the editor ({@code /sbu todo edit}). */
public final class TodoList implements EditList {
    private static final List<Option> RESETS = List.of(new Option("daily", "Daily"), new Option("days", "Weekly"), new Option("hours", "Timed"),
            new Option("once", "Never"));
    private static final List<Option> HOURS = IntStream.range(0, 24)
            .mapToObj(h -> new Option("" + h, h + ":00")).toList();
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
        fields.add(new Field("reset", "Resets", Type.CHOICE, t.timed() ? "hours" : t.weekly() ? "days" : t.reset(), RESETS));
        String when = "Stays done";
        if (t.reset().equals("daily")) {
            when = "Every day at " + t.hour() + ":00";
            fields.add(new Field("hour", "At", Type.CHOICE, "" + t.hour(), HOURS));
        } else if (t.weekly()) {
            when = "On " + t.reset().replace(",", ", ") + " at " + t.hour() + ":00";
            fields.add(new Field("days", "Days", Type.LINE, t.reset().replace(",", ", "), "mon, fri"));
            fields.add(new Field("hour", "At", Type.CHOICE, "" + t.hour(), HOURS));
        } else if (t.timed()) {
            boolean hours = t.reset().equals("hours");
            int n = hours ? t.hours() : t.minutes();
            when = n + (hours ? " hour" : " minute") + (n == 1 ? "" : "s") + " after it is done";
            fields.add(new Field("hours", "After", Type.LINE, n + (hours ? "h" : "m"), "12h or 30m"));
        }
        fields.add(new Field("count", "Times", Type.LINE, "" + t.count()));
        fields.add(new Field("chat", "Text", Type.LINE, t.chat(), "Words in chat. Or sidebar: tab: bar: first"));
        fields.add(new Field("on", "Event", Type.LINE, t.trigger() + (t.field().isEmpty() ? "" : " " + t.field() + "=" + t.value()), "dungeon.run_finished floor=F7"));
        fields.add(new Field("only", "Only on", Type.LINE, String.join(" ", t.islands()), "Every island"));
        return new Entry(t.id(), t.label(), when, true, fields);
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        if (book.tasks().stream().noneMatch(t -> t.id().equals(id))) return;
        var task = book.find(id);
        String text = value.strip();
        String op = field;
        switch (field) {
            case "reset" -> { if (text.equals("hours")) text = "hours 24";
                else if (text.equals("days")) text = "mon " + task.hour(); }
            case "days" -> { op = "reset"; text += " " + task.hour(); }
            case "hour" -> { op = "reset"; text = (task.weekly() ? task.reset() : "daily") + " " + text; }
            case "hours" -> {
                op = "reset";
                text = text.replace(" ", "").toLowerCase(java.util.Locale.ROOT);
                text = (text.endsWith("m") ? "minutes " : "hours ") + text.replaceFirst("[hm]$", "");
            }
            // Emptying one of the two ways leaves the other alone.
            case "chat" -> { if (text.isEmpty()) { if (task.chat().isEmpty()) return; op = "off"; } }
            case "on" -> { if (text.isEmpty()) { if (task.trigger().isEmpty()) return; op = "off"; } }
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
