package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class NightVisionMixin implements RenderLimitHook.NightVisionApplied {
    @ModifyReturnValue(method = "nightVisionScale", at = @At("RETURN"), require = 0)
    private static float sbu$nightVision(float original, LivingEntity entity, float partialTick) {
        return RenderLimitHook.nightVision(entity, partialTick, original);
    }
}
