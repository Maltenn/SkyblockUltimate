package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One of more than four options (design-language.md 6.2, dropdown): the value in Medium with a
 * drawn 5 x 3 chevron 3 gp after it, right-aligned in a {@code segmented_width} target. A click,
 * Enter, Space or Down opens a popover of 16-tall rows under it (over it when there is no room),
 * with a check on the current value; the popover is a {@link UiRoot} popup, so a click outside it
 * only closes it and Escape returns focus here.
 */
public final class Dropdown extends Component {
    static final float ROW = 16;
    static final float MENU_PAD = 2;
    /** What a value needs beside its name: the chevron and the air around both. */
    static final float ROOM = 16;

    private final String text;
    private final List<String> options;
    private final Function<String, String> names;
    private final Consumer<String> onChange;
    private final boolean alignLeft;
    private int index;
    private Menu menu;

    public Dropdown(String text, List<String> options, Function<String, String> names, String initial,
            Consumer<String> onChange) {
        this(text, options, names, initial, onChange, false);
    }

    /** {@code alignLeft}: the value at the left edge (the narrow-screen area picker). */
    public Dropdown(String text, List<String> options, Function<String, String> names, String initial,
            Consumer<String> onChange, boolean alignLeft) {
        this.text = Objects.requireNonNull(text);
        this.options = List.copyOf(options);
        if (this.options.isEmpty()) {
            throw new IllegalArgumentException("a dropdown needs options");
        }
        this.names = Objects.requireNonNull(names);
        this.onChange = Objects.requireNonNull(onChange);
        this.alignLeft = alignLeft;
        this.index = Math.max(0, this.options.indexOf(initial));
    }

    public String value() {
        return options.get(index);
    }

    public List<String> options() {
        return options;
    }

    public boolean isOpen() {
        UiRoot root = uiRoot();
        return menu != null && root != null && root.popup() == menu;
    }

    /** The open menu, for tests and the game test. */
    public Component menu() {
        return isOpen() ? menu : null;
    }

    public void choose(int value) {
        int clamped = Math.max(0, Math.min(options.size() - 1, value));
        if (clamped != index) {
            index = clamped;
            sound(UiSound.CLICK);
            onChange.accept(value());
        }
        repaint();
    }

    /** Opens the menu under (or over) this control. */
    public void open() {
        UiRoot root = uiRoot();
        if (root == null || !enabled()) {
            return;
        }
        menu = new Menu();
        Rect b = bounds();
        Rect view = root.viewport();
        UiContext ctx = root.context();
        float widest = 0;
        for (String o : options) {
            widest = Math.max(widest, ctx.measurer().width(names.apply(o), TextStyle.MEDIUM));
        }
        float w = Math.max(b.width(), widest + 28);
        float h = options.size() * ROW + 2 * MENU_PAD;
        float x = Math.min(b.right() - w, view.right() - w - 4);
        x = Math.max(view.x() + 4, alignLeft ? b.x() : x);
        // Below when it fits, else above when it fits, else the roomier side, cut to the screen;
        // a cut menu scrolls with the wheel and follows the arrow keys.
        float roomBelow = view.bottom() - 4 - (b.bottom() + 2);
        float roomAbove = b.y() - 2 - (view.y() + 4);
        boolean down = h <= roomBelow || h > roomAbove && roomBelow >= roomAbove;
        float shown = Math.max(ROW + 2 * MENU_PAD, Math.min(h, down ? roomBelow : roomAbove));
        float y = down ? b.bottom() + 2 : b.y() - 2 - shown;
        menu.setBounds(new Rect(x, y, w, shown), ctx);
        menu.hover = index;
        menu.up = !down;
        menu.unroll = null;
        menu.reveal(index);
        root.openPopup(menu, this);
    }

    public void close() {
        UiRoot root = uiRoot();
        if (root != null && isOpen()) {
            root.closePopup();
        } else if (menu != null && menu.uiRoot() != null) {
            menu.uiRoot().closePopup();
        }
    }

    @Override
    public Role role() {
        return Role.BUTTON;
    }

    @Override
    public String label() {
        return text;
    }

    @Override
    public String valueText() {
        return names.apply(value());
    }

