package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light of the whole world, for full bright. Without this hook the game lights it as always. */
@Mixin(LightmapRenderStateExtractor.class)
abstract class FullBrightMixin implements RenderLimitHook.FullBrightApplied {
    @Inject(method = "extract", at = @At("RETURN"), require = 0)
    private void sbu$fullBright(LightmapRenderState state, float partialTick, CallbackInfo info) {
        RenderLimitHook.light(state);
    }
}
