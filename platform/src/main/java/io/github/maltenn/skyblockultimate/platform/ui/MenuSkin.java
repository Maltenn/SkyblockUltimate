package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.mixin.FontAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;

/**
 * What {@link VanillaSkin} and {@link ContainerStyle} do not draw themselves: the rest of the game's
 * menus in our font and colours (overhaul, self-critique of 2026-12-21). Two means, both only drawing:
 *
 * <ul>
 *   <li><b>The font.</b> The game's screens get a {@link Font} of ours that answers for the default
 *       font with Oxanium, so what they measure, centre, wrap and draw agrees. Text with a font of its
 *       own (icons, the enchanting table's runes) is untouched. Item counts keep the game's digits.</li>
 *   <li><b>The colour.</b> Windows the game keeps as one grey picture (furnace, anvil, advancements,
 *       the friends window, the recipe book) are drawn in a tint that turns their grey into our
 *       panel colour; their bevels, arrows and slots come out as darker and lighter steps of it.</li>
 * </ul>
 *
 * Client thread only.
 */
public final class MenuSkin {
    /** The grey of the game's windows. */
    private static final int WINDOW_GREY = 0xC6;
    /** The game's dark label colour on them. */
    private static final int LABEL_GREY = 0xFF404040;
    /** The game's browns on the enchanting table's rows: a spell on offer, and one out of reach. */
    private static final int SPELL = 0xFF685E4A;
    private static final int SPELL_OFF = 0xFF342F25;
    /** The title colour of the game's light toasts. */
    private static final int TOAST_PURPLE = 0xFF500050;
    /** The tutorial toast's bar: its track, going up, going back. */
    private static final int TOAST_TRACK = 0xFFFFFFFF;
    private static final int TOAST_DONE = 0xFF005500;
    private static final int TOAST_BACK = 0xFF550000;
    private static final List<String> SPRITES = List.of("container/creative_inventory/", "recipe_book/",
            "container/villager/scroller", "container/stonecutter/", "container/loom/", "container/cartography_table/",
            "container/anvil/text_field", "container/enchanting_table/enchantment_slot", "container/beacon/button", "advancements/tab_", "friends/background");
    /** The same in the game's menus only: a container's own slots have their wells already. */
    private static final List<String> MENU_SPRITES = List.of("popup/background",
            "statistics/header", "container/slot", "advancements/task_frame_unobtained", "advancements/goal_frame_unobtained",
            "advancements/challenge_frame_unobtained");
    /** The game's two quiet greys (a server's address, a field's name), dull on our blue. */
    private static final int QUIET_GREY = 0xFF808080;
    private static final int NAME_GREY = 0xFFA0A0A0;
    private static final List<String> TEXTURES = List.of("textures/gui/container/", "textures/gui/advancements/window",
            "textures/gui/recipe_book");
    private static final List<String> TOASTS = List.of("toast/advancement", "toast/recipe", "toast/system",
            "toast/now_playing", "toast/tutorial");

    /** Pictures whose own art the window's tint would turn black: they get a lighter one. */
    private static final List<String> ART = List.of("recipe_book/page_");

    private enum Mode {
        /** Not one of the game's menus, or the look is off. */
        NONE,
        /** A menu of the game: our font, and our tint on its window. */
        MENU,
        /** A sign: only its title is the menu's; the words on the board are the sign's. */
        SIGN,
        /** A container whose window the game draws. */
        CONTAINER
    }

    private static Screen modeScreen;
    private static Mode mode = Mode.NONE;
    private static boolean stale = true;
    private static Font menuFont;
    private static Font chatFont;

    private MenuSkin() {
    }

    /** Once per client tick: a setting changed while a menu is open shows on the next frame. */
    public static void tick() {
        stale = true;
    }

    private static Mode mode() {
        Screen screen = VanillaSkin.currentScreen();
        if (screen == null) {
            modeScreen = null;
            return Mode.NONE;
        }
        if (stale || screen != modeScreen) {
            stale = false;
            modeScreen = screen;
            mode = modeOf(screen);
        }
        return mode;
    }

