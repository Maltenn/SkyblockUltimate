package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** The reminders for the editor ({@code /sbu remind edit}). */
public final class ReminderList implements EditList {
    private static final String WHEN = "30m, 20:00 or every 1h";
    private final Settings settings;
    private final InstantSource clock;

    public ReminderList(Settings settings) {
        this(settings, InstantSource.system());
    }

    ReminderList(Settings settings, InstantSource clock) {
        this.settings = settings;
        this.clock = clock;
    }

    @Override public String title() { return "Reminders"; }
    @Override public String hint() { return "What should I remind you of?"; }

    private ReminderBook book() { return new ReminderBook(settings.get(Reminders.LIST)); }
    private void save(ReminderBook book) { settings.set(Reminders.LIST, book.save()); }

    @Override public List<Entry> entries() {
        var now = clock.instant();
        return book().all().stream().map(r -> new Entry(Long.toString(r.id()), r.text(),
                ReminderWords.when(r, now, ZoneId.systemDefault()), true,
                List.of(new Field("text", "Text", Type.LINE, r.text()),
                        new Field("when", "New time", Type.LINE, "", WHEN)))).toList();
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        long number = Long.parseLong(id);
        if (book.find(number).isEmpty()) return;
        if (field.equals("text")) book.rename(number, value);
        else if (value.isBlank()) return;
        else {
            var time = when(value);
            book.move(number, time, every(value, time));
        }
        save(book);
    }

    private long every(String value, ReminderTime time) {
        return ReminderTime.repeated(value) == null ? 0 : time.every(clock.instant());
    }

    private ReminderTime when(String value) {
        String repeated = ReminderTime.repeated(value);
        var time = ReminderTime.parse(repeated == null ? value : repeated, clock.instant(), ZoneId.systemDefault());
        if (!time.text().isEmpty()) throw new IllegalArgumentException("Only a time here: " + WHEN);
        return time;
    }

    @Override public void remove(String id) {
        var book = book();
        book.remove(Long.parseLong(id));
        save(book);
    }

    @Override public List<Field> blank() {
        return List.of(new Field("text", "Text", Type.TEXT, "", "Check the Forge"),
                new Field("when", "When", Type.TEXT, "30m", WHEN));
    }

    @Override public String add(Map<String, String> values) {
        var book = book();
        var time = when(values.get("when"));
        var added = book.add(time, values.get("text"), every(values.get("when"), time));
        save(book);
        return Long.toString(added.id());
    }
}
