package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import java.util.function.Consumer;
import java.lang.ref.WeakReference;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Minecraft's own screens in our look (design-language.md sections 6.2, 8 and 9.3): every vanilla
 * button, slider, checkbox, text field, list, tab and scroll bar, and the menu backdrop, painted
 * with the theme's tokens and the round 2 surfaces instead of the game's sprites. Positions, order
 * and logic stay vanilla, so other mods' entries keep working.
 *
 * <p>The optional mixins in {@code platform.mixin.skin} call in here. Every entry point answers
 * whether it drew; when it did not (the switch is off, the screen is one we do not know, or our
 * drawing failed), the mixin lets the game draw its own look. A hook that throws is switched off
 * for the session and listed in {@code /sbu status}, so a broken hook leaves the vanilla look and
 * never a broken screen.
 *
 * <p>Only screens in the game's own {@code net.minecraft.client.gui.screens} package are restyled,
 * and not containers, chat or advancements (another area, section 9.4). Sodium's video settings,
 * Mod Menu's list and any other mod's screen keep their own look (section 9.3, "Untouched").
 */
public final class VanillaSkin {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    /** Every hook, for {@code /sbu status}: whether it has drawn this session and whether it failed. */
    public enum Hook {
        BUTTON, LABEL, TEXT, LIST_TEXT, SLIDER, CHECKBOX, EDIT_BOX, LIST, SELECTION, SCROLLBAR, SEPARATOR, BACKDROP, TAB,
        TITLE_SCREEN, PAUSE_SCREEN, TOAST
    }

    /** What a button means on our title and pause layouts (section 6.2 button kinds). */
    public enum Role {
        /** The one filled button of a screen. */
        PRIMARY,
        /** The title screen's primary button: also carries the hero halo (7.1). */
        HERO,
        /** {@link #HERO} at twice the height, with a larger word ("Bottom row" on the title screen). */
        HERO_LARGE,
        /** A large word with no face at all ("Only words" on the title screen). */
        WORD,
        /** The word that is lit while the pointer is on none. */
        WORD_FIRST,
        /** A text button with no fill until hovered ("More"). */
        QUIET;

        boolean filled() {
            return this == PRIMARY || hero();
        }

        boolean hero() {
            return this == HERO || this == HERO_LARGE;
        }

        boolean word() {
            return this == WORD || this == WORD_FIRST;
        }
    }

    /** The words of the title screen; 18 is the game font at twice its size, so its pixels stay sharp. */
    static final TextStyle WORDS = new TextStyle(TextStyle.Weight.MEDIUM, 18);
    /** How far a word steps to the right under the pointer. */
    static final int WORD_STEP = 14;

    private static final Map<Hook, Boolean> FIRED = new EnumMap<>(Hook.class);
    private static final Map<Hook, Boolean> FAILED = new EnumMap<>(Hook.class);
    private static final Map<AbstractWidget, Role> ROLES = new WeakHashMap<>();
    /** Buttons that show a drawn picture instead of their words (the pause menu's icon row). */
    private static final Map<AbstractWidget, MenuIcon> ICONS = new WeakHashMap<>();
    /** Left-aligned labels (the pause column, section 9.2). */
    private static final Map<AbstractWidget, Boolean> LEFT = new WeakHashMap<>();
    /** Shorter English labels on our title and pause layouts ("Options" for "Options..."), section 9.1 and 9.2. */
    private static final Map<AbstractWidget, String> SHORT = new WeakHashMap<>();
    /** How each button answers the pointer: it rises under it, sinks when pressed, springs back. */
    private static final Map<AbstractWidget, Press> FEEL = new WeakHashMap<>();
    /** The screen last drawn on and when it opened (UI time), for its controls arriving in order. */
    private static WeakReference<Screen> opened = new WeakReference<>(null);
    private static double openedAt;
    /** Whether the left button is held, followed through the screens' own mouse events. */
    private static boolean mouseDown;

    private static final class Press {
        final Feel feel = new Feel(host.clock());
        boolean mouse;
    }

    private static final MinecraftPainter PAINTER = new MinecraftPainter();
    /** Between a title and a button the game put right behind it, in GUI pixels. */
    private static final int TITLE_GAP = 4;
    private static final AlphaPainter FADED = new AlphaPainter();
    private static final AlphaPainter LIT = new AlphaPainter();
    private static final MinecraftTextMeasurer MEASURER = new MinecraftTextMeasurer();

    private static HudHost host;
    private static Settings settings;
    /** The button whose background was just drawn, so its label hook (called next) knows the graphics. */
    private static AbstractWidget labelOwner;
    private static GuiGraphicsExtractor labelGraphics;

    private VanillaSkin() {
    }

