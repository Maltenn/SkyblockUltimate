package io.github.maltenn.skyblockultimate.platform.ui;

import net.minecraft.client.renderer.state.gui.GuiTextRenderState;

/**
 * An outline is the same line four or eight times, each a little to the side. The game places the letters again for
 * every one of them. Between {@link #begin} and {@link #end} the next copy takes the letters of the last one: only the
 * pose differs, and that is not part of them. Nothing is kept after {@code end}, so a new font never meets old letters.
 */
public final class TextCopies {
    /** A text of the game that can take over another one's letters. */
    public interface Copy {
        /** Takes the letters of {@code other} when everything but the pose is the same; false changes nothing. */
        boolean sbu$take(GuiTextRenderState other);
    }

    private static boolean on;
    private static GuiTextRenderState last;

    private TextCopies() {
    }

    public static void begin() {
        on = true;
    }

    public static void end() {
        on = false;
        last = null;
    }

    /** A text joins the frame. The game places its letters right after this, unless it has some. */
    public static void joins(GuiTextRenderState text) {
        if (on && (last == null || !((Object) text instanceof Copy copy) || !copy.sbu$take(last))) last = text;
    }
}