    @Override
    public boolean focusable() {
        return enabled();
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        // The token width, or what the longest name needs with its chevron.
        float widest = 0;
        for (String o : options) {
            widest = Math.max(widest, ctx.measurer().width(names.apply(o), TextStyle.MEDIUM));
        }
        return new Size(c.clampWidth(Math.max(ctx.theme().number(ThemeTokens.SEGMENTED_WIDTH, 116),
                (float) Math.ceil(widest) + ROOM)), c.clampHeight(16));
    }

    @Override
    public boolean onPointerDown(PointerEvent event) {
        if (!enabled() || event.button() != PointerEvent.LEFT) {
            return false;
        }
        open();
        return true;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (!enabled()) {
            return false;
        }
        if (event.key() == Key.ENTER || event.key() == Key.SPACE || event.key() == Key.DOWN && event.ctrl()) {
            open();
            return true;
        }
        if (event.key() == Key.RIGHT) {
            choose(index + 1);
            return true;
        }
        if (event.key() == Key.LEFT) {
            choose(index - 1);
            return true;
        }
        return false;
    }

    /** The value, or as much of it as the control has room for. */
    private static String cut(UiContext ctx, String name, float room) {
        var m = ctx.measurer();
        if (m.width(name, TextStyle.MEDIUM) <= room) {
            return name;
        }
        int end = name.length();
        while (end > 1 && m.width(name.substring(0, end) + "…", TextStyle.MEDIUM) > room) {
            end--;
        }
        return name.substring(0, end).stripTrailing() + "…";
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Rect b = bounds();
        var theme = ctx.theme();
        var m = ctx.measurer();
        String shown = cut(ctx, names.apply(value()), b.width() - ROOM);
        float tw = m.width(shown, TextStyle.MEDIUM);
        float ty = Math.round(b.y() + (b.height() - m.lineHeight(TextStyle.MEDIUM)) / 2);
        float chevronX = alignLeft ? b.x() + 6 + tw + 3 : b.right() - 5;
        float tx = alignLeft ? b.x() + 6 : chevronX - 3 - tw;
        if (alignLeft) {
            boolean hot = isHovered() || isOpen();
            Surfaces.Kind kind = hot ? Surfaces.Kind.HOVER : Surfaces.Kind.RAISED;
            Surfaces.fill(out, theme, kind, b.x(), b.y(), b.width(), b.height(), theme.number(ThemeTokens.RADIUS, 3),
                    theme.color(hot ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
            chevronX = b.right() - 10;
        }
        out.text(shown, Math.round(tx), ty, TextStyle.MEDIUM,
                theme.color(enabled() ? ThemeTokens.TEXT : ThemeTokens.TEXT_DISABLED), TextShadow.NONE);
        Marks.chevron(out, chevronX, Math.round(b.centerY()) - 1.5f, true,
                theme.color(!enabled() ? ThemeTokens.TEXT_DISABLED
                        : isHovered() || isOpen() ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED));
        if (focusVisible()) {
            float rx = alignLeft ? b.x() : tx - 3;
            float rw = alignLeft ? b.width() : b.right() - rx;
            Marks.focusRing(out, theme, rx, b.y() + 1, rw, b.height() - 2, theme.number(ThemeTokens.RADIUS, 3));
        }
    }

    /** The popover: one row per option, the current one checked. */
    public final class Menu extends Component {
        private int hover;
        private float scroll;
        /** True when the menu opened above its control. */
        private boolean up;
        private Mover unroll;

        public int count() {
            return options.size();
        }

        /** How far the options are scrolled, in gp (0 unless the menu is cut by the screen). */
        public float scroll() {
            return scroll;
        }

        private float maxScroll() {
            return Math.max(0, options.size() * ROW + 2 * MENU_PAD - bounds().height());
        }

        /** Scrolls just enough that option {@code i} is fully shown. */
        void reveal(int i) {
            if (i < 0) {
                return;
            }
            float top = i * ROW;
            float view = bounds().height() - 2 * MENU_PAD;
            if (top < scroll) {
                scroll = top;
            } else if (top + ROW > scroll + view) {
                scroll = top + ROW - view;
            }
            scroll = Math.max(0, Math.min(maxScroll(), scroll));
        }

        /** The bounds of one option row (it may lie outside the menu when the menu is cut). */
        public Rect option(int i) {
            Rect b = bounds();
            return new Rect(b.x() + MENU_PAD, b.y() + MENU_PAD + i * ROW - scroll, b.width() - 2 * MENU_PAD, ROW);
        }

        private int indexAt(float y) {
            Rect b = bounds();
            if (y < b.y() + MENU_PAD || y >= b.bottom() - MENU_PAD) {
                return -1;
            }
            int i = (int) Math.floor((y - b.y() - MENU_PAD + scroll) / ROW);
            return i < 0 || i >= options.size() ? -1 : i;
        }

        @Override
        public Role role() {
            return Role.LIST;
        }

        @Override
        public String label() {
            return text;
        }

        @Override
        public String valueText() {
            return hover >= 0 ? names.apply(options.get(hover)) : "";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(bounds().width(), bounds().height());
        }

        @Override
        public void onHover(PointerEvent event) {
            int at = indexAt(event.y());
            if (at >= 0 && at != hover) {
                hover = at;
                repaint();
            }
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) {
                return true;
            }
            int at = indexAt(event.y());
            if (at >= 0) {
                choose(at);
                close();
            }
            return true;
        }

        @Override
        public boolean onScroll(float x, float y, float amount) {
            float next = Math.max(0, Math.min(maxScroll(), scroll - amount * ROW));
            if (next != scroll) {
                scroll = next;
                repaint();
            }
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            switch (event.key()) {
                case UP -> hover = Math.max(0, hover - 1);
                case DOWN -> hover = Math.min(options.size() - 1, hover + 1);
                case HOME -> hover = 0;
                case END -> hover = options.size() - 1;
                case ENTER, SPACE -> {
                    choose(hover);
                    close();
                    return true;
                }
                case TAB -> {
                    close();
                    return true;
                }
                default -> {
                    return false;
                }
            }
            reveal(hover);
            repaint();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            var theme = ctx.theme();
            var m = ctx.measurer();
            float radius = theme.number(ThemeTokens.RADIUS_LARGE, 5);
            if (unroll == null) {
                unroll = new Mover(ctx.clock(), 0);
                unroll.to(1, Motion.POP_MS, 0);
            }
            if (unroll.moving()) {
                // The box grows out of its control; the options are in place at once.
                float shown = Math.max(6, Motion.px(b.height() * unroll.value(), Surfaces.pixel(theme)));
                b = new Rect(b.x(), up ? b.bottom() - shown : b.y(), b.width(), shown);
                repaint();
            }
            Surfaces.floating(out, theme, Surfaces.Kind.RAISED, b.x(), b.y(), b.width(), b.height(), radius,
                    theme.color(ThemeTokens.SURFACE_RAISED));
            out.pushClip(b.x(), b.y() + MENU_PAD, b.width(), Math.max(0, b.height() - 2 * MENU_PAD));
            for (int i = 0; i < options.size(); i++) {
                Rect r = option(i);
                if (r.bottom() <= b.y() || r.y() >= b.bottom()) {
                    continue;
                }
                if (i == hover) {
                    Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, r.x(), r.y(), r.width(), r.height(),
                            theme.number(ThemeTokens.RADIUS, 3), theme.color(ThemeTokens.SURFACE_HOVER));
                }
                boolean current = i == index;
                TextStyle style = current ? TextStyle.MEDIUM : TextStyle.BODY;
                float ty = Math.round(r.y() + (r.height() - m.lineHeight(style)) / 2);
                out.text(names.apply(options.get(i)), r.x() + 6, ty, style,
                        theme.color(current || i == hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
                if (current) {
                    // The check, drawn: a short and a long stroke.
                    int accent = theme.color(ThemeTokens.ACCENT_TEXT);
                    float cx = r.right() - 12;
                    float cy = r.y() + 6;
                    for (float t = 0; t <= 2.0001f; t += 0.5f) {
                        out.fillRect(cx + t, cy + 1 + t, 1, 1, 0, accent);
                    }
                    for (float t = 0; t <= 4.0001f; t += 0.5f) {
                        out.fillRect(cx + 2 + t, cy + 3 - t, 1, 1, 0, accent);
                    }
                }
            }
            out.popClip();
        }
    }
}
