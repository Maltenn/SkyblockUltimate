package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.studio.ShareFacts.Fact;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;

/** What a code holds, before anything of it is added. Long texts go on in the next line, so all of it can be read. */
final class SharePreview extends Component {
    private static final float ROW = 13, LABEL = 62;

    /** Draws the widget itself. */
    interface Card {
        void paint(DrawList out, UiContext ctx, Rect well);
    }

    private record Line(String label, String text, boolean warn, boolean first) {
    }

    private final String title;
    private final List<Fact> facts;
    private final Card card;
    private final String note;
    private final Button add;
    private final Button back;
    private final ScrollList rows = adopt(new ScrollList(0, ROW, Row::new).gutter(8));
    private List<Line> lines = List.of();
    private float wrapped = -1;
    private Rect well = Rect.EMPTY;

    /**
     * @param card draws the widget, or null for a rule
     * @param note what is worth knowing beside the buttons, or empty
     */
    SharePreview(String title, List<Fact> facts, Card card, String note, Runnable add, Runnable back) {
        this.title = title;
        this.facts = List.copyOf(facts);
        this.card = card;
        this.note = note;
        this.add = adopt(new Button("Add", add));
        this.back = adopt(new Button("Back", back));
    }

    /** What the keyboard is on first: nothing is added by a key that was meant for something else. */
    Component first() {
        return back;
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        var out = new ArrayList<>(List.of(title));
        facts.forEach(f -> out.add(f.label() + ": " + f.text()));
        if (!note.isEmpty()) out.add(note);
        return String.join(", ", out);
    }

    @Override
    public List<Component> children() {
        return List.of(rows, back, add);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float top = b.y() + 22, foot = b.bottom() - 18;
        well = card == null ? Rect.EMPTY : Form.rect(b.x(), top, b.width(), Math.min(StudioPage.WELL + 20, (foot - top) * 0.6f));
        if (card != null) top = well.bottom() + 6;
        rows.setBounds(Form.rect(b.x(), top, b.width(), foot - 6 - top), ctx);
        back.setBounds(Form.rect(b.right() - 48, foot, 48, 18), ctx);
        add.setBounds(Form.rect(b.right() - 48 - 4 - 48, foot, 48, 18), ctx);
        float room = b.width() - LABEL - 8 - 12;
        if (room == wrapped) return;
        wrapped = room;
        var next = new ArrayList<Line>();
        for (Fact fact : facts) {
            var texts = wrap(ctx, fact.text(), room, TextStyle.BODY);
            for (int i = 0; i < texts.size(); i++) next.add(new Line(fact.label(), texts.get(i), fact.warn(), i == 0));
        }
        lines = List.copyOf(next);
        rows.setCount(lines.size());
    }

    /** At spaces, and inside a word that is wider than the room. */
    static List<String> wrap(UiContext ctx, String text, float width, TextStyle style) {
        var out = new ArrayList<String>();
        String left = text;
        while (ctx.measurer().width(left, style) > width) {
            int fits = 1;
            while (fits < left.length() && ctx.measurer().width(left.substring(0, fits + 1), style) <= width) fits++;
            int space = left.lastIndexOf(' ', fits);
            int cut = space > fits / 2 ? space + 1 : fits;
            if (cut < left.length() && Character.isLowSurrogate(left.charAt(cut)) && cut > 1) cut--;
            out.add(left.substring(0, cut));
            left = left.substring(cut);
        }
        out.add(left);
        return out;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() == Key.UP || event.key() == Key.DOWN) {
            rows.scrollTo(rows.scroll() + (event.key() == Key.UP ? -ROW : ROW));
            return true;
        }
        return false;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        Picker.text(out, ctx, title, b.x(), b.y() + 1, b.width(), TextStyle.TITLE, ThemeTokens.ACCENT_TEXT);
        if (card != null) card.paint(out, ctx, well);
        Rect list = rows.bounds();
        if (card == null || !lines.isEmpty()) {
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, list.x(), list.y(), list.width(), list.height(), Surfaces.round(theme, 2),
                    theme.color(ThemeTokens.SURFACE_SUNKEN));
        }
        for (Component child : children()) child.paint(out, ctx);
        Picker.text(out, ctx, note, b.x(), add.bounds().y() + 5, add.bounds().x() - 6 - b.x(), TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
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
            return lines.get(index).text();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW));
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Line line = lines.get(index);
            if (line.first()) {
                Picker.text(out, ctx, line.label(), b.x() + 6, b.y() + 3, LABEL - 6, TextStyle.BODY,
                        line.warn() ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED);
            }
            out.text(line.text(), b.x() + 6 + LABEL, b.y() + 3, TextStyle.BODY,
                    ctx.theme().color(line.warn() ? ThemeTokens.WARNING : ThemeTokens.TEXT), TextShadow.NONE);
        }
    }
}
