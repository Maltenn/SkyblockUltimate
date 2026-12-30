package io.github.maltenn.skyblockultimate.core.ui.page;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.ScrollList;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog.Area;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog.Mark;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * How things are marked in the world, area by area ({@code /sbu marks}). Every choice is a small picture of the same thing
 * twice, in the open and behind a wall, so that the player sees what they pick.
 */
public final class MarksPage extends Component implements CloseButton.Host {
    private static final float MAX_W = 500, MAX_H = 300, AREAS_W = 104, AREA_H = 16, GAP = 5;
    private static final float HEAD = 14, SCENE = 44, CAPTION = 13, SPACE = 8, ROW = HEAD + SCENE + CAPTION + SPACE;
    private static final TextStyle TAG = new TextStyle(TextStyle.Weight.MEDIUM, 7);
    private static final Map<String, String> NAMES = Map.of(MarkStyle.OUTLINE, "Outline", MarkStyle.WALLS, "Through walls",
            MarkStyle.NAME, "With its name", MarkStyle.BOTH, "Both");
    private static final String FORBIDDEN = "Hypixel does not allow it through walls";

    private final Settings settings;
    private final List<Area> areas;
    private final int here;
    private int open;
    private final ScrollList list, marks;
    private final Button outlines = adopt(new Button("Outlines only", () -> all(false)));
    private final Button usual = adopt(new Button("Back to usual", () -> all(true)));
    private final Button next = adopt(new Button("Next area", this::next).primary());
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private Rect sheet = Rect.EMPTY;
    private Runnable done = () -> { };

    /** @param mode the island the player is on, as Hypixel names it, or empty */
    public MarksPage(Settings settings, List<Area> areas, String mode) {
        this.settings = settings;
        this.areas = List.copyOf(areas);
        int found = -1;
        for (int i = 0; i < areas.size() && found < 0; i++) if (areas.get(i).modes().contains(mode)) found = i;
        here = found;
        open = Math.max(0, found);
        list = adopt(new ScrollList(areas.size(), AREA_H, AreaRow::new));
        marks = adopt(new ScrollList(0, ROW, MarkRow::new).gutter(8).fadeBottom(ThemeTokens.SURFACE));
        show(open);
    }

    /** What to do after the last area: the screen closes. */
    public void onDone(Runnable value) {
        done = value;
    }

    private void show(int area) {
        open = area;
        marks.setCount(areas.isEmpty() ? 0 : area().marks().size());
        marks.scrollTo(0);
        list.reveal(area);
        next.setText(open == areas.size() - 1 ? "Done" : "Next area");
        relayout();
        repaint();
    }

    private Area area() {
        return areas.get(open);
    }

    private void next() {
        if (open < areas.size() - 1) show(open + 1);
        else done.run();
    }

    /** All marks of the open area at once. */
    private void all(boolean reset) {
        for (Mark mark : area().marks()) {
            if (reset) settings.reset(mark.setting());
            else settings.set(mark.setting(), MarkStyle.OUTLINE);
        }
        repaint();
    }

    /** The area that is open, for tests. */
    String shown() {
        return area().id();
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    @Override
    public Rect sheetBounds() {
        return sheet;
    }

    @Override
    public String label() {
        return areas.isEmpty() ? "Marks" : "Marks, " + area().name();
    }

    @Override
    public List<Component> children() {
        return List.of(list, marks, outlines, usual, next, close);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.maxWidth(), c.maxHeight());
    }

    @Override
    protected void arrange(UiContext ctx) {
        sheet = SheetFrame.centred(bounds(), MAX_W, MAX_H);
        frame.place(sheet, null, true, ctx);
        frame.bar("Marks", areas.isEmpty() ? "" : (open + 1) + " of " + areas.size(), null, List.of(), ctx);
        frame.foot(List.of(outlines, usual), null, next, ctx);
        Rect body = frame.body();
        float w = Math.min(AREAS_W, Math.round(body.width() * 0.28f));
        list.setBounds(new Rect(body.x(), body.y(), w, body.height()), ctx);
        marks.setBounds(new Rect(body.x() + w + SPACE, body.y(), Math.max(0, body.width() - w - SPACE), body.height()), ctx);
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        frame.paint(out, ctx);
        Rect body = frame.body();
        out.fillRect(list.bounds().right() + SPACE / 2, body.y(), 1, body.height(), 0, ctx.theme().color(ThemeTokens.DIVIDER));
        for (Component child : children()) child.paint(out, ctx);
    }

    private final class AreaRow extends Component {
        private final int index;

