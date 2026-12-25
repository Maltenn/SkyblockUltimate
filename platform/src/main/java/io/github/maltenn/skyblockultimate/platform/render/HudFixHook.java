package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.HudFixes.View;
import io.github.maltenn.skyblockultimate.core.render.HudFixRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StatBars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import org.slf4j.LoggerFactory;

/** Client-thread adjustments to vanilla extraction. Never retain a player or a graphics context. */
public final class HudFixHook {
    public interface Crosshair {}
    public interface Hearts {}

    private static HudFixRegistry registry;
    private static boolean failed;
    private static int lastPoints;
    private static String label;

    private HudFixHook() {}

    public static void install(HudFixRegistry service) {
        registry = service;
        service.report(!failed && Crosshair.class.isAssignableFrom(Hud.class)
                && Hearts.class.isAssignableFrom(Hud.class));
    }

    private static void fail(Throwable broken) {
        if (!failed) LoggerFactory.getLogger("skyblockultimate").warn("HUD fixes disabled", broken);
        failed = true;
        if (registry != null) registry.report(false);
    }

    private static View active() {
        if (registry == null || failed) return null;
        View view = registry.current();
        if (view == null) return null;
        Minecraft client = Minecraft.getInstance();
        return client.gameMode == null || client.gameMode.getPlayerMode() == GameType.SPECTATOR
                || client.gui.hud.isHidden() ? null : view;
    }

    private static boolean debug(Minecraft client) {
        return client.debugEntries.isOverlayVisible()
                || client.debugEntries.isCurrentlyEnabled(DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR);
    }

    public static boolean backView() {
        try {
            View view = active();
            if (view == null || !view.back() && !view.front()) return false;
            Minecraft client = Minecraft.getInstance();
            return switch (client.options.getCameraType()) {
                case THIRD_PERSON_BACK -> view.back() && !debug(client);
                case THIRD_PERSON_FRONT -> view.front() && !debug(client);
                default -> false;
            };
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return false;
        }
    }

    // Snap the leading edge in framebuffer pixels. Break half-pixel ties towards the positive axis.
    static float shift(int pixels, int scale, int size, int origin) {
        return ((pixels - size * scale + 1) / 2 - origin * scale) / (float) scale;
    }

    /** The 16-wide progress crop shares its background's origin regardless of fill. */
    public static boolean push(GuiGraphicsExtractor graphics, int x, int y, int width) {
        try {
            View view = active();
            if (view == null || !view.center()) return false;
            Minecraft client = Minecraft.getInstance();
            if (debug(client)) return false;
            var window = client.getWindow();
            int scale = window.getGuiScale();
            float dx = shift(window.getWidth(), scale, width, x);
            // Keep the indicator exactly 16 GUI units below the crosshair's top.
            float dy = shift(window.getHeight(), scale, 15, width == 15 ? y : y - 16);
            if (dx == 0 && dy == 0) return false;
            graphics.pose().pushMatrix().translate(dx, dy);
            return true;
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return false;
        }
    }

    public static int motion(int vanilla, int still, Player player) {
        try {
            View view = active();
            if (view == null) return vanilla;
            if (view.steady()) return still;
            // Compact drawing removed absorption from the vanilla shake threshold.
            if (player != null && view.compact()
                    && Math.ceil(player.getHealth()) + Math.ceil(player.getAbsorptionAmount()) > 4) return still;
            return vanilla;
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return vanilla;
        }
    }

    static String extraHearts(int points) {
        return points <= 0 ? "" : "+" + (points / 2) + (points % 2 == 0 ? "" : ".5");
    }

    /** Replace only the drawing input, before vanilla computes both armour and heart rows. */
    public static float absorption(float amount, GuiGraphicsExtractor graphics) {
        if (!(amount > 0)) return amount;
        try {
            View view = active();
            if (view == null || !view.compact() || StatBars.healthOn()) return amount;
            int points = (int) Math.ceil(amount);
            if (points != lastPoints) {
                label = extraHearts(points);
                lastPoints = points;
            }
            var font = Minecraft.getInstance().font;
            int left = graphics.guiWidth() / 2 - 91 - 4 - font.width(label);
            if (left < 1) return amount;
            graphics.text(font, label, left, graphics.guiHeight() - 39, 0xFFFFD45A, true);
            return 0;
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return amount;
        }
    }
}
