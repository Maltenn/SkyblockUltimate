package io.github.maltenn.skyblockultimate.core.keys;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.keys.KeyCombo.Step;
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
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The editor for the ten command keys ({@code /sbu key edit}, or Keys in the settings): the keys left,
 * the chosen one's combination, commands and conditions right. Everything valid is saved as it is
 * typed. Nothing here can send a command.
 */
public final class KeysPage extends Component implements CloseButton.Host {
    /** What only the game knows. */
    public interface Game {
        /** The key's binding in Controls as the player reads it, or blank. */
        String binding(int n);

        /** A key name of {@link KeyCombo} as the player reads it. */
        String keyName(String key);

        /** What the game itself does with this key, or blank. */
        String usedFor(String key);

        /** The published values, for what a press would do now. */
        Function<String, Object> lookup();
    }

    static final float MAX_W = 520, MAX_H = 300, PAD = 8, LIST_W = 136, ROW_H = 18, LINE = 19;

    private final KeyBook book;
    private final Game game;
    private final List<KeyRow> keyRows = new ArrayList<>();
    private final Button record = adopt(new Button("Press keys", this::startRecording));
    private final Button clear = adopt(new Button("Clear", this::clearCombo));
    private final Button add = adopt(new Button("Add condition", this::addCondition));
    private final TextField command = adopt(new TextField("warp garden", new TextEditState(), ignored -> edited()));
    private final List<Line> lines = new ArrayList<>();
    private int chosen = 1;
    private boolean loading;
    private String error = "";
    private List<Step> recorded;
    private final CloseButton close = adopt(new CloseButton());
    private Rect sheet = Rect.EMPTY;

    public KeysPage(KeyBook book, Game game) {
        this.book = book;
        this.game = game;
        for (int n = 1; n <= KeyBook.COUNT; n++) keyRows.add(adopt(new KeyRow(n)));
        select(1);
    }

