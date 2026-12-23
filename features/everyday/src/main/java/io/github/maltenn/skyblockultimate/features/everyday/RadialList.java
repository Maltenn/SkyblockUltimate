package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.List;
import java.util.Map;

/** The shortcut wheel for the editor ({@code /sbu radial edit}), first slice at the top. */
public final class RadialList implements EditList {
    private final Settings settings;

    public RadialList(Settings settings) { this.settings = settings; }

    @Override public String title() { return "Shortcut wheel"; }
    @Override public String hint() { return "Up to eight. Each sends one command."; }
    @Override public boolean ordered() { return true; }

    private RadialBook book() { return new RadialBook(settings.get(Radial.SLICES)); }
    private void save(RadialBook book) { settings.set(Radial.SLICES, book.format()); }

    private static int index(RadialBook book, String id) {
        for (int i = 0; i < book.entries.size(); i++) if (book.entries.get(i).id().equals(id)) return i;
        return -1;
    }

    @Override public List<Entry> entries() {
        return book().entries.stream().map(e -> new Entry(e.id(), e.label(), "Sends /" + e.command(), "", true, 0,
                e.icon(), true, List.of(
                        new Field("label", "Name", Type.TEXT, e.label()),
                        new Field("command", "Command", Type.LINE, e.command()),
                        new Field("icon", "Icon", Type.ICON, e.icon()),
                        new Field("only", "Only on", Type.LINE, String.join(" ", e.islands()), "Every island"),
                        new Field("hide", "Not on", Type.LINE, String.join(" ", e.hide()), "No island")))).toList();
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        int at = index(book, id);
        if (at < 0) return;
        var e = book.entries.get(at);
        String text = value.strip();
        if (field.equals("label") && text.isEmpty()) throw new IllegalArgumentException("it needs a name");
        List<String> places = text.isEmpty() ? List.of() : List.of(text.split("[,\\s]+"));
        book.entries.set(at, new RadialBook.Entry(id, field.equals("label") ? text : e.label(), field.equals("icon") ? text : e.icon(),
                field.equals("command") ? text : e.command(), field.equals("only") ? places : e.islands(),
                field.equals("hide") ? places : e.hide()));
        save(book);
    }

    @Override public void remove(String id) {
        var book = book();
        book.entries.removeIf(e -> e.id().equals(id));
        save(book);
    }

    @Override public List<Field> blank() {
        return List.of(new Field("label", "Name", Type.TEXT, "", "Forge"), new Field("command", "Command", Type.LINE, "", "warp forge"),
                new Field("icon", "Icon", Type.ICON, "minecraft:compass"));
    }

    @Override public String add(Map<String, String> values) {
        var book = book();
        String label = values.get("label").strip();
        if (label.isEmpty()) throw new IllegalArgumentException("it needs a name");
        String id = ListIds.free(label, "slice", 64, taken -> index(book, taken) >= 0);
        book.append(new RadialBook.Entry(id, label, values.get("icon"), values.get("command").strip(), null, null));
        save(book);
        return id;
    }

    @Override public String move(String id, int by) {
        var book = book();
        int at = index(book, id);
        book.entries.add(at + by, book.entries.remove(at));
        save(book);
        return id;
    }
}
