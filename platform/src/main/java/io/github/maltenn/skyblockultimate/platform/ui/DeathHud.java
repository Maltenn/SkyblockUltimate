package io.github.maltenn.skyblockultimate.platform.ui;

import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * No hotbar, held item name or crosshair behind the death screen (round 17, in every look): there is nothing to
 * pick or to aim at. Once hidden they stay away until the player is alive again, so nothing flashes in the frames
 * between the closing screen and the respawn. A part that cannot be wrapped is drawn as always.
 */
public final class DeathHud {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final List<Identifier> PARTS = List.of(VanillaHudElements.HOTBAR,
            VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.CROSSHAIR);
    private static boolean hidden;
    private static long skipped;

    private DeathHud() {
    }

    static void register() {
        for (Identifier part : PARTS) {
            try {
                HudElementRegistry.replaceElement(part, vanilla -> new HudElement() {
                    @Override
                    public void update(DeltaTracker delta) {
                        vanilla.update(delta);
                    }

                    @Override
                    public void extractRenderState(GuiGraphicsExtractor graphics) {
                        if (hides()) {
                            skipped++;
                        } else {
                            vanilla.extractRenderState(graphics);
                        }
                    }
                });
            } catch (RuntimeException e) {
                LOG.warn("Skyblock Ultimate: {} stays behind the death screen", part, e);
            }
        }
    }

    private static boolean hides() {
        Minecraft client = Minecraft.getInstance();
        hidden = next(hidden, client.gui.screen() instanceof DeathScreen,
                client.player != null && client.player.isDeadOrDying());
        return hidden;
    }

    /** From the death screen on until the player lives again. */
    static boolean next(boolean hidden, boolean deathScreen, boolean dead) {
        return deathScreen || hidden && dead;
    }

    /** Parts left out so far, for the game test. */
    public static long skipped() {
        return skipped;
    }
}
