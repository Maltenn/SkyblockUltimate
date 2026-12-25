package io.github.maltenn.skyblockultimate.core.chat;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.chat.ChatLine.Query;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * The chat search ({@code /sbu chat search}, docs/everyday.md): the lines still in the chat, where a
 * click goes to the line, and the lines our filters hid, each with who hid it and a way to have its
 * kind back. Lives in core so it is tested without the game.
 */
public final class ChatSearchPage extends Component {
    public static final String ALL = "All chats";
    /** What {@link ChatLine#channel} can be, after the choice for all of them. */
    public static final List<String> CHANNELS = List.of(ALL, "Public", "Party", "Guild", "Private", "NPC", "System");
    static final String CHAT = "Chat", HIDDEN = "Hidden";
    static final float MAX_W = 460, MAX_H = 300, PAD = 8, ROW_H = 26, ACTION_W = 64;

    private final Function<ChatLine, String> jump;
    private final TextField search = adopt(new TextField("Search, or from:name", new TextEditState(), ignored -> filter())
            .searchGlass());
    private final Segmented view = adopt(new Segmented("Lines", List.of(CHAT, HIDDEN), name -> name, CHAT, ignored -> filter()));
    private final Dropdown channel = adopt(new Dropdown("Channel", CHANNELS, name -> name, ALL, ignored -> filter()));
    private final ScrollList rows = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private List<ChatLine> chat = List.of();
    private List<ChatLine> hidden = List.of();
    private List<ChatLine> shown = List.of();
    /** Kinds the player has back since the page opened. */
    private final Set<String> back = new HashSet<>();
    private Query query = Query.parse("");
    private int picked = -1;
    private String note = "";
    private Rect sheet = Rect.EMPTY;

    /** @param jump goes to a line in the chat, or says in a few words why it cannot */
    public ChatSearchPage(Function<ChatLine, String> jump) {
        this.jump = jump;
    }

    /** Both newest first. */
    public void setLines(List<ChatLine> chat, List<ChatLine> hidden) {
        this.chat = List.copyOf(chat);
        this.hidden = List.copyOf(hidden);
        filter();
    }

    public TextField search() {
        return search;
    }

    public List<ChatLine> shown() {
        return shown;
    }

    /** Shows the lines our filters hid, or the chat again. */
    public void showHidden(boolean value) {
        view.choose(value ? 1 : 0);
    }

    private boolean inHidden() {
        return view.value().equals(HIDDEN);
    }

    private void filter() {
        query = Query.parse(search.state().text());
        String only = channel.value();
        shown = (inHidden() ? hidden : chat).stream()
                .filter(line -> (only.equals(ALL) || line.channel().equals(only)) && query.matches(line)).toList();
        rows.setCount(shown.size());
        rows.scrollTo(0);
        picked = shown.isEmpty() ? -1 : 0;
        note = "";
        repaint();
    }

    private void pick(int index) {
        if (shown.isEmpty()) return;
        picked = Math.clamp(index, 0, shown.size() - 1);
        rows.reveal(picked);
        repaint();
    }

    /** Goes to a line of the chat. A hidden line has no place there, so it is copied. */
    private void open(int index) {
        if (index < 0 || index >= shown.size()) return;
        pick(index);
        ChatLine line = shown.get(index);
        if (line.hidden() != null) {
            if (uiRoot() == null) return;
            uiRoot().context().clipboard().set(line.text());
            note = "Copied";
        } else {
            note = jump.apply(line);
        }
        repaint();
    }

    private static String kind(ChatLine.Hidden by) {
        return by.by() + "\n" + by.kind();
    }

    private void showAgain(ChatLine.Hidden by) {
        if (by.showAgain() == null) {
            by.settings().run();
            return;
        }
        by.showAgain().run();
        back.add(kind(by));
        note = (by.kind().isEmpty() ? by.by() : by.kind()) + " shown from now on";
        repaint();
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        String line = picked < 0 ? empty() : shown.get(picked).text();
        return "Chat search, " + shown.size() + " lines, " + line;
    }

    private String empty() {
        if (!(inHidden() ? hidden : chat).isEmpty()) return "No match";
        return inHidden() ? "Nothing hidden yet" : "No chat yet";
    }

    @Override
    public List<Component> children() {
        return List.of(search, view, channel, rows);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.round(Math.min(MAX_W, b.width() - 16)), h = Math.round(Math.min(MAX_H, b.height() - 12));
        sheet = rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        float x = sheet.x() + PAD, right = sheet.right() - PAD;
        search.setBounds(rect(x, sheet.y() + PAD, right - x, 20), ctx);
        float strip = sheet.y() + PAD + 26;
        view.setBounds(rect(x, strip, 116, 16), ctx);
        channel.setBounds(rect(right - 100, strip, 100, 16), ctx);
        float top = strip + 22;
        rows.setBounds(rect(x, top, right - x, sheet.bottom() - PAD - top), ctx);
    }

