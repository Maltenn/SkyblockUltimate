package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.render.EntityLookHook;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Leaves the flames out of what is drawn. The entity still burns; without this hook the flames show. Runs for every
 * drawn entity, so it changes the one value instead of injecting a callback, which would make an object each time.
 */
@Mixin(EntityRenderer.class)
abstract class EntityFireMixin implements EntityLookHook.FireApplied {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;displayFireAnimation()Z"))
    private boolean sbu$noFlames(boolean burns) {
        return burns && !EntityLookHook.hidesFire();
    }
}
