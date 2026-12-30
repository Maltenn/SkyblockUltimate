package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StyledText;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.slf4j.LoggerFactory;

/**
 * The game's floating text in the font of the player's look (Marc, 2026-12-30): names of players and mobs, holograms and
 * text displays. Colors, words and signs our font lacks stay as the server sent them. Render thread only.
 */
public final class FloatingFont {
    /** The hook for text displays is in place. */
    public interface Applied {}

    /** The game draws one letter pixel of floating text this large, in blocks. */
    private static final double PIXEL = 0.025;
    /** The last result for each entity: an unchanged text gives the very same object, so its width and letters are kept. */
    private static final Map<Entity, Kept> KEPT = new WeakHashMap<>();
    private static boolean failed;

    private record Kept(Object original, int pixels, Object shown) {
    }

    private FloatingFont() {
    }

    private static boolean on() {
        return !failed && Minecraft.getInstance() != null && UiFonts.smooth() && !UiFonts.pixelShadow();
    }

    /** A name as it is drawn over its entity. */
    public static Component name(Entity entity, Component text) {
        return text == null || !on() ? text
                : shown(entity, text, 1, pixels -> StyledText.floating(text.getVisualOrderText(), pixels));
    }

    /** A text display: its lines break where the game broke them, only their letters and widths are ours. */
    public static void display(Entity entity, TextDisplayEntityRenderState state, float partialTick) {
        Display.TextDisplay.CachedInfo info = state.cachedInfo;
        if (info == null || !on()) return;
        double size = state.renderState == null ? 1 : Math.abs(state.renderState.transformation().get(partialTick).scale().y());
        state.cachedInfo = shown(entity, info, size, pixels -> {
            Font font = Minecraft.getInstance().font;
            List<Display.TextDisplay.CachedLine> lines = new ArrayList<>(info.lines().size());
            int wide = 0;
            for (Display.TextDisplay.CachedLine line : info.lines()) {
                var ours = StyledText.floating(line.contents(), pixels).getVisualOrderText();
                int width = font.width(ours);
                wide = Math.max(wide, width);
                lines.add(new Display.TextDisplay.CachedLine(ours, width));
            }
            return new Display.TextDisplay.CachedInfo(lines, wide);
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T shown(Entity entity, T original, double size, IntFunction<T> build) {
        try {
            double exact = pixels(entity, size);
            Kept kept = KEPT.get(entity);
            boolean same = kept != null && kept.original == original;
            // A little slack, so that a text at the edge between two sizes is not laid out anew at every step.
            if (same && Math.abs(kept.pixels - exact) < 0.75) return (T) kept.shown;
            int pixels = (int) Math.round(exact);
            T shown = build.apply(pixels);
            KEPT.put(entity, new Kept(original, pixels, shown));
            return shown;
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").error("Floating text keeps the game's font", e);
            return original;
        }
    }

    /** How many screen pixels one letter pixel is there: our font is made for each whole number of them. */
    private static double pixels(Entity entity, double size) {
        Minecraft client = Minecraft.getInstance();
        double focal = client.getWindow().getHeight() / 2.0 / Math.tan(Math.toRadians(client.options.fov().get()) / 2);
        double far = client.player == null ? 8 : Math.sqrt(entity.distanceToSqr(client.player.getEyePosition()));
        return Math.clamp(PIXEL * size * focal / Math.max(0.5, far), 1, 8);
    }

    public static String status() {
        return failed ? "game font, failed" : !on() ? "game font"
                : Applied.class.isAssignableFrom(net.minecraft.client.renderer.entity.DisplayRenderer.TextDisplayRenderer.class)
                ? "our font" : "our font on names, text display hook missing";
    }
}
