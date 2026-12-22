package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Render limits for entities: an entity the plan hides is not drawn. The same hook culling mods
 * use; the entity stays in the world. If this does not apply, entities are drawn as usual and
 * {@code /sbu status} says so.
 */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin implements RenderLimitHook.Applied {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void sbu$shouldRender(E entity, Frustum frustum, double x, double y, double z,
                                                     float partialTick, CallbackInfoReturnable<Boolean> cir) {
        if (!RenderLimitHook.mayRender(entity)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "prepare", at = @At("HEAD"))
    private void sbu$frame(CallbackInfo ci) {
        UnseenWork.frame();
    }

    // Last, so only entities that are really in view are looked at and counted.
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private <E extends Entity> boolean sbu$unseen(boolean render, E entity, Frustum frustum, double x, double y,
                                                  double z, float partialTick) {
        return render && !UnseenWork.drawsNothing(entity, x, y, z);
    }
}
