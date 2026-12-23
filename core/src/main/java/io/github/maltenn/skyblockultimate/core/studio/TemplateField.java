package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.function.Consumer;
import java.util.function.Function;

/** A line of text with values in it, each shown as a word on a block. Backspace takes out the whole value. */
final class TemplateField extends TextField {
    private final String label;
    private final TemplateText values;
    private final Function<String, String> names;
    private final Runnable left;

    /** @param example shown while the field is empty */
    TemplateField(String label, String example, String source, Function<String, String> names, Consumer<String> onChange, Runnable left) {
        this(label, example, source, new TemplateText(), names, onChange, left);
    }

    private TemplateField(String label, String example, String source, TemplateText values, Function<String, String> names,
                          Consumer<String> onChange, Runnable left) {
        super(example, state(values.read(source)), text -> onChange.accept(values.source(text)));
        this.label = label;
        this.values = values;
        this.names = names;
        this.left = left;
    }

    private static TextEditState state(String text) {
        var state = new TextEditState(500, cp -> cp >= 32 && cp != 127);
        state.setText(text);
        return state;
    }

    /** Puts a value where the caret is. */
    void insert(String before, String placeholder) {
        String was = state().text();
        state().insert(before + values.add(placeholder));
        String now = state().text();
        // Through setText, so it counts as the player's own change.
        int caret = state().caret();
        state().setText(was);
        setText(now);
        state().moveTo(caret, false);
    }

    /** A closing brace typed by someone who knows them makes a value too. */
    @Override
    public boolean onChar(int codePoint) {
        boolean used = super.onChar(codePoint);
        if (codePoint == '}') {
            int end = state().caret();
            int start = state().text().lastIndexOf('{', end);
            String typed = start < 0 ? "" : state().text().substring(start, end);
            String read = values.paste(typed);
            if (!typed.isEmpty() && !read.equals(typed)) {
                String rest = state().text().substring(end);
                setText(state().text().substring(0, start) + read + rest);
                state().moveTo(start + read.length(), false);
            }
        }
        return used;
    }

    @Override
    protected Clipboard clipboard(UiContext ctx) {
        Clipboard real = ctx.clipboard();
        return new Clipboard() {
            @Override
            public String get() {
                return values.paste(real.get());
            }

            @Override
            public void set(String text) {
                real.set(values.source(text));
            }
        };
    }

    private String word(int codePoint) {
        return names.apply(values.name(codePoint));
    }

    /** With a space at each side for the block's edge. */
    @Override
    protected String shown(String text) {
        if (text.codePoints().noneMatch(TemplateText::isValue)) return text;
        var out = new StringBuilder();
        text.codePoints().forEach(c -> {
            if (TemplateText.isValue(c)) out.append(' ').append(word(c)).append(' ');
            else out.appendCodePoint(c);
        });
        return out.toString();
    }

    @Override
    protected void paintText(DrawList out, UiContext ctx, String text, float x, float y, int argb) {
        var m = ctx.measurer();
        int from = 0;
        for (int i = 0; i <= text.length(); ) {
            int c = i < text.length() ? text.codePointAt(i) : -1;
            if (c >= 0 && !TemplateText.isValue(c)) {
                i += Character.charCount(c);
                continue;
            }
            float at = x + m.width(shown(text.substring(0, from)), false);
            if (i > from) out.text(text.substring(from, i), at, y, 1, argb, false, TextShadow.NONE);
            if (c < 0) return;
            float start = x + m.width(shown(text.substring(0, i)), false);
            i += Character.charCount(c);
            float end = x + m.width(shown(text.substring(0, i)), false);
            out.fillRect(start + 1, y - 2, end - start - 2, m.lineHeight() + 3, 0, ctx.theme().color(ThemeTokens.SURFACE_SELECTED));
            out.text(" " + word(c) + " ", start, y, 1, ctx.theme().color(ThemeTokens.ACCENT_TEXT), false, TextShadow.NONE);
            from = i;
        }
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    protected void onBlur() {
        left.run();
    }
}
