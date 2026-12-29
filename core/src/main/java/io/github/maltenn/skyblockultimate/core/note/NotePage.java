package io.github.maltenn.skyblockultimate.core.note;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The note box: one line to type in and, under it, the cards and alerts of the last minute to point
 * at with a click. Enter saves. It sits low on the screen so what the note is about stays visible.
 */
public final class NotePage extends Component {
    static final float WIDTH = 320;
    private static final float PAD = 8;
    private static final float FIELD_H = 20;
    private static final float CHIP_H = 15;
    /** The hotbar with the hearts and the experience bar over it, and a gap, in GUI pixels. */
    private static final float HOTBAR_ROOM = 44;
    private static final float GAP = 3;
    private static final int MAX_TEXT = 500;

    private final TextField field;
    private final List<Chip> chips = new ArrayList<>();
    private final List<Component> children = new ArrayList<>();
    private final BiConsumer<String, List<String>> save;
    private Rect sheet = Rect.EMPTY;
    private final Entrance entrance = new Entrance();
    private double openedAt = Double.NaN;

    /** @param save gets the text and the ids of the topics the player picked */
    public NotePage(List<NoteDraft.Topic> topics, BiConsumer<String, List<String>> save) {
        this.save = save;
        field = adopt(new TextField("What did you notice?",
                new TextEditState(MAX_TEXT, cp -> cp >= 32 && cp != 127 && cp != '§'), text -> { }));
        children.add(field);
        for (var topic : topics) {
            Chip chip = adopt(new Chip(topic, field::requestFocus));
            chips.add(chip);
            children.add(chip);
        }
    }

    public TextField field() {
        return field;
    }

    public String text() {
        return field.state().text().strip();
    }

    public List<String> about() {
        return chips.stream().filter(c -> c.on).map(c -> c.topic.id()).toList();
    }

    @Override
    public List<Component> children() {
        return children;
    }

    @Override
    public String label() {
        return "Note";
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float width = Math.round(Math.min(WIDTH, b.width() - 16));
        float inner = width - 2 * PAD;
        List<Rect> places = new ArrayList<>();
        float x = 0;
        float y = 0;
        for (Chip chip : chips) {
            float w = Math.round(Math.min(inner, chip.measure(ctx, Constraints.UNBOUNDED).width()));
            if (x > 0 && x + w > inner) {
                x = 0;
                y += CHIP_H + GAP;
            }
            places.add(new Rect(x, y, w, CHIP_H));
            x += w + GAP;
        }
        float chipsH = chips.isEmpty() ? 0 : y + CHIP_H + PAD;
        float header = 18;
        float height = PAD + header + FIELD_H + PAD + chipsH;
        float left = Math.round(b.x() + (b.width() - width) / 2);
        float top = Math.round(Math.max(b.y() + 8, b.y() + b.height() * 0.72f - height / 2));
        // Clear of the hotbar and the hearts under it; on a window too low for that, at least inside it.
        top = Math.round(Math.max(b.y(), Math.min(top, b.bottom() - height - HOTBAR_ROOM)));
        sheet = new Rect(left, top, width, height);
        float fieldTop = top + PAD + header;
        field.setBounds(new Rect(left + PAD, fieldTop, inner, FIELD_H), ctx);
        for (int i = 0; i < chips.size(); i++) {
            Rect p = places.get(i);
            chips.get(i).setBounds(new Rect(left + PAD + p.x(), fieldTop + FIELD_H + PAD + p.y(), p.width(), p.height()), ctx);
        }
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() == Key.ENTER) {
            submit();
            return true;
        }
        return false;
    }

    /** Saves when there is something to save: words, or at least a topic. */
    public void submit() {
        if (!text().isEmpty() || !about().isEmpty()) {
            save.accept(text(), about());
        }
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        var theme = ctx.theme();
        double now = ctx.clock().now();
        if (Double.isNaN(openedAt)) {
            openedAt = now;
        }
        float arrived = ctx.clock().reducedMotion() ? 1
                : (float) Math.min(1, (now - openedAt) / ctx.clock().style().ms(Motion.OPEN_MS));
        if (arrived < 1) {
            repaint();
        }
        entrance.open(out, ctx.clock().style(), arrived, Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, sheet, Surfaces.pixel(theme));
        out.fade(entrance.solid());
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        out.text("Note", sheet.x() + PAD, sheet.y() + PAD, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT),
                TextShadow.NONE);
        String hint = "Enter saves  ·  Esc cancels";
        out.text(hint, sheet.right() - PAD - ctx.measurer().width(hint, TextStyle.CAPTION), 
                sheet.y() + PAD + ctx.measurer().baseline(TextStyle.TITLE) - ctx.measurer().baseline(TextStyle.CAPTION),
                TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        children.forEach(child -> child.paint(out, ctx));
        entrance.end(out, theme);
        out.fade(1);
    }

    /** One thing the note may be about: click to pick it, click again to drop it. */
    static final class Chip extends Component {
        private static final int MAX_LABEL = 60;
        private final NoteDraft.Topic topic;
        private final String shown;
        /** Gives the keyboard back to the text after a pick with the mouse. */
        private final Runnable back;
        private boolean on;

        Chip(NoteDraft.Topic topic, Runnable back) {
            this.topic = topic;
            this.back = back;
            String label = topic.label().strip();
            shown = label.length() <= MAX_LABEL ? label : label.substring(0, MAX_LABEL - 1).stripTrailing() + "…";
        }

        @Override
        public Role role() {
            return Role.TOGGLE;
        }

        @Override
        public String label() {
            return topic.label();
        }

        @Override
        public String valueText() {
            return on ? "on" : "off";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(ctx.measurer().width(shown, TextStyle.CAPTION) + 12), c.clampHeight(CHIP_H));
        }

        private void toggle() {
            on = !on;
            sound(on ? UiSound.SWITCH_ON : UiSound.SWITCH_OFF);
            repaint();
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return false;
            }
            toggle();
            return true;
        }

        @Override
        public void onPointerUp(PointerEvent event) {
            back.run();
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() == Key.SPACE) {
                toggle();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            var theme = ctx.theme();
            var kind = on ? Surfaces.Kind.ACCENT : isHovered() ? Surfaces.Kind.HOVER : Surfaces.Kind.RAISED;
            var fill = on ? ThemeTokens.ACCENT : isHovered() ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED;
            Surfaces.fill(out, theme, kind, b.x(), b.y(), b.width(), b.height(), Surfaces.round(theme, 3), theme.color(fill));
            if (focusVisible()) {
                out.fillRect(b.x() + 2, b.bottom() - 2, b.width() - 4, 1, 0, theme.color(ThemeTokens.TEXT));
            }
            String text = shown;
            for (int end = shown.length() - 1; end > 0
                    && ctx.measurer().width(text, TextStyle.CAPTION) > b.width() - 6; end--) {
                text = shown.substring(0, end).stripTrailing() + "…";
            }
            float textW = ctx.measurer().width(text, TextStyle.CAPTION);
            out.text(text, b.x() + (b.width() - textW) / 2, b.y() + 4, TextStyle.CAPTION,
                    theme.color(on ? ThemeTokens.TEXT_ON_ACCENT : isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        }
    }
}
