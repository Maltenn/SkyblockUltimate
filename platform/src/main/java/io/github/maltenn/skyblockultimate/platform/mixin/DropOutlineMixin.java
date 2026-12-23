package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.DropOutlineHook;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class DropOutlineMixin {
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"), require = 0)
    private EntityRenderState sbu$drop(EntityRenderState state, Entity entity, float partial) {
        if (entity instanceof ItemEntity item) DropOutlineHook.collect(item, state);
        return state;
    }

    @Inject(method = "extractVisibleEntities", at = @At("TAIL"), require = 0)
    private void sbu$finishDrops(Camera camera, Frustum frustum, DeltaTracker delta, LevelRenderState state,
                                 CallbackInfo info) {
        DropOutlineHook.finish(camera);
    }
}
