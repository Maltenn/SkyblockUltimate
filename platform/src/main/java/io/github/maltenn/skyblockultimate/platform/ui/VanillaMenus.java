package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.lang.ref.WeakReference;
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
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.reporting.DraftIconButton;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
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
 * <p>Title (round 15): our name in block letters over our hub art, then one left column: Hypixel (the
 * hero button, joins at once), Singleplayer, Multiplayer, and Options beside the small buttons. With
 * the Hypixel button switched off, Multiplayer is the hero again. Before round 15: Options and Quit
 * side by side with language and accessibility beside them; splash text and Realms hidden unless
 * switched on; a footer with the version and the mod name. Pause: the name plate with the SkyBlock level (round 9), a context line, then Back to
 * game (primary), Options, Mod settings, a gap and Disconnect, left-aligned at x = 24 over a darker
 * rail, and a quiet More that expands in place to every other action.
 */
public final class VanillaMenus {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private static final int PAUSE_WIDTH = 160;
    /** The player's card beside the column (round 10): as tall as the three buttons it stands next to. */
    private static final int CARD_WIDTH = 200;
    private static final int CARD_GAP = 14;
    private static final int HEAD = 48;
    /** The name of the mod over the profile, small (Marc, round 16: "Profile first"). */
    private static final int CARD_WORD_W = 92;
    private static final int TITLE_WIDTH = 200;
    private static final int HERO_ROW = 28;
    private static final int QUIT_WIDTH = 36;
    /** Our own hub art (docs/design/overhaul/mocks, a stand-in until the artist's) and our name in block letters. */
    private static final Identifier HUB = Identifier.fromNamespaceAndPath("skyblockultimate", "textures/gui/title/hub.png");
    /** One picture a color set, from tools/ui/logo_colors.py. */
    private static final Map<String, Identifier> WORDS = Themes.ACCENTS.stream().collect(java.util.stream.Collectors.toMap(
            Themes.Accent::name, set -> Identifier.fromNamespaceAndPath("skyblockultimate", "textures/gui/title/word"
                    + (set == Themes.DEFAULT_ACCENT ? "" : "_" + set.name()) + ".png")));
    private static final float WORD_RATIO = 237f / 1024f;
    private static final Map<Screen, WeakReference<Button>> JOIN = new WeakHashMap<>();
    private static final int DONE_WIDTH = 200;
    /** How wide the game draws the advancements window and the social tabs. */
    private static final int ADVANCEMENTS_WIDTH = 252;
    private static final int SOCIAL_WIDTH = 220;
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
                } else if (screen instanceof AbstractSignEditScreen) {
                    widenDone(screen);
                    return;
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
        int x = titleX(width);
        int y = titleTop(height);
        VanillaSkin.setShortLabel(options, "Options");
        VanillaSkin.setShortLabel(quit, "Quit");
        if (copyright != null) {
            int cw = (int) Math.ceil(VanillaSkin.measurer().width(copyright.getMessage().getString(), TextStyle.CAPTION));
            copyright.setWidth(cw);
            copyright.setPosition(width - cw - 6, height - 12);
        }
        boolean showRealms = realms != null && VanillaSkin.settings().get(Appearance.TITLE_REALMS);
        if (realms != null) {
            realms.setVisible(showRealms);
        }
        Button join = null;
        if (VanillaSkin.settings().get(Appearance.TITLE_HYPIXEL)) {
            join = Button.builder(Component.literal("Hypixel"), _ -> HypixelJoin.join(screen))
                    .bounds(x, y, TITLE_WIDTH, HERO_ROW).build();
            widgets.add(join);
            JOIN.put(screen, new WeakReference<>(join));
            HypixelJoin.ask();
            ScreenEvents.remove(screen).register(_ -> HypixelJoin.close());
        }
        String design = VanillaSkin.settings().get(Appearance.TITLE_BUTTONS);
        if (!design.equals("column")) {
            List<AbstractWidget> small = new ArrayList<>();
            for (AbstractWidget w : new AbstractWidget[] {language, accessibility, friends}) {
                if (w != null) {
                    small.add(w);
                }
            }
            AbstractWidget shownRealms = showRealms ? realms : null;
            if (design.equals("words")) {
                titleWords(screen, inOrder(join, single, multi, shownRealms, options, quit), others, small, width, height);
                TITLES.put(screen, new Title("words", wordsTop(height, 6)));
                return;
            }
            List<AbstractWidget> second = new ArrayList<>(others);
            if (shownRealms != null) {
                second.addFirst(shownRealms);
            }
            second.addAll(small);
            if (titleRow(inOrder(single, multi, join, options, quit), join != null ? join : multi, second, width, height)) {
                TITLES.put(screen, new Title("row", rowWordTop(height)));
                return;
            }
        }
        TITLES.put(screen, new Title("column", y));
        if (join != null) {
            VanillaSkin.setRole(join, VanillaSkin.Role.HERO_LARGE);
            VanillaSkin.setLeftAligned(join, true);
            y += HERO_ROW + GAP;
        } else if (multi != null) {
            VanillaSkin.setRole(multi, VanillaSkin.Role.HERO);
        }
        place(single, x, y, TITLE_WIDTH);
        VanillaSkin.setLeftAligned(single, true);
        y += ROW + GAP;
        if (multi != null) {
            int beside = friends == null ? 0 : friends.getWidth() + GAP;
            place(multi, x, y, TITLE_WIDTH - beside);
            VanillaSkin.setLeftAligned(multi, true);
            if (friends != null) {
                friends.setPosition(x + TITLE_WIDTH - friends.getWidth(), y); // in the column, on its right edge
            }
            y += ROW + GAP;
        }
        if (showRealms) {
            place(realms, x, y, TITLE_WIDTH);
            y += ROW + GAP;
        }
        VanillaSkin.setLeftAligned(options, true);
        // "Quit" is ours and short; other languages have the game's longer words, which would scroll in that little room.
        int quitWidth = Math.clamp((int) Math.ceil(VanillaSkin.labelWidth(quit)) + 10, QUIT_WIDTH, 80);
        int right = x + TITLE_WIDTH - quitWidth;
        place(quit, right, y, quitWidth);
        for (AbstractWidget small : new AbstractWidget[] {accessibility, language}) {
            if (small != null) {
                right -= small.getWidth() + GAP;
                small.setPosition(right, y);
            }
        }
        place(options, x, y, right - GAP - x);
        y += ROW + GAP;
        for (AbstractWidget other : others) {
            int w = Math.min(other.getWidth(), TITLE_WIDTH);
            place(other, x, y, w);
            y += other.getHeight() + GAP;
        }
    }

    /** Which design a title screen was laid out in, and where the buttons begin under our name. */
    private record Title(String design, int top) {
    }

    private static final Map<Screen, Title> TITLES = new WeakHashMap<>();
    /** The bottom row: its height, the hero's, the gap, and the room under it for the footer. */
    private static final int BAR = 30;
    private static final int BAR_HERO = 40;
    private static final int BAR_GAP = 6;
    private static final int BAR_FOOT = 22;
    private static final float BAR_HERO_SHARE = 1.7f;
    /** The words: a row's height and the room after its longest word. */
    private static final int WORD_ROW = 23;
    private static final int WORD_GAP = 1;
    private static final int OTHER_WIDTH = 98;

    private static List<AbstractWidget> inOrder(AbstractWidget... widgets) {
        List<AbstractWidget> out = new ArrayList<>();
        for (AbstractWidget w : widgets) {
            if (w != null) {
                out.add(w);
            }
        }
        return out;
    }

    /**
     * The main buttons side by side along the bottom, everything else small above them on the right.
     *
     * @return {@code false}, with nothing moved, when the words of this language have no room beside each other
     */
    private static boolean titleRow(List<AbstractWidget> main, AbstractWidget hero, List<AbstractWidget> second, int width,
            int height) {
        float[] words = new float[main.size()];
        for (int i = 0; i < words.length; i++) {
            words[i] = VanillaSkin.labelWidth(main.get(i),
                    VanillaSkin.labelStyle(main.get(i) == hero ? VanillaSkin.Role.HERO_LARGE : null));
        }
        int[] widths = barWidths(width - 2 * titleX(width), words, main.indexOf(hero));
        if (widths == null) {
            return false;
        }
        int x = titleX(width);
        int foot = height - BAR_FOOT;
        for (int i = 0; i < widths.length; i++) {
            AbstractWidget w = main.get(i);
            int h = w == hero ? BAR_HERO : BAR;
            place(w, x, foot - h, widths[i]);
            w.setHeight(h);
            x += widths[i] + BAR_GAP;
        }
        if (hero != null) {
            VanillaSkin.setRole(hero, VanillaSkin.Role.HERO_LARGE);
        }
        int right = width - titleX(width);
        int y = foot - BAR_HERO - BAR_GAP - ROW;
        int at = right;
        for (AbstractWidget w : second.reversed()) {
            int wide = Math.min(w.getWidth(), OTHER_WIDTH);
            if (at - wide < titleX(width) && at < right) {
                at = right;
                y -= ROW + GAP;
            }
            place(w, at - wide, y + (ROW - w.getHeight()) / 2, wide);
            at -= wide + GAP;
        }
        return true;
    }

    /**
     * How wide each button of the bottom row is: the hero 1.7 times the others, or, where a word would not fit so, as
     * wide as its word and an equal share of the rest. {@code null} when even that is too little.
     */
    static int[] barWidths(int room, float[] words, int hero) {
        int n = words.length;
        float left = room - BAR_GAP * (n - 1);
        float unit = left / (n - 1 + (hero < 0 ? 1 : BAR_HERO_SHARE));
        float sum = 0;
        boolean even = true;
        for (int i = 0; i < n; i++) {
            sum += words[i];
            even &= words[i] + 12 <= (i == hero ? BAR_HERO_SHARE : 1) * unit;
        }
        float spare = (left - sum) / n;
        if (!even && spare < 5) {
            return null;
        }
        int[] out = new int[n];
        float at = 0;
        for (int i = 0; i < n; i++) {
            float to = at + (even ? (i == hero ? BAR_HERO_SHARE : 1) * unit : words[i] + spare);
            out[i] = Math.round(to) - Math.round(at);
            at = to;
        }
        return out;
    }

    /** The bottom row's name stands at the top left, over the free middle of the screen. */
    static int rowWordTop(int height) {
        return Math.max(40, Math.round(height * 0.36f));
    }

    /** Where the words begin: a third down, higher when the rows and the small buttons would not fit. */
    static int wordsTop(int height, int rows) {
        int all = rows * (WORD_ROW + WORD_GAP) + 2 * GAP + ROW;
        return Math.max(4, Math.min(Math.round(height * 0.33f), height - all - 18));
    }

    /** The buttons as large words under each other, with those of other mods; pictures stay small buttons below. */
    private static void titleWords(Screen screen, List<AbstractWidget> main, List<AbstractWidget> others,
            List<AbstractWidget> pictures, int width, int height) {
        int left = titleX(width);
        int top = wordsTop(height, 6);
        int x = left;
        int y = top;
        int widest = 0;
        List<AbstractWidget> words = new ArrayList<>(main);
        List<AbstractWidget> small = new ArrayList<>(pictures);
        for (AbstractWidget other : others) {
            // A picture, or words of its own colour or length: it keeps its face.
            boolean word = !(other instanceof SpriteIconButton) && other.getWidth() > 30
                    && !VanillaSkin.hasOwnColour(other.getMessage()) && !other.getMessage().getString().isBlank()
                    && VanillaSkin.labelWidth(other, VanillaSkin.WORDS) <= TITLE_WIDTH;
            (word ? words : small).add(other);
        }
        int foot = height - 18 - ROW - GAP;
        boolean first = true;
        for (AbstractWidget w : words) {
            if (y + WORD_ROW > foot && y > top) { // more buttons than rows: a second column
                x += widest + 28;
                y = top;
                widest = 0;
            }
            int wide = (int) Math.ceil(VanillaSkin.labelWidth(w, VanillaSkin.WORDS)) + VanillaSkin.WORD_STEP + 4;
            VanillaSkin.setRole(w, first ? VanillaSkin.Role.WORD_FIRST : VanillaSkin.Role.WORD);
            first = false;
            place(w, x, y, wide);
            w.setHeight(WORD_ROW);
            widest = Math.max(widest, wide);
            y += WORD_ROW + WORD_GAP;
        }
        x = left;
        y = Math.min(height - 18 - ROW, top + Math.max(1, Math.min(words.size(), (foot - top) / (WORD_ROW + WORD_GAP)))
                * (WORD_ROW + WORD_GAP) + 2 * GAP);
        for (AbstractWidget w : small) {
            int wide = Math.min(w.getWidth(), OTHER_WIDTH);
            place(w, x, y, wide);
            x += wide + GAP;
        }
    }

    /** The left edge of the title column: 7.5 % in, but never so far that the column leaves the screen. */
    static int titleX(int width) {
        return Math.max(4, Math.min(Math.round(width * 0.075f), width - TITLE_WIDTH - 28));
    }

    /** The top of the title column: 42 % down, higher when the rows would not fit. */
    static int titleTop(int height) {
        int rows = HERO_ROW + 3 * (ROW + GAP);
        return Math.max(4, Math.min(Math.round(height * 0.42f), height - rows - 20));
    }

    /**
     * Our name above the column, as wide as the art allows: 45 % of the screen, less when the space
     * over the column is low. Returns {x, y, width, height}.
     */
    static int[] titleWord(int width, int height) {
        return titleWord(width, height, titleTop(height));
    }

    static int[] titleWord(int width, int height, int top) {
        int x = titleX(width);
        int w = Math.min(Math.round(width * 0.45f), 300);
        int h = Math.round(w * WORD_RATIO);
        int most = Math.max(10, top - 20);
        if (h > most) {
            h = most;
            w = Math.round(h / WORD_RATIO);
        }
        return new int[] {x, Math.max(6, (top - h) / 2 + 2), w, h};
    }

    /** Whether the game's own logo is hidden because ours is drawn. */
    public static boolean hideLogo(Screen screen) {
        return restyledLayout(screen) && VanillaSkin.activeOn(VanillaSkin.Hook.TITLE_SCREEN, screen);
    }

    private static Identifier word(Theme theme) {
        return WORDS.get(Themes.wornBy(theme).name());
    }

    /** Our hub art, filling the screen like a cover picture, the tower kept in view. */
    private static void hub(GuiGraphicsExtractor graphics, int w, int h) {
        float screen = w / (float) h;
        float art = 640f / 360f;
        float u = Math.min(1, screen / art);
        float v = Math.min(1, art / screen);
        float left = (1 - u) * 0.62f;
        float top = (1 - v) * 0.5f;
        graphics.blit(HUB, 0, 0, w, h, left, left + u, top, top + v);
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
        return VanillaSkin.run(VanillaSkin.Hook.TITLE_SCREEN, graphics, (out, theme) -> titleBackdrop(graphics, out, theme,
                screen.width, screen.height, TITLES.getOrDefault(screen, new Title("column", titleTop(screen.height)))));
    }

    private static void titleBackdrop(GuiGraphicsExtractor graphics, Painter out, Theme theme, int w, int h, Title title) {
        int scrim = theme.color(ThemeTokens.SCRIM);
        hub(graphics, w, h);
        boolean row = title.design().equals("row");
        // Dark behind the column so its text reads, clear from the middle on; under a bottom row dark along the
        // foot, and only a little behind our name.
        int solid = row ? 0 : Math.round(w * 0.3f);
        float fades = row ? 0.45f : 0.24f;
        int dark = row ? 170 : 225;
        out.fillRect(0, 0, solid, h, 0, Colors.withAlpha(scrim, dark));
        int steps = Surfaces.pixel(theme) ? 12 : 24; // the pixel look steps where the lit one fades
        for (int i = 0; i < steps; i++) {
            int from = solid + Math.round(w * fades * i / steps);
            int to = solid + Math.round(w * fades * (i + 1) / steps);
            float ease = 1 - (i + 0.5f) / steps;
            out.fillRect(from, 0, to - from, h, 0, Colors.withAlpha(scrim, Math.round(dark * ease * ease * (3 - 2 * ease))));
        }
        if (row) {
            int from = Math.round(h * 0.5f);
            int to = Math.round(h * 0.86f);
            out.fillGradient(0, from, w, to - from, 0, Colors.withAlpha(scrim, 0), Colors.withAlpha(scrim, 120), 0.5f,
                    Colors.withAlpha(scrim, 225));
            out.fillRect(0, to, w, h - to, 0, Colors.withAlpha(scrim, 225));
        }
        aurora(out, theme, w, h);
        int[] word = titleWord(w, h, title.top());
        graphics.blit(word(theme), word[0], word[1], word[0] + word[2], word[1] + word[3], 0, 1, 0, 1);
        out.grain(0, 0, w, h, 0, theme.number(ThemeTokens.GRAIN_BACKDROP, 0) / 1000f);
        int fade = Colors.withAlpha(scrim, 179);
        if (Surfaces.pixel(theme)) {
            for (int i = 0; i < 4; i++) {
                out.fillRect(0, h - 24 + 6 * i, w, 6, 0, Colors.withAlpha(scrim, 179 * (i + 1) / 4));
            }
            return;
        }
        out.fillGradient(0, h - 24, w, 24, 0, fade & 0x00FFFFFF, Colors.withAlpha(scrim, 110), 0.5f, fade);
    }

    /** The title screen in one of its designs, {@code w} by {@code h} at 0, 0, for the setup tour. */
    public static void titleSample(GuiGraphicsExtractor graphics, Painter out, Theme theme, String design, int w, int h) {
        int x = titleX(w);
        switch (design) {
            case "words" -> {
                int y = wordsTop(h, 6);
                titleBackdrop(graphics, out, theme, w, h, new Title(design, y));
                String[] words = {"Hypixel", "Singleplayer", "Multiplayer", "Options", "Quit"};
                for (int i = 0; i < words.length; i++) {
                    // The first one is lit, as while the pointer is on none of them.
                    if (i == 0) {
                        out.fillRect(x, y + (WORD_ROW - 7) / 2f, 7, 7, 0, theme.color(ThemeTokens.ACCENT));
                    }
                    out.text(words[i], x + (i == 0 ? VanillaSkin.WORD_STEP : 0),
                            y + (WORD_ROW - VanillaSkin.WORDS.size()) / 2f, VanillaSkin.WORDS,
                            theme.color(i == 0 ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
                    y += WORD_ROW + WORD_GAP;
                }
            }
            case "row" -> {
                titleBackdrop(graphics, out, theme, w, h, new Title(design, rowWordTop(h)));
                String[] words = {"Singleplayer", "Multiplayer", "Hypixel", "Options", "Quit"};
                float[] wide = new float[words.length];
                for (int i = 0; i < words.length; i++) {
                    wide[i] = VanillaSkin.measurer().width(words[i], sampleStyle(i == 2));
                }
                int[] widths = barWidths(w - 2 * x, wide, 2);
                for (int i = 0; widths != null && i < words.length; i++) {
                    int tall = i == 2 ? BAR_HERO : BAR;
                    sampleButton(out, theme, words[i], x, h - BAR_FOOT - tall, widths[i], tall, i == 2, false);
                    x += widths[i] + BAR_GAP;
                }
            }
            default -> {
                int y = titleTop(h);
                titleBackdrop(graphics, out, theme, w, h, new Title("column", y));
                sampleButton(out, theme, "Hypixel", x, y, TITLE_WIDTH, HERO_ROW, true, true);
                y += HERO_ROW + GAP;
                sampleButton(out, theme, "Singleplayer", x, y, TITLE_WIDTH, ROW, false, true);
                y += ROW + GAP;
                sampleButton(out, theme, "Multiplayer", x, y, TITLE_WIDTH, ROW, false, true);
                y += ROW + GAP;
                sampleButton(out, theme, "Options", x, y, TITLE_WIDTH - QUIT_WIDTH - GAP, ROW, false, true);
                sampleButton(out, theme, "Quit", x + TITLE_WIDTH - QUIT_WIDTH, y, QUIT_WIDTH, ROW, false, false);
            }
        }
    }

    private static TextStyle sampleStyle(boolean hero) {
        return hero ? VanillaSkin.labelStyle(VanillaSkin.Role.HERO_LARGE) : TextStyle.MEDIUM;
    }

    private static void sampleButton(Painter out, Theme theme, String label, int x, int y, int w, int h, boolean hero,
            boolean left) {
        Surfaces.control(out, theme, hero ? Surfaces.Kind.ACCENT : Surfaces.Kind.RAISED, x, y, w, h, Surfaces.BUTTON_DEPTH, 0,
                theme.color(hero ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_RAISED));
        TextStyle style = sampleStyle(hero);
        float at = left ? x + 6 : x + (w - VanillaSkin.measurer().width(label, style)) / 2;
        float top = hero ? y + h / 2f + style.size() * 0.37f - VanillaSkin.measurer().baseline(style) - 0.5f : y + (h - 10) / 2;
        out.text(label, Math.round(at), Math.round(top), style,
                theme.color(hero ? ThemeTokens.TEXT_ON_ACCENT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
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
        for (AbstractWidget w : List.of(back, options, settings, disconnect)) {
            VanillaSkin.setLeftAligned(w, true);
        }
        // The game's own small actions show as a row of pictures (Marc, round 14); More holds the rest.
        List<AbstractWidget> icons = new ArrayList<>();
        for (AbstractWidget w : List.copyOf(extra)) {
            MenuIcon icon = MenuIcon.of(w instanceof net.minecraft.client.gui.components.FriendsButton ? "gui.friends.open" : key(w));
            if (icon != null) {
                if (w instanceof SpriteIconButton sprite) {
                    sprite.setDisplayState(SpriteIconButton.DisplayState.TEXT_ONLY); // our picture, not its own
                }
                VanillaSkin.setIcon(w, icon);
                icons.add(w);
                extra.remove(w);
            }
        }
        VanillaSkin.setIcon(more, MenuIcon.MORE);
        PauseLayout layout = new PauseLayout(back, options, settings, disconnect, more, icons, extra);
        LAYOUTS.put(screen, layout);
        for (AbstractWidget w : extra) {
            VanillaSkin.setLeftAligned(w, true);
            switch (key(w)) { // written like the column above it
                case "menu.sendFeedback" -> VanillaSkin.setShortLabel(w, "Give feedback");
                case "options.worldOptions.button" -> VanillaSkin.setShortLabel(w, "World options");
                default -> { }
            }
            if (w instanceof SpriteIconButton icon && !(w instanceof DraftIconButton)) {
                icon.setDisplayState(SpriteIconButton.DisplayState.TEXT_ONLY);
            }
        }
        arrangePause(screen, more);
    }

    private record PauseLayout(AbstractWidget back, AbstractWidget options, AbstractWidget settings,
            AbstractWidget disconnect, AbstractWidget more, List<AbstractWidget> icons, List<AbstractWidget> extra) {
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
        List<AbstractWidget> row = new ArrayList<>(l.icons());
        l.more().setVisible(!l.extra().isEmpty());
        if (!l.extra().isEmpty()) {
            row.add(l.more());
        }
        for (int i = 0; i < row.size(); i++) {
            int from = left + Math.round(i * (PAUSE_WIDTH + GAP) / (float) row.size());
            int to = left + Math.round((i + 1) * (PAUSE_WIDTH + GAP) / (float) row.size()) - GAP;
            place(row.get(i), from, y, to - from);
            row.get(i).setHeight(ROW);
        }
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
                WeakReference<Button> shown = JOIN.get(screen);
                Button join = shown == null ? null : shown.get();
                HypixelJoin.tick();
                if (join != null && HypixelJoin.ping().isPresent()) {
                    String ms = HypixelJoin.ping().getAsLong() + " ms";
                    float wide = VanillaSkin.measurer().width(ms, TextStyle.CAPTION);
                    VanillaSkin.Role role = VanillaSkin.role(join);
                    float word = VanillaSkin.labelWidth(join, VanillaSkin.labelStyle(role));
                    boolean plain = role != null && role.word();
                    if (role == VanillaSkin.Role.HERO_LARGE && (join.getWidth() - word) / 2 < wide + 18) {
                        return; // no room beside its centred word
                    }
                    float x = plain ? join.getX() + word + VanillaSkin.WORD_STEP + 16 : join.getRight() - 8 - wide;
                    int ink = theme.color(plain ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_ON_ACCENT);
                    out.text(ms, x, join.getY() + (join.getHeight() - 9) / 2f + 1, TextStyle.CAPTION, ink, TextShadow.NONE);
                    out.fillRect(x - 7, join.getY() + join.getHeight() / 2f - 1.5f, 4, 4, 0, theme.color(ThemeTokens.SUCCESS));
                }
            });
        } else if (screen instanceof PauseScreen) {
            VanillaSkin.run(VanillaSkin.Hook.PAUSE_SCREEN, graphics, (out, theme) -> {
                contextLine(out, theme, screen);
                if (cardFits(screen.width) && !cardCovered) {
                    playerCard(graphics, out, theme, columnX(screen.width) + PAUSE_WIDTH + CARD_GAP,
                            pauseTop(screen.height) + 9 + 8, context.get().onSkyblock());
                }
            });
        }
    }

    /** The size of {@link #sample}. */
    public static final int SAMPLE_WIDTH = PAUSE_WIDTH + CARD_GAP + CARD_WIDTH;
    public static final int SAMPLE_HEIGHT = 3 * (ROW + GAP) + 12 + ROW;

    /** The pause menu as it looks on SkyBlock, for the setup tour: the column and the player's card, at 0, 0. */
    public static void sample(GuiGraphicsExtractor graphics, Painter out, Theme theme) {
        String[] labels = {"Back to game", "Options", "Mod settings", "Disconnect"};
        for (int i = 0; i < labels.length; i++) {
            int y = i * (ROW + GAP) + (i == 3 ? 12 - GAP : 0);
            Surfaces.control(out, theme, i == 0 ? Surfaces.Kind.ACCENT : Surfaces.Kind.RAISED, 0, y, PAUSE_WIDTH, ROW,
                    Surfaces.BUTTON_DEPTH, 0, theme.color(i == 0 ? ThemeTokens.ACCENT : ThemeTokens.SURFACE_RAISED));
            out.text(labels[i], 8, y + 5, TextStyle.MEDIUM,
                    theme.color(i == 0 ? ThemeTokens.TEXT_ON_ACCENT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        }
        playerCard(graphics, out, theme, PAUSE_WIDTH + CARD_GAP, 0, true);
    }

    /** The player's head, and beside it their name plate and SkyBlock level (round 10, Marc and Lucas). */
    private static void playerCard(GuiGraphicsExtractor graphics, Painter out, Theme theme, int x, int y, boolean skyblock) {
        // As tall as the column from Back to game to Disconnect, so both stand even.
        int h = 3 * (ROW + GAP) + 12 - GAP + ROW;
        ContainerLook.panel(out, theme, x, y, CARD_WIDTH, h, true);
        int wordH = Math.round(CARD_WORD_W * WORD_RATIO);
        int wordX = x + (CARD_WIDTH - CARD_WORD_W) / 2;
        graphics.blit(word(theme), wordX, y + 7, wordX + CARD_WORD_W, y + 7 + wordH, 0, 1, 0, 1);
        int line = y + 7 + wordH + 5;
        out.fillRect(x + 10, line, CARD_WIDTH - 20, 1, 0, 0x20FFFFFF);
        int pad = line - y + 1 + (h - (line - y) - 1 - HEAD) / 2;
        int hx = x + 10;
        out.fillRect(hx - 1, y + pad - 1, HEAD + 2, HEAD + 2, 0, 0xFF05061A);
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            PlayerFaceExtractor.extractRenderState(graphics, client.player.getSkin(), hx, y + pad, HEAD);
        }
        String display = VanillaSkin.settings().get(LevelPlate.DISPLAY);
        float plate = LevelPlate.height(display, skyblock);
        int left = hx + HEAD + 8;
        String progress = LevelPlate.progress(display, skyblock);
        float block = plate + (progress.isEmpty() ? 0 : 11);
        float top = Math.round(y + pad + (HEAD - block) / 2);
        LevelPlate.draw(out, theme, display, client.getUser().getName(), skyblock, left, top, x + CARD_WIDTH - 10 - left);
        if (!progress.isEmpty()) {
            out.text(progress, left + 1, top + plate + 3, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY),
                    TextShadow.SHADOW);
        }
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

    /** An island as players know it, from Hypixel's own mode: {@code combat_3} is The End. */
    static String islandName(String mode) {
        String id = Islands.id(mode);
        switch (id) {
            case "spiders_den": return "Spider's Den";
            case "jerrys_workshop": return "Jerry's Workshop";
            case "kuudras_hollow": return "Kuudra's Hollow";
            default: break;
        }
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

    /** A sign's Done as wide as every other Done. */
    private static void widenDone(Screen screen) {
        for (var child : screen.children()) {
            if (child instanceof Button done && done.getWidth() < DONE_WIDTH) {
                place(done, (screen.width - DONE_WIDTH) / 2, done.getY(), DONE_WIDTH);
            }
        }
    }

    /** Whether a sign is open: in every look its Done stands where the hotbar and the hearts are. */
    static boolean coversHotbar() {
        return VanillaSkin.currentScreen() instanceof AbstractSignEditScreen;
    }

    /**
     * Where a page's title starts: at the left edge of what the page shows, so going from Options to
     * Video Settings and Language keeps it in place. {@code null} for a question or a message, centred.
     */
    static Integer titleLeft(Screen screen) {
        if (screen instanceof AdvancementsScreen) {
            return (screen.width - ADVANCEMENTS_WIDTH) / 2;
        }
        if (screen instanceof SocialInteractionsScreen) {
            return (screen.width - SOCIAL_WIDTH) / 2;
        }
        if (!(screen instanceof OptionsScreen || screen instanceof WorldOptionsScreen
                || screen instanceof CreditsAndAttributionScreen)) {
            return listLeft(screen);
        }
        Integer left = null;
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget && !(widget instanceof AbstractStringWidget)
                    && !(widget instanceof AbstractContainerWidget) // a scrolling page is wider than what stands in it
                    && (left == null || widget.getX() < left)) {
                left = widget.getX();
            }
        }
        return left;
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
