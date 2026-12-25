package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.ShareCode;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.studio.Form.Cell;
import io.github.maltenn.skyblockultimate.core.studio.Names.Entry;
import io.github.maltenn.skyblockultimate.core.studio.Names.Kind;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Where players build their own widgets and rules: the entries left, the chosen one right. A finished
 * change is saved when its field is left; one that cannot be saved yet says why and waits. Entries
 * nobody changes are never written again.
 */
@SuppressWarnings("this-escape")
public final class StudioPage extends Component implements CloseButton.Host {
    static final float MAX_W = 560, MAX_H = 320, PAD = 8, LIST_W = 140, FOOT = 18, WELL = 62;

    /** What only the game can do. */
    public interface Host {
        /** What a value of a widget looks like in its preview, if any widget of the mod shows it. */
        default Optional<Object> sample(Id value) {
            return Optional.empty();
        }

        /** Draws a card as the HUD does, at the origin. */
        Size card(Element card, DrawList out);

        void pickSound(String rule, Supplier<String> spec, Consumer<String> save);

        void openHud();

        /** Clears the view for a moment and runs this, so its alerts are seen where they appear. */
        void demo(Runnable effect);

        void play(SoundChoice choice);

        /** Why a sound would not be heard, or empty. */
        default String soundNote() {
            return "";
        }
    }

    /** What the page still knows when it is opened again: where it was, and what could not be saved yet. */
    public static final class Memory {
        private boolean rules;
        private String widget = "";
        private String rule = "";
        private final Map<String, WidgetDraft> widgets = new HashMap<>();
        private final Map<String, RuleDraft> ruleDrafts = new HashMap<>();
    }

    private enum View { EDIT, EXAMPLES, PICK, SHARED }

    private final CustomContent content;
    private final Values values;
    private final Names names;
    private final Host host;
    private final Memory memory;

    private final Segmented tabs;
    private final CloseButton close = adopt(new CloseButton());
    private final Rows list = adopt(new Rows("List", 18, this::select, ignored -> focusForm(), false));
    private final Button create = adopt(new Button("New", this::examples));
    private final Rows starts = adopt(new Rows("Start from an example", 27, ignored -> { }, this::start, true));
    private final Form form = adopt(new Form());
    private final Button extra = adopt(new Button("Move", this::extra));
    /** Copies the chosen entry as a code, or reads one while the examples show. */
    private final Button code = adopt(new Button("Copy code", this::code));
    private final Button delete = adopt(new Button("Delete", this::delete));

    private View view = View.EDIT;
    private Picker picker;
    private SharePreview shared;
    private Runnable afterPick = () -> { };
    private WidgetDraft widget;
    private RuleDraft rule;
    private Map<String, Component> controls = new HashMap<>();
    private String message = "";
    /** The keys of the rows the list shows. */
    private List<String> shownKeys = List.of();
    private int seen;
    private boolean sure;
    /** From the screen, once it has laid the page out. */
    private io.github.maltenn.skyblockultimate.core.ui.input.Clipboard clipboard;
    private Rect sheet = Rect.EMPTY;
    private Rect right = Rect.EMPTY;
    private Rect well = Rect.EMPTY;

