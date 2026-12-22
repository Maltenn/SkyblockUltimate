package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoint.Mark;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.Swatch;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The waypoints of one island ({@code /sbu waypoint edit}): the list left, how the chosen one looks
 * right. Changes show in the world at once. Places themselves are set with {@code /sbu waypoint add}.
 */
public final class WaypointsPage extends Component {
    static final float MAX_W = 460, MAX_H = 230, PAD = 8, LIST_W = 150, ROW_H = 18, STEP = 24;
    /** Fainter than this a marker is as good as gone, and the look has its own switch for that. */
    static final int FAINTEST = 10;
    private static final int[] COLORS = {0xFF7AA2F7, 0xFF55FFFF, 0xFF55FF55, 0xFFFFFF55, 0xFFFFAA00, 0xFFFF5555, 0xFFFF55FF, 0xFFFFFFFF};

    private final Waypoints waypoints;
    private final String island;
    private final ScrollList rows = adopt(new ScrollList(0, ROW_H, Row::new).gutter(8));
    private final Slider opacity = adopt(new Slider("Opacity", FAINTEST, 100, 5, 100, this::opacity).showValue());
    private final TextField color = adopt(new TextField("Colour", new TextEditState(), this::typedColor));
    private final Button delete = adopt(new Button("Delete", this::delete));
    private final List<Dot> dots = new ArrayList<>();
    private Segmented marks;
    private List<Waypoint> shown;
    private int chosen;
    private boolean loading;
    private Rect sheet = Rect.EMPTY;

    public WaypointsPage(Waypoints waypoints, String island) {
        this.waypoints = waypoints;
        this.island = island;
        for (int argb : COLORS) dots.add(adopt(new Dot(argb)));
        refresh();
        select(0);
    }

    private void refresh() {
        shown = waypoints.savedOn(island);
        rows.setCount(shown.size());
    }

    public void select(int index) {
        chosen = Math.clamp(index, 0, Math.max(0, shown.size() - 1));
        var point = chosen();
        boolean any = point != null;
        for (Component c : List.of(opacity, color, delete)) c.setEnabled(any);
        loading = true;
        opacity.setValue(any ? Math.round((point.argb() >>> 24) / 2.55) : 100);
        color.setText(any ? hex(point) : "");
        loading = false;
        // A new strip, since choosing on the old one would count as the player's own choice.
        marks = adopt(new Segmented("Marker", List.of("full", "box", "outline", "beam", "name"), WaypointsPage::markName,
                any ? point.mark().name().toLowerCase(Locale.ROOT) : "full",
                mark -> change(chosen().argb(), Mark.valueOf(mark.toUpperCase(Locale.ROOT)))));
        marks.setEnabled(any);
        if (any) rows.reveal(chosen);
        relayout();
    }

    /** The chosen waypoint, or null on an island without any. */
    public Waypoint chosen() {
        return shown.isEmpty() ? null : shown.get(chosen);
    }

    public Segmented marks() {
        return marks;
    }

    private static String hex(Waypoint point) {
        return String.format(Locale.ROOT, "%06X", point.argb() & 0xFFFFFF);
    }

    private static String markName(String mark) {
        return switch (mark) {
            case "full" -> "Full";
            case "box" -> "Box";
            case "outline" -> "Edges";
            case "beam" -> "Beam";
            default -> "Name";
        };
    }

    private void change(int argb, Mark mark) {
        var old = chosen();
        if (loading || old == null) return;
        waypoints.put(island, new Waypoint(old.name(), old.x(), old.y(), old.z(), argb, mark));
        refresh();
        repaint();
    }

    private void opacity(double percent) {
        var point = chosen();
        if (point != null) change((int) Math.round(percent * 2.55) << 24 | point.argb() & 0xFFFFFF, point.mark());
    }

    private void typedColor(String text) {
        // While six digits are not there yet the old colour stays.
        if (!loading && chosen() != null) Swatch.parse(text).ifPresent(this::paintIn);
    }

    /** Takes the colour, keeps the opacity. */
    private void paintIn(int argb) {
        change(chosen().argb() & 0xFF000000 | argb & 0xFFFFFF, chosen().mark());
    }

