package io.github.maltenn.skyblockultimate.core.ui.page;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.ui.EditList.Entry;
import io.github.maltenn.skyblockultimate.api.ui.EditList.Field;
import io.github.maltenn.skyblockultimate.api.ui.EditList.Type;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A list the player keeps as one screen: the entries left, the chosen one's fields right. What can be
 * changed comes from the {@link EditList}, so waypoints, room marks, the to-do list and the others share it.
 * Changes are saved as they are made. Nothing here can send a command.
 */
@SuppressWarnings("this-escape")
public class ListPage extends Component implements CloseButton.Host {
    static final float MAX_W = 460, MAX_H = 250, PAD = 8, LIST_W = 150, ROW_H = 18, STEP = 24;
    /** Fainter than this a marker is as good as gone, and the look has its own switch for that. */
    static final int FAINTEST = 10;
    /** A strip holds this many options, more open as a menu. */
    private static final int STRIP = 5;
    private static final int[] COLORS = {0xFF7AA2F7, 0xFF55FFFF, 0xFF55FF55, 0xFFFFFF55, 0xFFFFAA00, 0xFFFF5555, 0xFFFF55FF, 0xFFFFFFFF};

    /** One line of the right side. */
    private record Control(String id, String name, Type type, Component main, List<Dot> dots) {
        boolean focused() {
            return main.isFocused() || dots.stream().anyMatch(Component::isFocused);
        }
    }

    /** A line of the list: an entry, or the heading of a group with {@code entry} -1. */
    private record Line(int entry, String group, boolean shown) {}

    private final EditList list;
    private final ScrollList rows = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private final Button create = adopt(new Button("New", this::begin));
    private final Button up = adopt(new Button("Up", () -> move(-1)));
    private final Button down = adopt(new Button("Down", () -> move(1)));
    private final Button delete = adopt(new Button("Delete", this::delete));
    private final Button add = adopt(new Button("Add", this::add).primary());
    private final Button cancel = adopt(new Button("Cancel", this::cancel));
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private final TextField search = adopt(new TextField("Search", new TextEditState(), this::look).hint("/").searchGlass());
    /** Only entries with these words are in the list; empty for all of them. */
    private String words = "";
    private List<Entry> shown = List.of();
    private List<Line> lines = List.of();
    private List<Control> controls = List.of();
    private int chosen;
    /** The values of an entry that is not in the list yet, or null. */
    private Map<String, String> draft;
    /** What was wrong or done last, in place of the entry's own line. */
    private String message = "";
    private boolean refused;
    /** The cross was pressed once over text that was refused. */
    private boolean leaving;
    /** Delete was pressed once. */
    private boolean sure;
    private Rect sheet = Rect.EMPTY;
    private IconSearch icons = IconSearch.NONE;
    private final List<Pick> picks = new ArrayList<>();
    /** How many of them the sheet has room for. */
    private int room = IconSearch.MOST;
    private TextField searched;
    private String query = "";
    private List<IconSearch.Icon> found = List.of();

    /** The items an icon can be, found by name while its field is in use. Without them an id has to be typed. */
    public final ListPage icons(IconSearch search) {
        icons = search;
        if (picks.isEmpty()) for (int i = 0; i < IconSearch.MOST; i++) picks.add(adopt(new Pick(i)));
        return this;
    }

    public ListPage(EditList list) {
        this.list = list;
        refresh();
        show(0);
        if (shown.isEmpty()) begin();
    }

    /** Whether the bar has a search over the names in the list. */
    protected boolean searchable() {
        return false;
    }

    /** What to do with the whole list, along the bottom beside New. The same ones each time. */
    protected List<Button> listActions() {
        return List.of();
    }

    /** Controls in the bar, left to right. The same ones each time. */
    protected List<Component> tools() {
        return List.of();
    }

    /** What to do with the chosen entry, at the left end of the bottom row, for a list that is not {@linkplain EditList#ordered ordered}. */
    protected List<Button> actions() {
        return List.of();
    }

    /** Something that stands over the list and its fields, or null for the list itself. */
    protected Component cover() {
        return null;
    }

