package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.core.text.ChatMotionRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import net.minecraft.client.gui.ActiveTextCollector.Parameters;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;

/** One client chat. Capture clicks use the last painted transform, even between frames. */
public final class ChatMotionHook {
    private static ChatMotionRegistry motion;
    private static boolean arriving;
    private static float shift;
    private static float painted;
    private static int bottom;
    private static int right;
    private static ScreenRectangle screen = ScreenRectangle.empty();

    private ChatMotionHook() {}

    /** Last offset in local chat pixels, for the client game test. */
    public static float drawnOffset() {
        return painted;
    }

    public static void install(ChatMotionRegistry registry) {
        motion = registry;
        reset();
    }

    public static void reset() {
        arriving = false;
        shift = 0;
        painted = 0;
        if (motion != null) motion.reset();
    }

    /** Before ChatStyle can replace a repeat. Its refresh cancels this arrival. */
    public static void beginArrival() {
        arriving = true;
    }

    public static void finishArrival(int tick, int rows, int scroll) {
        if (scroll != 0 || ChatPeekHook.open()) reset();
        if (arriving && motion != null) motion.arrive(tick, rows);
        arriving = false;
    }

    public static float sample(int scroll) {
        if (scroll != 0 || ChatPeekHook.open()) reset();
        shift = 0;
        painted = 0;
        return motion == null ? 0 : motion.lines();
    }

    public static void frame(float offset, int guiWidth, int height, float scale, int width) {
        shift = offset;
        if (screen.width() != guiWidth || screen.height() != height) screen = new ScreenRectangle(0, 0, guiWidth, height);
        bottom = (int) ((height - 40) / scale);
        right = (int) (width / scale) + 4;
    }

    public static Parameters draw(Parameters text) {
        painted = shift;
        return transform(text, painted);
    }

    public static Parameters hit(Parameters text) {
        return transform(text, painted);
    }

    private static Parameters transform(Parameters text, float shift) {
        if (shift == 0) return text;
        // Clip in the original chat pose, then move only the glyphs. Text clips are not cut to the window by
        // the game, and one reaching outside it (chat lifted above the bars) crashes the renderer.
        Parameters inside = text.scissor() == null ? text.withScissor(screen) : text;
        return inside.withScissor(-4, right, 0, bottom)
                .withPose(new Matrix3x2f(text.pose()).translate(0, shift));
    }

    /** ChatBacking.text has already painted the stationary panel. Move its edge and chip with the text. */
    public static void decorations(GuiGraphicsExtractor graphics, int y, float opacity, FormattedCharSequence message) {
        if (shift == 0) {
            ChatBacking.line(y, opacity, message);
            return;
        }
        graphics.enableScissor(-4, 0, right, bottom);
        graphics.pose().pushMatrix().translate(0, shift);
        try {
            ChatBacking.line(y, opacity, message);
        } finally {
            graphics.pose().popMatrix();
            graphics.disableScissor();
        }
    }

    public static void open() {
        if (motion != null && !ChatPeekHook.open()) motion.open();
    }

    public static float input() {
        return motion == null ? 0 : motion.input() * 4;
    }
}
