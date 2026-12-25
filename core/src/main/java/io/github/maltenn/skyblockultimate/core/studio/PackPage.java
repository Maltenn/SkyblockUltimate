package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.pack.Pack;
import io.github.maltenn.skyblockultimate.core.pack.Pack.Part;
import io.github.maltenn.skyblockultimate.core.pack.PackCode;
import io.github.maltenn.skyblockultimate.core.pack.PackPlan;
import io.github.maltenn.skyblockultimate.core.pack.Packs;
import io.github.maltenn.skyblockultimate.core.studio.ShareFacts.Fact;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * One pack of the player's setup ({@code /sbu pack}): left the parts to take or leave, right what they hold.
 * First it makes the player's own pack. With a friend's code or a featured pack it shows what that would change, and
 * changes it only when Try it or Add is pressed.
 */
public final class PackPage extends Component implements CloseButton.Host {
    static final float MAX_W = 460, MAX_H = 250, PAD = 8, ROW = 13, STEP = 20, LABEL = 74, BUTTON_H = 18;

    public interface Host {
        /** Saves the code as a file and returns one short line for the player. */
        String save(String code);

        /** What a style code looks like, by name. */
        String look(String code);

        /** Opens the setups people have shared with us. */
        void browse();

        /** The player tries a pack: the screen makes room for the game. */
        void tried();

        void close();
    }

    /** @param heading a part's name and what happens to it */
    private record Line(String label, String text, boolean warn, boolean first, boolean heading) {
    }

    private final Packs packs;
    private final Names names;
    private final Host host;
    private final ScrollList rows = adopt(new ScrollList(0, ROW, Row::new).gutter(8));
    private final Button copy = adopt(new Button("Copy code", this::copy));
    private final Button save = adopt(new Button("Save file", this::save));
    private final Button paste = adopt(new Button("Paste code", this::paste));
    private final Button undo = adopt(new Button("Undo last", this::undo));
    private final CloseButton close = adopt(new CloseButton());
    private final Button add = adopt(new Button("Add", this::add));
    private final Button back = adopt(new Button("Back", this::back));
    private final Button tryIt = adopt(new Button("Try it", this::tryIt));
    private final Button browse = adopt(new Button("Featured", () -> host().browse()));
    private final Toggle exact = adopt(new Toggle("Exactly like theirs", false, on -> replan()));
    private List<Toggle> toggles = List.of();
    private final Set<Part> chosen = EnumSet.noneOf(Part.class);
    private Packs.Made made;
    /** A friend's pack, or null while the player's own is shown. */
    private PackPlan plan;
    private PackCode.Read.Ok read;
    /** Which featured pack it is, or null for a friend's code. */
    private FeaturedPack featured;
    private String message = "";
    private List<Line> lines = List.of();
    private Rect sheet = Rect.EMPTY;
    private float wrapped = -1;

    @SuppressWarnings("this-escape")
    public PackPage(Packs packs, Names names, Host host) {
        this.packs = packs;
        this.names = names;
        this.host = host;
        close.onClose(host::close);
        make("");
    }

    private Host host() {
        return host;
    }

    private void make(String done) {
        plan = null;
        read = null;
        featured = null;
        made = packs.make();
        undo.setEnabled(packs.canUndo());
        choose();
        message = done;
        focus(copy);
    }

    private boolean open(Part part) {
        return plan != null ? plan.open(part) : made.pack().has(part);
    }

    private void choose() {
        chosen.clear();
        var next = new ArrayList<Toggle>();
        for (Part part : Part.values()) {
            boolean open = open(part);
            if (open) chosen.add(part);
            var toggle = adopt(new Toggle(part.title(), open, on -> {
                if (on) chosen.add(part);
                else chosen.remove(part);
                message = "";
                show();
            }));
            toggle.setEnabled(open);
            next.add(toggle);
        }
        toggles = List.copyOf(next);
        show();
        rows.scrollTo(0);
    }

    private void show() {
        boolean any = !chosen.isEmpty();
        copy.setEnabled(any);
        save.setEnabled(any);
        add.setEnabled(any);
        tryIt.setEnabled(any);
        wrapped = -1;
        relayout();
    }

    /** Shows what a friend's pack would change. Says why when it holds nothing that can be added. */
    public void paste(String text) {
        switch (PackCode.read(text)) {
            case PackCode.Read.Failed(String why) -> say(why);
            case PackCode.Read.Ok ok -> {
                featured = null;
                // A friend's code gives something to the player's setup; it does not take its place.
                look(ok, false);
            }
        }
    }

