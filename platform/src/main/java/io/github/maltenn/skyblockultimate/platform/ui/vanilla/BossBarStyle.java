package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.bossbar.BossBarText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;

/**
 * The boss bar in our palette (design-language.md 9.10): vanilla's position and its native 5 gp
 * height, a {@code bar_track} track with {@code radius_small}, the fill in the bar's own colour
 * mapped onto our palette (pink, purple and blue in the signature gradient with the ambient drift;
 * red, green, yellow and white in the status colours, which never drift), segment notches as 1 gp
 * {@code surface_sunken} gaps. Above the bar, in Oxanium Medium 9 with an outline: the name at the
 * left end and its value at the right end (Marc, round 14), the time of an event or else how full
 * the bar is, with Hypixel's long event names shortened ({@link BossBarText}). The second design puts
 * both on a taller bar.
 */
public final class BossBarStyle {
    private static final int WIDTH = 182;
    private static final int HEIGHT = 5;
    private static final int LABEL_GAP = 8;
    /** The bar with its words on it, the step to the next one, and the air between the words and its ends. */
    private static final int HEIGHT_INSIDE = 12;
    private static final int STEP_INSIDE = 16;
    private static final int INSET = 5;
    /** The game puts the first bar here and each next one so far below, unless something else sits between. */
    private static final int GAME_TOP = 12;
    private static final int GAME_STEP = 19;
    private static final int DARK = 0xFF10122A;
    private static final int WHITE = 0xFFFFFFFF;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static PatternCatalog patterns;
    /** The bar drawn last: the game draws each bar and then its name. */
    private static float progress;
    /** Whether that bar is part of the server's own HUD ({@link ServerArt}), so its name is the game's to draw too. */
    private static boolean servers;
    private static final Map<String, BossBarText.Shown> SHOWN = new HashMap<>();

    private BossBarStyle() {
    }

    /** Where the event names' patterns live; set once the session is up. */
    public static void setCatalog(PatternCatalog catalog) {
        patterns = catalog;
    }