    private void delete() {
        if (chosen() == null) return;
        waypoints.remove(island, chosen().name());
        refresh();
        select(chosen);
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return chosen() == null ? "Waypoints, none here" : "Waypoints, " + chosen().name();
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(List.of(rows, marks, opacity));
        all.addAll(dots);
        all.addAll(List.of(color, delete));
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
        sheet = new Rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + (b.height() - h) / 2), w, h);
        float top = sheet.y() + 28, bottom = sheet.bottom() - PAD, right = sheet.right() - PAD;
        float listW = Math.min(LIST_W, Math.round(w * 0.35f));
        rows.setBounds(new Rect(sheet.x() + PAD, top, listW, bottom - top), ctx);
        float cx = valuesX(ctx), y = top + 30;
        marks.setBounds(new Rect(cx, y, right - cx, 16), ctx);
        opacity.setBounds(new Rect(cx, y + STEP, right - cx, 16), ctx);
        float dot = 16, colorW = 52;
        for (int i = 0; i < dots.size(); i++) {
            dots.get(i).setBounds(new Rect(cx + i * Math.min(dot + 2, (right - cx - colorW - 4) / dots.size()), y + 2 * STEP, dot, 16), ctx);
        }
        color.setBounds(new Rect(right - colorW, y + 2 * STEP, colorW, 16), ctx);
        delete.setBounds(new Rect(right - 52, bottom - 18, 52, 18), ctx);
    }

    private float valuesX(UiContext ctx) {
        return rows.bounds().right() + PAD + ctx.measurer().width("Opacity", TextStyle.BODY) + 10;
    }

    @Override
    public boolean onKey(KeyEvent event) {
        switch (event.key()) {
            case UP -> select(chosen - 1);
            case DOWN -> select(chosen + 1);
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
        out.text("Waypoints", sheet.x() + PAD, sheet.y() + 9, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        Rect list = rows.bounds();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, list.x() - 1, list.y() - 1, list.width() + 2, list.height() + 2,
                Surfaces.round(theme, 2), theme.color(ThemeTokens.SURFACE_SUNKEN));
        var point = chosen();
        if (point == null) {
            text(out, ctx, "None here", list.x() + 6, list.y() + 6, list.width() - 12, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            text(out, ctx, "Add one with /sbu waypoint add <name>", list.right() + PAD + 2, list.y() + 6,
                    sheet.right() - list.right() - 2 * PAD, TextStyle.BODY, ThemeTokens.TEXT_MUTED);
            return;
        }
        for (Component child : children()) child.paint(out, ctx);
        float x = list.right() + PAD + 2, width = sheet.right() - PAD - x;
        text(out, ctx, point.name(), x, list.y(), width, TextStyle.MEDIUM, ThemeTokens.TEXT);
        text(out, ctx, point.x() + " " + point.y() + " " + point.z(), x, list.y() + 12, width, TextStyle.CAPTION, ThemeTokens.TEXT_MUTED);
        float y = marks.bounds().y() + 4;
        text(out, ctx, "Marker", x, y, width, TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
        text(out, ctx, "Opacity", x, y + STEP, width, TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
        text(out, ctx, "Colour", x, y + 2 * STEP, width, TextStyle.BODY, ThemeTokens.TEXT_SECONDARY);
    }

    private static void text(DrawList out, UiContext ctx, String text, float x, float y, float width, TextStyle style, ColorRef color) {
        out.text(Marks.fit(ctx, text, width, style), x, y, style, ctx.theme().color(color), TextShadow.NONE);
    }

    /** One colour to pick. */
    private final class Dot extends Component {
        private final int argb;

        Dot(int argb) {
            this.argb = argb;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return String.format(Locale.ROOT, "Colour %06X", argb & 0xFFFFFF);
        }

        @Override
        public boolean focusable() {
            return chosen() != null;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(16), c.clampHeight(16));
        }

        private void pick() {
            if (chosen() != null) color.setText(String.format(Locale.ROOT, "%06X", argb & 0xFFFFFF));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            pick();
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            pick();
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean now = chosen() != null && (chosen().argb() & 0xFFFFFF) == (argb & 0xFFFFFF);
            float inset = now ? 2 : isHovered() ? 2 : 3;
            if (now || focusVisible()) out.strokeRect(b.x(), b.y(), 16, 16, 1, 0, theme.color(ThemeTokens.FOCUS_RING));
            out.fillRect(b.x() + inset, b.y() + inset, 16 - 2 * inset, 16 - 2 * inset, 0, argb);
        }
    }

    private final class Row extends Component {
        private final int index;

        Row(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return shown.get(index).name();
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(LIST_W), c.clampHeight(ROW_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            select(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            if (index >= shown.size()) return;
            Rect b = bounds();
            boolean selected = index == chosen;
            Marks.row(out, ctx.theme(), b, selected, isHovered());
            var point = shown.get(index);
            out.fillRect(b.x() + 7, b.y() + 5, 8, 8, 0, point.argb());
            text(out, ctx, point.name(), b.x() + 20, b.y() + 4, b.width() - 24, TextStyle.BODY,
                    selected ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
        }
    }
}
