package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.function.Consumer;

/**
 * A one-line text input. Editing logic lives in {@link TextEditState}; this class draws it, keeps
 * the caret in view by scrolling the text, and places the caret on click.
 */
public class TextField extends Component {
    static final float PAD = 6;

    private final String placeholder;
    private final TextEditState state;
    private final Consumer<String> onChange;
    private UiContext lastContext;
    private float scroll;
    private String hint = "";
    private boolean glass;
    private boolean number;

    public TextField(String placeholder, TextEditState state, Consumer<String> onChange) {
        this.placeholder = placeholder;
        this.state = state;
        this.onChange = onChange;
    }

    public TextEditState state() {
        return state;
    }

    /** A short hint at the right while the field is empty and not focused, in {@code text_disabled}. */
    public TextField hint(String value) {
        hint = value;
        return this;
    }

    /** Draws a small search glass before the text. */
    public TextField searchGlass() {
        glass = true;
        return this;
    }

    /** Shows a long whole number as 1,000,000 while nobody types in it. */
    public TextField number() {
        number = true;
        return this;
    }

    /** 12480 as 12,480; anything that is not a whole number of four digits or more stays as it is. */
    public static String grouped(String text) {
        return text.matches("-?[1-9]\\d{3,17}") ? String.format(java.util.Locale.ROOT, "%,d", Long.parseLong(text)) : text;
    }

    /** How much of the text fits into the width. */
    private String fitting(UiContext ctx, String text, float width) {
        int end = 0;
        while (end < text.length()) {
            int next = text.offsetByCodePoints(end, 1);
            if (ctx.measurer().width(shown(text.substring(0, next)), false) > width) break;
            end = next;
        }
        return text.substring(0, end);
    }

    /** Replaces the text, for example when a search is cleared. */
    public void setText(String value) {
        String before = state.text();
        state.setText(value);
        changed(before);
    }

    /** What is drawn and read out for this part of the text; a field can show one character as a word. */
    protected String shown(String text) {
        return text;
    }

    /** Draws the text of the field. Positions follow the width of {@link #shown}. */
    protected void paintText(DrawList out, UiContext ctx, String text, float x, float y, int argb) {
        out.text(text, x, y, 1, argb, false, TextShadow.NONE);
    }

    /** Where cut, copy and paste go. */
    protected Clipboard clipboard(UiContext ctx) {
        return ctx.clipboard();
    }

    private float textLeft() {
        return PAD + (glass ? 10 : 0);
    }

    @Override
    public Role role() {
        return Role.TEXT_FIELD;
    }

    @Override
    public String label() {
        return placeholder;
    }

    @Override
    public String valueText() {
        return shown(state.text());
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(120), c.clampHeight(20));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled() || lastContext == null) {
            return enabled();
        }
        state.moveTo(indexAt(event.x()), event.shift());
        repaint();
        return true;
    }

    @Override
    public void onPointerDrag(PointerEvent event) {
        if (lastContext != null) {
            state.moveTo(indexAt(event.x()), true);
            repaint();
        }
    }

    private int indexAt(float x) {
        String text = state.text();
        float local = x - bounds().x() - textLeft() + scroll;
        int best = 0;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i <= text.length(); i = i < text.length() ? text.offsetByCodePoints(i, 1) : i + 1) {
            float d = Math.abs(lastContext.measurer().width(shown(text.substring(0, i)), false) - local);
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        return best;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (!enabled() || lastContext == null) {
            return false;
        }
        if (event.key() == Key.TAB || event.key() == Key.ESCAPE || event.key() == Key.ENTER) {
            return false;
        }
        String before = state.text();
        boolean used = state.key(event, clipboard(lastContext));
        changed(before);
        return used;
    }

    @Override
    public boolean onChar(int codePoint) {
        if (!enabled()) {
            return false;
        }
        String before = state.text();
        state.typed(codePoint);
        changed(before);
        return true;
    }

    private void changed(String before) {
        if (!before.equals(state.text())) {
            sound(state.text().length() < before.length() ? UiSound.DELETE
                    : state.text().codePoints().filter(c -> c == ' ').count() > before.codePoints().filter(c -> c == ' ').count()
                    ? UiSound.SPACE : UiSound.KEY);
            onChange.accept(state.text());
        }
        repaint();
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        lastContext = ctx;
        Rect b = bounds();
        var theme = ctx.theme();
        var m = ctx.measurer();
        // design-language.md 6.2: a sunken well with no border; focus is an accent line along the
        // bottom inside the box and an accent caret.
        // Round 2: a deep well (inverted lighting, inner shadow, bottom lip); raised under the pointer.
        // Round 8: it stays a pressed-in well under the pointer (a field is not a button) and brightens.
        boolean hot = isHovered() && !isFocused();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, b.x(), b.y(), b.width(), b.height(), ctx.radius(),
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        if (hot) {
            out.fillRect(b.x() + 1, b.y() + 1, b.width() - 2, b.height() - 2, 0, 0x0CFFFFFF);
        }
        if (isFocused()) {
            out.fillRect(b.x() + ctx.radius(), b.y() + b.height() - 1, Math.max(0, b.width() - 2 * ctx.radius()), 1, 0,
                    theme.color(ThemeTokens.ACCENT));
        }
        String text = state.text();
        float left = textLeft();
        float inner = Math.max(0, b.width() - left - PAD);
        float caretX = m.width(shown(text.substring(0, state.caret())), false);
        if (!isFocused()) {
            // Nobody types here: a long text reads from its start.
            scroll = 0;
        } else if (caretX - scroll > inner) {
            scroll = caretX - inner;
        } else if (caretX < scroll) {
            scroll = caretX;
        }
        float tx = b.x() + left - scroll;
        float ty = Math.round(b.y() + (b.height() - m.lineHeight()) / 2);
        if (glass) {
            Marks.glass(out, b.x() + PAD, Math.round(b.centerY()) - 3.5f,
                    theme.color(isFocused() ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED));
        }
        if (text.isEmpty() && !isFocused() && !hint.isEmpty()) {
            float hw = m.width(hint, false);
            out.text(hint, b.right() - PAD - hw, ty, 1, theme.color(ThemeTokens.TEXT_DISABLED), false, TextShadow.NONE);
        }
        out.pushClip(b.x() + left, b.y(), inner, b.height());
        if (text.isEmpty()) {
            out.text(placeholder, b.x() + left, ty, 1, theme.color(ThemeTokens.TEXT_MUTED), false, TextShadow.NONE);
        }
        if (state.hasSelection()) {
            float s0 = m.width(shown(text.substring(0, state.selectionStart())), false);
            float s1 = m.width(shown(text.substring(0, state.selectionEnd())), false);
            out.fillRect(tx + s0, ty, s1 - s0, m.lineHeight(), 0, (theme.color(ThemeTokens.ACCENT) & 0x00FFFFFF) | 0x80000000);
        }
        int color = theme.color(enabled() ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED);
        String seen = number && !isFocused() ? grouped(text) : text;
        if (!isFocused() && m.width(shown(seen), false) > inner) {
            String start = fitting(ctx, seen, inner - m.width("…", false));
            paintText(out, ctx, start, tx, ty, color);
            out.text("…", tx + m.width(shown(start), false), ty, 1, color, false, TextShadow.NONE);
        } else {
            paintText(out, ctx, seen, tx, ty, color);
        }
        if (isFocused()) {
            out.fillRect(tx + caretX, ty - 1, 1, m.lineHeight() + 1, 0, theme.color(ThemeTokens.ACCENT));
        }
        out.popClip();
    }
}