    private static Mode modeOf(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?>) {
            return ContainerStyle.tints(screen) ? Mode.CONTAINER : Mode.NONE;
        }
        if (!VanillaSkin.knows(screen) || !VanillaSkin.enabled(screen)) {
            return Mode.NONE;
        }
        return screen instanceof AbstractSignEditScreen ? Mode.SIGN : Mode.MENU;
    }

    // ---- font -----------------------------------------------------------------------------------

    /** The font a new screen measures and draws with. */
    public static Font screenFont(Screen screen, Font font) {
        if (screen instanceof ChatScreen) {
            return ChatStyle.smooth() ? menuFont(font) : font;
        }
        // Signs and books measure what the player writes with it: that stays the game's.
        if (screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen || !VanillaSkin.knows(screen)
                || !VanillaSkin.enabled(screen)) {
            return font;
        }
        return menuFont(font);
    }

    /** The font of a new text field. */
    public static Font fieldFont(Font font) {
        Minecraft client = Minecraft.getInstance();
        if (font == client.fontFilterFishy) {
            return VanillaSkin.currentScreen() instanceof ChatScreen && ChatStyle.smooth() ? chatFont(font) : font;
        }
        Mode now = font == client.font ? mode() : Mode.NONE;
        return now == Mode.MENU || now == Mode.CONTAINER ? menuFont(font) : font;
    }

    /**
     * The font of a line we write ourselves beside a sign or over the chat field (a calculator
     * answer, a price offer): ours wherever the words around it are ours.
     */
    public static Font hintFont(Font font) {
        if (VanillaSkin.currentScreen() instanceof ChatScreen) {
            return ChatStyle.smooth() ? menuFont(font) : font;
        }
        return font == Minecraft.getInstance().font && mode() != Mode.NONE ? menuFont(font) : font;
    }

    /** The font a toast is drawn in. */
    public static Font toastFont(Font font) {
        return VanillaSkin.enabled(null) ? menuFont(font) : font;
    }

    /** The font one text is drawn in: menus that ask for the game's own font by name get ours too. */
    public static Font textFont(Font font, int color) {
        if (font != Minecraft.getInstance().font) {
            return font;
        }
        return switch (mode()) {
            case NONE -> font;
            case MENU -> menuFont(font);
            case SIGN -> color == -1 ? menuFont(font) : font;
            case CONTAINER -> color == LABEL_GREY ? menuFont(font) : font;
        };
    }

    private static Font menuFont(Font game) {
        if (!UiFonts.smooth() || !(game instanceof FontAccessor)) {
            return game;
        }
        if (menuFont == null) {
            menuFont = new Smooth(game);
        }
        return menuFont;
    }

    private static Font chatFont(Font game) {
        if (!UiFonts.smooth() || !(game instanceof FontAccessor)) {
            return game;
        }
        if (chatFont == null) {
            chatFont = new Smooth(game);
        }
        return chatFont;
    }

    /** The game's font with Oxanium in the place of the default one, and no hard pixel shadow under it. */
    private static final class Smooth extends Font {
        Smooth(Font game) {
            super(provider(((FontAccessor) game).sbu$provider()));
        }

        private static Font.Provider provider(Font.Provider game) {
            return new Font.Provider() {
                private GlyphSource oursNow;
                private GlyphSource both;

                @Override
                public GlyphSource glyphs(FontDescription font) {
                    if (!FontDescription.DEFAULT.equals(font) || !UiFonts.smooth()) {
                        return game.glyphs(font);
                    }
                    GlyphSource ours = game.glyphs(UiFonts.menu());
                    if (ours != oursNow) {
                        oursNow = ours;
                        both = either(ours, game.glyphs(font));
                    }
                    return both;
                }

                @Override
                public EffectGlyph effect() {
                    return game.effect();
                }
            };
        }

        /** Oxanium for the characters it has, the game's font for the rest. */
        private static GlyphSource either(GlyphSource ours, GlyphSource games) {
            return new GlyphSource() {
                @Override
                public BakedGlyph getGlyph(int codepoint) {
                    return (UiFonts.covers(codepoint) ? ours : games).getGlyph(codepoint);
                }

                @Override
                public BakedGlyph getRandomGlyph(RandomSource random, int width) {
                    return ours.getRandomGlyph(random, width);
                }
            };
        }

        @Override
        public PreparedText prepareText(String text, float x, float y, int color, boolean shadow, int background) {
            return super.prepareText(text, x, y, color, shadow && !UiFonts.smooth(), background);
        }

        @Override
        public PreparedText prepareText(FormattedCharSequence text, float x, float y, int color, boolean shadow,
                boolean includeEmpty, int background) {
            return super.prepareText(text, x, y, color, shadow && !UiFonts.smooth(), includeEmpty, background);
        }
    }

    // ---- colour ---------------------------------------------------------------------------------

    /** The game's dark labels, light on our dark panels. */
    public static int textColor(int color) {
        if (color == QUIET_GREY || color == NAME_GREY) {
            return mode() == Mode.MENU
                    ? theme(Mode.MENU).color(color == QUIET_GREY ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT_SECONDARY) : color;
        }
        if (color != LABEL_GREY && color != SPELL && color != SPELL_OFF) {
            return color;
        }
        Mode now = mode();
        if (now != Mode.CONTAINER && (now != Mode.MENU || color != LABEL_GREY)) {
            return color;
        }
        return theme(now).color(color == SPELL_OFF ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT_SECONDARY);
    }

    /** The colour a whole texture is drawn in: tinted when it is one of the game's grey windows. */
    public static int texture(Identifier texture, int color) {
        return tinted(texture, TEXTURES) ? tint(color) : color;
    }

    /** The same for a sprite of the GUI atlas. */
    public static int sprite(Identifier sprite, int color) {
        if (!tinted(sprite, SPRITES) && !(mode() == Mode.MENU && tinted(sprite, MENU_SPRITES))) {
            return color;
        }
        return tint(color, ART.stream().anyMatch(sprite.getPath()::startsWith) ? ThemeTokens.TEXT_MUTED
                : ThemeTokens.SURFACE_RAISED);
    }

    /**
     * The parts of a container that carry a picture or a text, in our own shapes instead of a dark tint:
     * the recipe book's buttons and the enchanting table's rows. {@code false} leaves the game's.
     */
    public static boolean part(Identifier sprite, int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
        String path = sprite.getPath();
        boolean book = path.startsWith("recipe_book/button");
        boolean furnace = path.startsWith("recipe_book/furnace_filter_");
        boolean filter = furnace || path.startsWith("recipe_book/filter_");
        boolean spell = path.startsWith("container/enchanting_table/enchantment_slot");
        if (!(book || filter || spell) || mode() != Mode.CONTAINER) {
            return false;
        }
        boolean lit = path.endsWith("_highlighted");
        return ContainerStyle.paint(graphics, (out, theme) -> {
            if (spell && path.endsWith("_disabled")) {
                Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, 0, ThemeTokens.SURFACE_SUNKEN);
                return;
            }
            Surfaces.control(out, theme, Surfaces.Kind.RAISED, x + 1, y + 1, w - 2, h - 2, 1, 0,
                    theme.color(lit ? ThemeTokens.SURFACE_HOVER : ThemeTokens.SURFACE_RAISED));
            if (filter && path.contains("filter_enabled")) {
                out.strokeRect(x + 1, y + 1, w - 2, h - 2, 1, 0, theme.color(ThemeTokens.ACCENT));
            }
            if (!spell) {
                String icon = book ? "minecraft:knowledge_book" : furnace ? "minecraft:furnace" : "minecraft:crafting_table";
                float size = Math.min(16, h - 4);
                out.item(icon, x + (w - size) / 2, y + (h - size) / 2, size);
            }
        });
    }

    /** The frame of a text field inside a container (the recipe book's search); {@code false} leaves the game's. */
    public static boolean field(AbstractWidget field, boolean editing, GuiGraphicsExtractor graphics) {
        if (mode() != Mode.CONTAINER) {
            return false;
        }
        return ContainerStyle.paint(graphics, (out, theme) -> {
            int x = field.getX();
            int y = field.getY();
            int w = field.getWidth();
            int h = field.getHeight();
            Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, x, y, w, h, 0, ThemeTokens.SURFACE_SUNKEN);
            if (editing) {
                out.fillRect(x, y + h - 1, w, 1, 0, theme.color(ThemeTokens.ACCENT));
            }
        });
    }

    /** After a texture was drawn: a container's window gets our wells over its grey slots. */
    public static void drawn(Identifier texture, GuiGraphicsExtractor graphics) {
        if (mode() == Mode.CONTAINER && texture.getPath().startsWith(TEXTURES.getFirst())
                && modeScreen instanceof AbstractContainerScreen<?> screen) {
            ContainerStyle.tinted(screen, graphics);
        }
    }

    private static boolean tinted(Identifier id, List<String> among) {
        Mode now = mode();
        if (now == Mode.NONE || now == Mode.SIGN) {
            return false;
        }
        String path = id.getPath();
        for (String prefix : among) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static Theme theme(Mode now) {
        return now == Mode.CONTAINER ? ContainerStyle.skin() : VanillaSkin.theme();
    }

    /** {@code color} times what turns the window grey into our panel colour. */
    private static int tint(int color) {
        return tint(color, window(theme(mode())));
    }

    /** The color of a window the game draws. Lite's panels are flat, so a furnace has the very color of a chest there. */
    static ColorRef window(Theme theme) {
        return Surfaces.pixel(theme) ? ThemeTokens.SURFACE : ThemeTokens.SURFACE_RAISED;
    }

    private static int tint(int color, ColorRef grey) {
        int panel = theme(mode()).color(grey);
        return color & 0xFF000000 | channel(color, panel, 16) | channel(color, panel, 8) | channel(color, panel, 0);
    }

    private static int channel(int color, int panel, int shift) {
        int value = (color >> shift & 0xFF) * (panel >> shift & 0xFF) / WINDOW_GREY;
        return Math.min(255, value) << shift;
    }

    /** Instead of a sprite of the game's menus: a text area's frame, a small picture button. {@code false} leaves the game's. */
    public static boolean instead(Identifier sprite, int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
        String path = sprite.getPath();
        if (mode() != Mode.MENU) {
            return false;
        }
        VanillaSkin.Mark mark = path.startsWith("widget/locked_button") ? VanillaSkin.Mark.LOCKED
                : path.startsWith("widget/unlocked_button") ? VanillaSkin.Mark.UNLOCKED
                : path.startsWith("dialog/warning_button") ? VanillaSkin.Mark.WARNING : null;
        if (mark != null) {
            return VanillaSkin.markButton(mark, x, y, w, h, !path.endsWith("disabled"), path.endsWith("highlighted"), graphics);
        }
        return path.startsWith("widget/text_field")
                && VanillaSkin.textArea(x, y, w, h, path.endsWith("highlighted"), graphics);
    }

    /** A title or group header a screen of the game writes itself; {@code false} leaves the game's. */
    public static boolean title(Component text, int centre, int y, GuiGraphicsExtractor graphics) {
        return mode() == Mode.MENU && (VanillaSkin.title(text, centre, y, graphics)
                || VanillaSkin.heading(text, centre, y, graphics));
    }

    // ---- toasts ---------------------------------------------------------------------------------

    /** A toast's background: our raised panel; {@code false} leaves the game's. */
    public static boolean toast(Identifier sprite, int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
        if (!TOASTS.contains(sprite.getPath()) || !VanillaSkin.enabled(null)) {
            return false;
        }
        return VanillaSkin.run(VanillaSkin.Hook.TOAST, graphics, (out, theme) -> Surfaces.floating(out, theme,
                Surfaces.Kind.RAISED, x + 1, y + 1, w - 2, h - 2, Surfaces.round(theme, 3),
                theme.color(ThemeTokens.SURFACE_RAISED)));
    }

    /** The dark lines of the recipe and tutorial toasts on that panel, and the tutorial's bar. */
    public static int toastColor(int color) {
        if (!VanillaSkin.enabled(null)) {
            return color;
        }
        return VanillaSkin.theme().color(switch (color) {
            case TOAST_PURPLE -> ThemeTokens.ACCENT_TEXT;
            case TOAST_TRACK -> ThemeTokens.SURFACE_SELECTED;
            case TOAST_DONE -> ThemeTokens.ACCENT;
            case TOAST_BACK -> ThemeTokens.DANGER;
            default -> ThemeTokens.TEXT;
        });
    }
}
