package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * A color: a swatch that opens a popover of named colors, and a field that takes a name or a code. Only a color is
 * ever reported; while something else is typed the old one stays and {@link #fits} is false.
 */
public final class ColorField extends Component {
    private static final float SWATCH = 16;
    private static final float GAP = 2;
    private static final int COLUMNS = 2;
    private static final float ROW = 16;
    private static final float MENU_PAD = 2;
    private static final int LONGEST = 24;
    private static final String USUAL = "Usual color";

    /** One cell of the popover; without a color it is the usual one. */
    private record Choice(String name, OptionalInt rgb) {
    }

    private final String text;
    private final String standard;
    private final Consumer<String> onChange;
    private final List<Choice> choices = new ArrayList<>();
    private final Pick pick = adopt(new Pick());
    private final Field field;
    private String value;
    private Menu menu;

    /**
     * @param text the setting's name, for narration (the row draws it)
     * @param standard the usual color as a code, or empty when it depends on something
     */
    public ColorField(String text, String value, String standard, Consumer<String> onChange) {
        this.text = Objects.requireNonNull(text);
        this.standard = Objects.requireNonNull(standard);
        this.value = value.isBlank() || ColorCode.parse(value).isEmpty() ? standard : value;
        this.onChange = Objects.requireNonNull(onChange);
        if (standard.isEmpty()) {
            choices.add(new Choice(USUAL, OptionalInt.empty()));
        }
        ColorCode.offered().forEach(c -> choices.add(new Choice(c.name(), OptionalInt.of(c.rgb()))));
        this.field = adopt(new Field());
    }

    /** The code that counts now. */
    public String value() {
        return value;
    }

    /** Whether what is typed is a color. */
    public boolean fits() {
        return fits(field.state().text());
    }

    private boolean fits(String typed) {
        return typed.isBlank() ? standard.isEmpty() : ColorCode.parse(typed).isPresent();
    }

    /** The part that is typed in. */
    public TextField field() {
        return field;
    }

    /** The button that shows the color and opens the named ones. */
    public Component swatch() {
        return pick;
    }

    /** The open popover, or null. */
    public Component menu() {
        UiRoot root = uiRoot();
        return menu != null && root != null && root.popup() == menu ? menu : null;
    }

    private void typed(String typed) {
        if (fits(typed)) {
            String code = typed.strip();
            // A name is stored as its code, so whatever reads the settings file finds a code.
            boolean name = !code.isEmpty() && !code.matches("#?[0-9A-Fa-f]+");
            // Written like the default: some readers take the plain digits only.
            if (code.startsWith("#") && !standard.startsWith("#")) code = code.substring(1);
            use(name ? ColorCode.code(ColorCode.of(code, 0), standard)
                    : solid(standard) && code.length() == 6 ? "FF" + code : code);
        }
        repaint();
    }

    /** Whether a code is eight plain digits of a color nothing shines through. */
    private static boolean solid(String code) {
        return code.length() == 8 && code.regionMatches(true, 0, "FF", 0, 2);
    }

    /** The code as it is shown: a solid color goes without its first FF, like everywhere else. */
    private String digits() {
        return solid(standard) && solid(value) ? value.substring(2) : value;
    }

    private void use(String code) {
        if (!code.equals(value)) {
            value = code;
            onChange.accept(code);
        }
    }

    private void choose(int index) {
        Choice choice = choices.get(index);
        sound(UiSound.CLICK);
        use(choice.rgb().isEmpty() ? "" : ColorCode.code(choice.rgb().getAsInt(), standard));
        field.state().setText(digits());
        repaint();
    }

    /** The choice that is the color now, or -1. */
    private int current() {
        OptionalInt now = ColorCode.parse(value);
        for (int i = 0; i < choices.size(); i++) {
            OptionalInt rgb = choices.get(i).rgb();
            if (rgb.isPresent() ? now.isPresent() && (now.getAsInt() & 0xFFFFFF) == rgb.getAsInt() : now.isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /** "Red" or the code. */
    private String spoken() {
        int at = current();
        return at >= 0 ? choices.get(at).name() : digits();
    }

    /** Opens the named colors under (or over) the swatch. */
    public void open() {
        UiRoot root = uiRoot();
        if (root == null || !enabled()) {
            return;
        }
        UiContext ctx = root.context();
        float widest = 0;
        for (Choice c : choices) {
            widest = Math.max(widest, ctx.measurer().width(c.name(), TextStyle.MEDIUM));
        }
        Rect b = bounds();
        Rect view = root.viewport();
        float w = COLUMNS * ((float) Math.ceil(widest) + 28) + 2 * MENU_PAD;
        float h = (float) Math.ceil(choices.size() / (float) COLUMNS) * ROW + 2 * MENU_PAD;
        float x = Math.max(view.x() + 4, Math.min(b.right() - w, view.right() - w - 4));
        boolean down = b.bottom() + 2 + h <= view.bottom() - 4 || view.bottom() - b.bottom() >= b.y() - view.y();
        float y = Math.max(view.y() + 4, down ? Math.min(b.bottom() + 2, view.bottom() - 4 - h) : b.y() - 2 - h);
        menu = new Menu();
        menu.setBounds(new Rect(x, y, w, h), ctx);
        menu.hover = Math.max(0, current());
        root.openPopup(menu, pick);
    }

    @Override
    public List<Component> children() {
        return List.of(pick, field);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(ctx.theme().number(ThemeTokens.SEGMENTED_WIDTH, 116)), c.clampHeight(16));
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        pick.setBounds(new Rect(b.x(), b.y(), SWATCH, b.height()), ctx);
        field.setBounds(new Rect(b.x() + SWATCH + GAP, b.y(), Math.max(0, b.width() - SWATCH - GAP), b.height()), ctx);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        pick.paint(out, ctx);
        field.paint(out, ctx);
    }

    private static void swatch(DrawList out, UiContext ctx, float x, float y, OptionalInt color) {
        var theme = ctx.theme();
        out.strokeRect(x, y, 12, 12, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(x + 1, y + 1, 10, 10, 0,
                color.isPresent() ? color.getAsInt() | 0xFF000000 : theme.color(ThemeTokens.SURFACE_SUNKEN));
        if (color.isPresent()) {
            Surfaces.bevel(out, theme, x + 1, y + 1, 10, 10, false);
        } else {
            out.fillRect(x + 4, y + 5, 4, 2, 0, theme.color(ThemeTokens.TEXT_MUTED));
        }
    }

    /** The swatch. */
    private final class Pick extends Component {
        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return text + ", pick";
        }

        @Override
        public String valueText() {
            return spoken();
        }

        @Override
        public boolean focusable() {
            return enabled();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(SWATCH), c.clampHeight(16));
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
            if (enabled() && (event.key() == Key.ENTER || event.key() == Key.SPACE)) {
                open();
                return true;
            }
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            swatch(out, ctx, b.x() + 2, b.y() + 2, ColorCode.parse(value));
            if (isHovered()) {
                out.fillRect(b.x() + 3, b.y() + 3, 10, 10, 0, 0x22FFFFFF);
            }
            if (focusVisible()) {
                Marks.focusRing(out, ctx.theme(), b.x() + 1, b.y() + 1, b.width() - 2, b.height() - 2, 0);
            }
        }
    }

    /** The field: it narrates the row's name, and the color's name with its code. */
    private final class Field extends TextField {
        Field() {
            super(standard.isEmpty() ? "Usual" : "", new TextEditState(LONGEST, c -> c >= ' '), ColorField.this::typed);
            state().setText(digits());
        }

        @Override
        public String label() {
            return text;
        }

        @Override
        public String valueText() {
            String code = state().text();
            return ColorCode.parse(code).isPresent() && !spoken().equals(code) ? code + ", " + spoken() : code;
        }

        /** Left with something that is no color, or with a name: show the code that counts. */
        @Override
        protected void onBlur() {
            if (!state().text().equals(digits())) {
                state().setText(digits());
                repaint();
            }
        }
    }

    /** The popover: a grid of swatches with their names, the current one checked. */
    private final class Menu extends Component {
        private int hover;

        private Rect cell(int i) {
            Rect b = bounds();
            float w = (b.width() - 2 * MENU_PAD) / COLUMNS;
            return new Rect(b.x() + MENU_PAD + i % COLUMNS * w, b.y() + MENU_PAD + i / COLUMNS * ROW, w, ROW);
        }

        private int at(PointerEvent event) {
            for (int i = 0; i < choices.size(); i++) {
                if (cell(i).contains(event.x(), event.y())) {
                    return i;
                }
            }
            return -1;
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
            return choices.get(hover).name();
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
            int at = at(event);
            if (at >= 0 && at != hover) {
                hover = at;
                repaint();
            }
        }

        private void close() {
            UiRoot root = uiRoot();
            if (root != null) {
                root.closePopup();
            }
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            int at = event.button() == PointerEvent.LEFT ? at(event) : -1;
            if (at >= 0) {
                choose(at);
                close();
            }
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            int last = choices.size() - 1;
            switch (event.key()) {
                case UP -> hover = hover < COLUMNS ? hover : hover - COLUMNS;
                case DOWN -> hover = hover + COLUMNS > last ? hover : hover + COLUMNS;
                case LEFT -> hover = Math.max(0, hover - 1);
                case RIGHT -> hover = Math.min(last, hover + 1);
                case HOME -> hover = 0;
                case END -> hover = last;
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
            repaint();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            var theme = ctx.theme();
            var m = ctx.measurer();
            Surfaces.floating(out, theme, Surfaces.Kind.RAISED, b.x(), b.y(), b.width(), b.height(),
                    theme.number(ThemeTokens.RADIUS_LARGE, 5), theme.color(ThemeTokens.SURFACE_RAISED));
            int current = current();
            for (int i = 0; i < choices.size(); i++) {
                Rect r = cell(i);
                if (i == hover) {
                    Surfaces.fill(out, theme, Surfaces.Kind.ROW_HOVER, r.x(), r.y(), r.width(), r.height(),
                            theme.number(ThemeTokens.RADIUS, 3), theme.color(ThemeTokens.SURFACE_HOVER));
                }
                swatch(out, ctx, r.x() + 3, r.y() + 2, choices.get(i).rgb());
                TextStyle style = i == current ? TextStyle.MEDIUM : TextStyle.BODY;
                out.text(choices.get(i).name(), r.x() + 19, Math.round(r.y() + (r.height() - m.lineHeight(style)) / 2), style,
                        theme.color(i == current || i == hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                        TextShadow.NONE);
                if (i == current) {
                    Marks.check(out, r.right() - 9, r.y() + 6, theme.color(ThemeTokens.ACCENT_TEXT));
                }
            }
        }
    }
}