    /** @param rules whether it opens on the rules, or null for where it was */
    public StudioPage(CustomContent content, Values values, Names names, Host host, Memory memory, Boolean rules) {
        this.content = content;
        this.values = values;
        this.names = names;
        this.host = host;
        this.memory = memory;
        if (rules != null) memory.rules = rules;
        names.learn(values.published(), id -> values.get(id).orElse(null));
        meanwhile();
        tabs = adopt(new Segmented("Show", List.of("widgets", "rules"), v -> v.equals("rules") ? "Rules" : "Widgets",
                memory.rules ? "rules" : "widgets", v -> tab(v.equals("rules"))));
        open();
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    // ---- the entries ----------------------------------------------------------------------------

    /** Every entry's key: the widget's id or the rule's name. The new one that is not saved yet is "". */
    private List<String> keys() {
        var keys = new ArrayList<>(memory.rules ? content.rules().stream().map(Rule::name).toList()
                : content.widgets().stream().map(CustomWidget::id).toList());
        if ((memory.rules ? memory.ruleDrafts : memory.widgets).containsKey("")) keys.add("");
        return keys;
    }

    private String key() {
        return memory.rules ? memory.rule : memory.widget;
    }

    private void open() {
        var keys = keys();
        if (keys.isEmpty()) {
            widget = null;
            rule = null;
            view = View.EXAMPLES;
            showStarts();
        } else {
            show(keys.contains(key()) ? key() : keys.getFirst());
        }
        refresh();
    }

    /**
     * A command may have changed or removed entries. An edit that waits here stays, on top of what the command
     * made of the other fields. One whose entry was removed goes with it.
     */
    private void meanwhile() {
        seen = content.revision();
        memory.widgets.values().removeIf(d -> d.saved != null && !still(d));
        memory.ruleDrafts.values().removeIf(d -> d.saved != null && !still(d));
    }

    private boolean still(WidgetDraft draft) {
        var now = content.widgets().stream().filter(w -> w.id().equals(draft.saved.id())).findFirst();
        if (now.isPresent() && now.get() != draft.saved) draft.rebase(now.get());
        return now.isPresent();
    }

    private boolean still(RuleDraft draft) {
        var now = content.rules().stream().filter(r -> r.name().equals(draft.saved.name())).findFirst();
        if (now.isPresent() && now.get() != draft.saved) draft.rebase(now.get());
        return now.isPresent();
    }

    /** The same for the entry on the page, when something changed while it is open. */
    private void catchUp() {
        if (seen == content.revision()) return;
        meanwhile();
        // Nothing of the entries shows. They are read again when the code is added or not.
        if (view == View.SHARED) return;
        if (rule == null && widget == null) {
            refresh();
            return;
        }
        boolean there = rule != null ? rule.saved == null || still(rule) : widget.saved == null || still(widget);
        if (view == View.PICK) {
            // It refers to the entry, which may be gone.
            view = View.EDIT;
            picker = null;
        }
        if (!there) {
            rule = null;
            widget = null;
            open();
            return;
        }
        controls = new HashMap<>();
        build();
        refresh();
    }

    private void tab(boolean rules) {
        if (rules == memory.rules) return;
        commit();
        memory.rules = rules;
        view = View.EDIT;
        open();
    }

    private void select(int index) {
        String to = shownKeys.get(index);
        if (view == View.EDIT && to.equals(key())) return;
        commit();
        if (!to.isEmpty() && !keys().contains(to)) {
            open();
            return;
        }
        // A new entry that was just finished has its own key now.
        show(to.isEmpty() && !keys().contains("") ? key() : to);
        refresh();
    }

    private void show(String key) {
        view = View.EDIT;
        say("");
        controls = new HashMap<>();
        form.toTop();
        if (memory.rules) {
            memory.rule = key;
            widget = null;
            rule = memory.ruleDrafts.containsKey(key) ? memory.ruleDrafts.get(key)
                    : new RuleDraft(content.rules().stream().filter(r -> r.name().equals(key)).findFirst().orElseThrow());
        } else {
            memory.widget = key;
            rule = null;
            widget = memory.widgets.containsKey(key) ? memory.widgets.get(key)
                    : new WidgetDraft(content.widgets().stream().filter(w -> w.id().equals(key)).findFirst().orElseThrow());
        }
        extra.setText(memory.rules ? "Try it" : "Move");
        build();
    }

    private void refresh() {
        var items = new ArrayList<Rows.Item>();
        var keys = keys();
        if (memory.rules) {
            var byName = new HashMap<String, Rule>();
            content.rules().forEach(r -> byName.put(r.name(), r));
            for (String key : keys) {
                var draft = memory.ruleDrafts.get(key);
                items.add(draft != null ? new Rows.Item(named(draft.name), "", "Not saved", true)
                        : new Rows.Item(key, "", byName.get(key).enabled() ? "" : "Off", false));
            }
        } else {
            var byId = new HashMap<String, CustomWidget>();
            content.widgets().forEach(w -> byId.put(w.id(), w));
            for (String key : keys) {
                var draft = memory.widgets.get(key);
                items.add(draft != null ? new Rows.Item(named(draft.name), "", "Not saved", true)
                        : new Rows.Item(byId.get(key).title(), "", "", false));
            }
        }
        shownKeys = keys;
        list.set(items, view == View.EXAMPLES ? -1 : keys.indexOf(key()));
        code.setText(view == View.EXAMPLES ? "Paste code" : "Copy code");
        relayout();
    }

    private static String named(String name) {
        return name.isBlank() ? "No name" : name;
    }

    // ---- saving ---------------------------------------------------------------------------------

    private String problem() {
        return rule != null ? rule.problem(content.rules()) : widget != null ? widget.problem(content.widgets()) : "";
    }

    /** Saves what was changed, if it can be. What cannot stays here and is marked in the list. */
    public void commit() {
        catchUp();
        if (view == View.SHARED || rule == null && widget == null) return;
        String before = key();
        boolean waited = rule != null ? memory.ruleDrafts.containsKey(before) : memory.widgets.containsKey(before);
        // First: what nobody touched is never in the way, however it was written.
        if (rule != null ? !rule.changed() : !widget.changed()) {
            if (waited) forget(before);
            return;
        }
        String problem = problem();
        if (!problem.isEmpty()) {
            if (rule != null) memory.ruleDrafts.put(before, rule);
            else memory.widgets.put(before, widget);
            refresh();
            return;
        }
        try {
            if (rule != null) {
                var made = rule.build();
                if (rule.saved == null) content.putRule(made);
                else content.putRule(rule.saved.name(), made);
                rule.saved = made;
                memory.rule = made.name();
            } else {
                var made = widget.build(content.widgets());
                content.putWidget(made);
                widget.saved = made;
                memory.widget = made.id();
            }
        } catch (IllegalArgumentException refused) {
            // The most there can be, as the commands say it.
            say("Not saved: " + refused.getMessage());
            if (rule != null) memory.ruleDrafts.put(before, rule);
            else memory.widgets.put(before, widget);
            refresh();
            return;
        }
        seen = content.revision();
        forget(before);
    }

    private void forget(String key) {
        (memory.rules ? memory.ruleDrafts : memory.widgets).remove(key);
        refresh();
    }

    private void changed() {
        say("");
        repaint();
    }

    private void say(String text) {
        message = text;
        sure = false;
        delete.setText("Delete");
        repaint();
    }

    private void delete() {
        if (!sure) {
            say("");
            sure = true;
            delete.setText("Sure?");
            repaint();
            return;
        }
        catchUp();
        if (!sure || rule == null && widget == null) return;
        String key = key();
        int at = keys().indexOf(key);
        if (memory.rules) {
            if (rule.saved != null) content.removeRule(rule.saved.name());
            memory.ruleDrafts.remove(key);
        } else {
            if (widget.saved != null) content.removeWidget(widget.saved.id());
            memory.widgets.remove(key);
        }
        seen = content.revision();
        rule = null;
        widget = null;
        var left = keys();
        if (memory.rules) memory.rule = left.isEmpty() ? "" : left.get(Math.min(at, left.size() - 1));
        else memory.widget = left.isEmpty() ? "" : left.get(Math.min(at, left.size() - 1));
        open();
        focus(view == View.EXAMPLES ? starts : list);
    }

    // ---- a new one ------------------------------------------------------------------------------

    private void examples() {
        commit();
        int most = memory.rules ? CustomContent.MAX_RULES : CustomContent.MAX_WIDGETS;
        if (keys().size() >= most) {
            say(most + " is the most. Delete one first");
            return;
        }
        if (keys().contains("")) {
            // One unfinished entry at a time.
            show("");
            refresh();
            say("Finish this one first");
            return;
        }
        view = View.EXAMPLES;
        say("");
        showStarts();
        refresh();
        focus(starts);
    }

    private void showStarts() {
        var items = new ArrayList<Rows.Item>();
        items.add(new Rows.Item(memory.rules ? "Empty rule" : "Empty widget", "Build it yourself", "", false));
        if (memory.rules) {
            for (var example : Examples.RULES) {
                items.add(new Rows.Item(example.rule().name(), example.line(), example.seen() ? "" : "Not tested live", false));
            }
        } else {
            for (var example : Examples.WIDGETS) {
                var preview = preview(example);
                items.add(new Rows.Item(example.title(), String.join("  ", preview.lines()), preview.made().isEmpty() ? "" : "Example values", false));
            }
        }
        starts.set(items, 0);
    }

    private void start(int index) {
        if (memory.rules) {
            if (index == 0) rule = new RuleDraft(free("My rule"));
            else {
                rule = new RuleDraft(Examples.RULES.get(index - 1).rule());
                rule.saved = null;
                rule.name = free(rule.name);
            }
            memory.ruleDrafts.put("", rule);
        } else {
            if (index == 0) widget = new WidgetDraft(free("My widget"), List.of(""), null);
            else {
                widget = new WidgetDraft(Examples.WIDGETS.get(index - 1));
                widget.saved = null;
                widget.name = free(widget.name);
            }
            memory.widgets.put("", widget);
        }
        show("");
        if (index > 0) commit();
        refresh();
        focus(index > 0 ? control("name") : control(memory.rules ? "chat" : "line0"));
    }

    // ---- codes ----------------------------------------------------------------------------------

    private void code() {
        if (view == View.EXAMPLES) {
            if (clipboard != null) paste(clipboard.get());
            return;
        }
        commit();
        String problem = problem();
        if (!problem.isEmpty() || clipboard == null) return;
        try {
            clipboard.set(rule != null ? ShareCode.of(rule.build()) : ShareCode.of(widget.build(content.widgets())));
            say("Copied. Send it to a friend");
        } catch (IllegalArgumentException wrong) {
            say("Not copied: " + wrong.getMessage());
        }
    }

    /** Shows what a code holds and asks. Says why when it holds nothing that can be added. */
    public void paste(String text) {
        commit();
        var read = ShareCode.read(text);
        if (read instanceof ShareCode.Read.Failed failed) {
            say(failed.why());
            return;
        }
        boolean rules = read instanceof ShareCode.Read.OneRule;
        int most = rules ? CustomContent.MAX_RULES : CustomContent.MAX_WIDGETS;
        if ((rules ? content.rules().size() : content.widgets().size()) >= most) {
            say(most + " is the most. Delete one first");
            return;
        }
        names.learn(values.published(), id -> values.get(id).orElse(null));
        shared = adopt(switch (read) {
            case ShareCode.Read.OneRule(Rule one) -> new SharePreview("Add rule \"" + one.name() + "\"?", ShareFacts.of(one, names), null,
                    ShareFacts.twin(one, content.rules()).map(mine -> "You have the same: " + mine).orElse("It sends nothing to the server"),
                    () -> add(one), this::unshare);
            case ShareCode.Read.Widget(CustomWidget one) -> new SharePreview("Add widget \"" + one.title() + "\"?", ShareFacts.of(one, names),
                    (out, ctx, at) -> paintPreview(out, ctx, at, preview(one), false),
                    ShareFacts.twin(one, content.widgets()).map(mine -> "You have the same: " + mine).orElse(""),
                    () -> add(one), this::unshare);
            case ShareCode.Read.Failed failed -> throw new IllegalStateException(failed.why());
        });
        view = View.SHARED;
        relayout();
        focus(shared.first());
    }

    private void unshare() {
        view = View.EDIT;
        shared = null;
        open();
        focus(first());
    }

    /** Beside what is there: the new one gets a name and an id that nothing else has. */
    private void add(CustomWidget one) {
        memory.rules = false;
        String name = free(one.title(), CustomWidget.MAX_NAME);
        String id = WidgetDraft.id(name, content.widgets());
        if (put(() -> content.putWidget(new CustomWidget(id, one.lines(), one.showIf(), id.equals(name) ? Optional.empty() : Optional.of(name))))) {
            memory.widget = id;
        }
        added("Added. Move puts it in its place");
    }

    private void add(Rule one) {
        memory.rules = true;
        String name = free(one.name(), RuleDraft.LONGEST_NAME);
        if (put(() -> content.putRule(new Rule(name, true, one.when(), one.condition(), one.title(), one.chat(), one.sound(),
                one.cooldownSeconds(), one.hide(), one.replace(), one.line(), one.toast(), one.soundChoice(), one.look())))) {
            memory.rule = name;
        }
        added("Added and on");
    }

    private String refused = "";

    private boolean put(Runnable change) {
        try {
            refused = "";
            change.run();
            return true;
        } catch (IllegalArgumentException full) {
            refused = "Not added: " + full.getMessage();
            return false;
        }
    }

    private void added(String done) {
        seen = content.revision();
        tabs.show(memory.rules ? "rules" : "widgets");
        unshare();
        say(refused.isEmpty() ? done : refused);
    }

    private String free(String name) {
        return free(name, memory.rules ? RuleDraft.LONGEST_NAME : CustomWidget.MAX_NAME);
    }

    private String free(String name, int most) {
        var taken = new LinkedHashSet<String>();
        content.rules().forEach(r -> { if (memory.rules) taken.add(r.name().toLowerCase(java.util.Locale.ROOT)); });
        content.widgets().forEach(w -> { if (!memory.rules) taken.add(w.title().toLowerCase(java.util.Locale.ROOT)); });
        String free = name;
        for (int i = 2; taken.contains(free.toLowerCase(java.util.Locale.ROOT)); i++) {
            String end = " " + i;
            free = name.substring(0, Math.min(name.length(), most - end.length())).strip() + end;
        }
        return free;
    }

    private void extra() {
        commit();
        if (!memory.rules) {
            host.openHud();
            return;
        }
        if (rule == null || !problem().isEmpty()) return;
        var made = rule.build();
        var fields = rule.example(names, rule.start == RuleDraft.Start.EVENT ? content.lastFields(Id.of(rule.event)) : Map.of());
        var notes = new ArrayList<String>();
        if (made.hide()) notes.add("The line would be hidden");
        if (!content.holds(made, fields)) notes.add("Its \"Only when\" is not met now");
        if (made.soundChoice().isPresent() && !host.soundNote().isEmpty()) notes.add(host.soundNote());
        say(String.join(". ", notes));
        boolean shows = made.title().isPresent() || made.line().isPresent() || made.toast().isPresent()
                || made.chat().isPresent() || made.replace().isPresent();
        Runnable effect = () -> content.attempt(made, fields, host::play);
        if (shows) host.demo(effect);
        else effect.run();
    }

    // ---- the fields of the chosen one -----------------------------------------------------------

    /** A control of the chosen entry by its short name, or null. */
    public Component control(String id) {
        return controls.get(id);
    }

    @SuppressWarnings("unchecked")
    private <C extends Component> C keep(String id, Supplier<C> made) {
        return (C) controls.computeIfAbsent(id, ignored -> made.get());
    }

    private void build() {
        form.set(memory.rules ? ruleRows() : widgetRows());
        relayout();
    }

    /** After a choice that changes what else can be asked. */
    private void rebuilt() {
        build();
        changed();
        commit();
    }

    private static Form.Row row(String label, Cell... cells) {
        return new Form.Row(label, List.of(cells));
    }

    private List<Form.Row> widgetRows() {
        var rows = new ArrayList<Form.Row>();
        rows.add(row("Name", new Cell(keep("name", () -> new PlainField("Name", "", widget.name, CustomWidget.MAX_NAME, text -> {
            widget.name = text;
            changed();
        }, this::commit)), 0)));
        for (int i = 0; i < widget.lines.size(); i++) {
            int line = i;
            var field = keep("line" + i, () -> new TemplateField("Line " + (line + 1), "Text or a value", widget.lines.get(line), this::valueName, text -> {
                widget.lines.set(line, text);
                changed();
            }, this::commit));
            var cells = new ArrayList<>(List.of(new Cell(field, 0), new Cell(value("line" + i, field, true), -1)));
            if (widget.lines.size() > 1) cells.add(new Cell(keep("remove" + i, () -> new CrossButton("Remove line " + (line + 1), () -> removeLine(line))), 14));
            rows.add(new Form.Row("Line " + (i + 1), cells));
        }
        if (widget.lines.size() < CustomContent.MAX_LINES) {
            rows.add(row("", new Cell(keep("add", () -> new Button("Add line", () -> addLine(widget.lines.size()))), -1)));
        }
        rows.addAll(conditionRows("Show", widget.showIf));
        return rows;
    }

    private void dropLines() {
        controls.keySet().removeIf(k -> k.matches("(line|value|remove).*"));
    }

    private void addLine(int at) {
        if (widget.lines.size() >= CustomContent.MAX_LINES) return;
        widget.lines.add(at, "");
        dropLines();
        build();
        changed();
        focus(control("line" + at));
    }

    private void removeLine(int at) {
        widget.lines.remove(at);
        dropLines();
        rebuilt();
        focus(control("line" + Math.min(at, widget.lines.size() - 1)));
    }

    /** The button that puts a value where the field's caret is. */
    private Component value(String id, TemplateField field, boolean named) {
        return keep("value" + id, () -> new Button("Value", () -> pickValue("Insert value", "Insert", true, "", (entry, format) -> {
            boolean first = named && field.state().text().isEmpty();
            field.insert(first ? entry.name() + ": " : "", Samples.placeholder(entry.id(), format));
            commit();
        }, field)));
    }

    private String valueName(String id) {
        return fields().contains(id) ? Names.field(id).name() : names.name(id);
    }

    private List<String> fields() {
        return rule == null ? List.of() : rule.fields(names);
    }

    private String condition() {
        return rule != null ? rule.condition : widget.showIf;
    }

    private String keptCondition() {
        return rule != null ? rule.before : widget.before;
    }

    private void keepCondition(String source, Conditions picked) {
        if (rule != null) {
            rule.before = source;
            rule.beforePicked = picked;
        } else {
            widget.before = source;
            widget.beforePicked = picked;
        }
    }

    private Conditions picked() {
        return rule != null ? rule.picked : widget.picked;
    }

    private void condition(String source, Conditions picked) {
        if (rule != null) {
            rule.condition = source;
            rule.picked = picked;
        } else {
            widget.showIf = source;
            widget.picked = picked;
        }
    }

    private void condition(Conditions next) {
        condition(next.problem().isEmpty() ? next.source() : "", next);
    }

    private Kind kind(String id) {
        return fields().contains(id) ? Samples.fieldKind(id) : names.value(id).map(Entry::kind).orElse(Kind.TEXT);
    }

    /** The comparisons the builder shows, or empty when the condition says more than it can. */
    private Optional<Conditions> simple() {
        return picked() != null ? Optional.of(picked()) : Conditions.read(condition(), this::kind);
    }

    private List<Form.Row> conditionRows(String label, String source) {
        var rows = new ArrayList<Form.Row>();
        rows.add(row(label, new Cell(keep("only", () -> new Segmented(label, List.of("always", "when"),
                v -> v.equals("when") ? "Only when" : "Always", source == null ? "always" : "when", v -> {
            dropCondition();
            if (v.equals("always")) {
                keepCondition(condition(), picked());
                condition(null, null);
            } else if (keptCondition() != null) {
                condition(keptCondition(), rule != null ? rule.beforePicked : widget.beforePicked);
            } else {
                condition(Conditions.blank());
            }
            rebuilt();
        })), -1)));
        if (source == null) return rows;
        var simple = simple();
        if (simple.isEmpty()) {
            rows.add(row("", new Cell(keep("raw", () -> new PlainField("Only when", "", source, 500, text -> {
                condition(text, null);
                changed();
            }, this::commit)), 0)));
            return rows;
        }
        for (int i = 0; i < simple.get().parts().size(); i++) rows.add(new Form.Row("", comparison(i, simple.get().parts())));
        var more = new ArrayList<Cell>();
        if (simple.get().parts().size() > 1) {
            more.add(new Cell(keep("join", () -> new Segmented("Needs", List.of("all", "any"), v -> v.equals("any") ? "Any of these" : "All of these",
                    simple.get().any() ? "any" : "all", v -> {
                condition(simple().orElseThrow().any(v.equals("any")));
                changed();
                commit();
            })), -1));
        }
        if (simple.get().parts().size() < Conditions.MOST) {
            more.add(new Cell(keep("another", () -> new Button("Add another", () -> {
                condition(simple().orElseThrow().add());
                dropCondition();
                build();
                changed();
                focus(control(part("compare", simple().orElseThrow().parts().size() - 1)));
            })), -1));
        }
        if (!more.isEmpty()) rows.add(new Form.Row("", more));
        return rows;
    }

    private static String part(String control, int at) {
        return at == 0 ? control : control + at;
    }

    private Condition part(int at) {
        return simple().orElseThrow().parts().get(at);
    }

    private void part(int at, Condition next) {
        condition(simple().orElseThrow().with(at, next));
    }

    private List<Cell> comparison(int at, List<Condition> parts) {
        var now = parts.get(at);
        var cells = new ArrayList<Cell>();
        String compare = part("compare", at);
        cells.add(new Cell(keep(compare, () -> new PickButton("Value to compare",
                () -> simple().map(c -> c.parts().get(at)).filter(c -> !c.value().isEmpty()).map(c -> valueName(c.value())).orElse(""), "Pick a value",
                () -> pickValue("Compare", "Use", false, part(at).value(), (entry, format) -> compare(at, entry), control(compare)))), 0));
        if (now.kind() == Kind.YESNO) {
            cells.add(new Cell(keep(part("yes", at), () -> new Segmented("Is", List.of("true", "false"), v -> v.equals("true") ? "Yes" : "No",
                    now.to().equals("false") ? "false" : "true", v -> {
                part(at, part(at).to(v));
                changed();
                commit();
            })), -1));
        } else {
            cells.add(new Cell(keep(part("op", at), () -> new Dropdown("How to compare", Condition.ops(now.kind()), Condition::words, now.op(), v -> {
                part(at, part(at).op(v));
                changed();
                commit();
            }, true)), 74));
            cells.add(new Cell(keep(part("to", at), () -> new PlainField("Compare with", now.kind() == Kind.TEXT ? "Text" : now.kind() == Kind.TIME ? "Such as 5m" : "Number", now.to(), 200, text -> {
                part(at, part(at).to(text));
                changed();
            }, this::commit).numbers(now.kind() == Kind.NUMBER)), 72));
        }
        if (parts.size() > 1) {
            cells.add(new Cell(keep("drop" + at, () -> new CrossButton("Remove this comparison", () -> {
                condition(simple().orElseThrow().without(at));
                dropCondition();
                rebuilt();
                focus(control(part("compare", Math.min(at, simple().orElseThrow().parts().size() - 1))));
            })), 14));
        }
        return cells;
    }

    private void dropCondition() {
        controls.keySet().removeIf(k -> k.matches("(compare|op|to|yes|drop)\\d*|raw|join|another"));
    }

    private void compare(int at, Entry entry) {
        // Taken again: what it is compared with stays.
        if (part(at).value().equals(entry.id()) && part(at).kind() == entry.kind()) return;
        Object now = now(entry);
        String to = switch (entry.kind()) {
            case YESNO -> "true";
            case TEXT -> now == null ? "" : now.toString();
            // The number it has now is rarely the one to compare with.
            case NUMBER, TIME -> "";
        };
        dropCondition();
        part(at, new Condition(entry.id(), entry.kind(), Condition.ops(entry.kind()).getFirst(), to));
        rebuilt();
        focus(control(part(entry.kind() == Kind.YESNO ? "yes" : "to", at)));
    }

    private List<Form.Row> ruleRows() {
        var rows = new ArrayList<Form.Row>();
        rows.add(row("Name", new Cell(keep("name", () -> new PlainField("Name", "", rule.name, RuleDraft.LONGEST_NAME, text -> {
            rule.name = text;
            changed();
        }, this::commit)), 0), new Cell(keep("on", () -> new Toggle("On", rule.enabled, v -> {
            rule.enabled = v;
            changed();
            commit();
        }, true)), -1)));
        rows.add(row("When", new Cell(keep("when", () -> new Segmented("When", List.of("CHAT", "EVENT", "PATTERN"), v -> switch (v) {
            case "CHAT" -> "Chat has";
            case "EVENT" -> "Event";
            default -> "Pattern";
        }, rule.start.name(), v -> {
            rule.start = RuleDraft.Start.valueOf(v);
            // What a text or a condition can read depends on it, and so do the words shown for it.
            controls.keySet().removeIf(k -> k.startsWith("text") || k.startsWith("value"));
            dropCondition();
            rebuilt();
        })), -1)));
        rows.add(row("", new Cell(switch (rule.start) {
            case CHAT -> keep("chat", () -> new PlainField("Chat has", "Words in the chat line", rule.chat, 200, text -> {
                rule.chat = text;
                changed();
            }, this::commit));
            case PATTERN -> keep("pattern", () -> new PlainField("Pattern", "Regular expression", rule.pattern, 300, text -> {
                rule.pattern = text;
                changed();
            }, this::commit));
            case EVENT -> keep("event", () -> new PickButton("Event", () -> rule.event.isEmpty() ? ""
                    : names.event(rule.event).map(Entry::full).orElse(rule.event), "Pick an event", this::pickEvent));
        }, 0)));
        rows.addAll(conditionRows("Runs", rule.condition));
        text(rows, "title", "Big message", "Middle of the screen");
        text(rows, "line", "Small line", "Above the hotbar");
        text(rows, "toast", "Small notice", "Corner of the screen");
        if (!rule.text("toast").isEmpty()) {
            var heading = keep("textheading", () -> new TemplateField("Notice title", "The name of the rule", rule.heading, this::valueName, text -> {
                rule.heading = text;
                changed();
            }, this::commit));
            rows.add(row("Notice title", new Cell(heading, 0), new Cell(value("textheading", heading, false), -1)));
            rows.add(row("Picture", new Cell(keep("icon", () -> new PlainField("Picture on the notice", "Item, such as hopper", rule.icon, 64, text -> {
                rule.icon = text;
                changed();
            }, this::commit)), 0)));
        }
        if (rule.shows()) {
            rows.add(row("Stays", new Cell(keep("stays", () -> new PlainField("Seconds it stays", "3", rule.stays, 2, text -> {
                rule.stays = text;
                changed();
            }, this::commit)), 48), new Cell(keep("staysseconds", () -> new Caption("seconds on screen")), -1)));
        }
        text(rows, "chat", "Chat message", "Only you see it");
        rows.add(row("Sound", new Cell(keep("sound", () -> new PickButton("Sound", () -> rule.sound == null ? "" : words(rule.sound), "None",
                () -> host.pickSound(rule.name, () -> rule.sound == null ? "" : rule.sound.spec(), spec -> {
                    rule.sound = spec.isBlank() ? null : SoundChoice.parse(spec).orElse(rule.sound);
                    changed();
                    commit();
                }))), 0)));
        if (rule.chatRule()) {
            rows.add(row("Chat line", new Cell(keep("hide", () -> new Segmented("Chat line", List.of("SHOW", "HIDE", "CHANGE"), v -> switch (v) {
                case "SHOW" -> "Show";
                case "HIDE" -> "Hide";
                default -> "Change";
            }, rule.line.name(), v -> {
                rule.line = RuleDraft.Line.valueOf(v);
                rebuilt();
            })), -1)));
            if (rule.line == RuleDraft.Line.CHANGE) {
                var field = keep("textreplace", () -> new TemplateField("New chat line", "In place of it", rule.replace, this::valueName, text -> {
                    rule.replace = text;
                    changed();
                }, this::commit));
                rows.add(row("New line", new Cell(field, 0), new Cell(value("textreplace", field, false), -1)));
            }
        }
        rows.add(row("Wait", new Cell(keep("wait", () -> new PlainField("Seconds between two runs", "0", rule.wait, 5, text -> {
            rule.wait = text;
            changed();
        }, this::commit)), 48), new Cell(keep("seconds", () -> new Caption("seconds between two runs")), -1)));
        return rows;
    }

    private void text(List<Form.Row> rows, String action, String label, String where) {
        var field = keep("text" + action, () -> new TemplateField(label, where, rule.text(action), this::valueName, text -> {
            boolean before = rule.shows(), card = !rule.text("toast").isEmpty();
            rule.texts.put(action, text);
            // How it shows can only be asked once something does.
            if (rule.shows() != before || !rule.text("toast").isEmpty() != card) rebuilt();
            else changed();
        }, this::commit));
        rows.add(row(label, new Cell(field, 0), new Cell(value("text" + action, field, false), -1)));
    }

    static String words(SoundChoice sound) {
        return switch (sound.kind()) {
            case CUE -> sound.cue().map(Examples::sound).orElse(sound.name());
            case NONE -> "Silent";
            default -> sound.name().replaceFirst("^minecraft:", "");
        };
    }

    // ---- the picker -----------------------------------------------------------------------------

    private void pick(Picker next, Component after) {
        picker = adopt(next);
        view = View.PICK;
        afterPick = () -> focus(after);
        relayout();
        focus(next.search());
    }

    private void unpick() {
        view = View.EDIT;
        picker = null;
        relayout();
        afterPick.run();
    }

    private Object now(Entry entry) {
        if (entry.group().equals(Names.THIS_EVENT)) {
            return rule == null || rule.start != RuleDraft.Start.EVENT || rule.event.isEmpty() ? null
                    : content.lastFields(Id.of(rule.event)).get(entry.id());
        }
        return values.get(Id.of(entry.id())).orElse(null);
    }

    /** What a value says now, with the dash the HUD shows for one that says nothing. */
    private String nowText(Entry entry, String format) {
        Object now = now(entry);
        return now != null ? Samples.text(now, format) : entry.group().equals(Names.THIS_EVENT) ? "" : "-";
    }

    /** @param formats whether it goes into a text; else it is compared */
    private void pickValue(String title, String button, boolean formats, String at, java.util.function.BiConsumer<Entry, String> use, Component field) {
        names.learn(values.published(), id -> values.get(id).orElse(null));
        var groups = new ArrayList<Picker.Group>();
        groups.add(new Picker.Group(Names.THIS_EVENT, fields().stream().filter(f -> formats || Condition.nameable(f)).map(Names::field).toList()));
        groups.add(new Picker.Group(Names.COMMON, names.commonValues()));
        groups.addAll(grouped(names.values().stream().filter(v -> formats || names.comparable(v)).toList()));
        var page = new Picker(title, button, groups, formats, this::nowText, (entry, format) -> {
            unpick();
            use.accept(entry, format);
        }, this::unpick);
        if (!at.isEmpty()) page.start(at);
        pick(page, field == null ? control("compare") : field);
    }

    private void pickEvent() {
        var groups = new ArrayList<Picker.Group>();
        groups.add(new Picker.Group(Names.COMMON, names.commonEvents()));
        groups.addAll(grouped(names.events()));
        var page = new Picker("When", "Use", groups, false, (entry, format) -> "", (entry, format) -> {
            unpick();
            if (entry.id().equals(rule.event)) return;
            rule.event = entry.id();
            controls.keySet().removeIf(k -> k.startsWith("text") || k.startsWith("value"));
            dropCondition();
            rebuilt();
        }, this::unpick);
        if (!rule.event.isEmpty()) page.start(rule.event);
        pick(page, control("event"));
    }

    /** By area and feature. What only says how the mod works comes last and is found by searching. */
    private static List<Picker.Group> grouped(List<Entry> all) {
        var out = new java.util.LinkedHashMap<String, List<Entry>>();
        all.stream().filter(e -> !e.inner()).forEach(e -> out.computeIfAbsent(e.heading(), ignored -> new ArrayList<>()).add(e));
        var groups = new ArrayList<Picker.Group>();
        out.forEach((name, entries) -> groups.add(new Picker.Group(name, entries)));
        groups.add(new Picker.Group("", all.stream().filter(Entry::inner).toList()));
        return groups;
    }

    // ---- the preview ----------------------------------------------------------------------------

    /**
     * @param lines the text as the HUD shows it now
     * @param made up the names of the values that have nothing now, so the text holds an example
     */
    record Preview(Element card, List<String> lines, List<String> made) {
    }

    private Preview preview(CustomWidget of) {
        var made = new LinkedHashSet<String>();
        ValueReader reader = new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                return values.get(key);
            }

            @Override
            public Optional<Object> get(Id id) {
                var now = values.get(id);
                if (now.isPresent()) return now;
                var entry = names.value(id.value());
                // Not a value of the mod: the HUD shows it like this too.
                if (entry.isEmpty()) return Optional.empty();
                made.add(entry.get().name());
                return Optional.of(host.sample(id).orElseGet(() -> Samples.of(entry.get())));
            }
        };
        var always = of.withShowIf(Optional.empty());
        Element card = CustomContent.content(always, reader);
        var lines = always.lines().stream().map(t -> t.render(name -> {
            try {
                return reader.get(Id.of(name)).orElse(null);
            } catch (IllegalArgumentException wrong) {
                return null;
            }
        })).toList();
        return new Preview(card, lines, List.copyOf(made));
    }

    /** The preview of the widget being edited, or null while it has no text. */
    Preview preview() {
        if (widget == null || widget.lines.stream().allMatch(String::isBlank)) return null;
        try {
            return preview(new CustomWidget("preview", widget.lines.stream().map(Template::parse).toList(), Optional.empty()));
        } catch (IllegalArgumentException wrong) {
            return null;
        }
    }

    private boolean hidden() {
        try {
            if (widget.showIf == null || picked() != null && !picked().problem().isEmpty()) return false;
            return !io.github.maltenn.skyblockultimate.core.custom.Expression.parse(widget.showIf).test(name -> {
                try {
                    return values.get(Id.of(name)).orElse(null);
                } catch (IllegalArgumentException wrong) {
                    return null;
                }
            });
        } catch (RuntimeException wrong) {
            return false;
        }
    }

    // ---- the page -------------------------------------------------------------------------------

    private void focus(Component target) {
        if (uiRoot() != null) uiRoot().focus(target);
    }

    private void focusForm() {
        if (view == View.EDIT) focus(control("name"));
    }

    /** What the keyboard is on when the page opens. */
    public Component first() {
        return view == View.SHARED ? shared.first() : view == View.EXAMPLES ? starts : list;
    }

    public boolean rules() {
        return memory.rules;
    }

    /** Whether the examples show, and not an entry. */
    public boolean choosing() {
        return view == View.EXAMPLES;
    }

    public boolean picking() {
        return view == View.PICK;
    }

    /** Whether it asks if what a code holds should be added. */
    public boolean sharing() {
        return view == View.SHARED;
    }

    SharePreview shared() {
        return shared;
    }

    Picker picker() {
        return picker;
    }

    Rows list() {
        return list;
    }

    Rows starts() {
        return starts;
    }

    /** What the foot says, or empty. */
    public String message() {
        if (view == View.PICK || view == View.SHARED) return "";
        if (!message.isEmpty() || view == View.EXAMPLES) return message;
        String problem = problem();
        if (!problem.isEmpty()) return problem;
        String empty = rule == null ? "" : rule.unknown(names);
        if (!empty.isEmpty()) return "\"" + valueName(empty) + "\" may be empty here";
        if (!content.notice().isEmpty()) return content.notice();
        int lost = content.unreadable();
        return lost == 0 ? "" : lost + " not readable, kept in custom.json";
    }

    /** Values move on while the page is open. Called a few times a second. */
    public void tick() {
        catchUp();
        if (view != View.EDIT || widget != null || shared != null) repaint();
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    /** What the narrator says: where the page is, what is chosen, the control in use and what is wrong. */
    @Override
    public String label() {
        if (view == View.PICK) return picker.label();
        if (view == View.SHARED) return shared.label();
        var out = new ArrayList<String>();
        out.add(memory.rules ? "Rules" : "Widgets");
        if (view == View.EDIT) out.add(rule != null ? rule.name : widget.name);
        var focused = uiRoot() == null ? null : uiRoot().focused();
        if (focused != null) {
            String row = form.row(focused);
            if (!row.isEmpty() && !row.equals(focused.label())) out.add(row);
            if (!focused.label().isEmpty()) out.add(focused.label());
            if (!focused.valueText().isEmpty()) out.add(focused.valueText());
        }
        if (!message().isEmpty()) out.add(message());
        return String.join(", ", out);
    }

    @Override
    public List<Component> children() {
        if (view == View.PICK) return List.of(picker);
        if (view == View.SHARED) return List.of(shared);
        var all = new ArrayList<Component>(List.of(tabs));
        if (view != View.EXAMPLES || !keys().isEmpty()) all.addAll(List.of(list, create));
        if (view == View.EXAMPLES) all.add(starts);
        else all.addAll(List.of(form, extra, delete));
        all.add(code);
        all.add(close);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(MAX_W), c.clampHeight(MAX_H));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.round(Math.min(MAX_W, b.width() - 16)), h = Math.round(Math.min(MAX_H, b.height() - 12));
        sheet = Form.rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        float x = sheet.x() + PAD, top = sheet.y() + PAD, end = sheet.right() - PAD, bottom = sheet.bottom() - PAD;
        if (view == View.PICK) {
            picker.setBounds(Form.rect(x, top, end - x, bottom - top), ctx);
            return;
        }
        if (view == View.SHARED) {
            shared.setBounds(Form.rect(x, top, end - x, bottom - top), ctx);
            return;
        }
        // At the smallest windows the fields need the room more than the names.
        float side = Math.clamp(Math.round(w * 0.302f), 90, (int) LIST_W);
        tabs.setBounds(Form.rect(x, top, side, 18), ctx);
        float shut = close.place(sheet, top + FOOT / 2f, ctx);
        code.setBounds(Form.rect(shut - 4 - 62, top, 62, FOOT), ctx);
        clipboard = ctx.clipboard();
        float body = top + 26;
        boolean alone = view == View.EXAMPLES && keys().isEmpty();
        list.setBounds(Form.rect(x, body, side, bottom - FOOT - 6 - body), ctx);
        create.setBounds(Form.rect(x, bottom - FOOT, side, FOOT), ctx);
        float from = alone ? x : x + side + 10;
        right = Form.rect(from, body, end - from, bottom - body);
        starts.setBounds(Form.rect(from + 1, body + 1, right.width() - 2, right.height() - 2), ctx);
        delete.setBounds(Form.rect(end - 50, bottom - FOOT, 50, FOOT), ctx);
        extra.setBounds(Form.rect(end - 50 - 4 - 44, bottom - FOOT, 44, FOOT), ctx);
        extra.setEnabled(widget == null || widget.saved != null);
        well = memory.rules ? Rect.EMPTY : Form.rect(from, body, right.width(), WELL);
        float formTop = memory.rules ? body : well.bottom() + 6;
        form.setBounds(Form.rect(from, formTop, right.width(), bottom - FOOT - 6 - formTop), ctx);
    }

    /** Typing searches also after a click beside everything, when nothing has the focus. */
    @Override
    public boolean onChar(int codePoint) {
        return view == View.PICK && uiRoot() != null && uiRoot().focused() == null && picker.onChar(codePoint);
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (view == View.PICK && uiRoot() != null && uiRoot().focused() == null && picker.onKey(event)) return true;
        if (event.key() == Key.ESCAPE) {
            if (view == View.PICK) unpick();
            else if (view == View.SHARED) unshare();
            else if (view == View.EXAMPLES && !keys().isEmpty()) {
                open();
                focus(create);
            } else return false;
            return true;
        }
        if (event.key() != Key.ENTER || view != View.EDIT || uiRoot() == null) return false;
        var focused = uiRoot().focused();
        if (widget != null) {
            for (int i = 0; i < widget.lines.size(); i++) {
                if (control("line" + i) != focused) continue;
                // As in any text: Enter goes to the next line, a new one when this was the last.
                if (i + 1 < widget.lines.size()) focus(control("line" + (i + 1)));
                else addLine(i + 1);
                return true;
            }
        }
        commit();
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        var theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        extra.setEnabled(widget != null ? widget.saved != null : problem().isEmpty());
        code.setEnabled(view == View.EXAMPLES || problem().isEmpty());
        for (Component child : children()) child.paint(out, ctx);
        if (view == View.PICK || view == View.SHARED) return;
        if (view == View.EXAMPLES) {
            float x = tabs.bounds().right() + 10, room = code.bounds().x() - tabs.bounds().right() - 18;
            if (!message.isEmpty()) Picker.lines(out, ctx, message, x, code.bounds().centerY(), room, ThemeTokens.WARNING);
            else Picker.text(out, ctx, memory.rules ? "New rule" : "New widget", x, code.bounds().y() + 4, room, TextStyle.TITLE, ThemeTokens.ACCENT_TEXT);
            return;
        }
        if (widget != null) paintPreview(out, ctx, well, preview(), hidden());
        String say = message();
        if (!say.isEmpty()) {
            ColorRef color = !problem().isEmpty() ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED;
            Picker.lines(out, ctx, say, right.x(), extra.bounds().centerY(), extra.bounds().x() - 6 - right.x(), color);
        }
    }

    private void paintPreview(DrawList out, UiContext ctx, Rect well, Preview preview, boolean hidden) {
        var theme = ctx.theme();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, well.x(), well.y(), well.width(), well.height(), Surfaces.round(theme, 2),
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        if (preview == null) {
            Picker.text(out, ctx, "Your widget shows here", well.x() + 8, well.y() + 8, well.width() - 16, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
            return;
        }
        var drawn = new DrawList();
        Size size = host.card(preview.card(), drawn);
        String note = hidden ? "Hidden right now" : preview.made().isEmpty() ? "" : "Example values: " + String.join(", ", preview.made());
        float foot = note.isEmpty() ? 0 : 11;
        float roomW = well.width() - 12, roomH = well.height() - 8 - foot;
        float scale = Math.min(1, Math.min(roomW / Math.max(1, size.width()), roomH / Math.max(1, size.height())));
        out.pushClip(well.x(), well.y(), well.width(), well.height());
        out.pushTransform(Math.round(well.x() + (well.width() - size.width() * scale) / 2),
                Math.round(well.y() + 4 + (roomH - size.height() * scale) / 2), scale);
        out.append(drawn);
        out.popTransform();
        out.popClip();
        if (!note.isEmpty()) {
            Picker.text(out, ctx, note, well.x() + 6, well.bottom() - 12, well.width() - 12, TextStyle.CAPTION,
                    hidden ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED);
        }
    }

    /** A few words beside a control. */
    private static final class Caption extends Component {
        private final String text;

        Caption(String text) {
            this.text = text;
        }

        @Override
        public Role role() {
            return Role.LABEL;
        }

        @Override
        public String label() {
            return text;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(ctx.measurer().width(text, TextStyle.CAPTION)), c.clampHeight(16));
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Picker.text(out, ctx, text, bounds().x(), bounds().y() + 5, bounds().width() + 1, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        }
    }
}
