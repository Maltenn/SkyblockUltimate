package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.core.item.MenuScaleMath;
import io.github.maltenn.skyblockultimate.core.item.MenuScaleRegistry;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/** Client-thread state. Layout, drawing and input share the exact same stored float. */
public final class MenuScaleHook {
    public interface MenuApplied {}
    public interface LayoutApplied {}
    public interface MouseApplied {}
    public interface ExtractorApplied {}
    public interface Scaled {
        float sbu$scale();
        long sbu$version();
        void sbu$layout(float factor, long version);
        int sbu$imageWidth();
        int sbu$imageHeight();
    }

    private static final int[] SIZE = new int[2];
    private static final double[] STACK = new double[4];
    private static final int[] ENTITY = new int[4];
    private static int depth;
    // Fast path only. Never use a global factor to map input for a different screen.
    private static boolean mapped;
    private static boolean menuFailed;
    private static boolean tooltipFailed;
    private static MenuScaleRegistry registry;
    private static PatternCatalog catalog;
    private static String lastTitle;
    private static String lastType;
    private static double lastTooltip = 1;

    private MenuScaleHook() {}

    public static void install(MenuScaleRegistry service, PatternCatalog patterns) {
        registry = service;
        catalog = patterns;
        ClientTickEvents.END_CLIENT_TICK.register(MenuScaleHook::tick);
    }

    public static boolean menusApplied() {
        return !menuFailed && MenuApplied.class.isAssignableFrom(Gui.class)
                && LayoutApplied.class.isAssignableFrom(Minecraft.class)
                && MouseApplied.class.isAssignableFrom(MouseHandler.class)
                && Scaled.class.isAssignableFrom(AbstractContainerScreen.class)
                && ExtractorApplied.class.isAssignableFrom(GuiGraphicsExtractor.class);
    }

    public static boolean tooltipsApplied() {
        return !tooltipFailed && ExtractorApplied.class.isAssignableFrom(GuiGraphicsExtractor.class);
    }

    private static String type(Screen screen) {
        if (screen instanceof InventoryScreen) return "player_inventory";
        String title = screen.getTitle().getString();
        if (!title.equals(lastTitle)) {
            lastType = MenuTypes.recognise(catalog, CleanText.clean(title).strip())
                    .map(MenuTypes.Recognised::type).orElse(null);
            lastTitle = title;
        }
        return lastType;
    }

    public static int[] layout(Screen screen, int w, int h) {
        SIZE[0] = w;
        SIZE[1] = h;
        mapped = false;
        if (!(screen instanceof Scaled scaled) || registry == null) return SIZE;
        try {
            scaled.sbu$layout(1, registry.version());
            if (!menusApplied() || screen instanceof ClientOnlyScreen
                    || screen instanceof CreativeModeInventoryScreen) return SIZE;
            String type = type(screen);
            registry.opened(type);
            float f = (float) registry.menuFactor(type, Minecraft.getInstance().getWindow().getGuiScale(),
                    w, h, scaled.sbu$imageWidth(), scaled.sbu$imageHeight());
            if (f != 1) {
                scaled.sbu$layout(f, registry.version());
                mapped = true;
                SIZE[0] = MenuScaleMath.virtual(w, f);
                SIZE[1] = MenuScaleMath.virtual(h, f);
            }
        } catch (RuntimeException | LinkageError failure) {
            menuFailed = true;
        }
        return SIZE;
    }

    private static void tick(Minecraft client) {
        try {
            Screen screen = client.gui.screen();
            if (screen instanceof Scaled scaled && (scaled.sbu$version() != registry.version()
                    || menuFailed && scaled.sbu$scale() != 1)) {
                var window = client.getWindow();
                // Direct resize bypasses Minecraft.resizeGui's call site.
                int[] size = layout(screen, window.getGuiScaledWidth(), window.getGuiScaledHeight());
                screen.resize(size[0], size[1]);
            }
        } catch (RuntimeException | LinkageError failure) {
            menuFailed = true;
        }
        registry.report(menusApplied(), tooltipsApplied());
    }

    public static float factor(Screen screen) {
        try {
            return !menuFailed && screen instanceof Scaled scaled ? scaled.sbu$scale() : 1;
        } catch (RuntimeException | LinkageError failure) {
            menuFailed = true;
            return 1;
        }
    }

    public static double mouse(double gui) {
        try {
            if (!mapped || menuFailed) return gui;
            float f = factor(Minecraft.getInstance().gui.screen());
            return f == 1 ? gui : MenuScaleMath.toFrame(gui, f);
        } catch (RuntimeException | LinkageError failure) {
            menuFailed = true;
            return gui;
        }
    }

    public static double frame() { return depth == 0 ? 1 : STACK[depth - 1]; }
    public static int width(int vanilla) {
        double f = frame();
        return f == 1 ? vanilla : MenuScaleMath.virtual(vanilla, f);
    }
    public static int height(int vanilla) { return width(vanilla); }

    public static void fail(boolean tooltip) {
        if (tooltip) tooltipFailed = true;
        else menuFailed = true;
    }

    public static boolean push(GuiGraphicsExtractor graphics, double f, boolean tooltip) {
        boolean pushed = false;
        try {
            float ratio = (float) (f / frame());
            graphics.pose().pushMatrix();
            pushed = true;
            graphics.pose().scale(ratio, ratio);
            STACK[depth] = f;
            depth++;
            return true;
        } catch (RuntimeException | LinkageError failure) {
            fail(tooltip);
            if (pushed) restore(graphics, tooltip);
            return false;
        }
    }

    public static void pop(GuiGraphicsExtractor graphics, boolean tooltip) {
        depth--;
        restore(graphics, tooltip);
    }

    private static void restore(GuiGraphicsExtractor graphics, boolean tooltip) {
        try {
            graphics.pose().popMatrix();
        } catch (RuntimeException | LinkageError failure) {
            fail(tooltip);
        }
    }

    public static double tooltip(Font font, List<ClientTooltipComponent> lines, int gap) {
        lastTooltip = 1;
        if (registry == null || tooltipFailed) return 1;
        try {
            var config = registry.current();
            if (config.tooltip() == 1 && !config.fit()) return 1;
            Minecraft client = Minecraft.getInstance();
            boolean container = client.gui.screen() instanceof Scaled
                    && !(client.gui.screen() instanceof CreativeModeInventoryScreen)
                    && !(client.gui.screen() instanceof ClientOnlyScreen);
            if (!container && !config.tooltipEverywhere()) return 1;
            int height = 0;
            if (config.fit()) {
                // Vanilla leaves two trailing units out unless it adds an internal gap.
                height = gap > 0 && gap < lines.size() ? 0 : -2;
                for (int i = 0; i < lines.size(); i++) height += lines.get(i).getHeight(font);
            }
            var window = client.getWindow();
            lastTooltip = registry.tooltipFactor(container, window.getGuiScale(), height, window.getGuiScaledHeight());
        } catch (RuntimeException | LinkageError failure) {
            tooltipFailed = true;
        }
        return lastTooltip;
    }

    public static double lastTooltipFactor() { return lastTooltip; }
    public static int[] lastEntityBounds() { return ENTITY.clone(); }
    public static void entity(int left, int top, int right, int bottom) {
        ENTITY[0] = left;
        ENTITY[1] = top;
        ENTITY[2] = right;
        ENTITY[3] = bottom;
    }
}
