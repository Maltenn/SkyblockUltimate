package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The first-launch tour (Marc, round 5: "a display screen on first launch that gives a quick
 * tutorial, showing how things look on the different presets they can click back and forth
 * through easily"). Four steps: welcome; the look, with a live preview (a HUD card, a chest menu
 * and an item tooltip drawn by the real painters, while the HUD, chat and hotbar behind the sheet
 * re-skin as the player flips); how much to show (the presets, #175); done.
 *
 * <p>Opens once, the first time the player is in a world ({@link Looks#WELCOME_SEEN}), and again
 * from the settings screen's Tour button or {@code /sbu tour}. The screen itself is drawn in the
 * look being shown. Escape closes it at any step; nothing here is sent to the server.
 */
public final class WelcomeScreen extends net.minecraft.client.gui.screens.Screen implements TooltipStyle.ItemPreview {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int STEPS = 4;
    private static final int LOOK_STEP = 1;
    private static final int PRESET_STEP = 2;
    private static final float SHEET_W = 420;
    private static final float SHEET_H = 228;
    private static final float PAD = 14;
    private static final Easing EASE = Easing.cubicBezier(.2f, .8f, .2f, 1);
    /** The sample chest: slot index (row * 9 + column) to a vanilla item and its rarity token. */
    private static final String[][] CHEST_ITEMS = {
            {"7", "diamond_sword", "rarity_legendary"}, {"2", "enchanted_book", "rarity_epic"},
            {"3", "golden_carrot", "rarity_rare"}, {"5", "ender_pearl", "rarity_uncommon"},
            {"10", "wheat", ""}, {"11", "emerald", "rarity_rare"}, {"12", "bone", ""},
            {"14", "sugar_cane", ""}, {"16", "blaze_rod", "rarity_epic"}, {"20", "nether_star", "rarity_mythic"},
            {"22", "cookie", "rarity_uncommon"}};
    /** The hovered slot of the side-by-side scenes (the sword moved into their six columns). */
    private static final int MINI_HOVERED = 7;

    private final HudHost host;
    private final Settings settings;
    private final net.minecraft.client.gui.screens.Screen parent;
    private final MinecraftTextMeasurer measure = new MinecraftTextMeasurer();
    private final AlphaPainter fade = new AlphaPainter();
    private final List<Hit> hits = new ArrayList<>();
    private int step;
    private String look;
    private String previousLook;
    private long stepAt = System.nanoTime();
    private long lookAt;
    private int direction = 1;
    private double mouseX = -1;
    private double mouseY = -1;
    private int drawFailures;
    private final Rect[] tabs = new Rect[Looks.LEVELS.size()];

    /** A clickable area of this frame. */
    private record Hit(Rect rect, Runnable action, String name) {
    }

    public WelcomeScreen(HudHost host, net.minecraft.client.gui.screens.Screen parent) {
        super(Component.literal("Skyblock Ultimate"));
        this.host = host;
        this.parent = parent;
        this.settings = host.kernel().settings();
        this.look = Looks.current(settings);
        this.previousLook = look;
        settings.set(Looks.WELCOME_SEEN, true);
    }

    /** The current step, 0 to 3, for the game test. */
    public int step() {
        return step;
    }

    /** The look shown, for the game test. */
    public String look() {
        return look;
    }

    /** Where a look tab was drawn last frame (the game test clicks it), or {@link Rect#EMPTY}. */
    public Rect tabRect(int index) {
        Rect tab = tabs[index];
        return tab == null ? Rect.EMPTY : tab;
    }

    /** Goes to a step (the game test, and the buttons). */
    public void go(int to) {
        int target = Math.clamp(to, 0, STEPS - 1);
        if (target == step) {
            return;
        }
        direction = target > step ? 1 : -1;
        step = target;
        stepAt = System.nanoTime();
        click(1.0f);
    }

    /** Shows and applies a look; the world behind the sheet changes with it. */
    public void pick(String value) {
        if (!Looks.LEVELS.contains(value) || value.equals(look)) {
            return;
        }
        previousLook = look;
        look = value;
        lookAt = System.nanoTime();
        Looks.choose(settings, value);
        click(1.15f);
    }

    private void shift(int by) {
        int i = Looks.LEVELS.indexOf(look);
        pick(Looks.LEVELS.get(Math.floorMod(i + by, Looks.LEVELS.size())));
    }

    private void click(float pitch) {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch, 0.25f));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (minecraft == null || minecraft.level == null) {
            super.extractBackground(graphics);
            return;
        }
        // A light veil only: the HUD, chat and hotbar stay readable behind the sheet, since they
        // are what changes when the player flips looks.
        graphics.fill(0, 0, width, height, host.runtime().theme().color(ThemeTokens.EDITOR_SCRIM));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        hits.clear();
        Theme theme = host.runtime().theme();
        MinecraftPainter painter = host.painter().begin(graphics);
        try {
            Rect sheet = sheetRect();
            float radius = theme.number(ThemeTokens.RADIUS_LARGE, 0);
            // Nearly opaque even in Classic, whose surfaces are see-through: chat behind must not
            // show through the text.
            int flat = theme.color(ThemeTokens.SURFACE);
            if (flat >>> 24 < 0xF0) {
                flat = 0xF0000000 | flat & 0xFFFFFF;
            }
            Surfaces.sheet(painter, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(), radius, flat, true);
            painter.grain(sheet.x(), sheet.y(), sheet.width(), sheet.height(), radius,
                    theme.number(ThemeTokens.GRAIN_SURFACE, 0) / 1000f);
            float t = progress(stepAt, 220);
            float eased = EASE.apply(t);
            Painter content = fade.wrap(painter, eased);
            float slide = (1 - eased) * 10 * direction;
            content.pushTransform(slide, 0, 1);
            switch (step) {
                case 0 -> welcome(content, theme, sheet);
                case LOOK_STEP -> lookStep(content, graphics, theme, sheet, eased);
                case PRESET_STEP -> presetStep(content, theme, sheet);
                default -> done(content, theme, sheet);
            }
            content.popTransform();
            footer(painter, theme, sheet);
        } catch (RuntimeException | LinkageError e) {
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the tour", e);
            }
        } finally {
            painter.end();
        }
    }

    private Rect sheetRect() {
        float w = Math.min(SHEET_W, width - 16f);
        float h = Math.min(SHEET_H, height - 16f);
        return new Rect(Math.round((width - w) / 2), Math.round((height - h) / 2), w, h);
    }

    /** 0 to 1 over {@code ms} since {@code since}; 1 at once with reduced motion. */
    private float progress(long since, double ms) {
        if (host.clock().reducedMotion()) {
            return 1;
        }
        return (float) Math.clamp((System.nanoTime() - since) / 1e6 / ms, 0, 1);
    }

    private void welcome(Painter out, Theme theme, Rect s) {
        float cx = s.x() + s.width() / 2;
        // The block below is 70 tall; centred between the top edge and the footer.
        float y = s.y() + Math.max(14, (s.height() - 34 - 70) / 2);
        mark(out, theme, cx, y + 14);
        y += 40;
        centred(out, "Skyblock Ultimate", cx, y, TextStyle.TITLE_LARGE, theme.color(ThemeTokens.TEXT));
        y += 18;
        centred(out, "Every SkyBlock tool, in your look.", cx, y, TextStyle.BODY,
                theme.color(ThemeTokens.TEXT_SECONDARY));
    }

    /** The mark: a diamond in the signature gradient over a soft glow. */
    private static void mark(Painter out, Theme theme, float cx, float cy) {
        int glow = theme.color(ThemeTokens.GLOW);
        if (glow >>> 24 != 0) {
            out.shadow(cx - 6, cy - 6, 12, 12, 6, 14, 0, glow);
        }
        for (int row = -10; row <= 10; row++) {
            float half = 10 - Math.abs(row);
            int color = Colors.mix(theme.color(ThemeTokens.ACCENT_START), theme.color(ThemeTokens.ACCENT_END),
                    (row + 10) / 20f);
            out.fillRect(cx - half, cy + row, half * 2, 1, 0, color);
        }
        out.fillRect(cx - 1, cy - 4, 2, 8, 0, Colors.withAlpha(theme.color(ThemeTokens.TEXT_ON_ACCENT), 90));
        out.fillRect(cx - 4, cy - 1, 8, 2, 0, Colors.withAlpha(theme.color(ThemeTokens.TEXT_ON_ACCENT), 90));
    }

    /**
     * The looks side by side (round 6, Marc: "tweak"; fewer words, no title): one column per look,
     * each the same small scene (a menu with a hovered slot, a HUD card and the item's tooltip)
     * drawn in that look's own theme and font. The picked column is lit and outlined, the others
     * sit back; a click on a column (or the arrow keys) picks it, and the world behind the sheet
     * changes with it. One short line under the columns says what the picked look is.
     */
    private void lookStep(Painter out, GuiGraphicsExtractor graphics, Theme theme, Rect s, float eased) {
        float gap = 8;
        float top = s.y() + PAD;
        float bottom = s.bottom() - 34 - 16;
        float w = (s.width() - 2 * PAD - 2 * gap) / 3;
        boolean gameFont = !UiFonts.smooth();
        boolean pixelShadow = UiFonts.pixelShadow();
        float p = EASE.apply(progress(lookAt, 180));
        try {
            for (int i = 0; i < Looks.LEVELS.size(); i++) {
                String level = Looks.LEVELS.get(i);
                Rect col = new Rect(Math.round(s.x() + PAD + i * (w + gap)), top, Math.round(w), bottom - top);
                tabs[i] = col;
                hits.add(new Hit(col, () -> pick(level), Looks.name(level)));
                boolean on = level.equals(look);
                boolean hover = col.contains((float) mouseX, (float) mouseY);
                float lit = on ? (level.equals(previousLook) ? 1 : p) : level.equals(previousLook) ? 1 - p : 0;
                column(out, graphics, theme, level, col, lit, hover, eased);
            }
        } finally {
            UiFonts.setGameFont(gameFont);
            UiFonts.setPixelShadow(pixelShadow);
        }
        centred(out, Looks.line(look), s.x() + s.width() / 2, bottom + 5, TextStyle.BODY,
                theme.color(ThemeTokens.TEXT_SECONDARY));
    }

    /** One look's column: its name, then the scene in that look's theme and font. */
    private void column(Painter out, GuiGraphicsExtractor graphics, Theme sheet, String level, Rect col, float lit,
                        boolean hover, float eased) {
        Theme theme = Appearance.theme(switch (level) {
            case "lite" -> "lite";
            case "classic" -> "vanilla";
            default -> "modern";
        }, settings.get(Appearance.ACCENT), 92, false);
        boolean classic = "classic".equals(level);
        boolean pixel = !"overhaul".equals(level);
        float radius = sheet.number(ThemeTokens.RADIUS, 0);
        // The stage: a dark well in the sheet's own look, the accent ring around the picked one.
        Surfaces.fill(out, sheet, Surfaces.Kind.SUNKEN, col.x(), col.y(), col.width(), col.height(), radius,
                sheet.color(ThemeTokens.SURFACE_SUNKEN));
        // Each column draws text exactly as its look does: font, shadow and bold.
        UiFonts.setGameFont(pixel);
        UiFonts.setPixelShadow(Surfaces.pixel(theme));
        String name = Looks.name(level);
        TextStyle label = TextStyle.MEDIUM;
        float nw = measure.width(name, label);
        int nameColor = Colors.mix(sheet.color(hover ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED),
                sheet.color(ThemeTokens.ACCENT_TEXT), lit);
        out.text(name, col.x() + (col.width() - nw) / 2, col.y() + 6, label, nameColor,
                pixel ? TextShadow.SHADOW : TextShadow.NONE);

        float x = col.x() + (col.width() - 6 * 18 - 8) / 2;
        float y = col.y() + 22;
        miniChest(out, theme, classic, x, y, eased);
        miniCard(out, theme, classic, x, y + 50, pixel);
        miniTooltip(out, theme, classic, col.right() - 5, y + 72, pixel);

        if (lit < 1) {
            // The looks not picked sit back behind a veil of the stage colour.
            int veil = sheet.color(ThemeTokens.SURFACE_SUNKEN) & 0x00FFFFFF;
            float alpha = (hover ? 0.4f : 0.62f) * (1 - lit);
            out.fillRect(col.x(), col.y() + 18, col.width(), col.height() - 18, 0,
                    Math.round(255 * alpha) << 24 | veil);
        }
        if (lit > 0) {
            int ring = Colors.withAlpha(sheet.color(ThemeTokens.ACCENT), Math.round(255 * lit));
            out.strokeRect(col.x(), col.y(), col.width(), col.height(), 1, radius, ring);
            out.fillRect(col.x() + col.width() / 2 - 10, col.y() + 17, 20, 1, 0, ring);
        }
    }

    /** Two rows of a menu, six slots each, one slot hovered: our panel, or the game's grey one in Classic. */
    private void miniChest(Painter out, Theme theme, boolean classic, float x, float y, float eased) {
        float w = 6 * 18 + 8;
        float h = 2 * 18 + 8;
        if (classic) {
            vanillaPanel(out, x, y, w, h);
        } else {
            ContainerLook.panel(out, theme, x, y, w, h, true);
        }
        for (int row = 0; row < 2; row++) {
            for (int c = 0; c < 6; c++) {
                int index = row * 9 + c + 2;
                float sx = x + 4 + c * 18;
                float sy = y + 4 + row * 18;
                String[] item = item(index);
                boolean hovered = index == MINI_HOVERED;
                if (classic) {
                    vanillaSlot(out, sx, sy);
                    if (hovered) {
                        out.fillRect(sx + 1, sy + 1, 16, 16, 0, 0x80FFFFFF);
                    }
                } else {
                    ContainerLook.well(out, theme, item == null ? ContainerLook.Well.EMPTY : ContainerLook.Well.FILLED,
                            sx, sy);
                    if (hovered) {
                        ContainerLook.hoverWell(out, theme, sx, sy);
                    }
                    if (item != null && !item[2].isEmpty() && theme.defines(Id.of(item[2]))) {
                        ContainerLook.rarityFloor(out, theme, sx, sy, theme.color(Id.of(item[2])) | 0xFF000000);
                    }
                }
                if (item != null && eased >= AlphaPainter.ITEM_THRESHOLD) {
                    out.item(item[1], sx + 1, sy + 1, 16);
                }
            }
        }
    }

    /** The game's container grey with its white and dark bevel and black outline, drawn. */
    private static void vanillaPanel(Painter out, float x, float y, float w, float h) {
        out.fillRect(x, y, w, h, 0, 0xFFC6C6C6);
        out.fillRect(x, y, w - 1, 1, 0, 0xFFFFFFFF);
        out.fillRect(x, y, 1, h - 1, 0, 0xFFFFFFFF);
        out.fillRect(x + 1, y + h - 1, w - 1, 1, 0, 0xFF555555);
        out.fillRect(x + w - 1, y + 1, 1, h - 1, 0, 0xFF555555);
        out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, 0xFF000000);
    }

    /** The game's slot: mid grey, dark top and left, white bottom and right. */
    private static void vanillaSlot(Painter out, float x, float y) {
        out.fillRect(x, y, 18, 18, 0, 0xFF8B8B8B);
        out.fillRect(x, y, 17, 1, 0, 0xFF373737);
        out.fillRect(x, y, 1, 17, 0, 0xFF373737);
        out.fillRect(x + 1, y + 17, 17, 1, 0, 0xFFFFFFFF);
        out.fillRect(x + 17, y + 1, 1, 17, 0, 0xFFFFFFFF);
    }

    /** A one-line HUD card, "Contest  Now", as the look draws HUD cards. */
    private void miniCard(Painter out, Theme theme, boolean classic, float x, float y, boolean pixel) {
        TextStyle body = TextStyle.BODY;
        String label = "Contest";
        String value = "Now";
        float pad = theme.number(ThemeTokens.HUD_PADDING, 6);
        float h = measure.lineHeight(body) + 2 * theme.number(ThemeTokens.HUD_PADDING_V, 4);
        float w = Math.round(measure.width(label, body) + 12 + measure.width(value, body) + 2 * pad);
        float r = theme.number(ThemeTokens.RADIUS_HUD, 0);
        Surfaces.fill(out, theme, Surfaces.Kind.HUD, x, y, w, h, r, theme.color(ThemeTokens.HUD_BACKGROUND));
        Surfaces.hudEdge(out, theme, x, y, w, h, r, theme.color(ThemeTokens.HUD_BORDER));
        TextShadow shadow = pixel ? TextShadow.SHADOW : TextShadow.NONE;
        float ty = y + Math.round((h - measure.lineHeight(body)) / 2);
        out.text(label, x + pad, ty, body, theme.color(classic ? ThemeTokens.TEXT : ThemeTokens.HUD_LABEL), shadow);
        out.text(value, x + w - pad - measure.width(value, body), ty, body, theme.color(ThemeTokens.SUCCESS), shadow);
    }

    /**
     * The hovered item's tooltip as the look draws it, its right edge at {@code right}: Overhaul's
     * lit box with the rarity edge and price tray, Lite's pixel box with the same parts, or the
     * game's own box with our price as a plain line (Classic).
     */
    private void miniTooltip(Painter out, Theme theme, boolean classic, float right, float y, boolean pixel) {
        TextStyle body = TextStyle.BODY;
        TextShadow shadow = pixel ? TextShadow.SHADOW : TextShadow.NONE;
        String name = "Hyperion";
        String[][] stats = {{"Damage ", "+260"}, {"Strength ", "+150"}};
        String priceLabel = "Lowest BIN";
        String price = "780M";
        float line = measure.lineHeight(body) + 1;
        float pad = 4;
        float w = Math.round(Math.max(measure.width(priceLabel, body) + 10 + measure.width(price, body),
                measure.width("Strength +150", body)) + 2 * pad);
        // Right-aligned in the column: the box ends where the column's inner edge is.
        float x = Math.round(right - w);
        int gold = classic ? 0xFFFFAA00 : theme.color(ThemeTokens.RARITY_LEGENDARY);
        int grey = classic ? 0xFFAAAAAA : theme.color(ThemeTokens.TEXT_SECONDARY);
        int red = classic ? 0xFFFF5555 : theme.color(ThemeTokens.DANGER);
        if (classic) {
            float h = pad * 2 + line * 4 + 2;
            out.fillRect(x, y, w, h, 0, 0xF0100010);
            out.fillRect(x - 1, y + 1, 1, h - 2, 0, 0xF0100010);
            out.fillRect(x + w, y + 1, 1, h - 2, 0, 0xF0100010);
            out.fillGradient(x + 1, y + 1, 1, h - 2, 0, 0x505000FF, 0x503C00BF, 0.5f, 0x5028007F);
            out.fillGradient(x + w - 2, y + 1, 1, h - 2, 0, 0x505000FF, 0x503C00BF, 0.5f, 0x5028007F);
            out.fillRect(x + 1, y + 1, w - 2, 1, 0, 0x505000FF);
            out.fillRect(x + 1, y + h - 2, w - 2, 1, 0, 0x5028007F);
            float ty = y + pad;
            out.text(name, x + pad, ty, body, gold, TextShadow.SHADOW);
            ty += line + 2;
            for (String[] stat : stats) {
                out.text(stat[0], x + pad, ty, body, grey, TextShadow.SHADOW);
                out.text(stat[1], x + pad + measure.width(stat[0], body), ty, body, red, TextShadow.SHADOW);
                ty += line;
            }
            out.text(priceLabel + ": " + price, x + pad, ty, body, 0xFFFFAA00, TextShadow.SHADOW);
            return;
        }
        float trayH = line + 4;
        float h = pad * 2 + line * 3 + 2 + trayH;
        float r = theme.number(ThemeTokens.RADIUS, 0);
        int background = theme.color(ThemeTokens.TOOLTIP_BACKGROUND) | 0xFF000000;
        Surfaces.floating(out, theme, Surfaces.Kind.TOOLTIP, x, y, w, h, r, background);
        // The rarity edge along the top: 2 px, inset by the corner.
        out.fillRect(x + (pixel ? 0 : r), y, w - (pixel ? 0 : 2 * r), pixel ? 1 : 2, 0, gold);
        float ty = y + pad + 1;
        out.text(name, x + pad, ty, TextStyle.MEDIUM, gold, shadow);
        ty += line + 2;
        for (String[] stat : stats) {
            out.text(stat[0], x + pad, ty, body, grey, shadow);
            out.text(stat[1], x + pad + measure.width(stat[0], body), ty, body, red, shadow);
            ty += line;
        }
        float trayY = y + h - trayH;
        out.fillRect(x + 1, trayY, w - 2, 1, 0, theme.color(ThemeTokens.DIVIDER));
        float py = trayY + Math.round((trayH - measure.lineHeight(body)) / 2);
        out.text(priceLabel, x + pad, py, body, theme.color(ThemeTokens.TEXT_MUTED), shadow);
        out.text(price, x + w - pad - measure.width(price, body), py, body, theme.color(ThemeTokens.TEXT), shadow);
    }

    private static String[] item(int index) {
        for (String[] entry : CHEST_ITEMS) {
            if (Integer.parseInt(entry[0]) == index) {
                return entry;
            }
        }
        return null;
    }

    private void presetStep(Painter out, Theme theme, Rect s) {
        float x = s.x() + PAD;
        float y = s.y() + PAD;
        // No title: the three tiles say what they are (round 6).
        String[] names = {"Minimal", "Balanced", "Everything"};
        String[] lines = {"Alerts only", "A few cards", "All of it"};
        float gap = 8;
        float w = (s.width() - 2 * PAD - 2 * gap) / 3;
        float room = s.bottom() - 34 - y;
        float h = Math.min(room, 80);
        y += Math.max(0, (room - h) / 2 - 6);
        for (int i = 0; i < 3; i++) {
            float tx = x + i * (w + gap);
            boolean chosen = i == 1;
            Surfaces.fill(out, theme, chosen ? Surfaces.Kind.SELECTED : Surfaces.Kind.SUNKEN, tx, y, w, h,
                    theme.number(ThemeTokens.RADIUS, 0),
                    theme.color(chosen ? ThemeTokens.SURFACE_SELECTED : ThemeTokens.SURFACE_SUNKEN));
            if (chosen) {
                out.strokeRect(tx, y, w, h, 1, theme.number(ThemeTokens.RADIUS, 0), theme.color(ThemeTokens.ACCENT));
            }
            // The symbol: one, two or three bars, how much the screen holds.
            float bx = tx + w / 2 - 13;
            y += 4;
            for (int b = 0; b < 3; b++) {
                int color = b <= i ? theme.color(chosen ? ThemeTokens.ACCENT : ThemeTokens.TEXT_MUTED)
                        : theme.color(ThemeTokens.BAR_TRACK);
                float bh = 8 + b * 6;
                out.fillRect(bx + b * 10, y + 34 - bh, 6, bh, theme.number(ThemeTokens.RADIUS_SMALL, 0) > 0 ? 1 : 0,
                        color);
            }
            y -= 4;
            centred(out, names[i], tx + w / 2, y + 46, TextStyle.MEDIUM,
                    theme.color(chosen ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
            centred(out, chosen ? lines[i] : "Soon", tx + w / 2, y + 60, TextStyle.CAPTION,
                    theme.color(chosen ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_DISABLED));
        }
    }

    private void done(Painter out, Theme theme, Rect s) {
        float x = s.x() + PAD;
        float y = s.y() + PAD;
        caption(out, theme, Looks.name(look) + " is on. Later:", x, y + 2);
        y += 18;
        String[][] rows = {{"/sbu settings", "Every option, searchable"}, {"/sbu hud", "Move and resize cards"},
                {"/sbu tour", "This tour again"}};
        float keys = 0;
        for (String[] row : rows) {
            keys = Math.max(keys, measure.width(row[0], TextStyle.CHIP) + 12);
        }
        for (String[] row : rows) {
            float kw = measure.width(row[0], TextStyle.CHIP) + 12;
            Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, kw, 14, theme.number(ThemeTokens.RADIUS_SMALL, 0),
                    theme.color(ThemeTokens.SURFACE_RAISED));
            out.text(row[0], x + 6, y + 3, TextStyle.CHIP, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            out.text(row[1], x + keys + 10, y + 3, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            y += 22;
        }
    }

    /** Step dots in the middle, Back on the left, the primary button on the right. */
    private void footer(MinecraftPainter out, Theme theme, Rect s) {
        float y = s.bottom() - 26;
        float cx = s.x() + s.width() / 2;
        for (int i = 0; i < STEPS; i++) {
            boolean on = i == step;
            float w = on ? 12 : 4;
            float dx = cx - (3 * 8 + 12) / 2f + i * 8 + (i > step ? 8 : 0);
            out.fillRect(dx, y + 8, w, 4, theme.number(ThemeTokens.RADIUS_SMALL, 0) > 0 ? 2 : 0,
                    theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.BAR_TRACK));
        }
        if (step > 0) {
            Rect back = new Rect(s.x() + PAD - 4, y, 44, 20);
            boolean hover = back.contains((float) mouseX, (float) mouseY);
            out.text("Back", back.x() + 4, y + 6, TextStyle.MEDIUM,
                    theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            hits.add(new Hit(back, () -> go(step - 1), "Back"));
        } else {
            Rect skip = new Rect(s.x() + PAD - 4, y, 44, 20);
            boolean hover = skip.contains((float) mouseX, (float) mouseY);
            out.text("Skip", skip.x() + 4, y + 6, TextStyle.MEDIUM,
                    theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            hits.add(new Hit(skip, this::onClose, "Skip"));
        }
        String label = step == STEPS - 1 ? "Play" : step == 0 ? "Start" : "Next";
        float w = Math.max(64, measure.width(label, TextStyle.MEDIUM) + 28);
        Rect next = new Rect(s.right() - PAD - w, y, w, 20);
        boolean hover = next.contains((float) mouseX, (float) mouseY);
        float radius = theme.number(ThemeTokens.RADIUS, 0);
        Surfaces.signatureFill(out, theme, next.x(), next.y(), next.width(), next.height(), radius);
        if (hover) {
            out.fillRect(next.x(), next.y(), next.width(), next.height(), radius, 0x1FFFFFFF);
        }
        float lw = measure.width(label, TextStyle.MEDIUM);
        out.text(label, next.x() + (w - lw) / 2, y + 6, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_ON_ACCENT),
                TextShadow.NONE);
        hits.add(new Hit(next, step == STEPS - 1 ? this::onClose : () -> go(step + 1), label));
    }

    private void arrow(Painter out, Theme theme, Rect r, boolean left) {
        boolean hover = r.contains((float) mouseX, (float) mouseY);
        int color = theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED);
        float cx = r.x() + r.width() / 2;
        float cy = r.y() + r.height() / 2;
        for (int i = 0; i < 4; i++) {
            float x = left ? cx + 1 - i : cx - 2 + i;
            out.fillRect(x, cy - 3 + i, 1, 7 - 2 * i, 0, color);
        }
    }

    private void dot(Painter out, Theme theme, float cx, float cy, String text, boolean on) {
        out.fillRect(cx - 6, cy - 6, 12, 12, theme.number(ThemeTokens.RADIUS_SMALL, 0) > 0 ? 6 : 0,
                theme.color(on ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_RAISED));
        float w = measure.width(text, TextStyle.CHIP);
        out.text(text, cx - w / 2, cy - 4, TextStyle.CHIP,
                theme.color(on ? ThemeTokens.TEXT_ON_ACCENT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
    }

    private void caption(Painter out, Theme theme, String text, float x, float y) {
        out.text(text, x, y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
    }

    private void centred(Painter out, String text, float cx, float y, TextStyle style, int argb) {
        out.text(text, cx - measure.width(text, style) / 2, y, style, argb, TextShadow.NONE);
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (MouseButtons.toolkit(event) != io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent.LEFT) {
            return false;
        }
        for (Hit hit : List.copyOf(hits)) {
            if (hit.rect().contains((float) event.x(), (float) event.y())) {
                hit.action().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        switch (key) {
            case ESCAPE -> onClose();
            case ENTER, SPACE -> {
                if (step == STEPS - 1) {
                    onClose();
                } else {
                    go(step + 1);
                }
            }
            case BACKSPACE -> go(step - 1);
            case LEFT -> {
                if (step == LOOK_STEP) {
                    shift(-1);
                } else {
                    go(step - 1);
                }
            }
            case RIGHT, TAB -> {
                if (step == LOOK_STEP) {
                    shift(1);
                } else {
                    go(step + 1);
                }
            }
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        String hint = switch (step) {
            case 0 -> "Welcome. Press Enter to start.";
            case LOOK_STEP -> "Look: " + Looks.name(look) + ". " + Looks.line(look) + " Left and right arrows switch.";
            case PRESET_STEP -> "How much to show: Balanced.";
            default -> "You're set. Press Enter to play.";
        };
        output.add(NarratedElementType.HINT, Component.literal(hint));
    }

    /** Whether the tour should open by itself now: never seen, in a world, nothing else open. */
    public static boolean due(Minecraft client, Settings settings) {
        return !settings.get(Looks.WELCOME_SEEN) && client.level != null && client.player != null
                && client.gui.screen() == null;
    }
}
