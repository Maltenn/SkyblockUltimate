package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * The hotbar as one block like the cards, with sunken wells and one bright selected slot (round 17, "Slab").
 * Only the game's four hotbar pictures are replaced, each where the game would draw it: the items, their counts
 * and durability, cooldown shades, our marks, the attack indicator and whatever other mods draw stay the game's
 * calls at the game's places. Spectators keep the game's own bar, which has no such picture. Client thread only.
 */
public final class HotbarSlab {
    static final int WIDTH = 182;
    static final int HEIGHT = 22;
    /** From one slot to the next, as the game places the items. */
    static final int STEP = 20;
    static final int WELL = 18;
    private static final int SLOTS = 9;
    private static final Identifier BAR = Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
    private static final Identifier LEFT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final Identifier RIGHT = Identifier.withDefaultNamespace("hud/hotbar_offhand_right");

    private HotbarSlab() {
    }

    /** Draws our part in place of one of the game's hotbar pictures; {@code false} for the game's. */
    public static boolean draw(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y) {
        if (!VanillaStyle.on(VanillaStyle.Area.HOTBAR)) {
            return false;
        }
        boolean bar = BAR.equals(sprite);
        boolean selection = !bar && SELECTION.equals(sprite);
        boolean left = !bar && !selection && LEFT.equals(sprite);
        if (!bar && !selection && !left && !RIGHT.equals(sprite)) {
            return false; // the attack indicator
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            if (bar) {
                slab(painter, theme, x, y, SLOTS);
                VanillaStyle.drawn(VanillaStyle.Area.HOTBAR);
            } else if (selection) {
                selected(painter, theme, x + 3, y + 3);
            } else {
                // One slot of the same block, around the place where the game puts the item.
                slab(painter, theme, left ? x : x + 7, y + 1, 1);
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.HOTBAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /** The block with its wells, {@code slots} wide, from its top left corner. */
    static void slab(Painter out, Theme theme, float x, float y, int slots) {
        float w = slots * STEP + 2;
        if (!Surfaces.hudBlocky(theme)) {
            out.fillRect(x, y, w, HEIGHT, 0, 0x70000000);
        } else {
            int background = theme.color(ThemeTokens.HUD_BACKGROUND);
            Surfaces.fill(out, theme, Surfaces.Kind.HUD, x, y, w, HEIGHT, 0, background);
            Surfaces.hudEdge(out, theme, x, y, w, HEIGHT, 0, theme.color(ThemeTokens.HUD_BORDER));
        }
        for (int i = 0; i < slots; i++) {
            well(out, theme, x + 2 + i * STEP, y + 2);
        }
    }

    private static void well(Painter out, Theme theme, float x, float y) {
        if (!Surfaces.hudBlocky(theme)) {
            out.fillRect(x, y, WELL, WELL, 0, 0x50000000);
            Surfaces.bevel(out, x, y, WELL, WELL, true, 0x30FFFFFF, 0x88000000);
            return;
        }
        out.fillRect(x, y, WELL, WELL, 0, Colors.withAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), 0xD1));
        Surfaces.bevel(out, x, y, WELL, WELL, true, Colors.scaleAlpha(theme.color(ThemeTokens.BEVEL_LIGHT), 0.7f),
                theme.color(ThemeTokens.BEVEL_DARK));
    }

    /** The one bright slot: lit from above, ringed in the accent and once more in the outline's dark. */
    private static void selected(Painter out, Theme theme, float x, float y) {
        if (!Surfaces.hudBlocky(theme)) {
            out.fillRect(x, y, WELL, WELL, 0, 0x38FFFFFF);
            out.strokeRect(x - 1, y - 1, WELL + 2, WELL + 2, 1, 0, 0xFFFFFFFF);
            return;
        }
        int accent = theme.color(ThemeTokens.ACCENT);
        int dark = theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000;
        out.strokeRect(x - 2, y - 2, WELL + 4, WELL + 4, 1, 0, dark);
        if (Surfaces.pixel(theme)) {
            out.fillRect(x, y, WELL, WELL, 0, theme.color(ThemeTokens.SURFACE_HOVER));
        } else {
            int top = theme.color(ThemeTokens.SURFACE_HOVER_TOP);
            int bottom = theme.color(ThemeTokens.SURFACE_HOVER_BOTTOM);
            out.fillGradient(x, y, WELL, WELL, 0, top, Colors.mix(top, bottom, 0.5f), 0.5f, bottom);
        }
        out.strokeRect(x - 1, y - 1, WELL + 2, WELL + 2, 1, 0, accent);
        Surfaces.bevel(out, x, y, WELL, WELL, false, Colors.mix(accent, 0xFFFFFFFF, 0.45f),
                Colors.mix(accent, 0xFF000000, 0.4f));
    }
}