    public void select(int n) {
        chosen = KeyBook.check(n);
        recorded = null;
        error = "";
        loading = true;
        KeyPlan plan = book.plan(n);
        command.setText(plan.otherwise());
        lines.clear();
        for (KeyVariant variant : plan.variants()) lines.add(new Line(variant.condition().source(), variant.command()));
        loading = false;
        add.setEnabled(lines.size() < KeyPlan.MAX_VARIANTS);
        relayout();
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    public int chosen() {
        return chosen;
    }

    public String error() {
        return error;
    }

    public TextField command() {
        return command;
    }

    /** The condition field of the numbered line, from 1. */
    public TextField condition(int line) {
        return lines.get(line - 1).condition;
    }

    public TextField conditionCommand(int line) {
        return lines.get(line - 1).command;
    }

    /** While true, the screen hands every key press to {@link #recorded} instead of the page. */
    public boolean recording() {
        return recorded != null;
    }

    private void startRecording() {
        recorded = new ArrayList<>();
        error = "";
        repaint();
    }

    /** One key while recording. Escape gives up, Enter keeps what was pressed so far. */
    public void recorded(boolean ctrl, boolean shift, boolean alt, String key) {
        if (recorded == null || KeyCombo.modifier(key)) return;
        if (key.equals("escape")) {
            recorded = null;
        } else if (key.equals("enter") && !recorded.isEmpty()) {
            finishRecording();
        } else {
            try {
                recorded.add(new Step(ctrl, shift, alt, key));
                if (recorded.size() == KeyCombo.MAX_STEPS) finishRecording();
            } catch (IllegalArgumentException refused) {
                recorded = null;
                error = capital(refused.getMessage());
            }
        }
        repaint();
    }

    private void finishRecording() {
        List<Step> steps = recorded;
        recorded = null;
        try {
            book.combo(chosen, new KeyCombo(steps));
        } catch (IllegalArgumentException refused) {
            error = capital(refused.getMessage());
        }
    }

    private void clearCombo() {
        recorded = null;
        error = "";
        book.combo(chosen, null);
        repaint();
    }

    private void addCondition() {
        if (lines.size() == KeyPlan.MAX_VARIANTS) return;
        lines.add(new Line("", ""));
        add.setEnabled(lines.size() < KeyPlan.MAX_VARIANTS);
        relayout();
        lines.getLast().condition.requestFocus();
    }

    private void remove(Line line) {
        lines.remove(line);
        add.setEnabled(true);
        edited();
        relayout();
    }

    private void up(Line line) {
        int at = lines.indexOf(line);
        if (at < 1) return;
        lines.remove(at);
        lines.add(at - 1, line);
        edited();
        relayout();
    }

    /** Saves once every line can be read. Until then the last good version stays, and the reason shows. */
    private void edited() {
        if (loading) return;
        error = "";
        List<KeyVariant> variants = new ArrayList<>();
        int number = 0;
        for (Line line : lines) {
            number++;
            String when = line.condition.state().text(), run = line.command.state().text();
            if (when.isBlank() && run.isBlank()) continue;
            try {
                if (when.isBlank()) throw new IllegalArgumentException("when should it run?");
                variants.add(new KeyVariant(Expression.parse(when.strip()), run));
            } catch (IllegalArgumentException bad) {
                error = "Not saved. Line " + number + ": " + bad.getMessage();
                repaint();
                return;
            }
        }
        try {
            String otherwise = command.state().text();
            KeyPlan plan = new KeyPlan(variants, otherwise.isBlank() ? "" : otherwise);
            if (!plan.equals(book.plan(chosen))) book.put(chosen, plan);
        } catch (IllegalArgumentException bad) {
            error = "Not saved: " + bad.getMessage();
        }
        repaint();
    }

    private static String capital(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** What a press would do now, or why it would do nothing, or what else the first key does. */
    String status() {
        if (!error.isEmpty()) return error;
        KeyPlan plan = book.plan(chosen);
        if (plan.isEmpty()) return "Type a command. A plain key is set in Controls.";
        var lookup = game.lookup();
        String now = plan.choose(lookup).map(choice -> "Now: /" + KeyTemplate.preview(choice.command(), lookup))
                .orElse("Now: nothing");
        return book.combo(chosen).isEmpty() && game.binding(chosen).isBlank() ? now + ". No key yet." : now;
    }

    /** The note under the combination: what stops it, or what its keys do besides. */
    String comboNote() {
        var combo = book.combo(chosen);
        if (combo.isEmpty()) return "";
        int blocker = book.blocker(chosen);
        if (blocker > 0) return "Key " + blocker + " comes first";
        // The last key is ours alone, the ones before it still reach the game.
        for (Step step : combo.get().steps().subList(0, combo.get().steps().size() - 1)) {
            String use = game.usedFor(step.key());
            if (!use.isBlank()) return game.keyName(step.key()) + " also: " + use;
        }
        return "";
    }

    private String comboText() {
        if (recorded == null) return book.combo(chosen).map(combo -> combo.label(game::keyName)).orElse("");
        return recorded.isEmpty() ? "Press up to 3 keys" : KeyCombo.label(recorded, game::keyName) + "  (Enter to keep)";
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return recorded != null ? "Command key " + chosen + ", press the keys, then Enter"
                : "Command key " + chosen + ", " + status();
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(keyRows);
        all.addAll(List.of(record, clear, command));
        for (Line line : lines) all.addAll(List.of(line.condition, line.command, line.up, line.remove));
        all.add(add);
        all.add(close);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    private float labelWidth;

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.round(Math.min(MAX_W, b.width() - 16)), h = Math.round(Math.min(MAX_H, b.height() - 12));
        sheet = new Rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        close.place(sheet, sheet.y() + 14, ctx);
        float top = sheet.y() + 28, bottom = sheet.bottom() - PAD;
        float x = sheet.x() + PAD, right = sheet.right() - PAD;
        float listW = Math.min(LIST_W, Math.round(w * 0.3f));
        float rowH = Math.min(26, (bottom - top) / KeyBook.COUNT);
        for (int i = 0; i < keyRows.size(); i++) keyRows.get(i).setBounds(new Rect(x, top + i * rowH, listW, rowH), ctx);
        float cx = x + listW + PAD + 2;
        labelWidth = ctx.measurer().width("Otherwise", TextStyle.BODY) + 8;
        float clearW = 40, recordW = Math.max(66, record.measure(ctx, Constraints.UNBOUNDED).width());
        clear.setBounds(new Rect(right - clearW, top, clearW, 18), ctx);
        record.setBounds(new Rect(right - clearW - 4 - recordW, top, recordW, 18), ctx);
        // The lines shrink before they would run into the status at the foot.
        float y = top + 34, foot = bottom - 16;
        float step = Math.min(LINE, (foot - y) / (lines.size() + 2)), field = step - 2;
        float small = 16, half = (right - cx - 2 * (small + 2) - 4) * 0.5f;
        for (Line line : lines) {
            line.condition.setBounds(new Rect(cx + 14, y, half - 14, field), ctx);
            line.command.setBounds(new Rect(cx + half + 4, y, half, field), ctx);
            line.up.setBounds(new Rect(right - 2 * small - 2, y, small, field), ctx);
            line.remove.setBounds(new Rect(right - small, y, small, field), ctx);
            y += step;
        }
        command.setBounds(new Rect(cx + labelWidth, y, right - cx - labelWidth, field), ctx);
        float addW = add.measure(ctx, Constraints.UNBOUNDED).width() + 8;
        add.setBounds(new Rect(right - addW, y + step, addW, field), ctx);
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case PAGE_UP -> select(Math.max(1, chosen - 1));
            case PAGE_DOWN -> select(Math.min(KeyBook.COUNT, chosen + 1));
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        return sheet.contains(event.x(), event.y());
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        out.text("Command keys", sheet.x() + PAD, sheet.y() + 9, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        for (Component child : children()) child.paint(out, ctx);
        float cx = keyRows.getFirst().bounds().right() + PAD + 2;
        Rect top = record.bounds();
        String keys = comboText();
        float width = top.x() - cx - 6;
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, cx, top.y(), width, 17, Surfaces.round(theme, 2),
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        text(out, ctx, keys.isEmpty() ? "No combination" : keys, cx + 6, top.y() + 4, width - 12, TextStyle.BODY,
                recorded != null ? ThemeTokens.ACCENT_TEXT : keys.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT);
        String note = comboNote();
        text(out, ctx, note, cx + 6, top.y() + 21, sheet.right() - PAD - cx - 6, TextStyle.CAPTION,
                book.blocker(chosen) > 0 ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED);
        for (Line line : lines) {
            Rect at = line.condition.bounds();
            text(out, ctx, "If", cx, at.y() + (at.height() - 9) / 2, 12, TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
        }
        Rect at = command.bounds();
        text(out, ctx, lines.isEmpty() ? "Command" : "Otherwise", cx, at.y() + (at.height() - 9) / 2, labelWidth,
                TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
        text(out, ctx, status(), cx, sheet.bottom() - PAD - 10, sheet.right() - PAD - cx, TextStyle.CAPTION,
                error.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.WARNING);
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style,
                             io.github.maltenn.skyblockultimate.api.ui.ColorRef color) {
        if (text.isEmpty()) return;
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    /** One condition with its command. */
    private final class Line {
        final TextField condition = KeysPage.this.adopt(new TextField("island == \"garden\"", new TextEditState(), ignored -> edited()));
        final TextField command = KeysPage.this.adopt(new TextField("warp hub", new TextEditState(), ignored -> edited()));
        final Button up = KeysPage.this.adopt(new Button("↑", () -> up(this)));
        final Button remove = KeysPage.this.adopt(new Button("×", () -> KeysPage.this.remove(this)));

        Line(String when, String run) {
            boolean before = loading;
            loading = true;
            condition.setText(when);
            command.setText(run);
            loading = before;
        }
    }

    private final class KeyRow extends Component {
        private final int n;

        KeyRow(int n) {
            this.n = n;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return "Key " + n;
        }

        @Override
        public String valueText() {
            String combo = book.combo(n).map(c -> c.label(game::keyName)).orElse("");
            String bound = game.binding(n);
            return combo.isEmpty() ? bound : bound.isBlank() ? combo : bound + " or " + combo;
        }

        private String does() {
            KeyPlan plan = book.plan(n);
            if (plan.isEmpty()) return "";
            String first = plan.otherwise().isEmpty() ? plan.variants().getFirst().command() : plan.otherwise();
            int more = plan.variants().size() - (plan.otherwise().isEmpty() ? 1 : 0);
            return "/" + first + (more > 0 ? " +" + more : "");
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(26));
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            select(n);
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            select(n);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            boolean selected = n == chosen;
            Marks.row(out, ctx.theme(), b, selected, isHovered() || focusVisible());
            String keys = valueText(), does = does();
            boolean two = b.height() >= 25;
            var strong = selected ? ThemeTokens.TEXT : does.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT_SECONDARY;
            float x = b.x() + 7, width = b.width() - 12, y = b.y() + (two ? 3 : (b.height() - 9) / 2);
            // As wide as the widest number, so "10" keeps its distance in every font.
            float column = Math.round(ctx.measurer().width("10", TextStyle.BODY)) + 5;
            text(out, ctx, Integer.toString(n), x, y, column, TextStyle.BODY, strong);
            // A short row has no second line, so the keys go to its right end.
            float keysW = two || keys.isEmpty() ? 0
                    : Math.min((width - column) / 2, ctx.measurer().width(keys, TextStyle.CAPTION) + 1);
            text(out, ctx, does.isEmpty() ? "Empty" : does, x + column, y, width - column - (keysW > 0 ? keysW + 4 : 0),
                    TextStyle.BODY, strong);
            if (keysW > 0) text(out, ctx, keys, x + width - keysW, y + 1, keysW, TextStyle.CAPTION, ThemeTokens.ACCENT_TEXT);
            if (two) text(out, ctx, keys, x + column, b.y() + 14, width - column, TextStyle.CAPTION, ThemeTokens.ACCENT_TEXT);
        }
    }
}
