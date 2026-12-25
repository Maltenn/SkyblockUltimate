package io.github.maltenn.skyblockultimate.platform.ui;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;

/**
 * Item pictures drawn see-through. The game draws each into one picture sheet and copies it to the screen in
 * plain white; an item handed in while an opacity is set here is copied in that much of white instead. If
 * either hook is missing, items are drawn solid. Client thread only.
 */
public final class ClearItems {
    /** On the game's item state: how solid it goes on the screen. */
    public interface State {
        float sbu$opacity();
    }

    /** Marks that the copy to the screen asks for it. */
    public interface Copied {
    }

    private static float now = 1;
    private static long drawn;

    private ClearItems() {
    }

    /** Sets how solid the items handed in from here on are, 0 to 1; returns the value before, to set back. */
    static float opacity(float value) {
        float before = now;
        now = value;
        return before;
    }

    public static float now() {
        return now;
    }

    /** The colour an item is copied in. The sheet's colours are already multiplied by alpha, so all four count. */
    public static int color(int color, Object item) {
        if (!(item instanceof State state) || state.sbu$opacity() >= 1) {
            return color;
        }
        drawn++;
        int part = Math.round(state.sbu$opacity() * 255);
        return part << 24 | part << 16 | part << 8 | part;
    }

    /** How many items were drawn see-through so far, for the client game test. */
    public static long drawn() {
        return drawn;
    }

    public static boolean available() {
        return State.class.isAssignableFrom(GuiItemRenderState.class) && Copied.class.isAssignableFrom(GuiRenderer.class);
    }
}
