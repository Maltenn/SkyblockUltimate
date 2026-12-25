package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyColorMixin {
    // The method leaves early where nothing covers the sky from below.
    @Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
    private void sbu$skyColor(ClientLevel level, float partial, Camera camera, SkyRenderState state, CallbackInfo ci) {
        if (state.skyColor != null) state.skyColor = RenderLimitHook.skyColor(state.skyColor);
    }
}
