package io.github.maltenn.skyblockultimate.platform.render;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Set only while one player's armor piece is handed to the renderer. Render thread. */
public final class ArmorFade {
    private static int alpha;

    private ArmorFade() {}

    public static void begin(int percent) {
        alpha = Math.max(1, percent * 255 / 100);
    }

    public static void end() {
        alpha = 0;
    }

    public static boolean active() {
        return alpha > 0;
    }

    /** The see-through look for the same picture. */
    public static RenderType type(Identifier texture, RenderType original) {
        return alpha == 0 ? original : RenderTypes.entityTranslucent(texture);
    }

    public static int color(int color) {
        return alpha == 0 ? color : (color >>> 24) * alpha / 255 << 24 | color & 0xFFFFFF;
    }
}
