package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.hud.XpBar;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMover;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Feeds {@link XpBar} into the game's experience bar, and draws the bar carved like health and mana when the
 * player chose {@link VanillaStyle#XP_BAR} "Matching" (round 17). Fill and number change together or not at
 * all: the fill waits until both number reads have been seen once, and the number follows only a
 * bar that was just drawn with our fill (the locator and jump bars leave it alone). A hook that is
 * missing therefore leaves the whole bar vanilla; our own bar then keeps the game's number over it.
 * Client thread only.
 */
public final class XpBarHook {
    /** The top of our bar's outline above the screen's bottom: around the five rows of the game's bar. */
    static final int BAR_TOP = 30;

    private static Supplier<Values> values = () -> null;
    private static boolean shows, draws;
    private static XpBar drawn;
    /** The bar of this frame is ours, with its number: the game draws none. */
    private static boolean ours;

    private XpBarHook() {
    }

    public static void setValues(Supplier<Values> source) {
        values = source;
    }

    /**
     * The whole bar in our style, or {@code false} for the game's.
     *
     * @param progress the game's own progress
     * @param level the game's own level
     */
    public static boolean draw(GuiGraphicsExtractor graphics, float progress, int level) {
        ours = false;
        if (!VanillaStyle.on(VanillaStyle.Area.XP_BAR)) {
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Values current = shows ? values.get() : null;
            XpBar skyblock = current == null ? null : current.get(XpBar.VALUE).orElse(null);
            int number = !shows ? -1 : skyblock != null ? skyblock.level() : level > 0 ? level : -1;
            float top = graphics.guiHeight() - BAR_TOP;
            StatBars.drawXp(painter, graphics.guiWidth() / 2f - 91, top,
                    skyblock == null ? progress : skyblock.progress(), number,
                    besideBars() ? StatBars.numberLine(graphics.guiHeight()) : top + StatBars.NUMBER_DIP);
            ours = shows;
            drawn = null;
            VanillaStyle.drawn(VanillaStyle.Area.XP_BAR);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.XP_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /** Whether the level stands on one line with the numbers of health and mana: only while all three are together. */
    private static boolean besideBars() {
        return StatBars.healthOn() && StatBars.manaOn() && !VanillaMover.moved(VanillaElement.EXPERIENCE_BAR)
                && !VanillaMover.moved(VanillaElement.HEALTH_AND_FOOD);
    }

    public static float fill(float vanilla) {
        ours = false;
        Values current = shows && draws ? values.get() : null;
        drawn = current == null ? null : current.get(XpBar.VALUE).orElse(null);
        return drawn == null ? vanilla : drawn.progress();
    }

    /** The read that decides whether a number shows at all. */
    public static int shows(int vanilla) {
        shows = true;
        if (ours) {
            ours = false;
            return 0;
        }
        return drawn == null ? vanilla : drawn.level();
    }

    /** The read that is drawn, the last of the frame. */
    public static int draws(int vanilla) {
        draws = true;
        XpBar bar = drawn;
        drawn = null;
        return bar == null ? vanilla : bar.level();
    }
}
