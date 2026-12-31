package io.github.maltenn.skyblockultimate.core.ui.page;

import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.SheetFrame;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What are you doing? One press on a tile says it, and the menu is gone. Auto leaves it to what the player does. The
 * tiles of this island come first, the others are fainter but work as well.
 */
public final class ActivityPage extends Component implements CloseButton.Host {
    private static final int COLUMNS = 5;
    private static final float TILE_W = 62, TILE_H = 42, GAP = 4;

    private final Doing doing;
    private final String island;
    private final CloseButton close = adopt(new CloseButton());
    private final SheetFrame frame = new SheetFrame(close);
    private final List<Tile> tiles = new ArrayList<>();
    private Rect sheet = Rect.EMPTY;
    private Runnable done = () -> { };

    /** @param island our id of the island the player is on, or empty */
    public ActivityPage(Doing doing, String island) {
        this.doing = Objects.requireNonNull(doing);
        this.island = Objects.requireNonNull(island);
        tiles.add(adopt(new Tile(null)));
        for (Activity activity : Activity.on(island)) tiles.add(adopt(new Tile(activity)));
    }

    /** What to do once one was picked: the screen closes. */
    public void onDone(Runnable value) {
        done = Objects.requireNonNull(value);
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    @Override
    public Rect sheetBounds() {
        return sheet;
    }

    /** Has the keyboard when the page opens: what counts now. */
    public Component first() {
        for (Tile tile : tiles) if (tile.chosen()) return tile;
        return tiles.getFirst();
    }

    @Override
    public String label() {
        return "What are you doing?";
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>(tiles);
        all.add(close);
        return all;
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.maxWidth(), c.maxHeight());
    }

    @Override
    protected void arrange(UiContext ctx) {
        int rows = Math.ceilDiv(tiles.size(), COLUMNS);
        sheet = SheetFrame.centred(bounds(), COLUMNS * (TILE_W + GAP) - GAP + 2 * SheetFrame.PAD,
                SheetFrame.BAR + 7 + rows * (TILE_H + GAP) - GAP + SheetFrame.PAD);
        frame.place(sheet, null, false, ctx);
        frame.bar(label(), "", null, List.of(), ctx);
        Rect body = frame.body();
        // In a very small window they get smaller instead of leaving it.
        float w = (float) Math.floor((body.width() + GAP) / COLUMNS) - GAP;
        float h = (float) Math.floor((body.height() + GAP) / rows) - GAP;
        for (int i = 0; i < tiles.size(); i++) {
            tiles.get(i).setBounds(new Rect(body.x() + i % COLUMNS * (w + GAP), body.y() + i / COLUMNS * (h + GAP), w, h), ctx);
        }
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        frame.paint(out, ctx);
        close.paint(out, ctx);
        for (Tile tile : tiles) tile.paint(out, ctx);
    }

    private void pick(Tile tile) {
        doing.pick(Optional.ofNullable(tile.activity));
        done.run();
    }

    @Override
    public boolean onKey(KeyEvent event) {
        var root = uiRoot();
        int at = root == null || !(root.focused() instanceof Tile tile) ? -1 : tiles.indexOf(tile);
        int step = switch (event.key()) {
            case LEFT -> -1;
            case RIGHT -> 1;
            case UP -> -COLUMNS;
            case DOWN -> COLUMNS;
            default -> 0;
        };
        if (step == 0 || at < 0) return false;
        int next = at + step;
        if (next >= 0 && next < tiles.size()) tiles.get(next).requestFocus();
        return true;
    }

    /** One activity, or Auto without one. */
    private final class Tile extends Component {
        private final Activity activity;

        Tile(Activity activity) {
            this.activity = activity;
        }

        boolean chosen() {
            return doing.picked().orElse(null) == activity;
        }

        /** What the mod found out by itself, while nothing is picked. */
        private boolean seen() {
            return activity != null && doing.picked().isEmpty() && doing.is(activity);
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return activity == null ? "Auto" : activity.title();
        }

        @Override
        public String valueText() {
            return chosen() ? "picked" : seen() ? "what you are doing" : "";
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(TILE_W), c.clampHeight(TILE_H));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() != PointerEvent.LEFT) return false;
            sound(UiSound.CLICK);
            pick(this);
            return true;
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            sound(UiSound.CLICK);
            pick(this);
            return true;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean chosen = chosen(), here = activity == null || activity.usual(island);
            int face = theme.color(isHovered() ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED);
            if (chosen) face = Colors.mix(face, theme.color(ThemeTokens.ACCENT), .3f);
            Surfaces.control(out, theme, Surfaces.Kind.RAISED, b.x(), b.y(), b.width(), b.height(), 1, 0, face);
            if (chosen || seen()) {
                out.strokeRect(b.x(), b.y(), b.width(), b.height(), 1, 0,
                        theme.color(chosen ? ThemeTokens.ACCENT : ThemeTokens.TEXT_MUTED));
            }
            float line = ctx.measurer().lineHeight(TextStyle.CHIP);
            float top = b.y() + Math.round((b.height() - 1 - 16 - 3 - line) / 2);
            float faint = here || isHovered() ? 1 : .5f;
            out.item(activity == null ? "minecraft:compass" : activity.icon(), b.x() + Math.round((b.width() - 16) / 2), top, 16, faint);
            String name = Marks.fit(ctx, label(), b.width() - 4, TextStyle.CHIP);
            out.text(name, b.x() + (b.width() - ctx.measurer().width(name, TextStyle.CHIP)) / 2, top + 19, TextStyle.CHIP,
                    theme.color(here || isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            if (focusVisible()) Marks.focusRing(out, theme, b.x(), b.y(), b.width(), b.height(), 0);
        }
    }
}
