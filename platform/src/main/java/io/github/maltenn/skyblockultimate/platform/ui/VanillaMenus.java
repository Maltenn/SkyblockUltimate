package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.reporting.DraftIconButton;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The title screen and pause menu layouts (design-language.md sections 9.1 and 9.2), applied
 * after the game builds each screen ({@code ScreenEvents.AFTER_INIT}): vanilla's own buttons are
 * found by their text keys and moved; nothing is rebuilt, so their actions stay the game's. A
 * button we do not recognise (another mod's) is kept and styled: on the title screen it goes
 * under our column, on the pause menu under More. If anything goes wrong the host layout stays,
 * styled only.
 *
 * <p>Title: Singleplayer, Multiplayer (the primary button with the hero halo), Options and Quit
 * side by side with language and accessibility beside them; splash text and Realms hidden unless
 * switched on; a footer with the version and the mod name. Pause: the name plate with the SkyBlock level (round 9), a context line, then Back to
 * game (primary), Options, Mod settings, a gap and Disconnect, left-aligned at x = 24 over a darker
 * rail, and a quiet More that expands in place to every other action.
 */
public final class VanillaMenus {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private static final int PAUSE_WIDTH = 160;
    /** The player's card beside the column (round 10): as tall as the three buttons it stands next to. */
    private static final int CARD_WIDTH = 184;
    private static final int CARD_GAP = 14;
    private static final int HEAD = 32;
    private static final int TITLE_WIDTH = 200;
    private static final int ROW = 20;
    private static final int GAP = 4;

    /** Screens whose layout we changed (so the backdrop and footer follow it). */
    private static final Map<Screen, Boolean> RESTYLED = new WeakHashMap<>();
    /** The More button of each pause menu and what it shows. */
    private static final Map<AbstractWidget, Boolean> MORE = new WeakHashMap<>();
    /** The More expansion, remembered for the session (section 9.2). */
    private static boolean expanded;
    private static Supplier<GameContext> context = () -> GameContext.NOWHERE;
    private static Runnable openSettings = () -> { };
    private static int failures;

    private VanillaMenus() {
    }

    /** Registers the screen hooks; {@code settings} opens our settings screen from the pause menu. */
    public static void register(Supplier<GameContext> where, Runnable settings) {
        context = where;
        openSettings = settings;
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!VanillaSkin.enabled(screen)) {
                return;
            }
            try {
                if (screen instanceof TitleScreen title) {
                    layoutTitle(title, width, height);
                } else if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
                    layoutPause(pause, width, height);
                } else {
                    return;
                }
                RESTYLED.put(screen, true);
                ScreenEvents.afterExtract(screen).register(VanillaMenus::afterExtract);
            } catch (RuntimeException | LinkageError e) {
                RESTYLED.remove(screen);
                if (failures++ < 3) {
                    LOG.error("Skyblock Ultimate: could not lay out {}; the game's layout stays", screen.getClass().getName(), e);
                }
            }
        });
    }

    static boolean isPause(Screen screen) {
        return screen instanceof PauseScreen;
    }

    /** Whether our layout is in place on this screen (the backdrop rail and footer follow it). */
    public static boolean restyledLayout(Screen screen) {
        return screen != null && RESTYLED.containsKey(screen);
    }

    static boolean isMore(AbstractWidget widget) {
        return MORE.containsKey(widget);
    }

    static boolean moreExpanded() {
        return expanded;
    }

    /** The text key of a widget's label, or "" for literal text. */
    static String key(AbstractWidget widget) {
        Component message = widget.getMessage();
        return message.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    // ------------------------------------------------------------------ title (9.1)

    private static void layoutTitle(TitleScreen screen, int width, int height) {
        List<AbstractWidget> widgets = Screens.getWidgets(screen);
        AbstractWidget single = null;
        AbstractWidget multi = null;
        AbstractWidget realms = null;
        AbstractWidget options = null;
        AbstractWidget quit = null;
        AbstractWidget language = null;
        AbstractWidget accessibility = null;
        AbstractWidget friends = null;
        AbstractWidget copyright = null;
        List<AbstractWidget> others = new ArrayList<>();
        for (AbstractWidget w : widgets) {
            String key = key(w);
            switch (key) {
                case "menu.singleplayer", "menu.playdemo" -> single = w;
                case "menu.multiplayer", "menu.resetdemo" -> multi = w;
                case "menu.online" -> realms = w;
                case "menu.options" -> options = w;
                case "menu.quit" -> quit = w;
                case "options.language" -> language = w;
                case "options.accessibility" -> accessibility = w;
                default -> {
                    if (w instanceof PlainTextButton) {
                        copyright = w;
                    } else if (w instanceof net.minecraft.client.gui.components.FriendsButton) {
                        friends = w;
                    } else if (w.isVisible()) {
                        others.add(w);
                    }
                }
            }
        }
        if (single == null || options == null || quit == null) {
            throw new IllegalStateException("title screen buttons not found");
        }
        int x = width / 2 - TITLE_WIDTH / 2;
        int y = height / 4 + 48;
        place(single, x, y, TITLE_WIDTH);
        y += ROW + GAP;
        if (multi != null) {
            place(multi, x, y, TITLE_WIDTH);
            VanillaSkin.setRole(multi, VanillaSkin.Role.HERO);
            if (friends != null) {
                friends.setPosition(x + TITLE_WIDTH + GAP, y);
            }
            y += ROW + GAP;
        }
        if (realms != null) {
            boolean show = VanillaSkin.settings().get(Appearance.TITLE_REALMS);
            realms.setVisible(show);
            if (show) {
                place(realms, x, y, TITLE_WIDTH);
                y += ROW + GAP;
            }
        }
        VanillaSkin.setShortLabel(options, "Options");
        VanillaSkin.setShortLabel(quit, "Quit");
        int half = (TITLE_WIDTH - GAP) / 2;
        place(options, x, y, half);
        place(quit, x + half + GAP, y, half);
        if (language != null) {
            language.setPosition(x - GAP - language.getWidth(), y);
        }
        if (accessibility != null) {
            accessibility.setPosition(x + TITLE_WIDTH + GAP, y);
        }
        y += ROW + GAP;
        for (AbstractWidget other : others) {
            int w = Math.min(other.getWidth(), TITLE_WIDTH);
            place(other, width / 2 - w / 2, y, w);
            y += other.getHeight() + GAP;
        }
        if (copyright != null) {
            float w = VanillaSkin.measurer().width(copyright.getMessage().getString(), TextStyle.CAPTION);
            int cw = (int) Math.ceil(w);
            copyright.setWidth(cw);
            copyright.setPosition(width - cw - 6, height - 12);
        }
    }

    private static void place(AbstractWidget widget, int x, int y, int width) {
        widget.setPosition(x, y);
        widget.setWidth(width);
    }

    /**
     * The title screen's backdrop over the panorama (9.1): the panorama scrim at 35 %, the two
     * aurora glows drifting on the shared clock, 4 % grain, and the 24 px footer fade.
     */
    public static boolean titleBackdrop(Screen screen, GuiGraphicsExtractor graphics) {
        if (!VanillaSkin.activeOn(VanillaSkin.Hook.TITLE_SCREEN, screen) || !restyledLayout(screen)) {
            return false;
        }
        return VanillaSkin.run(VanillaSkin.Hook.TITLE_SCREEN, graphics, (out, theme) -> {
            int w = screen.width;
            int h = screen.height;
            int scrim = theme.color(ThemeTokens.SCRIM);
            out.fillRect(0, 0, w, h, 0, Colors.withAlpha(scrim, 89));
            aurora(out, theme, w, h);
            out.grain(0, 0, w, h, 0, theme.number(ThemeTokens.GRAIN_BACKDROP, 0) / 1000f);
            int fade = Colors.withAlpha(scrim, 179);
            out.fillGradient(0, h - 24, w, 24, 0, fade & 0x00FFFFFF, Colors.withAlpha(scrim, 110), 0.5f, fade);
        });
    }

    /**
     * Two soft glows between the scrim and the buttons (7.1): blue {@code aurora_a} at the upper
     * left, violet {@code aurora_b} at the lower right, on slow Lissajous paths (23 s and 31 s),
     * at most 8 % of the width from home. Still with Ambient motion off or Reduce motion on.
     */
    private static void aurora(Painter out, Theme theme, int w, int h) {
        double t = VanillaSkin.ambientTime();
        float travel = theme.number(ThemeTokens.AURORA_TRAVEL, 0) / 100f * w;
        double pa = theme.number(ThemeTokens.AURORA_PERIOD_A, 23000);
        double pb = theme.number(ThemeTokens.AURORA_PERIOD_B, 31000);
        float ax = (float) (w * 0.2 + travel * Math.sin(2 * Math.PI * t / pa));
        float ay = (float) (h * 0.32 + travel * 0.6 * Math.sin(4 * Math.PI * t / pa + 1.1));
        float bx = (float) (w * 0.8 + travel * Math.sin(2 * Math.PI * t / pb + 2.0));
        float by = (float) (h * 0.7 + travel * 0.6 * Math.sin(4 * Math.PI * t / pb));
        glow(out, ax, ay, h * 0.6f, boost(theme.color(ThemeTokens.AURORA_A)));
        glow(out, bx, by, h * 0.5f, boost(theme.color(ThemeTokens.AURORA_B)));
    }

    /** The aurora is specified for additive blending; with normal blending it needs about twice the alpha. */
    private static int boost(int argb) {
        return Colors.withAlpha(argb, Math.min(255, (argb >>> 24) * 2));
    }

    private static void glow(Painter out, float cx, float cy, float diameter, int argb) {
        if (argb >>> 24 == 0) {
            return;
        }
        float half = diameter / 2;
        out.shadow(cx - half * 0.15f, cy - half * 0.15f, half * 0.3f, half * 0.3f, half * 0.15f, half * 0.85f, 0, argb);
    }

    // ------------------------------------------------------------------ pause (9.2)

    private static void layoutPause(PauseScreen screen, int width, int height) {
        List<AbstractWidget> widgets = Screens.getWidgets(screen);
        AbstractWidget back = null;
        AbstractWidget options = null;
        AbstractWidget disconnect = null;
        List<AbstractWidget> extra = new ArrayList<>();
        for (AbstractWidget w : widgets) {
            String key = key(w);
            if (w instanceof StringWidget) {
                w.setVisible(false); // the "Game Menu" title: the context line replaces it
            } else if ("menu.returnToGame".equals(key)) {
                back = w;
            } else if ("menu.options".equals(key)) {
                options = w;
            } else if (w instanceof DraftIconButton) {
                disconnect = w;
            } else if (w.isVisible()) {
                extra.add(w);
            }
        }
        if (back == null || options == null || disconnect == null) {
            throw new IllegalStateException("pause menu buttons not found");
        }
        Button settings = Button.builder(Component.translatable("skyblockultimate.menu.mod_settings"), b -> openSettings.run())
                .width(PAUSE_WIDTH).build();
        Screens.getWidgets(screen).add(settings);
        Button more = Button.builder(Component.translatable("skyblockultimate.menu.more"), b -> {
            expanded = !expanded;
            arrangePause(screen, b);
        }).width(60).build();
        Screens.getWidgets(screen).add(more);
        MORE.put(more, true);
        VanillaSkin.setShortLabel(back, "Back to game");
        VanillaSkin.setShortLabel(options, "Options");
        switch (key(disconnect)) {
            case "menu.returnToMenu" -> VanillaSkin.setShortLabel(disconnect, "Save and quit");
            case "menu.disconnect" -> VanillaSkin.setShortLabel(disconnect, "Disconnect");
            default -> { }
        }
        VanillaSkin.setRole(back, VanillaSkin.Role.PRIMARY);
        VanillaSkin.setRole(more, VanillaSkin.Role.QUIET);
        for (AbstractWidget w : List.of(back, options, settings, disconnect, more)) {
            VanillaSkin.setLeftAligned(w, true);
        }
        PauseLayout layout = new PauseLayout(back, options, settings, disconnect, more, extra);
        LAYOUTS.put(screen, layout);
        for (AbstractWidget w : extra) {
            VanillaSkin.setLeftAligned(w, true);
            if (w instanceof SpriteIconButton icon && !(w instanceof DraftIconButton)) {
                icon.setDisplayState(SpriteIconButton.DisplayState.TEXT_ONLY);
            }
        }
        arrangePause(screen, more);
    }

    private record PauseLayout(AbstractWidget back, AbstractWidget options, AbstractWidget settings,
            AbstractWidget disconnect, AbstractWidget more, List<AbstractWidget> extra) {
    }

    private static final Map<Screen, PauseLayout> LAYOUTS = new WeakHashMap<>();

    /** Whether the expanded More list took the card's place. */
    private static boolean cardCovered;

    /** Where the context line starts: the column centred on the screen height with More collapsed. */
    private static int pauseTop(int height) {
        int column = 9 + 8 + 3 * (ROW + GAP) + 12 + ROW + GAP + ROW;
        return Math.max(8, (height - column) / 2);
    }

    private static boolean cardFits(int width) {
        return PAUSE_WIDTH + CARD_GAP + CARD_WIDTH + 16 <= width;
    }

    /** The column's left edge: column and card together stand in the middle of the screen. */
    private static int columnX(int width) {
        return (width - PAUSE_WIDTH - (cardFits(width) ? CARD_GAP + CARD_WIDTH : 0)) / 2;
    }

    private static void arrangePause(Screen screen, AbstractWidget moreButton) {
        PauseLayout l = LAYOUTS.get(screen);
        if (l == null) {
            return;
        }
        int y = pauseTop(screen.height) + 9 + 8;
        int buttonsTop = y;
        int left = columnX(screen.width);
        cardCovered = false;
        for (AbstractWidget w : List.of(l.back(), l.options(), l.settings())) {
            place(w, left, y, PAUSE_WIDTH);
            y += ROW + GAP;
        }
        y += 12 - GAP;
        place(l.disconnect(), left, y, PAUSE_WIDTH);
        y += ROW + GAP;
        float labelWidth = VanillaSkin.measurer().width(l.more().getMessage().getString(), TextStyle.BODY);
        place(l.more(), left, y, (int) Math.ceil(labelWidth) + 6 + 6 + 9);
        y += ROW + GAP;
        // The expansion: in place under More; when it would not all fit there, as one second column
        // to the right, from the top of the buttons (never split with a lone row under More).
        int x = left;
        int shown = expanded ? l.extra().size() : 0;
        if (shown > 0 && y + shown * (ROW + GAP) - GAP > screen.height - 8) {
            x += PAUSE_WIDTH + 8;
            y = buttonsTop;
            cardCovered = true;
        }
        for (AbstractWidget w : l.extra()) {
            w.setVisible(expanded);
            if (!expanded) {
                continue;
            }
            if (y + ROW > screen.height - 8) {
                x += PAUSE_WIDTH + 8;
                y = buttonsTop;
            }
            place(w, x, y, PAUSE_WIDTH);
            w.setHeight(ROW);
            y += ROW + GAP;
        }
    }

    // ------------------------------------------------------------------ text over the backdrop

    private static void afterExtract(Screen screen, GuiGraphicsExtractor graphics) {
        if (!restyledLayout(screen) || !VanillaSkin.enabled(screen)) {
            return;
        }
        if (screen instanceof TitleScreen) {
            VanillaSkin.run(VanillaSkin.Hook.TITLE_SCREEN, graphics, (out, theme) -> {
                String version = "Minecraft " + SharedConstants.getCurrentVersion().name();
                out.text(version, 6, screen.height - 12, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED),
                        TextShadow.NONE);
            });
        } else if (screen instanceof PauseScreen) {
            VanillaSkin.run(VanillaSkin.Hook.PAUSE_SCREEN, graphics, (out, theme) -> {
                contextLine(out, theme, screen);
                if (cardFits(screen.width) && !cardCovered) {
                    playerCard(graphics, out, theme, columnX(screen.width) + PAUSE_WIDTH + CARD_GAP,
                            pauseTop(screen.height) + 9 + 8);
                }
            });
        }
    }

    /** The player's head, and beside it their name plate and SkyBlock level (round 10, Marc and Lucas). */
    private static void playerCard(GuiGraphicsExtractor graphics, Painter out, Theme theme, int x, int y) {
        int h = 3 * (ROW + GAP) - GAP;
        ContainerLook.panel(out, theme, x, y, CARD_WIDTH, h, true);
        int pad = (h - HEAD) / 2;
        int hx = x + 12;
        out.fillRect(hx - 1, y + pad - 1, HEAD + 2, HEAD + 2, 0, 0xFF05061A);
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            PlayerFaceExtractor.extractRenderState(graphics, client.player.getSkin(), hx, y + pad, HEAD);
        }
        String display = VanillaSkin.settings().get(LevelPlate.DISPLAY);
        boolean skyblock = context.get().onSkyblock();
        float plate = LevelPlate.height(display, skyblock);
        int left = hx + HEAD + 8;
        LevelPlate.draw(out, theme, display, client.getUser().getName(), skyblock, left, y + Math.round((h - plate) / 2),
                x + CARD_WIDTH - 12 - left);
    }

    /**
     * One line above the column (9.2): the server in {@code text_muted}, then {@code ·} and the
     * island in {@code text_secondary} Medium; in singleplayer the world name alone.
     */
    private static void contextLine(Painter out, Theme theme, Screen screen) {
        Minecraft client = Minecraft.getInstance();
        String server = null;
        String place = null;
        GameContext where = context.get();
        if (client.isLocalServer() && client.getSingleplayerServer() != null) {
            place = client.getSingleplayerServer().getWorldData().getLevelName();
        } else {
            ServerData data = client.getCurrentServer();
            if (where.onHypixel()) {
                server = "Hypixel";
            } else if (data != null) {
                server = data.name;
            }
            place = where.island().map(VanillaMenus::islandName).orElse(where.onSkyblock() ? "SkyBlock" : null);
        }
        float y = pauseTop(screen.height);
        float x = columnX(screen.width) + 6; // on the labels' edge, like More
        if (server != null) {
            out.text(server, x, y, TextStyle.BODY, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            x += VanillaSkin.measurer().width(server, TextStyle.BODY);
            if (place != null) {
                String dot = " · ";
                out.text(dot, x, y, TextStyle.BODY, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
                x += VanillaSkin.measurer().width(dot, TextStyle.BODY);
            }
        }
        if (place != null) {
            out.text(place, x, y, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        }
    }

    /** {@code garden} to {@code Garden}, {@code dwarven_mines} to {@code Dwarven Mines}. */
    static String islandName(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.replace('-', '_').split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }

    /**
     * The title screen's copyright link in Oxanium Caption, {@code text_muted}, {@code text} with an
     * underline on hover. Returns {@code false} to let the game draw it.
     */
    public static boolean copyright(AbstractWidget link, GuiGraphicsExtractor graphics) {
        Screen screen = VanillaSkin.currentScreen();
        if (!(screen instanceof TitleScreen) || !restyledLayout(screen)
                || !VanillaSkin.activeOn(VanillaSkin.Hook.TITLE_SCREEN, screen)) {
            return false;
        }
        return VanillaSkin.run(VanillaSkin.Hook.TITLE_SCREEN, graphics, (out, theme) -> {
            String text = link.getMessage().getString();
            boolean hovered = link.isHovered() || link.isFocused();
            int colour = theme.color(hovered ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED);
            out.text(text, link.getX(), link.getY(), TextStyle.CAPTION, colour, TextShadow.NONE);
            if (hovered) {
                out.fillRect(link.getX(), link.getY() + 9, link.getWidth(), 1, 0, Colors.scaleAlpha(colour, 0.6f));
            }
        });
    }

    /** Whether the title screen hides its splash text (section 9.1; a setting, off by default). */
    public static boolean hideSplash(Screen screen) {
        return restyledLayout(screen) && VanillaSkin.enabled() && !VanillaSkin.settings().get(Appearance.TITLE_SPLASH);
    }

    /** Whether the title screen's own version line is replaced by our footer. */
    public static boolean replaceVersion(Screen screen) {
        return restyledLayout(screen) && VanillaSkin.enabled() && !VanillaSkin.failed(VanillaSkin.Hook.TITLE_SCREEN);
    }

    /** The left edge of the rows of the screen's widest list, or {@code null} without a list. */
    static Integer listLeft(Screen screen) {
        Integer best = null;
        int widest = 0;
        for (var child : screen.children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractSelectionList<?> list
                    && list.getRowWidth() > widest) {
                widest = list.getRowWidth();
                best = list.getRowLeft();
            }
        }
        return best;
    }

    /** For the game test: the pause menu's More button, or {@code null}. */
    public static AbstractWidget moreButton(Screen screen) {
        PauseLayout l = LAYOUTS.get(screen);
        return l == null ? null : l.more();
    }

    /** For the game test: what More shows. */
    public static List<AbstractWidget> moreItems(Screen screen) {
        PauseLayout l = LAYOUTS.get(screen);
        return l == null ? List.of() : l.extra();
    }

    /** For the game test: the Mod settings button. */
    public static AbstractWidget settingsButton(Screen screen) {
        PauseLayout l = LAYOUTS.get(screen);
        return l == null ? null : l.settings();
    }

    /** Resets the More expansion (game test). */
    public static void collapse() {
        expanded = false;
    }
}
