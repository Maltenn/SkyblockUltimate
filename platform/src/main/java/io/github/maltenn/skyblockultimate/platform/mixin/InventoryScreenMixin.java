package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.item.InventoryColumnHook;
import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The player inventory look (design-language.md section 9.4): the inventory texture is skipped
 * when {@link ContainerStyle} drew our panel, model recess and wells in its place; the player model,
 * effects and recipe book draw as always on top. Its own label ("Crafting") goes through our label
 * hook. Optional: without it the inventory stays vanilla.
 */
@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin implements ContainerStyle.Applied, InventoryColumnHook.Applied {
    @WrapWithCondition(method = "extractBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private boolean sbu$texture(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
                                float u, float v, int width, int height, int textureWidth, int textureHeight) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        boolean ours = ContainerStyle.background(screen, graphics);
        if (!ours) sbu$game(screen, graphics, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
        // A frame of the game's own crafting grid, so a resource pack keeps its look here too.
        InventoryColumnHook.draw(screen, graphics, ours, (slotX, slotY) ->
                graphics.blit(pipeline, texture, slotX, slotY, u + 97, v + 17, 18, 18, textureWidth, textureHeight));
        return false;
    }

    private static void sbu$game(InventoryScreen screen, GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture,
                                 int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
        if (!InventoryPartsHook.gridHidden(screen)) return;
        // The empty strip under the grid covers the grid and its arrow, so a resource pack keeps its own look.
        for (int row = 0; row < 2; row++) {
            graphics.blit(pipeline, texture, x + 97, y + 17 + row * 18, u + 97, v + 58, 75, 18, textureWidth, textureHeight);
        }
    }

    @Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
    private void sbu$labels(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (ContainerStyle.labels(screen, graphics) || InventoryPartsHook.gridHidden(screen)) {
            ci.cancel();
        }
    }
}
