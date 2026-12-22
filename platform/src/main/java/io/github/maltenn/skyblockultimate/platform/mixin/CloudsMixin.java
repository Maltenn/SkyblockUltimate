package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class CloudsMixin implements RenderLimitHook.CloudsApplied {
    @ModifyReturnValue(method = "shouldRenderClouds", at = @At("RETURN"), require = 0)
    private boolean sbu$clouds(boolean original) {
        return RenderLimitHook.clouds(original);
    }
}
