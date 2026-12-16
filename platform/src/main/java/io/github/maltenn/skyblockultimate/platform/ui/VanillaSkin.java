package io.github.maltenn.skyblockultimate.platform.ui;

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
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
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
        TITLE_SCREEN, PAUSE_SCREEN
    }

    /** What a button means on our title and pause layouts (section 6.2 button kinds). */
    public enum Role {
        /** The one filled button of a screen. */
        PRIMARY,
        /** The title screen's primary button: also carries the hero halo (7.1). */
        HERO,
        /** A text button with no fill until hovered ("More"). */
        QUIET
    }

    private static final Map<Hook, Boolean> FIRED = new EnumMap<>(Hook.class);
    private static final Map<Hook, Boolean> FAILED = new EnumMap<>(Hook.class);
    private static final Map<AbstractWidget, Role> ROLES = new WeakHashMap<>();
    /** Left-aligned labels (the pause column, section 9.2). */
    private static final Map<AbstractWidget, Boolean> LEFT = new WeakHashMap<>();
    /** Shorter English labels on our title and pause layouts ("Options" for "Options..."), section 9.1 and 9.2. */
    private static final Map<AbstractWidget, String> SHORT = new WeakHashMap<>();
    /** Hover progress per widget for the 120 ms in / 200 ms out glow: {amount, last nanos}. */
    private static final Map<Object, double[]> HOVER = new WeakHashMap<>();

    private static final MinecraftPainter PAINTER = new MinecraftPainter();
    private static final AlphaPainter FADED = new AlphaPainter();
    private static final MinecraftTextMeasurer MEASURER = new MinecraftTextMeasurer();

    private static HudHost host;
    private static Settings settings;
    private static Supplier<Boolean> switchedOn = () -> false;
    /** The button whose background was just drawn, so its label hook (called next) knows the graphics. */
    private static AbstractWidget labelOwner;
    private static GuiGraphicsExtractor labelGraphics;

    private VanillaSkin() {
    }

    /** Called once at start-up; until then nothing is restyled. */
    public static void install(HudHost hud, Settings values) {
        host = hud;
        settings = values;
        switchedOn = () -> values.get(Appearance.VANILLA_MENUS);
        PAINTER.setAmbient(hud.ambient());
    }

    static Settings settings() {
        return settings;
    }

    static HudHost host() {
        return host;
    }

    /** Whether the restyle is on at all: the setting, and the modern look (the vanilla theme keeps the game's). */
    public static boolean enabled() {
        if (host == null) {
            return false;
        }
        try {
            return switchedOn.get() && !host.runtime().theme().id().value().contains("vanilla");
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Whether {@code screen} is one of the game's own screens we restyle. */
    public static boolean knows(Screen screen) {
        if (screen == null || screen instanceof ChatScreen) {
            return false;
        }
        String name = screen.getClass().getName();
        return name.startsWith("net.minecraft.client.gui.screens.")
                && !name.startsWith("net.minecraft.client.gui.screens.inventory.")
                && !name.startsWith("net.minecraft.client.gui.screens.recipebook.")
                && !name.startsWith("net.minecraft.client.gui.screens.advancements.");
    }

    /** Whether the hook should draw now: switched on, not failed, on a screen we know. */
    public static boolean active(Hook hook) {
        return !FAILED.containsKey(hook) && enabled() && knows(currentScreen());
    }

    static boolean activeOn(Hook hook, Screen screen) {
        return !FAILED.containsKey(hook) && enabled() && knows(screen);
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
        boolean drawn = run(Hook.BUTTON, graphics, (out, theme) -> drawButton(button, alphaOf(button, out), theme));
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

    private static void drawButton(AbstractWidget b, Painter out, Theme theme) {
        float x = b.getX();
        float y = b.getY();
        float w = b.getWidth();
        float h = b.getHeight();
        float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2);
        Role role = ROLES.get(b);
        boolean enabled = b.active;
        float hover = enabled ? hover(b, b.isHovered() || keyboardFocus(b)) : 0;

        if (role == Role.QUIET) {
            if (hover > 0) {
                Surfaces.fill(out, theme, Surfaces.Kind.HOVER, x, y, w, h, r,
                        Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE_HOVER), hover));
            }
            focusRing(b, out, theme, x, y, w, h, r);
            return;
        }
        boolean accent = role == Role.PRIMARY || role == Role.HERO;
        if (role == Role.HERO && enabled) {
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
            Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, w, h, r,
                    Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE_RAISED), 0.55f));
        } else if (accent) {
            int fill = theme.color(hover > 0.5f ? ThemeTokens.ACCENT_HOVER : ThemeTokens.ACCENT);
            Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, x, y, w, h, r, fill);
        } else {
            Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, w, h, r, theme.color(ThemeTokens.SURFACE_RAISED));
            if (hover > 0) {
                Surfaces.fill(out, theme, Surfaces.Kind.HOVER, x, y, w, h, r,
                        Colors.scaleAlpha(theme.color(ThemeTokens.SURFACE_HOVER), hover));
            }
        }
        // The edge: white 8 % to 2 % (18 % to 0 on the accent); turning accent, 45 % to 30 %, on hover.
        int top;
        int bottom;
        if (accent && enabled) {
            top = 0x2EFFFFFF;
            bottom = 0x00FFFFFF;
        } else {
            top = theme.color(ThemeTokens.BUTTON_EDGE_TOP);
            bottom = theme.color(ThemeTokens.BUTTON_EDGE_BOTTOM);
        }
        if (hover > 0 && !accent) {
            int a = theme.color(ThemeTokens.ACCENT);
            top = Colors.mix(top, Colors.withAlpha(a, 115), hover);
            bottom = Colors.mix(bottom, Colors.withAlpha(a, 77), hover);
        }
        out.strokeGradient(x, y, w, h, 1, r, top, bottom, 0.35f);
        focusRing(b, out, theme, x, y, w, h, r);
    }

    /** The keyboard focus ring: 1 px gap, then 1 px ring, radius + 2 (section 6.2). */
    private static void focusRing(AbstractWidget b, Painter out, Theme theme, float x, float y, float w, float h,
            float r) {
        if (!keyboardFocus(b)) {
            return;
        }
        out.strokeRect(x - 2, y - 2, w + 4, h + 4, 1, r + 2, theme.color(ThemeTokens.FOCUS_RING));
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
     * A button's label in Space Grotesk, centred (left-aligned 6 px in on the pause column), in the state's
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
        String text = SHORT.getOrDefault(button, message.getString());
        Role role = ROLES.get(button);
        TextStyle style = role == Role.PRIMARY || role == Role.HERO ? TextStyle.MEDIUM : TextStyle.BODY;
        float width = MEASURER.width(text, style);
        boolean chevron = role == Role.QUIET && VanillaMenus.isMore(button);
        float room = button.getWidth() - 2 * margin - (chevron ? 10 : 0);
        if (text.isEmpty() || width > room) {
            return false;
        }
        return run(Hook.LABEL, graphics, (out, theme) -> {
            Painter p = alphaOf(button, out);
            int colour = labelColour(button, role, theme);
            float x = LEFT.containsKey(button) ? button.getX() + 6
                    : button.getX() + (button.getWidth() - width - (chevron ? 9 : 0)) / 2f;
            float y = button.getY() + (button.getHeight() - 9) / 2f + 1;
            p.text(text, Math.round(x), Math.round(y), style, colour, TextShadow.NONE);
            if (chevron) {
                chevron(p, x + width + 4, y + 3, VanillaMenus.moreExpanded(), colour);
            }
        });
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
        if (role == Role.PRIMARY || role == Role.HERO) {
            return theme.color(ThemeTokens.TEXT_ON_ACCENT);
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

    /** Eases the hover amount toward 1 or 0: 120 ms in, 200 ms out; instant with reduce motion. */
    private static float hover(Object key, boolean on) {
        double[] state = HOVER.computeIfAbsent(key, k -> new double[] {0, System.nanoTime()});
        long now = System.nanoTime();
        double dt = (now - state[1]) / 1_000_000.0;
        state[1] = now;
        if (reducedMotion()) {
            state[0] = on ? 1 : 0;
        } else if (on) {
            state[0] = Math.min(1, state[0] + dt / theme().number(ThemeTokens.GLOW_IN, 120));
        } else {
            state[0] = Math.max(0, state[0] - dt / theme().number(ThemeTokens.GLOW_OUT, 200));
        }
        return (float) state[0];
    }

    /**
     * A plain text label ({@code StringWidget}) in Space Grotesk: the screen's title in Title style and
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
        boolean title = label.getY() < 40 && message.getString().equals(screen.getTitle().getString());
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
                y -= 2;
                Integer left = VanillaMenus.listLeft(screen);
                if (left != null) {
                    x = left;
                }
            }
            alphaOf(label, out).text(text, Math.round(x), Math.round(y), style, colour, TextShadow.NONE);
        });
    }

    /**
     * A group header inside an option list ("Display", "Movement"): Space Grotesk Medium in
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
                p.strokeRect(x - 4, y - 3, width + 8, 15, 1, 3, theme.color(ThemeTokens.FOCUS_RING));
            }
        });
    }

    /** A list row's own label (a key bind's action name) in Space Grotesk Body, {@code text}. */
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
     * thumb, and the label in Space Grotesk over it.
     */
    public static boolean slider(AbstractWidget slider, double value, GuiGraphicsExtractor graphics) {
        if (!active(Hook.SLIDER)) {
            return false;
        }
        return run(Hook.SLIDER, graphics, (base, theme) -> {
            Painter out = alphaOf(slider, base);
            float x = slider.getX();
            float y = slider.getY();
            float w = slider.getWidth();
            float h = slider.getHeight();
            float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2);
            boolean hovered = slider.active && (slider.isHovered() || keyboardFocus(slider));
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, r, theme.color(ThemeTokens.SURFACE_SUNKEN));
            // A 2 px track along the bottom (section 6.2: flat accent fill, never the gradient) and a
            // 4 px lit thumb on it, both under the label, so the thumb never cuts through the text.
            float v = (float) Math.max(0, Math.min(1, value));
            float thumbW = 4;
            float trackX = x + 6;
            float trackW = w - 12;
            float trackY = y + h - 5;
            float thumbX = trackX + v * (trackW - thumbW);
            out.fillRect(trackX, trackY, trackW, 2, 1, theme.color(slider.active ? ThemeTokens.SURFACE_SELECTED
                    : ThemeTokens.SURFACE_SUNKEN));
            int fill = theme.color(slider.active ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_SELECTED);
            if (thumbX > trackX) {
                out.fillRect(trackX, trackY, thumbX - trackX + thumbW / 2, 2, 1, fill);
            }
            int thumb = theme.color(!slider.active ? ThemeTokens.TEXT_DISABLED
                    : hovered ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY);
            out.shadow(thumbX, trackY - 2, thumbW, 6, 2, 2, 1, 0x59000000);
            out.fillRect(thumbX, trackY - 2, thumbW, 6, 2, thumb);
            out.fillRect(thumbX + 1, trackY - 2, thumbW - 2, 1, 0, Colors.withAlpha(0xFFFFFF, 0x66));
            if (keyboardFocus(slider)) {
                out.strokeRect(x - 2, y - 2, w + 4, h + 4, 1, r + 2, theme.color(ThemeTokens.FOCUS_RING));
            }
            Component message = slider.getMessage();
            String text = message.getString();
            float tw = MEASURER.width(text, TextStyle.BODY);
            int colour = theme.color(!slider.active ? ThemeTokens.TEXT_DISABLED : ThemeTokens.TEXT);
            float ty = y + (h - 9) / 2f - 1;
            if (tw <= w - 6) {
                out.text(text, Math.round(x + (w - tw) / 2f), Math.round(ty), TextStyle.BODY, colour, TextShadow.NONE);
            } else {
                // Too long for one line: clip it to the well rather than spill over the neighbours.
                out.pushClip(x + 3, y, w - 6, h);
                out.text(text, x + 3, Math.round(ty), TextStyle.BODY, colour, TextShadow.NONE);
                out.popClip();
            }
        });
    }

    /** A checkbox's box: a sunken well, or the accent fill with a check when selected. */
    public static boolean checkbox(AbstractWidget box, boolean selected, int x, int y, int size,
            GuiGraphicsExtractor graphics) {
        if (!active(Hook.CHECKBOX)) {
            return false;
        }
        return run(Hook.CHECKBOX, graphics, (base, theme) -> {
            Painter out = alphaOf(box, base);
            float r = theme.number(ThemeTokens.RADIUS_SMALL, 2) + 1;
            boolean hovered = box.active && (box.isHovered() || keyboardFocus(box));
            if (selected) {
                Surfaces.fill(out, theme, Surfaces.Kind.ACCENT, x, y, size, size, r,
                        theme.color(hovered ? ThemeTokens.ACCENT_HOVER : ThemeTokens.ACCENT));
                check(out, x, y, size, theme.color(ThemeTokens.KNOB_ON));
            } else {
                Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, size, size, r,
                        theme.color(hovered ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_SUNKEN));
                out.strokeRect(x, y, size, size, 1, r, Colors.withAlpha(0xFFFFFF, hovered ? 0x30 : 0x18));
            }
            if (keyboardFocus(box)) {
                out.strokeRect(x - 2, y - 2, size + 4, size + 4, 1, r + 2, theme.color(ThemeTokens.FOCUS_RING));
            }
        });
    }

    /** A check mark drawn from short runs, so it needs no glyph. */
    private static void check(Painter out, float x, float y, float size, int argb) {
        float unit = Math.max(1, Math.round(size / 9f));
        float cx = x + size / 2f;
        float cy = y + size / 2f;
        // Short arm down-right, then the long arm up-right.
        for (int i = 0; i < 3; i++) {
            out.fillRect(cx - 3.5f * unit + i * unit, cy - 0.5f * unit + i * unit, unit + 0.5f, unit, 0, argb);
        }
        for (int i = 0; i < 5; i++) {
            out.fillRect(cx - 1.5f * unit + i * unit, cy + 1.5f * unit - i * unit, unit + 0.5f, unit, 0, argb);
        }
    }

    /** A text field's well: sunken, no border; a 1 px accent line along its bottom while editing. */
    public static boolean editBox(AbstractWidget field, boolean editing, GuiGraphicsExtractor graphics) {
        if (!active(Hook.EDIT_BOX)) {
            return false;
        }
        return run(Hook.EDIT_BOX, graphics, (out, theme) -> {
            float x = field.getX();
            float y = field.getY();
            float w = field.getWidth();
            float h = field.getHeight();
            float r = Math.min(theme.number(ThemeTokens.RADIUS, 3), h / 2);
            boolean hovered = field.active && field.isHovered() && !editing;
            Surfaces.fill(out, theme, hovered ? Surfaces.Kind.RAISED : Surfaces.Kind.SUNKEN, x, y, w, h, r,
                    theme.color(hovered ? ThemeTokens.SURFACE_RAISED : ThemeTokens.SURFACE_SUNKEN));
            if (editing) {
                out.fillRect(x + r, y + h - 1, w - 2 * r, 1, 0, theme.color(ThemeTokens.ACCENT));
            }
        });
    }

    // ------------------------------------------------------------------ lists, scroll bars, tabs

    /** A list's background: one quiet surface band instead of the dirt-dark texture (section 9.3). */
    public static boolean listBackground(int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
        if (!active(Hook.LIST)) {
            return false;
        }
        return run(Hook.LIST, graphics, (out, theme) -> {
            int surface = theme.color(ThemeTokens.SURFACE);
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
            out.fillGradient(x + 1, y + 2, 2, h - 4, 1, theme.color(ThemeTokens.ACCENT_START),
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
                    theme.number(ThemeTokens.RADIUS_SMALL, 2), Colors.scaleAlpha(colour, alpha));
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

    /** One header separator segment of a tab bar, as a divider line. */
    public static boolean tabSeparator(int x, int y, int w, GuiGraphicsExtractor graphics) {
        if (!active(Hook.TAB)) {
            return false;
        }
        return run(Hook.TAB, graphics, (out, theme) -> out.fillRect(x, y + 1, w, 1, 0, theme.color(ThemeTokens.DIVIDER)));
    }

    /**
     * A tab (section 6.2 tab bar): no box, the label in {@code text_muted}, {@code text_secondary}
     * on hover, {@code text} when active with a 2 px drifting signature underline the label's width.
     */
    public static boolean tab(AbstractWidget tab, boolean selected, GuiGraphicsExtractor graphics) {
        if (!active(Hook.TAB)) {
            return false;
        }
        String text = tab.getMessage().getString();
        TextStyle style = selected ? TextStyle.MEDIUM : TextStyle.BODY;
        float tw = MEASURER.width(text, style);
        if (tw > tab.getWidth() - 4) {
            return false;
        }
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
            out.text(text, tx, ty, style, colour, TextShadow.NONE);
            if (selected) {
                Surfaces.signatureFill(out, theme, tx, tab.getY() + h - 3, tw, 2, 1);
            }
            out.fillRect(x, tab.getY() + h - 1, w, 1, 0, theme.color(ThemeTokens.DIVIDER));
            if (keyboardFocus(tab)) {
                out.strokeRect(tx - 4, ty - 3, tw + 8, 15, 1, 3, theme.color(ThemeTokens.FOCUS_RING));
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
            if (VanillaMenus.isPause(screen) && VanillaMenus.restyledLayout(screen)) {
                VanillaMenus.pauseRail(out, theme, screen, w, h, scrim);
            } else {
                out.fillRect(x, y, w, h, 0, scrim);
            }
            out.grain(x, y, w, h, 0, theme.number(ThemeTokens.GRAIN_BACKDROP, 0) / 1000f);
        });
    }

    private static int percent(int argb, float percent) {
        return Colors.withAlpha(argb, Math.round(255 * Math.max(0, Math.min(100, percent)) / 100f));
    }

    static MinecraftTextMeasurer measurer() {
        return MEASURER;
    }
}
