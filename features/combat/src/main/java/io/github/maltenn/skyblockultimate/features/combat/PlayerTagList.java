package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tagged players for the editor ({@code /sbu tag edit}). A learned name or UUID keeps the entry's place, so ids are places. */
public final class PlayerTagList implements EditList {
    private static final List<Option> COLOURS = PlayerTagColours.names().stream()
            .map(c -> new Option(c, Character.toUpperCase(c.charAt(0)) + c.substring(1).replace('_', ' '))).toList();
    private final Settings settings;

    public PlayerTagList(Settings settings) { this.settings = settings; }

    @Override public String title() { return "Player tags"; }
    @Override public String hint() { return "Your own note beside a player's name. Only you see it."; }

    private PlayerTagBook book() { return PlayerTagBook.parse(settings.get(PlayerTags.ENTRIES)); }
    private void save(PlayerTagBook book) { settings.set(PlayerTags.ENTRIES, book.saveAll()); }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        for (var e : book().entries()) entries.add(new Entry("" + entries.size(), e.name(), e.note().isEmpty() ? "No note" : e.note(),
                "", true, 0xFF000000 | e.rgb(), List.of(new Field("note", "Note", Type.TEXT, e.note()),
                        new Field("colour", "Colour", Type.CHOICE, e.colour(), COLOURS))));
        return entries;
    }

    private static PlayerTagBook.Entry entry(String name, String uuid, String note, String colour) {
        if (note.strip().length() > 24) throw new IllegalArgumentException("a note has at most 24 characters");
        return new PlayerTagBook.Entry(name, uuid, note, colour);
    }

    private static PlayerTagBook.Entry find(PlayerTagBook book, String id) {
        int at = Integer.parseInt(id);
        return at < book.size() ? book.entries().get(at) : null;
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        var old = find(book, id);
        if (old == null) return;
        book.replace(old, entry(old.name(), old.uuid(), field.equals("note") ? value : old.note(),
                field.equals("colour") ? value : old.colour()));
        save(book);
    }

    @Override public void remove(String id) {
        var book = book();
        var old = find(book, id);
        if (old == null) return;
        book.replace(old, null);
        save(book);
    }

    @Override public List<Field> blank() {
        return List.of(new Field("name", "Player", Type.LINE, "", "Their name"), new Field("note", "Note", Type.TEXT, "", "Up to 24 characters"),
                new Field("colour", "Colour", Type.CHOICE, PlayerTagColours.DEFAULT, COLOURS));
    }

    @Override public String add(Map<String, String> values) {
        var book = book();
        String name = values.get("name").strip();
        if (!name.matches("[A-Za-z0-9_]{1,16}")) throw new IllegalArgumentException("that is not a player name");
        if (book.named(name) != null) throw new IllegalArgumentException(name + " has a tag already");
        book.replace(null, entry(name, "", values.get("note"), values.get("colour")));
        save(book);
        return "" + (book.size() - 1);
    }
}