    /** Escape on the {@link #cover}. */
    protected void uncover() {}

    /** Reads the list again and goes to an entry, or to the first one. For a change made beside the page. */
    protected final void reload(String id) {
        all();
        refresh();
        show(Math.max(0, indexOf(id)));
        if (shown.isEmpty()) begin();
    }

    /** Says something in place of the entry's own line. */
    protected final void tell(String text, boolean wrong) {
        say(text, wrong);
    }

    /** For a tool that has to be part of this page. */
    protected final <T extends Component> T own(T tool) {
        return adopt(tool);
    }

    private boolean addable() {
        return !list.blank().isEmpty();
    }

    private void refresh() {
        shown = list.entries();
        var next = new ArrayList<Line>();
        String group = "";
        for (int i = 0; i < shown.size(); i++) {
            var entry = shown.get(i);
            if (!fits(entry)) continue;
            if (!entry.group().equals(group)) {
                group = entry.group();
                next.add(new Line(-1, group, entry.shown()));
            }
            next.add(new Line(i, group, entry.shown()));
        }
        lines = List.copyOf(next);
        rows.setCount(lines.size());
    }

    private boolean fits(Entry entry) {
        return words.isEmpty() || entry.name().toLowerCase(Locale.ROOT).contains(words)
                || entry.group().toLowerCase(Locale.ROOT).contains(words);
    }

    /** Typed in the search: the list keeps what fits, and the first of it is chosen when the chosen one does not. */
    private void look(String typed) {
        words = typed.strip().toLowerCase(Locale.ROOT);
        refresh();
        if (draft == null && entry() != null && !fits(entry())) {
            for (int i = 0; i < shown.size(); i++) {
                if (fits(shown.get(i))) {
                    select(i);
                    break;
                }
            }
        }
        reveal();
        relayout();
    }

    /** Ends the search. */
    private void all() {
        words = "";
        if (!search.state().text().isEmpty()) search.setText("");
    }

    /** The next entry of the list in this direction, over what the search left out. */
    private void step(int by) {
        int to = chosen + by;
        while (to >= 0 && to < shown.size() && !fits(shown.get(to))) to += by;
        select(to >= 0 && to < shown.size() ? to : chosen);
    }

    public void select(int index) {
        int wanted = Math.clamp(index, 0, Math.max(0, shown.size() - 1));
        String id = shown.isEmpty() ? "" : shown.get(wanted).id();
        boolean saved = finish();
        // The same entry again, as Down on the last one does: refused text stays to be corrected.
        if (!saved && wanted == chosen) return;
        String why = message;
        // What was finished just now can add or hide a line above the one that was asked for.
        int at = indexOf(id);
        show(at < 0 ? wanted : at);
        if (!saved) say(why, true);
    }

