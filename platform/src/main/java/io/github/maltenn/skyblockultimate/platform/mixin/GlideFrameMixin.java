package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.render.TeleportHook;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GameRenderer.class)
abstract class GlideFrameMixin {
    // Bracket extractCamera and LevelExtractor.extract, after pick and before GUI extraction.
    // Pass through both arguments unchanged. No callback objects on idle frames.
    @ModifyArg(method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;extractCamera(Lnet/minecraft/client/DeltaTracker;F)V"),
            index = 1, require = 0)
    private float sbu$beginScene(float partial) {
        TeleportHook.beginScene();
        return partial;
    }

    @ModifyExpressionValue(method = "extract", at = @At(value = "FIELD", ordinal = 0,
            target = "Lnet/minecraft/client/Minecraft;gui:Lnet/minecraft/client/gui/Gui;"), require = 0)
    private Gui sbu$endScene(Gui gui) {
        TeleportHook.endScene();
        return gui;
    }
}