    private static Rect rect(float x, float y, float width, float height) {
        return new Rect(x, y, Math.max(0, width), Math.max(0, height));
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case UP -> pick(picked - 1);
            case DOWN -> pick(picked + 1);
            case ENTER -> open(picked);
            case PAGE_UP, PAGE_DOWN -> rows.onKey(event);
            case ESCAPE -> {
                if (search.state().text().isEmpty()) return false;
                search.setText("");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Typing anywhere searches. */
    @Override
    public boolean onChar(int codePoint) {
        search.requestFocus();
        return search.onChar(codePoint);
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
        Rect list = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, list.x() - 1, list.y() - 1, list.width() + 2, list.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        for (Component child : children()) child.paint(out, ctx);
        if (shown.isEmpty()) {
            out.text(empty(), list.x() + 6, list.y() + 6, TextStyle.BODY, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        }
        // Between the two choices: what the last action did, or how many lines there are.
        float from = view.bounds().right() + 8, room = channel.bounds().x() - 8 - from;
        String words = Marks.fit(ctx, note.isEmpty() ? shown.isEmpty() ? "" : "" + shown.size() : note, room, TextStyle.CAPTION);
        out.text(words, from, view.bounds().y() + 4, TextStyle.CAPTION,
                theme.color(note.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
    }

    /** One line: what it says, and under it when, where and who hid it. */
    private final class Row extends Component {
        private final int index;
        private final ChatLine line;
        private final Button action;

        Row(int index) {
            this.index = index;
            line = shown.get(index);
            action = line.hidden() == null ? null : adopt(new Button("", () -> showAgain(line.hidden())));
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return line.text();
        }

        @Override
        public String valueText() {
            return line.when() + " · " + (line.hidden() == null ? line.channel() : line.hidden().name());
        }

        @Override
        public List<Component> children() {
            return action == null ? List.of() : List.of(action);
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(200), c.clampHeight(ROW_H));
        }

        @Override
        protected void arrange(UiContext ctx) {
            if (action != null) action.setBounds(rect(bounds().right() - ACTION_W - 3, bounds().y() + 4, ACTION_W, 18), ctx);
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
            open(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean selected = index == picked;
            Marks.row(out, theme, b, selected, isHovered());
            float width = b.width() - 12 - (action == null ? 0 : ACTION_W + 4);
            int base = theme.color(selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            text(out, ctx, b.x() + 7, b.y() + 4, width, base, theme.color(ThemeTokens.ACCENT_TEXT));
            out.text(Marks.fit(ctx, valueText(), width, TextStyle.CAPTION), b.x() + 7, b.y() + 15, TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            if (action != null) {
                boolean done = back.contains(kind(line.hidden()));
                action.setText(done ? "Shown" : line.hidden().showAgain() == null ? "Settings" : "Show again");
                action.setEnabled(!done);
                action.paint(out, ctx);
            }
        }

        /** The text with the searched word in the accent colour. A long line starts near that word, so it is in sight. */
        private void text(DrawList out, UiContext ctx, float x, float y, float width, int base, int accent) {
            String text = line.text();
            String word = query.words().length == 0 ? "" : query.words()[0];
            int at = word.isEmpty() ? -1 : text.toLowerCase(Locale.ROOT).indexOf(word);
            var measurer = ctx.measurer();
            // A letter that changes length in lower case would move the mark, so such a line goes without.
            if (at < 0 || at + word.length() > text.length() || !text.regionMatches(true, at, word, 0, word.length())) {
                out.text(Marks.fit(ctx, text, width, TextStyle.BODY), x, y, TextStyle.BODY, base, TextShadow.NONE);
                return;
            }
            String before = text.substring(0, at);
            if (measurer.width(text.substring(0, at + word.length()), TextStyle.BODY) > width * 0.8f) {
                int from = at;
                while (from > 0 && measurer.width("…" + text.substring(from - 1, at), TextStyle.BODY) < width * 0.3f) from--;
                if (from > 0 && from < text.length() && Character.isLowSurrogate(text.charAt(from))) from++;
                before = "…" + text.substring(Math.min(from, at), at);
            }
            String hit = Marks.fit(ctx, text.substring(at, at + word.length()), width * 0.6f, TextStyle.BODY);
            float bw = measurer.width(before, TextStyle.BODY), hw = measurer.width(hit, TextStyle.BODY);
            out.text(before, x, y, TextStyle.BODY, base, TextShadow.NONE);
            out.text(hit, x + bw, y, TextStyle.BODY, accent, TextShadow.NONE);
            out.text(Marks.fit(ctx, text.substring(at + word.length()), Math.max(0, width - bw - hw), TextStyle.BODY),
                    x + bw + hw, y, TextStyle.BODY, base, TextShadow.NONE);
        }
    }
}
