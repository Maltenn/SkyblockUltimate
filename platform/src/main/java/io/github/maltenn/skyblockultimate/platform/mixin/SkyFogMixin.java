package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
abstract class SkyFogMixin implements RenderLimitHook.SkyFogApplied {
    @ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;nightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"),
            require = 0)
    private float sbu$skyFog(float original, Camera camera) {
        return camera.getFogType() == FogType.NONE ? RenderLimitHook.skyFog(original) : original;
    }
}