    /** Shows what a featured pack would change. */
    public void show(FeaturedPack pack) {
        featured = pack;
        look(pack.content(), true);
    }

    private void look(PackCode.Read.Ok ok, boolean like) {
        read = ok;
        exact.setOn(like && ok.pack().has(Part.SETTINGS));
        exact.setEnabled(ok.pack().has(Part.SETTINGS));
        plan = packs.plan(ok, exact.isOn());
        choose();
        message = !chosen.isEmpty() ? "" : same() ? "You have all of this already" : "Nothing in this pack can be added here";
        // Nothing is added by a key that was meant for something else.
        focus(back);
    }

    /** The other way of adding it. Parts the player left out stay out. */
    private void replan() {
        var out = EnumSet.noneOf(Part.class);
        for (Part part : Part.values()) if (plan.open(part) && !chosen.contains(part)) out.add(part);
        plan = packs.plan(read, exact.isOn());
        choose();
        for (Part part : out) {
            chosen.remove(part);
            toggles.get(part.ordinal()).setOn(false);
        }
        message = "";
        show();
    }

    private void back() {
        if (featured != null) host.browse();
        else make("");
    }

    private void tryIt() {
        try {
            packs.tryOut(plan, chosen, featured);
            host.tried();
        } catch (IllegalStateException no) {
            say(no.getMessage());
        }
    }

    /** Whether nothing is left to add because the player has it, not because it does not fit. */
    private boolean same() {
        return plan.leftOut().isEmpty() && plan.notes().values().stream().allMatch("Same as yours"::equals);
    }

    private void paste() {
        var root = uiRoot();
        if (root != null) paste(root.context().clipboard().get());
    }

    private String code() {
        return PackCode.write(made.pack().only(chosen));
    }

    /** Whether a friend's game would refuse it. A long setup makes a short code, so the length alone does not say. */
    private static boolean tooMuch(String code) {
        return PackCode.read(code) instanceof PackCode.Read.Failed;
    }

    private void copy() {
        String code = code();
        if (tooMuch(code)) {
            say("This is too much for one pack. Leave a part out");
            return;
        }
        var root = uiRoot();
        if (root == null) return;
        root.context().clipboard().set(code);
        say(code.length() > 1_900 ? "Copied. It is long: a file is easier to send" : "Copied. Send it to a friend");
    }

    private void save() {
        String code = code();
        say(tooMuch(code) ? "This is too much for one pack. Leave a part out" : host.save(code));
    }

    private void add() {
        try {
            if (featured != null) packs.add(plan, chosen, featured);
            else packs.add(plan, chosen);
            make("Added. Undo last takes it back");
        } catch (IllegalStateException no) {
            say(no.getMessage());
        }
    }

