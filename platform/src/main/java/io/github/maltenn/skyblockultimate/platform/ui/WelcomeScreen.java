package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
    private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int STEPS = 4;
    private static final int LOOK_STEP = 1;
    private static final int PRESET_STEP = 2;
    private static final float SHEET_W = 372;
    private static final float SHEET_H = 228;
    private static final float PAD = 14;
    private static final Easing EASE = Easing.cubicBezier(.2f, .8f, .2f, 1);
    /** The HUD cards the look preview prefers, first one installed wins. */
    private static final List<String> CARDS = List.of("everyday.event_timers", "everyday.skill_tracker",
            "everyday.coin_tracker");
    /** The sample chest: slot index (row * 9 + column) to a vanilla item and its rarity token. */
    private static final String[][] CHEST_ITEMS = {
            {"8", "diamond_sword", "rarity_legendary"}, {"2", "enchanted_book", "rarity_epic"},
            {"3", "golden_carrot", "rarity_rare"}, {"5", "ender_pearl", "rarity_uncommon"},
            {"10", "wheat", ""}, {"11", "emerald", "rarity_rare"}, {"12", "bone", ""},
            {"14", "sugar_cane", ""}, {"16", "blaze_rod", "rarity_epic"}, {"20", "nether_star", "rarity_mythic"},
            {"22", "cookie", "rarity_uncommon"}};
    private static final int HOVERED_SLOT = 8;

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
        if (step == LOOK_STEP) {
            sampleTooltip(graphics);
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
        // The block below is 120 tall; centred between the top edge and the footer.
        float y = s.y() + Math.max(14, (s.height() - 34 - 120) / 2);
        mark(out, theme, cx, y + 14);
        y += 40;
        centred(out, "Skyblock Ultimate", cx, y, TextStyle.TITLE_LARGE, theme.color(ThemeTokens.TEXT));
        y += 18;
        centred(out, "Every SkyBlock tool, in the look you like.", cx, y, TextStyle.BODY,
                theme.color(ThemeTokens.TEXT_SECONDARY));
        y += 30;
        String[] names = {"Look", "Amount", "Play"};
        float chipW = 74;
        float gap = 8;
        float x = cx - (3 * chipW + 2 * gap) / 2;
        for (int i = 0; i < names.length; i++) {
            float cxx = x + i * (chipW + gap);
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, cxx, y, chipW, 22, theme.number(ThemeTokens.RADIUS, 0),
                    theme.color(ThemeTokens.SURFACE_SUNKEN));
            dot(out, theme, cxx + 13, y + 11, String.valueOf(i + 1), i == 0);
            out.text(names[i], cxx + 24, y + 7, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY),
                    TextShadow.NONE);
        }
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

    private void lookStep(Painter out, GuiGraphicsExtractor graphics, Theme theme, Rect s, float eased) {
        float x = s.x() + PAD;
        float y = s.y() + PAD;
        out.text("Pick your look", x, y + 2, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        // The look tabs, right-aligned on the title row, with the pill sliding between them.
        float tabW = 62;
        float tabsW = tabW * Looks.LEVELS.size();
        float tx = s.right() - PAD - tabsW - 18;
        float ty = y - 1;
        Rect left = new Rect(tx - 16, ty, 14, 18);
        Rect right = new Rect(tx + tabsW + 2, ty, 14, 18);
        arrow(out, theme, left, true);
        arrow(out, theme, right, false);
        hits.add(new Hit(left, () -> shift(-1), "Previous look"));
        hits.add(new Hit(right, () -> shift(1), "Next look"));
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, tx, ty, tabsW, 18, theme.number(ThemeTokens.RADIUS, 0),
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        float p = EASE.apply(progress(lookAt, 180));
        float from = tx + Looks.LEVELS.indexOf(previousLook) * tabW;
        float to = tx + Looks.LEVELS.indexOf(look) * tabW;
        float pill = from + (to - from) * p;
        Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, pill + 2, ty + 2, tabW - 4, 14,
                theme.number(ThemeTokens.RADIUS_SMALL, 0), theme.color(ThemeTokens.SURFACE_SELECTED));
        out.fillRect(pill + 10, ty + 15, tabW - 20, 1, 0, theme.color(ThemeTokens.ACCENT));
        for (int i = 0; i < Looks.LEVELS.size(); i++) {
            String level = Looks.LEVELS.get(i);
            Rect tab = new Rect(tx + i * tabW, ty, tabW, 18);
            tabs[i] = tab;
            boolean on = level.equals(look);
            boolean hover = tab.contains((float) mouseX, (float) mouseY);
            String name = Looks.name(level);
            float w = measure.width(name, TextStyle.MEDIUM);
            out.text(name, tab.x() + (tabW - w) / 2, ty + 5, TextStyle.MEDIUM,
                    theme.color(on ? ThemeTokens.TEXT : hover ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            hits.add(new Hit(tab, () -> pick(level), name));
        }
        y += 24;
        out.text(Looks.line(look), x, y, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        y += 16;

        // The preview: a HUD card on the left, a chest menu with a hovered slot on the right (its
        // tooltip is drawn after the screen, by the game's own tooltip path).
        float previewH = s.bottom() - 34 - y;
        Rect well = new Rect(x, y, s.width() - 2 * PAD, previewH);
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, well.x(), well.y(), well.width(), well.height(),
                theme.number(ThemeTokens.RADIUS, 0), theme.color(ThemeTokens.SURFACE_SUNKEN));
        float chestX = well.x() + 8;
        float chestY = well.y() + 8;
        chest(out, graphics, theme, chestX, chestY, eased);
        float cardY = chestY + 78 + 8;
        caption(out, theme, "HUD", chestX, cardY);
        card(out, theme, chestX, cardY + 11, 176, well.bottom() - cardY - 15);
    }

    /** The first installed preferred card, drawn by the HUD runtime with its preview values. */
    private void card(Painter out, Theme theme, float x, float y, float maxW, float maxH) {
        var runtime = host.runtime();
        for (String name : CARDS) {
            Id id = Id.of(name);
            if (!runtime.widgets().contains(id)) {
                continue;
            }
            Size size = runtime.previewSize(id);
            if (size.width() <= 0 || size.height() <= 0) {
                continue;
            }
            float scale = Math.min(1, Math.min(maxW / size.width(), maxH / size.height()));
            DrawList list = new DrawList();
            runtime.paintPreview(id, list);
            out.pushTransform(x, y, scale);
            list.replay(out);
            out.popTransform();
            return;
        }
        // No card installed (an add-on build): a plain sample so the column is never empty.
        Surfaces.fill(out, theme, Surfaces.Kind.SURFACE, x, y, maxW, 34, theme.number(ThemeTokens.RADIUS_HUD, 0),
                theme.color(ThemeTokens.HUD_BACKGROUND));
        out.text("Spring 14th", x + 6, y + 6, TextStyle.CARD_TITLE, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        out.text("Jacob's Contest  4m", x + 6, y + 20, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY),
                TextShadow.NONE);
    }

    /**
     * A three-row chest as the look draws it: our panel and wells (Overhaul lit, Lite flat), or
     * the game's own texture (Classic).
     */
    private void chest(Painter out, GuiGraphicsExtractor graphics, Theme theme, float x, float y, float eased) {
        boolean ours = !"classic".equals(look);
        int left = Math.round(x);
        int top = Math.round(y);
        if (ours) {
            ContainerLook.panel(out, theme, left, top, 176, 78, true);
            out.text("Backpack", left + 8, top + 5, UiFonts.smooth() ? TextStyle.TITLE : TextStyle.MEDIUM,
                    theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        } else {
            graphics.blit(GuiPipeline.TEXTURED, CHEST, left, top, 0, 0, 176, 71, 256, 256);
            graphics.blit(GuiPipeline.TEXTURED, CHEST, left, top + 71, 0, 215, 176, 7, 256, 256);
            graphics.text(font, "Backpack", left + 8, top + 6, 0xFF404040, false);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int index = row * 9 + col;
                int sx = left + 7 + col * 18;
                int sy = top + 17 + row * 18;
                String[] item = item(index);
                if (ours) {
                    ContainerLook.well(out, theme, item == null ? ContainerLook.Well.EMPTY : ContainerLook.Well.FILLED,
                            sx, sy);
                    if (index == HOVERED_SLOT) {
                        ContainerLook.hoverWell(out, theme, sx, sy);
                    }
                    if (item != null && !item[2].isEmpty() && theme.defines(Id.of(item[2]))) {
                        ContainerLook.rarityFloor(out, theme, sx, sy, theme.color(Id.of(item[2])) | 0xFF000000);
                    }
                } else if (index == HOVERED_SLOT) {
                    out.fillRect(sx + 1, sy + 1, 16, 16, 0, 0x80FFFFFF);
                }
                if (item != null && eased >= AlphaPainter.ITEM_THRESHOLD) {
                    out.item(item[1], sx + 1, sy + 1, 16);
                }
            }
        }
    }

    private static String[] item(int index) {
        for (String[] entry : CHEST_ITEMS) {
            if (Integer.parseInt(entry[0]) == index) {
                return entry;
            }
        }
        return null;
    }

    /**
     * The hovered slot's tooltip through the game's own tooltip path, so it is exactly what the
     * look draws in a menu (ours, Lite's, or the vanilla box with our tray lines).
     */
    private void sampleTooltip(GuiGraphicsExtractor graphics) {
        if (progress(stepAt, 220) < AlphaPainter.ITEM_THRESHOLD) {
            return;
        }
        Rect s = sheetRect();
        int slotX = Math.round(s.x() + PAD + 8 + 7 + (HOVERED_SLOT % 9) * 18);
        int slotY = Math.round(s.y() + PAD + 40 + 8 + 17);
        List<Component> lines = List.of(
                Component.literal("Aspect of the Dragons").withStyle(ChatFormatting.GOLD),
                Component.literal("Damage: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+225").withStyle(ChatFormatting.RED)),
                Component.literal("Strength: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+100").withStyle(ChatFormatting.RED)),
                Component.empty(),
                Component.literal("Ability: Dragon Rage ").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal("RIGHT CLICK").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)),
                Component.literal("LEGENDARY SWORD").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal("Lowest BIN: 1,249,000").withStyle(style -> style.withColor(ChatFormatting.GOLD)
                        .withInsertion(TooltipStyle.TRAY)));
        // Beside the pointer: the tooltip's corner lands 8 right of and 12 above these coordinates.
        graphics.setComponentTooltipForNextFrame(font, lines, slotX + 18 + 4 - 8, slotY + 12);
    }

    private void presetStep(Painter out, Theme theme, Rect s) {
        float x = s.x() + PAD;
        float y = s.y() + PAD;
        out.text("How much to show", x, y + 2, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        y += 24;
        out.text("Balanced keeps the screen calm. More presets are on the way.", x, y, TextStyle.BODY,
                theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        y += 20;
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
        out.text("You're set", x, y + 2, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        y += 24;
        out.text(Looks.name(look) + " is on. Change anything later:", x, y, TextStyle.BODY,
                theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        y += 22;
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