    /** Draws one bar and returns {@code true}, or {@code false} for the game to draw it. */
    public static boolean bar(GuiGraphicsExtractor graphics, int x, int y, BossEvent event) {
        if (TabListStyle.open()) {
            return true;
        }
        if (!VanillaStyle.on(VanillaStyle.Area.BOSS_BAR)) {
            return false;
        }
        progress = event.getProgress();
        servers = servers(event);
        if (servers) {
            return false;
        }
        if (inside()) {
            return barInside(graphics, x, y, event);
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            float radius = theme.number(ThemeTokens.RADIUS_SMALL, 2);
            painter.strokeRect(x - 1, y - 1, WIDTH + 2, HEIGHT + 2, 1, radius, theme.color(ThemeTokens.PIXEL_OUTLINE));
            painter.fillRect(x, y, WIDTH, HEIGHT, radius, theme.color(ThemeTokens.BAR_TRACK));
            Surfaces.bevel(painter, theme, x, y, WIDTH, HEIGHT, true);
            int filled = Mth.lerpDiscrete(event.getProgress(), 0, WIDTH);
            if (filled > 0) {
                switch (event.getColor()) {
                    case PINK, PURPLE, BLUE -> Surfaces.signatureFill(painter, theme, x, y, filled, HEIGHT, radius);
                    case RED -> painter.fillRect(x, y, filled, HEIGHT, radius, theme.color(ThemeTokens.DANGER));
                    case GREEN -> painter.fillRect(x, y, filled, HEIGHT, radius, theme.color(ThemeTokens.SUCCESS));
                    case YELLOW -> painter.fillRect(x, y, filled, HEIGHT, radius, theme.color(ThemeTokens.WARNING));
                    case WHITE -> painter.fillRect(x, y, filled, HEIGHT, radius, theme.color(ThemeTokens.TEXT_SECONDARY));
                }
                Surfaces.bevel(painter, theme, x, y, filled, HEIGHT, false);
            }
            int segments = segments(event);
            int gap = theme.color(ThemeTokens.SURFACE_SUNKEN);
            for (int i = 1; i < segments; i++) {
                painter.fillRect(x + Math.round(i * WIDTH / (float) segments), y, 1, HEIGHT, 0, gap);
            }
            VanillaStyle.drawn(VanillaStyle.Area.BOSS_BAR);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.BOSS_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /** A bar with signs of the server's font for a name, without any name, or with the server's own picture. */
    private static boolean servers(BossEvent event) {
        if (StatBars.onSkyblock()) {
            return false;
        }
        FormattedCharSequence name = event.getName().getVisualOrderText();
        return ServerArt.in(name) || StyledText.plain(name).isBlank() || ServerArt.replaces(Identifier.withDefaultNamespace(
                "boss_bar/" + event.getColor().getSerializedName() + "_background"));
    }

    private static int segments(BossEvent event) {
        return switch (event.getOverlay()) {
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
            default -> 0;
        };
    }

    private static boolean inside() {
        return "inside".equals(VanillaStyle.choice(VanillaStyle.BOSS_BAR_DESIGN));
    }

    /**
     * Where a taller bar stands for the one the game puts at {@code y}: the first five pixels from the top and
     * each next one closer than the game's, since no name stands between them. A bar the game or another mod
     * put anywhere else covers its own bar and the line of its name.
     */
    static int topInside(int y) {
        int below = y - GAME_TOP;
        return below >= 0 && below % GAME_STEP == 0 ? 5 + below / GAME_STEP * STEP_INSIDE : y - 7;
    }

    /**
     * The bar with its words on it (round 17, "Inside"): 12 px high, the fill darkened so white words read on
     * every colour, wider when its name asks for it; a name longer than the screen ends in dots.
     */
    private static boolean barInside(GuiGraphicsExtractor graphics, int gameX, int gameY, BossEvent event) {
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            BossBarText.Shown shown = shown(StyledText.plain(event.getName().getVisualOrderText()));
            String value = shown.value().isEmpty() ? Math.round(progress * 100) + "%" : shown.value();
            float valueWidth = MEASURE.width(value, TextStyle.MEDIUM);
            int most = Math.max(WIDTH, Math.round(graphics.guiWidth() / Sizes.of(Sizes.BOSS_BARS)) - 16);
            String name = shorten(shown.name(), most - 2 * INSET - LABEL_GAP - valueWidth);
            int width = Math.max(WIDTH, (int) Math.ceil(MEASURE.width(name, TextStyle.MEDIUM) + valueWidth + LABEL_GAP
                    + 2 * INSET));
            width += width % 2;
            int x = gameX + (WIDTH - width) / 2;
            int y = topInside(gameY);
            painter.fillRect(x - 1, y - 1, width + 2, HEIGHT_INSIDE + 2, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            painter.fillRect(x, y, width, HEIGHT_INSIDE, 0, theme.color(ThemeTokens.BAR_TRACK) | 0xFF000000);
            Surfaces.bevel(painter, theme, x, y, width, HEIGHT_INSIDE, true);
            int filled = Mth.lerpDiscrete(event.getProgress(), 0, width);
            if (filled > 0) {
                int colour = 0xFF000000 | theme.color(switch (event.getColor()) {
                    case PINK, PURPLE, BLUE -> ThemeTokens.ACCENT;
                    case RED -> ThemeTokens.DANGER;
                    case GREEN -> ThemeTokens.SUCCESS;
                    case YELLOW -> ThemeTokens.WARNING;
                    case WHITE -> ThemeTokens.TEXT_SECONDARY;
                });
                int upper = Colors.mix(colour, DARK, 0.30f);
                int lower = Colors.mix(colour, DARK, 0.52f);
                int middle = Colors.mix(upper, lower, 0.5f);
                if (Surfaces.pixel(theme)) {
                    painter.fillRect(x, y, filled, HEIGHT_INSIDE, 0, middle);
                } else {
                    painter.fillGradient(x, y, filled, HEIGHT_INSIDE, 0, upper, middle, 0.5f, lower);
                }
                painter.fillRect(x, y, filled, 1, 0, Colors.mix(colour, 0xFFFFFFFF, 0.25f));
                painter.fillRect(x, y + HEIGHT_INSIDE - 1, filled, 1, 0, Colors.mix(colour, DARK, 0.7f));
            }
            int segments = segments(event);
            for (int i = 1; i < segments; i++) {
                painter.fillRect(x + Math.round(i * width / (float) segments), y + 1, 1, HEIGHT_INSIDE - 2, 0,
                        Colors.withAlpha(DARK, 80));
            }
            float textY = y + (HEIGHT_INSIDE - 8) / 2f;
            painter.text(name, x + INSET, textY, TextStyle.MEDIUM, WHITE, TextShadow.SHADOW);
            painter.text(value, x + width - INSET - valueWidth, textY, TextStyle.MEDIUM, WHITE, TextShadow.SHADOW);
            VanillaStyle.drawn(VanillaStyle.Area.BOSS_BAR);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.BOSS_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    static String shorten(String name, float room) {
        if (MEASURE.width(name, TextStyle.MEDIUM) <= room) {
            return name;
        }
        int end = name.length();
        while (end > 1 && MEASURE.width(name.substring(0, end).stripTrailing() + "…", TextStyle.MEDIUM) > room) {
            end--;
        }
        return name.substring(0, end).stripTrailing() + "…";
    }

    /** Draws a bar's name and value over the bar centred on {@code centerX} and returns {@code true}, or {@code false} for the game. */
    public static boolean name(GuiGraphicsExtractor graphics, Component name, float centerX, int y) {
        if (TabListStyle.open()) {
            return true;
        }
        if (!VanillaStyle.on(VanillaStyle.Area.BOSS_BAR)) {
            return false;
        }
        if (servers) {
            return false;
        }
        if (inside()) {
            return true; // on the bar already
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            BossBarText.Shown shown = shown(StyledText.plain(name.getVisualOrderText()));
            String value = shown.value().isEmpty() ? Math.round(progress * 100) + "%" : shown.value();
            int color = VanillaStyle.theme().color(ThemeTokens.TEXT);
            int left = Math.round(centerX - WIDTH / 2f);
            float valueWidth = MEASURE.width(value, TextStyle.MEDIUM);
            float nameWidth = MEASURE.width(shown.name(), TextStyle.MEDIUM);
            if (nameWidth + valueWidth + LABEL_GAP > WIDTH) {
                // A name as long as the bar stays centred, as the game has it, and keeps its own value.
                String text = shown.value().isEmpty() ? shown.name() : shown.name() + "  " + shown.value();
                painter.text(text, Math.round(centerX - MEASURE.width(text, TextStyle.MEDIUM) / 2), y, TextStyle.MEDIUM,
                        color, TextShadow.OUTLINE);
                return true;
            }
            painter.text(shown.name(), left, y, TextStyle.MEDIUM, color, TextShadow.OUTLINE);
            painter.text(value, left + WIDTH - valueWidth, y, TextStyle.MEDIUM, color, TextShadow.OUTLINE);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.BOSS_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /** Two bars alternate every frame, so the last few names are remembered. */
    private static BossBarText.Shown shown(String raw) {
        if (SHOWN.size() > 16) {
            SHOWN.clear();
        }
        return SHOWN.computeIfAbsent(raw, name -> patterns == null ? new BossBarText.Shown(name, "")
                : BossBarText.read(patterns, name));
    }
}
