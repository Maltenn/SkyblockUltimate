package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.bossbar.BossBarText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;

/**
 * The boss bar in our palette (design-language.md 9.10): vanilla's position and its native 5 gp
 * height, a {@code bar_track} track with {@code radius_small}, the fill in the bar's own colour
 * mapped onto our palette (pink, purple and blue in the signature gradient with the ambient drift;
 * red, green, yellow and white in the status colours, which never drift), segment notches as 1 gp
 * {@code surface_sunken} gaps. Above the bar, in Oxanium Medium 9 with an outline: the name at the
 * left end and its value at the right end (Marc, round 14), the time of an event or else how full
 * the bar is, with Hypixel's long event names shortened ({@link BossBarText}).
 */
public final class BossBarStyle {
    private static final int WIDTH = 182;
    private static final int HEIGHT = 5;
    private static final int LABEL_GAP = 8;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static PatternCatalog patterns;
    /** The bar drawn last: the game draws each bar and then its name. */
    private static float progress;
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
            int segments = switch (event.getOverlay()) {
                case NOTCHED_6 -> 6;
                case NOTCHED_10 -> 10;
                case NOTCHED_12 -> 12;
                case NOTCHED_20 -> 20;
                default -> 0;
            };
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

    /** Draws a bar's name and value over the bar centred on {@code centerX} and returns {@code true}, or {@code false} for the game. */
    public static boolean name(GuiGraphicsExtractor graphics, Component name, float centerX, int y) {
        if (TabListStyle.open()) {
            return true;
        }
        if (!VanillaStyle.on(VanillaStyle.Area.BOSS_BAR)) {
            return false;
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