    private void undo() {
        try {
            packs.undo();
            make("Undone. Everything is as before the pack");
        } catch (IllegalStateException no) {
            say(no.getMessage());
        }
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    private void say(String text) {
        message = text;
        repaint();
    }

    private void focus(Component target) {
        var root = uiRoot();
        if (root != null) root.focus(target);
    }

    /** What the keyboard is on when the page opens. */
    public Component first() {
        return plan == null ? copy : back;
    }

    /** Whether it asks if a friend's pack should be added. */
    public boolean asking() {
        return plan != null;
    }

    public String message() {
        return message;
    }

    /** The texts at the right, for the tests and the narrator. */
    public List<String> facts() {
        return lines.stream().map(l -> l.first() || l.heading() ? l.label() + ": " + l.text() : l.text()).toList();
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return title() + (message.isEmpty() ? "" : ", " + message);
    }

    private String title() {
        return plan == null ? "Your pack" : featured == null ? "Add this pack?" : featured.name();
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(toggles);
        all.add(rows);
        if (plan == null) all.addAll(List.of(browse, undo, paste, save, copy));
        else all.addAll(List.of(exact, back, add, tryIt));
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
        float w = Math.round(Math.min(MAX_W, b.width() - 16)), h = Math.round(Math.min(MAX_H, b.height() - 12));
        sheet = Form.rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        close.place(sheet, sheet.y() + 14, ctx);
        float top = sheet.y() + 38, foot = sheet.bottom() - PAD - BUTTON_H, left = sheet.x() + PAD;
        float partW = Math.min(104, Math.round(w * 0.28f));
        float step = Math.min(STEP, (float) Math.floor((foot - 6 - top) / toggles.size()));
        for (int i = 0; i < toggles.size(); i++) toggles.get(i).setBounds(Form.rect(left, top + 2 + i * step, partW, Math.min(14, step)), ctx);
        float x = left + partW + PAD;
        rows.setBounds(Form.rect(x, top, sheet.right() - PAD - x, foot - 6 - top), ctx);
        float right = sheet.right() - PAD;
        if (plan == null) {
            for (Button button : List.of(copy, save, paste)) {
                float bw = Math.round(button.measure(ctx, Constraints.UNBOUNDED).width());
                button.setBounds(Form.rect(right - bw, foot, bw, BUTTON_H), ctx);
                right -= bw + 4;
            }
            float uw = Math.round(undo.measure(ctx, Constraints.UNBOUNDED).width());
            float fw = Math.round(browse.measure(ctx, Constraints.UNBOUNDED).width());
            browse.setBounds(Form.rect(close.bounds().x() - 4 - fw, sheet.y() + 6, fw, BUTTON_H), ctx);
            undo.setBounds(Form.rect(left, foot, uw, BUTTON_H), ctx);
        } else {
            for (Button button : List.of(tryIt, add, back)) {
                button.setBounds(Form.rect(right - 46, foot, 46, BUTTON_H), ctx);
                right -= 50;
            }
            exact.setBounds(Form.rect(left, foot + 2, right - left, 14), ctx);
        }
        wrap(ctx, rows.bounds().width() - LABEL - 8 - 12);
    }

    private void wrap(UiContext ctx, float room) {
        if (room == wrapped) return;
        wrapped = room;
        var next = new ArrayList<Line>();
        for (Part part : Part.values()) {
            boolean there = plan != null ? !plan.note(part).isEmpty() : made.pack().has(part);
            if (!there || open(part) && !chosen.contains(part)) continue;
            if (plan != null) next.add(new Line(part.title(), plan.note(part), !plan.open(part), true, true));
            for (Fact fact : plan != null ? open(part) ? PackFacts.of(plan, part, plan.look().map(host::look).orElse(""), names) : List.<Fact>of()
                    : PackFacts.of(made.pack(), part, made.pack().look().map(host::look).orElse(""))) {
                add(ctx, next, fact.label(), fact.text(), fact.warn(), room);
            }
        }
        for (String left : plan != null ? plan.leftOut() : made.stays()) add(ctx, next, plan != null ? "Left out" : "Stays here", left, true, room);
        lines = List.copyOf(next);
        rows.setCount(lines.size());
    }

    private static void add(UiContext ctx, List<Line> out, String label, String text, boolean warn, float room) {
        var parts = SharePreview.wrap(ctx, text, Math.max(20, room), TextStyle.BODY);
        for (int i = 0; i < parts.size(); i++) out.add(new Line(label, parts.get(i), warn, i == 0, false));
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() == Key.ESCAPE && plan != null) {
            back();
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        var theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        float x = sheet.x() + PAD, width = sheet.width() - 2 * PAD;
        Picker.text(out, ctx, title(), x, sheet.y() + 9, width - CloseButton.SIZE, TextStyle.TITLE, ThemeTokens.ACCENT_TEXT);
        String hint = !message.isEmpty() ? message : plan == null ? "Pick what to share, or paste a friend's code"
                : (featured != null ? featured.line() + ". " : "") + "Nothing changes until you press Try it or Add";
        Picker.text(out, ctx, hint, x, sheet.y() + 25, width, TextStyle.CAPTION, message.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT);
        Rect list = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, list.x(), list.y(), list.width(), list.height(), Surfaces.round(theme, 2),
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        for (Component child : children()) child.paint(out, ctx);
    }

    private final class Row extends Component {
        private final int index;

        Row(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.LABEL;
        }

        @Override
        public String label() {
            return index < lines.size() ? lines.get(index).label() + " " + lines.get(index).text() : "";
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW));
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= lines.size()) return;
            Rect b = bounds();
            Line line = lines.get(index);
            ColorRef label = line.heading() ? ThemeTokens.ACCENT_TEXT : line.warn() ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED;
            if (line.first()) Picker.text(out, ctx, line.label(), b.x() + 6, b.y() + 3, LABEL - 6, TextStyle.BODY, label);
            Picker.text(out, ctx, line.text(), b.x() + 6 + LABEL, b.y() + 3, b.width() - LABEL - 12, TextStyle.BODY,
                    line.heading() ? ThemeTokens.TEXT_MUTED : line.warn() ? ThemeTokens.WARNING : ThemeTokens.TEXT);
        }
    }
}
