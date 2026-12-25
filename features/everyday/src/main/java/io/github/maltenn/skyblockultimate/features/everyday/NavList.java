package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The buttons around the menus for the editor ({@code /sbu nav edit}). */
public final class NavList implements EditList {
    private final Settings settings;

    public NavList(Settings settings) { this.settings = settings; }

    @Override public String title() { return "Menu shortcuts"; }
    @Override public String hint() { return "A button on your menus. It sends one command."; }
    @Override public boolean ordered() { return true; }

    private NavBook book() { return new NavBook(saved(settings)); }

    /** Beside the menu fewer are shown until the list is the player's own: an edit starts from what they see. */
    public static String saved(Settings settings) {
        String saved = settings.get(QuickNav.BUTTONS);
        if (!saved.isBlank()) return saved;
        var book = new NavBook(saved);
        for (var b : book.buttons())
            if (!QuickNav.shown(settings, b)) book.remove(b.id());
        return book.json();
    }

    private void save(NavBook book) { settings.set(QuickNav.BUTTONS, book.json()); }

    @Override public List<Entry> entries() {
        var buttons = book().buttons();
        long most = settings.get(QuickNav.MAX);
        return buttons.stream().map(b -> new Entry(b.id(), b.label(), buttons.indexOf(b) < most ? "Sends /" + b.command()
                : "Waits: your menus show the first " + most, "", true, 0, b.icon(), buttons.indexOf(b) < most, List.of(
                        new Field("label", "Name", Type.TEXT, b.label()),
                        new Field("command", "Command", Type.LINE, b.command()),
                        new Field("icon", "Icon", Type.ICON, b.icon()),
                        Field.onOff("confirm", "Click twice", b.confirm()),
                        new Field("only", "Only on", Type.LINE, words(b.islands()), "Every island"),
                        new Field("hide", "Not on", Type.LINE, words(b.hideIslands()), "No island")))).toList();
    }

    private static String words(Set<String> names) { return String.join(" ", names.stream().sorted().toList()); }

    static Set<String> places(String text) {
        return text.isBlank() ? Set.of() : Set.of(java.util.Arrays.stream(text.strip().split("[,\\s]+")).distinct().toArray(String[]::new));
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        var b = book.buttons().stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (b == null) return;
        String text = value.strip();
        if (field.equals("label") && text.isEmpty()) throw new IllegalArgumentException("it needs a name");
        if (field.equals("command")) {
            var made = NavCommand.button(id, b.label(), b.icon(), text);
            // A command that becomes a warp starts with the second click, as a new button does.
            boolean confirm = b.island().isEmpty() != made.island().isEmpty() ? made.confirm() : b.confirm();
            b = new NavButton(id, b.label(), b.icon(), made.command(), confirm, made.currentTypes(), made.currentKeys(),
                    made.island(), b.islands(), b.hideIslands());
        } else {
            b = new NavButton(id, field.equals("label") ? text : b.label(), field.equals("icon") ? text : b.icon(), b.command(),
                    field.equals("confirm") ? text.equals("true") : b.confirm(), b.currentTypes(), b.currentKeys(), b.island(),
                    field.equals("only") ? places(text) : b.islands(), field.equals("hide") ? places(text) : b.hideIslands());
        }
        book.replace(b);
        save(book);
    }

    @Override public void remove(String id) {
        var book = book();
        book.remove(id);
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
        String id = ListIds.free(label, "tab", 64, taken -> book.buttons().stream().anyMatch(b -> b.id().equals(taken)));
        book.add(NavCommand.button(id, label, values.get("icon"), values.get("command").strip()));
        save(book);
        return id;
    }

    @Override public String move(String id, int by) {
        var book = book();
        var ids = new ArrayList<>(book.buttons().stream().map(NavButton::id).toList());
        book.move(id, ids.indexOf(id) + 1 + by);
        save(book);
        return id;
    }
}
