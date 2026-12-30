package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.world.FloatingFont;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Text displays, most of Hypixel's holograms, in the font of the player's look. */
@Mixin(DisplayRenderer.TextDisplayRenderer.class)
abstract class TextDisplayFontMixin implements FloatingFont.Applied {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Display$TextDisplay;"
            + "Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;F)V", at = @At("RETURN"), require = 0)
    private void sbu$ourFont(Display.TextDisplay entity, TextDisplayEntityRenderState state, float partialTick, CallbackInfo info) {
        FloatingFont.display(entity, state, partialTick);
    }
}
