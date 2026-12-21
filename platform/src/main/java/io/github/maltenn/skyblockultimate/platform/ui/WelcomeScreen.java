package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.CardSample;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TourStage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The first-launch setup (docs/style-builder.md). First the three looks side by side, with two ways
 * on: use the look as it is, or Customize. Customizing walks through the look one part at a time
 * ({@link StyleCatalog}): the options stand on the right, and the rest of the screen is a SkyBlock
 * moment ({@link TourStage}) that wears whatever the player points at. Pointing tries an option on, a
 * click keeps it, holding Compare shows the look the player started from.
 *
 * <p>Opens once, the first time the player is in a world ({@link Looks#WELCOME_SEEN}), and again
 * from the settings screen's Tour button or {@code /sbu tour}. Escape closes it at any step with
 * every kept choice in place. Nothing here is sent to the server.
 */
public final class WelcomeScreen extends net.minecraft.client.gui.screens.Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int LOOK_STEP = 0;
    private static final float SHEET_W = 424;
    private static final float SHEET_H = 248;
    private static final float PAD = 14;
    /** The two buttons under the looks. */
    private static final float CHOICES_H = 38;
    private static final float PANEL_PAD = 10;
    /** The room a look's scene needs under its name. */
    private static final float SCENE_W = 124;
    private static final float SCENE_H = 128;
    private static final double FLIP_MS = 2400;
    private static final String CUSTOMIZE = "Customize";
    private static final String COMPARE = "Compare";
    private static final Easing EASE = Easing.cubicBezier(.2f, .8f, .2f, 1);
    private static final Element.Box CONTEST = (Element.Box) Ui.card(Ui.row("Contest", "Now", Tone.SUCCESS));
    /** The sample chest: slot index (row * 9 + column) to a vanilla item and its rarity token. */
    private static final String[][] CHEST_ITEMS = {
            {"7", "diamond_sword", "rarity_legendary"}, {"2", "enchanted_book", "rarity_epic"},
            {"3", "golden_carrot", "rarity_rare"}, {"5", "ender_pearl", "rarity_uncommon"},
            {"11", "emerald", "rarity_rare"}, {"12", "bone", ""},
            {"14", "sugar_cane", ""}, {"16", "blaze_rod", "rarity_epic"}};
    /** The hovered slot of the side-by-side scenes (the sword moved into their six columns). */
    private static final int MINI_HOVERED = 7;

    private final HudHost host;
    private final SettingsStore settings;
    private final net.minecraft.client.gui.screens.Screen parent;
    private final Map<String, Setting<?>> known = Looks.tourKnown();
    private final List<StyleCatalog.Part> parts = Looks.catalog().parts();
    private final TourStage stage;
    private final TourPanel panel;
    private final MinecraftTextMeasurer measure = new MinecraftTextMeasurer();
    private final AlphaPainter fade = new AlphaPainter();
    private final AlphaPainter sheetFade = new AlphaPainter();
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Feel> feels = new HashMap<>();
    private final Rect[] columns = new Rect[Looks.LEVELS.size()];
    /** What the screen shows over the player's own settings now, never stored. */
    private Map<String, JsonElement> shown = Map.of();
    private int step;
    private String look;
    private String previousLook;
    /** The player's settings are their own mix, and no look was picked over them yet. */
    private boolean mine;
    /** The keyboard is on Customize and not on the button beside it. */
    private boolean onCustomize;
    private boolean keyboard;
    private boolean comparing;
    /** The panel keeps the look it opened in, so trying a font or theme on never moves the controls. */
    private Theme panelTheme;
    private boolean panelGameFont;
    private double stepAt = Double.NaN;
    private double lookAt = Double.NEGATIVE_INFINITY;
    private double openedAt = Double.NaN;
    private double panelAt = Double.NaN;
    private int direction = 1;
    private Mover arrow;
    private double mouseX = -1;
    private double mouseY = -1;
    private int drawFailures;

    /** A clickable area of this frame. */
    private record Hit(Rect rect, Runnable action, String name) {
    }

    public WelcomeScreen(HudHost host, net.minecraft.client.gui.screens.Screen parent) {
        super(Component.literal("Choose your look"));
        this.host = host;
        this.parent = parent;
        this.settings = host.kernel().settings();
        this.look = Looks.current(settings);
        this.previousLook = look;
        this.mine = !Looks.untouched(settings);
        this.stage = new TourStage(host);
        this.panel = new TourPanel(settings, known, stage, this::sound);
        settings.set(Looks.WELCOME_SEEN, true);
    }

    // ---- for the game test ----------------------------------------------------------------------

    /** The current page: 0 the looks, then one per part, then the last page. */
    public int step() {
        return step;
    }

    /** How many pages there are. */
    public int steps() {
        return parts.size() + 2;
    }

    /** The part a page is about, "look" for the first page and "done" for the last. */
    public String part() {
        return step == LOOK_STEP ? "look" : step > parts.size() ? "done" : parts.get(step - 1).id();
    }

    /** The look shown. */
    public String look() {
        return look;
    }

    /** Where a look's column was drawn last frame, or {@link Rect#EMPTY}. */
    public Rect tabRect(int index) {
        Rect tab = columns[index];
        return tab == null ? Rect.EMPTY : tab;
    }

    /** Where a button was drawn last frame, by its label; {@link Rect#EMPTY} without it. */
    public Rect hitRect(String name) {
        return hits.stream().filter(h -> h.name().equals(name)).map(Hit::rect).findFirst().orElse(Rect.EMPTY);
    }

    /** Where an option of the open part was drawn last frame. */
    public Rect optionRect(String control, String option) {
        return panel.spot(control, option);
    }

    // ---- moving through it ----------------------------------------------------------------------

    /** Goes to a page; leaving the looks for a part starts customizing from the look shown. */
    public void go(int to) {
        int target = Math.clamp(to, 0, steps() - 1);
        if (target == step) {
            return;
        }
        if (step == LOOK_STEP) {
            settle();
        }
        comparing = false;
        present(Map.of());
        direction = target > step ? 1 : -1;
        step = target;
        stepAt = host.clock().now();
        host.setStaged(step != LOOK_STEP);
        if (step == LOOK_STEP) {
            look = Looks.current(settings);
            previousLook = look;
            mine = !Looks.untouched(settings);
            panelAt = Double.NaN;
        } else if (step <= parts.size()) {
            panel.show(parts.get(step - 1));
        }
        click(1.0f);
    }

    /** Stores the look shown (unless the player keeps their own mix) and starts the panel in it. */
    private void settle() {
        present(Map.of());
        if (!mine) {
            Looks.choose(settings, look);
        }
        ChatStyle.adoptSliders();
        panelTheme = Themes.blocky(host.runtime().theme());
        panelGameFont = "game".equals(settings.get(Appearance.FONT));
        panelAt = host.clock().now();
    }

    private void use() {
        go(steps() - 1);
    }

    private void customize() {
        go(LOOK_STEP + 1);
    }

    /** Shows a look: the world behind the sheet wears it, but nothing is stored before a button is pressed. */
    public void pick(String value) {
        if (!Looks.LEVELS.contains(value) || value.equals(look) && !mine) {
            return;
        }
        previousLook = mine ? "" : look;
        look = value;
        mine = false;
        lookAt = host.clock().now();
        present(Looks.values(look));
        click(1.15f);
    }

    private void shift(int by) {
        int i = Looks.LEVELS.indexOf(look);
        pick(Looks.LEVELS.get(mine ? i : Math.floorMod(i + by, Looks.LEVELS.size())));
    }

    /** Shows these values over the player's own, in place of what was shown before. */
    private void present(Map<String, JsonElement> values) {
        if (values.equals(shown)) {
            return;
        }
        Appearance.batch(() -> {
            StyleCatalog.hide(shown.keySet(), settings, known);
            StyleCatalog.show(values, settings, known);
        });
        shown = values;
    }

    /** What this part had in the look the player started from. */
    private Map<String, JsonElement> partStart() {
        Map<String, JsonElement> values = new LinkedHashMap<>(Looks.start(look));
        values.keySet().retainAll(parts.get(step - 1).settings());
        return values;
    }

    private void reset() {
        Map<String, JsonElement> values = partStart();
        present(Map.of());
        Appearance.batch(() -> StyleCatalog.keep(values, settings, known));
        click(0.9f);
    }

    /** Our own sound, or the game's click where the look keeps the game's. */
    private void sound(UiSound sound) {
        if (MenuSounds.menus()) {
            MenuSounds.screen(sound);
        } else if (sound != UiSound.SLIDE) {
            click(1);
        }
    }

    private void click(float pitch) {
        if (MenuSounds.menus()) {
            MenuSounds.click();
        } else if (minecraft != null) {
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

    @Override
    public void removed() {
        present(Map.of());
        host.setStaged(false);
        super.removed();
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (minecraft == null || minecraft.level == null) {
            super.extractBackground(graphics);
            return;
        }
        if (step == LOOK_STEP) {
            // A light veil only: the HUD, chat and hotbar stay readable behind the sheet, since they
            // are what changes when the player flips looks.
            graphics.fill(0, 0, width, height, host.runtime().theme().color(ThemeTokens.EDITOR_SCRIM));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        hits.clear();
        try {
            if (step == LOOK_STEP) {
                looks(graphics);
            } else {
                Rect right = panelRect();
                stage.draw(graphics, new Rect(0, 0, right.x() - 2, height), part(),
                        step <= parts.size() && panel.view() == 1);
                boolean game = !UiFonts.smooth();
                boolean pixel = UiFonts.pixelShadow();
                panel.setFonts(() -> {
                    UiFonts.setGameFont(game);
                    UiFonts.setPixelShadow(pixel);
                });
                UiFonts.setGameFont(panelGameFont);
                UiFonts.setPixelShadow(Surfaces.pixel(panelTheme));
                try {
                    if ("sounds".equals(part())) {
                        keys(graphics, right.x() - 2);
                    }
                    side(graphics, right);
                } finally {
                    UiFonts.setGameFont(game);
                    UiFonts.setPixelShadow(pixel);
                }
            }
        } catch (RuntimeException | LinkageError e) {
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the setup", e);
            }
        } finally {
            host.painter().end();
        }
    }

    /** 0 to 1 over {@code ms} since {@code since}; 1 at once with reduced motion. */
    private float progress(double since, double ms) {
        if (Double.isNaN(since) || host.clock().reducedMotion()) {
            return 1;
        }
        return (float) Math.clamp((host.clock().now() - since) / ms, 0, 1);
    }

    /** A surface's colour with nothing showing through it. */
    private static int solid(Theme theme) {
        int flat = theme.color(ThemeTokens.SURFACE);
        return flat >>> 24 < 0xF0 ? 0xF0000000 | flat & 0xFFFFFF : flat;
    }

    // ---- the looks ------------------------------------------------------------------------------

    private Rect sheetRect() {
        float w = Math.min(SHEET_W, width - 16f);
        float h = Math.min(SHEET_H, height - 12f);
        return new Rect(Math.round((width - w) / 2), Math.round((height - h) / 2), w, h);
    }

    /**
     * The looks side by side (round 6, Marc: "tweak"; fewer words, no title): one column per look,
     * each the same small scene (a menu with a hovered slot, a HUD card and the item's tooltip)
     * drawn in that look's own theme and font. The picked column is lit and outlined, the others
     * sit back; a click on a column (or the arrow keys) picks it, and the world behind the sheet
     * changes with it. Under them the two ways on.
     */
    private void looks(GuiGraphicsExtractor graphics) {
        // Blocky in every look, Vanilla included (round 8).
        Theme theme = Themes.blocky(host.runtime().theme());
        MinecraftPainter base = host.painter().begin(graphics);
        Rect s = sheetRect();
        if (Double.isNaN(openedAt)) {
            openedAt = host.clock().now();
        }
        // The sheet slides into place as it opens; everything on it can be clicked at once.
        float there = EASE.apply(progress(openedAt, Motion.OPEN_MS));
        base.pushTransform(Motion.slide(there, Motion.SLIDE_PANEL, Surfaces.pixel(theme)), 0, 1);
        Painter out = there < 1 ? sheetFade.wrap(base, there) : base;
        Surfaces.sheet(out, theme, s.x(), s.y(), s.width(), s.height(), 0, solid(theme), true);
        out.grain(s.x(), s.y(), s.width(), s.height(), 0, theme.number(ThemeTokens.GRAIN_SURFACE, 0) / 1000f);

        float gap = 8;
        float top = s.y() + PAD;
        float row = s.bottom() - PAD - CHOICES_H;
        float bottom = row - 20;
        float w = (s.width() - 2 * PAD - 2 * gap) / 3;
        boolean gameFont = !UiFonts.smooth();
        boolean pixelShadow = UiFonts.pixelShadow();
        float p = EASE.apply(progress(lookAt, 180));
        try {
            for (int i = 0; i < Looks.LEVELS.size(); i++) {
                String level = Looks.LEVELS.get(i);
                Rect col = new Rect(Math.round(s.x() + PAD + i * (w + gap)), top, Math.round(w), bottom - top);
                columns[i] = col;
                hits.add(new Hit(col, () -> pick(level), Looks.name(level)));
                boolean on = !mine && level.equals(look);
                boolean hover = over(col);
                float lit = on ? p : level.equals(previousLook) && !mine ? 1 - p : 0;
                out.pushClip(col.x() - 1, col.y() - 1, col.width() + 2, col.height() + 2);
                column(out, graphics, theme, level, col, lit, hover, there);
                out.popClip();
            }
        } finally {
            UiFonts.setGameFont(gameFont);
            UiFonts.setPixelShadow(pixelShadow);
        }
        centred(out, mine ? "You have your own mix. Pick a look to start over from it." : Looks.line(look),
                s.x() + s.width() / 2, bottom + 6, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY));

        float use = Math.round((s.width() - 2 * PAD - gap) * 0.36f);
        String label = mine ? "Keep mine" : "Use " + Looks.name(look);
        button(out, theme, label, "use", new Rect(s.x() + PAD, row, use, CHOICES_H), true, this::use);
        customizeCard(out, base, graphics, theme, new Rect(s.x() + PAD + use + gap, row, s.width() - 2 * PAD - use - gap,
                CHOICES_H));
        if (keyboard) {
            Rect ring = hitRect(onCustomize ? CUSTOMIZE : label);
            out.strokeRect(ring.x() - 3, ring.y() - 3, ring.width() + 6, ring.height() + 6, 1, 0,
                    theme.color(ThemeTokens.FOCUS_RING));
        }
        base.popTransform();
    }

    /**
     * The way into the tour: a wide key that shows, in one small window, the same card in one design
     * after another, which is what waits behind it.
     */
    private void customizeCard(Painter out, MinecraftPainter base, GuiGraphicsExtractor graphics, Theme theme, Rect r) {
        Feel feel = feels.computeIfAbsent("customize", k -> new Feel(host.clock()));
        boolean hover = over(r);
        feel.update(hover);
        int face = Colors.mix(theme.color(ThemeTokens.SURFACE_RAISED), theme.color(ThemeTokens.SURFACE_HOVER), feel.light());
        float top = Surfaces.control(out, theme, Surfaces.Kind.RAISED, r.x(), r.y(), r.width(), r.height(),
                Surfaces.BUTTON_DEPTH, feel.offset(Surfaces.pixel(theme)), face);
        float window = Math.min(84, r.width() * 0.36f);
        Rect well = new Rect(r.x() + 5, top + 5, window, r.height() - 12);
        out.fillRect(well.x(), well.y(), well.width(), well.height(), 0, theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        Surfaces.bevel(out, theme, well.x(), well.y(), well.width(), well.height(), true);
        CardLook[] looks = {CardLook.BADGE, CardLook.RING, CardLook.TILES, CardLook.NUMBER, CardLook.LINE};
        boolean still = host.clock().reducedMotion();
        double turn = still ? 0 : host.clock().now() / FLIP_MS;
        int now = (int) (turn % looks.length);
        float along = still ? 1 : EASE.apply((float) Math.clamp((turn - Math.floor(turn)) * FLIP_MS / 260, 0, 1));
        out.pushClip(well.x() + 1, well.y() + 1, well.width() - 2, well.height() - 2);
        for (int i = along < 1 ? 0 : 1; i < 2; i++) {
            CardLook one = looks[(now + looks.length - 1 + i) % looks.length];
            float y = well.y() + (i == 1 ? (1 - along) * well.height() : -along * well.height());
            stage.picture(graphics, base, "card", Map.of(Appearance.CARD_LOOK.id().value(), new JsonPrimitive(id(one))),
                    new Rect(well.x(), Math.round(y), well.width(), well.height()));
        }
        out.popClip();
        float tx = well.right() + 9;
        out.text(CUSTOMIZE, tx, top + 7, TextStyle.CARD_TITLE, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        out.text(mine ? "Change anything you like" : "Start from " + Looks.name(look), tx, top + 20,
                TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        if (arrow == null) {
            arrow = new Mover(host.clock(), 0);
        }
        arrow.to(hover || keyboard && onCustomize ? 2 : 0, Motion.HOVER_MS, 0);
        float ax = r.right() - 15 + Motion.px(arrow.value(), Surfaces.pixel(theme));
        float ay = Math.round(top + (r.height() - 2) / 2) - 4;
        int tint = theme.color(hover ? ThemeTokens.TEXT : ThemeTokens.ACCENT_TEXT);
        for (int i = 0; i < 4; i++) {
            out.fillRect(ax + i, ay + i, 2, 1, 0, tint);
            out.fillRect(ax + i, ay + 7 - i, 2, 1, 0, tint);
        }
        hits.add(new Hit(r, () -> {
            feel.press();
            customize();
        }, CUSTOMIZE));
    }

    private static String id(CardLook look) {
        return look.name().toLowerCase(java.util.Locale.ROOT);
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

        // On a large GUI scale the scene shrinks into its column instead of being cut.
        float small = Math.min(1, Math.min(col.width() / SCENE_W, (col.height() - 20) / SCENE_H));
        float wide = col.width() / small;
        float x = Math.round((wide - 6 * 18 - 8) / 2);
        out.pushTransform(col.x(), col.y() + 22, small);
        miniChest(out, theme, classic, x, 0, eased);
        miniCard(out, theme, x, 50, pixel);
        miniTooltip(out, theme, classic, wide - 5, 72, pixel);
        out.popTransform();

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
            TourStage.gamePanel(out, x, y, w, h);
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
                    TourStage.gameSlot(out, sx, sy);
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

    /** The Farming card as the look draws HUD cards: a badge in all three. */
    private void miniCard(Painter out, Theme theme, float x, float y, boolean pixel) {
        DrawList list = new DrawList();
        CardSample.record(CONTEST, Id.of("everyday.event_timers"), CardLook.BADGE, theme, measure, list);
        out.pushTransform(x, y, 1);
        list.replay(out);
        out.popTransform();
    }

    /**
     * The hovered item's tooltip as the look draws it, its right edge at {@code right}: Overhaul's
     * lit box with the price tray, Lite's pixel box with the same parts, or the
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

    // ---- the tour -------------------------------------------------------------------------------

    /** The sounds as keys to press, two across; one whose switch is off is dimmed and silent. */
    private void keys(GuiGraphicsExtractor graphics, float room) {
        MinecraftPainter out = host.painter().begin(graphics);
        MenuSounds.Sample[] all = MenuSounds.Sample.values();
        float wide = Math.min(110, (room - 30) / 2);
        float x = Math.round(room / 2 - wide - 3);
        float y = Math.round(height / 2f - all.length / 4f * 32 + 3);
        centred(out, "Press to hear them", room / 2, y - 20, TextStyle.BODY, panelTheme.color(ThemeTokens.TEXT_SECONDARY));
        for (int i = 0; i < all.length; i++) {
            MenuSounds.Sample one = all[i];
            Rect r = new Rect(x + i % 2 * (wide + 6), y + i / 2 * 32, wide, 26);
            Painter pen = one.on() ? out : fade.wrap(out, 0.4f);
            button(pen, panelTheme, one.label, "sound " + one, r, false, one::play);
        }
    }

    private Rect panelRect() {
        float w = Math.clamp(Math.round(width * 0.36f), 150, 210);
        return new Rect(width - w - 6, 6, w, height - 12);
    }

    /** The panel at the right: the part, its controls, and the way on. */
    private void side(GuiGraphicsExtractor graphics, Rect r) {
        Theme theme = panelTheme;
        MinecraftPainter base = host.painter().begin(graphics);
        float there = EASE.apply(progress(panelAt, Motion.OPEN_MS));
        base.pushTransform(-Motion.slide(there, Motion.SLIDE_PANEL, Surfaces.pixel(theme)), 0, 1);
        Painter out = there < 1 ? sheetFade.wrap(base, there) : base;
        Surfaces.sheet(out, theme, r.x(), r.y(), r.width(), r.height(), 0, solid(theme), true);
        out.grain(r.x(), r.y(), r.width(), r.height(), 0, theme.number(ThemeTokens.GRAIN_SURFACE, 0) / 1000f);
        float x = r.x() + PANEL_PAD;
        float w = r.width() - 2 * PANEL_PAD;
        boolean last = step > parts.size();
        String name = last ? "All set" : parts.get(step - 1).name();
        String under = progress(out, theme, x, r.y() + 25, w);
        String pointed = comparing ? "Before" : under;
        out.text(pointed == null ? name : pointed, x, r.y() + 8, TextStyle.TITLE,
                theme.color(pointed == null ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
        float turned = EASE.apply(progress(stepAt, Motion.PAGE_MS));
        Painter content = fade.wrap(out, turned);
        content.pushTransform(Motion.px((1 - turned) * 12 * direction, Surfaces.pixel(theme)), 0, 1);
        float foot = r.bottom() - PANEL_PAD - 20;
        Map<String, JsonElement> tried = Map.of();
        if (last) {
            done(content, theme, x, r.y() + 40, w);
        } else {
            Rect controls = new Rect(x, r.y() + 36, w, foot - 22 - (r.y() + 36));
            // While the start is held up for comparison the controls keep showing the player's own.
            tried = panel.draw(content, base, graphics, theme, controls, comparing ? -1 : (float) mouseX, (float) mouseY);
        }
        content.popTransform();
        if (!last) {
            tools(out, theme, x, foot - 18, w);
        }
        button(out, theme, "Back", "back", new Rect(x, foot, 42, 20), false, () -> go(step - 1));
        if (last) {
            button(out, theme, "Play", "next", new Rect(x + 46, foot, w - 46, 20), true, this::onClose);
        } else {
            float finish = Math.round(measure.width("Finish", TextStyle.MEDIUM)) + 14;
            button(out, theme, "Finish", "finish", new Rect(x + 46, foot, finish, 20), false, () -> go(steps() - 1));
            button(out, theme, "Next", "next", new Rect(x + 50 + finish, foot, w - 50 - finish, 20), true, () -> go(step + 1));
        }
        base.popTransform();
        if (!last) {
            present(comparing ? partStart() : tried);
        }
    }

    /** One square per part, done ones filled; each goes to its part. Returns the one under the pointer. */
    private String progress(Painter out, Theme theme, float x, float y, float w) {
        int count = parts.size();
        float each = (w + 2) / count;
        String pointed = null;
        for (int i = 0; i < count; i++) {
            float left = Math.round(x + i * each);
            float wide = Math.round(x + (i + 1) * each) - 2 - left;
            boolean here = step == i + 1;
            Rect hit = new Rect(left - 1, y - 3, wide + 2, 10);
            boolean hover = over(hit);
            out.fillRect(left, y, wide, 4, 0, theme.color(here ? ThemeTokens.ACCENT : hover ? ThemeTokens.TEXT_MUTED
                    : ThemeTokens.BAR_TRACK) | 0xFF000000);
            if (i + 1 < step && !hover) {
                out.fillRect(left, y, wide, 4, 0, Colors.withAlpha(theme.color(ThemeTokens.ACCENT), 0x66));
            }
            Surfaces.bevel(out, theme, left, y, wide, 4, !here);
            int target = i + 1;
            hits.add(new Hit(hit, () -> go(target), "part " + parts.get(i).id()));
            if (hover && !here) {
                pointed = parts.get(i).name();
            }
        }
        return pointed;
    }

    /** Compare (held) and Reset, two quiet keys over the footer. */
    private void tools(Painter out, Theme theme, float x, float y, float w) {
        float half = (w - 4) / 2;
        boolean changed = partStart().entrySet().stream().anyMatch(e ->
                !StyleCatalog.chosen(new StyleCatalog.Option("", Map.of(e.getKey(), e.getValue())), settings, known));
        quiet(out, theme, comparing ? "Let go" : "Hold to compare", COMPARE, new Rect(x, y, Math.round(half + 14), 13),
                changed, () -> comparing = true);
        quiet(out, theme, "Reset", "Reset", new Rect(x + Math.round(half + 14) + 4, y, w - Math.round(half + 14) - 4, 13),
                changed, this::reset);
    }

    private void quiet(Painter out, Theme theme, String label, String name, Rect r, boolean live, Runnable action) {
        boolean hover = live && over(r);
        out.fillRect(r.x(), r.y(), r.width(), r.height(), 0,
                theme.color(hover ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
        out.text(label, Math.round(r.x() + (r.width() - measure.width(label, TextStyle.CAPTION)) / 2), r.y() + 3,
                TextStyle.CAPTION, theme.color(!live ? ThemeTokens.TEXT_DISABLED : hover ? ThemeTokens.TEXT
                        : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        if (live) {
            hits.add(new Hit(r, action, name));
        }
    }

    private void done(Painter out, Theme theme, float x, float y, float w) {
        out.text("This is your SkyBlock now.", x, y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY),
                TextShadow.NONE);
        y += 18;
        button(out, theme, "Move the HUD cards", "hud", new Rect(x, y, w, 20), false, () -> {
            if (minecraft != null) {
                minecraft.gui.setScreen(new HudEditorScreen(host));
            }
        });
        y += 32;
        String[][] rows = {{"/sbu tour", "This setup again"}, {"/sbu hud", "Move and resize cards"},
                {"/sbu settings", "Every option"}};
        for (String[] row : rows) {
            out.text(row[0], x, y, TextStyle.CHIP, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
            out.text(row[1], x, y + 11, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            y += 27;
        }
    }

    private boolean over(Rect r) {
        return r.contains((float) mouseX, (float) mouseY);
    }

    /** A key; {@code place} keeps its feel when the label changes ("Next" into "Play"). */
    private void button(Painter out, Theme theme, String label, String place, Rect r, boolean primary, Runnable action) {
        Feel feel = feels.computeIfAbsent(place, k -> new Feel(host.clock()));
        boolean hover = over(r);
        feel.update(hover);
        int rest = theme.color(primary ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_RAISED);
        int lit = theme.color(primary ? ThemeTokens.ACCENT_HOVER : ThemeTokens.SURFACE_HOVER);
        int glow = theme.color(ThemeTokens.GLOW);
        if (primary && feel.light() > 0 && glow >>> 24 != 0) {
            out.shadow(r.x(), r.y(), r.width(), r.height(), 0, 4, 0, Colors.scaleAlpha(glow, feel.light()));
        }
        float top = Surfaces.control(out, theme, primary ? Surfaces.Kind.ACCENT : Surfaces.Kind.RAISED, r.x(), r.y(),
                r.width(), r.height(), Surfaces.BUTTON_DEPTH, feel.offset(Surfaces.pixel(theme)),
                Colors.mix(rest, lit, feel.light()));
        out.text(label, Math.round(r.x() + (r.width() - measure.width(label, TextStyle.MEDIUM)) / 2),
                top + Math.round((r.height() - 10) / 2), TextStyle.MEDIUM,
                theme.color(primary ? ThemeTokens.TEXT_ON_ACCENT : hover ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                TextShadow.NONE);
        hits.add(new Hit(r, () -> {
            feel.press();
            action.run();
        }, label));
    }

    private void centred(Painter out, String text, float cx, float y, TextStyle style, int argb) {
        out.text(text, Math.round(cx - measure.width(text, style) / 2), y, style, argb, TextShadow.NONE);
    }

    // ---- input ----------------------------------------------------------------------------------

    private boolean onPart() {
        return step > LOOK_STEP && step <= parts.size();
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
        keyboard = false;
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
        return onPart() && panel.click((float) event.x(), (float) event.y());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        mouseX = event.x();
        mouseY = event.y();
        if (onPart() && panel.dragging()) {
            panel.drag((float) event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        feels.values().forEach(Feel::release);
        panel.release();
        comparing = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return onPart() && panel.wheel(vertical) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        if (key == Key.ESCAPE) {
            onClose();
            return true;
        }
        if (step == LOOK_STEP) {
            switch (key) {
                case ENTER, SPACE -> {
                    if (onCustomize) {
                        customize();
                    } else {
                        use();
                    }
                }
                case LEFT -> shift(-1);
                case RIGHT -> shift(1);
                case UP, DOWN, TAB -> {
                    onCustomize ^= keyboard;
                    keyboard = true;
                }
                default -> {
                    return super.keyPressed(event);
                }
            }
            return true;
        }
        switch (key) {
            case ENTER, SPACE -> {
                if (onPart()) {
                    go(step + 1);
                } else {
                    onClose();
                }
            }
            case BACKSPACE, PAGE_UP -> go(step - 1);
            case TAB, PAGE_DOWN -> go(step + 1);
            case UP, DOWN, LEFT, RIGHT, C -> {
                if (!onPart()) {
                    return super.keyPressed(event);
                }
                switch (key) {
                    case UP -> panel.move(-1);
                    case DOWN -> panel.move(1);
                    case LEFT -> panel.flip(-1);
                    case RIGHT -> panel.flip(1);
                    default -> comparing = true;
                }
            }
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (HudEditorScreen.key(event) == Key.C) {
            comparing = false;
        }
        return super.keyReleased(event);
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        String hint = step == LOOK_STEP
                ? (mine ? "Your own mix. " : "Look: " + Looks.name(look) + ". " + Looks.line(look))
                        + " Left and right arrows switch looks. Tab moves between Use and Customize. Enter picks."
                : onPart() ? parts.get(step - 1).name() + ", part " + step + " of " + parts.size() + ". " + panel.spoken()
                        + ". Up and down choose a setting, left and right change it, Enter goes on."
                : "You're set. Press Enter to play.";
        output.add(NarratedElementType.HINT, Component.literal(hint));
    }

    /** Whether the setup should open by itself now: never seen, in a world, nothing else open. */
    public static boolean due(Minecraft client, Settings settings) {
        return !settings.get(Looks.WELCOME_SEEN) && client.level != null && client.player != null
                && client.gui.screen() == null;
    }
}
