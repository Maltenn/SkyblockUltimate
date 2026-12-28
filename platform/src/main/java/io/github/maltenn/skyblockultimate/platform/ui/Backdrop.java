package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What stands behind every full sheet of ours (design-language.md 8): the game's own blur at the
 * player's setting with {@code scrim} over it, or {@code scrim_opaque} when blur is off; then the
 * backdrop's grain, and behind the settings the aurora (7.1) in the margin. The spotlight of round 17 lies
 * over that: the corners go dark and a faint light stands behind the sheet. The HUD cards leave meanwhile
 * ({@link HudHost}). The looks, the styles and the HUD editor show the HUD they change, so they keep
 * their light veil instead.
 */
final class Backdrop {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int DARK = 0x03040E;
    private static final int GLOW = 0x4023285A;
    private static boolean blurBroken;
    private static int failures;

    private Backdrop() {
    }

    /**
     * @param aurora the settings screen only
     * @param blur the screen's own {@code extractBlurredBackground}
     */
    static void draw(HudHost host, Theme theme, GuiGraphicsExtractor graphics, int width, int height,
            boolean aurora, Consumer<GuiGraphicsExtractor> blur) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean blurred = false;
        if (!blurBroken && minecraft.level != null && minecraft.options.menuBackgroundBlurriness().get() > 0) {
            try {
                blur.accept(graphics);
                blurred = true;
            } catch (RuntimeException e) {
                blurBroken = true;
                LOG.warn("Skyblock Ultimate: the menu blur is unavailable, using the opaque scrim", e);
            }
        }
        graphics.fill(0, 0, width, height, theme.color(blurred ? ThemeTokens.SCRIM : ThemeTokens.SCRIM_OPAQUE));
        MinecraftPainter painter = host.painter().begin(graphics);
        try {
            if (aurora) {
                aurora(host, painter, theme, width, height);
            }
            painter.grain(0, 0, width, height, 0, theme.number(ThemeTokens.GRAIN_BACKDROP, 0) / 1000f);
            spotlight(painter, theme, width, height);
        } catch (RuntimeException e) {
            if (failures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the backdrop", e);
            }
        } finally {
            painter.end();
        }
    }

    /** Dark corners and a faint light in the middle: five stretched sprites. */
    private static void spotlight(MinecraftPainter painter, Theme theme, int width, int height) {
        int alpha = Math.clamp(Math.round(theme.number(ThemeTokens.VIGNETTE, 0) * 2.55f), 0, 255);
        if (alpha == 0) {
            return;
        }
        painter.radialLight(width / 2f, height * 0.42f, width * 0.45f, height * 0.6f, GLOW);
        int dark = alpha << 24 | DARK;
        for (int corner = 0; corner < 4; corner++) {
            painter.radialLight((corner & 1) * width, (corner >> 1) * height, width * 0.45f, height * 0.6f, dark);
        }
    }

    /**
     * Two soft glows (blue, violet) in the visible margin around the sheet, on slow Lissajous paths
     * of 23 s and 31 s on the shared ambient clock; still when ambient motion is off.
     */
    private static void aurora(HudHost host, MinecraftPainter painter, Theme theme, int width, int height) {
        double t = host.ambient().running() ? host.ambient().time() : 0;
        float travel = theme.number(ThemeTokens.AURORA_TRAVEL, 0) / 100f * width;
        double pa = Math.max(1, theme.number(ThemeTokens.AURORA_PERIOD_A, 23000));
        double pb = Math.max(1, theme.number(ThemeTokens.AURORA_PERIOD_B, 31000));
        double a = 2 * Math.PI * t / pa;
        double b = 2 * Math.PI * t / pb;
        glow(painter, theme.color(ThemeTokens.AURORA_A), width * 0.18f + travel * (float) Math.sin(a),
                height * 0.08f + travel * 0.6f * (float) Math.sin(2 * a + 1), height * 0.30f);
        glow(painter, theme.color(ThemeTokens.AURORA_B), width * 0.91f + travel * (float) Math.sin(b + 2),
                height * 0.80f + travel * 0.6f * (float) Math.cos(2 * b), height * 0.25f);
    }

    private static void glow(MinecraftPainter painter, int argb, float cx, float cy, float radius) {
        if (argb >>> 24 != 0) {
            painter.shadow(cx - 1, cy - 1, 2, 2, 1, radius, 0, argb);
        }
    }
}