    /** Called once at start-up; until then nothing is restyled. */
    public static void install(HudHost hud, Settings values) {
        host = hud;
        settings = values;
        PAINTER.setAmbient(hud.ambient());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            mouseDown = false;
            if (knows(screen)) {
                ScreenMouseEvents.beforeMouseClick(screen).register((s, event) -> mouseDown = true);
                ScreenMouseEvents.beforeMouseRelease(screen).register((s, event) -> mouseDown = false);
            }
        });
    }

    static Settings settings() {
        return settings;
    }

    static HudHost host() {
        return host;
    }

    /** Whether the restyle is on for the screen that is open. */
    public static boolean enabled() {
        return enabled(currentScreen());
    }

    /**
     * Whether the restyle is on for this screen: its setting (the pause menu has its own, so Lite
     * gets it), and not the vanilla theme, which keeps the game's screens.
     */
    static boolean enabled(Screen screen) {
        if (host == null || settings == null) {
            return false;
        }
        try {
            return settings.get(VanillaMenus.isPause(screen) ? Appearance.SURFACE_PAUSE : Appearance.VANILLA_MENUS)
                    && !host.runtime().theme().id().value().contains("vanilla");
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Whether {@code screen} is one of the game's own screens we restyle. */
    public static boolean knows(Screen screen) {
        if (screen == null || screen instanceof ChatScreen) {
            return false;
        }
        if (screen instanceof AbstractContainerScreen<?>) {
            return false;
        }
        // The server's resource pack question and the pop-up window live outside the game's screens package.
        String name = screen.getClass().getName();
        return name.startsWith("net.minecraft.client.gui.screens.") || name.startsWith("net.minecraft.client.multiplayer.")
                || screen instanceof PopupScreen;
    }

    /** Whether the hook should draw now: switched on, not failed, on a screen we know. */
    public static boolean active(Hook hook) {
        return !FAILED.containsKey(hook) && enabled() && knows(currentScreen());
    }

    static boolean activeOn(Hook hook, Screen screen) {
        return !FAILED.containsKey(hook) && enabled(screen) && knows(screen);
    }

    static Screen currentScreen() {
        try {
            return Minecraft.getInstance().gui.screen();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** One line for {@code /sbu status}. */
    public static String status() {
        if (host == null) {
            return "not installed";
        }
        StringBuilder out = new StringBuilder(enabled() ? "on" : "off (setting or vanilla theme)");
        for (Hook hook : Hook.values()) {
            out.append(", ").append(hook.name().toLowerCase(java.util.Locale.ROOT)).append(' ')
                    .append(FAILED.containsKey(hook) ? "FAILED (vanilla look)" : FIRED.containsKey(hook) ? "ok" : "unused");
        }
        return out.toString();
    }

    /** Whether the hook has drawn at least once this session, for the game test. */
    public static boolean fired(Hook hook) {
        return FIRED.containsKey(hook);
    }

    public static boolean failed(Hook hook) {
        return FAILED.containsKey(hook);
    }

    static void setRole(AbstractWidget widget, Role role) {
        if (role == null) {
            ROLES.remove(widget);
        } else {
            ROLES.put(widget, role);
        }
    }

    static Role role(AbstractWidget widget) {
        return ROLES.get(widget);
    }

    /** Draws a picture instead of the label; the message still names the button for the narrator and its tooltip. */
    static void setIcon(AbstractWidget widget, MenuIcon icon) {
        ICONS.put(widget, icon);
        widget.setTooltip(net.minecraft.client.gui.components.Tooltip.create(widget.getMessage()));
    }

    static void setLeftAligned(AbstractWidget widget, boolean left) {
        if (left) {
            LEFT.put(widget, true);
        } else {
            LEFT.remove(widget);
        }
    }

    /**
     * Draws {@code text} instead of the widget's own label (the message, narration and logic stay the
     * game's). Only used for English, where the short wording is ours.
     */
    static void setShortLabel(AbstractWidget widget, String text) {
        String language = Minecraft.getInstance().options.languageCode;
        if (text != null && language != null && language.startsWith("en_")) {
            SHORT.put(widget, text);
        }
    }

    /** The label we show in place of the game's own, or null. */
    static String shortLabel(AbstractWidget widget) {
        return SHORT.get(widget);
    }

    /** How wide the label is that {@code widget} shows. */
    static float labelWidth(AbstractWidget widget) {
        return MEASURER.width(SHORT.getOrDefault(widget, widget.getMessage().getString()), TextStyle.BODY);
    }

    static float labelWidth(AbstractWidget widget, TextStyle style) {
        return MEASURER.width(SHORT.getOrDefault(widget, widget.getMessage().getString()), style);
    }

    /** The style of a button's label. */
    static TextStyle labelStyle(Role role) {
        if (role == null) {
            return TextStyle.BODY;
        }
        return switch (role) {
            case PRIMARY, HERO -> TextStyle.MEDIUM;
            // As wide as "Singleplayer" under it (round 18). The game font is sharp at its own size and twice that only.
            case HERO_LARGE -> UiFonts.smooth() ? TextStyle.TITLE_LARGE : TextStyle.MEDIUM.withSize(18);
            case WORD, WORD_FIRST -> WORDS;
            case QUIET -> TextStyle.BODY;
        };
    }

    /** How lit a word is, 0 to 1: the pointer or the keyboard is on it, or it is the first and they are on none. */
    static float wordLight(AbstractWidget b) {
        float own = b.active ? feel(b).light() : 0;
        Screen screen = currentScreen();
        if (ROLES.get(b) != Role.WORD_FIRST || screen == null) {
            return own;
        }
        float others = 0;
        for (var child : screen.children()) {
            if (child != b && child instanceof AbstractWidget widget && ROLES.get(widget) == Role.WORD) {
                others = Math.max(others, feel(widget).light());
            }
        }
        return Math.max(own, 1 - others);
    }

    /** Runs a drawing step; returns whether it drew. A throw switches the hook off for the session. */
    static boolean run(Hook hook, GuiGraphicsExtractor graphics, Drawing drawing) {
        Painter out = begin(graphics);
        try {
            drawing.draw(out, theme());
            FIRED.put(hook, true);
            return true;
        } catch (RuntimeException | LinkageError e) {
            FAILED.put(hook, true);
            LOG.error("Skyblock Ultimate: the vanilla menu restyle ({}) failed and is off; the game's look stays", hook, e);
            return false;
        } finally {
            PAINTER.end();
        }
    }

    /** One drawing step against our painter and the live theme. */
    @FunctionalInterface
    interface Drawing {
        void draw(Painter out, Theme theme);
    }

    private static Painter begin(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        return PAINTER.begin(graphics);
    }

    static Theme theme() {
        return host.runtime().theme();
    }

    static boolean reducedMotion() {
        return host.clock().reducedMotion();
    }

    static float ambientTime() {
        return (float) host.ambient().time();
    }

    // ------------------------------------------------------------------ buttons

    /**
     * A vanilla button's background (section 6.2 button, round 2 surfaces): lit fill, top
     * highlight, the button glass edge and contact shadow (buttons over the world or backdrop),
     * and the hover glow with the accent edge. The label follows in {@link #label}.
     */
    public static boolean button(AbstractWidget button, GuiGraphicsExtractor graphics) {
        if (!active(Hook.BUTTON)) {
            return false;
        }
        boolean drawn = run(Hook.BUTTON, graphics, (out, theme) ->
                arriving(button, out, theme, p -> drawButton(button, p, theme)));
        if (drawn) {
            labelOwner = button;
            labelGraphics = graphics;
        }
        return drawn;
    }

    private static Painter alphaOf(AbstractWidget widget, Painter out) {
        float alpha = widget.getAlpha();
        return alpha >= 1 ? out : FADED.wrap(out, alpha);
    }

    private static final Entrance ENTRANCE = new Entrance();

    /** How much of its time a control has had after its screen opened, 0 to 1: from the top of the screen down. */
    private static float arrived(AbstractWidget widget) {
        Screen screen = currentScreen();
        if (screen == null || reducedMotion()) {
            return 1;
        }
        if (opened.get() != screen) {
            opened = new WeakReference<>(screen);
            openedAt = host.clock().now();
        }
        int place = Math.round(10f * widget.getY() / Math.max(1, screen.height));
        return host.clock().style().part(host.clock().now() - openedAt, place);
    }

    /**
     * Draws a control where it is now: on its way to its place while the screen opens, as the player's
     * style of motion has it, then at rest. Its click area is the game's and is in place from the first frame.
     */
    private static void arriving(AbstractWidget widget, Painter out, Theme theme, Consumer<Painter> drawing) {
        float share = arrived(widget);
        if (share >= 1) {
            drawing.accept(alphaOf(widget, out));
            return;
        }
        ENTRANCE.part(out, host.clock().style(), share, Motion.SLIDE_PART, -1,
                new Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()), Surfaces.pixel(theme));
        try {
            drawing.accept(FADED.wrap(out, widget.getAlpha() * ENTRANCE.solid()));
        } finally {
            ENTRANCE.end(out, theme);
        }
    }

    private static Feel feel(AbstractWidget b) {
        Press press = FEEL.computeIfAbsent(b, k -> new Press());
        boolean mouse = mouseDown;
        if (mouse && !press.mouse && b.active && b.isHovered()) {
            press.feel.press();
        } else if (!mouse) {
            press.feel.release();
        }
        press.mouse = mouse;
        press.feel.update(b.active && (b.isHovered() || keyboardFocus(b)));
        return press.feel;
    }

    /** Where a button's face is now, for its label. */
    private static float faceOffset(AbstractWidget b, Theme theme) {
        Press press = FEEL.get(b);
        return press == null || ROLES.get(b) == Role.QUIET ? 0 : press.feel.offset(Surfaces.pixel(theme));
    }

    private static void drawButton(AbstractWidget b, Painter out, Theme theme) {
        float x = b.getX();
        float y = b.getY();
        float w = b.getWidth();
        float h = b.getHeight();
        float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2);
        Role role = ROLES.get(b);
        boolean enabled = b.active;
        Feel feel = feel(b);
        float hover = enabled ? feel.light() : 0;

        if (role != null && role.word()) {
            float light = wordLight(b);
            float size = Math.round(7 * light);
            if (size > 0) {
                float left = x - 13 + (7 - size) / 2;
                float top = y + (h - size) / 2;
                out.fillRect(left, top, size, size, 0, theme.color(ThemeTokens.ACCENT));
                Surfaces.bevel(out, theme, left, top, size, size, false);
            }
            focusRing(b, out, theme, x, y, w, h, r);
            return;
        }
        if (role == Role.QUIET) {
            if (hover > 0.02f) {
                Surfaces.control(LIT.wrap(out, hover), theme, Surfaces.Kind.HOVER, x, y, w, h, 1, 0,
                        theme.color(ThemeTokens.SURFACE_HOVER));
            }
            focusRing(b, out, theme, x, y, w, h, r);
            return;
        }
        boolean accent = role != null && role.filled();
        if (accent && role.hero() && enabled) {
            heroHalo(out, theme, x, y, w, h, r);
        } else {
            out.shadow(x, y, w, h, r, 3, 1, percent(theme.color(ThemeTokens.SHADOW),
                    theme.number(ThemeTokens.SHADOW_ALPHA_BUTTON, 28)));
        }
        if (hover > 0) {
            int glow = theme.color(ThemeTokens.GLOW);
            out.shadow(x, y, w, h, r, theme.number(ThemeTokens.GLOW_FALLOFF, 3), 0, Colors.scaleAlpha(glow, hover));
        }
        if (!enabled) {
            // Switched off: no face to press, only its flat place.
            out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, r, Colors.scaleAlpha(theme.color(ThemeTokens.PIXEL_OUTLINE), 0.7f));
            out.fillRect(x, y, w, h, r, Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), 0.7f));
            return;
        }
        // Round 8: a blocky face on a dark base. It rises under the pointer, sinks when pressed and
        // springs back; the colours cross over once instead of laying one lit fill over another.
        int rest = theme.color(accent ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_RAISED);
        int lit = theme.color(accent ? ThemeTokens.ACCENT_HOVER : ThemeTokens.SURFACE_HOVER);
        float offset = feel.offset(Surfaces.pixel(theme));
        float top = Surfaces.control(out, theme, accent ? Surfaces.Kind.ACCENT : Surfaces.Kind.RAISED, x, y, w, h,
                Surfaces.BUTTON_DEPTH, offset, Colors.mix(rest, lit, hover));
        if (hover > 0 && !accent) {
            // An accent line along the lit top edge.
            int a = theme.color(ThemeTokens.ACCENT);
            if (Surfaces.pixel(theme)) {
                out.fillRect(x + 1, top, w - 2, 1, 0, Colors.withAlpha(a, Math.round(230 * hover)));
            } else out.fillHorizontalGradient(x + 1, top, w - 2, 1, 0, Colors.withAlpha(a, 0), Colors.withAlpha(a, Math.round(230 * hover)),
                    0.5f, Colors.withAlpha(a, 0));
        }
        focusRing(b, out, theme, x, y, w, h, r);
    }

    /** The keyboard focus ring: 1 px gap, then 1 px ring, radius + 2 (section 6.2). */
    private static void focusRing(AbstractWidget b, Painter out, Theme theme, float x, float y, float w, float h,
            float r) {
        if (!keyboardFocus(b)) {
            return;
        }
        out.strokeRect(x - 2, y - 2, w + 4, h + 4, 1, r > 0 ? r + 2 : 0, theme.color(ThemeTokens.FOCUS_RING));
    }

    private static boolean keyboardFocus(AbstractWidget b) {
        try {
            return b.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * The hero halo under the title screen's primary button (section 7.1): the shadow sprite 5 px
     * past the button, blue on the left and violet on the right, its middle drifting on the shared
     * clock. Approximated by three soft layers, since the sprite takes one tint.
     */
    private static void heroHalo(Painter out, Theme theme, float x, float y, float w, float h, float r) {
        float spread = theme.number(ThemeTokens.HERO_HALO_SPREAD, 5);
        float alpha = theme.number(ThemeTokens.HERO_HALO_ALPHA, 55) / 100f;
        if (spread <= 0 || alpha <= 0) {
            return;
        }
        float drift = out.ambientDrift() * theme.number(ThemeTokens.DRIFT_AMPLITUDE, 10) / 100f;
        float split = w * (0.5f + drift);
        int a = Math.round(255 * alpha);
        // Full strength on the two coloured halves: at 80 % the halo was lost over the panorama.
        out.shadow(x, y, split, h, r, spread, 1, Colors.withAlpha(theme.color(ThemeTokens.ACCENT_START), a));
        out.shadow(x + split, y, w - split, h, r, spread, 1, Colors.withAlpha(theme.color(ThemeTokens.ACCENT_END), a));
        out.shadow(x, y, w, h, r, spread * 0.6f, 1, Colors.withAlpha(theme.color(ThemeTokens.ACCENT), Math.round(a * 0.6f)));
    }

    /**
     * A button's label in Oxanium, centred (left-aligned 6 px in on the pause column), in the state's
     * colour. Returns {@code false} (the game draws its own, scrolling label) when the label does not
     * fit, carries its own colours, or the background was not ours.
     */
    public static boolean label(AbstractWidget button, int margin) {
        if (labelOwner != button || labelGraphics == null) {
            return false;
        }
        GuiGraphicsExtractor graphics = labelGraphics;
        labelOwner = null;
        labelGraphics = null;
        if (!active(Hook.LABEL)) {
            return false;
        }
        Component message = button.getMessage();
        if (button.active && hasOwnColour(message)) {
            return false;
        }
        MenuIcon icon = ICONS.get(button);
        if (icon != null) {
            return run(Hook.LABEL, graphics, (out, theme) -> arriving(button, out, theme, p -> icon.draw(p,
                    button.getX() + (button.getWidth() - icon.width()) / 2f,
                    button.getY() + (button.getHeight() - icon.height()) / 2f + (button.active ? faceOffset(button, theme) - 1 : 0),
                    labelColour(button, null, theme))));
        }
        String text = SHORT.getOrDefault(button, message.getString());
        Role role = ROLES.get(button);
        TextStyle style = labelStyle(role);
        boolean word = role != null && role.word();
        float width = MEASURER.width(text, style);
        boolean chevron = role == Role.QUIET && VanillaMenus.isMore(button);
        float room = button.getWidth() - 2 * margin - (chevron ? 10 : 0);
        if (text.isEmpty() || !word && width > room) {
            return false;
        }
        return run(Hook.LABEL, graphics, (out, theme) -> arriving(button, out, theme, p -> {
            int colour = labelColour(button, role, theme);
            float x = word ? button.getX() + WORD_STEP * wordLight(button) : LEFT.containsKey(button) ? button.getX() + 6
                    : button.getX() + (button.getWidth() - width - (chevron ? 9 : 0)) / 2f;
            // On the face: it ends above the button's base, and moves.
            float face = button.active && role != Role.QUIET && !word ? faceOffset(button, theme) - 1 : 0;
            // Every size stands on one line of its font, so a larger word is centred from that line, not from its top.
            float y = style.size() == TextStyle.BODY.size() ? button.getY() + (button.getHeight() - 9) / 2f + 1
                    : button.getY() + button.getHeight() / 2f + style.size() * 0.37f - MEASURER.baseline(style);
            p.text(text, Math.round(x), Math.round(y) + face, style, colour, TextShadow.NONE);
            if (!UiFonts.smooth() && !UiFonts.gameBold(style)) {
                // Round 9 (Marc: Lite's font "should be a little thicker"): half a pixel more stem.
                p.text(text, Math.round(x) + 0.5f, Math.round(y) + face, style, colour, TextShadow.NONE);
            }
            if (chevron) {
                chevron(p, x + width + 4, y + 3, VanillaMenus.moreExpanded(), colour);
            }
        }));
    }

    /** A drawn 5 × 3 chevron (a V shape, not a glyph), pointing down, or up when {@code up}. */
    static void chevron(Painter out, float x, float y, boolean up, int argb) {
        for (int i = 0; i < 3; i++) {
            float row = up ? 2 - i : i;
            out.fillRect(x + i, y + row, 1, 1, 0, argb);
            if (i < 2) {
                out.fillRect(x + 4 - i, y + row, 1, 1, 0, argb);
            }
        }
    }

    private static int labelColour(AbstractWidget b, Role role, Theme theme) {
        if (!b.active) {
            return theme.color(ThemeTokens.TEXT_DISABLED);
        }
        if (role != null && role.filled()) {
            return theme.color(ThemeTokens.TEXT_ON_ACCENT);
        }
        if (role != null && role.word()) {
            return Colors.mix(theme.color(ThemeTokens.TEXT_SECONDARY), theme.color(ThemeTokens.TEXT), wordLight(b));
        }
        boolean hovered = b.isHovered() || keyboardFocus(b);
        if (role == Role.QUIET) {
            return theme.color(hovered ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED);
        }
        return theme.color(hovered ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
    }

    /** Whether any part of the text sets its own colour (a key conflict, a server's styled name). */
    static boolean hasOwnColour(Component message) {
        boolean[] found = {false};
        message.visitUnbounded((net.minecraft.network.chat.FormattedText.StyledContentConsumer<Boolean>) (style, part) -> {
            if (style.getColor() != null && !part.isEmpty()) {
                found[0] = true;
                return Optional.of(Boolean.TRUE);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return found[0];
    }

    /**
     * A plain text label ({@code StringWidget}) in Oxanium: the screen's title in Title style and
     * {@code accent_text}, left-aligned to the list's rows when the screen has a list (section
     * 9.3); any other label in Body, centred where the game font put it. Labels with their own
     * colours or links, and any that would not fit, stay the game's.
     */
    public static boolean string(AbstractWidget label, GuiGraphicsExtractor graphics) {
        Screen screen = currentScreen();
        if (!activeOn(Hook.TEXT, screen)) {
            return false;
        }
        Component message = label.getMessage();
        if (hasOwnColour(message) || hasLink(message)) {
            return false;
        }
        String text = message.getString();
        // At the top of a page or over a question ("Connection lost"); a question wider than the window stays small.
        // The social screen adds the server's name to its title.
        boolean named = text.equals(screen.getTitle().getString()) || screen instanceof SocialInteractionsScreen
                && text.equals(screen.getNarrationMessage().getString());
        boolean title = named && MEASURER.width(text, TextStyle.TITLE) <= screen.width - 8;
        TextStyle style = title ? TextStyle.TITLE : TextStyle.BODY;
        float width = MEASURER.width(text, style);
        if (text.isEmpty() || (!title && width > label.getWidth() + 4)) {
            return false;
        }
        return run(Hook.TEXT, graphics, (out, theme) -> {
            float x = label.getX() + (label.getWidth() - width) / 2f;
            float y = label.getY() + (label.getHeight() - 9) / 2f + 1;
            int colour = theme.color(ThemeTokens.TEXT);
            if (title) {
                colour = theme.color(ThemeTokens.ACCENT_TEXT);
                y = Math.max(3, y - 2);
                Integer left = VanillaMenus.titleLeft(screen);
                if (left != null) {
                    x = Math.max(4, left); // a list can be wider than a small screen
                } else {
                    x = clearOfNeighbour(screen, label, x, width);
                }
            }
            alphaOf(label, out).text(text, Math.round(x), Math.round(y), style, colour, TextShadow.NONE);
        });
    }

    /**
     * Our title is wider than the game's, so it would run into a button the game put right behind
     * its label (the warning mark on a server's dialog): there it ends a few pixels before it.
     */
    private static float clearOfNeighbour(Screen screen, AbstractWidget label, float x, float width) {
        float out = x;
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget other && other != label && other.isVisible()
                    && other.getX() >= label.getX() + label.getWidth()
                    && other.getY() < label.getY() + label.getHeight() && other.getY() + other.getHeight() > label.getY()
                    && other.getX() - TITLE_GAP < out + width) {
                out = other.getX() - TITLE_GAP - width;
            }
        }
        return out;
    }

    /** The title a screen writes itself (add server, direct connection), in the same Title style. */
    static boolean title(Component message, int centre, int y, GuiGraphicsExtractor graphics) {
        Screen screen = currentScreen();
        String text = message.getString();
        if (!activeOn(Hook.TEXT, screen) || message != screen.getTitle() || text.isEmpty() || hasOwnColour(message)) {
            return false;
        }
        float width = MEASURER.width(text, TextStyle.TITLE);
        if (width > screen.width - 8) {
            return false;
        }
        return run(Hook.TEXT, graphics, (out, theme) -> out.text(text, Math.round(centre - width / 2), Math.max(3, y - 2),
                TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE));
    }

    /**
     * A group header inside an option list ("Display", "Movement"): Oxanium Medium in
     * {@code text_secondary}, centred where the game put it, without the game's bold underline.
     * Headers with their own colours, links or more than one line stay the game's.
     */
    public static boolean listHeader(AbstractWidget header, GuiGraphicsExtractor graphics) {
        if (!active(Hook.LIST_TEXT)) {
            return false;
        }
        Component message = header.getMessage();
        if (hasOwnColour(message) || hasLink(message)) {
            return false;
        }
        String text = message.getString();
        float width = MEASURER.width(text, TextStyle.MEDIUM);
        if (text.isEmpty() || header.getHeight() > 24 || width > Math.max(header.getWidth(), 40) + 8) {
            return false;
        }
        return run(Hook.LIST_TEXT, graphics, (out, theme) -> {
            Painter p = alphaOf(header, out);
            float x = Math.round(header.getX() + (header.getWidth() - width) / 2f);
            float y = Math.round(header.getY() + (header.getHeight() - 9) / 2f + 1);
            p.text(text, x, y, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            if (keyboardFocus(header)) {
                p.strokeRect(x - 4, y - 3, width + 8, 15, 1, Surfaces.round(theme, 3), theme.color(ThemeTokens.FOCUS_RING));
            }
        });
    }

    /** Whether a text is one of the game's group headers: bold and underlined all through. */
    static boolean isHeading(Component message) {
        Style style = message.getStyle();
        return style.isBold() && style.isUnderlined() && !hasOwnColour(message) && !hasLink(message);
    }

    /** A text widget that is such a header (World Options), drawn like the headers in the option lists. */
    public static boolean heading(AbstractWidget widget, GuiGraphicsExtractor graphics) {
        return isHeading(widget.getMessage()) && listHeader(widget, graphics);
    }

    /** The same header written by the screen itself (the two columns of the resource packs). */
    static boolean heading(Component message, int centre, int y, GuiGraphicsExtractor graphics) {
        if (!isHeading(message) || !active(Hook.LIST_TEXT)) {
            return false;
        }
        String text = message.getString();
        float width = MEASURER.width(text, TextStyle.MEDIUM);
        return run(Hook.LIST_TEXT, graphics, (out, theme) -> out.text(text, Math.round(centre - width / 2), y + 1,
                TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE));
    }

    /** The black box and light frame round a message ("Saving world", "Out of memory"): our panel and border. */
    public static int boxColor(int color, boolean frame, boolean focused) {
        if (!active(Hook.TEXT)) {
            return color;
        }
        int ours = theme().color(!frame ? ThemeTokens.SURFACE : focused ? ThemeTokens.FOCUS_RING : ThemeTokens.BORDER);
        return Colors.withAlpha(ours, color >>> 24);
    }

    /** A list row's own label (a key bind's action name) in Oxanium Body, {@code text}. */
    public static boolean listLabel(Component message, int x, int y, GuiGraphicsExtractor graphics) {
        if (!active(Hook.LIST_TEXT) || hasOwnColour(message) || hasLink(message)) {
            return false;
        }
        String text = message.getString();
        if (text.isEmpty()) {
            return false;
        }
        return run(Hook.LIST_TEXT, graphics, (out, theme) ->
                out.text(text, x, y + 1, TextStyle.BODY, theme.color(ThemeTokens.TEXT), TextShadow.NONE));
    }

    private static boolean hasLink(Component message) {
        boolean[] found = {false};
        message.visitUnbounded((net.minecraft.network.chat.FormattedText.StyledContentConsumer<Boolean>) (style, part) -> {
            if (style.getClickEvent() != null) {
                found[0] = true;
                return Optional.of(Boolean.TRUE);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return found[0];
    }

    // ------------------------------------------------------------------ slider, checkbox, text field

    /**
     * A slider (section 6.2): a sunken well, the flat accent filling it to the value, a lit 4 px
     * thumb, and the label in Oxanium over it.
     */
    public static boolean slider(AbstractWidget slider, double value, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SLIDER)) {
            return false;
        }
        return run(Hook.SLIDER, graphics, (base, theme) -> arriving(slider, base, theme, out -> {
            float x = slider.getX();
            float y = slider.getY();
            float w = slider.getWidth();
            float h = slider.getHeight();
            float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2);
            boolean hovered = slider.active && (slider.isHovered() || keyboardFocus(slider));
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, r, theme.color(ThemeTokens.SURFACE_SUNKEN));
            out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, r, theme.color(ThemeTokens.PIXEL_OUTLINE));
            // A 3 px track along the bottom and a square bevelled handle on it (round 8), both under
            // the label, so the handle never cuts through the text.
            float v = (float) Math.max(0, Math.min(1, value));
            float thumbW = 6;
            float trackX = x + 5;
            float trackW = w - 10;
            float trackY = y + h - 6;
            float thumbX = trackX + Motion.px(v * (trackW - thumbW), Surfaces.pixel(theme));
            out.fillRect(trackX, trackY, trackW, 3, 0, theme.color(ThemeTokens.SURFACE_SELECTED));
            if (thumbX > trackX) {
                out.fillRect(trackX, trackY, thumbX - trackX, 3, 0,
                        theme.color(slider.active ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED));
            }
            Surfaces.bevel(out, theme, trackX, trackY, trackW, 3, true);
            int thumb = theme.color(!slider.active ? ThemeTokens.TEXT_DISABLED
                    : hovered ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            out.strokeRect(thumbX - 1, trackY - 3, thumbW + 2, 9, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            out.fillRect(thumbX, trackY - 2, thumbW, 7, 0, thumb);
            Surfaces.bevel(out, theme, thumbX, trackY - 2, thumbW, 7, false);
            if (keyboardFocus(slider)) {
                out.strokeRect(x - 2, y - 2, w + 4, h + 4, 1, r > 0 ? r + 2 : 0, theme.color(ThemeTokens.FOCUS_RING));
            }
            Component message = slider.getMessage();
            String text = message.getString();
            float tw = MEASURER.width(text, TextStyle.BODY);
            int colour = theme.color(!slider.active ? ThemeTokens.TEXT_DISABLED : ThemeTokens.TEXT);
            float ty = y + (h - 9) / 2f - 2.5f; // a pixel clear of the handle
            if (tw <= w - 6) {
                out.text(text, Math.round(x + (w - tw) / 2f), Math.round(ty), TextStyle.BODY, colour, TextShadow.NONE);
            } else {
                // Too long for one line: clip it to the well rather than spill over the neighbours.
                out.pushClip(x + 3, y, w - 6, h);
                out.text(text, x + 3, Math.round(ty), TextStyle.BODY, colour, TextShadow.NONE);
                out.popClip();
            }
        }));
    }

    /** A checkbox's box: a sunken well, or the accent fill with a check when selected. */
    public static boolean checkbox(AbstractWidget box, boolean selected, int x, int y, int size,
            GuiGraphicsExtractor graphics) {
        if (!active(Hook.CHECKBOX)) {
            return false;
        }
        return run(Hook.CHECKBOX, graphics, (base, theme) -> arriving(box, base, theme, out -> {
            float r = Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_SMALL, 2) + 1);
            out.strokeRect(x - 1, y - 1, size + 2, size + 2, 1, r, theme.color(ThemeTokens.PIXEL_OUTLINE));
            boolean hovered = box.active && (box.isHovered() || keyboardFocus(box));
            if (selected) {
                Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, x, y, size, size, r,
                        theme.color(hovered ? ThemeTokens.ACCENT_HOVER : ThemeTokens.ACCENT));
                check(out, x, y, size, theme.color(ThemeTokens.KNOB_ON), Surfaces.pixel(theme));
            } else {
                Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, size, size, r,
                        theme.color(hovered ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_SUNKEN));
            }
            if (keyboardFocus(box)) {
                out.strokeRect(x - 2, y - 2, size + 4, size + 4, 1, r > 0 ? r + 2 : 0, theme.color(ThemeTokens.FOCUS_RING));
            }
        }));
    }

    /** A check mark drawn from short runs, so it needs no glyph. */
    private static void check(Painter out, float x, float y, float size, int argb, boolean pixel) {
        float unit = Math.max(1, Math.round(size / 9f));
        float left = Motion.px(x + size / 2f - 3.5f * unit, pixel);
        float top = Motion.px(y + size / 2f - 0.5f * unit, pixel);
        float run = pixel ? unit + 1 : unit + 0.5f;
        // Short arm down-right, then the long arm up-right.
        for (int i = 0; i < 3; i++) {
            out.fillRect(left + i * unit, top + i * unit, run, unit, 0, argb);
        }
        for (int i = 0; i < 5; i++) {
            out.fillRect(left + (2 + i) * unit, top + (2 - i) * unit, run, unit, 0, argb);
        }
    }

    /** A text field's well: sunken, no border; a 1 px accent line along its bottom while editing. */
    public static boolean editBox(AbstractWidget field, boolean editing, GuiGraphicsExtractor graphics) {
        if (!active(Hook.EDIT_BOX)) {
            return false;
        }
        return run(Hook.EDIT_BOX, graphics, (base, theme) -> arriving(field, base, theme, out -> {
            float x = field.getX();
            float y = field.getY();
            float w = field.getWidth();
            float h = field.getHeight();
            float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2);
            boolean hovered = field.active && field.isHovered() && !editing;
            // A field stays a pressed-in well under the pointer (it is not a button) and brightens.
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, r, theme.color(ThemeTokens.SURFACE_SUNKEN));
            out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, r, theme.color(ThemeTokens.PIXEL_OUTLINE));
            if (hovered) {
                out.fillRect(x + 1, y + 1, w - 2, h - 2, 0, 0x0CFFFFFF);
            }
            if (editing) {
                out.fillRect(x + r, y + h - 1, w - 2 * r, 1, 0, theme.color(ThemeTokens.ACCENT));
            }
        }));
    }

    // ------------------------------------------------------------------ lists, scroll bars, tabs

    /** A list's background: one quiet surface band instead of the dirt-dark texture (section 9.3). */
    public static boolean listBackground(int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
        if (!active(Hook.LIST)) {
            return false;
        }
        return run(Hook.LIST, graphics, (out, theme) -> {
            int surface = theme.color(ThemeTokens.SURFACE);
            if (Surfaces.pixel(theme)) {
                out.fillRect(x, y, w, h, 0, Colors.withAlpha(surface, 0x68));
                return;
            }
            out.fillGradient(x, y, w, h, 0, Colors.withAlpha(surface, 0x55), Colors.withAlpha(surface, 0x70), 0.5f,
                    Colors.withAlpha(surface, 0x55));
        });
    }

    /** A selected list row: {@code surface_selected} with the 2 px drifting signature bar at its left. */
    public static boolean selection(int x, int y, int w, int h, boolean focused, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SELECTION)) {
            return false;
        }
        return run(Hook.SELECTION, graphics, (out, theme) -> {
            float r = theme.number(ThemeTokens.RADIUS, 3);
            Surfaces.fill(out, theme, Surfaces.Kind.SELECTED, x, y, w, h, r, theme.color(ThemeTokens.SURFACE_SELECTED));
            out.fillGradient(x + 1, y + 1, 2, h - 2, 0, theme.color(ThemeTokens.ACCENT_START),
                    Colors.mix(theme.color(ThemeTokens.ACCENT_START), theme.color(ThemeTokens.ACCENT_END), 0.5f),
                    0.5f + out.ambientDrift() * theme.number(ThemeTokens.DRIFT_AMPLITUDE, 10) / 100f,
                    theme.color(ThemeTokens.ACCENT_END));
            if (focused && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                out.strokeRect(x, y, w, h, 1, r, theme.color(ThemeTokens.FOCUS_RING));
            }
        });
    }

    /**
     * A list's scroll bar (section 6.2): a thin thumb only, no track; 2 px at 40 % while the
     * pointer is over the list, 4 px at 70 % over the thumb or while dragging. Hidden otherwise
     * and when everything fits. The game's hit strip is unchanged.
     */
    public static boolean scrollbar(int areaX, int areaY, int areaW, int areaH, int barX, int barW, int thumbY,
            int thumbH, boolean scrollable, boolean overBar, boolean dragging, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SCROLLBAR)) {
            return false;
        }
        return run(Hook.SCROLLBAR, graphics, (out, theme) -> {
            if (!scrollable) {
                return;
            }
            double mx = graphics.mouseX();
            double my = graphics.mouseY();
            boolean overArea = mx >= areaX && mx < Math.max(areaX + areaW, barX + barW) && my >= areaY && my < areaY + areaH;
            boolean strong = overBar || dragging;
            float alpha = strong ? 0.7f : overArea ? 0.4f : 0.18f;
            float width = strong ? 4 : 2;
            float x = barX + barW - width - 1;
            int colour = theme.color(dragging ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED);
            out.fillRect(x, thumbY + 1, width, Math.max(16, thumbH) - 2,
                    Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_SMALL, 2)), Colors.scaleAlpha(colour, alpha));
        });
    }

    /** World Options lays its page out itself: the list's band between the same strips as over and under a list. */
    public static boolean listPage(int y, int w, int h, GuiGraphicsExtractor graphics) {
        Screen screen = currentScreen();
        if (screen == null || !active(Hook.LIST)) {
            return false;
        }
        int band = Colors.withAlpha(theme().color(ThemeTokens.SURFACE), 0xB0);
        return listBackground(0, y, w, h, graphics) && run(Hook.LIST, graphics, (out, theme) -> {
            out.fillRect(0, 0, w, y, 0, band);
            out.fillRect(0, y + h, w, screen.height - y - h, 0, band);
        });
    }

    /** The header and footer separators of a list: one {@code divider} line each. */
    public static boolean separators(int left, int top, int bottom, int width, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SEPARATOR)) {
            return false;
        }
        return run(Hook.SEPARATOR, graphics, (out, theme) -> {
            int divider = theme.color(ThemeTokens.DIVIDER);
            out.fillRect(left, top - 1, width, 1, 0, divider);
            out.fillRect(left, bottom, width, 1, 0, divider);
        });
    }

    /** The line over the buttons of a page with tabs, the same divider as under a list. */
    public static boolean footerSeparator(int y, int width, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SEPARATOR)) {
            return false;
        }
        return run(Hook.SEPARATOR, graphics, (out, theme) -> out.fillRect(0, y, width, 1, 0, theme.color(ThemeTokens.DIVIDER)));
    }

    /** A text area's well (a report's comment), like {@link #editBox}. */
    static boolean textArea(int x, int y, int w, int h, boolean editing, GuiGraphicsExtractor graphics) {
        if (!active(Hook.EDIT_BOX)) {
            return false;
        }
        return run(Hook.EDIT_BOX, graphics, (out, theme) -> {
            float r = theme.number(ThemeTokens.RADIUS, 3);
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, r, theme.color(ThemeTokens.SURFACE_SUNKEN));
            out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, r, theme.color(ThemeTokens.PIXEL_OUTLINE));
            if (editing) {
                out.fillRect(x + r, y + h - 1, w - 2 * r, 1, 0, theme.color(ThemeTokens.ACCENT));
            }
        });
    }

    /** The two small square buttons the game keeps as grey pictures: the difficulty's lock and a dialog's warning. */
    enum Mark { LOCKED, UNLOCKED, WARNING }

    static boolean markButton(Mark mark, int x, int y, int w, int h, boolean enabled, boolean lit, GuiGraphicsExtractor graphics) {
        if (!active(Hook.BUTTON)) {
            return false;
        }
        return run(Hook.BUTTON, graphics, (out, theme) -> {
            float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2f);
            float top = y;
            if (enabled) {
                top = Surfaces.control(out, theme, Surfaces.Kind.RAISED, x, y, w, h, Surfaces.BUTTON_DEPTH, 0,
                        theme.color(lit ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
            } else {
                out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, r, Colors.scaleAlpha(theme.color(ThemeTokens.PIXEL_OUTLINE), 0.7f));
                out.fillRect(x, y, w, h, r, Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), 0.7f));
            }
            int colour = theme.color(!enabled ? ThemeTokens.TEXT_MUTED : mark == Mark.WARNING ? ThemeTokens.WARNING
                    : lit ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            float cx = x + w / 2; // whole pixels
            float cy = top + h / 2 - 1;
            if (mark == Mark.WARNING) {
                out.fillRect(cx - 1, cy - 5, 2, 7, 0, colour);
                out.fillRect(cx - 1, cy + 3, 2, 2, 0, colour);
                return;
            }
            // The body, and the bow over it: closed on both sides, or lifted off on the left.
            float bow = mark == Mark.LOCKED ? cy - 5 : cy - 6;
            out.fillRect(cx - 4, cy - 1, 8, 6, 0, colour);
            out.fillRect(cx - 3, bow, 6, 1, 0, colour);
            out.fillRect(cx + 2, bow, 1, cy - 1 - bow, 0, colour);
            out.fillRect(cx - 3, bow, 1, mark == Mark.LOCKED ? cy - 1 - bow : 3, 0, colour);
        });
    }

    /** The bar while a world loads: our track and accent instead of black and bright green. */
    public static boolean loadingBar(int x, int y, int w, float progress, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SLIDER)) {
            return false;
        }
        return run(Hook.SLIDER, graphics, (out, theme) -> {
            out.strokeRect(x - 1, y - 1, w + 2, 5, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            out.fillRect(x, y, w, 3, 0, theme.color(ThemeTokens.SURFACE_SELECTED));
            out.fillRect(x, y, Motion.px(Math.clamp(progress, 0, 1) * w, Surfaces.pixel(theme)), 3, 0, theme.color(ThemeTokens.ACCENT));
        });
    }

    /** One header separator segment of a tab bar, as a divider line. */
    public static boolean tabSeparator(int x, int y, int w, GuiGraphicsExtractor graphics) {
        if (!active(Hook.TAB)) {
            return false;
        }
        return run(Hook.TAB, graphics, (out, theme) -> {
            // The strip beside the tabs, which the game leaves open to the unblurred world.
            out.fillRect(x, 0, w, y + 1, 0, Colors.withAlpha(theme.color(ThemeTokens.SURFACE), 0xB0));
            out.fillRect(x, y + 1, w, 1, 0, theme.color(ThemeTokens.DIVIDER));
        });
    }

    /**
     * A tab (section 6.2 tab bar, blocky since round 8): a raised block with its label, the chosen
     * one taller and lit with a 2 px drifting signature line along its top.
     */
    public static boolean tab(AbstractWidget tab, boolean selected, GuiGraphicsExtractor graphics) {
        if (!active(Hook.TAB)) {
            return false;
        }
        TextStyle style = selected ? TextStyle.MEDIUM : TextStyle.BODY;
        // Other languages have longer words than a tab has room for; the game's own tab stood out between ours.
        String text = ContainerStyle.fit(MEASURER, tab.getMessage().getString(), style, tab.getWidth() - 6);
        float tw = MEASURER.width(text, style);
        return run(Hook.TAB, graphics, (out, theme) -> {
            float x = tab.getX();
            float w = tab.getWidth();
            float h = tab.getHeight();
            float tx = Math.round(x + (w - tw) / 2f);
            float ty = Math.round(tab.getY() + (h - 9) / 2f);
            boolean hovered = tab.isHovered();
            // Inactive tabs in text_secondary, not muted: the tab bar sits on the backdrop, and muted
            // text over a bright panorama under the 55 % scrim fell to about 2 : 1.
            int colour = theme.color(!tab.active ? ThemeTokens.TEXT_DISABLED : selected || hovered ? ThemeTokens.TEXT
                    : ThemeTokens.TEXT_SECONDARY);
            // Round 8: blocky tabs. The chosen one stands taller, joined to the page under it; the others
            // sit 2 px lower.
            float lower = selected ? 0 : 2;
            float boxY = tab.getY() + 1 + lower;
            float boxH = h - 2 - lower;
            // What shows over a lower tab is the header, not the world behind it. Tabs further down have a title above.
            float header = tab.getY() < 4 ? 0 : tab.getY();
            out.fillRect(x, header, w, boxY - header, 0, Colors.withAlpha(theme.color(ThemeTokens.SURFACE), 0xB0));
            Surfaces.control(out, theme, selected ? Surfaces.Kind.HOVER : Surfaces.Kind.RAISED, x + 1, boxY, w - 2, boxH, 0,
                    0, theme.color(selected ? ThemeTokens.SURFACE_SELECTED : hovered ? ThemeTokens.SURFACE_HOVER
                            : ThemeTokens.SURFACE_RAISED));
            out.text(text, tx, ty + (selected ? 0 : 1), style, colour, TextShadow.NONE);
            out.fillRect(x, tab.getY() + h - 1, w, 1, 0, theme.color(ThemeTokens.DIVIDER));
            if (selected) {
                // "You are here" is under the word, as on our own sheets (section 6.2).
                Surfaces.signatureFill(out, theme, tx, tab.getY() + h - 3, tw, 2, 0);
            }
            if (keyboardFocus(tab)) {
                out.strokeRect(tx - 4, ty - 3, tw + 8, 15, 1, Surfaces.round(theme, 3), theme.color(ThemeTokens.FOCUS_RING));
            }
        });
    }

    // ------------------------------------------------------------------ backdrop

    /**
     * The menu backdrop over the blurred world or panorama (section 8): {@code scrim} over the
     * game's blur, {@code scrim_opaque} when blur is off, and 4 % grain. The pause menu gets the
     * darker rail behind its column (9.2).
     */
    public static boolean backdrop(Screen screen, int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
        if (!activeOn(Hook.BACKDROP, screen)) {
            return false;
        }
        return run(Hook.BACKDROP, graphics, (out, theme) -> {
            boolean blur = Minecraft.getInstance().options.getMenuBackgroundBlurriness() >= 1;
            int scrim = theme.color(blur ? ThemeTokens.SCRIM : ThemeTokens.SCRIM_OPAQUE);
            out.fillRect(x, y, w, h, 0, scrim);
            if (x == 0 && y == 0 && w == screen.width) {
                bands(screen, out, theme);
            }
            out.grain(x, y, w, h, 0, theme.number(ThemeTokens.GRAIN_BACKDROP, 0) / 1000f);
        });
    }

    /**
     * The strips over and under a list, as dark as the strip beside a tab bar: without them the title stood on
     * the bright sky at about 3 : 1.
     */
    private static void bands(Screen screen, Painter out, Theme theme) {
        AbstractSelectionList<?> list = null;
        boolean tabs = false;
        for (var child : screen.children()) {
            tabs |= child instanceof MenuTabBar;
            if (child instanceof AbstractSelectionList<?> each
                    && (each.getWidth() >= screen.width || screen instanceof PackSelectionScreen)) {
                list = each;
            }
        }
        if (list == null) {
            return;
        }
        int band = Colors.withAlpha(theme.color(ThemeTokens.SURFACE), 0xB0);
        if (!tabs) {
            out.fillRect(0, 0, screen.width, list.getY(), 0, band);
        }
        out.fillRect(0, list.getBottom(), screen.width, screen.height - list.getBottom(), 0, band);
    }

    private static int percent(int argb, float percent) {
        return Colors.withAlpha(argb, Math.round(255 * Math.max(0, Math.min(100, percent)) / 100f));
    }

    static MinecraftTextMeasurer measurer() {
        return MEASURER;
    }
}