    private void show(int index) {
        chosen = Math.clamp(index, 0, Math.max(0, shown.size() - 1));
        draft = null;
        say("", false);
        var entry = entry();
        String inUse = controls.stream().filter(Control::focused).map(Control::id).findFirst().orElse(null);
        // New controls, since a value set on the old ones would count as the player's own choice.
        controls = entry == null ? List.of() : entry.fields().stream().map(this::control).toList();
        // The old one is off the page but would still take the keys, and change this entry with that text.
        if (inUse != null) focus(control(inUse));
        buttons();
        reveal();
        relayout();
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    @Override
    public Rect sheetBounds() {
        return sheet;
    }

    /** Whether the cross may close the page: not the first time some text was refused. */
    public boolean leaves() {
        if (draft != null || finish() || leaving) return true;
        leaving = true;
        return false;
    }

    private void buttons() {
        var entry = entry();
        delete.setEnabled(entry != null && list.removable(entry.id()));
        up.setEnabled(chosen > 0);
        down.setEnabled(chosen < shown.size() - 1);
    }

    private void reveal() {
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).entry() == chosen) rows.reveal(i);
    }

    private void focus(Component target) {
        var root = uiRoot();
        if (root != null) root.focus(target);
    }

    /** What the keyboard should be on when the page opens, or null. */
    public Component first() {
        return draft == null || controls.isEmpty() ? null : controls.getFirst().main();
    }

    private void say(String text, boolean wrong) {
        message = text;
        refused = wrong;
        if (!wrong) leaving = false;
        ask(false);
        repaint();
    }

    private void ask(boolean value) {
        sure = value;
        delete.setText(value ? "Sure?" : "Delete");
    }

    /** The line that says what was wrong or done, or empty. */
    public String message() {
        return message;
    }

    // ---- finding an icon ------------------------------------------------------------------------

    /** The icon field in use, also while one of its results is, or null. */
    private TextField iconField() {
        for (var control : controls) {
            if (control.type() != Type.ICON || picks.isEmpty()) continue;
            if (control.main().isFocused() || picks.stream().anyMatch(Component::isFocused)) return (TextField) control.main();
        }
        return null;
    }

    /** What fits the typed words now. */
    private List<IconSearch.Icon> found() {
        var field = iconField();
        if (field == null) return List.of();
        String typed = field.state().text();
        if (field != searched || !typed.equals(query)) {
            searched = field;
            query = typed;
            found = icons.find(typed);
        }
        return found;
    }

    /** One item to pick. */
    private final class Pick extends Component {
        private final int index;

        Pick(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return index < found.size() ? found.get(index).name() : "";
        }

        @Override
        public boolean focusable() {
            return index < found.size();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(IconSearch.STEP), c.clampHeight(IconSearch.STEP));
        }

        private void pick() {
            var field = searched;
            if (field == null || index >= found.size()) return;
            String id = found.get(index).id();
            // The results stay as they are, so the next one can be tried right away.
            query = id;
            field.setText(id);
        }

        /** Not on the press: the press puts the focus here after it was handled. */
        @Override
        public void onPointerUp(PointerEvent event) {
            if (searched != null) focus(searched);
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            pick();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            pick();
            focus(searched);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= found.size()) return;
            Rect b = bounds();
            if (isHovered() || isFocused()) {
                out.strokeRect(b.x(), b.y(), b.width(), b.height(), 1, 0, ctx.theme().color(ThemeTokens.FOCUS_RING));
            }
            out.item(found.get(index).id(), b.x() + 1, b.y() + 1, 16);
        }
    }

    // ---- a new entry ----------------------------------------------------------------------------

    private void begin() {
        if (draft != null) {
            // Pressed again: what is typed stays.
            focus(first());
            return;
        }
        var blank = list.blank();
        if (blank.isEmpty()) return;
        boolean saved = finish();
        if (saved) say("", false);
        draft = new LinkedHashMap<>();
        for (var field : blank) draft.put(field.id(), field.value());
        controls = blank.stream().map(this::control).toList();
        focus(first());
        relayout();
    }

    /** Whether the right side asks for a new entry. */
    public boolean adding() {
        return draft != null;
    }

    private void add() {
        String id;
        try {
            id = list.add(Map.copyOf(draft));
        } catch (IllegalArgumentException wrong) {
            say("Not added: " + wrong.getMessage(), true);
            return;
        }
        focus(create);
        all();
        refresh();
        show(indexOf(id));
        say("Added", false);
    }

    private void cancel() {
        focus(create);
        show(chosen);
    }

    private Control control(Field field) {
        var dots = new ArrayList<Dot>();
        Component main = switch (field.type()) {
            case TEXT -> new Named(field, text -> change(field.id(), text));
            case LINE -> new Finished(field);
            case SWITCH -> new Toggle(field.name(), field.value().equals("true"),
                    on -> change(field.id(), Boolean.toString(on)), true);
            case ICON -> new Named(field, text -> change(field.id(), item(text)));
            case PERCENT -> new Slider(field.name(), FAINTEST, 100, 5, percent(field.value()),
                    value -> change(field.id(), Long.toString(Math.round(value)))).showValue();
            case CHOICE -> {
                var values = field.options().stream().map(EditList.Option::value).toList();
                java.util.function.Function<String, String> names = value -> field.options().get(values.indexOf(value)).name();
                yield values.size() <= STRIP
                        ? new Segmented(field.name(), values, names, field.value(), value -> change(field.id(), value))
                        : new Dropdown(field.name(), values, names, field.value(), value -> change(field.id(), value), true);
            }
            case COLOR -> {
                var hex = new TextField(field.name(), typed(field.value()), text -> {
                    // While six digits are not there yet the old colour stays.
                    String code = text.strip();
                    var color = ColorCode.parse(code);
                    if (color.isPresent() && !code.matches("#?[0-9A-Fa-f]+")) code = ColorCode.code(color.getAsInt(), "");
                    if (code.isEmpty() || color.isPresent()) change(field.id(), code);
                });
                for (int argb : COLORS) dots.add(adopt(new Dot(argb, hex)));
                yield hex;
            }
        };
        return new Control(field.id(), field.name(), field.type(), adopt(main), List.copyOf(dots));
    }

    /** An item as it is saved: a bare lower-case word is one of the game's own. */
    static String item(String typed) {
        String id = typed.strip();
        return id.matches("[a-z0-9_.-]+") ? "minecraft:" + id : id;
    }

    /** A text field that shows a hint while it is empty and keeps its name for narration. */
    private static class Named extends TextField {
        private final String name;

        Named(Field field, Consumer<String> onChange) {
            super(field.hint(), typed(field.value()), onChange);
            name = field.name();
        }

        @Override
        public String label() {
            return name;
        }
    }

    /** Text that counts when Enter is pressed or the focus moves on. */
    private final class Finished extends Named {
        private final String id;

        Finished(Field field) {
            super(field, text -> {
                if (draft != null) draft.put(field.id(), text);
                say("", false);
            });
            id = field.id();
        }

        @Override
        protected void onBlur() {
            // No longer part of the page once the field itself went away.
            if (draft == null && control(id) == this) finish();
        }
    }

    /** Saves text that is typed but not finished yet. False when it was refused. */
    public boolean finish() {
        var entry = entry();
        if (draft != null || entry == null) return true;
        String why = null;
        for (var control : controls) {
            if (control.type() != Type.LINE) continue;
            String text = ((TextField) control.main()).state().text().strip();
            boolean same = entry.fields().stream().anyMatch(f -> f.id().equals(control.id()) && f.value().equals(text));
            // One refused field does not keep the others from being saved.
            if (!same && !change(control.id(), text) && why == null) why = message;
        }
        if (why == null) return true;
        say(why, true);
        return false;
    }

    private static TextEditState typed(String text) {
        var state = new TextEditState();
        state.setText(text);
        return state;
    }

    private static double percent(String value) {
        try {
            return Math.clamp(Integer.parseInt(value), FAINTEST, 100);
        } catch (NumberFormatException damaged) {
            return 100;
        }
    }

    /** The chosen entry, or null when there is none. */
    public final Entry entry() {
        return shown.isEmpty() ? null : shown.get(chosen);
    }

    /** The control of one field of the chosen or new entry, or null. */
    public final Component control(String field) {
        return controls.stream().filter(c -> c.id().equals(field)).map(Control::main).findFirst().orElse(null);
    }

    /** False when the list refused it. */
    private boolean change(String field, String value) {
        if (draft != null) {
            draft.put(field, value);
            say("", false);
            return true;
        }
        var before = entry();
        if (before == null) return true;
        try {
            list.set(before.id(), field, value);
        } catch (IllegalArgumentException wrong) {
            var held = controls.stream().filter(c -> c.id().equals(field)).findFirst().orElse(null);
            // Typed text stays to be corrected; a switch or a choice goes back to what counts.
            if (held != null && !(held.main() instanceof TextField)) show(chosen);
            say("Not saved: " + wrong.getMessage(), true);
            return false;
        }
        say("", false);
        reread(before.id());
        var after = entry();
        if (after == null || !after.id().equals(before.id())) return true;
        // One field can move another, as a kind brings its own marker, or bring one along. The one in use stays.
        var next = new ArrayList<Control>();
        Component focused = null;
        for (var now : after.fields()) {
            var old = controls.stream().filter(c -> c.id().equals(now.id())).findFirst().orElse(null);
            if (old != null && (now.id().equals(field) || before.fields().contains(now))) {
                next.add(old);
                continue;
            }
            var made = control(now);
            if (old != null && old.focused()) focused = made.main();
            next.add(made);
        }
        if (!next.equals(controls)) {
            controls = List.copyOf(next);
            if (focused != null) focus(focused);
            relayout();
        }
        return true;
    }

    private int indexOf(String id) {
        for (int i = 0; i < shown.size(); i++) if (shown.get(i).id().equals(id)) return i;
        return -1;
    }

    /** Reads the list again and stays on the same entry, wherever it went. */
    private void reread(String id) {
        refresh();
        int at = indexOf(id);
        if (at < 0) show(chosen);
        else chosen = at;
        buttons();
        repaint();
    }

    private void move(int by) {
        var entry = entry();
        if (entry == null || !list.ordered() || chosen + by < 0 || chosen + by >= shown.size() || !finish()) return;
        try {
            String id = list.move(entry.id(), by);
            say("", false);
            reread(id);
            reveal();
        } catch (IllegalArgumentException wrong) {
            say(wrong.getMessage(), true);
        }
    }

    private void delete() {
        var gone = entry();
        if (gone == null) return;
        if (!sure) {
            say("", false);
            ask(true);
            return;
        }
        ask(false);
        try {
            list.remove(gone.id());
        } catch (IllegalArgumentException wrong) {
            say(wrong.getMessage(), true);
            return;
        }
        refresh();
        show(chosen);
        if (shown.isEmpty() && addable()) focus(create);
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        if (cover() != null) return list.title() + ", " + cover().label();
        return list.title() + ", " + (draft != null ? "new" : entry() == null ? "none here" : entry().name())
                + (message.isEmpty() ? "" : ", " + message);
    }

    @Override
    public List<Component> children() {
        if (cover() != null) {
            var all = new ArrayList<>(tools());
            all.add(close);
            all.add(cover());
            return all;
        }
        var all = new ArrayList<Component>(List.of(rows));
        if (addable()) all.add(create);
        all.addAll(listActions());
        if (searchable()) all.add(search);
        for (var control : controls) {
            all.addAll(control.dots());
            all.add(control.main());
            // Beside their field, so Tab goes from the words to what they found.
            if (control.main() == iconField()) all.addAll(picks.subList(0, Math.min(room, found().size())));
        }
        if (draft != null) {
            all.add(add);
            all.add(cancel);
        } else if (entry() != null) {
            if (list.ordered()) {
                all.add(up);
                all.add(down);
            } else all.addAll(actions());
            all.add(delete);
        }
        all.addAll(tools());
        all.add(close);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        sheet = SheetFrame.centred(b, MAX_W, MAX_H);
        frame.place(sheet, null, true, ctx);
        frame.bar(list.title(), shown.isEmpty() ? "" : Integer.toString(shown.size()), searchable() && cover() == null ? search : null,
                tools(), ctx);
        Rect body = frame.body();
        // It has its own actions, in the same foot.
        if (cover() != null) {
            cover().setBounds(new Rect(body.x(), body.y(), body.width(), frame.foot().y() + (SheetFrame.FOOT + SheetFrame.CONTROL) / 2 - body.y()), ctx);
        }
        float top = body.y(), bottom = body.bottom(), right = body.right();
        float listW = Math.min(LIST_W, Math.round(sheet.width() * 0.35f));
        rows.setBounds(new Rect(body.x(), top, listW, body.height()), ctx);
        var usual = new ArrayList<Component>();
        if (cover() == null) {
            if (addable()) usual.add(create);
            if (draft == null && entry() != null) {
                if (list.ordered()) usual.addAll(List.of(up, down));
                else usual.addAll(actions());
            }
            usual.addAll(listActions());
        }
        boolean chosenOne = cover() == null && draft == null && entry() != null;
        boolean asking = cover() == null && draft != null;
        frame.foot(usual, chosenOne ? delete : asking ? cancel : null, asking ? add : null, ctx);
        room = Math.max(0, (int) ((right - rows.bounds().right() - PAD - 2) / IconSearch.STEP));
        for (var pick : picks) {
            pick.setBounds(new Rect(rows.bounds().right() + PAD + 2 + pick.index * IconSearch.STEP, top, IconSearch.STEP, IconSearch.STEP), ctx);
        }
        float cx = valuesX(ctx), y = top + 30;
        float step = controls.size() < 2 ? STEP : Math.min(STEP, (float) Math.floor((bottom - 16 - y) / (controls.size() - 1)));
        for (int i = 0; i < controls.size(); i++) {
            var control = controls.get(i);
            float at = y + i * step;
            if (!control.dots().isEmpty()) {
                float colorW = 52, gap = Math.min(18, (right - cx - colorW - 4) / control.dots().size());
                for (int d = 0; d < control.dots().size(); d++) control.dots().get(d).setBounds(new Rect(cx + d * gap, at, 16, 16), ctx);
                control.main().setBounds(new Rect(right - colorW, at, colorW, 16), ctx);
                continue;
            }
            float from = control.type() == Type.ICON ? cx + 20 : cx;
            float width = control.type() == Type.SWITCH ? control.main().measure(ctx, Constraints.UNBOUNDED).width() : right - from;
            control.main().setBounds(new Rect(from, at, width, 16), ctx);
        }
    }

    private float valuesX(UiContext ctx) {
        float widest = 0;
        for (var control : controls) widest = Math.max(widest, ctx.measurer().width(control.name(), TextStyle.BODY));
        return rows.bounds().right() + PAD + widest + 10;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (cover() != null) {
            if (event.key() != Key.ESCAPE) return false;
            uncover();
            return true;
        }
        switch (event.key()) {
            case UP, DOWN -> {
                int by = event.key() == Key.UP ? -1 : 1;
                // A click on the list leaves a new entry, a stray arrow does not.
                if (draft != null) return true;
                if (event.ctrl()) move(by);
                else step(by);
            }
            case ENTER -> {
                if (draft != null) add();
                else finish();
            }
            case ESCAPE -> {
                if (search.isFocused() && !search.state().text().isEmpty()) {
                    search.setText("");
                    return true;
                }
                // Text that cannot be saved is said once before the screen closes over it.
                if (draft == null) return !refused && !finish();
                if (shown.isEmpty()) return false;
                cancel();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** The slash opens the search, as in the settings. */
    @Override
    public boolean onChar(int codePoint) {
        if (codePoint != '/' || !searchable() || cover() != null) return false;
        focus(search);
        return true;
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        frame.paint(out, ctx);
        if (cover() != null) {
            for (Component child : children()) child.paint(out, ctx);
            return;
        }
        Rect box = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, box.x() - 1, box.y() - 1, box.width() + 2, box.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        if (sure && !delete.isFocused()) ask(false);
        for (Component child : children()) child.paint(out, ctx);
        var entry = entry();
        if (lines.isEmpty()) text(out, ctx, words.isEmpty() ? "None here" : "No match", box.x() + 6, box.y() + 6, box.width() - 12, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
        float x = box.right() + PAD + 2, width = sheet.right() - PAD - x;
        if (draft == null && entry == null) {
            text(out, ctx, list.hint(), x, box.y() + 6, width, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            return;
        }
        String line = !message.isEmpty() ? message : draft != null ? list.hint() : entry.detail();
        ColorRef color = refused ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED;
        if (refused && ctx.measurer().width(line, TextStyle.CAPTION) > width) {
            // Long reasons take the name's line too, so none of it is cut.
            int cut = line.length();
            while (cut > 0 && ctx.measurer().width(line.substring(0, cut), TextStyle.CAPTION) > width) cut = line.lastIndexOf(' ', cut - 1);
            if (cut > 0) {
                text(out, ctx, line.substring(0, cut), x, box.y() + 1, width, TextStyle.CAPTION, color);
                line = line.substring(cut + 1);
            }
        } else if (!found().isEmpty() && !refused) {
            // The results stand where the name does while an icon is looked for.
            line = "";
            String name = picks.stream().filter(pick -> pick.index < found.size() && (pick.isHovered() || pick.isFocused()))
                    .map(Pick::label).findFirst().orElse("Click one to use it");
            text(out, ctx, name, x, box.y() + 19, width, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        } else {
            text(out, ctx, draft != null ? "New" : entry.name(), x, box.y(), width, TextStyle.MEDIUM, ThemeTokens.TEXT);
        }
        text(out, ctx, line, x, box.y() + 12, width, TextStyle.CAPTION, color);
        for (var control : controls) {
            Rect at = control.main().bounds();
            text(out, ctx, control.name(), x, at.y() + 4, width, TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
            if (control.type() == Type.ICON) out.item(item(((TextField) control.main()).state().text()), at.x() - 20, at.y(), 16);
        }
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    /** One colour to pick. */
    private final class Dot extends Component {
        private final int argb;
        private final TextField color;

        Dot(int argb, TextField color) {
            this.argb = argb;
            this.color = color;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return String.format(Locale.ROOT, "Color %06X", argb & 0xFFFFFF);
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(16), c.clampHeight(16));
        }

        private void pick() {
            color.setText(String.format(Locale.ROOT, "%06X", argb & 0xFFFFFF));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            pick();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            pick();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean now = draft == null && entry() != null && (entry().argb() & 0xFFFFFF) == (argb & 0xFFFFFF);
            float inset = now ? 2 : isHovered() ? 2 : 3;
            if (now || focusVisible()) out.strokeRect(b.x(), b.y(), 16, 16, 1, 0, theme.color(ThemeTokens.FOCUS_RING));
            out.fillRect(b.x() + inset, b.y() + inset, 16 - 2 * inset, 16 - 2 * inset, 0, argb);
        }
    }

    private final class Row extends Component {
        private final int index;

        Row(int index) {
            this.index = index;
        }

        private Line line() {
            return lines.get(index);
        }

        @Override
        public Role role() {
            return line().entry() < 0 ? Role.TOGGLE : Role.BUTTON;
        }

        @Override
        public String label() {
            return line().entry() < 0 ? line().group() : shown.get(line().entry()).name();
        }

        @Override
        public String valueText() {
            return line().entry() >= 0 ? "" : line().shown() ? "on" : "off";
        }

        @Override
        public boolean focusable() {
            return line().entry() < 0;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(ROW_H));
        }

        private void press() {
            if (line().entry() >= 0) {
                select(line().entry());
                return;
            }
            var before = entry();
            list.show(line().group(), !line().shown());
            if (before != null) reread(before.id());
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            press();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            press();
            // The rows were made again: the keyboard stays on this heading.
            if (focusable()) focus(rows.row(index));
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= lines.size()) return;
            Rect b = bounds();
            var line = line();
            if (line.entry() < 0) {
                String state = line.shown() ? "On" : "Off";
                float w = ctx.measurer().width(state, TextStyle.MEDIUM);
                if (isHovered() || focusVisible()) Marks.row(out, ctx.theme(), b, false, true);
                text(out, ctx, line.group(), b.x() + 6, b.y() + 5, b.width() - w - 16, TextStyle.MEDIUM, ThemeTokens.ACCENT_TEXT);
                text(out, ctx, state, b.right() - w - 5, b.y() + 5, w + 2, TextStyle.MEDIUM,
                        line.shown() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED);
                return;
            }
            boolean selected = draft == null && line.entry() == chosen;
            Marks.row(out, ctx.theme(), b, selected, isHovered());
            var entry = shown.get(line.entry());
            boolean on = line.shown() && entry.on();
            float left = 6;
            if (!entry.icon().isEmpty()) {
                out.item(entry.icon(), b.x() + 5, b.y() + 3, 12);
                left = 21;
            } else if (entry.argb() != 0) {
                out.fillRect(b.x() + 7, b.y() + 5, 8, 8, 0, on ? entry.argb() : entry.argb() & 0xFFFFFF | 0x50000000);
                left = 20;
            }
            text(out, ctx, entry.name(), b.x() + left, b.y() + 4, b.width() - left - 4, TextStyle.BODY,
                    !on ? ThemeTokens.TEXT_DISABLED : selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        }
    }
}