        AreaRow(int index) {
            this.index = index;
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return areas.get(index).name() + (index == here ? ", you are here" : "");
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(AREAS_W), c.clampHeight(AREA_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
            sound(UiSound.CLICK);
            show(index);
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            show(index);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            var theme = ctx.theme();
            Marks.row(out, theme, b, index == open, isHovered());
            float dot = index == here ? 9 : 0;
            out.text(Marks.fit(ctx, areas.get(index).name(), b.width() - 10 - dot, TextStyle.BODY), b.x() + 6,
                    b.y() + (b.height() - ctx.measurer().lineHeight()) / 2, TextStyle.BODY,
                    theme.color(index == open ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            if (index == here) out.fillRect(b.right() - 9, b.centerY() - 2, 4, 4, 0, theme.color(ThemeTokens.SUCCESS));
            if (focusVisible()) Marks.focusRingInside(out, theme, b.x(), b.y(), b.width(), b.height(), 0);
        }
    }

    /** One kind of thing with its choices side by side. */
    private final class MarkRow extends Component {
        private final Mark mark;
        private final List<Component> tiles = new ArrayList<>();

        MarkRow(int index) {
            mark = area().marks().get(index);
            for (String style : mark.setting().choices()) tiles.add(adopt(new Tile(mark, style)));
        }

        @Override
        public List<Component> children() {
            return tiles;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.maxWidth(), c.clampHeight(ROW));
        }

        /** Always room for four, so the same choice has the same size in every row. */
        @Override
        protected void arrange(UiContext ctx) {
            Rect b = bounds();
            float w = (float) Math.floor((b.width() - 3 * GAP) / 4);
            for (int i = 0; i < tiles.size(); i++) {
                tiles.get(i).setBounds(new Rect(b.x() + i * (w + GAP), b.y() + HEAD, w, SCENE + CAPTION), ctx);
            }
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            var theme = ctx.theme();
            boolean off = !settings.get(mark.on());
            String aside = off ? "Off in the settings" : "";
            float side = ctx.measurer().width(aside, TextStyle.CAPTION);
            String name = Marks.fit(ctx, mark.name(), b.width() - side - 8, TextStyle.MEDIUM);
            out.text(name, b.x(), b.y() + 1, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            if (off) out.text(aside, b.right() - side, b.y() + 2, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            for (Component tile : tiles) tile.paint(out, ctx);
            if (!MarkStyle.mayShowThroughWalls(mark.setting())) {
                float x = tiles.getLast().bounds().right() + GAP + 3, room = b.right() - x;
                float y = b.y() + HEAD + 8;
                for (String line : wrap(ctx, FORBIDDEN, room)) {
                    out.text(line, x, y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
                    y += 10;
                }
            }
        }
    }

    private static List<String> wrap(UiContext ctx, String text, float width) {
        var out = new ArrayList<String>();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && ctx.measurer().width(longer, TextStyle.CAPTION) > width) {
                out.add(line);
                line = word;
            } else {
                line = longer;
            }
        }
        out.add(line);
        return out;
    }

    /** What one choice looks like, and the button that picks it. */
    private final class Tile extends Component {
        private final Mark mark;
        private final String style;

        Tile(Mark mark, String style) {
            this.mark = mark;
            this.style = style;
        }

        private boolean chosen() {
            return settings.get(mark.setting()).equals(style);
        }

        private void pick() {
            settings.set(mark.setting(), style);
            MarksPage.this.repaint();
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return mark.name() + ": " + NAMES.get(style);
        }

        @Override
        public String valueText() {
            return chosen() ? "chosen" : "";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(80), c.clampHeight(SCENE + CAPTION));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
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
            var theme = ctx.theme();
            boolean chosen = chosen();
            scene(out, ctx, new Rect(b.x() + 1, b.y() + 1, b.width() - 2, SCENE - 1));
            out.fillRect(b.x() + 1, b.y() + SCENE, b.width() - 2, CAPTION - 1, 0,
                    theme.color(chosen ? ThemeTokens.ACCENT : isHovered() ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
            out.strokeRect(b.x(), b.y(), b.width(), b.height(), 1, 0,
                    theme.color(chosen ? ThemeTokens.ACCENT : isHovered() ? ThemeTokens.ACCENT_TEXT : ThemeTokens.PIXEL_OUTLINE));
            String text = Marks.fit(ctx, NAMES.get(style), b.width() - 6, TextStyle.CHIP);
            out.text(text, b.x() + (b.width() - ctx.measurer().width(text, TextStyle.CHIP)) / 2, b.y() + SCENE + 2, TextStyle.CHIP,
                    theme.color(chosen ? ThemeTokens.TEXT_ON_ACCENT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            if (focusVisible()) Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), 0);
        }

        /** The thing in the open at the left, and the same one behind a wall at the right. */
        private void scene(DrawList out, UiContext ctx, Rect r) {
            out.pushClip(r.x(), r.y(), r.width(), r.height());
            float ground = r.bottom() - 9, size = 16;
            out.fillGradient(r.x(), r.y(), r.width(), ground - r.y(), 0, 0xFF26304F, 0xFF33406A, 0.6f, 0xFF46568A);
            out.fillRect(r.x(), ground, r.width(), r.bottom() - ground, 0, 0xFF2E3B34);
            out.fillRect(r.x(), ground, r.width(), 1, 0, 0xFF46594C);
            float half = r.width() / 2, top = ground - size + 3;
            float left = Math.round(r.x() + half / 2 - size / 2), right = Math.round(r.x() + half * 1.5f - size / 2);
            out.item(mark.picture(), left, top, size);
            out.item(mark.picture(), right, top, size);
            wall(out, Math.round(r.x() + half) + 2, ground - 21, r.right() - 2, ground + 5);
            thing(out, ctx, left, top, size, half);
            if (MarkStyle.throughWalls(style)) thing(out, ctx, right, top, size, half);
            out.popClip();
        }

        private void thing(DrawList out, UiContext ctx, float x, float y, float size, float room) {
            out.strokeRect(x - 2, y - 2, size + 4, size + 4, 1, 0, mark.argb());
            if (!MarkStyle.named(style)) return;
            String text = Marks.fit(ctx, mark.tag(), room - 2, TAG);
            out.text(text, x + (size - ctx.measurer().width(text, TAG)) / 2, y - 12, TAG, mark.argb(), TextShadow.QUIET);
        }

        private void wall(DrawList out, float x, float y, float right, float bottom) {
            out.fillRect(x, y, right - x, bottom - y, 0, 0xFF3A3F4B);
            boolean odd = false;
            for (float row = y; row < bottom; row += 5, odd = !odd) {
                for (float at = x - (odd ? 5 : 0); at < right; at += 10) {
                    float from = Math.max(x, at), to = Math.min(right, at + 9);
                    if (to > from) out.fillRect(from, row, to - from, Math.min(4, bottom - row), 0, odd ? 0xFF6B7282 : 0xFF757D8E);
                }
            }
        }
    }
}
