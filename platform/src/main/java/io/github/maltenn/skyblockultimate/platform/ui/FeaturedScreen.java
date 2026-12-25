package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.JsonElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.BadCode;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TourStage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Setups people have shared with us ({@code /sbu pack featured}), each as a picture of its look. Choosing one only
 * opens the page that lists what it would change.
 */
public final class FeaturedScreen extends SheetScreen {
    private static final int ACROSS = 3;
    private static final float GAP = 8;
    private static final float TILE_H = 90;
    private static final float WORDS_H = 28;

    private final PackDesk desk;
    private final List<FeaturedPack> all;
    private final TourStage stage;
    private final AlphaPainter fade = new AlphaPainter();
    private final Map<String, Map<String, JsonElement>> looks = new HashMap<>();
    private final List<Rect> tiles = new ArrayList<>();
    private int selected;
    private int firstRow;
    private double openedAt = Double.NaN;

    FeaturedScreen(PackDesk desk) {
        super(desk.host(), "Featured setups", desk.back().get());
        this.desk = desk;
        this.all = desk.featured().get();
        this.stage = new TourStage(desk.host());
        for (FeaturedPack pack : all) {
            pack.content().pack().look().ifPresent(code -> {
                try {
                    looks.put(pack.id(), Styles.read(code).values());
                } catch (BadCode newer) {
                    // Without a picture. Its page says what is left out.
                }
            });
        }
    }

    /** Where a tile was drawn last frame, or {@link Rect#EMPTY}, for the game test. */
    public Rect tileRect(int index) {
        return index < tiles.size() ? tiles.get(index) : Rect.EMPTY;
    }

    public List<FeaturedPack> packs() {
        return all;
    }

    private void open(int index) {
        if (index < all.size()) {
            click(1.1f);
            desk.open(desk.show(all.get(index)));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (minecraft == null || minecraft.level == null) {
            super.extractBackground(graphics);
        } else {
            veil(graphics);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        hits.clear();
        tiles.clear();
        try {
            draw(graphics);
        } catch (RuntimeException | LinkageError e) {
            failed("the featured setups", e);
        } finally {
            host.painter().end();
        }
    }

    private void draw(GuiGraphicsExtractor graphics) {
        Theme theme = Themes.blocky(host.runtime().theme());
        MinecraftPainter base = host.painter().begin(graphics);
        Rect s = sheetRect();
        if (Double.isNaN(openedAt)) {
            openedAt = host.clock().now();
        }
        float there = EASE.apply(progress(openedAt, Motion.OPEN_MS));
        base.pushTransform(Motion.slide(there, Motion.SLIDE_PANEL, Surfaces.pixel(theme)), 0, 1);
        Painter out = there < 1 ? fade.wrap(base, there) : base;
        Surfaces.sheet(out, theme, s.x(), s.y(), s.width(), s.height(), 0, solid(theme), true);
        out.grain(s.x(), s.y(), s.width(), s.height(), 0, theme.number(ThemeTokens.GRAIN_SURFACE, 0) / 1000f);
        out.text("Featured", s.x() + PAD, s.y() + PAD - 1, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        button(out, theme, "Your pack", "mine", new Rect(s.right() - 30 - 72, s.y() + PAD - 4, 72, 18), false, () -> {
            click(1);
            desk.open(desk.mine());
        });
        cross(out, theme, new Rect(s.right() - 26, s.y() + PAD - 5, 20, 20));
        float top = s.y() + PAD + 20;
        grid(out, base, graphics, theme, new Rect(s.x() + PAD, top, s.width() - 2 * PAD, s.bottom() - PAD - 14 - top));
        out.text(hint(), s.x() + PAD, s.bottom() - PAD - 7, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        base.popTransform();
    }

    private String hint() {
        return all.stream().anyMatch(FeaturedPack::sample) ? "These are samples until creators share theirs"
                : "Pick one to see what it changes";
    }

    /** As tall as the packs need, up to the full sheet. */
    @Override
    Rect sheetRect() {
        Rect full = super.sheetRect();
        int rows = Math.ceilDiv(Math.max(1, all.size()), ACROSS);
        float h = Math.min(full.height(), 2 * PAD + 34 + rows * (TILE_H + GAP));
        return new Rect(full.x(), Math.round((height - h) / 2), full.width(), h);
    }

    private void grid(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, Rect area) {
        int rows = Math.ceilDiv(all.size(), ACROSS);
        int fit = Math.max(1, (int) ((area.height() + GAP) / (TILE_H + GAP)));
        firstRow = Math.clamp(firstRow, 0, Math.max(0, rows - fit));
        boolean more = rows > fit;
        float w = Math.round((area.width() - (more ? 7 : 0) - (ACROSS - 1) * GAP) / ACROSS);
        for (int i = 0; i < all.size(); i++) {
            int row = i / ACROSS - firstRow;
            if (row < 0 || row >= fit) {
                tiles.add(Rect.EMPTY);
                continue;
            }
            Rect r = new Rect(area.x() + i % ACROSS * (w + GAP), area.y() + row * (TILE_H + GAP), w, Math.min(TILE_H, area.height()));
            tiles.add(r);
            tile(out, base, graphics, theme, i, r);
            int index = i;
            hits.add(new Hit(r, () -> open(index), "tile " + i));
        }
        if (more) {
            float x = area.right() - 3;
            out.fillRect(x, area.y(), 3, area.height(), 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
            out.fillRect(x, Math.round(area.y() + area.height() * firstRow / rows), 3, Math.round(area.height() * fit / rows), 0,
                    theme.color(ThemeTokens.TEXT_MUTED) | 0xFF000000);
        }
    }

    private void tile(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, int index, Rect r) {
        FeaturedPack pack = all.get(index);
        boolean hover = over(r);
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, r.x(), r.y(), r.width(), r.height(), 0,
                theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        Rect picture = new Rect(r.x() + 2, r.y() + 2, r.width() - 4, r.height() - WORDS_H - 3);
        var look = looks.get(pack.id());
        if (look != null) {
            stage.style(graphics, base, look, picture);
        } else {
            centred(out, pack.activity(), r.centerX(), picture.y() + picture.height() / 2 - 4, TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED));
        }
        String mark = desk.packs().updated(pack) ? "Updated" : pack.sample() ? "Sample" : pack.partner() ? "Partner" : "";
        float marked = mark.isEmpty() ? 0 : measure.width(mark, TextStyle.CAPTION) + 6;
        float y = r.bottom() - WORDS_H + 2;
        cut(out, pack.name(), r.x() + 5, y, r.width() - 10 - marked, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT));
        if (!mark.isEmpty()) {
            out.text(mark, r.right() + 1 - marked, y + 1, TextStyle.CAPTION, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        }
        cut(out, pack.by() + " · " + pack.activity(), r.x() + 5, y + 12, r.width() - 10, TextStyle.CAPTION,
                theme.color(ThemeTokens.TEXT_MUTED));
        if (hover || keyboard && index == selected) {
            out.strokeRect(r.x(), r.y(), r.width(), r.height(), 1, 0, theme.color(ThemeTokens.ACCENT));
        }
    }

    private void cut(Painter out, String text, float x, float y, float room, TextStyle style, int argb) {
        String shown = text;
        while (shown.length() > 1 && measure.width(shown, style) > room) {
            shown = shown.substring(0, shown.length() - (shown.endsWith("…") ? 2 : 1)).stripTrailing() + "…";
        }
        out.text(shown, x, y, style, argb, TextShadow.NONE);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (MouseButtons.toolkit(event) != io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent.LEFT) {
            return false;
        }
        keyboard = false;
        press(event);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        firstRow -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        switch (key) {
            case ESCAPE -> onClose();
            case LEFT -> step(-1);
            case RIGHT, TAB -> step(1);
            case UP -> step(-ACROSS);
            case DOWN -> step(ACROSS);
            case ENTER, SPACE -> open(selected);
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    private void step(int by) {
        // The first press only shows where the keyboard is.
        int to = keyboard ? selected + by : selected;
        keyboard = true;
        if (to >= 0 && to < all.size()) {
            selected = to;
            int row = selected / ACROSS;
            firstRow = Math.clamp(firstRow, Math.max(0, row - 1), row);
        }
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        if (selected < all.size()) {
            FeaturedPack pack = all.get(selected);
            output.add(NarratedElementType.HINT, Component.literal(pack.name() + ". " + pack.line() + ", " + (selected + 1) + " of "
                    + all.size() + ". Arrow keys choose, Enter shows what it changes."));
        }
    }
}
